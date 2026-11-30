---
summary: Reliability is a system's ability to keep giving correct, timely answers while parts of it fail. This lesson builds the vocabulary and mental models the rest of the reliability track uses — availability, latency and correctness, partial failure, blast radius, fail-fast versus fail-safe, layered defences, and classifying dependencies by how critical they are.
difficulty: intermediate
minutes: 55
objectives:
  - Explain reliability in terms of availability, latency and correctness, and compute availability for serial and redundant dependencies
  - Describe partial failure and why a slow or ambiguous response is harder to handle than a clean error
  - Identify failure domains and design to limit blast radius
  - Choose between fail-fast and fail-safe behaviour for a given component
  - Classify dependencies as critical or non-critical and design layered defences for each
---

## Introduction

A checkout service calls eight other services, a database, a cache and a payment provider. Each of them is "up" almost all the time. Yet the checkout page still fails a few times a week: a cache node restarts, the recommendations service gets slow, a deployment in one availability zone goes wrong. None of those events is unusual. What decides whether customers notice is how the checkout service was designed to behave when they happen.

**Reliability** is the property of continuing to do the job correctly, within an acceptable time, despite failures in hardware, networks, dependencies, deployments and load. It is not the absence of failure; in a system with hundreds of moving parts, something is always failing. It is the discipline of making sure those failures stay small, are noticed, and do not take everything else down with them.

This lesson lays the foundations for the rest of the reliability track. It defines what "reliable" means in measurable terms, explains why distributed systems fail differently from a single program, and introduces the design ideas — failure domains, fail-fast and fail-safe, defence in depth, dependency criticality — that later lessons turn into concrete tools such as [[c12-timeouts]], [[c12-retries]], [[c12-circuit-breakers]], [[c12-bulkheads]] and [[c12-graceful-degradation]].

## Before you start

- **HTTP calls between services** — a client sends a request and waits for a response. Any backend experience is enough.
- **Basic probability** — multiplying independent probabilities.
- **Replication** — the idea of keeping copies of data on several machines. See [[d4-replication]] for depth; a sentence-level understanding is enough here.

## The intuition

Think of a ship. Its hull is divided into watertight compartments. A hole in one compartment floods that compartment, and the ship stays afloat. The designers did not assume the hull would never be breached; they assumed it would be and decided in advance how much of the ship a breach could affect. They also decided which systems are essential (engines, steering) and which can be switched off in an emergency (the cinema), and they placed several independent safeguards (pumps, bulkheads, lifeboats) so that no single one has to be perfect.

Every idea in this lesson has a counterpart in that picture: compartments are failure domains, the size of the flooded area is blast radius, essential versus optional systems is dependency criticality, and the stack of safeguards is defence in depth. The analogy breaks in one important way: a ship's hole is obvious, whereas a failing service is often only slow or occasionally wrong, which is much harder to notice. That difference is the subject of partial failure.

## Availability, Latency & Correctness {#c12-what-is-reliability}

Users experience a service as reliable when it answers, answers fast enough, and answers correctly. Those three properties — **availability**, **latency** and **correctness** — are the dimensions reliability is measured along. A service that is up but takes 30 seconds, or fast but returns someone else's cart, is not reliable even though a simple health check would call it healthy.

### Availability

**Availability** is the fraction of time, or of requests, for which the service gives a successful answer. It is usually written as a count of nines: 99.9% ("three nines") allows about 8.8 hours of failure a year, 99.99% about 53 minutes. Request-based availability (successful requests divided by valid requests) is generally more useful than time-based, because it weights busy hours more than quiet ones and counts partial outages fairly.

Dependencies change the arithmetic dramatically. If a request needs *all* of several independent dependencies, its availability is at most the product of theirs. If it needs only *one* of several independent replicas, it fails only when all replicas fail at once. This program shows the numbers:

```java title="Availability.java"
public class Availability {
    static final double MINUTES_PER_YEAR = 365.0 * 24 * 60;

    // Every dependency must be up: availabilities multiply.
    static double serial(double a, int n) { return Math.pow(a, n); }

    // Any one of n independent replicas is enough: fail only if all fail together.
    static double parallel(double a, int n) { return 1 - Math.pow(1 - a, n); }

    static void show(String label, double a) {
        System.out.printf("%-34s %.5f%%  ~%,.0f min down/year%n",
            label, a * 100, (1 - a) * MINUTES_PER_YEAR);
    }

    public static void main(String[] args) {
        show("one service at 99.9%", 0.999);
        show("5 hard deps in series at 99.9%", serial(0.999, 5));
        show("20 hard deps in series at 99.9%", serial(0.999, 20));
        show("2 independent replicas at 99%", parallel(0.99, 2));
        show("3 independent replicas at 99%", parallel(0.99, 3));
    }
}
```

```output
one service at 99.9%               99.90000%  ~526 min down/year
5 hard deps in series at 99.9%     99.50100%  ~2,623 min down/year
20 hard deps in series at 99.9%    98.01889%  ~10,413 min down/year
2 independent replicas at 99%      99.99000%  ~53 min down/year
3 independent replicas at 99%      99.99990%  ~1 min down/year
```

Two lessons follow. First, **every hard dependency subtracts availability**: twenty services each at three nines give a request path that fails roughly a week a year in total. A service cannot be more available than the product of the things it cannot work without, which is why the later sections push you to make dependencies optional wherever you can. Second, **redundancy multiplies the unlikelihood of failure**, but only if the replicas fail independently. Two replicas on the same host, in the same zone, or running the same bad deployment fail together, and the 99.99% in the table becomes fiction. The formula's word "independent" is doing most of the work.

### Latency

**Latency** is how long a request takes. For reliability, averages hide the problem: if 99 requests take 50 ms and one takes 5 seconds, the mean is about 100 ms and looks fine while one user in a hundred waits five seconds. Reliability work uses **percentiles**: p50 (median), p99 (99% of requests are faster than this) and p99.9. A page that fans out to 30 backend calls sees the backends' tail latency on almost every page load, so the tail is what users actually feel.

A slow response is often a failure in disguise. Past some threshold the user has left, the upstream caller has timed out, or the response arrives after it is useful. That is why reliability targets usually combine availability and latency: "99.9% of requests succeed **within 300 ms**".

### Correctness

**Correctness** means the answer is right: the balance reflects every committed transaction, the price matches the catalogue, the event was processed once. Correctness failures are the most expensive because they are silent. Health checks pass, latency is normal, and the system confidently returns stale or wrong data. Duplicate message processing, lost writes during failover and caches serving outdated values are typical causes. Some correctness guarantees are tunable trade-offs against availability (see [[d4-cap]]); others, such as "never charge twice", are non-negotiable and are enforced with idempotency ([[c12-idempotency]]).

These three dimensions are later turned into **Service Level Indicators (SLIs)** and **Service Level Objectives (SLOs)** — measured signals and the targets for them — in [[c12-sli-slo-sla]].

## Partial Failure in Distributed Systems {#c12-partial-failure}

A **partial failure** is a failure of some components of a system while the rest keep running. In a single program, failures are usually total: the process crashes, and everything stops together. In a distributed system, one service, one machine, one network link or one disk can fail while everything around it carries on. That is normal operation, not an exception, and it is what makes distributed systems harder to reason about.

### The ambiguity problem

Suppose the order service sends "charge 20 to card X" to the payment service and gets no reply within two seconds. From the caller's side, all of these look identical:

| What actually happened | Was the card charged? |
|---|---|
| The request never reached payment (network dropped it) | No |
| Payment received it and crashed before charging | No |
| Payment charged the card; the response was lost | Yes |
| Payment is still processing, just slowly | Not yet, maybe soon |

The caller cannot tell which case it is in. Retrying may double-charge; giving up may leave a charge with no order. This **uncertainty of outcome** is the heart of partial failure, and it is why distributed systems rely on timeouts to stop waiting, on idempotency keys so that retries are safe, and on reconciliation to settle outcomes later. A clean error ("card declined") is easy to handle; silence is the hard case.

### Gray failure and slowness

The worst partial failures are not crashes but **gray failures**: a component that is degraded in a way some observers see and others do not. A database whose disk is failing answers health checks but takes 4 seconds per query. A node drops 2% of packets. A dependency returns correct answers for most customers and errors for one shard. A load balancer's health check sees "up", while users see errors.

Slowness is particularly dangerous because it spreads. If checkout calls recommendations with no timeout and recommendations becomes slow, every checkout thread ends up waiting on it. The thread pool fills, new checkout requests queue, and checkout is now "down" because an optional service got slow. That chain is a **cascading failure** ([[d7-cascading-failures]]), and most of the patterns in this track — timeouts, bulkheads, circuit breakers, load shedding — exist to stop it.

### Designing for partial failure

Three habits follow from this. Assume every remote call can fail, hang, or succeed without you learning about it, and decide in advance what the code does in each case. Put a deadline on every remote call so that slowness becomes a clean error ([[c12-timeouts]]). Make operations safe to repeat so that "I don't know if it worked" can be resolved by retrying ([[c12-idempotency-keys]]). And measure from the user's side as well as from inside each component, because gray failures are invisible to self-reported health.

## Blast Radius & Failure Domains {#c12-blast-radius}

The **blast radius** of a failure is how much of the system and how many users it affects. A **failure domain** is a set of components that can fail together because they share something: a machine, a rack, a power supply, an availability zone, a region, a database, a configuration file, a deployment, or a piece of code. Reliability design accepts that failures will happen and works to keep each one inside a small domain.

### Common failure domains

| Domain | What they share | Typical failure |
|---|---|---|
| Process / host | Memory, CPU, disk | Out-of-memory crash, disk full |
| Availability zone | Power, cooling, network in one data centre group | Zone outage |
| Region | Control plane, regional services | Region-wide service disruption |
| Shared dependency | One database, cache or queue | Database overload takes down every caller |
| Deployment | One version of code or config rolled out everywhere | Bad release breaks all instances |
| Tenant or shard | A slice of data | One huge customer's traffic overwhelms its shard |

The last two rows are easy to forget. Many of the largest outages were caused not by hardware but by one configuration change or deployment applied to every instance at once. Code and configuration are failure domains too.

### Techniques to limit blast radius

- **Redundancy across domains.** Run replicas in at least two, usually three, availability zones, so a zone outage removes a third of capacity rather than all of it ([[d4-redundancy-every-tier]]).
- **Staged rollouts.** Deploy to one canary instance, then one zone, then everywhere, watching metrics at each stage. A bad change then hurts a small percentage of traffic before it is rolled back.
- **Cells and sharding.** Split users across independent **cells**, each a full copy of the stack serving a subset of customers. A failure in one cell affects only its customers. Shuffle sharding goes further by giving each customer a different combination of nodes, so one noisy customer rarely shares all its nodes with another.
- **Isolation of resources.** Separate thread pools, connection pools and queues per dependency or per tenant, so one exhausted resource cannot starve the others ([[c12-bulkheads]], [[c12-connection-pool-isolation]]).
- **Limits.** Rate limits and quotas per client keep one caller from consuming all capacity.

A useful design question for any component is "if this fails, who notices?" If the honest answer is "every user of every feature", it is either a candidate for redundancy and isolation, or a single point of failure that should be documented and watched closely.

## Fail-Fast vs Fail-Safe {#c12-fail-fast-vs-fail-safe}

When something goes wrong, a component can **fail fast** — stop immediately and report the error loudly — or **fail safe** — continue in a reduced but harmless mode, using defaults, cached data or a skipped feature. Neither is always right. Choosing between them for each failure is one of the most important reliability decisions you make.

(Java also uses "fail-fast" for iterators that throw `ConcurrentModificationException` when a collection changes during iteration, and "fail-safe" for iterators over snapshot copies. It is the same idea at a smaller scale: detect a broken assumption early rather than continue on bad data.)

### When to fail fast

Fail fast when continuing would produce **wrong results** or hide a problem that will only get worse. A service that starts with a missing database password, a negative pool size, or an unparseable feature flag file should refuse to start; a deployment system will then halt the rollout before the bad config reaches every instance. A request that violates an invariant (a negative order total) should be rejected at the boundary rather than half-processed. A call to an overloaded dependency should be rejected quickly by a circuit breaker instead of waiting 30 seconds, because a fast error frees threads and lets callers react.

### When to fail safe

Fail safe when the feature is **optional** and a reduced answer is better than no answer. If recommendations are unavailable, show bestsellers. If the personalised price service times out, show the list price only if that is acceptable to the business. If the feature flag service is unreachable, use the last known flags. The user gets a slightly worse page instead of an error page.

```java title="FailModes.java"
import java.util.*;
import java.util.function.Supplier;

public class FailModes {
    // Fail fast: refuse to start with a config that can only produce wrong behaviour.
    static int requirePositive(Map<String, String> config, String key) {
        String raw = config.get(key);
        if (raw == null) throw new IllegalStateException("missing config: " + key);
        int value = Integer.parseInt(raw);
        if (value <= 0) throw new IllegalStateException(key + " must be > 0, got " + value);
        return value;
    }

    // Fail safe: an optional feature degrades to a harmless default instead of failing the page.
    static List<String> recommendationsOrDefault(Supplier<List<String>> call) {
        try {
            return call.get();
        } catch (RuntimeException e) {
            System.out.println("recommendations unavailable: " + e.getMessage());
            return List.of("bestsellers");
        }
    }

    public static void main(String[] args) {
        try {
            requirePositive(Map.of("db.pool.size", "0"), "db.pool.size");
        } catch (IllegalStateException e) {
            System.out.println("startup aborted: " + e.getMessage());
        }
        List<String> recs = recommendationsOrDefault(() -> {
            throw new RuntimeException("timeout after 200 ms");
        });
        System.out.println("page rendered with " + recs);
    }
}
```

```output
startup aborted: db.pool.size must be > 0, got 0
recommendations unavailable: timeout after 200 ms
page rendered with [bestsellers]
```

The two methods show the two attitudes. `requirePositive` throws as soon as it sees a value that can only cause trouble later; a pool of size 0 would otherwise make every request hang waiting for a connection. `recommendationsOrDefault` catches the failure of an optional call, logs it so the problem stays visible, and returns a safe default so the page still renders.

### The dangers of each

Fail-safe has a trap: **silent degradation**. A fallback that hides errors for weeks turns into a permanent, unnoticed outage of the feature. Every fallback must be logged and counted, and someone must be alerted when it is used heavily. Fail-safe also must be genuinely safe: "if the fraud check fails, approve the payment" is fail-*open* and is not safe for the business; the safe choice there is to decline or queue for review. For security controls, safe usually means **fail closed** (deny).

Fail-fast has its own trap: failing fast on an *optional* dependency makes it critical. If checkout throws whenever recommendations is slow, recommendations is now part of checkout's availability. Fail fast at boundaries and on broken invariants; fail safe around optional features.

## Defense in Depth for Dependencies {#c12-defense-in-depth-reliability}

**Defence in depth** means relying on several independent layers of protection instead of one. The term comes from security, but it applies equally to reliability: every individual safeguard has gaps, so you stack safeguards whose gaps do not line up. For a remote dependency, no single setting — not even a good timeout — protects you from every failure mode.

### The layers around one dependency call

Consider checkout calling the inventory service. A well-defended call has these layers, from the inside out:

```mermaid title="Layers of protection around a dependency call"
flowchart LR
  A["Request"] --> B["Deadline / timeout"]
  B --> C["Retry with backoff and budget"]
  C --> D["Circuit breaker"]
  D --> E["Bulkhead: dedicated pool"]
  E --> F["Inventory service"]
  D -.->|open| G["Fallback or fast error"]
```

1. **Timeout** turns a hang into an error in bounded time ([[c12-timeouts]]).
2. **Retries** with exponential backoff, jitter and a retry budget recover from brief glitches without multiplying load during a real outage ([[c12-retries]], [[c12-retry-budgets]]).
3. **Circuit breaker** stops calling a dependency that is clearly failing, so callers get fast errors and the dependency gets room to recover ([[c12-circuit-breakers]]).
4. **Bulkhead** gives the dependency its own limited pool of threads or connections, so even if it hangs, it can only tie up that pool ([[c12-bulkheads]]).
5. **Fallback** decides what the user sees when all else fails: cached data, a default, or a clear error ([[c12-graceful-degradation]]).

Each layer covers a gap in the others. A timeout alone still lets every thread wait the full timeout during an outage; the circuit breaker fixes that. A circuit breaker alone does nothing about the first few slow calls; the timeout and bulkhead handle those. Retries alone make an overloaded dependency worse; the budget and breaker stop that. The layers also interact, which is why later lessons cover how to combine them ([[c12-breaker-vs-retry]], [[c12-retry-amplification]]).

### Layers beyond the call site

Defence in depth continues outside the calling code. The dependency protects itself with **load shedding** and rate limits ([[c12-load-shedding]]). The platform protects it with **health checks** that remove bad instances ([[c12-health-checks]]). Data protection adds replicas and backups. Operations add monitoring, alerts and runbooks. Deliberately injecting failures with **chaos testing** ([[c12-chaos-testing]]) checks that the layers actually work, because untested fallbacks often fail the first time they are needed.

The principle to carry forward: never let one mechanism be the only thing between a dependency's failure and your users.

## Critical vs Non-Critical Dependencies {#c12-dependency-criticality}

A **critical dependency** is one without which a request cannot be served correctly: checkout cannot complete without the payment provider or the orders database. A **non-critical** (soft) dependency improves the response but is not required: recommendations, reviews, a "frequently bought together" widget, analytics tracking. Classifying every dependency this way tells you where to spend reliability effort and how each call should fail.

### Why classification matters

Recall the availability arithmetic: a request's availability is bounded by the product of its *hard* dependencies. A non-critical dependency that is handled correctly — with a timeout and a fallback — does not count in that product at all. Turning a dependency from critical into non-critical is therefore one of the most powerful reliability improvements available, often more effective than making the dependency itself more reliable.

The danger is **accidental criticality**. A dependency intended to be optional becomes critical whenever its failure breaks the request: a missing timeout lets its slowness consume your threads, an uncaught exception from its client fails the whole page, or it is called synchronously before the critical work starts. Many outages begin with "the analytics service went down and took checkout with it".

### How to classify

For each dependency of an endpoint, ask:

1. If this dependency returns an error, can we still give the user a correct, useful response?
2. If it is slow, will we wait for it, and for how long?
3. Is there a safe fallback (cache, default, skip, queue for later)?
4. Who owns it, and what availability does it promise?

Write the answers in a table per endpoint:

| Dependency | Criticality | On failure | Protection |
|---|---|---|---|
| Orders database | Critical | Return error, do not accept order | Replicas, failover, short timeout |
| Payment provider | Critical | Error, or accept and charge later if business allows | Timeout, idempotency key, retries with budget |
| Inventory | Critical for reservation | Error, or accept with later confirmation | Timeout, breaker, bulkhead |
| Recommendations | Non-critical | Show bestsellers | 150 ms timeout, breaker, fallback |
| Analytics events | Non-critical | Drop or buffer asynchronously | Asynchronous, never on request path |

### Design consequences

Critical dependencies get redundancy, careful capacity planning, the strictest monitoring, and fast clear errors when they fail. Their number on any request path should be kept small. Non-critical dependencies get tight timeouts, fallbacks, separate resource pools and, where possible, asynchronous calls off the request path (publishing an event instead of calling synchronously). Criticality can also be **converted**: accepting an order and confirming payment later through a saga ([[c11-saga]]) moves the payment provider off the synchronous path, at the cost of an extra "pending" state. Later lessons on [[c12-feature-degradation]] build on this classification to decide which features to switch off under stress.

## In real systems

Large services publish a dependency map with criticality labels and review it when new dependencies are added. Deployments are staged by zone or cell to bound the blast radius of bad changes. Product pages are built so that optional widgets load independently and fail to an empty slot. Configuration is validated at startup so that bad values fail fast in the canary. Fallback usage is tracked as a metric, and game days or chaos experiments verify that zone loss and dependency outages behave as designed.

## Trade-offs and alternatives

Every reliability mechanism has a cost. Redundancy across zones adds cross-zone traffic and money. Fallbacks add code paths that must be tested and can hide problems. Cells add operational overhead. Stricter correctness (strong consistency) can reduce availability during network partitions. The goal is not maximum reliability everywhere but enough reliability where users need it, which is why reliability targets are set per user journey and tied to an error budget in [[c12-slos]].

## Common mistakes

> [!MISTAKE] Treating "up" as "reliable"
> A service that answers health checks but takes five seconds or returns stale data is failing its users. Measure success, latency percentiles and correctness from the caller's side.

- **Counting replicas that are not independent.** Three replicas in one zone or on one config version fail together.
- **No timeout on a "non-critical" call.** Its slowness ties up your threads and makes it critical.
- **Silent fallbacks.** A default that is never logged or alerted on hides a broken feature for weeks.
- **Failing open on safety checks.** When fraud detection or authorization is unavailable, the safe default is usually to deny or hold, not to approve.
- **Global rollouts.** Shipping a config change to every instance at once makes the whole fleet one failure domain.

> [!TIP] A one-question review
> For every new remote call in a code review, ask: what happens to this request if that call hangs for 30 seconds? The answer reveals whether it has a timeout, a fallback and the right criticality.

## Interview perspective

Interviewers probe these ideas through scenarios. "Your service depends on ten services at 99.9% each; what is your availability?" expects the product (about 99.0%) and the follow-up that you would make some of them non-critical. "A downstream call times out; did the operation happen?" expects the ambiguity of partial failure and idempotency keys. "How would you limit the impact of a bad deployment?" expects canaries, zone-by-zone rollout and cells. A strong candidate distinguishes fail-fast from fail-safe with examples and never suggests failing open on security or money.

```quiz
Q: A request needs four independent hard dependencies, each 99.9% available. What is the best possible availability of the request path?
- [ ] 99.9%, because each dependency is 99.9%
- [x] About 99.6%, because all four must be up and their availabilities multiply
- [ ] 99.99%, because four services provide redundancy
- [ ] 96%, because each dependency subtracts one percentage point
> When every dependency is required, availability is the product: 0.999 to the fourth power is about 0.996. Redundancy would only help if any one of them were enough, which is the opposite situation. Subtracting a percentage point each is not how independent probabilities combine.
```

```quiz
Q: The order service calls payment, waits 2 seconds, and gets no response. What can it conclude?
- [ ] The card was not charged, so it is safe to retry without precautions
- [ ] The card was charged, so it should mark the order paid
- [x] It cannot know; the charge may or may not have happened, so retries need an idempotency key
- [ ] The payment service is down and must be removed from the load balancer
> A timeout leaves the outcome unknown: the request may have been lost, processed with the reply lost, or still be running. An idempotency key makes retries safe whichever case occurred. A single timeout is not proof that the whole service is down.
```

```quiz
Q: The fraud-check service is unreachable during checkout. Which behaviour is fail-safe for the business?
- [ ] Approve the payment so customers are not inconvenienced
- [x] Decline or hold the payment for review, log it, and alert
- [ ] Retry the fraud check indefinitely until it responds
- [ ] Skip the fraud check silently and continue
> Fail-safe means failing into a harmless state. Approving without a fraud check fails open and risks losses; skipping silently also hides the problem. Retrying forever ties up resources and the user. Holding or declining with an alert is the safe, visible choice.
```

## Practice

1. Compute the availability of a request that needs a load balancer (99.99%), two services (99.95% each) and a database pair where either replica suffices (99.9% each). Which component dominates the result?
2. List the failure domains your current project shares across all instances. Which one has the largest blast radius?
3. For one endpoint you know, fill in a criticality table like the one above, and identify one dependency that is accidentally critical.
4. Write a fail-fast startup check for a service that requires a non-empty `PAYMENT_API_URL` that starts with `https://`.
5. Draw the layers of protection you would put around a call to a third-party shipping-rate API used on the checkout page.

## Quick revision {#quick-revision}

- Reliability = correct answers, in acceptable time, despite failures. Dimensions: availability, latency (percentiles, not averages), correctness.
- Serial hard dependencies multiply availability down; independent redundancy multiplies failure probability down. Independence is the key assumption.
- Partial failure: some parts fail while others run; a timeout leaves the outcome unknown; slowness spreads into cascading failure; gray failures evade health checks.
- Blast radius: how much a failure affects. Failure domains: host, zone, region, shared dependency, deployment, tenant. Limit with redundancy across domains, staged rollouts, cells, resource isolation, limits.
- Fail fast on broken invariants, bad config and overloaded dependencies; fail safe around optional features; never fail open on money or security; log every fallback.
- Defence in depth: timeout, retries with budget, circuit breaker, bulkhead, fallback, plus load shedding, health checks and chaos testing.
- Critical dependencies bound availability; non-critical ones need timeouts and fallbacks to stay non-critical; convert critical to non-critical where possible (asynchronous, saga).

## Key takeaways {#key-takeaways}

- Failures are constant in distributed systems; reliability is about keeping them small, visible and survivable.
- Measure reliability from the user's side as availability, latency percentiles and correctness together.
- Every hard dependency lowers your best possible availability, so minimise them.
- Silence from a remote call is ambiguous; design with timeouts and idempotency from the start.
- Choose failure domains deliberately and keep each failure inside one.
- Fail fast where continuing would be wrong; fail safe where a reduced answer is acceptable.
- Stack independent safeguards around every dependency, because each one alone has gaps.
