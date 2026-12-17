---
summary: A rate limiter decides, many thousands of times a second, whether one more request from a client is allowed. You will design it as an in-process Java component — a clean interface, four interchangeable algorithms, per-key state that is safe under concurrency and does not leak memory — and see in one runnable comparison exactly how fixed windows, sliding logs, sliding counters and token buckets differ.
difficulty: intermediate
minutes: 60
objectives:
  - Design a rate limiter's classes so algorithms, configuration and HTTP integration can each change independently
  - Implement fixed window, sliding log, sliding window counter and token bucket limiters with a controllable clock
  - Compare the four algorithms on burst behaviour, accuracy, memory and cost, and choose one for a given requirement
  - Make per-key decisions atomic under concurrent requests and keep memory bounded as keys come and go
  - Explain the limits of an in-process limiter and what changes when many servers share one quota
---

## Introduction

Every public service eventually meets a client that sends too much: a script stuck in a retry loop, a scraper, a customer whose integration fires a request per row of a spreadsheet, or an attacker guessing passwords. Without protection, that one client uses up threads, database connections and money that every other client needed. A **rate limiter** sets a budget per client — "at most 100 requests per minute per API key" — and refuses the excess quickly and cheaply, usually with HTTP status 429 Too Many Requests.

The idea is simple; the details are not. What exactly does "100 per minute" mean — per calendar minute, or in any 60-second span? Can a client that was quiet for an hour send 100 requests in one second? How do you keep a counter for a million different IP addresses without running out of memory? What happens when two threads check the same client's budget at the same moment?

This lesson answers those questions at the **low-level design** level: a rate-limiting library inside one process, as you would write it in a 45-minute object-oriented design interview. The same problem across a fleet of servers sharing one quota — with Redis, Lua scripts and fail-open decisions — is the high-level design in [[d10-rate-limiter]]. Everything there builds on the algorithms and the interface built here.

## Before you start

- **The LLD method** — requirements, entities, responsibilities, flows, code. See [[d3-parking-lot]].
- **Strategy, Template Method, Factory and Decorator** — each appears once in this design. See [[d2-strategy]], [[d2-template-method]], [[d2-factory]] and [[d2-decorator]].
- **`ConcurrentHashMap` and `synchronized`** — per-key state and per-key locking. See [[c3-concurrenthashmap]] and [[c3-synchronized]].
- **Check-then-act races** — the bug a rate limiter must avoid. See [[c3-check-then-act]].
- **What rate limiting is for** — the reliability view, including where limits sit in a system. See [[c12-rate-limiting]].

## The intuition: a ticket machine at the door

Imagine a nightclub that can safely admit five people a minute. There are several ways the door staff could enforce it.

- **A tally that resets on the hour mark.** The bouncer counts arrivals and resets the counter at the start of each minute. Simple, but five people can arrive at 9:59:50 and five more at 10:00:05, so ten get in within fifteen seconds. That is a **fixed window**.
- **A list of entry times.** The bouncer writes down every entry time and lets someone in only if fewer than five names are on the list from the last sixty seconds. Exact, but the list grows with traffic. That is a **sliding log**.
- **An estimate from two tallies.** The bouncer keeps this minute's tally and last minute's, and assumes last minute's arrivals were spread evenly. Cheap and nearly exact. That is a **sliding window counter**.
- **A bowl of tokens.** Each entrant must take a token from a bowl that holds at most five; an assistant adds one token every twelve seconds. A quiet period fills the bowl, so a group of five can walk in together, but sustained arrivals are held to one every twelve seconds. That is a **token bucket**.

All four "limit to five a minute"; they differ in what they allow at the edges, and in how much the bouncer has to remember. The analogy holds well — the one thing it hides is that in software, many doors (threads) consult the same bowl at the same instant.

## Step 1: Clarify the requirements

| Question | Assumed answer | Why it matters |
|---|---|---|
| Limit per what? | Per key: API key, user ID or IP address, chosen by the caller | State is a map from key to algorithm state |
| Which algorithm? | Configurable; the interviewer will ask you to compare them | One interface, several implementations, a factory |
| Bursts allowed? | Some endpoints yes (token bucket), some no (sliding log) | The algorithm choice encodes the burst policy |
| What does the caller learn? | Allowed or not, remaining budget, how long to wait | A result object, mapped to 429 and `Retry-After` |
| Weighted requests? | Extension: an export may cost 10 units | `tryAcquire(key, cost)` later |
| Threads? | Many concurrent requests, possibly for the same key | Atomic decisions per key |
| Keys? | Up to millions of distinct IPs, most seen once | Idle-key eviction |
| One server or many? | One process for this design; a shared store is the HLD extension | Keeps state in memory |

**Functional requirements:** `tryAcquire(key)` returns a decision with remaining budget and retry delay; support fixed window, sliding log, sliding window counter and token bucket; build a limiter from configuration; integrate with a request handler to return 429.

**Non-functional requirements:** decisions take microseconds and never block on other keys; no request is wrongly allowed because of a race; memory stays bounded as keys churn; time is injectable so behaviour can be tested exactly.

## Step 2: Identify the entities

- **RateLimiter** — the interface callers see: one method, `tryAcquire(key)`.
- **Decision** — a record: `allowed`, `remaining`, `retryAfterMillis`.
- **KeyedLimiter** — an abstract base that stores one state object per key, locks it, and asks the subclass to decide. It also evicts idle keys.
- **FixedWindow, SlidingLog, SlidingCounter, TokenBucket** — the algorithms, each with its own small state class.
- **TimeSource** — where "now" comes from; **ManualTime** lets tests set it.
- **RateLimitConfig** and a **factory** — build the right limiter from configuration.
- **RateLimitedHandler** — a decorator that puts a limiter in front of any request handler.

## Step 3: Assign responsibilities and draw the classes

| Responsibility | Owner | Reason |
|---|---|---|
| Find or create the state for a key | `KeyedLimiter` | Identical for every algorithm — write it once |
| Make the decision atomic for one key | `KeyedLimiter` (lock on the state object) | Also identical; and per-key locks keep keys independent |
| Decide allow or deny and update state | Each algorithm's `decide` | This is what differs |
| Say what time it is | `TimeSource` | Tests need to control time |
| Translate configuration into a limiter | `create` factory | Callers should not know constructor details |
| Turn a denial into HTTP 429 with `Retry-After` | `RateLimitedHandler` | The limiter knows nothing about HTTP |
| Forget idle keys | `KeyedLimiter.evictIdle` | It owns the map |

```mermaid title="Rate limiter classes"
classDiagram
    class RateLimiter {
        <<interface>>
        +tryAcquire(key) Decision
    }
    class KeyedLimiter~S~ {
        <<abstract>>
        -states: ConcurrentHashMap
        +tryAcquire(key) Decision
        #newState(now) S
        #decide(S, now) Decision
        +evictIdle(maxIdle) int
    }
    class FixedWindow
    class SlidingLog
    class SlidingCounter
    class TokenBucket
    class TimeSource {
        <<interface>>
        +millis() long
    }
    class Decision {
        <<record>>
        +allowed: boolean
        +remaining: long
        +retryAfterMillis: long
    }
    class RateLimitedHandler {
        -inner: Handler
        -limiter: RateLimiter
        +handle(clientId, path) String
    }
    RateLimiter <|.. KeyedLimiter
    KeyedLimiter <|-- FixedWindow
    KeyedLimiter <|-- SlidingLog
    KeyedLimiter <|-- SlidingCounter
    KeyedLimiter <|-- TokenBucket
    KeyedLimiter --> TimeSource
    RateLimitedHandler --> RateLimiter
```

What to notice: callers depend only on `RateLimiter`. The base class fixes the *shape* of every decision — look up state, lock it, decide — and leaves the *rule* to subclasses. That is the Template Method pattern, and it is what guarantees that no algorithm can forget to lock. The decorator on the right means HTTP code never sees an algorithm at all.

## The implementation

All parts sit inside `public class RateLimiterDemo { ... }` with imports of `java.util.*`, `java.util.concurrent.*` and `java.util.concurrent.atomic.*`.

### The contract and the shared skeleton

```java title="RateLimiterDemo.java (part 1: the contract and the per-key skeleton)"
interface TimeSource { long millis(); }

static final class ManualTime implements TimeSource {
    private final AtomicLong now = new AtomicLong();
    public long millis() { return now.get(); }
    void set(long t) { now.set(t); }
}

record Decision(boolean allowed, long remaining, long retryAfterMillis) {
    static Decision allow(long remaining) { return new Decision(true, remaining, 0); }
    static Decision deny(long retryAfter) { return new Decision(false, 0, retryAfter); }
}

interface RateLimiter { Decision tryAcquire(String key); }

/**
 * Shared skeleton: one state object per key, created on first use and locked
 * while the algorithm decides (Template Method). Subclasses supply the algorithm.
 */
abstract static class KeyedLimiter<S> implements RateLimiter {
    protected final TimeSource time;
    private final ConcurrentHashMap<String, S> states = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, Long> lastSeen = new ConcurrentHashMap<>();

    KeyedLimiter(TimeSource time) { this.time = time; }

    protected abstract S newState(long now);
    protected abstract Decision decide(S state, long now);

    public final Decision tryAcquire(String key) {
        long now = time.millis();
        S state = states.computeIfAbsent(key, k -> newState(now));
        lastSeen.put(key, now);
        synchronized (state) {
            return decide(state, now);
        }
    }

    /** Forget keys idle for longer than maxIdle so memory does not grow forever. */
    int evictIdle(long maxIdleMillis) {
        long now = time.millis();
        int removed = 0;
        for (var e : lastSeen.entrySet()) {
            if (now - e.getValue() > maxIdleMillis
                    && lastSeen.remove(e.getKey(), e.getValue())) {
                states.remove(e.getKey());
                removed++;
            }
        }
        return removed;
    }

    int trackedKeys() { return states.size(); }
}
```

`tryAcquire` is `final`: subclasses cannot change the locking protocol. It reads the time once, gets or creates the key's state with `computeIfAbsent` (atomic on a `ConcurrentHashMap`, so two threads seeing a new key at once create one state, not two), and then decides while holding that state's monitor. Requests for *different* keys lock different objects and never wait for each other.

`evictIdle` removes keys that have not been seen for a while. Without it, a limiter keyed by IP address accumulates an entry for every address that ever visited — a slow memory leak that turns into an outage months later. `lastSeen.remove(key, value)` removes only if the timestamp has not changed since it was read, so a key that becomes active during eviction is not thrown away. (A request that slips in between the two removals can at worst start that key with a fresh budget — an acceptable edge for an idle key.)

### Four algorithms

```java title="RateLimiterDemo.java (part 2: four algorithms)"
static final class FixedWindow extends KeyedLimiter<FixedWindow.State> {
    static final class State { long window = -1; long count; }
    private final long limit, windowMillis;
    FixedWindow(TimeSource t, long limit, long windowMillis) {
        super(t); this.limit = limit; this.windowMillis = windowMillis;
    }
    protected State newState(long now) { return new State(); }
    protected Decision decide(State s, long now) {
        long w = now / windowMillis;
        if (w != s.window) { s.window = w; s.count = 0; }   // a new window starts empty
        if (s.count < limit) { s.count++; return Decision.allow(limit - s.count); }
        return Decision.deny((w + 1) * windowMillis - now);
    }
}

static final class SlidingLog extends KeyedLimiter<ArrayDeque<Long>> {
    private final long limit, windowMillis;
    SlidingLog(TimeSource t, long limit, long windowMillis) {
        super(t); this.limit = limit; this.windowMillis = windowMillis;
    }
    protected ArrayDeque<Long> newState(long now) { return new ArrayDeque<>(); }
    protected Decision decide(ArrayDeque<Long> log, long now) {
        while (!log.isEmpty() && log.peekFirst() <= now - windowMillis) log.pollFirst();
        if (log.size() < limit) { log.addLast(now); return Decision.allow(limit - log.size()); }
        return Decision.deny(log.peekFirst() + windowMillis - now);
    }
}

static final class SlidingCounter extends KeyedLimiter<SlidingCounter.State> {
    static final class State { long windowStart = -1; long previous; long current; }
    private final long limit, windowMillis;
    SlidingCounter(TimeSource t, long limit, long windowMillis) {
        super(t); this.limit = limit; this.windowMillis = windowMillis;
    }
    protected State newState(long now) { return new State(); }
    protected Decision decide(State s, long now) {
        long start = now - now % windowMillis;
        if (start != s.windowStart) {
            s.previous = (start - s.windowStart == windowMillis) ? s.current : 0;
            s.current = 0;
            s.windowStart = start;
        }
        long elapsed = now - start;
        // estimate = previous * (fraction of previous window still inside) + current,
        // compared in integer arithmetic scaled by windowMillis.
        long scaled = s.previous * (windowMillis - elapsed) + s.current * windowMillis;
        if (scaled + windowMillis <= limit * windowMillis) {
            s.current++;
            return Decision.allow(limit - 1 - scaled / windowMillis);
        }
        return Decision.deny(windowMillis - elapsed);  // upper bound on the wait
    }
}

static final class TokenBucket extends KeyedLimiter<TokenBucket.State> {
    static final class State { long tokens; long lastRefill; }
    private final long capacity, millisPerToken;
    TokenBucket(TimeSource t, long capacity, long millisPerToken) {
        super(t); this.capacity = capacity; this.millisPerToken = millisPerToken;
    }
    protected State newState(long now) {
        State s = new State();
        s.tokens = capacity;                         // a new key starts full
        s.lastRefill = now;
        return s;
    }
    protected Decision decide(State s, long now) {
        long earned = (now - s.lastRefill) / millisPerToken;
        if (earned > 0) {
            s.tokens = Math.min(capacity, s.tokens + earned);
            s.lastRefill += earned * millisPerToken;  // keep the partial token
            if (s.tokens == capacity) s.lastRefill = now;
        }
        if (s.tokens > 0) { s.tokens--; return Decision.allow(s.tokens); }
        return Decision.deny(s.lastRefill + millisPerToken - now);
    }
}
```

Each `decide` is short because the base class did the plumbing. Read them side by side:

- **FixedWindow** stores a window number (`now / windowMillis`) and a count. When the window number changes, the count restarts at zero.
- **SlidingLog** stores the timestamps of allowed requests. It first drops timestamps older than one window, then allows the request if fewer than `limit` remain. The retry delay is exact: when the oldest timestamp leaves the window.
- **SlidingCounter** stores counts for the current and previous fixed windows. It estimates the number of requests in the last full window as "the previous window's count, weighted by how much of it still overlaps, plus the current count". The comparison is done in integers scaled by the window length, which avoids floating-point rounding deciding a borderline request.
- **TokenBucket** stores a token count and the time of the last refill. Tokens are earned at one per `millisPerToken`, never beyond `capacity`. The refill time advances by whole tokens only (`lastRefill += earned * millisPerToken`), so a partial token is not lost between calls; when the bucket is full, the clock is reset so a full bucket does not bank future tokens.

### Configuration, factory and decorator

```java title="RateLimiterDemo.java (part 3: configuration, factory and decorator)"
enum Algorithm { FIXED_WINDOW, SLIDING_LOG, SLIDING_COUNTER, TOKEN_BUCKET }

record RateLimitConfig(Algorithm algorithm, long limit, long windowMillis) {}

static KeyedLimiter<?> create(RateLimitConfig c, TimeSource t) {
    return switch (c.algorithm()) {
        case FIXED_WINDOW -> new FixedWindow(t, c.limit(), c.windowMillis());
        case SLIDING_LOG -> new SlidingLog(t, c.limit(), c.windowMillis());
        case SLIDING_COUNTER -> new SlidingCounter(t, c.limit(), c.windowMillis());
        // "limit per window" becomes capacity = limit, one token every window/limit ms
        case TOKEN_BUCKET -> new TokenBucket(t, c.limit(), c.windowMillis() / c.limit());
    };
}

interface Handler { String handle(String clientId, String path); }

/** Wraps any handler; callers cannot tell a limited handler from a plain one. */
static final class RateLimitedHandler implements Handler {
    private final Handler inner;
    private final RateLimiter limiter;
    RateLimitedHandler(Handler inner, RateLimiter limiter) {
        this.inner = inner; this.limiter = limiter;
    }
    public String handle(String clientId, String path) {
        Decision d = limiter.tryAcquire(clientId);
        if (!d.allowed()) {
            long seconds = (d.retryAfterMillis() + 999) / 1000;   // round up
            return "429 Too Many Requests, Retry-After: " + seconds;
        }
        return inner.handle(clientId, path) + " (remaining " + d.remaining() + ")";
    }
}
```

The factory maps a configuration record to a limiter. "5 per 1,000 ms" means the obvious thing for the window algorithms; for the token bucket it becomes a capacity of 5 with one token every 200 ms. Those are not identical policies — the comparison below shows the difference — and saying so in an interview is a strong signal.

`RateLimitedHandler` is a decorator: it implements `Handler` and wraps a `Handler`. On denial it returns 429 with a `Retry-After` value in whole seconds, rounded **up** so a client that obeys it is never early. HTTP defines 429 for this purpose and allows `Retry-After` as a number of seconds or a date. Many APIs also send headers with the limit and remaining budget (commonly `X-RateLimit-Limit` and `X-RateLimit-Remaining`; the IETF has been standardising `RateLimit` header fields, so check the current status before relying on exact names).

### Comparison and tests

```java title="RateLimiterDemo.java (part 4: comparison and tests)"
static int passed = 0, failed = 0;
static void check(String name, boolean ok) {
    System.out.println((ok ? "PASS " : "FAIL ") + name);
    if (ok) passed++; else failed++;
}

/** Most allowed requests inside any span of the given length (t - span, t]. */
static int busiestWindow(List<Long> times, long span) {
    int best = 0;
    for (long end : times) {
        int n = 0;
        for (long x : times) if (x > end - span && x <= end) n++;
        best = Math.max(best, n);
    }
    return best;
}

public static void main(String[] args) throws Exception {
    long[] trace = {900, 910, 920, 930, 940, 1000, 1010, 1020, 1030, 1040, 1500, 1950, 2100};
    System.out.println("limit 5 per 1000 ms; requests at " + Arrays.toString(trace));
    Map<Algorithm, List<Long>> allowedAt = new EnumMap<>(Algorithm.class);
    for (Algorithm a : Algorithm.values()) {
        ManualTime t = new ManualTime();
        RateLimiter rl = create(new RateLimitConfig(a, 5, 1000), t);
        StringBuilder row = new StringBuilder();
        List<Long> allowed = new ArrayList<>();
        for (long ts : trace) {
            t.set(ts);
            Decision d = rl.tryAcquire("client-1");
            row.append(d.allowed() ? "Y" : "n");
            if (d.allowed()) allowed.add(ts);
        }
        allowedAt.put(a, allowed);
        System.out.printf("%-16s %s  allowed %2d, busiest 1000 ms holds %d%n",
                a, row, allowed.size(), busiestWindow(allowed, 1000));
    }

    ManualTime t = new ManualTime();
    Handler api = new RateLimitedHandler((c, p) -> "200 OK " + p,
            create(new RateLimitConfig(Algorithm.TOKEN_BUCKET, 3, 3000), t));
    System.out.println("token bucket, 3 per 3 s, via the decorator:");
    for (long ts : new long[] {0, 0, 0, 0, 400, 1000, 1000}) {
        t.set(ts);
        System.out.println("  t=" + ts + " " + api.handle("alice", "/orders"));
    }

    // Eight threads, 1,000 attempts each, frozen clock: exactly the capacity passes.
    ManualTime frozen = new ManualTime();
    frozen.set(10_000);
    RateLimiter shared = create(new RateLimitConfig(Algorithm.TOKEN_BUCKET, 100, 60_000), frozen);
    AtomicInteger ok = new AtomicInteger();
    ExecutorService pool = Executors.newFixedThreadPool(8);
    CountDownLatch go = new CountDownLatch(1);
    List<Future<?>> fs = new ArrayList<>();
    for (int i = 0; i < 8; i++) {
        fs.add(pool.submit(() -> {
            go.await();
            for (int j = 0; j < 1000; j++) if (shared.tryAcquire("hot").allowed()) ok.incrementAndGet();
            return null;
        }));
    }
    go.countDown();
    for (Future<?> f : fs) f.get();
    pool.shutdown();

    ManualTime clock = new ManualTime();
    KeyedLimiter<?> many = create(new RateLimitConfig(Algorithm.FIXED_WINDOW, 10, 1000), clock);
    for (int i = 0; i < 1000; i++) many.tryAcquire("ip-" + i);
    clock.set(5 * 60_000);
    many.tryAcquire("ip-7");
    int evicted = many.evictIdle(60_000);

    System.out.println("Tests:");
    check("fixed window let 10 through in one 1000 ms span (boundary burst)",
            busiestWindow(allowedAt.get(Algorithm.FIXED_WINDOW), 1000) == 10);
    check("sliding log never allows more than 5 in any 1000 ms",
            busiestWindow(allowedAt.get(Algorithm.SLIDING_LOG), 1000) == 5);
    check("8 threads x 1000 tries -> exactly 100 allowed", ok.get() == 100);
    check("idle keys evicted, active key kept", evicted == 999 && many.trackedKeys() == 1);
    System.out.println(passed + " passed, " + failed + " failed");
}
```

```output
limit 5 per 1000 ms; requests at [900, 910, 920, 930, 940, 1000, 1010, 1020, 1030, 1040, 1500, 1950, 2100]
FIXED_WINDOW     YYYYYYYYYYnnY  allowed 11, busiest 1000 ms holds 10
SLIDING_LOG      YYYYYnnnnnnYY  allowed  7, busiest 1000 ms holds 5
SLIDING_COUNTER  YYYYYnnnnnYYY  allowed  8, busiest 1000 ms holds 6
TOKEN_BUCKET     YYYYYnnnnnYYY  allowed  8, busiest 1000 ms holds 6
token bucket, 3 per 3 s, via the decorator:
  t=0 200 OK /orders (remaining 2)
```

## Dry run: one trace, four answers

The trace sends five requests just before the 1,000 ms boundary (900–940 ms), five just after (1,000–1,040 ms), then single requests at 1,500, 1,950 and 2,100 ms. Every limiter is configured for "5 per 1,000 ms". "Busiest 1000 ms" is the largest number of allowed requests inside any 1,000 ms span — what the protected service actually experienced.

| Algorithm | 900–940 | 1000–1040 | 1500 | 1950 | 2100 | Why |
|---|---|---|---|---|---|---|
| Fixed window | 5 allowed | 5 allowed | denied | denied | allowed | Window 0 (0–999) and window 1 (1000–1999) each have room for 5; at 1500 and 1950 window 1 is full; 2100 is window 2 |
| Sliding log | 5 allowed | denied | denied | allowed | allowed | At 1500, the span 501–1500 still holds the five from 900–940; at 1950 they have expired |
| Sliding counter | 5 allowed | denied | allowed | allowed | allowed | At 1500 the estimate is 5 × 50% + 0 = 2.5, under 5 — but the real count is 5 |
| Token bucket | 5 allowed | denied | allowed | allowed | allowed | Bucket empty at 940; by 1500 it has earned 3 tokens (600 ms ÷ 200), by 1950 two more |

The fixed window let **10** requests through within 140 ms — twice the intended rate. This **boundary burst** is the fixed window's well-known weakness. The sliding log is exact: never more than 5 in any 1,000 ms. The sliding counter and the token bucket each let **6** through in the span 501–1,500 ms, for different reasons. The counter assumes the previous window's requests were spread evenly, when in fact they were bunched at its end. The token bucket is not trying to cap every window at all: it caps the long-run *rate* at 5 per second and allows bursts up to the bucket size, so in the worst case a full bucket plus a second of refill can admit up to 10 in one second.

The decorator run shows the client's view: three requests succeed at t = 0 with remaining 2, 1, 0; the fourth gets 429 with `Retry-After: 1`; at 400 ms the wait is 600 ms, rounded up to 1 second; at 1,000 ms one token has been earned.

The concurrency test sends 8,000 attempts from 8 threads at a frozen clock against a bucket of 100. Exactly 100 succeed, every run. Without the per-key lock, two threads could both read `tokens = 1`, both decrement, and both be allowed.

```quiz
Q: A limit of 100 requests per minute is enforced with a fixed window aligned to clock minutes. What is the most requests a client can get accepted in a 2-second span?
- [ ] 100
- [ ] 101
- [x] 200
- [ ] Unlimited
> The client sends 100 requests in the last second of one window and 100 in the first second of the next. Both windows see exactly 100, so all 200 are allowed within about 2 seconds. This boundary burst is why fixed windows are described as allowing up to twice the limit at window edges; sliding logs and sliding counters reduce or remove it.
```

## Choosing an algorithm

| Algorithm | Memory per key | Accuracy | Burst behaviour | Cost per decision | Failure mode | Choose this when |
|---|---|---|---|---|---|---|
| Fixed window | Two numbers | Exact per window, not per span | Up to 2× limit across a boundary | O(1) | Synchronised bursts at window starts when many clients reset together | Coarse quotas (per day, per month), simplest possible code |
| Sliding log | One timestamp per allowed request in the window | Exact over any span | None beyond the limit | O(expired entries), amortised O(1) | Memory grows with the limit; large limits per key get expensive | Small limits where exactness matters, such as login attempts |
| Sliding window counter | Three numbers | Approximate; assumes uniform spread in the previous window | Small overshoot possible | O(1) | Over- or under-admits when traffic is bunched | High-volume APIs that want smooth limits at low memory |
| Token bucket | Two numbers | Exact long-run rate | Allows bursts up to capacity, by design | O(1) | A full bucket admits a burst all at once | APIs that should tolerate short bursts but cap sustained rate (the most common choice) |
| Leaky bucket (queue) | A queue of waiting requests | Exact output rate | Bursts are queued, not passed | O(1) | Queued requests add latency; queue can fill | Smoothing traffic to a downstream that needs a steady rate |

The **leaky bucket** deserves one more sentence because interviewers mix it up with the token bucket. A token bucket *admits or rejects* immediately and lets bursts through when tokens are saved up. A leaky bucket *queues* requests and releases them at a fixed rate, so its output is perfectly smooth but requests wait. One is a limiter; the other is a shaper.

```quiz
Q: A login endpoint must allow at most 5 attempts per user in any 15-minute span, with no exceptions at window edges, and there are about 50,000 active users. Which algorithm fits best?
- [ ] Fixed window, because it uses the least memory
- [x] Sliding log, because the limit is small, exactness matters, and 5 timestamps per user is cheap
- [ ] Token bucket with capacity 5, because it is the most common choice
- [ ] Leaky bucket, to queue the extra login attempts
> The requirement is exactness over any span, which only the sliding log guarantees. Its usual weakness — one timestamp per request — does not matter when the limit is 5: about 50,000 × 5 × 8 bytes is 2 MB of timestamps before overhead. A fixed window allows 10 attempts across a boundary. A token bucket caps the long-run rate but can still allow a full bucket plus refills within a span. Queueing login attempts would only delay an attacker.
```

## Back-of-the-envelope: memory

Suppose a public API limits each client IP to 100 requests per minute, and 1 million distinct IPs are active in any given minute.

- **Fixed window or token bucket:** two `long` fields plus object header, roughly 32 bytes of state, plus the map entry and the key string — call it about 150 bytes per key including overhead. 1,000,000 × 150 B ≈ 150 MB.
- **Sliding counter:** three `long` fields, similar, about 160 MB.
- **Sliding log:** up to 100 timestamps per key. Stored as boxed `Long` objects in an `ArrayDeque`, each costs roughly 16–24 bytes plus an 8-byte reference — say 30 bytes — so up to 3,000 bytes of timestamps per busy key. If every key were at its limit, 1,000,000 × 3,000 B ≈ 3 GB.

The per-entry sizes are estimates that depend on the JVM and object layout; the ratio is what matters. A sliding log costs about 20 times more than a counter at this limit, which is why high-volume limiters use counters or buckets and keep logs for small limits. A primitive `long[]` ring buffer would cut the log's cost to about 8 bytes per timestamp.

```quiz
Q: Using the estimates above, about how much memory does the idle-key map need if 1 million new IPs arrive every minute, each sends one request, and keys are evicted after being idle for 10 minutes? Assume token-bucket state at about 150 bytes per key.
- [ ] About 150 MB
- [x] About 1.5 GB
- [ ] About 15 GB
- [ ] It grows without limit
> Each key lives about 10 minutes before eviction, so about 10 minutes' worth of keys exist at once: 10 × 1,000,000 = 10 million keys. 10,000,000 × 150 B = 1.5 GB. Without eviction the map would grow without limit; with a 1-minute idle timeout it would be about 150 MB. The idle timeout must be at least one window long, or an evicted key would come back with a fresh budget and the limit would be bypassed.
```

## Concurrency in depth

The race the design prevents is the classic **check-then-act**:

| Time | Thread A | Thread B | tokens |
|---|---|---|---|
| t1 | reads tokens = 1 | | 1 |
| t2 | | reads tokens = 1 | 1 |
| t3 | 1 > 0, so allow; writes 0 | | 0 |
| t4 | | 1 > 0, so allow; writes 0 | 0 |

Two requests pass on one token. Under a burst of hundreds of concurrent requests for one hot key, the overshoot can be large.

There are three standard fixes, and an interviewer may ask you to compare them:

| Approach | How | Pros | Cons | Choose this when |
|---|---|---|---|---|
| Lock per key (this lesson) | `synchronized (state)` around read-decide-write | Simple, works for any algorithm, keys independent | A very hot key serialises its callers | Default |
| Compare-and-set loop | Pack state into one `long` or an immutable object in an `AtomicReference`; retry on conflict | No blocking | Harder to write and read; retries under heavy contention | Extremely hot keys where lock hand-offs show up in profiles |
| One global lock | `synchronized` on the limiter | Trivial | All keys contend on one lock | Tiny programs or a single key |

Two further details matter. The time must be read *before* the decision and used consistently inside it; reading the clock twice can make a request see two different "nows". And the clock should be monotonic: `System.currentTimeMillis()` can jump backwards when the system clock is corrected, which would produce negative elapsed times. In production use `System.nanoTime()` for elapsed-time arithmetic (it is monotonic within one JVM), and inject it through `TimeSource` as here.

## Failure walkthroughs

**The application restarts.** In-memory state is lost and every client gets a fresh budget. For most APIs this is harmless; for strict quotas (a paid plan with 10,000 calls a month) the counts must live in durable shared storage, not in the process.

**The fleet scales from 1 to 10 servers.** Each server enforces 100 per minute on its own, so a client spread across all ten by the load balancer gets up to 1,000. The options are to divide the limit by the number of servers (approximate, and wrong whenever the load balancer is uneven or servers come and go), to use sticky routing by client (fragile), or to keep the state in a shared store with atomic operations — the subject of [[d10-rate-limiter]] and [[c10-rate-limit-atomicity]].

**The shared store goes down** (in the distributed version). The limiter must choose: **fail open** (allow everything, protecting availability but not the backend) or **fail closed** (reject everything, protecting the backend but causing an outage). Most public APIs fail open with a local fallback limiter, because a broken limiter should not become the outage.

**A client ignores 429s.** Rejections are cheap but not free: each one still costs a connection and a map lookup. Persistent abusers are blocked earlier — at a gateway, a firewall or a content delivery network edge — so that the application never sees them.

## Extending the design

| Extension | Change |
|---|---|
| Weighted cost (`tryAcquire(key, cost)`) | Add `cost` to `decide`; token bucket subtracts `cost` tokens; windows add `cost` to counts |
| Different limits per plan | Configuration keyed by plan; a registry of limiters, one per plan |
| Several limits at once (10/s and 1,000/day) | A composite limiter that asks each in turn and allows only if all allow — careful to not consume from the first when the second denies |
| Blocking acquire for internal callers | `acquire(key)` that waits `retryAfterMillis` and tries again; useful for clients throttling themselves |
| Per-endpoint limits | Key = client + endpoint |
| Metrics | Count allowed and denied per key prefix; alert on sudden denial spikes |
| Distributed | Replace the state map with a remote store and make `decide` a single atomic script — see [[d10-rate-limit-algorithms]] and [[d10-rate-limit-distributed-state]] |

## In real systems

Rate limiting sits at several layers at once. API gateways and reverse proxies limit per client before traffic reaches an application, using algorithms in the same families (NGINX's `limit_req`, for example, is documented as a leaky-bucket method). Inside services, libraries such as Guava's `RateLimiter` (a smoothed token-bucket design that callers can block on) and Resilience4j's `RateLimiter` limit outgoing calls to protect *other* systems. Across a fleet, shared counters in Redis with atomic scripts are the common pattern ([[c10-token-bucket-redis]], [[c10-sliding-window-redis]]).

Cloud provider APIs publish their limits and return 429 or a throttling error with a hint of when to retry, and their SDKs retry with exponential backoff automatically — the client half of the same contract.

## Trade-offs and alternatives

| Decision | Choice here | Alternative | When the alternative wins |
|---|---|---|---|
| Algorithm placement | Subclasses of a template base | Separate strategy objects holding no state, with state passed in | When state must live outside the process (the strategy becomes a script) |
| Locking | Per-key monitor | Atomic compare-and-set | Profiling shows lock contention on hot keys |
| Time | Injected `TimeSource` | `System.currentTimeMillis()` inline | Never — it makes tests nondeterministic and risks clock jumps |
| Memory control | Idle eviction | Bounded LRU map of keys | Hostile traffic with millions of one-off keys where a hard cap matters more than accuracy |
| HTTP mapping | Decorator around handlers | Limiter calls inside each controller | Never for more than one endpoint |
| Scope | One process | Shared store across servers | Any multi-server deployment with a strict quota |

## Common mistakes

**Check-then-act without a lock.** The overshoot is small in tests and large under real bursts.

**Unbounded key maps.** Every IP ever seen stays in memory.

**Calling `System.currentTimeMillis()` directly.** Tests become timing-dependent, and wall-clock jumps corrupt elapsed-time arithmetic.

**Treating the token bucket as "N per window".** It is "rate R with bursts up to B". Its worst-case count in one window is about B + R × window.

**Losing fractional tokens.** Setting `lastRefill = now` after adding whole tokens throws away the partial token each call; under steady traffic the effective rate falls below the configured rate.

**Forgetting the client contract.** A denial without `Retry-After` invites clients to retry immediately, which multiplies the load.

**Limiting only at the application.** Abusive traffic should be stopped as early as possible; the in-process limiter is the last line, not the only one.

> [!MISTAKE] Per-server limits in a fleet
> "Each server allows 100 a minute" is not a 100-per-minute limit once there are ten servers. If the interviewer mentions multiple instances, say so before they do, and describe the shared-store design.

## Interview perspective

A rate-limiter LLD round usually spends five minutes on requirements (what is a key, which algorithm, bursts, response), ten on the interface and class diagram, fifteen implementing one or two algorithms with a fake clock, and the remainder on concurrency, memory and the distributed extension.

> [!INTERVIEW] What a strong answer sounds like
> "`RateLimiter.tryAcquire(key)` returns allowed, remaining and retry-after. A base class stores one state per key in a `ConcurrentHashMap` and locks that state while a subclass decides, so every algorithm is atomic per key and different keys never contend. I'd default to a token bucket for APIs — it caps the rate and tolerates bursts — and use a sliding log for small exact limits like logins. Fixed windows can admit twice the limit at a boundary. Time is injected for tests and should be monotonic. Idle keys are evicted after at least one window. Across servers the state moves to a shared store with an atomic script, and I'd fail open with a local fallback."

Questions you will hear:

- **Compare fixed window, sliding window and token bucket.** Use the boundary-burst example; state memory and accuracy.
- **Implement a token bucket.** Capacity, refill rate, lazy refill on each call, partial-token handling.
- **How do you make it thread-safe?** Name the race; per-key lock or compare-and-set.
- **How do you test it?** Injected clock; scripted traces like the comparison above; a concurrency test with a frozen clock.
- **What happens with millions of keys?** Eviction, memory estimate, cheaper algorithms.
- **How does this work across ten servers?** Shared store, atomic operations, fail open or closed.
- **What should the client receive?** 429, `Retry-After`, optionally remaining-budget headers.

## Practice

### Exercise 1 (easy): weighted requests

Add `tryAcquire(String key, long cost)` so that a bulk export can cost 10 units. Implement it for the token bucket.

> [!HINT] Hint
> The base class's `tryAcquire(key)` can call the new method with cost 1. In `decide`, compare tokens with `cost`, not with zero.

> [!HINT] Solution
> Change the abstract method to `decide(S state, long now, long cost)` and add `public final Decision tryAcquire(String key, long cost)` with the same body as before, passing `cost`; make `tryAcquire(key)` call it with 1. In `TokenBucket.decide`, after refilling: `if (s.tokens >= cost) { s.tokens -= cost; return Decision.allow(s.tokens); }`, otherwise deny with a wait of `(cost - s.tokens - 1) * millisPerToken + (s.lastRefill + millisPerToken - now)` — the time to earn the missing tokens. Reject `cost > capacity` up front with an exception, because such a request could never succeed. Test: capacity 10, one request of cost 10 allowed, a following request of cost 1 denied with a wait of one token interval.

### Exercise 2 (medium): a composite of two limits

Enforce "10 per second **and** 1,000 per day" for each key. A request must count against both only if both allow it.

> [!HINT] Hint
> Asking the first limiter consumes a unit if it says yes. You need either a way to peek without consuming, or a way to give the unit back.

> [!HINT] Solution
> Add `boolean wouldAllow(S state, long now, long cost)` (a side-effect-free check) and `void consume(S state, long cost)` to each algorithm. A `CompositeLimiter` holding limiters A and B, for one key, must take both state locks in a fixed order (always A's then B's, to avoid deadlock), then check `wouldAllow` on both and `consume` on both only if both pass. The retry delay on denial is the larger of the two limiters' delays. A simpler alternative is "acquire A, then B; if B denies, refund A", which needs a `refund` method and allows a brief window where A's budget looks lower than it is — acceptable for most APIs, and easier to explain in an interview.

### Exercise 3 (hard): lock-free token bucket

Implement the token bucket's per-key state as an `AtomicLong` that packs the token count and the last refill time, and update it with a compare-and-set loop. Show that the 8-thread test still allows exactly 100.

> [!HINT] Hint
> With a capacity below 2^16, 16 bits hold the token count and the remaining 48 bits can hold a millisecond timestamp relative to the limiter's start time. Each attempt reads the packed value, computes the new state as a pure function, and retries if `compareAndSet` fails.

> [!HINT] Solution
> Pack as `(lastRefill << 16) | tokens` where `lastRefill` is milliseconds since the limiter was created (48 bits covers about 8,900 years). The loop: `while (true) { long old = state.get(); long tokens = old & 0xFFFF, last = old >>> 16; long now = time.millis() - epoch; long earned = (now - last) / millisPerToken; if (earned > 0) { tokens = Math.min(capacity, tokens + earned); last = (tokens == capacity) ? now : last + earned * millisPerToken; } if (tokens == 0) return Decision.deny(last + millisPerToken - now); long next = (last << 16) | (tokens - 1); if (state.compareAndSet(old, next)) return Decision.allow(tokens - 1); }`. Because the new value is computed from `old` and installed only if `old` is still current, two threads cannot both spend the last token: the second `compareAndSet` fails, it re-reads `tokens = 0`, and it denies. Running the 8 × 1,000 test with a frozen clock gives exactly 100 allowed, as with locks. Measure both versions under contention before choosing; the lock is simpler and often fast enough.

## Quick revision {#quick-revision}

- Interface: `tryAcquire(key)` → `Decision(allowed, remaining, retryAfterMillis)`. Decorator maps denial to 429 + `Retry-After` (seconds, rounded up).
- Structure: `KeyedLimiter` template (ConcurrentHashMap of per-key state, lock per state, `final tryAcquire`) + algorithm subclasses + factory from config + injected `TimeSource`.
- Fixed window: count per window number; O(1); up to 2× limit across a boundary.
- Sliding log: timestamps in the last window; exact; memory ∝ limit.
- Sliding counter: previous × overlap fraction + current; O(1); approximate when traffic is bunched.
- Token bucket: capacity B, refill rate R, lazy refill, keep partial tokens; bursts up to B; worst window ≈ B + R × window.
- Leaky bucket: queue drained at a fixed rate — a shaper, not an admit/reject limiter.
- Concurrency: check-then-act race; per-key lock or CAS loop; read time once; monotonic clock.
- Memory: evict idle keys after at least one window; estimate keys × bytes per state.
- Fleet: per-server limits multiply; shared store with atomic scripts; fail open with a local fallback.

## Key takeaways {#key-takeaways}

- A rate limiter is a small interface over interchangeable algorithms; the design challenge is in the edges — bursts, races, memory and time.
- The four algorithms trade accuracy, burst tolerance and memory differently, and the comparison trace shows those differences concretely.
- Making every decision atomic per key, with independent keys, is what keeps a limiter correct under real concurrency.
- Injecting time makes the behaviour testable to the millisecond and protects it from clock jumps.
- Idle-key eviction and per-key state size decide whether the limiter survives millions of clients.
- An in-process limiter is exact only for one process; sharing a quota across servers is a distributed-systems problem with its own failure choices.
