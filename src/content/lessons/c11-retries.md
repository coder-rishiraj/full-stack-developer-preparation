---
summary: Retries let Kafka producers and consumers ride out brief failures — a broker leadership change, a database timeout — without losing data or paging anyone. This lesson explains producer retries and why idempotence makes them safe, blocking consumer retries with Spring's DefaultErrorHandler, how to classify errors, how backoff works, and non-blocking retry topics that keep a partition moving.
difficulty: intermediate
minutes: 45
objectives:
  - Distinguish producer retries from consumer retries and explain what makes each safe
  - Classify errors as retryable or permanent and route permanent failures straight to a dead-letter topic
  - Configure bounded exponential backoff and explain its interaction with max.poll.interval.ms
  - Compare blocking retries with non-blocking retry topics, including their effect on ordering
  - Design a retry policy for a consumer that calls an unreliable external service
---

## Introduction

Most failures in a distributed system are brief. A partition leader moves to another broker and the producer's request lands on the old one. A database fails over and refuses connections for ten seconds. A payment gateway times out under load. Trying again a moment later usually works.

**Retrying** is the automatic re-attempt of a failed operation. In Kafka systems it happens in two different places with different mechanics: the **producer** retries sending records to brokers, and the **consumer** retries processing records in your own code. Kafka handles the first for you; the second is your application's responsibility (usually through Spring for Apache Kafka).

Retries have a dark side. A message that can never succeed — malformed JSON, a reference to a customer that does not exist — is a **poison pill**: retried forever, it blocks every record behind it in the partition and consumer lag grows without bound. So every retry policy has two halves: retry transient errors with backoff, and stop quickly on permanent ones, handing the record to a [[c11-dlq|dead-letter queue]].

## Before you start

- [[c11-at-most-once]] — at-least-once delivery; retries are one source of duplicates.
- [[c11-idempotent-consumers]] — what makes re-running a handler safe.
- [[c11-idempotent-producer]] and [[c11-max-in-flight]] — producer-side duplicate and ordering protection.
- [[c11-max-poll]] — the poll interval limit that blocking retries can exceed.

## The intuition

Calling a busy shop: if the line is engaged, you wait a minute and call again, then wait longer, and after a few tries you give up and email instead. You do not redial every second forever (that is what jams the line for everyone), and if the recorded message says "this number does not exist", you do not redial at all. Wait-and-retry with growing gaps, a limit, a fallback, and recognising hopeless cases: that is a retry policy.

## Producer retries

When a send fails with a **retriable** error — `NotLeaderOrFollowerException` during a leader election, a request timeout, a disconnected broker — the producer client resends the batch itself. Your code sees nothing unless retries run out.

The relevant settings (Apache Kafka 3.x client):

| Setting | Default | Meaning |
|---|---|---|
| `retries` | `Integer.MAX_VALUE` | Retry count; effectively unbounded, so the time limit governs |
| `delivery.timeout.ms` | 120000 | Upper bound on the whole send, including retries; then the callback gets an error |
| `retry.backoff.ms` | 100 | Wait before a retry (Kafka 3.7+ grows it exponentially up to `retry.backoff.max.ms`, default 1000) |
| `enable.idempotence` | `true` (since 3.0) | Broker drops duplicate batches caused by retries |
| `max.in.flight.requests.per.connection` | 5 | With idempotence, up to 5 keeps per-partition order |

Two problems used to make producer retries risky, and idempotence solves both. **Duplicates**: if a batch was written but the acknowledgement was lost, the retry writes it again — unless the broker recognises the producer id and sequence number and drops it. **Reordering**: with several requests in flight, batch 1 can fail and be retried after batch 2 succeeded, so batch 2 lands first — unless sequence numbers force the broker to reject out-of-order batches until the gap is filled. With `enable.idempotence=true` (the default), producer retries are safe; turning it off while keeping retries brings both problems back.

**Non-retriable** producer errors — `RecordTooLargeException`, serialization failures, authorization errors — fail immediately. Handle them in the send callback; retrying will not help.

## Consumer retries

When your listener throws, nothing in Kafka retries for you. The broker does not know a record "failed"; it only knows the group's committed offset. What happens next depends on your consumer code. With the plain client, an exception that escapes the poll loop typically crashes the consumer, and the record is redelivered to whichever instance next owns the partition — at-least-once, but with no backoff and no limit.

Spring for Apache Kafka (in Spring Boot 3) adds a proper policy through the container's **error handler**. The default, `DefaultErrorHandler`, performs **blocking retries**: it seeks the partition back to the failed record so the next poll delivers it again, waits according to a `BackOff`, and after the retries are exhausted calls a **recoverer**. Its out-of-the-box back-off is `FixedBackOff(0, 9)` — nine retries with no delay, ten attempts in all — and its default recoverer only logs the record and moves on, which means the record is skipped. That is rarely what you want in production, so configure both:

```java title="KafkaErrorConfig.java (fragment of a Spring Boot 3 application)"
@Bean
DefaultErrorHandler errorHandler(KafkaTemplate<Object, Object> template) {
    var recoverer = new DeadLetterPublishingRecoverer(template);   // to <topic>.DLT

    var backOff = new ExponentialBackOffWithMaxRetries(3);         // 3 retries, 4 attempts
    backOff.setInitialInterval(1_000);   // 1 s, then 2 s, then 4 s
    backOff.setMultiplier(2.0);
    backOff.setMaxInterval(10_000);

    var handler = new DefaultErrorHandler(recoverer, backOff);
    handler.addNotRetryableExceptions(InvalidOrderException.class); // straight to the DLT
    return handler;
}
```

Spring Boot applies a single `CommonErrorHandler` bean to its auto-configured listener container factory. `ExponentialBackOffWithMaxRetries` takes the number of *retries*, not attempts; `FixedBackOff(1000L, 3)` likewise means three retries one second apart. The recoverer publishes the failed record to a dead-letter topic, after which the offset is committed and the partition moves on.

### Retryable versus permanent errors

The most important design decision is which exceptions to retry. Retrying a permanent error wastes the whole backoff schedule and delays every record behind it; sending a transient error to the DLQ immediately creates manual work for a problem that would have fixed itself.

| Retry with backoff | Do not retry |
|---|---|
| Timeouts calling a database or HTTP service | Deserialization failures (bytes are not valid JSON/Avro) |
| Connection refused during a failover | Validation errors in the payload |
| HTTP 503, 429 (respecting `Retry-After`) | HTTP 400, 404, 422 for this payload |
| Optimistic-locking conflicts | `ClassCastException`, `NullPointerException` from a code bug (retrying gives the same result) |

`DefaultErrorHandler` already treats several exceptions as not retryable, including `DeserializationException`, `MessageConversionException` and `ClassCastException`; `addNotRetryableExceptions` extends the list, or you can invert it with `defaultFalse()` and list only the retryable ones. To see deserialization errors in the handler at all, configure `ErrorHandlingDeserializer` as the consumer's deserializer; otherwise the failure happens inside `poll()` before your listener runs.

### A simulation of the policy

The program below models the handler's decision logic with no Kafka dependency: a gateway that times out twice and then succeeds, a payload that can never succeed, exponential backoff from 1 s doubling, three retries.

```java title="RetryDemo.java"
import java.util.*;

public class RetryDemo {
    static class TransientException extends RuntimeException {
        TransientException(String m) { super(m); }
    }
    static class PermanentException extends RuntimeException {
        PermanentException(String m) { super(m); }
    }

    // Fails twice with a timeout, then succeeds: a gateway that is briefly overloaded.
    static int gatewayCalls = 0;
    static String callGateway(String payload) {
        if (payload.isBlank()) throw new PermanentException("empty payload");
        gatewayCalls++;
        if (gatewayCalls <= 2) throw new TransientException("timeout");
        return "charged " + payload;
    }

    static String handle(String payload, int maxRetries, long initialMs, double multiplier) {
        long delay = initialMs;
        for (int attempt = 1; ; attempt++) {
            try {
                String r = callGateway(payload);
                System.out.println("attempt " + attempt + ": ok");
                return r;
            } catch (PermanentException e) {
                System.out.println("attempt " + attempt + ": " + e.getMessage()
                    + " (not retryable)");
                return "DLQ";
            } catch (TransientException e) {
                if (attempt > maxRetries) {
                    System.out.println("attempt " + attempt + ": retries exhausted");
                    return "DLQ";
                }
                System.out.println("attempt " + attempt + ": " + e.getMessage()
                    + ", retry in " + delay + " ms");
                // A real consumer would sleep or pause here; the demo only reports it.
                delay = (long) (delay * multiplier);
            }
        }
    }

    public static void main(String[] args) {
        System.out.println(handle("order-7", 3, 1000, 2.0));
        System.out.println(handle(" ", 3, 1000, 2.0));
    }
}
```

```output
attempt 1: timeout, retry in 1000 ms
attempt 2: timeout, retry in 2000 ms
attempt 3: ok
charged order-7
attempt 1: empty payload (not retryable)
DLQ
```

The transient failure recovers on the third attempt after waiting 1 s and 2 s. The permanent one goes to the DLQ on the first attempt instead of burning 7 s of backoff on a payload that cannot succeed. Note that the gateway was called three times for `order-7`: if the first call had actually charged the card before timing out, a non-idempotent gateway call would have charged it again. **Retries are only safe when the handler is idempotent.**

### Backoff

**Backoff** is the wait between attempts. A **fixed** backoff waits the same time each time; **exponential** backoff multiplies it (1 s, 2 s, 4 s...) with a cap, giving a struggling dependency progressively more room. Adding **jitter** — a random fraction of the delay — spreads out retries from many consumers that failed at the same moment, so they do not hit the recovering service in synchronised waves (the **thundering herd**).

### The max.poll.interval.ms trap

Blocking retries happen on the consumer thread. While it waits and re-attempts, it is not completing the work from its last `poll()`. If the time between polls exceeds `max.poll.interval.ms` (default 300000 ms, 5 minutes), the group coordinator evicts the consumer and rebalances its partitions. The new owner starts from the committed offset and the retry cycle starts again elsewhere — a rebalance storm that makes lag worse. Spring's handler performs the retry through re-polling, but the *total* time spent on one batch still has to fit. Keep the sum of back-offs well under the poll interval, or move long retries off the main topic.

## Retry Topics & Backoff {#c11-retry-topics}

**Retry topics** implement **non-blocking retries**: instead of waiting on the consumer thread, a failed record is published to a separate topic and the main partition carries on with the next record. A consumer of the retry topic processes it later, after the backoff delay. If it fails again it moves to the next retry topic with a longer delay, and finally to a dead-letter topic.

```mermaid title="Non-blocking retries with delay topics"
flowchart LR
    M["orders"] --> C1["main consumer"]
    C1 -->|fail| R1["orders-retry-0 (1 s)"]
    R1 --> C2["retry consumer"]
    C2 -->|fail| R2["orders-retry-1 (2 s)"]
    R2 --> C3["retry consumer"]
    C3 -->|fail| D["orders-dlt"]
    C1 -->|ok| OK["commit"]
```

### Why use them

Blocking retries hold up the partition: a record waiting 30 s for a dependency blocks thousands of healthy records behind it, and long waits run into `max.poll.interval.ms`. Retry topics decouple the two: the main flow stays fast, and slow, failing records drain separately. They suit long backoffs (minutes) and dependencies that fail for one record but not others (for example, one merchant's API is down).

### How delays work

Kafka has no delayed delivery; a record in a retry topic is readable immediately. The retry consumer therefore stores the due time (Spring writes it in a header) and, when it reads a record that is not yet due, **pauses that partition** until the due time, then resumes. Because records in one retry topic all share the same delay and arrive in order, waiting for the head of the partition is enough. This is why each delay usually gets its own topic: mixing delays in one topic would make a 1-minute record wait behind a 10-minute one.

### Spring's @RetryableTopic

Spring for Apache Kafka builds the topics, consumers and routing from an annotation:

```java title="OrderRetryListener.java (fragment of a Spring Boot 3 application)"
@RetryableTopic(
    attempts = "4",                                      // 1 original + 3 retries
    backoff = @Backoff(delay = 1_000, multiplier = 2.0, maxDelay = 10_000),
    exclude = { InvalidOrderException.class })           // straight to the DLT
@KafkaListener(topics = "orders")
void onOrder(OrderEvent event) {
    fulfilment.process(event);
}

@DltHandler
void onDeadLetter(OrderEvent event) {
    log.warn("order {} sent to DLT", event.orderId());   // alert, store for replay
}
```

`attempts` counts the original delivery (default 3). Retry topics get a `-retry` suffix and the dead-letter topic `-dlt` by default (with exponential backoff, each delay level gets its own suffixed topic). Topics are created automatically if the application has permission; in locked-down clusters create them up front.

### The cost: ordering

Non-blocking retries **give up per-key ordering**. If `OrderCreated` for order 42 fails and moves to a retry topic, `OrderCancelled` for order 42 behind it is processed first on the main topic. If your handler depends on order ([[c11-ordering]]), either use blocking retries for that topic, or make the handler tolerate out-of-order events (version checks, state-machine guards that reject impossible transitions and retry them), or park all later events for a key whose earlier event is in retry.

| | Blocking (DefaultErrorHandler) | Non-blocking (retry topics) |
|---|---|---|
| Partition progress during retry | Stalled | Continues |
| Per-key ordering | Preserved | Lost for retried records |
| Max practical backoff | Seconds (poll interval) | Minutes to hours |
| Extra infrastructure | None | Retry and DLT topics, consumers |

## In real systems

- Producers run with defaults (`enable.idempotence=true`, unbounded retries within `delivery.timeout.ms`) and alert on send-callback errors.
- Consumers use a few short blocking retries for blips, and retry topics for dependencies with longer outages, ending in a DLT with alerting.
- Teams track retry counts and retry-topic lag per topic. A spike usually means a downstream outage; DLT growth means a permanent failure class.
- Circuit breakers (for example Resilience4j) complement retries: when a dependency is clearly down, stop calling it and pause the consumer rather than retrying every record.

## Trade-offs and alternatives

Retries buy automatic recovery from transient faults at the price of extra latency, consumer lag during storms, duplicate side effects for non-idempotent handlers, and — with retry topics — ordering. The alternatives are skipping failures (at-most-once for that record, data lost) or sending everything to a DLQ immediately (every blip becomes manual work). Pausing the whole consumer while a dependency is down, then resuming, is a better fit than per-record retries when *every* record will fail.

## Common mistakes

- **Retrying forever on a parse error.** The partition stalls permanently. Classify deserialization and validation errors as not retryable.
- **Retrying a non-idempotent side effect.** Each retry repeats the charge or email. Make the handler idempotent first.
- **Long blocking backoff.** Exceeds `max.poll.interval.ms`, triggers rebalances and repeats the work elsewhere.
- **Turning off producer idempotence while keeping retries.** Brings back duplicates and reordering.
- **Leaving Spring's default recoverer.** After ten fast attempts the record is logged and skipped — silent loss.
- **Using retry topics for order-sensitive events** without handling out-of-order arrival.

## Interview perspective

**"How do you retry a failed Kafka message?"** Distinguish producer retries (built in, safe with idempotence) from consumer processing retries (application-level). Describe bounded exponential backoff, classifying exceptions, and a DLQ at the end; mention `DefaultErrorHandler` with `DeadLetterPublishingRecoverer`.

**"Are producer retries safe?"** Yes with `enable.idempotence=true` (default since Kafka 3.0): the broker discards duplicate batches by producer id and sequence number, and ordering holds with up to 5 in-flight requests.

**"What is the risk of infinite retries?"** A poison pill blocks the partition, lag grows, and with blocking retries a rebalance storm can follow. Follow-up: how do retry topics avoid this, and what do they cost? (Ordering.)

## Practice

1. Change `RetryDemo` so the gateway fails five times. Predict the output with three retries, then add a jitter of up to 20% using a seeded `Random` and print the delays.
2. List five exceptions your order service might throw and classify each as retryable or not, with a reason.
3. A listener's backoff is 30 s, 60 s, 120 s, 240 s with blocking retries. What happens with the default `max.poll.interval.ms`? Propose a fix.
4. Order events for the same order must be processed in order. Design a retry strategy that does not break this.

```quiz
Q: Why are producer retries safe with the default configuration in Kafka 3.x, but were risky with `enable.idempotence=false`?
- [ ] The broker retries on the producer's behalf
- [x] The broker uses the producer id and per-partition sequence numbers to drop duplicate batches and reject out-of-order ones
- [ ] Retries are disabled by default
- [ ] Consumers filter duplicates automatically
> A retry after a lost acknowledgement would write the batch twice, and several in-flight requests could land out of order. Idempotence makes the partition leader recognise a batch it already has and enforce sequence order. Consumers do no such filtering.
```

```quiz
Q: What is the main cost of moving failed records to retry topics instead of retrying in place?
- [ ] Records can be lost when they move between topics
- [ ] The main partition stalls until the retry succeeds
- [x] Later records with the same key can be processed before the retried one, breaking per-key order
- [ ] Retry topics cannot use exponential backoff
> The main consumer moves on while the failed record waits elsewhere, so ordering within a key is no longer guaranteed. Stalling is the drawback of blocking retries, not of retry topics, and each retry topic can carry a different, growing delay.
```

## Quick revision {#quick-revision}

- Producer retries: automatic for retriable errors; bounded by `delivery.timeout.ms` (120 s); safe because idempotence (default since 3.0) dedupes by PID + sequence and keeps order with ≤5 in flight.
- Consumer retries: application-level. Spring `DefaultErrorHandler` = blocking retries (seek back + backoff) then recoverer; default `FixedBackOff(0, 9)` and log-and-skip — configure a DLT recoverer.
- `FixedBackOff(interval, retries)`; `ExponentialBackOffWithMaxRetries(retries)` with initial interval, multiplier, max interval.
- Classify: timeouts, 503/429, failovers → retry; deserialization, validation, 4xx, code bugs → DLT immediately.
- Exponential backoff + jitter avoids thundering herds. Blocking backoff must fit inside `max.poll.interval.ms` (5 min).
- Retry topics: non-blocking, one topic per delay, partition paused until due; `@RetryableTopic(attempts, backoff)`, `@DltHandler`; cost is per-key ordering.
- Retries require idempotent handlers.

## Key takeaways {#key-takeaways}

- Producer retries are built in and safe with idempotence; consumer retries are your responsibility.
- Every retry policy needs a limit, backoff and a destination for failures that do not recover.
- Classifying errors as retryable or permanent prevents both wasted delay and needless manual work.
- Blocking retries keep order but stall the partition and can trigger rebalances; retry topics keep the partition moving but give up per-key order.
- Retrying is only safe when re-running the handler cannot repeat a side effect.
