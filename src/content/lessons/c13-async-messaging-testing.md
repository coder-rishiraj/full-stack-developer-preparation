---
summary: Code that runs on other threads, reacts to messages or depends on the current time cannot be tested with the usual "call, then assert" shape. You will learn to wait for asynchronous outcomes with Awaitility, test Kafka producers and listeners, control time through a Clock, force race conditions deterministically, and diagnose and quarantine flaky tests.
difficulty: intermediate
minutes: 60
objectives:
  - Explain why Thread.sleep makes asynchronous tests both slow and flaky, and replace it with polling assertions in Awaitility
  - Design Kafka producer and listener tests at the right level, from MockProducer to a real broker in Testcontainers
  - Inject a java.time.Clock so expiry, scheduling and time-zone logic can be tested without waiting
  - Write a concurrency test that forces a specific interleaving with latches instead of hoping for one
  - Diagnose a flaky test by its root cause and run a quarantine process that does not hide real bugs
---

## Introduction

A unit test usually has a simple shape: arrange some inputs, call a method, assert on what it returned. That shape assumes the work is finished when the method returns. A large part of backend code breaks that assumption. A REST endpoint publishes an `OrderPlaced` event and returns `202 Accepted`; the real work happens later in a Kafka listener on another thread. A scheduled job runs every minute. A password-reset token is valid "for 15 minutes". A cache refreshes in the background. Two requests try to book the same seat at the same moment.

For all of these, "call, then assert" fails in one of two ways. If you assert immediately, the work has not happened yet and the test fails even though the code is correct. If you add `Thread.sleep(2000)` before the assertion, the test usually passes, but it is slow on a fast machine and still fails on a slow CI runner when the work takes 2.1 seconds. The result is a **flaky test**: one that passes and fails on the same code. Flaky tests are worse than missing tests, because teams learn to click "re-run" and then ignore the failure that one day is real.

This lesson teaches the techniques that make asynchronous, message-driven and time-dependent code testable in a way that is both fast and deterministic:

- **Waiting correctly** for an outcome with a polling assertion ([[c13-awaitility]]).
- **Testing Kafka producers and listeners** at different levels of realism ([[c13-kafka-test]]).
- **Controlling time** through an injected `Clock` instead of reading the system clock ([[c13-clock-time]]).
- **Forcing race conditions** so a concurrency test fails every time the bug is present ([[c13-concurrency-tests]]).
- **Diagnosing and quarantining flaky tests** when they appear anyway ([[c13-flaky-tests]]).

## Before you start

- [[c13-unit-testing]] and [[c13-junit]] — the structure of a JUnit 5 test and its assertions.
- [[c13-integration-testing]] and [[c13-testcontainers]] — what it means to run a test against a real dependency in a container. Needed for the Kafka section.
- [[c3-race-conditions]] and [[c3-countdownlatch]] — what a race is and how a latch makes one thread wait for another.
- [[c11-consumers]] and [[c11-producers]] — the basics of a Kafka producer, consumer, topic and offset.

## The intuition

Think of testing a restaurant kitchen. You place an order and want to check that the soup arrives. Checking the table the instant you order is pointless; the soup cannot be there yet. Deciding "I will look again in exactly ten minutes" is also poor: some days the soup takes eight minutes and you wasted two; some days it takes eleven and you wrongly report the kitchen broken. The sensible approach is to glance at the table every few seconds and stop as soon as the soup arrives, while giving up after a generous limit such as thirty minutes. That is a **polling assertion**, and it is the core of everything in this lesson.

Time and concurrency need a different trick. If the question is "does the kitchen throw the soup away after it has been sitting for an hour?", you do not want to wait an hour. You want to control the kitchen's clock. And if the question is "what happens when two waiters grab the last bowl at the same moment?", you do not want to wait for that coincidence; you want to tell both waiters to stop exactly at the dangerous point and then release them together. Each technique in this lesson is one of these three ideas: **wait for a condition, control the clock, or control the interleaving**.

## Why asynchronous tests go wrong

Before looking at tools, it helps to name the three outcomes an asynchronous assertion can have:

| Situation | Immediate assertion | `Thread.sleep(n)` then assert | Polling assertion |
|---|---|---|---|
| Work finishes quickly | Fails (too early) | Passes, but always waits `n` | Passes as soon as the work is done |
| Work finishes slowly but correctly | Fails | Fails if slower than `n` | Passes, as long as it is under the timeout |
| Work never happens (real bug) | Fails | Fails after `n` | Fails after the timeout, with a clear message |

The polling assertion is the only column that is right in every row. Its cost in the bug case is the timeout, which is why timeouts should be generous (seconds, not milliseconds) but not enormous: a timeout only matters when something is already broken.

There is a second, quieter problem: **asserting that something did not happen**. "The listener must not send a second email" cannot be proven by polling, because absence never becomes true at a particular moment. The honest options are to wait a fixed period and check that the condition stayed false (Awaitility's `during`, shown below), or better, to wait for a later *positive* signal that proves the earlier work is finished — for example, send a second marker message and wait until it is processed, then check that only one email was sent. The marker approach is faster and more reliable because it does not guess at a duration.

## Awaitility for Async Assertions {#c13-awaitility}

**Awaitility** is a small Java library for writing polling assertions. Instead of sleeping for a fixed time, you describe the condition you expect and the longest you are willing to wait; Awaitility re-evaluates the condition at a regular interval and returns as soon as it holds, or fails with a descriptive error once the time is up. It exists because the alternative — hand-written `while` loops with `Thread.sleep` — is repetitive and easy to get wrong.

### What polling does

It helps to see the mechanism without the library first. The program below is a minimal version of Awaitility's core loop: evaluate a condition, return if it is true, fail if the deadline has passed, otherwise sleep for the poll interval and try again. A background task changes an order's status after about 300 ms.

```java title="PollDemo.java"
import java.time.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import java.util.function.BooleanSupplier;

public class PollDemo {
    // A tiny version of what Awaitility does: poll a condition until it holds or time runs out.
    static int await(BooleanSupplier condition, Duration atMost, Duration interval)
            throws InterruptedException {
        long deadline = System.nanoTime() + atMost.toNanos();
        int polls = 0;
        while (true) {
            polls++;
            if (condition.getAsBoolean()) return polls;
            if (System.nanoTime() >= deadline)
                throw new AssertionError("condition not met within " + atMost);
            Thread.sleep(interval.toMillis());
        }
    }

    public static void main(String[] args) throws Exception {
        AtomicReference<String> status = new AtomicReference<>("PENDING");
        ScheduledExecutorService worker = Executors.newSingleThreadScheduledExecutor();
        worker.schedule(() -> status.set("SHIPPED"), 300, TimeUnit.MILLISECONDS);

        await(() -> status.get().equals("SHIPPED"), Duration.ofSeconds(2), Duration.ofMillis(50));
        System.out.println("status = " + status.get());

        try {
            await(() -> status.get().equals("DELIVERED"), Duration.ofMillis(200), Duration.ofMillis(50));
        } catch (AssertionError e) {
            System.out.println("failed: " + e.getMessage());
        }
        worker.shutdown();
    }
}
```

```output
status = SHIPPED
failed: condition not met within PT0.2S
```

The first wait returns after roughly 300 ms, not after the 2-second limit: that is the speed advantage over sleeping. The second wait never becomes true and fails once 200 ms have passed, with a message saying what was expected. Notice also that `status` is an `AtomicReference`. The condition is read on the test thread while the worker writes it on another thread; without a thread-safe holder (or `volatile`), the test thread is not guaranteed to see the update at all (see [[c3-volatile-visibility]]). Awaitility does not remove that requirement.

### The Awaitility API

With the library (`org.awaitility:awaitility`, version 4.x), the same test reads like a sentence. This is a fragment from a JUnit 5 test class; `orderService` and `orderRepository` would be real or Spring-injected collaborators.

```java title="OrderShippingTest.java (fragment)"
import static org.awaitility.Awaitility.await;
import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;

@Test
void orderIsShippedAfterPaymentEvent() {
    orderService.place(new PlaceOrder("order-42", 3));

    await().atMost(Duration.ofSeconds(10))
           .pollInterval(Duration.ofMillis(100))
           .untilAsserted(() ->
               assertThat(orderRepository.findStatus("order-42")).isEqualTo("SHIPPED"));
}
```

The main building blocks are:

- **`atMost(duration)`** — the timeout. Awaitility's default is 10 seconds if you do not set one.
- **`pollInterval(duration)`** — how often the condition is re-checked; the default is 100 ms.
- **`pollDelay(duration)`** — how long to wait before the first check. Useful mainly with `during`.
- **`until(callable)`** — waits until a `Callable<Boolean>` returns true. Variants such as `until(supplier, matcher)` take a Hamcrest matcher, and `untilAtomic` works with atomic variables.
- **`untilAsserted(runnable)`** — re-runs an assertion block until it stops throwing `AssertionError`. This is usually the best choice, because when the wait finally fails, the error includes the last assertion message ("expected SHIPPED but was PENDING") instead of a bare "condition was false".
- **`ignoreExceptions()`** — treat exceptions thrown by the condition as "not yet" instead of failing. Use it when, for example, a repository throws until a row exists. Prefer the narrower `ignoreException(SomeException.class)` so that unrelated bugs still fail fast.
- **`during(duration)`** — the condition must hold continuously for this period. This is how you express "the counter stays at 1 for half a second", one of the options for asserting absence discussed above.

You can change defaults for a whole test class with `Awaitility.setDefaultTimeout(...)` and friends, and restore them with `Awaitility.reset()` in an `@AfterEach`. Changing global defaults without resetting them is a classic source of tests that only fail when run in a particular order.

### Choosing values

The timeout should reflect "something is clearly broken", not "the expected time". If the work normally takes 200 ms, a 5–10 second timeout costs nothing when tests pass and gives slow CI runners plenty of room. The poll interval should be short relative to the expected time (tens to a few hundred milliseconds) but not zero: polling a database in a tight loop adds load that can itself slow the system under test.

> [!MISTAKE] Polling a value that is computed once
> `await().until(() -> result)` where `result` is a local `boolean` captured before the wait will never change. The condition must *read the current state* each time — call the repository, read the atomic, query the mock — inside the lambda.

### What Awaitility does not solve

Awaitility makes waiting correct; it does not make the system deterministic. If two listeners race and the outcome differs between runs, polling will simply observe a different outcome. It also does not help with time-based logic such as "expire after 15 minutes" — waiting 15 minutes, even politely, is not an option. That is the job of a controllable clock, covered below.

## Kafka Listener / Producer Tests {#c13-kafka-test}

Kafka code has two halves. A **producer** turns a domain event into a record (key, value, headers) and sends it to a topic. A **listener** (a consumer, in Spring usually a method annotated with `@KafkaListener`) receives records from a topic and does work: updates a database, calls another service, publishes another event. Testing Kafka code means checking both halves and, crucially, the contract between them — the serialised format, the key, the topic name — because that is where bugs hide that no single class reveals.

### Levels of Kafka testing

There are three useful levels, each catching different bugs:

| Level | Tool | Catches | Misses | Speed |
|---|---|---|---|---|
| Pure unit | Call the listener method directly; `MockProducer` / `MockConsumer` from `kafka-clients` | Business logic, which key and value are produced | Serialisation config, topic names, consumer group behaviour, retries | Milliseconds |
| Embedded broker | Spring Kafka's `@EmbeddedKafka` | Wiring, serialisers, listener container config | Differences from your production broker version and settings | Seconds |
| Real broker in a container | Testcontainers Kafka module | Same as embedded, plus real broker behaviour and versions | Multi-broker failure behaviour, production security settings | Several seconds to start |

The first rule is to keep business logic out of the listener method. A listener that only deserialises and delegates to a plain service class lets you unit test the logic with ordinary method calls, without any broker. The broker-level tests can then be few and focused on wiring.

### Producer tests

At the unit level, `MockProducer` (shipped in `org.apache.kafka:kafka-clients`) records every send so you can assert on it. With `autoComplete` set to `true`, each send completes successfully at once:

```java title="OrderEventsPublisherTest.java (fragment)"
MockProducer<String, String> producer =
    new MockProducer<>(true, new StringSerializer(), new StringSerializer());
OrderEventsPublisher publisher = new OrderEventsPublisher(producer, "orders");

publisher.orderPlaced(new Order("order-42", "customer-7", 3));

ProducerRecord<String, String> sent = producer.history().get(0);
assertThat(sent.topic()).isEqualTo("orders");
assertThat(sent.key()).isEqualTo("customer-7");   // key decides the partition, so ordering
assertThat(sent.value()).contains("\"orderId\":\"order-42\"");
```

The key assertion is not decoration. Kafka only guarantees order within a partition, and the key selects the partition (see [[c11-partition-keys]]). A refactor that changes the key from customer id to order id silently breaks "all events for a customer are processed in order", and only a test like this notices. With `autoComplete` set to `false` you can call `producer.errorNext(exception)` to test how your code handles a failed send — whether it retries, logs, or propagates.

### Listener tests against a real broker

For the listener, the valuable test sends a real record to a real topic and checks the side effect. In Spring Boot 3.1 and later, a Testcontainers broker can be wired in with `@ServiceConnection`, which sets `spring.kafka.bootstrap-servers` for you:

```java title="PaymentListenerIT.java (fragment)"
@SpringBootTest
@Testcontainers
class PaymentListenerIT {

    @Container
    @ServiceConnection
    static KafkaContainer kafka = new KafkaContainer("apache/kafka:3.8.0");

    @Autowired KafkaTemplate<String, String> template;
    @Autowired OrderRepository orders;

    @Test
    void paymentEventMarksOrderPaid() throws Exception {
        template.send("payments", "order-42", "{\"orderId\":\"order-42\",\"status\":\"OK\"}")
                .get(10, TimeUnit.SECONDS);   // make sure the send itself succeeded

        await().atMost(Duration.ofSeconds(15)).untilAsserted(() ->
            assertThat(orders.findStatus("order-42")).isEqualTo("PAID"));
    }
}
```

Here `KafkaContainer` is `org.testcontainers.kafka.KafkaContainer`, the class for the `apache/kafka` image in Testcontainers 1.20 and later; older code uses `org.testcontainers.containers.KafkaContainer` with a `confluentinc/cp-kafka` image. In Spring Kafka 3.x, `KafkaTemplate.send` returns a `CompletableFuture`, so `.get(...)` turns an asynchronous send failure into a test failure on the spot instead of a mysterious timeout later.

Three details make or break these tests:

1. **The consumer must start reading from the right place.** If the listener's consumer group has no committed offset and `auto.offset.reset` is `latest` (the Kafka default), a record sent before partitions are assigned can be skipped. Setting `spring.kafka.consumer.auto-offset-reset=earliest` in the test profile, or waiting for the listener container to be assigned partitions, removes that race.
2. **Isolate tests from each other.** Records from one test are still in the topic for the next. Use unique keys or ids per test (a random order id) and assert only on your own data, or use a unique topic per test class.
3. **Test the failure path.** Send a malformed record and assert that it lands on the dead-letter topic (see [[c11-dlq]]) instead of blocking the partition forever. A listener that throws on every retry of a "poison" record can stop all progress on that partition; the test is how you prove your error handler is configured.

`@EmbeddedKafka` runs a broker inside the test JVM and is faster to start, which is why many codebases use it. The trade-off is fidelity: it is not the same process or configuration as your production brokers. A common split is embedded or unit tests for most cases and a handful of Testcontainers tests for the critical flows. Running the actual broker in a container is covered more fully in [[c13-kafka-redis-containers]].

> [!TIP] Assert on the outcome, not on the listener being called
> A test that verifies "the listener method was invoked" passes even when the listener throws halfway through. Assert on the observable result — the database row, the outgoing event, the dead-letter record.

## Clock / Time Abstraction {#c13-clock-time}

A **clock abstraction** means that code never asks the operating system for the current time directly. Instead of calling `Instant.now()` or `LocalDate.now()` (which read the system clock), a class receives a `java.time.Clock` in its constructor and asks *that* for the time. In production you pass the real system clock; in tests you pass a clock you control. It is a small design decision that turns tests of expiry, scheduling, "today" and time-zone logic from slow and flaky into instant and exact.

### Why the system clock is a hidden dependency

Consider a method that says whether a password-reset token is still valid: `Instant.now().isBefore(token.expiresAt())`. To test the expired case you would have to wait 15 minutes, or construct a token that is already expired — which tests a different path from the one real users hit. Tests of "is today a business day?" pass on weekdays and fail on Saturdays. Tests that compute "end of month" fail on the 31st. Tests near midnight fail when the date rolls over between two `now()` calls. All of these come from one hidden dependency on real time.

`java.time.Clock` (Java 8 and later) is an abstract class with three essential methods: `instant()`, `getZone()` and `withZone(ZoneId)`. Every `now(...)` factory in `java.time` has an overload that takes a clock — `Instant.now(clock)`, `LocalDate.now(clock)`, `ZonedDateTime.now(clock)` — so code that receives a clock can still use the familiar API. Java 17 added `InstantSource`, an interface with only `instant()`, for code that needs an instant but no time zone; `Clock` implements it.

The JDK supplies several ready-made clocks:

- `Clock.systemUTC()` and `Clock.systemDefaultZone()` — the real clock, for production.
- `Clock.fixed(instant, zone)` — always returns the same instant. Ideal when a test only needs "now" to be a known value.
- `Clock.offset(baseClock, duration)` — another clock shifted by a duration, for "pretend it is two hours later".

### A clock you can move

`Clock.fixed` cannot advance, and many tests need to: issue a token, move time forward, check it expired. Because `Clock` is abstract, a movable test clock is a few lines. The program below tests a token that expires after 15 minutes without any waiting, and then shows why the zone matters.

```java title="ClockDemo.java"
import java.time.*;

public class ClockDemo {
    // A fake clock the test can move forward; Clock is abstract, so this is all it takes.
    static final class MutableClock extends Clock {
        private Instant now;
        private final ZoneId zone;
        MutableClock(Instant start, ZoneId zone) { this.now = start; this.zone = zone; }
        void advance(Duration d) { now = now.plus(d); }
        @Override public Instant instant() { return now; }
        @Override public ZoneId getZone() { return zone; }
        @Override public Clock withZone(ZoneId z) { return new MutableClock(now, z); }
    }

    record Token(String value, Instant expiresAt) {}

    static final class TokenService {
        private final Clock clock;
        TokenService(Clock clock) { this.clock = clock; }
        Token issue(String value) {
            return new Token(value, clock.instant().plus(Duration.ofMinutes(15)));
        }
        boolean isValid(Token t) { return clock.instant().isBefore(t.expiresAt()); }
    }

    public static void main(String[] args) {
        MutableClock clock = new MutableClock(
            Instant.parse("2025-03-30T00:50:00Z"), ZoneOffset.UTC);
        TokenService service = new TokenService(clock);

        Token t = service.issue("abc");
        System.out.println("expires at      " + t.expiresAt());
        clock.advance(Duration.ofMinutes(14).plusSeconds(59));
        System.out.println("after 14m59s -> " + service.isValid(t));
        clock.advance(Duration.ofSeconds(1));
        System.out.println("after 15m    -> " + service.isValid(t));

        // Same instant, two zones: London's clocks jump 01:00 -> 02:00 on this date.
        Clock fixed = Clock.fixed(Instant.parse("2025-03-30T01:30:00Z"), ZoneId.of("Europe/London"));
        System.out.println("London wall time " + LocalDateTime.now(fixed));
        System.out.println("UTC wall time    " + LocalDateTime.now(fixed.withZone(ZoneOffset.UTC)));
    }
}
```

```output
expires at      2025-03-30T01:05:00Z
after 14m59s -> true
after 15m    -> false
London wall time 2025-03-30T02:30
UTC wall time    2025-03-30T01:30
```

Walk through what this shows. The service never calls `Instant.now()`; it calls `clock.instant()`. The test starts the clock at a chosen instant, issues a token, and then moves time one second before the boundary and exactly onto it. The boundary behaviour — valid at 14:59, invalid at 15:00, because `isBefore` is strict — is now pinned down by a test that runs in microseconds. If someone later changes `isBefore` to `!isAfter`, the token would still be valid at exactly 15:00 and the third line would flip, so the test catches the change.

The last two lines show a second benefit. 30 March 2025 is the day British clocks move forward at 01:00 UTC. The same instant is 02:30 on a London wall clock and 01:30 in UTC. With a fixed clock and an explicit zone, you can write tests for daylight-saving transitions, end-of-month and leap days on any day of the year, instead of discovering those bugs on the day they happen.

### Wiring it in Spring

Spring Boot does not register a `Clock` bean by default, so you declare one and inject it wherever time is needed:

```java title="TimeConfig.java (fragment)"
@Configuration
class TimeConfig {
    @Bean
    Clock clock() { return Clock.systemUTC(); }
}
```

In an integration test you can override it with a fixed or movable clock through a `@TestConfiguration` or `@MockitoBean`/`@MockBean` (see [[c13-mockbean-spybean]]). Prefer a real fake clock over a Mockito mock of `Clock`: a mock only returns what you stubbed for `instant()`, while `LocalDate.now(clock)` also calls `getZone()`, and a forgotten stub produces a `NullPointerException` far from the cause.

### Time that the clock cannot control

An injected clock controls what time your code *reads*. It does not control how long things *take*. Timeouts, `ScheduledExecutorService` delays, `Thread.sleep` and Kafka poll timeouts run on real elapsed time. For those, the options are to make durations configurable (a 50 ms timeout in tests instead of 30 s), to test the scheduling decision separately from the scheduler ("given this clock, which jobs are due?"), or, in reactive code, to use a virtual-time tool such as Reactor's `StepVerifier.withVirtualTime`. Also keep `System.nanoTime()` for measuring durations: it is monotonic, while wall-clock time can jump backwards when the operating system adjusts it.

> [!IMPORTANT] Store and compare instants, display in zones
> Keep `Instant` (or UTC) in storage and business rules, and convert to a `ZoneId` only to show or interpret a local date for a user. Most daylight-saving bugs come from doing arithmetic on `LocalDateTime` values from different zones.

## Concurrency & Race Tests {#c13-concurrency-tests}

A **concurrency test** checks that code behaves correctly when several threads use it at the same time. The difficulty is that concurrency bugs depend on **interleaving** — the order in which the steps of different threads happen — and the scheduler picks a different interleaving almost every run. A test that starts two threads and hopes they collide will pass most of the time even when the code is broken. Good concurrency tests either force the dangerous interleaving or repeat the experiment many times to make the collision overwhelmingly likely.

### The classic bug: check-then-act

The most common race in business code is **check-then-act**: read some state, decide, then write based on the decision, without holding a lock or using an atomic operation for the whole sequence (see [[c3-race-conditions]]). Booking a seat is the textbook case: "if seat 12A is free, mark it taken". If two threads both run the check before either runs the act, both see a free seat and both book it.

| Time | Thread A (Alice) | Thread B (Bob) | `taken` contains 12A? |
|---|---|---|---|
| t1 | checks: 12A free | | no |
| t2 | | checks: 12A free | no |
| t3 | adds 12A, returns true | | yes |
| t4 | | adds 12A, returns true | yes |

Both users are told they have the seat. The window between t1 and t3 is tiny — nanoseconds — so a naive test with two threads almost never hits it.

### Forcing the interleaving

Instead of hoping, the test can **widen the race window on demand**. The trick is to give the code a hook between the check and the act (in real code this might be a package-private test seam, or a collaborator such as a repository that the test replaces with a slow or latching version). The test's hook uses a `CountDownLatch` so that each thread, after its check, waits until the other thread has also checked. That produces the t1–t4 schedule every single time.

```java title="RaceDemo.java"
import java.util.*;
import java.util.concurrent.*;

public class RaceDemo {
    // Check-then-act seat booking with a test hook between the check and the act.
    static final class SeatMap {
        private final Set<String> taken = new HashSet<>();
        private final Runnable betweenCheckAndAct;
        SeatMap(Runnable hook) { this.betweenCheckAndAct = hook; }
        boolean book(String seat) {
            if (taken.contains(seat)) return false;   // check
            betweenCheckAndAct.run();                 // a real race window, widened on demand
            taken.add(seat);                          // act
            return true;
        }
    }

    public static void main(String[] args) throws Exception {
        CountDownLatch bothChecked = new CountDownLatch(2);
        SeatMap seats = new SeatMap(() -> {
            bothChecked.countDown();
            try { bothChecked.await(1, TimeUnit.SECONDS); }   // wait until the other thread has checked too
            catch (InterruptedException e) { Thread.currentThread().interrupt(); }
        });

        ExecutorService pool = Executors.newFixedThreadPool(2);
        Future<Boolean> alice = pool.submit(() -> seats.book("12A"));
        Future<Boolean> bob   = pool.submit(() -> seats.book("12A"));
        System.out.println("alice booked: " + alice.get(2, TimeUnit.SECONDS));
        System.out.println("bob booked:   " + bob.get(2, TimeUnit.SECONDS));
        pool.shutdown();
    }
}
```

```output
alice booked: true
bob booked:   true
```

Both bookings succeed: the double-booking bug reproduced deterministically. In a JUnit test, the final assertion would be "exactly one of the two returned true", and it would fail on every run until the code is fixed — for example by using `ConcurrentHashMap.newKeySet()` and relying on `add` returning `false` for a duplicate, which makes check and act one atomic step. With that fix the hook would still run, but the second `add` would return `false`. (The demo's `HashSet` is also not thread-safe in general; the fix addresses that too.)

Notice the timeouts on `await` and `get`. A concurrency test that deadlocks should fail in seconds, not hang the build. JUnit 5's `assertTimeoutPreemptively` or the `@Timeout` annotation give the same guarantee at test level.

### Stress-style tests

When you cannot add a seam — for example when testing a third-party component or checking a lock-free structure — the alternative is to make collisions likely and repeat:

1. Create N threads (more than the number of CPU cores helps).
2. Make them all wait on a **start gate** (`CountDownLatch(1)`) so they begin at the same instant instead of one after another as they are created.
3. Have each thread perform many operations.
4. Wait for all of them with a timeout, then check an **invariant** — a fact that must hold regardless of interleaving, such as "the counter equals threads × increments" or "no seat has two owners".

Such a test can prove that a bug exists (one failure is enough) but can never prove that none exists; a pass only says no bad interleaving happened this time. That is why the forced-interleaving style is preferred for known races, and why stress tests should run many iterations. For low-level code where the Java Memory Model matters (visibility, reordering, `volatile` — see [[c3-atomicity-visibility-ordering]]), the OpenJDK project's **jcstress** harness runs millions of trials and reports which outcomes it observed; ordinary JUnit tests are too coarse to find those bugs.

### Testing at the database level

In backend services, many races are not in Java memory at all but in the database: two requests read the same row, both decide to update it. The Java-level test above will not catch them. Run the concurrent requests against a real database (Testcontainers PostgreSQL, see [[c13-postgres-container]]) and assert on the final rows, or test the guard that should prevent the race — a unique constraint ([[c12-db-unique-guards]]), an optimistic-locking version column, or `SELECT ... FOR UPDATE`.

## Flaky Test Diagnosis & Quarantine {#c13-flaky-tests}

A **flaky test** is a test that can both pass and fail on the same code, with no change in between. Flakiness is a property of the test plus its environment, not a judgement about the code: sometimes the test is wrong (it races with the system under test), and sometimes the test is right and has found a real but intermittent bug. The work is to tell those apart, fix the cause, and keep the suite trustworthy while you do.

### Why flakiness is expensive

The obvious cost is wasted time: re-running a 20-minute pipeline because one test blinked. The deeper cost is trust. Once developers learn that red builds are often noise, they stop reading failures and merge on "probably flaky". The next real regression rides through on that habit. A suite that is 99% reliable per test is not reliable overall: with 500 such tests, the chance that a run is fully green is 0.99⁵⁰⁰, about 0.7%.

### Common root causes

Most flaky tests fall into a handful of categories, and each has a typical fix:

| Root cause | Typical symptom | Fix |
|---|---|---|
| Fixed sleeps / timing assumptions | Fails on slow or busy CI agents | Polling assertions ([[c13-awaitility]]), positive completion signals |
| Real time and dates | Fails at midnight, month end, weekends, DST changes | Inject a `Clock` ([[c13-clock-time]]) |
| Shared state and test order | Passes alone, fails in the full suite or in parallel | Fresh fixtures per test, reset static state, unique data per test |
| Unordered collections | Assertion on order of a `HashMap`/`HashSet` or of unordered query results | Assert ignoring order, or add `ORDER BY` |
| Concurrency in the code | Rare failures with odd values | Reproduce with forced interleaving ([[c13-concurrency-tests]]); this is a real bug |
| External dependencies | Network timeouts, rate limits, a shared staging service | Containers or fakes ([[c13-hermetic-tests]]) |
| Resource leaks | Fails late in long runs: ports in use, too many open files | Close resources, use random ports |
| Randomness | Fails for certain generated inputs | Log and fix the seed; make the failing input a regular test |

### Diagnosing

Start by gathering evidence rather than staring at the test. Useful steps, roughly in order:

1. **Look at the history.** Most CI systems and test reports show pass/fail per test over time. A test that started failing after a particular commit is probably not flaky; it is broken intermittently by that change. A test that fails only on certain agents points to the environment.
2. **Reproduce locally under stress.** Run the test in a loop — JUnit 5's `@RepeatedTest(200)`, or a shell loop around the build tool — while the machine is busy, for example with other tests running in parallel. Many timing bugs only appear under load.
3. **Run it alone and in the suite.** Passing alone and failing with others means shared state or ordering. JUnit 5's `@TestMethodOrder(MethodOrderer.Random.class)` helps reveal hidden order dependencies.
4. **Read the failure, not just the status.** Capture logs, the exact assertion message, timestamps and thread dumps on timeout. Awaitility's `untilAsserted` error message and the Kafka consumer's partition-assignment log lines are often enough to identify the cause.

### Quarantine, with rules

**Quarantine** means moving a known-flaky test out of the blocking pipeline so it no longer fails other people's builds, while still running it and tracking it. In JUnit 5 the usual mechanism is a tag such as `@Tag("quarantine")`, excluded from the main test task and run in a separate non-blocking job.

Quarantine is safe only with discipline:

- Every quarantined test has an owner and a ticket. Without both, quarantine becomes a graveyard of tests nobody will ever fix, and the coverage they provided is silently gone.
- It has a time limit. A common policy is to fix or delete within a sprint or two.
- It keeps running in the non-blocking job, so you can see whether a fix worked.
- The team looks at the quarantine size as a health metric.

Automatic retries (Maven Surefire's `rerunFailingTestsCount`, the Gradle `test-retry` plugin) are a related, weaker tool: they hide the failure inside a passing build. They are acceptable as a short-term measure only if the build reports which tests needed a retry, so the flakiness stays visible. Retrying silently is how a real intermittent bug — a race condition in production code — gets shipped.

> [!WARNING] A flaky test may be the only witness of a real bug
> Before quarantining, ask: could the production code fail the same way under load? A test that fails 1 in 200 runs because two threads double-book a seat is not "flaky"; it is a reproducible concurrency bug with a low hit rate.

## Worked example: putting it together

Consider a feature: when a payment event arrives on Kafka, the order is marked paid and a receipt is due within 24 hours; a scheduled job emails overdue receipts. A good test suite for it uses every technique in this lesson:

- **Unit tests** for the receipt policy, with a movable `Clock`: event at 10:00, check at 09:59 next day (not overdue) and 10:00 (overdue). Milliseconds, no broker.
- **A producer unit test** with `MockProducer`, asserting topic, key and payload shape of the `ReceiptDue` event.
- **One integration test** with Testcontainers Kafka: send the payment record, `await().untilAsserted(...)` that the order row is `PAID`.
- **One failure-path test**: send a malformed record, await its arrival on the dead-letter topic.
- **A concurrency test** for the "mark paid" step: two duplicate events processed at the same time must result in exactly one receipt (an idempotency check, see [[c11-idempotent-consumers]]), forced with latches or run against a real database.

No test sleeps, none depends on the current date, and the slow broker-based tests are few.

```mermaid title="Where each technique applies in an event-driven flow"
flowchart LR
  T["Test sends event"] --> K["Kafka topic"]
  K --> L["Listener thread"]
  L --> S["Service with Clock"]
  S --> D["Database"]
  D --> A["Test polls with Awaitility"]
  S -. "fake clock in unit tests" .-> C["Clock"]
  L -. "concurrent duplicates" .-> R["Race test"]
```

## Common mistakes

- **Sleeping instead of waiting for a condition.** `Thread.sleep(1000)` is too long on a fast machine and too short on a slow one. Use a polling assertion with a generous timeout.
- **Asserting that a listener was called rather than on its effect.** A method can be invoked and then throw. Check the row, event or dead-letter record.
- **Forgetting that Kafka records sent before partition assignment can be skipped.** Use `auto-offset-reset=earliest` in tests or wait for assignment.
- **Calling `LocalDate.now()` deep inside business code.** It makes the code untestable for date logic. Inject a `Clock`.
- **Concurrency tests without timeouts.** A deadlock then hangs the build for an hour instead of failing in seconds.
- **Concluding "thread-safe" from a passing stress test.** A pass only means no bad interleaving occurred this time.
- **Quarantining without an owner or deadline**, or retrying silently. Both turn real bugs into background noise.

## Interview perspective

**"How would you test a method that publishes to Kafka and returns immediately?"** A strong answer separates levels: unit test the logic and the produced record (topic, key, payload) with `MockProducer` or by extracting the logic; one integration test with a real broker that checks the end-to-end effect using a polling assertion rather than a sleep; and a failure-path test for serialisation errors or the dead-letter topic.

**"Your test fails once in fifty runs. What do you do?"** Look at history to see whether a commit introduced it, reproduce under load with repeated runs, check order dependence and timing assumptions, and consider that it may be a real race. Quarantine only with an owner, a ticket and a deadline. Interviewers listen for whether you treat flakiness as a bug to understand rather than noise to retry.

**"How do you test code that depends on the current time?"** Inject `java.time.Clock`, use `Clock.fixed` or a movable fake in tests, and test boundaries exactly. Follow-up: what about timeouts and schedulers? Make durations configurable or test the decision logic separately, because a clock controls the time read, not elapsed time.

**"How do you prove a race condition exists?"** Force the interleaving with latches at the check/act boundary so the test fails deterministically; use stress loops with a start gate when you cannot add a seam; mention jcstress for memory-model-level questions.

## Practice

1. Take a test in your codebase that uses `Thread.sleep` before an assertion. Rewrite it with `await().atMost(...).untilAsserted(...)` and measure how much faster it runs.
2. Change `ClockDemo` so the token service also rejects tokens issued more than 24 hours in the future (a clock-skew guard). Write the boundary tests with the movable clock.
3. Fix `RaceDemo` using `ConcurrentHashMap.newKeySet()` and confirm that exactly one booking succeeds even with the hook in place.
4. Write a Kafka listener test that proves a duplicate event (same event id sent twice) produces only one database row. Which positive signal can you wait for instead of sleeping to show the second event has been processed?

```quiz
Q: Why does `await().untilAsserted(...)` usually produce a more useful failure than `await().until(...)`?
- [ ] It retries the assertion more often than `until`
- [x] When the timeout expires, the error includes the last assertion message, such as the expected and actual values
- [ ] It ignores all exceptions while waiting
- [ ] It does not need a timeout
> `untilAsserted` re-runs a block of assertions and, on timeout, reports the last `AssertionError`, so you see "expected PAID but was PENDING". `until` with a boolean only knows the condition was false. Neither ignores exceptions by default and both use a timeout (10 seconds unless set).
```

```quiz
Q: A listener test sends a record and then waits, but the listener never processes it, on some runs only. Which configuration is the most likely cause?
- [ ] The poll interval of Awaitility is too short
- [ ] The producer uses `acks=all`
- [x] The consumer group has no committed offset and `auto.offset.reset` is `latest`, so a record sent before partition assignment is skipped
- [ ] The topic has only one partition
> With `latest`, a new consumer group starts at the end of the partition once it is assigned. If the test's record was written before assignment finished, it is behind the starting position and is never read. `earliest` or waiting for assignment fixes it. A short poll interval affects speed, not correctness.
```

```quiz
Q: What does an injected `java.time.Clock` let you control in tests?
- [x] The current time that the code reads, for example in `Instant.now(clock)`
- [ ] How long `Thread.sleep` and executor delays actually take
- [ ] The JVM's garbage collection timing
- [ ] Kafka's consumer poll timeout
> A `Clock` is only consulted when code asks it for the time. Sleeps, scheduled delays and client timeouts run on real elapsed time; for those you make durations configurable or test the scheduling decision separately.
```

```quiz
Q: A stress test runs 16 threads that increment a counter 10,000 times each and passes 100 times in a row. What can you conclude?
- [ ] The counter is thread-safe
- [x] No lost update happened in those runs; it does not prove the code is thread-safe
- [ ] The test is flaky
- [ ] The test should be quarantined
> Concurrency tests can demonstrate a bug but cannot prove its absence: correctness depends on interleavings that may not occur on this machine. Forced interleavings for known races, code review against the memory model and tools such as jcstress give stronger evidence.
```

## Quick revision {#quick-revision}

- Async code needs **polling assertions**: re-check a condition until it holds or a timeout expires. Never `Thread.sleep` then assert.
- **Awaitility**: `await().atMost(d).pollInterval(p).untilAsserted(...)`; defaults 10 s timeout, 100 ms interval; `ignoreException`, `during` for "stays true"; reset global defaults.
- Assert absence with a later positive signal (marker message) or `during`, not a bare sleep.
- **Kafka tests**: logic in plain services; `MockProducer`/`MockConsumer` for units; `@EmbeddedKafka` for fast wiring; Testcontainers + `@ServiceConnection` (Boot 3.1+) for fidelity. Assert topic, key, payload, and the dead-letter path. Use `auto-offset-reset=earliest` and unique ids per test.
- **Clock**: inject `java.time.Clock`; `Clock.fixed`, `Clock.offset`, or a movable fake; `Instant.now(clock)`. Test boundaries and DST. Clock controls time read, not elapsed time.
- **Concurrency tests**: force the interleaving with latches at the race window; otherwise start gate + many threads + invariant check; always timeouts. Passing proves nothing about absence; jcstress for memory-model bugs.
- **Flaky tests**: causes are timing, time/dates, shared state, ordering, concurrency, external services, leaks, randomness. Diagnose with history, repeated runs under load, isolation. Quarantine only with owner, ticket and deadline; visible retries only.

## Key takeaways {#key-takeaways}

- Asynchronous tests should wait for a condition, never for a fixed time; Awaitility makes that a one-liner with good failure messages.
- Kafka code is best tested in layers: pure logic without a broker, a few real-broker tests for wiring and the dead-letter path, all using unique data.
- Reading the system clock is a hidden dependency; injecting `Clock` makes time-based logic instant and exact to test.
- A race condition is only reliably tested when the test forces the bad interleaving; stress tests can find bugs but not prove their absence.
- Flaky tests destroy trust in the whole suite; treat each one as a bug with a root cause, and quarantine only with ownership and a deadline.
