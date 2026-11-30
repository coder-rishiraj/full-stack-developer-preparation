---
summary: A retry sends a failed request again in the hope that the failure was temporary. You will learn which failures are worth retrying, why retries are only safe for idempotent operations, how retries at several layers multiply into retry storms, and how retry budgets keep a helpful mechanism from turning a small outage into a large one.
difficulty: intermediate
minutes: 50
objectives:
  - Classify errors as retryable or non-retryable using HTTP status codes, exception types and operation semantics
  - Explain why retrying a non-idempotent write can duplicate side effects, and how idempotency keys make it safe
  - Calculate how retries at several layers amplify load, and choose where in a call chain to retry
  - Implement a retry loop with attempt caps, deadline checks and a token-bucket retry budget
  - Compare retries with circuit breakers, hedging and asynchronous redelivery, and pick the right tool
---

## Introduction

Calls between services fail for reasons that have nothing to do with the request itself. A packet is lost, a connection is reset because a load balancer recycled it, the target instance is restarting during a deploy, a database primary is failing over to a replica, or a service briefly rejects requests while it scales up. Each of these lasts milliseconds to seconds. If you send the same request again a moment later, it will very likely succeed.

A **retry** is exactly that: re-sending a request that failed, because the failure may have been **transient** — temporary and unrelated to the content of the request. Retries hide a large share of everyday failures from users. AWS SDKs, gRPC, service meshes such as Envoy and Istio, Kafka consumers and Spring's resilience libraries all retry by default or with one line of configuration.

Retries also have a dark side, and most of this lesson is about it. A retry is extra load, and it arrives precisely when a system is already failing. Sent naively, retries turn a brief overload into a sustained one (a **retry storm**). Applied to the wrong errors they waste time on requests that can never succeed. Applied to the wrong operations they cause duplicates: a payment charged twice, an email sent three times. Good retry policy is about answering three questions — *should this be retried at all, is it safe to retry, and how much retrying can the system afford?*

The timing of retries — how long to wait between attempts, and why the wait must be randomised — is the subject of [[c12-exponential-backoff]]. This lesson focuses on deciding what to retry and how much.

## Before you start

- **Timeouts** — a retry can only happen after a timeout has turned a hang into a failure, and retries must fit inside the request's deadline. See [[c12-timeouts]].
- **HTTP methods and status codes** — what 4xx vs 5xx mean, and which methods are idempotent. See [[c4-http-methods]] and [[c6-http-status-semantics]].
- **Idempotency** — an operation that has the same effect whether it runs once or several times. See [[c12-idempotency]].
- **Java exceptions and loops** — the code examples use `try`/`catch`, `switch` expressions and `Supplier`.

## The intuition

You send a text message and it shows "not delivered". Sending it again is reasonable: maybe you were in a tunnel. If it fails because the number does not exist, sending it again a hundred times will not help. If you are transferring money and the banking app freezes after you press "Send", pressing "Send" again is risky: the first transfer may have gone through, and now you have paid twice. And if everyone in a stadium loses signal at once and all their phones resend at the same instant when signal returns, the cell tower is overwhelmed again.

Those four situations are the four parts of retry design: transient errors are worth retrying, permanent ones are not, writes need protection against duplicates, and retries from many clients must be limited so they do not overwhelm a recovering system.

## Why retries work, and when they do not

A retry helps only if the next attempt has a meaningfully better chance of succeeding than the first. That is true when failures are **independent**: a packet drop, a single bad instance behind a load balancer (the retry likely goes to a different one), a connection that was closed by an idle timeout. If 1% of requests fail independently, one retry brings the failure rate to about 0.01%, and two retries to about one in a million.

It is false when failures are **correlated** — when they share a cause that will still be there in a second. If the database is overloaded, the retry joins the same queue. If the service has a bug for this input, it fails the same way. If a dependency is down for maintenance, every attempt fails until it comes back. In those cases retries add load and latency and change nothing. A useful mental check: *what would have to be different about the second attempt for it to succeed?* If you cannot name something, do not retry.

### A minimal retry loop

The program below wraps a call in a retry loop that decides, per failure, whether to try again. A scripted fake dependency makes the output reproducible.

```java title="RetryDemo.java"
import java.util.*;
import java.util.function.Supplier;

public class RetryDemo {
    // The error carries what the caller needs to decide: the status code.
    static class HttpError extends RuntimeException {
        final int status;
        HttpError(int status) { super("HTTP " + status); this.status = status; }
    }

    static boolean isRetryable(RuntimeException e) {
        if (e instanceof HttpError h) {
            return switch (h.status) {
                case 408, 429, 500, 502, 503, 504 -> true;
                default -> false;                  // 400, 401, 403, 404, 409, 422 ...
            };
        }
        return e instanceof java.io.UncheckedIOException; // connection reset, refused
    }

    static <T> T withRetries(String name, int maxAttempts, Supplier<T> op) {
        for (int attempt = 1; ; attempt++) {
            try {
                T result = op.get();
                System.out.println(name + ": attempt " + attempt + " succeeded -> " + result);
                return result;
            } catch (RuntimeException e) {
                boolean retry = isRetryable(e) && attempt < maxAttempts;
                System.out.println(name + ": attempt " + attempt + " failed with "
                        + e.getMessage() + (retry ? ", retrying" : ", giving up"));
                if (!retry) throw e;
                // a real client sleeps here with backoff and jitter (next lesson)
            }
        }
    }

    // A fake dependency that replays a scripted list of outcomes.
    static Supplier<String> scripted(Integer... statuses) {
        Iterator<Integer> it = List.of(statuses).iterator();
        return () -> {
            int s = it.next();
            if (s >= 400) throw new HttpError(s);
            return "200 OK";
        };
    }

    public static void main(String[] args) {
        withRetries("inventory", 3, scripted(503, 503, 200));
        try {
            withRetries("signup", 3, scripted(400, 200));
        } catch (HttpError e) {
            System.out.println("signup: surfaced " + e.getMessage() + " to the caller");
        }
        try {
            withRetries("search", 3, scripted(503, 503, 503, 200));
        } catch (HttpError e) {
            System.out.println("search: surfaced " + e.getMessage() + " to the caller");
        }
    }
}
```

```output
inventory: attempt 1 failed with HTTP 503, retrying
inventory: attempt 2 failed with HTTP 503, retrying
inventory: attempt 3 succeeded -> 200 OK
signup: attempt 1 failed with HTTP 400, giving up
signup: surfaced HTTP 400 to the caller
search: attempt 1 failed with HTTP 503, retrying
search: attempt 2 failed with HTTP 503, retrying
search: attempt 3 failed with HTTP 503, giving up
search: surfaced HTTP 503 to the caller
```

Three behaviours are visible. The inventory call hits two transient 503s and succeeds on the third attempt; the user never knows. The signup call gets a 400 — the request itself is wrong — and fails immediately: a fourth or fortieth attempt would get the same answer. The search call exhausts its attempts and surfaces the last error rather than looping forever. Note that `maxAttempts` counts *total attempts*, including the first; "3 attempts" means at most 2 retries. Libraries differ on whether their setting means attempts or retries, so check.

What this loop leaves out is just as instructive: there is no wait between attempts (see [[c12-exponential-backoff]]), no check of the request's remaining deadline ([[c12-deadline-propagation]]), and no limit on retries across all requests (covered under retry budgets below). It also assumes every operation is safe to repeat.

## Retryable vs Non-Retryable Errors {#c12-retryable-errors}

**Retryable errors** are failures where a later, identical attempt has a real chance of succeeding *and* repeating the request cannot cause harm. **Non-retryable errors** are failures that will recur for the same request (bad input, missing permission, a resource that does not exist) or where repeating it is unsafe. Classifying errors correctly is the first job of any retry policy, because retrying a permanent error only wastes time and capacity, and not retrying a transient one gives users avoidable failures.

### Classifying HTTP responses

The status code is the server's statement about whose fault the failure is. 4xx codes say the request is the problem; 5xx codes say the server is. That gives a strong default:

| Status | Meaning | Retry? |
|---|---|---|
| 400, 401, 403, 404, 405, 422 | Request is malformed, unauthorised, forbidden, or the target does not exist | No — the same request fails the same way. Fix the request (or refresh the token for 401, then send once more) |
| 408 Request Timeout | The server gave up waiting for the client to send the request | Yes |
| 409 Conflict | Request conflicts with current state (version mismatch, duplicate) | Usually no; for optimistic-locking conflicts, re-read and resubmit a *new* request rather than repeating the old one |
| 429 Too Many Requests | Client is over its rate limit | Yes, after waiting — honour `Retry-After` if present ([[c12-retry-after]]) |
| 500 Internal Server Error | Unexpected server error | Judgement call: often a bug that will recur; retry once at most, or not at all |
| 502 Bad Gateway, 504 Gateway Timeout | A proxy could not get a good or timely answer from upstream | Yes, for idempotent operations |
| 503 Service Unavailable | Server is temporarily overloaded or in maintenance | Yes, with backoff and `Retry-After` |

Below HTTP, transport errors carry their own signals. **Connection refused** and connect timeouts mean the request never reached the application, so even a non-idempotent request is safe to retry. **Connection reset** or a **read timeout** after the request was sent is ambiguous: the server may have processed it. That distinction matters for the next part.

### The second question: is it safe to repeat?

An error being transient does not make the operation safe to repeat. Consider a `POST /payments` that times out. The server may have charged the card and then been slow to respond; retrying charges it again. So the classification has two axes: the *error* (transient or permanent) and the *operation* (idempotent or not).

HTTP defines `GET`, `HEAD`, `OPTIONS`, `PUT` and `DELETE` as **idempotent methods** (RFC 9110): sending the same request twice has the same intended effect as sending it once. `POST` and `PATCH` are not idempotent in general. Many HTTP clients and proxies use this rule and automatically retry only idempotent methods. To retry a `POST` safely, the client sends an **idempotency key** — a unique id for the logical operation, typically in an `Idempotency-Key` header — and the server stores the result under that key, returning the stored result for any repeat instead of executing again. A retried checkout then gets back the original `201 Created` instead of creating a second order. See [[c12-idempotency-keys]].

| Error happened… | Idempotent operation | Non-idempotent, no key | Non-idempotent with idempotency key |
|---|---|---|---|
| Before the request was sent (refused, connect timeout) | Retry | Retry | Retry |
| After sending (reset, read timeout, 502/503/504) | Retry | Do not retry automatically | Retry with the same key |
| Permanent (400, 403, 404, 422) | Do not retry | Do not retry | Do not retry |

### Classifying in Java code

Encode the decision in one place rather than scattering `catch` blocks. Resilience4j's `RetryConfig` takes `retryExceptions(...)`, `ignoreExceptions(...)` or a `retryOnException(predicate)`, plus `retryOnResult(...)` for responses that are returned rather than thrown ([[c12-resilience4j]]). Spring Retry's `@Retryable` has `retryFor` and `noRetryFor`. Either way, a typical predicate retries `ConnectException`, `HttpTimeoutException`, 502/503/504 and 429, and refuses everything else. Database errors need the same care: a deadlock victim (PostgreSQL SQLSTATE `40P01`) or a serialization failure (`40001`) should be retried by rerunning the *whole transaction*, while a constraint violation (`23505`) never will succeed. See [[c7-deadlocks]].

## Retry Amplification & Cascades {#c12-retry-amplification}

**Retry amplification** is the multiplication of load that happens when retries are applied at several layers of a call chain, or by many clients at once. Each layer's retries look modest on their own, but they multiply, and they peak exactly when a dependency is struggling. The result is a **cascade**: the extra load keeps the struggling dependency down, its failures spread to its callers, and the system cannot recover even after the original cause is gone.

### The arithmetic

Suppose a request passes through five layers — browser, API gateway, service A, service B, database client — and each layer makes up to 3 attempts. When the database fails every query, one user action produces:

- 3 attempts from the browser to the gateway,
- each of which makes 3 attempts to service A: 9,
- each of which makes 3 attempts to service B: 27,
- each of which makes 3 attempts to its database client: 81,
- each of which makes 3 attempts on the database: **243 queries**.

The general formula is `attemptsPerLayer ^ layers`. During an outage, the database receives 243 times its normal query volume from the same users, at the moment it is least able to cope. Even when it starts recovering, the flood of retries keeps it saturated. Timeouts compound this: if each layer's timeout is longer than the combined retries below it, the user waits a very long time for the inevitable failure; if shorter, the upper layers retry while lower layers are still working on earlier attempts.

```mermaid title="Three attempts at each of three layers: 27 calls reach the database"
flowchart LR
    U["User action"] --> G["Gateway: 3 attempts"]
    G --> A["Service A: 3 x 3 = 9"]
    A --> B["Service B: 9 x 3 = 27 DB calls"]
    B --> D[("Database")]
```

### The retry storm and the metastable failure

Amplification also happens across clients. When a dependency goes down for 30 seconds, every client accumulates failing requests and retries them. When the dependency returns, it faces normal traffic *plus* the backlog of retries, often synchronised because clients failed at the same moment — a **retry storm**, also called a thundering herd. If that combined load exceeds capacity, the dependency fails again, which creates more retries.

This can produce a **metastable failure**: a state where the system stays broken although the trigger has disappeared, because the retry load it generates is enough to keep it overloaded. The way out usually requires removing load — turning retries off, shedding traffic ([[c12-load-shedding]]), or restarting with traffic held back. It is far better to design retry policy so the system cannot enter that state.

### Designing against amplification

The most effective rule is to **retry at one layer only**, usually the one closest to the failing dependency or the one that has the context to decide (for example, the service that owns the idempotency key). Other layers propagate the failure upward without retrying. A common arrangement retries in the service-to-dependency client and nowhere else; another lets the service mesh retry and disables it in application code. What matters is that the team agrees which layer owns retries, and that everyone else does not retry the same errors.

Beyond that: cap attempts low (2–3 total for synchronous calls), make the deadline bound the total time, add backoff with jitter so retries spread out ([[c12-jitter]]), honour server signals such as 429 and `Retry-After`, put a **circuit breaker** in front of the dependency so that when most calls are failing, callers stop sending them entirely ([[c12-circuit-breakers]], [[c12-breaker-vs-retry]]), and cap the overall share of traffic that retries may represent — the retry budget.

> [!WARNING] Do not retry "overloaded" signals immediately
> A 503 or 429 means the server is protecting itself from too much work. An immediate retry is exactly the extra work it was trying to refuse. Always wait before retrying these, and count them against a retry budget.

## Retry Budgets {#c12-retry-budgets}

A **retry budget** limits retries as a proportion of normal traffic, across all requests a client sends, rather than per individual request. Per-request attempt caps ("at most 3 attempts") bound how long one request can take, but they do not bound total load: if every request is failing, a cap of 3 triples traffic. A budget says instead, for example, "retries may add at most 10% on top of first attempts". When things are healthy and failures are rare, every failure can be retried; when everything is failing, the budget runs out quickly and retries stop, so the dependency sees roughly its normal load rather than a multiple of it.

### The token-bucket form

A simple way to implement a budget is a bucket of tokens. Each retry costs one token. Each successful request adds a fraction of a token, so a client earns retry capacity by succeeding. The bucket has a maximum, so a long healthy period cannot store up an unlimited burst. gRPC's retry throttling works this way (its service config has `maxTokens` and `tokenRatio`; a failure removes a token, a success adds `tokenRatio`, and retries are disabled while the bucket is at or below half full). AWS SDKs use a similar retry quota in their standard retry mode. Google's SRE book describes a related ratio approach: allow retries only while they are under about 10% of requests.

The program below sends 1,000 requests, each allowed up to 3 attempts, against a healthy dependency (1% of requests fail persistently) and against one in full outage, with and without a budget.

```java title="RetryBudgetDemo.java"
public class RetryBudgetDemo {
    // Token-bucket retry budget: successes refill, retries spend.
    static final class RetryBudget {
        private final double maxTokens, refillPerSuccess;
        private double tokens;
        RetryBudget(double maxTokens, double refillPerSuccess) {
            this.maxTokens = maxTokens; this.refillPerSuccess = refillPerSuccess;
            this.tokens = maxTokens;
        }
        void onSuccess() { tokens = Math.min(maxTokens, tokens + refillPerSuccess); }
        boolean tryAcquireRetry() {
            if (tokens < 1) return false;
            tokens -= 1;
            return true;
        }
    }

    // Sends `requests` calls; each fails if failing.test(i). Returns attempts sent.
    static int run(int requests, int maxAttempts, RetryBudget budget,
                   java.util.function.IntPredicate failing) {
        int sent = 0;
        for (int i = 0; i < requests; i++) {
            for (int attempt = 1; attempt <= maxAttempts; attempt++) {
                if (attempt > 1 && budget != null && !budget.tryAcquireRetry()) break;
                sent++;
                if (!failing.test(i)) {
                    if (budget != null) budget.onSuccess();
                    break;
                }
            }
        }
        return sent;
    }

    public static void main(String[] args) {
        java.util.function.IntPredicate healthy = i -> i % 100 == 0; // 1% fail
        java.util.function.IntPredicate outage  = i -> true;         // 100% fail

        System.out.println("1000 requests, up to 3 attempts each");
        System.out.println("healthy, no budget : " + run(1000, 3, null, healthy) + " attempts");
        System.out.println("healthy, budget    : "
                + run(1000, 3, new RetryBudget(10, 0.1), healthy) + " attempts");
        System.out.println("outage,  no budget : " + run(1000, 3, null, outage) + " attempts");
        System.out.println("outage,  budget    : "
                + run(1000, 3, new RetryBudget(10, 0.1), outage) + " attempts");
    }
}
```

```output
1000 requests, up to 3 attempts each
healthy, no budget : 1020 attempts
healthy, budget    : 1020 attempts
outage,  no budget : 3000 attempts
outage,  budget    : 1010 attempts
```

In the healthy case the budget is invisible: ten requests fail and each uses its two retries (20 extra attempts), and the successes in between keep refilling the bucket. In the outage, the unbudgeted client triples the load on the failing dependency — 3,000 attempts for 1,000 requests. The budgeted client spends its 10 stored tokens on the first few failures, earns nothing back because nothing succeeds, and from then on sends only first attempts: 1,010 in total. The dependency sees essentially normal load, which gives it a chance to recover. The refill rate of 0.1 per success sets the steady-state budget: at most one retry per ten successful requests, a 10% ceiling.

### Choosing and operating a budget

A budget of 10–20% extra load is a common starting point. Keep it per client instance and per dependency, so one failing dependency cannot spend the budget for another. When the budget is exhausted, the request fails immediately with the original error; log and count that, because "retry budget exhausted" is a strong incident signal. Retry budgets complement, rather than replace, per-request caps (which bound one request's latency), deadlines (which bound time) and circuit breakers (which stop first attempts too when a dependency is clearly down).

## In real systems

**Client libraries and SDKs.** AWS SDKs retry throttling and transient errors with backoff and jitter by default (the standard retry mode makes 3 attempts in total). Resilience4j `Retry` defaults to 3 attempts with a 500 ms wait. Spring Retry's `@Retryable` defaults to 3 attempts. Defaults like these mean you may already have retries you did not choose — and if two such libraries wrap the same call, you have amplification inside one process.

**Service meshes and proxies.** Envoy and Istio can retry at the proxy, configured per route with conditions such as `5xx`, `reset` and `connect-failure`, and Envoy supports a retry budget as a percentage of active requests. If the mesh retries, application code should usually not retry the same call.

**Message consumers.** A Kafka or SQS consumer that fails to process a message retries by redelivery. Spring Kafka's `DefaultErrorHandler` retries with a configurable back-off and then hands the record to a recoverer such as `DeadLetterPublishingRecoverer`, which writes it to a dead-letter topic ([[c11-dlq]]). Because redelivery is at-least-once, consumers must be idempotent ([[c11-idempotent-consumers]]).

**Hedged requests.** For latency-sensitive reads, a client can send a second copy of a request to another replica if the first has not answered after, say, the p95 latency, and use whichever responds first. This is **hedging**, not a retry: it fires before any failure, to cut tail latency. It is only appropriate for idempotent reads and adds load, so it is usually limited to a small percentage of requests. gRPC supports it as a `hedgingPolicy` alternative to its `retryPolicy`.

## Trade-offs and alternatives

Retries buy a higher success rate for transient failures at the cost of extra load, longer worst-case latency and the need for idempotency on writes. They are the right tool for independent, short-lived failures on safe operations. They are the wrong tool when the dependency is overloaded (a circuit breaker or load shedding is better), when the error is permanent, or when the user is better served by a fast failure and a fallback ([[c12-graceful-degradation]]). For work that does not need an immediate answer, moving it to a queue with consumer-side retries and a dead-letter queue is often better than making a user wait through synchronous retries.

## Common mistakes

- **Retrying every exception.** Retrying a 400 or a `NullPointerException` only delays the inevitable error. Classify explicitly.
- **Retrying non-idempotent writes without a key.** A timed-out `POST` may have succeeded; retrying duplicates it. Use idempotency keys or do not retry.
- **Retrying at every layer.** Attempts multiply; three attempts at five layers is 243. Pick one layer.
- **Retrying immediately.** Back-to-back retries hit the same transient condition and synchronise across clients. Back off with jitter.
- **Ignoring the deadline.** Retries that run past the caller's timeout produce answers nobody reads. Check remaining time before each attempt.
- **No budget, no metrics.** Without a budget, retries triple load in an outage; without metrics on retry rate, you will not see it happening.

## Interview perspective

*"Design retries for a payment API."* A strong answer starts with safety: the client generates an idempotency key per payment attempt and reuses it on every retry; the server stores key → result. Then classification: retry connect failures, timeouts, 502/503/504 and 429 with backoff and jitter; never retry 4xx validation or card-declined responses. Then limits: 2–3 attempts within the checkout deadline, a retry budget, a circuit breaker on the provider, and reconciliation for payments left in an unknown state.

*"Why can retries make an outage worse?"* — amplification across layers (show the `3^n` arithmetic), retry storms on recovery, metastable failure; then the mitigations. A good follow-up: *"Retry vs hedged request?"* — retries respond to failure; hedges respond to slowness and must be limited to idempotent reads.

## Practice

1. Classify these for a `PUT /profile` and a `POST /orders` (without a key): connection refused, read timeout, 503, 422, 409, 429.
2. A chain of four services each retries twice (3 attempts). How many calls reach the last service per user request when it is down? Redesign so the total is at most 3.
3. Extend `RetryBudgetDemo` with an outage that lasts for requests 200–399 only. How many attempts are sent, and how quickly does the budget refill afterwards?
4. Add a deadline check to `RetryDemo.withRetries` so it stops retrying when fewer than 100 ms remain.

```quiz
Q: A `POST /orders` request without an idempotency key gets a read timeout after the request body was fully sent. What should an automatic retry policy do?
- [ ] Retry, because a timeout is a transient error
- [x] Not retry automatically, because the order may already have been created
- [ ] Retry with a longer timeout
- [ ] Convert the request to a GET and retry
> The failure is ambiguous: the server may have processed the order and been slow to reply. Retrying a non-idempotent request could create a duplicate. "Transient" describes the error, not the safety of the operation; with an idempotency key, retrying would be safe.
```

```quiz
Q: Each of four layers makes up to 3 attempts. How many requests reach the bottom dependency for one user action when it fails every time?
- [ ] 12
- [ ] 27
- [x] 81
- [ ] 243
> Attempts multiply: 3 × 3 × 3 × 3 = 3⁴ = 81. Adding them (12) is the tempting mistake; retries at each layer repeat the entire subtree below it. 243 would be five layers.
```

```quiz
Q: What does a retry budget protect against that a per-request limit of 3 attempts does not?
- [ ] A single request taking too long
- [ ] Duplicate side effects from retries
- [x] Total load multiplying when most requests are failing
- [ ] Permanent errors being retried
> A per-request cap still allows every failing request to retry, so a full outage triples traffic. A budget caps retries as a share of overall traffic, so retries largely stop when everything fails. It does nothing for duplicates (idempotency) or classification.
```

## Quick revision {#quick-revision}

- Retry = resend after a transient failure; helps only for independent failures, not shared causes.
- Ask: should it be retried (transient?), is it safe (idempotent?), can we afford it (budget, deadline)?
- Retry: 408, 429 (after waiting), 502, 503, 504, connection refused/reset, timeouts. 500: once at most. Do not retry 400/401/403/404/422; 409 means re-read and resubmit.
- Refused / connect timeout: request never arrived, safe even for POST. Read timeout after send: ambiguous.
- Idempotent HTTP methods: GET, HEAD, OPTIONS, PUT, DELETE. POST/PATCH need an `Idempotency-Key`.
- DB: retry the whole transaction on deadlock (`40P01`) or serialization failure (`40001`); never on unique violation.
- Amplification = attempts ^ layers (3 at 5 layers = 243). Retry at one layer only.
- Retry storm on recovery; metastable failure keeps the system down after the trigger is gone.
- Retry budget: token bucket, success adds a fraction, retry costs 1; caps retries to ~10–20% of traffic.
- Combine with backoff + jitter, deadlines, circuit breakers, load shedding; measure retry rate.
- Hedging = duplicate after a delay to cut tail latency; idempotent reads only.

## Key takeaways {#key-takeaways}

- Retries hide transient, independent failures; they do nothing for permanent or shared-cause failures.
- Classify errors on two axes: whether a retry can succeed, and whether repeating the operation is safe.
- Non-idempotent writes need idempotency keys before they can be retried automatically.
- Retries multiply across layers and clients; retry in one layer, with few attempts.
- A retry budget caps retries as a share of traffic, so a full outage does not multiply load.
- Retries must fit inside the deadline and be paired with backoff, jitter and circuit breakers.
