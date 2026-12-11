---
summary: Resilience patterns only help if they work when something really breaks. This lesson shows how to prove that on purpose — with chaos experiments and game days — and gives you tested playbooks for the two incidents every backend meets, overload and a failing dependency, plus a checklist for taking a service to production.
difficulty: intermediate
minutes: 50
objectives:
  - Design a chaos experiment with a steady-state hypothesis, a controlled blast radius and an abort condition
  - Plan and run a game day, and turn its findings into tracked improvements
  - Apply an overload playbook that sheds, limits and degrades in the right order
  - Respond to a dependency outage by containing it, degrading gracefully and recovering without a retry storm
  - Review a service against a production reliability checklist and justify each item
---

## Introduction

By this point in the module you have a toolbox: timeouts, retries with backoff, circuit breakers, bulkheads, rate limits, load shedding and fallbacks. Each one is configuration and code written on a calm afternoon, and each one encodes a guess about how the system will behave on a bad night. Is the timeout really shorter than the caller's? Does the circuit breaker open before the thread pool fills? Does the fallback page actually render when the recommendation service is gone? Until a real failure happens, nobody knows — and a real failure is the most expensive time to find out.

This lesson is about removing those guesses. **Chaos engineering** injects failures deliberately, in a controlled way, to check that the system copes. **Game days** rehearse the human side: do people know what to do, can they find the dashboards, does the runbook work? Then come two **playbooks** — written, practised response plans — for the incidents almost every backend team faces: too much traffic (overload) and a dependency that fails. The lesson closes with a **production reliability checklist** that pulls the whole module together.

## Before you start

- [[c12-slos]] — SLOs and error budgets define "steady state" and tell you how much risk an experiment may take.
- [[c12-timeouts]], [[c12-retries]], [[c12-circuit-breakers]] — the mechanisms you will be testing.
- [[c12-load-shedding]], [[c12-bulkheads]] and [[c12-graceful-degradation]] — the overload and isolation controls the playbooks use.
- Basic Java: `Supplier`, exceptions, `Semaphore` and `ExecutorService`.

## The intuition

A fire drill does not start a fire. It sets off the alarm on purpose, at a chosen time, with people ready, to find out whether the exits are blocked and whether everyone knows where to go. Problems found in a drill — a locked door, a missing sign — are cheap to fix. The same problems found during a real fire are not.

Chaos experiments are drills for software, and game days are drills for the people who run it. The analogy has a limit worth stating: a fire drill never actually harms the building, whereas a chaos experiment does cause real failures. That is why the discipline is built around control — small blast radius, clear abort conditions, and starting outside production.

## Chaos / fault injection {#c12-chaos-testing}

**Fault injection** means deliberately introducing a failure — an exception, latency, a dropped connection, a killed process — to observe how the system responds. **Chaos engineering**, as practised at Netflix and described in the Principles of Chaos Engineering, is the disciplined version: experiments with a hypothesis, measured against real signals, run with minimal blast radius.

The method has five steps:

1. **Define steady state** as a measurable output that reflects user experience — for example, "checkout success rate ≥ 99.9% and p99 latency < 800 ms". This is usually your SLI from [[c12-slos]]. Internal metrics such as CPU are not steady state; users do not see them.
2. **Form a hypothesis**: "If the recommendation service returns errors for 10 minutes, the product page still renders with a generic list, and steady state holds."
3. **Choose the fault and the blast radius**: which failure, on which instances, for what share of traffic, for how long. Start tiny — one instance, 1% of requests, a staging environment.
4. **Run with an abort condition**: a predefined signal (SLI drops below threshold, error budget burn above a limit) that stops the experiment automatically or by a named person.
5. **Analyse and fix**: if steady state held, confidence grew and you can widen scope. If it did not, you found a weakness cheaply. Either way, record it.

The failures worth injecting follow the ways real systems break:

| Fault | What it tests |
|---|---|
| Exceptions / 5xx from a dependency | Error handling, fallbacks, circuit breaker opening |
| Added latency (for example +2 s) | Timeouts, thread-pool exhaustion, deadline propagation |
| Killed instance or pod | Load balancer health checks, restart, session handling |
| Network partition / packet loss | Retries, idempotency, split-brain handling |
| Resource exhaustion (CPU, disk, memory) | Saturation alerts, graceful degradation |
| Clock skew, DNS failure, expired certificate | Assumptions nobody wrote down |

Latency is often more revealing than errors. A dependency that fails fast is easy to handle; one that hangs ties up threads and connections and spreads the failure upstream (see [[c12-hanging-calls]]).

The program below shows fault injection at its simplest: a wrapper around a dependency call that throws on a fixed schedule. Real tools inject randomly; a fixed schedule makes the run repeatable, which is also what you want in an automated test.

```java title="FaultInjection.java"
import java.util.function.Supplier;

public class FaultInjection {
    // Wraps a dependency call and injects a failure on a fixed schedule so the run is repeatable.
    static <T> Supplier<T> injectFaults(Supplier<T> real, int failEvery, int[] calls) {
        return () -> {
            calls[0]++;
            if (calls[0] % failEvery == 0) {
                throw new IllegalStateException("injected: price service unavailable");
            }
            return real.get();
        };
    }

    static String renderProductPage(Supplier<Integer> priceService) {
        try {
            return "Widget - $" + priceService.get();
        } catch (RuntimeException e) {
            // Hypothesis under test: a price failure degrades the page, it does not break it.
            return "Widget - price unavailable";
        }
    }

    public static void main(String[] args) {
        int[] calls = {0};
        Supplier<Integer> prices = injectFaults(() -> 42, 3, calls);
        int degraded = 0;
        for (int i = 1; i <= 6; i++) {
            String page = renderProductPage(prices);
            if (page.contains("unavailable")) degraded++;
            System.out.println("request " + i + ": " + page);
        }
        System.out.println("pages served: 6, degraded: " + degraded + ", errors: 0");
    }
}
```

```output
request 1: Widget - $42
request 2: Widget - $42
request 3: Widget - price unavailable
request 4: Widget - $42
request 5: Widget - $42
request 6: Widget - price unavailable
pages served: 6, degraded: 2, errors: 0
```

Every third call fails, so requests 3 and 6 degrade and the rest succeed. The wrapper is the fault injector; `renderProductPage` is the code under test; the hypothesis is the `catch` block. Remove the `try`/`catch` and the experiment fails loudly on request 3 — which is the point: the experiment exists to catch a missing fallback before a real outage does.

In practice you rarely write the injector yourself. Common tools are **Chaos Monkey for Spring Boot** (injects latency and exceptions into Spring beans by configuration), **Toxiproxy** (a TCP proxy that adds latency, drops or cuts connections between your service and a dependency — very useful in integration tests, see [[c13-chaos-in-test]]), **Chaos Mesh** and **LitmusChaos** for Kubernetes, and managed services such as **AWS Fault Injection Service**. Service meshes such as Istio can also inject delays and aborts per route.

> [!WARNING] Production chaos is the last step, not the first
> Run experiments in staging and in automated tests until they pass reliably. Move to production
> only with a small blast radius, an abort condition, monitoring in place, people watching, and
> enough error budget to absorb the cost. Never run an experiment during an active incident or
> when the budget is nearly exhausted.

## Game days and resilience drills {#c12-game-days}

A **game day** is a scheduled exercise in which a team deliberately triggers a failure scenario and practises responding to it as if it were real. Chaos experiments test the software; game days test **the software and the people together** — alerts, dashboards, runbooks, escalation paths, communication and decision-making.

Many weaknesses only show up with humans involved: the alert fires but goes to a channel nobody watches; the runbook says "fail over to region B" but the command needs a permission only one person has; the dashboard for the dependency was deleted last quarter; two engineers both start rolling back and collide. None of these appear in a unit test.

A game day has three phases.

**Before.** Choose a scenario that matters — usually a recent incident, a new dependency, or a feature launch. Write the hypothesis and the expected response. Pick roles: a **facilitator** who injects the fault and controls the exercise, **responders** (ideally including the current on-call engineer and someone new to the team), and an **observer** who writes down the timeline. Agree the environment, the blast radius, the abort condition and who can stop it. Tell adjacent teams and support so nobody mistakes the drill for a real outage.

**During.** The facilitator triggers the scenario — for example, by blocking traffic to the payments provider in staging. Responders work as they would for real: acknowledge the alert, open dashboards, follow the runbook, communicate in the incident channel. The observer records timestamps: fault injected, alert fired, alert acknowledged, cause identified, mitigation applied, recovery confirmed. Those times — **time to detect** and **time to mitigate** — are the drill's measurements.

**After.** Hold a blameless review, the same format as a postmortem ([[c12-postmortem-loop]]). What surprised people? What was slow? Which runbook step was wrong? Every finding becomes a ticket with an owner. A game day without follow-up actions is theatre.

Variations exist. A **tabletop exercise** walks through a scenario on paper without injecting anything — cheap, and good for testing decision-making and communication. **Wheel of misfortune** sessions replay a past incident with a facilitator playing the system, which is an effective way to train new on-call engineers. Larger organisations run cross-team or region-failover drills a few times a year; AWS and Google run disaster-recovery exercises of this kind at large scale.

## Overload control playbook {#c12-overload-control}

**Overload** happens when demand exceeds what the service can process. It may come from a marketing launch, a retry storm, a misbehaving client, or reduced capacity (a node lost). The dangerous part is what overload does if nothing controls it: requests queue, latency rises, clients time out and **retry**, which adds more load, which lengthens the queue further. Throughput can collapse to near zero even though the servers are busy at 100% — they are completing work that clients already gave up on. This is **congestive collapse**, and the playbook exists to stop it.

The core principle: **reject excess work early and cheaply, so that the work you accept finishes in time.** A fast 503 is better than a slow 200 that arrives after the client has left.

The program below shows the mechanism. A `Semaphore` allows two requests in flight; any request beyond that is shed immediately instead of queued.

```java title="LoadShedding.java"
import java.util.concurrent.*;

public class LoadShedding {
    static final Semaphore inFlight = new Semaphore(2); // concurrency limit

    static String handle(int id, CountDownLatch release) throws InterruptedException {
        if (!inFlight.tryAcquire()) {
            return "request " + id + ": 503 shed (limit reached)";
        }
        try {
            release.await();                 // simulate slow work until released
            return "request " + id + ": 200 ok";
        } finally {
            inFlight.release();
        }
    }

    public static void main(String[] args) throws Exception {
        CountDownLatch release = new CountDownLatch(1);
        try (ExecutorService pool = Executors.newFixedThreadPool(4)) {
            Future<String> a = pool.submit(() -> handle(1, release));
            Future<String> b = pool.submit(() -> handle(2, release));
            while (inFlight.availablePermits() > 0) Thread.onSpinWait(); // both slots busy
            System.out.println(handle(3, release));  // rejected immediately, no queueing
            System.out.println(handle(4, release));
            release.countDown();
            System.out.println(a.get());
            System.out.println(b.get());
        }
        System.out.println("after the burst: " + handle(5, new CountDownLatch(0)));
    }
}
```

```output
request 3: 503 shed (limit reached)
request 4: 503 shed (limit reached)
request 1: 200 ok
request 2: 200 ok
after the burst: request 5: 200 ok
```

Requests 1 and 2 hold the two permits. The main thread waits until both are taken (so the output does not depend on thread scheduling), then requests 3 and 4 fail `tryAcquire` and return at once — they do not wait, so they consume no thread time. When the slow work finishes, permits are released and request 5 is accepted. `ExecutorService` in try-with-resources needs Java 19 or later.

A practical overload playbook, in the order an on-call engineer applies it:

1. **Confirm it is overload.** Traffic up or capacity down, saturation signals high (thread pools full, queues growing), latency up across most endpoints. If traffic is flat and one dependency is slow, use the dependency playbook instead.
2. **Find the source.** Is the extra load from one client, one tenant, one endpoint, or retries? Retry storms show as request rate rising while unique users stay flat.
3. **Stop amplification.** Make sure clients honour `Retry-After`, retry budgets are in force ([[c12-retry-budgets]]), and internal retries happen at one layer only.
4. **Shed by priority.** Drop the least important work first: batch jobs, prefetches, analytics, recommendations. Keep checkout and login. Priority lanes ([[c12-priority-lanes]]) make this a switch rather than a code change.
5. **Limit at the edge.** Apply or tighten rate limits per client or tenant ([[c12-rate-limiting]]) so one noisy caller cannot take everyone down. Return 429 with `Retry-After` for rate limits and 503 for shedding.
6. **Degrade features.** Turn off expensive optional features with feature flags; serve cached or simpler responses ([[c12-graceful-degradation]]).
7. **Add capacity — carefully.** Scaling out helps if the bottleneck is the application tier. If it is the database, more application instances mean more connections and make it worse. Autoscaling also takes minutes; shedding must hold the line meanwhile.
8. **Recover gradually.** Lift limits in steps and watch the tail latency; a sudden release can recreate the spike.

Concurrency limits are generally better than fixed requests-per-second limits inside a service, because capacity changes with request cost: 100 requests per second of cheap reads and 100 of expensive reports are not the same load. Limiting in-flight work adapts automatically. Adaptive limiters (such as Netflix's concurrency-limits library) adjust the limit from observed latency.

## Dependency outage playbook {#c12-dependency-outage-playbook}

A **dependency outage** is when a service you call — a database, a cache, an internal microservice, a payment provider — fails, slows down or returns wrong answers. It is the most common cause of incidents in a microservice system, because each service may have dozens of dependencies.

The playbook has one goal: **contain the failure so it stays the dependency's problem and does not become yours**, then serve users as well as possible while it lasts.

1. **Identify the dependency and its failure mode.** Per-dependency client metrics — error rate, latency, in-flight calls, breaker state — should make this a one-dashboard question. Note whether it is failing fast (errors) or slow (timeouts). Slow is worse.
2. **Classify its criticality** ([[c12-dependency-criticality]]). A **hard dependency** is one without which the request cannot succeed (the payments provider for checkout). A **soft dependency** is one whose absence can be hidden (recommendations, reviews, avatars). This should be decided in advance and written in the runbook, not debated mid-incident.
3. **Contain.** Check that timeouts are firing (no threads stuck), circuit breakers have opened ([[c12-breaker-states]]), and bulkheads keep the failing dependency's calls from using the threads or connections other features need ([[c12-thread-pool-isolation]]). If a breaker is not configured, force the feature off with a flag.
4. **Degrade.** For soft dependencies, serve the fallback: cached data ([[c12-stale-cache-fallback]]), a default response, or hide the section. For hard dependencies, fail fast with a clear message and, where possible, accept the request for later: queue the order and confirm when the provider recovers, using idempotency keys ([[c12-idempotency]]) so the later processing cannot double-charge.
5. **Communicate.** Tell the owning team (they may not know yet), your support team and, if users are affected, update the status page. Record the timeline.
6. **Recover without a stampede.** When the dependency comes back, every client's breaker half-opens and queued work floods in at once — a **thundering herd** that can knock the dependency down again. Use jittered backoff ([[c12-jitter]]), let breakers admit a few trial calls, and drain backlogs at a controlled rate.
7. **Reconcile.** Check for work that may have half-completed during the outage — timeouts mean "unknown outcome", not "failed" ([[c12-reconciliation]]).

| Dependency type | Typical fallback |
|---|---|
| Recommendations, reviews | Hide the section or show a static list |
| Product catalogue read | Serve from cache, mark data as possibly stale |
| Payments provider | Queue the order, confirm later; or offer a second provider |
| Authentication | Accept still-valid tokens locally; block new logins |
| Primary database | Read-only mode from replicas; reject writes clearly |

## Production reliability checklist {#c12-reliability-checklist}

A **production reliability checklist** is the list of questions a service should answer "yes" to before it takes real traffic, and that a team reviews periodically afterwards. It turns the whole module into something checkable. Each item exists because its absence has caused real outages.

**Measurement and alerting**

- SLIs and SLOs defined for each critical user journey, with an agreed error budget policy ([[c12-slos]]).
- Dashboards for the golden signals and for each dependency's client metrics.
- Symptom-based, burn-rate pages; cause metrics routed to tickets; every page linked to a runbook.

**Calls to other services**

- Every outbound call has a connect and read timeout, shorter than the caller's deadline ([[c12-timeouts]]).
- Retries only for retryable errors, with exponential backoff, jitter, a maximum attempt count and a retry budget ([[c12-retries]], [[c12-exponential-backoff]]).
- Circuit breakers on remote dependencies, with fallbacks for soft dependencies ([[c12-circuit-breakers]]).
- Bulkheads: separate pools per dependency so one slow dependency cannot exhaust shared threads or connections.

**Handling load**

- Rate limits per client or tenant at the edge; concurrency limits and load shedding inside the service.
- Bounded queues everywhere — no unbounded executor queues or in-memory buffers ([[c12-bounded-queues]]).
- Capacity tested with load tests at expected peak plus headroom ([[c13-load-testing]]).

**Correctness under failure**

- Write endpoints and message consumers are idempotent ([[c12-idempotency]]).
- Cross-service workflows use the outbox pattern or sagas rather than dual writes ([[c11-outbox]]).
- Poison messages go to a dead-letter queue with alerting and a replay path.

**Deployment and lifecycle**

- Liveness and readiness probes that test the right things ([[c12-health-checks]]).
- Graceful shutdown drains in-flight requests ([[c12-graceful-shutdown]]).
- Rolling or canary deploys with automatic rollback on SLO burn; database migrations backward-compatible.
- Multiple instances across availability zones; no single instance or zone is a single point of failure.

**Practice**

- Chaos experiments run for each critical dependency's failure; game day held for the top scenarios.
- Runbooks exist for overload and each critical dependency, tested in a drill.
- On-call rotation, escalation path and postmortem process in place.

Checklists work best as conversation starters in a launch review, not as box-ticking. "Do we have timeouts?" should lead to "what are they, and how do they compare with the caller's?"

## In real systems

Netflix's Chaos Monkey, which terminates random instances during business hours, made the practice famous; its point was to make instance loss so routine that services had to handle it. Today most large organisations run continuous small experiments in staging, a smaller set in production, and quarterly game days for the most important scenarios. Google's SRE practice includes yearly company-wide disaster-recovery testing. Many companies keep the reliability checklist as a template in their launch process and require the service owner to fill it in before go-live.

## Trade-offs and alternatives

Chaos experiments cost engineering time and carry real risk; in production they spend error budget. The benefit is confidence that grows with each passed experiment and weaknesses found before customers find them. Teams with no observability should not start with chaos — they will not be able to see the results. Fault injection in automated integration tests (Toxiproxy, WireMock delays) is cheaper and safer, and catches most code-level gaps; production experiments are reserved for what only production shows: real traffic mix, real configuration, real capacity. Playbooks must be maintained; a stale runbook can be worse than none because it is trusted.

## Common mistakes

- **Starting chaos in production without a hypothesis or abort condition.** That is an outage, not an experiment.
- **Measuring steady state with internal metrics.** CPU staying flat says nothing about whether users were served.
- **Testing only fast failures.** Inject latency and hangs; they cause most cascading failures.
- **Game days with no follow-up.** Findings must become owned tickets or nothing improves.
- **Queuing instead of shedding under overload.** Long queues guarantee every request is late.
- **Scaling the application tier when the database is the bottleneck.** More instances, more connections, worse saturation.
- **Releasing all queued work when a dependency recovers.** That creates a thundering herd; drain at a controlled rate.
- **Treating timeouts as failures.** The call may have succeeded; reconcile before retrying non-idempotent work.

## Interview perspective

Common questions: "What is chaos engineering and how would you start?" — describe steady state, hypothesis, small blast radius, abort condition, staging first. "Your service is overloaded; what do you do?" — confirm, find the source, stop retry amplification, shed by priority, rate-limit at the edge, degrade, then scale carefully. "A downstream service is down; how does your service behave?" — timeouts, breaker, bulkhead, fallback per criticality, recovery without a herd. A strong candidate distinguishes failing fast from hanging, and explains why rejecting work early improves throughput for the work that remains.

```quiz
Q: Which is the best steady-state definition for a chaos experiment on an online store?
- [ ] CPU on all checkout instances stays below 70%
- [x] Checkout success rate stays at or above 99.9% and p99 latency below 800 ms
- [ ] No exceptions appear in the application logs
- [ ] The circuit breaker never opens
> Steady state must describe what users experience, which is the SLI. CPU and log exceptions are
> internal and can change without user impact; a breaker opening is often the system working as
> designed, not a failure.
```

```quiz
Q: During overload, why is shedding requests with a fast 503 better than queueing them?
- [ ] 503 responses are cached by browsers
- [ ] Queues use more memory than threads
- [x] Queued requests wait until clients have timed out, so the server does work nobody receives while new requests also wait
- [ ] Shedding raises the server's maximum throughput above its hardware limit
> A long queue makes every request late; clients time out and retry, adding load. Shedding keeps
> latency for accepted requests within their deadlines. It cannot raise hardware capacity — it
> spends that capacity on work that will still be useful.
```

```quiz
Q: A payments provider recovers after a 20-minute outage. What is the main risk at that moment?
- [ ] Circuit breakers stay open forever
- [x] Every client retries and drains backlogs at once, overloading the provider again
- [ ] Idempotency keys expire immediately
- [ ] Health checks begin to fail
> Recovery is when the thundering herd hits. Jittered backoff, half-open breakers admitting a few
> trial calls, and rate-limited backlog draining spread the load out so the dependency stays up.
```

## Practice

1. Write a chaos experiment plan for "the cache cluster becomes unreachable": steady state, hypothesis, fault, blast radius, abort condition, expected result.
2. Modify `FaultInjection.java` to inject 300 ms of latency instead of an exception, and add a timeout so the page still degrades.
3. Change `LoadShedding.java` so requests marked low priority are shed when one permit remains, while high-priority requests may use the last one.
4. For a service you know, classify each dependency as hard or soft and write its fallback in one line.
5. Score a real or sample service against the reliability checklist and pick the three gaps with the highest risk.

## Quick revision {#quick-revision}

- Chaos method: steady state (user SLI) → hypothesis → fault + small blast radius → abort condition → analyse and fix.
- Inject errors, latency, killed instances, partitions, exhaustion; latency and hangs are most revealing.
- Tools: Chaos Monkey for Spring Boot, Toxiproxy, Chaos Mesh, LitmusChaos, AWS FIS, service mesh faults.
- Staging and tests first; production only with budget, monitoring, people watching, and never during incidents.
- Game day: facilitator, responders, observer; measure time to detect and mitigate; blameless review; owned tickets. Tabletops and wheel-of-misfortune are lighter variants.
- Overload: reject early and cheaply; confirm → find source → stop retries → shed by priority → rate-limit at edge → degrade → scale carefully → recover gradually.
- Concurrency limits adapt to request cost better than fixed RPS limits.
- Dependency outage: identify, classify hard/soft, contain (timeouts, breaker, bulkhead), degrade, communicate, recover without a herd, reconcile.
- Checklist areas: measurement, outbound calls, load handling, correctness, deployment, practice.

## Key takeaways {#key-takeaways}

- Resilience mechanisms are hypotheses until a failure tests them; chaos experiments test them on your schedule.
- Every experiment needs a user-facing steady state, a small blast radius and an abort condition.
- Game days test people, alerts and runbooks, and only pay off when findings become owned work.
- Under overload, rejecting work early protects the work you accept; queueing and retries cause collapse.
- A failing dependency must be contained by timeouts, breakers and bulkheads, then hidden or deferred according to its criticality.
- A reliability checklist turns the whole module into launch-review questions that each prevent a known kind of outage.
