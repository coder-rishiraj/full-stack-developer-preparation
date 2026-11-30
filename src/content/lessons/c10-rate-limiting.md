---
summary: How to cap the number of requests a client can make using Redis as a shared counter — fixed windows, sliding windows, token and leaky buckets — and how to make each check atomic with INCR and Lua so it stays correct under concurrency.
difficulty: intermediate
minutes: 60
objectives:
  - Explain why a rate limiter in a multi-instance service needs shared state such as Redis
  - Implement a fixed window counter with INCR and EXPIRE and explain its boundary burst
  - Compare sliding window logs, sliding window counters, token buckets and leaky buckets on accuracy, memory and burst behaviour
  - Design an atomic rate-limit check with a Lua script and justify why separate commands race
  - Choose a key dimension, response format and fail-open or fail-closed policy for a real API
---

## Introduction

An API that anyone can call will sooner or later be called too often. A scraper loops over every product page, a mobile app with a retry bug sends the same request a hundred times a second, an attacker tries ten thousand passwords against one account, or a flash sale brings a hundred times the usual traffic in a minute. Each of these can exhaust the database, the thread pool or a paid third-party quota, and the cost lands on every other user.

A **rate limiter** caps how many requests a client may make in a period of time — for example, 100 requests per minute per API key. Requests within the limit go through; requests above it are rejected immediately, usually with HTTP status `429 Too Many Requests`, before any expensive work is done. Rate limits protect downstream dependencies, enforce plan tiers (a free plan gets 100 requests per minute, a paid plan 10,000), slow down brute-force attacks, and make sure one noisy client cannot starve the rest.

Counting requests sounds trivial, and inside a single process it nearly is. The difficulty is that real services run on many instances behind a load balancer. If each instance counts on its own, a client whose requests are spread across 10 instances gets 10 times the limit. The instances need one shared counter that every one of them can update quickly and atomically. Redis fits that job well: it keeps data in memory, answers in well under a millisecond on a local network, executes each command atomically, and supports expiring keys, sorted sets and server-side Lua scripts.

This lesson teaches the four common algorithms and how each maps onto Redis, then the part that most hand-written limiters get wrong: making the check-and-update atomic.

## Before you start

- **Redis strings, counters and expiry** — `INCR`, `EXPIRE`, `TTL`. See [[c10-strings]] and [[c10-expire-commands]].
- **Sorted sets** — members ordered by a numeric score, used here for timestamps. See [[c10-sorted-sets]].
- **Race conditions** — why read-then-write sequences break under concurrency. See [[c3-race-conditions]].
- **Lua scripting in Redis** — helpful but taught as needed here; the full treatment is in [[c10-lua-scripting]].

## The intuition

Picture a nightclub that may hold only 100 people. One way to enforce it is a clicker at the door that is reset every hour on the hour: easy, but at 10:59 and 11:00 two full groups can enter back to back. Another is a guest list with arrival times, where the bouncer crosses off anyone who arrived more than an hour ago before deciding: exact, but the list gets long. A third is a jar of wristbands that a staff member refills at a steady rate of one every 36 seconds, up to a maximum of 100 in the jar: anyone who finds a wristband can enter, so a crowd can come in at once if the jar is full, but over time entry can never exceed the refill rate.

Those are the fixed window, the sliding window log and the token bucket. Each makes a different trade between simplicity, memory and how bursts are treated. And with several doors (several app instances), all bouncers must share the same clicker, list or jar — that shared object is the Redis key.

The analogy breaks down in one place: a real bouncer handles one guest at a time. Redis receives requests from many instances at once, so "look at the jar, then take a wristband" must happen as one indivisible step, or two instances can both see the last wristband and both take it.

## Where a rate limiter sits

```mermaid title="Rate-limit check in front of the handler"
sequenceDiagram
  participant C as Client
  participant A as App instance
  participant R as Redis
  participant D as Database
  C->>A: GET /api/orders
  A->>R: atomic check for key rl:user:42
  R-->>A: allowed, 37 remaining
  A->>D: query
  D-->>A: rows
  A-->>C: 200 OK
  C->>A: GET /api/orders (101st this minute)
  A->>R: atomic check for key rl:user:42
  R-->>A: denied, retry in 18 s
  A-->>C: 429 Too Many Requests, Retry-After 18
```

The check runs before the handler, typically in a servlet filter, a Spring `HandlerInterceptor` or an API gateway, so a rejected request costs one Redis round trip and nothing else.

Three design decisions come before any algorithm:

**What is the key?** The **dimension** is what you count per: API key, user id, IP address, tenant, endpoint, or a combination such as `rl:login:{ip}` and `rl:login:{username}`. API keys and user ids are the most reliable. IP addresses are the only option for anonymous traffic, but many users can share one IP behind a corporate network or mobile carrier NAT, and one attacker can rotate through many IPs, so IP limits should be generous and backed by other signals.

**What does a rejection look like?** Return `429 Too Many Requests` and a `Retry-After` header (seconds until a retry can succeed, defined in RFC 9110). Many APIs also return headers with the limit and the remaining quota; the names vary (`X-RateLimit-Remaining` is a common convention, and an IETF draft defines `RateLimit` and `RateLimit-Policy` headers), so document whichever you use.

**What happens when Redis is down?** **Fail-open** lets every request through, keeping the product available but unprotected. **Fail-closed** rejects requests, keeping the backend protected but making a Redis outage a full outage. Read APIs usually fail open with a short timeout; login and payment endpoints, where the limit is a security control, often fail closed or fall back to a coarse in-process limit. It is a product decision, and it should be made deliberately rather than left to whatever exception a Redis client throws.

Limits are also usually **layered**: a CDN or Web Application Firewall (WAF) drops floods at the edge, the API gateway enforces per-key plan limits, individual services protect expensive endpoints, and a connection pool caps what reaches the database. Redis-based limiting usually lives at the gateway and service layers.

## Fixed Window Counters {#c10-fixed-window}

A **fixed window counter** divides time into consecutive windows of equal length — for example, each calendar minute — and keeps one counter per client per window. Each request increments the counter for the current window; if the new value is above the limit, the request is rejected. When the next window starts, a new counter starts at zero.

In Redis, the window number becomes part of the key. With a 60-second window, the window number is the Unix time in seconds divided by 60, rounded down. Request at Unix time `1700000035` belongs to window `28333333`, so the key is `rl:alice:28333333`.

```text title="redis-cli"
127.0.0.1:6379> INCR rl:alice:28333333
(integer) 1
127.0.0.1:6379> EXPIRE rl:alice:28333333 60
(integer) 1
127.0.0.1:6379> INCR rl:alice:28333333
(integer) 2
127.0.0.1:6379> TTL rl:alice:28333333
(integer) 57
```

`INCR` creates the key with value 0 if it does not exist and then adds one, returning the new value in the same atomic step. That return value is the whole trick: the application never reads the counter separately, so two instances incrementing at the same moment get 1 and 2, never 1 and 1. The `EXPIRE` exists only for cleanup. Old windows are never read again because the key name changes each minute, but without a time to live (TTL) each one would stay in memory forever.

Here is the logic as a self-contained Java program, with a `HashMap` standing in for Redis so it can run anywhere. `merge(key, 1L, Long::sum)` behaves like `INCR`: it creates the counter at 1 or adds one, and returns the new value.

```java title="FixedWindowDemo.java"
import java.util.HashMap;
import java.util.Map;

public class FixedWindowDemo {
    // Stands in for Redis: key -> counter. Expiry is ignored because each
    // window gets its own key and old keys are never read again.
    static final Map<String, Long> store = new HashMap<>();
    static final int LIMIT = 5;
    static final long WINDOW_SECONDS = 60;

    static boolean allow(String user, long nowSeconds) {
        long window = nowSeconds / WINDOW_SECONDS;
        String key = "rl:" + user + ":" + window;
        long count = store.merge(key, 1L, Long::sum); // like INCR
        return count <= LIMIT;
    }

    public static void main(String[] args) {
        long[] times = {10, 20, 55, 56, 57, 58, 59, 60, 61, 62, 63, 64, 65};
        for (long t : times) {
            System.out.printf("t=%3ds window=%d -> %s%n",
                t, t / WINDOW_SECONDS, allow("alice", t) ? "allow" : "429");
        }
    }
}
```

```output
t= 10s window=0 -> allow
t= 20s window=0 -> allow
t= 55s window=0 -> allow
t= 56s window=0 -> allow
t= 57s window=0 -> allow
t= 58s window=0 -> 429
t= 59s window=0 -> 429
t= 60s window=1 -> allow
t= 61s window=1 -> allow
t= 62s window=1 -> allow
t= 63s window=1 -> allow
t= 64s window=1 -> allow
t= 65s window=1 -> 429
```

The limit is 5 per minute, and within each window it holds exactly. But look at seconds 55 to 64: eight requests were allowed in ten seconds, because three fell at the end of window 0 and five at the start of window 1. This is the **boundary burst**. In the worst case a client can send the full limit in the last instant of one window and the full limit again in the first instant of the next, getting **twice the limit in a moment**. For "100 requests per minute to a read API" this rarely matters. For "5 password attempts per minute" or "10 SMS messages per hour", doubling at the boundary can matter a great deal.

Rejected requests also increment the counter in this version. That is usually what you want — a client hammering the endpoint keeps its counter high — and it means the counter can go well above the limit, which is harmless.

**Why it is popular anyway.** It uses one small key per client per window, one or two commands per request, and is easy to reason about and to explain to customers ("100 per calendar minute"). The `Retry-After` value is easy too: the seconds left until the window ends, which `TTL` returns.

**Choosing the window alignment.** Windows aligned to the clock (every key resets at :00) make every client's quota reset at the same instant, which can cause a synchronised spike of retries at the top of each minute. An alternative is to start a client's window at its first request: `SET rl:alice 0 EX 60 NX` then `INCR`, so the key expires 60 seconds after the client's first request rather than on the minute. This spreads resets out but still has the boundary burst between one client window and the next.

The `INCR` followed by a separate `EXPIRE` shown above has a subtle failure: if the application crashes or loses its connection between the two commands, the key has no TTL. For a per-window key that only leaks memory; for a key that does not include the window number it **locks the client out forever**, because the counter never resets. The fix is covered in [the atomicity section](#c10-rate-limit-atomicity).

## Sliding Window Patterns {#c10-sliding-window-redis}

A **sliding window** limiter asks a better question than "how many requests in this calendar minute?". It asks "how many requests in the 60 seconds ending now?". The window moves with every request, so there is no boundary for a burst to exploit. There are two common ways to implement it with Redis: an exact log and an approximate counter.

### Sliding window log

The **sliding window log** stores a timestamp for every accepted request in a sorted set, using the timestamp as the score. To decide on a new request at time `now`:

1. Remove every entry with a score at or below `now - window` — those requests have slid out of the window.
2. Count what remains.
3. If the count is below the limit, add the new request's timestamp and allow it; otherwise reject.

```text title="redis-cli (limit 5 per 60 000 ms, now = 1700000061000)"
127.0.0.1:6379> ZREMRANGEBYSCORE rl:log:alice -inf 1700000001000
(integer) 2
127.0.0.1:6379> ZCARD rl:log:alice
(integer) 3
127.0.0.1:6379> ZADD rl:log:alice 1700000061000 1700000061000-7f3a
(integer) 1
127.0.0.1:6379> PEXPIRE rl:log:alice 60000
(integer) 1
```

Sorted set members must be unique, so two requests in the same millisecond with the member `1700000061000` would collapse into one. Appending a random suffix or a request id to the member (as above) keeps them distinct while the score stays the timestamp. The `PEXPIRE` lets an idle client's set disappear once it has been quiet for a full window.

The log is exact, but its memory grows with the limit: a limit of 10,000 per hour stores up to 10,000 members per client, roughly tens of bytes each in a sorted set. For small limits (login attempts, OTP requests) that is fine. For high-volume API limits across a million clients it is not.

### Sliding window counter

The **sliding window counter** approximates the sliding window using just two fixed-window counters: the previous window and the current one. It assumes requests in the previous window were spread evenly, and counts the fraction of the previous window that still overlaps the sliding window:

```text
estimate = previousCount × (1 − elapsedFractionOfCurrentWindow) + currentCount
```

Twenty seconds into a minute, the sliding window covers the last 40 seconds of the previous minute and the first 20 of this one, so it counts two-thirds of the previous count plus all of the current count. In Redis this is two `GET`s of keys such as `rl:alice:28333332` and `rl:alice:28333333` plus an `INCR` of the current one — the memory of a fixed window with most of the accuracy of a log. Cloudflare has described using this approach at scale and reported that the approximation error was very small for real traffic.

The program below runs both sliding algorithms on the same requests (limit 5 per 60 seconds). Plain Java structures stand in for Redis: an `ArrayDeque` for the sorted set, and two numbers for the two counters.

```java title="SlidingDemo.java"
import java.util.ArrayDeque;
import java.util.Deque;

public class SlidingDemo {
    static final int LIMIT = 5;
    static final long WINDOW = 60;

    // Sliding log: keep the timestamp of every accepted request.
    static final Deque<Long> log = new ArrayDeque<>();

    static boolean allowLog(long now) {
        while (!log.isEmpty() && log.peekFirst() <= now - WINDOW) {
            log.pollFirst();                 // like ZREMRANGEBYSCORE
        }
        if (log.size() < LIMIT) {            // like ZCARD
            log.addLast(now);                // like ZADD
            return true;
        }
        return false;
    }

    // Sliding window counter: two fixed-window counts, weighted.
    static long prevCount = 0, currCount = 0, currWindow = -1;

    static boolean allowCounter(long now) {
        long w = now / WINDOW;
        if (w != currWindow) {
            prevCount = (w == currWindow + 1) ? currCount : 0;
            currCount = 0;
            currWindow = w;
        }
        double elapsed = (now % WINDOW) / (double) WINDOW;
        double estimate = prevCount * (1 - elapsed) + currCount;
        if (estimate < LIMIT) {
            currCount++;
            return true;
        }
        return false;
    }

    public static void main(String[] args) {
        long[] times = {10, 20, 55, 56, 57, 58, 59, 60, 61, 62, 75, 90};
        System.out.println("   t  log   counter");
        for (long t : times) {
            boolean a = allowLog(t);
            boolean b = allowCounter(t);
            System.out.printf("%4d  %-5s %s%n", t, a ? "allow" : "429", b ? "allow" : "429");
        }
    }
}
```

```output
   t  log   counter
  10  allow allow
  20  allow allow
  55  allow allow
  56  allow allow
  57  allow allow
  58  429   429
  59  429   429
  60  429   429
  61  429   allow
  62  429   429
  75  allow allow
  90  allow allow
```

Compare this with the fixed window: at `t=60` the fixed window reset and allowed five more requests immediately; both sliding algorithms refuse, because five requests already happened in the preceding 60 seconds. The log keeps refusing until `t=75`, when the request from `t=10` has slid out. The counter lets one request through at `t=61`: its estimate is `5 × 59/60 + 0 ≈ 4.92`, just under 5, because it assumes the previous window's five requests were spread across the minute when in fact they were bunched at its end. That is the approximation in action — it can over- or under-count slightly when traffic is uneven, but it never allows anything like the fixed window's doubling.

| | Fixed window | Sliding log | Sliding counter |
|---|---|---|---|
| Redis structure | one string per window | one sorted set | two strings |
| Memory per client | O(1) | O(limit) | O(1) |
| Accuracy | exact per window, 2× at boundaries | exact | approximate |
| Typical use | coarse API quotas | small, strict limits (login, OTP) | high-volume API limits |

Both sliding algorithms do several commands per decision (remove, count, add; or read two keys, increment one). Running them as separate commands from the application creates a race, which is why production implementations wrap them in a Lua script.

## Token Bucket / Leaky Bucket {#c10-token-bucket-redis}

Window algorithms answer "how many requests in the last N seconds?". Bucket algorithms model a **rate** directly, and give explicit control over bursts.

### Token bucket

A **token bucket** holds up to `capacity` tokens and is refilled at a steady `rate` (tokens per second). Each request takes one token; if none is available, the request is rejected. A full bucket lets a client send `capacity` requests at once — a **controlled burst** — after which it is held to the refill rate. Two numbers describe the limit, and they mean different things: `rate` is the long-term average, `capacity` is how much burst is tolerated.

Nobody actually adds tokens on a timer. Instead the bucket stores two values — the token count and the time of the last refill — and every request first computes how many tokens accumulated since then. This is **lazy refill**, and it is what makes the token bucket cheap: one small record per client, updated only when that client makes a request.

```java title="TokenBucketDemo.java"
public class TokenBucketDemo {
    static final double CAPACITY = 5;        // largest burst
    static final double RATE = 1.0;          // tokens added per second

    static double tokens = CAPACITY;
    static double lastRefill = 0;

    static boolean allow(double now) {
        // Refill lazily: add what accumulated since the last call.
        tokens = Math.min(CAPACITY, tokens + (now - lastRefill) * RATE);
        lastRefill = now;
        if (tokens >= 1) {
            tokens -= 1;
            return true;
        }
        return false;
    }

    public static void main(String[] args) {
        double[] times = {0, 0, 0, 0, 0, 0, 0.5, 1.0, 1.5, 2.0, 10.0, 10.0};
        for (double t : times) {
            boolean ok = allow(t);
            System.out.printf("t=%4.1f %-5s tokens left=%.1f%n", t, ok ? "allow" : "429", tokens);
        }
    }
}
```

```output
t= 0.0 allow tokens left=4.0
t= 0.0 allow tokens left=3.0
t= 0.0 allow tokens left=2.0
t= 0.0 allow tokens left=1.0
t= 0.0 allow tokens left=0.0
t= 0.0 429   tokens left=0.0
t= 0.5 429   tokens left=0.5
t= 1.0 allow tokens left=0.0
t= 1.5 429   tokens left=0.5
t= 2.0 allow tokens left=0.0
t=10.0 allow tokens left=4.0
t=10.0 allow tokens left=3.0
```

Five requests at `t=0` drain the full bucket; the sixth is rejected. Half a second later only half a token has accumulated, so the request is still rejected; at `t=1.0` there is a whole token again. After eight idle seconds the bucket is full again (capped at 5, not 8 — the cap is what stops an idle client from saving up an unlimited burst). The `Retry-After` value falls out of the state: `(1 − tokens) / rate` seconds until the next token.

In Redis the state goes in a hash, `HSET rl:tb:alice tokens 4 ts 1700000000.000`, and the read-refill-take-write sequence must run atomically, so it is written as a Lua script (shown in the next section). Give the hash a TTL of about the time it takes to refill completely (`capacity / rate`), since an expired bucket is equivalent to a full one.

### Leaky bucket

A **leaky bucket** turns it around: requests are poured into a bucket that leaks (is processed) at a constant rate. If the bucket is full, new requests overflow and are rejected. There are two forms. As a **queue**, requests really wait and are released at a steady rate — useful when a downstream system needs smooth traffic, such as a payment provider that allows exactly 10 calls per second. As a **meter**, nothing waits: the bucket is a counter that drains with time, and a request is rejected if adding it would overflow. The meter form is mathematically the same as a token bucket seen from the other side (the "water level" is `capacity − tokens`).

The **Generic Cell Rate Algorithm (GCRA)** is a compact implementation of the meter form that stores a single timestamp per client — the "theoretical arrival time" of the next request — instead of a count and a timestamp. The `redis-cell` module implements it as a single command, `CL.THROTTLE`, and several limiter libraries implement GCRA in Lua.

| | Token bucket | Leaky bucket (queue) |
|---|---|---|
| Bursts | allowed up to capacity | smoothed away — output is constant |
| Rejected or delayed? | rejected | delayed until the queue is full, then rejected |
| State in Redis | hash: tokens and timestamp | list or stream of waiting requests, or a level and timestamp |
| Good for | public APIs where short bursts are normal | protecting a downstream with a strict rate |

Token buckets are the most common choice for API limits: AWS API Gateway, for example, describes its throttling as a token bucket with a steady-state rate and a burst size.

## Atomicity with INCR & Lua {#c10-rate-limit-atomicity}

A rate-limit decision reads state, decides, and writes new state. When that sequence is split across several commands sent separately by many app instances, other instances' commands can run in between, and the limiter lets through more than it should. **Atomicity** here means the whole check-and-update runs as one indivisible step that no other client can observe half-done. Redis gives three tools for it, in order of preference: single atomic commands, Lua scripts, and (less usefully) `MULTI`/`EXEC` transactions.

### The race in a read-then-write limiter

Suppose a limiter does `GET` the counter, compares it with the limit, then `SET` it to count + 1. Two instances handle requests for the same user, whose counter is at 99 with a limit of 100:

| Step | Instance A | Instance B | Counter in Redis |
|---|---|---|---|
| 1 | `GET` → 99 | | 99 |
| 2 | | `GET` → 99 | 99 |
| 3 | 99 < 100, allow; `SET 100` | | 100 |
| 4 | | 99 < 100, allow; `SET 100` | 100 |

Both requests were allowed and the counter shows 100 — one request was lost entirely. Under heavy concurrency, a limit of 100 can let through many more.

### Single commands: INCR

Redis executes each command to completion before starting the next — its command execution is single-threaded (see [[c10-single-threaded-event-loop]]). `INCR` reads, adds and writes inside one command, and returns the new value. Decide on the *returned* value and the race disappears: the two instances above would get 100 and 101, and the second would be rejected. That is why the fixed window is written as `INCR` first, compare afterwards.

The remaining gap is the TTL. `INCR` then `EXPIRE` is two commands, and a crash between them leaves a key with no expiry. Options, from simplest:

- Include the window number in the key, so a missing TTL only leaks memory and never blocks anyone.
- Send both in a `MULTI`/`EXEC` transaction or pipeline them, which makes it very unlikely that one runs without the other. `MULTI`/`EXEC` guarantees the queued commands run together without interleaving, but cannot branch on a result in between (see [[c10-multi-exec]]).
- On Redis 7.0 or later, `EXPIRE key 60 NX` sets the TTL only if the key has none, so it is safe to send on every request.
- Use a Lua script, which handles every case.

### Lua scripts

A Lua script sent with `EVAL` (or `EVALSHA`, by its SHA-1 hash after `SCRIPT LOAD`) runs on the Redis server, and Redis runs nothing else while it executes. Inside it, `redis.call` issues commands and plain Lua does the arithmetic and branching. Any multi-step algorithm becomes atomic:

```lua title="fixed_window.lua"
-- KEYS[1] = counter key, ARGV[1] = limit, ARGV[2] = window seconds
local count = redis.call('INCR', KEYS[1])
if count == 1 then
  redis.call('EXPIRE', KEYS[1], ARGV[2])
end
if count > tonumber(ARGV[1]) then
  return {0, redis.call('TTL', KEYS[1])}   -- denied, seconds to retry
end
return {1, tonumber(ARGV[1]) - count}      -- allowed, remaining
```

The sliding window log as one script:

```lua title="sliding_log.lua"
-- KEYS[1] = zset, ARGV[1] = now ms, ARGV[2] = window ms,
-- ARGV[3] = limit, ARGV[4] = unique member for this request
local now, window, limit = tonumber(ARGV[1]), tonumber(ARGV[2]), tonumber(ARGV[3])
redis.call('ZREMRANGEBYSCORE', KEYS[1], '-inf', now - window)
if redis.call('ZCARD', KEYS[1]) < limit then
  redis.call('ZADD', KEYS[1], now, ARGV[4])
  redis.call('PEXPIRE', KEYS[1], window)
  return 1
end
return 0
```

And the token bucket:

```lua title="token_bucket.lua"
-- KEYS[1] = hash, ARGV[1] = capacity, ARGV[2] = refill per second,
-- ARGV[3] = now in seconds (may be fractional)
local capacity, rate, now = tonumber(ARGV[1]), tonumber(ARGV[2]), tonumber(ARGV[3])
local state = redis.call('HMGET', KEYS[1], 'tokens', 'ts')
local tokens = tonumber(state[1]) or capacity
local ts = tonumber(state[2]) or now
tokens = math.min(capacity, tokens + math.max(0, now - ts) * rate)
local allowed = 0
if tokens >= 1 then
  tokens = tokens - 1
  allowed = 1
end
redis.call('HSET', KEYS[1], 'tokens', tostring(tokens), 'ts', tostring(now))
redis.call('EXPIRE', KEYS[1], math.ceil(capacity / rate) + 1)
return allowed
```

Three details in these scripts are deliberate. Every key the script touches is passed in `KEYS`, not built inside the script — Redis Cluster uses the declared keys to route the script to the right node, and all keys of one script must hash to the same slot. Numbers are converted with `tostring` before being stored, because Lua numbers returned to Redis as replies are truncated to integers, while stored strings keep the fraction. And `math.max(0, now - ts)` guards against a caller whose clock is behind the last caller's.

That last point raises the **clock question**. If each app instance passes its own `now`, clock skew between instances makes buckets refill slightly too fast or too slow. The alternative is to read the server's clock inside the script with `redis.call('TIME')`, so every decision uses one clock. Since Redis 5 scripts replicate their effects rather than the script text, which allows this; on older versions, calling `TIME` before a write was rejected. Either approach is reasonable as long as all instances' clocks are synchronised with NTP.

Calling a script from Spring Data Redis:

```java title="RedisRateLimiter.java (fragment, inside a Spring bean)"
private static final RedisScript<Long> SCRIPT =
    RedisScript.of(new ClassPathResource("sliding_log.lua"), Long.class);

public boolean allow(String userId) {
    long now = System.currentTimeMillis();
    Long ok = redisTemplate.execute(SCRIPT,
        List.of("rl:log:" + userId),
        String.valueOf(now), "60000", "5", now + "-" + UUID.randomUUID());
    return Long.valueOf(1).equals(ok);
}
```

Spring's `execute` sends `EVALSHA` first and falls back to `EVAL` if the server does not have the script cached, so the script body crosses the network only once per server.

**Keep scripts short.** While a script runs, Redis serves no one else. A script that loops over thousands of entries stalls every client of that Redis instance. Rate-limit scripts touch one or two keys and run in microseconds, which is fine. On Redis 7.0+, the same code can be registered as a **function** with `FUNCTION LOAD` so it survives restarts and does not need re-sending; the atomicity guarantees are the same.

> [!MISTAKE] Checking and incrementing in separate round trips
> `if (redis.get(key) < limit) redis.incr(key);` races exactly like the table above, even though each command is atomic on its own. Atomicity of single commands does not compose. Decide on the value `INCR` returns, or move the whole decision into a Lua script.

## How it works internally

Each algorithm reduces to a small amount of state per key, and the cost of a decision is one network round trip plus a few microseconds of server work. At 50,000 requests per second, a fixed window limiter is 50,000 `EVALSHA` calls per second, comfortably within one Redis instance's capacity. Memory is dominated by the number of active clients: a million active keys of a few dozen bytes each is tens of megabytes for counters and buckets, but a sliding log with a limit of 1,000 can be a thousand times that.

**Replication** does not help correctness here. Writes go to the primary; if it fails over to a replica that had not yet received the last few increments (replication is asynchronous), some counters reset slightly low and a few extra requests pass. For rate limiting this is almost always acceptable, which is one reason Redis is a good fit — a limiter needs to be fast and approximately right, not perfectly durable. Persistence is usually unnecessary for limiter keys for the same reason.

In **Redis Cluster**, keys are spread across nodes by hash slot, so different clients' keys land on different nodes and load spreads naturally. A single hot key (a global limit for the whole service) lives on one node; if that becomes a bottleneck, split the global limit into N sub-keys, each allowing limit/N, and pick one at random per request.

## In real systems

API gateways such as Spring Cloud Gateway ship a Redis rate limiter (`RequestRateLimiter` with `RedisRateLimiter`) that implements a token bucket in Lua, configured with `replenishRate`, `burstCapacity` and a key resolver bean. Libraries such as Bucket4j offer token buckets backed by Redis through Lettuce, Redisson or Jedis. Kong, Envoy and NGINX offer equivalent plugins. The usual production setup combines a per-key token bucket at the gateway for plan limits, sliding-log limits on login and password-reset endpoints, and a global concurrency or rate limit in front of fragile dependencies.

A ticket-sale site might allow each user 5 purchase attempts per minute with a sliding log at the gateway, returning 429 on the sixth, while the inventory service separately allows the database 1,000 writes per second globally. The first protects fairness between users; the second protects the database from the sum of all users. The system-design view of the same problem, including limiter placement across regions, is in [[d10-rate-limiter]].

## Trade-offs and alternatives

A Redis limiter adds a network hop and a dependency to every request. For a single-instance service, an in-memory limiter (Guava's `RateLimiter`, Resilience4j's `RateLimiter`, Bucket4j without a backend) is simpler and faster. For many instances, a common compromise is a **local limiter per instance** at limit/N, which needs no Redis but is unfair when load balancing is uneven and wrong whenever the number of instances changes. Some systems combine both: a local limiter absorbs obvious floods cheaply, and Redis enforces the precise shared limit.

Among the algorithms: choose a fixed window when simplicity and low cost matter and a 2× edge burst is acceptable; a sliding log for small, strict limits; a sliding counter for large limits that need to be smooth; a token bucket when you want to state a rate and a burst separately; a leaky-bucket queue when a downstream needs a constant rate.

## Common mistakes

- **Counting per instance.** An in-memory counter on each of 8 pods gives an effective limit 8 times too high, which changes every time the deployment scales. Use a shared store.
- **A counter key without a TTL.** If `EXPIRE` is ever skipped, a counter whose key does not include the window never resets and the client is locked out permanently. Set the TTL atomically, or include the window in the key.
- **Read, compare, write.** Separate `GET` and `SET` (or `GET` then `INCR`) lose updates under concurrency. Use the value returned by `INCR`, or Lua.
- **Identical members in a sliding log.** Using the timestamp alone as the sorted-set member merges requests in the same millisecond, under-counting bursts. Add a unique suffix.
- **Limiting only by IP.** Thousands of mobile users share carrier IPs; attackers rotate them. Prefer authenticated identities, and treat IP limits as coarse.
- **Unplanned Redis failure behaviour.** Without a timeout and an explicit fail-open or fail-closed choice, a slow Redis makes every request slow. Set a short command timeout (tens of milliseconds) and decide.
- **No `Retry-After`.** Clients without guidance retry immediately, making the overload worse. Tell them when to come back.

## Interview perspective

"Design a rate limiter" is a classic question. A strong answer clarifies the limit's purpose and dimension first (per user, per IP, per endpoint), names an algorithm and justifies it, then explains the shared state (Redis), the atomicity problem and its fix (`INCR` or Lua), the response (429 with `Retry-After`), and failure behaviour.

Typical follow-ups: *What is wrong with a fixed window?* — the boundary allows up to twice the limit in a short interval; a sliding window or token bucket fixes it. *Why not `GET` then `INCR`?* — two instances can both read a value under the limit; decide on `INCR`'s return value or in a Lua script. *How do you limit across regions?* — one global Redis adds cross-region latency to every request; most systems limit per region with a share of the global quota, accepting slight over-admission. *Token bucket versus leaky bucket?* — the token bucket allows bursts up to capacity and rejects beyond; a leaky-bucket queue smooths output to a constant rate by delaying.

```quiz
Q: A fixed window limiter allows 100 requests per minute. What is the most a client can send in a 2-second interval without being rejected?
- [ ] 100
- [x] 200
- [ ] 3, because the rate is about 1.67 per second
> A client can send 100 requests in the last second of one window and 100 more in the first second of the next, since the counter resets at the boundary. The limit holds within each window, but not over a window that straddles the boundary — that is the boundary burst.
```

```quiz
Q: Why does a limiter that runs `GET count`, compares with the limit, then `INCR count` let through too many requests, even though each Redis command is atomic?
- [ ] `INCR` is not atomic when the key has a TTL
- [x] Another client's commands can run between the `GET` and the `INCR`, so several clients see the same under-limit value
- [ ] Redis caches `GET` results on the client
> Each command is atomic by itself, but the sequence is not. Two instances can both `GET` 99, both decide to allow, and both increment. Deciding on the value that `INCR` returns, or doing the whole sequence in a Lua script, removes the gap.
```

```quiz
Q: A token bucket has capacity 10 and refills at 2 tokens per second. It is full, and a client sends 10 requests at once, then waits 3 seconds. How many requests can it send immediately after the wait?
- [ ] 10
- [ ] 3
- [x] 6
> The burst empties the bucket. Three seconds at 2 tokens per second refills 6 tokens, below the capacity of 10, so 6 requests can go through at once. Capacity limits the burst; rate limits the long-run average.
```

```quiz
Q: Why does a Lua rate-limit script receive its key through `KEYS[1]` rather than building the key name inside the script?
- [ ] Lua cannot concatenate strings
- [x] Redis Cluster uses the declared keys to route the script to the node that owns them
- [ ] Keys built inside scripts never expire
> Redis needs to know which keys a script touches before running it. In Cluster mode it routes the script by the declared keys' hash slots, and all of them must be in one slot. Building key names inside the script hides them from that check.
```

## Practice

1. Extend `FixedWindowDemo` to print a `Retry-After` value on each rejection (seconds until the window ends). Check that the rejection at `t=58` reports 2.
2. Modify `SlidingDemo` so the sliding counter rejects at `t=61`. What estimate would make it reject, and what does changing `<` to `<=` do to the rest of the run?
3. Write the sliding window counter as a Lua script that takes the two keys in `KEYS`, the limit, window length and current time in `ARGV`, and returns 1 or 0. Make sure the current key gets a TTL of two windows.
4. Design the limits for a login endpoint: choose dimensions (IP, username, both), algorithms and numbers, and decide fail-open or fail-closed. Explain how an attacker who rotates IPs is still slowed down.
5. In `TokenBucketDemo`, change the capacity to 1 and the rate to 5. What behaviour do you get, and which other algorithm does it resemble?

## Quick revision {#quick-revision}

- A rate limiter caps requests per key per time; rejected requests get `429` and `Retry-After`.
- Multi-instance services need shared state; Redis gives sub-millisecond atomic commands, TTLs, sorted sets and Lua.
- Key dimension: API key or user id preferred; IP for anonymous traffic, with care (NAT, rotation).
- Fixed window: `INCR rl:{id}:{window}` + TTL; O(1) memory; up to 2× the limit across a boundary.
- Sliding log: sorted set of timestamps; `ZREMRANGEBYSCORE`, `ZCARD`, `ZADD`; exact; O(limit) memory; unique members.
- Sliding counter: previous × (1 − elapsed fraction) + current; O(1); approximate.
- Token bucket: capacity = burst, rate = average; lazy refill from stored tokens and timestamp.
- Leaky bucket: constant outflow; queue form delays, meter form equals a token bucket; GCRA stores one timestamp.
- Decide on `INCR`'s return value; never `GET`-compare-`SET` across round trips.
- Multi-step algorithms go in Lua (`EVAL`/`EVALSHA`, or Redis 7 functions); pass keys in `KEYS`; keep scripts short.
- `INCR` + `EXPIRE` can leave a key without TTL; use Lua, `EXPIRE ... NX` (7.0+), or window-in-key.
- Choose fail-open or fail-closed deliberately; use short Redis timeouts.

## Key takeaways {#key-takeaways}

- Rate limiting protects shared resources and enforces fairness; in a distributed service the count must live in a shared store such as Redis.
- The fixed window is cheapest but lets twice the limit through around a boundary; sliding windows and buckets remove that burst at some cost in memory or complexity.
- A token bucket states two separate things — an average rate and a tolerated burst — which is why it is the default for public APIs.
- Correctness under concurrency comes from atomicity: decide on what `INCR` returns, or run the whole check in one Lua script.
- Redis limiters are approximate under failover, which is usually acceptable; what must be explicit is the behaviour when Redis is unreachable.
