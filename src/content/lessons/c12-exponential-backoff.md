---
summary: Exponential backoff makes a client wait longer after each failed attempt, and jitter randomises those waits so that thousands of clients do not retry at the same instant. You will learn the formulas, the three common jitter strategies, how to cap delays and attempts, and how to follow a server's own Retry-After hint.
difficulty: intermediate
minutes: 45
objectives:
  - Compute exponential backoff delays with a base, multiplier and cap, and explain why the delay grows multiplicatively
  - Compare full, equal and decorrelated jitter and explain why randomisation prevents synchronised retry spikes
  - Choose maximum attempts, a maximum delay and a total time limit that fit a caller's deadline
  - Parse and honour the Retry-After header for 429 and 503 responses without breaking the deadline
  - Configure backoff in Resilience4j, Spring Retry and Spring Kafka
---

## Introduction

[[c12-retries]] answered *whether* to retry. This lesson answers *when*. The obvious choice — retry straight away, or after a fixed short pause — works badly in exactly the situation retries exist for. If a service is failing because it is overloaded, an immediate retry adds to the overload. If it is restarting, a retry 100 ms later still finds it down. And if ten thousand clients all failed at the same moment, a fixed pause means they all come back at the same moment too.

**Exponential backoff** fixes the first two problems: after each failure, the client waits longer than it did the time before, typically doubling the wait. The first retry comes soon, which catches brief glitches cheaply; later retries are spread out, which gives a struggling system room to recover. **Jitter** fixes the third: it adds randomness to each wait so that clients which failed together do not retry together. Together they are the standard retry timing used by AWS SDKs, Google Cloud client libraries, gRPC, Kafka clients and most resilience libraries.

Backoff is only the timing half of a retry policy. It must be combined with a cap on attempts and total time, with error classification, and with idempotency for writes — all covered in [[c12-retries]].

## Before you start

- **Retries** — what makes an error retryable and why retries can amplify load. See [[c12-retries]].
- **Timeouts and deadlines** — retries and their waits must fit inside the caller's deadline. See [[c12-timeouts]].
- **Powers of two** — `2^n` doubles with each step: 1, 2, 4, 8, 16, …
- **Java basics** — `Random`, `Math.min`, bit shifts (`1L << n` equals `2^n`).

## The intuition

Think of a crowded restaurant that tells you "no table yet". If you ask again every ten seconds, you annoy the staff and you are no more likely to get a table. Asking after one minute, then two, then four is reasonable: each "no" is evidence the wait is long, so you ask less often. That is exponential backoff — the more failures you have seen, the longer you assume the problem will last.

Now imagine fifty people were all turned away at 7:00 and all follow the same "one, two, four minutes" rule. At 7:01 all fifty are back at the desk at once, and again at 7:03. Their politeness has created a rush. If each person instead waits a random time up to their limit, they arrive one or two at a time. That is jitter.

## How exponential backoff works

The delay before retry number `n` (counting from 0 for the first retry) is:

`delay(n) = min(cap, base × multiplier^n)`

The **base** is the first delay, often 50 ms to 1 s. The **multiplier** is usually 2. The **cap** (maximum delay) stops the delay growing without limit. With a base of 100 ms, multiplier 2 and cap 2 s, the delays are 100, 200, 400, 800, 1,600, then 2,000 ms for every later retry.

Why multiply rather than add? Linear backoff (100, 200, 300, 400 ms) reduces pressure only slowly. Exponential growth reflects how outages actually behave: most failures last milliseconds, a few last seconds, and rare ones last minutes. Short early waits handle the common brief case quickly; the doubling means a client caught in a long outage quickly reduces its request rate, to one attempt per cap interval. The total time spent waiting after `k` retries without a cap is `base × (2^k − 1)`, so five retries from a 100 ms base wait 3.1 s in total.

Backoff alone, however, leaves clients synchronised: two clients that failed at the same instant compute exactly the same delays and retry at exactly the same instants, forever.

## Full / Equal / Decorrelated Jitter {#c12-jitter}

**Jitter** is randomness added to a retry delay so that clients which failed at the same time spread their retries out instead of retrying in lockstep. Without it, exponential backoff turns one burst of failures into a series of bursts, each one hitting the recovering server with the whole crowd at once. Jitter trades predictability for each individual client against smoothness for the server, which is almost always the right trade.

### Why synchronisation happens

Correlated failures are common: a database failover drops every connection at once; a deploy restarts every instance in a zone; a network partition heals for all clients at the same moment. Every client affected starts its backoff clock at almost the same time. The program below simulates 1,000 clients failing at `t = 0` with a first delay of 1,000 ms, and counts how many retries land in each 100 ms slot.

```java title="HerdDemo.java"
import java.util.Random;

public class HerdDemo {
    // 1,000 clients all fail at t=0 and schedule their first retry (base 1,000 ms).
    // Count how many retries land in each 100 ms slot of the first second.
    public static void main(String[] args) {
        Random r = new Random(7);
        int[] plain = new int[11], full = new int[11];
        for (int c = 0; c < 1_000; c++) {
            long d = 1_000;                       // base * 2^0
            plain[(int) (d / 100)]++;             // everyone waits exactly 1,000 ms
            full[(int) (r.nextLong(d + 1) / 100)]++;
        }
        System.out.println("slot(ms)   plain  full-jitter");
        for (int s = 0; s <= 10; s++) {
            System.out.printf("%4d-%-4d  %5d  %5d%n", s * 100, s * 100 + 99, plain[s], full[s]);
        }
    }
}
```

```output
slot(ms)   plain  full-jitter
   0-99        0    106
 100-199       0    112
 200-299       0    125
 300-399       0     77
 400-499       0     91
 500-599       0    101
 600-699       0     87
 700-799       0    110
 800-899       0     86
 900-999       0    105
1000-1099   1000      0
```

Without jitter, all 1,000 retries arrive in the same 100 ms window — a spike ten times the load of any other window. With full jitter, the same 1,000 retries spread across the whole second at roughly 100 per slot. The exact counts vary with the random seed; the flat shape does not. A server that can absorb 150 requests per 100 ms survives the jittered version and is knocked over again by the plain one.

### The three strategies

Let `d = min(cap, base × 2^n)` be the plain exponential delay. The three common jitter strategies, named in an influential 2015 AWS Architecture Blog post by Marc Brooker, are:

| Strategy | Delay | Character |
|---|---|---|
| **Full jitter** | `random(0, d)` | Maximum spread; average delay is half of `d`; some retries come very quickly |
| **Equal jitter** | `d/2 + random(0, d/2)` | Guarantees at least half the backoff; less spread |
| **Decorrelated jitter** | `min(cap, random(base, previous × 3))` | Each delay depends on the previous delay rather than the attempt number |

**Full jitter** is the usual default. Its weakness is that a retry can land almost immediately (a random value near 0), but across many clients that does not matter: the load is spread evenly, which is the point. **Equal jitter** keeps a guaranteed minimum wait, useful when an immediate retry is known to be pointless (for example, after a 503 from a server that needs at least a second to restart); in the AWS simulations it did slightly more total work than full jitter. **Decorrelated jitter** does not need an attempt counter: it grows from the last actual sleep, so delays wander upward with randomness at every step, and it performed comparably to full jitter in the same simulations.

The program below computes all four delay sequences for seven retries with base 100 ms and cap 2 s. A fixed seed makes the run repeatable.

```java title="JitterDemo.java"
import java.util.Random;

public class JitterDemo {
    static final long BASE = 100, CAP = 2_000; // milliseconds

    // attempt is 0 for the first retry
    static long exponential(int attempt) {
        return Math.min(CAP, BASE * (1L << attempt));
    }
    static long fullJitter(int attempt, Random r) {
        return r.nextLong(exponential(attempt) + 1);             // [0, d]
    }
    static long equalJitter(int attempt, Random r) {
        long half = exponential(attempt) / 2;
        return half + r.nextLong(half + 1);                       // [d/2, d]
    }
    static long decorrelated(long previous, Random r) {
        long upper = previous * 3;                                // grows from last sleep
        return Math.min(CAP, BASE + r.nextLong(upper - BASE + 1)); // [base, 3*prev]
    }

    public static void main(String[] args) {
        Random r = new Random(42); // fixed seed so the run is repeatable
        System.out.println("retry  plain  full  equal  decorrelated");
        long prev = BASE;
        for (int attempt = 0; attempt < 7; attempt++) {
            long dec = decorrelated(prev, r);
            prev = dec;
            System.out.printf("%5d  %5d  %4d  %5d  %12d%n", attempt + 1,
                    exponential(attempt), fullJitter(attempt, r), equalJitter(attempt, r), dec);
        }
    }
}
```

```output
retry  plain  full  equal  decorrelated
    1    100    92     76           149
    2    200    84    133           134
    3    400   189    209           105
    4    800   692    758           229
    5   1600   646    834           625
    6   2000  1941   1604           200
    7   2000  1534   1869           517
```

Read the columns. Plain backoff doubles and then sits at the 2,000 ms cap. Full jitter stays under the plain value but varies widely — retry 2 waited less than retry 1. Equal jitter always sits between half and all of the plain value (76 is within 50–100, 1,604 within 1,000–2,000). Decorrelated jitter has no fixed schedule at all: it rose to 625 ms, then dropped back to 200 ms because each step is a random draw from `[100, 3 × previous]`. Note `1L << attempt` with `long` arithmetic: with `int`, a large attempt count would overflow; with any type, the shift must be capped (or the cap applied first) once `attempt` gets large.

In production code, use `ThreadLocalRandom.current()` rather than a shared seeded `Random`: a fixed seed shared by all instances would make every client produce the *same* "random" delays and defeat the purpose.

## Max Attempts & Caps {#c12-max-attempts}

**Max attempts** is the limit on how many times an operation is tried before the caller gives up, and the **caps** are the companion limits on how long any single wait (maximum delay) and the whole retry sequence (maximum elapsed time) may last. Without them, exponential backoff grows without bound: a base of 100 ms doubled 20 times is over 29 hours. Caps turn backoff from "keep trying" into "try for a bounded, predictable time, then report failure so something else can handle it".

### Three separate limits

Each limit protects something different. The **maximum attempts** bounds the extra load one request can generate; it matters most for the retry amplification described in [[c12-retry-amplification]]. The **maximum delay** stops individual waits growing past what makes sense — once a dependency has been down for a minute, waiting four minutes instead of two before the next probe gains nothing. The **maximum elapsed time** (or the propagated deadline) bounds the total latency the caller experiences; for a user-facing request this is usually the binding constraint.

The right values depend on who is waiting:

| Context | Attempts (total) | Max delay | Total limit |
|---|---|---|---|
| User-facing synchronous call | 2–3 | Hundreds of ms | Within the request deadline (often 1–5 s) |
| Service-to-service background call | 3–5 | Seconds | Tens of seconds |
| Message consumer before dead-lettering | 3–10 | 10 s–1 min | Minutes |
| Batch job or long-running workflow | Many | Minutes | Hours, with alerting |

For a user-facing call, the arithmetic is unforgiving. With a 1 s per-attempt timeout, 3 attempts and full jitter on a 200 ms base, the worst case is 1 + 0.2 + 1 + 0.4 + 1 = 3.6 s. If the caller's deadline is 2 s, two of those attempts can never complete in time. Either reduce the per-attempt timeout, reduce attempts, or let the deadline stop the loop early: before each sleep, check whether `remaining time > delay + one attempt's timeout`, and fail now if not. Failing now is better than sleeping into a deadline you already know you will miss.

### What happens after the last attempt

Giving up must be a deliberate outcome, not a crash. In a synchronous call, surface the last error to the caller (preserving the original cause, not a generic "retries exhausted") and let the caller degrade gracefully ([[c12-graceful-degradation]]). In a message consumer, move the message to a **dead-letter queue** so it stops blocking the partition and can be inspected and replayed ([[c11-dlq]], [[c12-poison-messages]]). In a workflow, mark the step failed and alert a human. Count every exhausted retry sequence as a metric; a rising rate is an early sign of a dependency problem.

### Configuring it in Spring

The concepts map directly onto common libraries. In Resilience4j, `maxAttempts` counts total attempts (default 3) and `IntervalFunction.ofExponentialRandomBackoff(initialInterval, multiplier, randomizationFactor, maxInterval)` produces jittered, capped delays ([[c12-resilience4j]]):

```java title="InventoryRetryConfig.java"
RetryConfig config = RetryConfig.custom()
        .maxAttempts(3)                                   // 1 call + 2 retries
        .intervalFunction(IntervalFunction.ofExponentialRandomBackoff(
                Duration.ofMillis(200), 2.0, 0.5, Duration.ofSeconds(2)))
        .retryExceptions(ConnectException.class, HttpTimeoutException.class)
        .build();
Retry retry = Retry.of("inventory", config);
```

This fragment assumes the Resilience4j `Retry` module is on the classpath; its randomisation factor of 0.5 gives each delay a random value within ±50% of the exponential value, a variant of jitter. In Spring Retry the equivalent is `@Retryable(maxAttempts = 3, backoff = @Backoff(delay = 200, multiplier = 2, maxDelay = 2000, random = true))`. In Spring Kafka, `DefaultErrorHandler` takes an `ExponentialBackOffWithMaxRetries` (or an `ExponentialBackOff` with `setMaxElapsedTime`) and a recoverer such as `DeadLetterPublishingRecoverer` for the record that exhausts its retries. Note that this blocking back-off holds up the partition, so long delays there also delay every record behind the failing one; long back-offs are better served by retry topics.

## Retry-After & Server Hints {#c12-retry-after}

**Retry-After** is an HTTP response header with which a server tells the client how long to wait before trying again. It turns retry timing from the client's guess into the server's instruction. A server that knows it is rate-limiting you until the next minute, or that it will finish maintenance in 30 seconds, has better information than any backoff formula, and a well-behaved client uses it.

### What the header looks like

RFC 9110 defines two formats. The value is either a number of seconds, `Retry-After: 120`, or an HTTP date, `Retry-After: Mon, 30 Nov 2026 10:00:45 GMT`. It is most commonly sent with **429 Too Many Requests** (defined in RFC 6585: you are over your rate limit) and **503 Service Unavailable** (the server is temporarily unable to handle the request). It can also appear on 3xx redirects, where it says how long to wait before following the redirect. Rate-limited APIs often send related, non-standard headers such as `X-RateLimit-Remaining` and `X-RateLimit-Reset`; an IETF draft proposes standard `RateLimit` headers, but their exact names have changed between draft versions, so read the API's own documentation.

### Honouring it without breaking your deadline

A client should treat `Retry-After` as a **minimum** wait: use the larger of the hint and its own backoff, so a server cannot accidentally make a client retry faster than its own policy allows. It must also respect its own deadline: if the server says "come back in 30 seconds" and the user-facing request has 5 seconds left, the right move is to fail now — with an error that says when to retry — not to sleep for 30 seconds. The program below parses both formats and applies those two rules.

```java title="RetryAfter.java"
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.Optional;

public class RetryAfter {
    // Retry-After is either delay-seconds ("120") or an HTTP-date (RFC 9110).
    static Optional<Duration> parse(String header, Instant now) {
        if (header == null) return Optional.empty();
        String v = header.trim();
        try {
            if (v.chars().allMatch(Character::isDigit)) {
                return Optional.of(Duration.ofSeconds(Long.parseLong(v)));
            }
            Instant at = ZonedDateTime.parse(v, DateTimeFormatter.RFC_1123_DATE_TIME).toInstant();
            Duration d = Duration.between(now, at);
            return Optional.of(d.isNegative() ? Duration.ZERO : d);
        } catch (RuntimeException e) {
            return Optional.empty();           // malformed: fall back to own backoff
        }
    }

    // Honour the hint, but never sleep past what the caller's deadline allows.
    static Duration nextDelay(String header, Duration ownBackoff, Duration remaining, Instant now) {
        Duration hinted = parse(header, now).orElse(ownBackoff);
        Duration delay = hinted.compareTo(ownBackoff) > 0 ? hinted : ownBackoff;
        return delay.compareTo(remaining) > 0 ? null : delay; // null = give up now
    }

    public static void main(String[] args) {
        Instant now = Instant.parse("2026-11-30T10:00:00Z");
        System.out.println(parse("120", now));
        System.out.println(parse("Mon, 30 Nov 2026 10:00:45 GMT", now));
        System.out.println(parse("soon", now));
        System.out.println(nextDelay("2", Duration.ofMillis(400), Duration.ofSeconds(5), now));
        System.out.println(nextDelay("30", Duration.ofMillis(400), Duration.ofSeconds(5), now));
    }
}
```

```output
Optional[PT2M]
Optional[PT45S]
Optional.empty
PT2S
null
```

The first two lines show both formats turning into a `Duration` (`PT2M` is ISO-8601 for two minutes). The date form is relative to `now`, so a date in the past becomes zero rather than a negative wait; in production `now` is the current time, and a skewed local clock can distort date-based hints, which is one reason servers prefer the seconds form. A malformed value (`"soon"`) is ignored, and the client falls back to its own backoff instead of failing. In the last two lines, a 2-second hint wins over a 400 ms backoff, while a 30-second hint exceeds the 5 seconds remaining, so the method returns `null` to signal "give up now". A real client would also add a small jitter on top of the hint, because a server that sends the same `Retry-After` to many clients at once recreates the synchronised herd.

### Other server hints

`Retry-After` is the standard one, but servers signal in other ways. gRPC servers can attach a `RetryInfo` detail with a suggested delay, and gRPC's retry policy honours the `grpc-retry-pushback-ms` trailer, where a negative value tells the client not to retry at all. AWS services return throttling error codes (`ThrottlingException`, `SlowDown`) that the SDKs treat as signals to back off harder. On the server side, sending an honest `Retry-After` with every 429 and 503 is one of the cheapest ways to make all your clients better behaved — see [[c12-rate-limiting]] and [[c12-load-shedding]].

## In real systems

AWS SDKs retry with exponential backoff and jitter by default and treat throttling errors specially. Google Cloud client libraries use exponential backoff with jitter and a total timeout per call. gRPC's retry policy is configured per method in the service config with `maxAttempts`, `initialBackoff`, `maxBackoff`, `backoffMultiplier` and `retryableStatusCodes`, and gRPC applies full jitter to the computed delay. Kafka producers retry sends with `retry.backoff.ms`, and since Kafka 3.7 the client also supports exponential growth up to `retry.backoff.max.ms`; its consumers use the same pair for fetch retries. Database drivers and connection pools apply backoff to reconnection attempts after a failover, which is why a short database outage often shows a staircase of reconnect attempts in the logs.

## Trade-offs and alternatives

Exponential backoff with jitter protects a recovering system and improves success rates on transient faults, at the cost of a longer worst case for the unlucky request. For interactive paths, the cap and deadline keep that worst case bounded; for background work, long backoffs are cheap because nobody is waiting. **Fixed delay** is simpler and acceptable for a single client talking to a dedicated dependency, but at scale it synchronises. **Immediate retry once** (with no backoff) is reasonable only for the narrow case of a stale pooled connection, where a fresh connection almost always succeeds. When failures are not transient, no backoff curve helps: fail fast and let a circuit breaker stop the calls ([[c12-circuit-breakers]]).

## Common mistakes

- **Backoff without jitter.** Clients that failed together retry together; the server sees periodic spikes.
- **No cap.** `base × 2^n` explodes; a client ends up waiting hours, or an `int` shift overflows into a negative delay.
- **Sharing a seeded `Random` across instances.** Every instance produces the same "random" sequence; use `ThreadLocalRandom`.
- **Sleeping past the deadline.** Check remaining time before each wait and give up early.
- **Ignoring `Retry-After`.** Retrying a 429 before the window resets just earns another 429 and may get the client blocked.
- **Backing off on permanent errors.** A 400 is not fixed by waiting. Classify first ([[c12-retryable-errors]]).
- **Long back-offs inside a Kafka listener.** They stall the whole partition; use retry topics or a dead-letter queue for long delays.

## Interview perspective

*"What is exponential backoff and why add jitter?"* Give the formula `min(cap, base × 2^n)`, explain that growing delays reduce pressure on a struggling system, then explain synchronisation: clients that fail together retry together, so without randomness the spikes repeat. Name full jitter, `random(0, d)`, as the common default and mention equal and decorrelated jitter. Strong candidates add the limits — max attempts, max delay, deadline — and `Retry-After`.

Follow-ups to expect: *"How would you configure retries for a Kafka consumer?"* — exponential back-off in the error handler with a small number of attempts, then dead-letter, idempotent processing, and retry topics for long delays. *"What if the server says Retry-After: 60 but your deadline is 2 seconds?"* — fail now with a meaningful error; do not sleep past the deadline.

## Practice

1. Compute the plain, capped delays for base 250 ms, multiplier 2, cap 5 s, for 8 retries. What is the total wait?
2. Change `HerdDemo` to use equal jitter. Where do the retries land, and why are the first five slots empty?
3. Write a `Backoff` class with a `nextDelay(attempt, remaining)` method that applies full jitter, a cap, and returns empty when the remaining deadline is too short.
4. Extend `RetryAfter.nextDelay` to add up to 10% random jitter on top of a server hint.

```quiz
Q: Why does exponential backoff without jitter still cause load spikes after a shared outage?
- [ ] Because the delays grow too quickly
- [x] Because clients that failed at the same time compute identical delays and retry at the same instants
- [ ] Because the cap forces all clients to the same maximum delay
- [ ] Because exponential backoff ignores Retry-After
> Backoff spaces out each client's own retries, but every client follows the same schedule from the same starting moment, so they stay in lockstep. Jitter randomises each client's delay to break the alignment. The cap can contribute, but the underlying cause is the deterministic, shared schedule.
```

```quiz
Q: With full jitter, base 100 ms and cap 2 s, what range can the delay before the fourth retry (n = 3) take?
- [ ] Exactly 800 ms
- [ ] 400 to 800 ms
- [x] 0 to 800 ms
- [ ] 100 to 2,400 ms
> The plain delay is min(2000, 100 × 2³) = 800 ms, and full jitter picks uniformly from 0 to that value. 400–800 ms would be equal jitter; 100 to 3 × previous is the decorrelated form.
```

```quiz
Q: A 429 response carries `Retry-After: 30`, and the user-facing request has 4 seconds left before its deadline. What should the client do?
- [ ] Retry immediately with backoff, ignoring the header
- [ ] Sleep 30 seconds, then retry
- [x] Fail now, passing on that the operation can be retried later
- [ ] Retry after 4 seconds
> The server has said a retry before 30 seconds will be refused, and the caller cannot wait that long. Retrying early earns another 429; sleeping past the deadline produces an answer nobody reads. Failing fast with useful information is the correct outcome.
```

## Quick revision {#quick-revision}

- Exponential backoff: `delay(n) = min(cap, base × multiplier^n)`, multiplier usually 2.
- Short first retries catch brief glitches; doubling quickly cuts load during long outages.
- Without jitter, clients that failed together retry together: repeated spikes.
- Full jitter `random(0, d)` (common default); equal jitter `d/2 + random(0, d/2)`; decorrelated `min(cap, random(base, 3 × previous))`.
- Use `ThreadLocalRandom`, never a fixed seed shared by instances; guard shifts against overflow.
- Three limits: max attempts (load), max delay (each wait), max elapsed time or deadline (latency).
- User-facing: 2–3 attempts within the deadline; consumers: more attempts then dead-letter.
- Before each sleep: give up if remaining < delay + one attempt's timeout.
- `Retry-After`: seconds or HTTP-date (RFC 9110); with 429 and 503; treat as a minimum; never sleep past the deadline; add jitter.
- Resilience4j `IntervalFunction.ofExponentialRandomBackoff`; Spring Retry `@Backoff(random = true)`; Spring Kafka `ExponentialBackOffWithMaxRetries` + `DeadLetterPublishingRecoverer`.

## Key takeaways {#key-takeaways}

- Exponential backoff waits longer after each failure, protecting a struggling dependency while catching brief glitches quickly.
- Jitter is not optional at scale: it desynchronises clients that failed together.
- Full jitter is a sound default; equal jitter guarantees a minimum wait; decorrelated jitter grows from the last delay.
- Always cap the delay, the number of attempts and the total time, and let the deadline end retries early.
- When the server sends `Retry-After`, wait at least that long or give up; never retry sooner.
- Backoff only times retries; it does not make permanent errors or unsafe writes retryable.
