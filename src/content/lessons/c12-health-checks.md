---
summary: A health check is how a running service tells its orchestrator and load balancer whether to restart it, whether to send it traffic, and when it is safe to stop. You will learn the difference between liveness, readiness and startup probes, what each should and should not check, how to shut down without dropping requests, and how probes make rolling deploys safe.
difficulty: intermediate
minutes: 60
objectives:
  - Explain the different questions liveness, readiness and startup probes answer, and the action each failure triggers
  - Design dependency checks that are bounded by timeouts, cached and limited to dependencies the instance truly needs
  - Recognise health-check anti-patterns such as dependency checks on liveness and always-UP endpoints, and fix them
  - Trace a graceful shutdown from SIGTERM to process exit and configure the timeouts so no request is dropped
  - Configure a rolling deploy whose speed and safety are controlled by readiness, surge and unavailability settings
---

## Introduction

Imagine a service running as ten copies behind a load balancer. One copy has a deadlocked thread pool: it accepts TCP connections but never answers. Another has just started and is still opening its database connections. A third is being replaced by a new version and has been told to stop. From the outside all three are "running processes", yet sending a user request to any of them produces a timeout or an error.

Something has to decide, continuously and automatically, which copies should receive traffic, which should be restarted and which can be switched off. People cannot do it fast enough. The service itself has to report its state, and the infrastructure has to act on that report. The report is a **health check**: a cheap, repeated question the platform asks each instance, usually as an HTTP request such as `GET /actuator/health/readiness`, answered with a status code.

Health checks look trivial — return `200 OK` — and that is why they cause so many outages. A check that is too strict restarts healthy instances; one that is too lax keeps sending traffic to broken ones; one that calls a shared database from every instance every second becomes load of its own. This lesson teaches how to ask the right question with the right check, then follows the two moments where health checks matter most: shutting an instance down and rolling out a new version.

## Before you start

- [[c12-reliability-foundations]] — failure is normal; the goal is to contain it.
- [[c12-timeouts]] — every check that calls something needs a timeout.
- [[c6-actuator]] — Spring Boot's management endpoints, including `/actuator/health`.
- [[c14-kubernetes]] — Pods, Deployments and Services; this lesson uses Kubernetes as the running example, but the ideas apply to any orchestrator or load balancer.

## The intuition

Think of a restaurant kitchen with several cooks. The head chef asks two very different questions during service.

The first is "Is this cook still functioning at all?" A cook who has fainted needs to be replaced; waiting will not help. That is **liveness**, and the response to failure is drastic: restart.

The second is "Can this cook take a new order right now?" A cook who is waiting for a delivery of fish, or who is cleaning down before going home, is perfectly fine but should not be handed new tickets. That is **readiness**, and the response to failure is gentle: stop routing work there, and check again shortly.

Most health-check bugs come from mixing the two. If the chef replaced every cook whose fish delivery was late, the kitchen would fire its whole staff on the day the supplier's van broke down — and the new cooks would have no fish either. The analogy stops in one place: a restarted process, unlike a new cook, comes back with exactly the same code and configuration, so restart only helps when the problem lives inside the process's own memory.

## What a health check is

A **probe** is one execution of a health check by some external caller. The caller might be the kubelet (the Kubernetes agent on each node), a cloud load balancer such as an AWS Application Load Balancer target group, a service mesh sidecar, or a container runtime's `HEALTHCHECK`. The caller sends a request on a schedule, interprets the response as pass or fail, and after enough consecutive failures takes an action.

In Kubernetes, an HTTP probe passes when the response status is at least 200 and below 400; anything else, or no response within `timeoutSeconds`, is a failure. Probes can also be a TCP connect, a gRPC health call, or a command run inside the container. The important tunables are:

| Field | Meaning | Kubernetes default |
|---|---|---|
| `periodSeconds` | How often to probe | 10 |
| `timeoutSeconds` | How long to wait for an answer | 1 |
| `failureThreshold` | Consecutive failures before acting | 3 |
| `successThreshold` | Consecutive successes to count as recovered | 1 |
| `initialDelaySeconds` | Wait after container start before the first probe | 0 |

From those numbers you can derive how fast an action happens: with the defaults, a dead instance is detected in roughly `periodSeconds × failureThreshold` = 30 seconds. Shorter periods detect failures faster but cost more probes and make the system more sensitive to brief hiccups. That tension — fast detection versus false alarms — runs through the whole lesson.

A health check is not monitoring. Monitoring records what happened so humans can understand it; a health check drives an automated decision about one instance, right now. A service can pass every probe while returning wrong answers to users, which is why you also need the symptom-based alerting covered in [[c12-slos]].

## Liveness vs Readiness {#c12-liveness-vs-readiness}

Liveness and readiness are two separate health checks that answer two separate questions. **Liveness** asks: *is this process broken in a way only a restart can fix?* **Readiness** asks: *should new requests be sent to this instance right now?* They differ in what they check and, more importantly, in what the platform does when they fail.

| Probe | Question | On failure (Kubernetes) |
|---|---|---|
| Liveness | Is the process fundamentally stuck? | Kill and restart the container |
| Readiness | Can it serve traffic now? | Remove the Pod from Service endpoints; keep it running |
| Startup | Has slow initialisation finished? | Keep waiting; liveness and readiness are not run until it passes; if it never passes within its budget, restart |

### Liveness

A liveness failure leads to a restart, so liveness should fail only for conditions that a restart actually cures and that will not cure themselves. Good examples are a deadlocked request-handling thread pool, an event loop that has stopped turning, or a corrupted in-memory state the application has detected and cannot recover from. In practice, for most JVM web services, the honest liveness check is very shallow: "the HTTP server can still accept a request and run a few lines of code". If the server cannot even do that, the probe times out, which is itself the failure signal.

Liveness should **not** check the database, a cache, or another service. If the database is down, restarting your service does not bring the database back. It only adds a cold start, empties connection pools and in-memory caches, and — because every instance sees the same database outage at the same moment — restarts the whole fleet at once.

### Readiness

A readiness failure takes the instance out of rotation without killing it. The instance keeps running, keeps probing, and is put back as soon as readiness passes again. That makes readiness the right place for conditions that are temporary or external: still warming up, a required dependency unreachable, the instance overloaded, or the instance shutting down.

Readiness is also what makes deploys safe. A new instance is not sent traffic until it says it is ready, so a version that cannot connect to its database never receives a user request. Kubernetes implements this by maintaining **EndpointSlices** for each Service: only Pods whose readiness passes are listed, and kube-proxy, ingress controllers and service meshes route only to listed endpoints.

### Startup

Some JVM applications take a long time to start: loading a large Spring context, running database migrations, warming caches. A liveness probe that begins immediately would kill such an application before it ever finished starting, and it would loop forever. The old fix was a large `initialDelaySeconds`, which also delays failure detection after every later restart. The **startup probe** is the cleaner fix: while it has not yet succeeded, Kubernetes runs neither liveness nor readiness. Once it passes, it never runs again for that container, and the normal probes take over. Its budget is `failureThreshold × periodSeconds`, for example 30 × 10 = 300 seconds to finish starting.

### A timeline

The program below models one instance's state and the two endpoints. It is a plain Java simulation — no framework — so you can see which conditions affect which probe.

```java title="ProbeDemo.java"
import java.util.concurrent.atomic.*;

public class ProbeDemo {
    enum Phase { STARTING, READY, DRAINING, STOPPED }

    static final AtomicReference<Phase> phase = new AtomicReference<>(Phase.STARTING);
    static final AtomicBoolean dbReachable = new AtomicBoolean(true);
    static final AtomicInteger inFlight = new AtomicInteger();

    // Liveness: can this process still make progress? No dependency calls.
    static int liveness() {
        return phase.get() == Phase.STOPPED ? 503 : 200;
    }

    // Readiness: should the load balancer send new requests here right now?
    static int readiness() {
        boolean ok = phase.get() == Phase.READY && dbReachable.get();
        return ok ? 200 : 503;
    }

    static void probe(String moment) {
        System.out.printf("%-24s phase=%-9s live=%d ready=%d inFlight=%d%n",
                moment, phase.get(), liveness(), readiness(), inFlight.get());
    }

    public static void main(String[] args) {
        probe("t=0 booting");
        phase.set(Phase.READY);              // pools warmed, migrations done
        probe("t=20 warmed up");
        dbReachable.set(false);              // database blip
        probe("t=40 db unreachable");
        dbReachable.set(true);
        probe("t=45 db back");
        inFlight.set(3);
        phase.set(Phase.DRAINING);           // SIGTERM received
        probe("t=60 SIGTERM");
        inFlight.set(0);                     // in-flight requests finished
        phase.set(Phase.STOPPED);
        probe("t=68 drained, exiting");
    }
}
```

```output
t=0 booting              phase=STARTING  live=200 ready=503 inFlight=0
t=20 warmed up           phase=READY     live=200 ready=200 inFlight=0
t=40 db unreachable      phase=READY     live=200 ready=503 inFlight=0
t=45 db back             phase=READY     live=200 ready=200 inFlight=0
t=60 SIGTERM             phase=DRAINING  live=200 ready=503 inFlight=3
t=68 drained, exiting    phase=STOPPED   live=503 ready=503 inFlight=0
```

Read the `live` column first: it stays `200` through the boot, the database blip and the start of shutdown. None of those are reasons to restart. The `ready` column changes four times, each for a different reason — not warmed up, dependency down, recovered, draining — and each is a reason to stop sending *new* work without touching the process. That asymmetry is the whole design.

### In Spring Boot

Spring Boot (since 2.3) models this directly with `ApplicationAvailability`, which tracks a `LivenessState` (`CORRECT` or `BROKEN`) and a `ReadinessState` (`ACCEPTING_TRAFFIC` or `REFUSING_TRAFFIC`). When it detects it is running on Kubernetes it exposes them as health groups at `/actuator/health/liveness` and `/actuator/health/readiness`; elsewhere you enable them with `management.endpoint.health.probes.enabled=true`. Readiness switches to `ACCEPTING_TRAFFIC` only after the application context has started and startup runners have completed, and switches back to `REFUSING_TRAFFIC` when shutdown begins. By default neither group includes dependency checks such as `db`; you opt in, for readiness only, as shown in the next section. [[c6-health-groups]] covers the configuration in depth.

```yaml title="deployment.yaml (container section)"
startupProbe:
  httpGet: { path: /actuator/health/liveness, port: 8080 }
  periodSeconds: 5
  failureThreshold: 36          # up to 180 s to start
livenessProbe:
  httpGet: { path: /actuator/health/liveness, port: 8080 }
  periodSeconds: 10
  timeoutSeconds: 2
  failureThreshold: 3
readinessProbe:
  httpGet: { path: /actuator/health/readiness, port: 8080 }
  periodSeconds: 5
  timeoutSeconds: 2
  failureThreshold: 2
```

The startup probe reuses the liveness endpoint: "the process can answer at all" is exactly the signal that startup has finished. Readiness probes more often with a lower threshold because taking an instance out of rotation is cheap and reversible; liveness is slower to fire because a restart is expensive.

## Dependency Probes & Deep Checks {#c12-dependency-probes}

A **dependency probe** is a part of a health check that tests something the service relies on — the database, Redis, a message broker, a downstream API. A **shallow check** answers from the process's own state ("I am running"); a **deep check** actually exercises a dependency ("I ran `SELECT 1` on my connection pool and it returned"). Deep checks catch more problems, but every dependency you add is one more way for the check to fail when the instance itself is fine. The design question is which dependencies earn a place, and how to call them safely.

### Which dependencies belong in readiness

Include a dependency in readiness only when the instance **cannot do useful work without it** and when **taking this instance out of rotation helps**. Those two conditions rule out a lot.

A service whose every request reads from PostgreSQL cannot serve anything without its connection pool, so a database check belongs in readiness. But ask the second question too: if the database is down for *every* instance, readiness fails everywhere, the Service has zero endpoints, and clients get connection errors instead of the fast, well-formed `503` your application could have returned. Some teams accept that; others keep instances ready and let the request path fail fast with a [[c12-circuit-breakers|circuit breaker]]. Neither is universally right, but you should choose deliberately. A dependency check in readiness is most useful when failures are *per instance* — this Pod's connection pool is exhausted, this node lost its network route — because then removing that one instance moves traffic to healthy ones.

A payment provider used by one endpoint out of twenty does not belong in readiness at all. If it is down, the other nineteen endpoints still work; failing readiness would take them all away. That situation calls for [[c12-graceful-degradation]] on the affected feature instead.

In Spring Boot the opt-in is one property per group:

```properties title="application.properties"
management.endpoint.health.group.readiness.include=readinessState,db,redis
management.endpoint.health.group.liveness.include=livenessState
```

### Writing a custom indicator

When a built-in indicator does not fit, implement `HealthIndicator`. The fragment below (a Spring bean; it needs Spring Boot Actuator on the classpath) reports a Kafka consumer as out of service when its lag is too high, so the instance stops taking HTTP traffic while it catches up:

```java title="ConsumerLagHealthIndicator.java"
@Component("consumerLag")
class ConsumerLagHealthIndicator implements HealthIndicator {
    private final LagTracker lag;           // updated by the consumer loop, read here

    ConsumerLagHealthIndicator(LagTracker lag) { this.lag = lag; }

    @Override
    public Health health() {
        long behind = lag.currentLag();     // no network call on the probe path
        Health.Builder b = behind > 50_000 ? Health.outOfService() : Health.up();
        return b.withDetail("lag", behind).build();
    }
}
```

Two choices matter here. The indicator reads a number the consumer already keeps in memory, so the probe costs nothing and cannot hang. And it reports `OUT_OF_SERVICE` rather than `DOWN`; both map to HTTP `503` by default, but the distinction tells humans reading the detail that this is a deliberate drain, not a fault. Whether lag should affect *HTTP* readiness at all depends on whether the two workloads share resources; if they do not, export lag as a metric and alert on it instead ([[c11-consumer-lag]]).

### Calling dependencies safely

A deep check runs every few seconds on every instance from every prober, so three rules apply.

**Bound it with a timeout shorter than the probe's.** If the database hangs, the check must return "unhealthy" before the prober gives up, or the probe reports a timeout that tells nobody anything.

**Cache the result.** Fifty instances probed every five seconds by the kubelet plus a load balancer make twenty `SELECT 1` queries per second against your database for no user benefit. Reusing a result for a few seconds removes almost all of that.

**Check what you use.** Ping the same connection pool your requests use, not a fresh connection: a fresh connection succeeds when the pool is exhausted, hiding the real problem.

The program below wraps a dependency check with a timeout and a time-to-live (TTL) cache. A simulated clock drives one probe per second; the dependency becomes slow at t = 6 s.

```java title="CachedProbe.java"
import java.util.concurrent.*;
import java.util.function.Supplier;

public class CachedProbe {
    // Wraps a dependency check: bounded by a timeout, result reused for ttlMillis.
    static final class DependencyCheck {
        private final Supplier<Boolean> check;
        private final long timeoutMillis, ttlMillis;
        private final ExecutorService pool = Executors.newSingleThreadExecutor();
        private boolean lastResult;
        private long lastCheckedAt = Long.MIN_VALUE / 2;
        int realCalls;

        DependencyCheck(Supplier<Boolean> check, long timeoutMillis, long ttlMillis) {
            this.check = check; this.timeoutMillis = timeoutMillis; this.ttlMillis = ttlMillis;
        }

        synchronized boolean healthy(long nowMillis) {
            if (nowMillis - lastCheckedAt < ttlMillis) return lastResult;  // cached
            realCalls++;
            Future<Boolean> f = pool.submit(check::get);
            try {
                lastResult = f.get(timeoutMillis, TimeUnit.MILLISECONDS);
            } catch (TimeoutException e) {
                f.cancel(true);
                lastResult = false;          // too slow counts as unhealthy
            } catch (Exception e) {
                lastResult = false;
            }
            lastCheckedAt = nowMillis;
            return lastResult;
        }
        void close() { pool.shutdownNow(); }
    }

    public static void main(String[] args) {
        long[] dbLatency = {5};
        DependencyCheck db = new DependencyCheck(() -> {
            try { Thread.sleep(dbLatency[0]); } catch (InterruptedException e) { return false; }
            return true;
        }, 200, 5_000);

        // Simulated clock: one probe per second for 12 seconds.
        for (long t = 0; t <= 12_000; t += 1_000) {
            if (t == 6_000) dbLatency[0] = 1_000;     // database becomes very slow
            boolean ok = db.healthy(t);
            if (t % 3_000 == 0) System.out.println("t=" + t + "ms ready=" + ok);
        }
        System.out.println("probe requests: 13, real database checks: " + db.realCalls);
        db.close();
    }
}
```

```output
t=0ms ready=true
t=3000ms ready=true
t=6000ms ready=true
t=9000ms ready=true
t=12000ms ready=false
probe requests: 13, real database checks: 3
```

Thirteen probes cost only three real checks, at t = 0, 5 and 10 s. The check at 10 s took longer than the 200 ms timeout, so the probe returned `false` promptly instead of hanging for a full second. Notice the price of caching too: the database became slow at 6 s, but readiness kept reporting `true` at 6 s and 9 s because it was serving a cached answer. The TTL is the maximum extra detection delay you accept in exchange for less load; a few seconds is usually right.

Spring Boot does not cache indicator results by default; the `management.endpoint.health.cache.time-to-live` property caches the endpoint's response, and indicators that are expensive can do their own caching as above.

## Health-Check Anti-Patterns {#c12-health-check-anti-patterns}

A **health-check anti-pattern** is a check that looks reasonable but makes the system less reliable than having no check at all. Each one below has caused real production outages; the pattern behind most of them is a check that turns one failure into many.

### Dependencies on liveness

The most damaging mistake is putting a shared dependency in liveness. Suppose liveness pings the database and the database has a 40-second failover. Every instance fails liveness three times in a row and Kubernetes restarts all of them at roughly the same moment. When the database returns, it is hit by every instance's connection pool initialising at once, startup takes longer under that load, and some instances fail their startup budget and restart again. A 40-second database event has become a multi-minute full outage. The fix is the rule from the liveness section: liveness checks only the process itself.

### Readiness that mirrors liveness

Pointing both probes at the same endpoint seems tidy but loses the distinction: every condition that should merely drain the instance now also restarts it, and nothing can drain without a restart. Keep them as separate endpoints with separate contents, even if both are shallow today.

### Cascading deep checks

Service A's readiness calls service B's health endpoint, which calls C's, which checks the database. Now one slow database marks A, B and C all unready, and a probe of A fans out into a chain of synchronous calls multiplied by every instance. Each service should check only its *own* direct resources; whether B is reachable is the business of A's request path (timeouts, circuit breakers), not A's readiness.

### Always UP

`return ResponseEntity.ok("UP")` in a controller tells the load balancer the route exists and nothing more. It passes while the thread pool is deadlocked behind a different executor, while the connection pool is exhausted and while the application is shutting down. A hard-coded health check is worse than none because it creates false confidence. At minimum, serve the check from the same server and thread pool as real traffic, and let it reflect the application's real state.

### Too sensitive, or too slow

A `timeoutSeconds` of 1 with a `failureThreshold` of 1 restarts an instance during a single long garbage-collection pause. Conversely, a 60-second period with a threshold of 5 leaves a dead instance in rotation for five minutes. Choose thresholds from how long a real failure lasts versus a transient one, and expect probes to fail occasionally under heavy load. If probes routinely time out because the request thread pool is saturated, the instance genuinely cannot take more traffic; failing readiness is correct, but failing liveness is not.

### Exposing too much

`/actuator/health` with `show-details=always` can reveal database hostnames, versions, disk paths and the names of internal services to anyone who can reach it. Probers need only the status code. Serve management endpoints on a separate port that is reachable only inside the cluster (`management.server.port`), keep details hidden from unauthenticated callers, and do not put authentication in front of the probe path itself — the kubelet will not send your credentials. Restrict it by network instead ([[c6-actuator-security]]).

### Expensive checks

A health check that runs a reporting query, writes a row, or calls a paid API on every probe has a cost that scales with instances × probers × frequency. Make checks cheap, cached and read-only.

| Anti-pattern | What goes wrong | Fix |
|---|---|---|
| Database or downstream service in liveness | Fleet-wide restart during a dependency blip | Liveness checks only the process |
| Same endpoint for liveness and readiness | Every drain becomes a restart | Separate endpoints and contents |
| Checking other services' health | One failure cascades across the call graph | Check only your own direct resources |
| Hard-coded `UP` | Broken instances stay in rotation | Reflect real state from the real request path |
| Threshold of 1, tight timeout | Restarts on GC pauses and load spikes | Thresholds sized to real failure durations |
| Public, detailed endpoint | Leaks infrastructure details | Internal port, minimal details |

## Graceful Shutdown & Drain {#c12-graceful-shutdown}

**Graceful shutdown** means an instance stops in an order that loses no work: it stops receiving new requests, finishes the requests it already accepted, releases its resources cleanly, and only then exits. **Draining** is the middle part — letting in-flight work complete while no new work arrives. Without it, every deploy, scale-down and node maintenance cuts off requests mid-flight, and users see errors that no bug caused.

### What actually happens when a Pod stops

When Kubernetes decides to stop a Pod (a rolling update, a scale-down, a node drain), two things start **in parallel**:

1. The kubelet runs the container's `preStop` hook, if any, then sends `SIGTERM` to the main process. It then waits up to `terminationGracePeriodSeconds` (default 30) in total before sending `SIGKILL`, which cannot be caught.
2. The control plane marks the Pod as terminating and removes it from the Service's EndpointSlices. That change then has to propagate to every kube-proxy, ingress controller and mesh sidecar, which takes from milliseconds to a few seconds.

Because these are parallel, your process can receive `SIGTERM` *before* every load balancer has stopped sending it traffic. If the application stops accepting connections immediately, requests that arrive in that window fail. This race is the reason graceful shutdown needs a deliberate sequence, not only a signal handler.

```mermaid title="Pod termination, with a preStop delay"
sequenceDiagram
    participant CP as Control plane
    participant LB as kube-proxy / ingress
    participant K as kubelet
    participant App as Application
    CP->>LB: remove Pod from endpoints
    CP->>K: stop Pod
    K->>App: preStop hook (sleep 5)
    Note over LB: endpoint removal propagates
    K->>App: SIGTERM
    App->>App: readiness REFUSING_TRAFFIC, stop accepting
    App->>App: finish in-flight requests
    App->>App: close pools, flush, exit 0
    Note over K: SIGKILL only if grace period runs out
```

### The sequence that drops nothing

1. **Delay briefly.** A `preStop` hook that sleeps a few seconds gives endpoint removal time to propagate while the application keeps serving normally. (An `exec` hook running `sleep 5` needs a `sleep` binary in the image; recent Kubernetes versions also offer a built-in sleep action for `preStop`.)
2. **Stop accepting new work.** On `SIGTERM`, mark readiness as refusing traffic, stop the HTTP connector from accepting new connections, pause message consumers so they fetch no more records, and stop schedulers from starting new jobs.
3. **Drain.** Wait for in-flight requests, consumer batches and jobs to finish, up to a timeout.
4. **Release.** Commit consumer offsets for what was processed, flush buffered logs and metrics, close connection pools.
5. **Exit** before the grace period ends.

The timeouts must nest: `preStop delay + application drain timeout + cleanup` must be less than `terminationGracePeriodSeconds`, or the kubelet's `SIGKILL` arrives in the middle of step 3 and the careful drain is wasted.

### In Spring Boot

Spring Boot 3 supports graceful shutdown for Tomcat, Jetty, Undertow and Netty with `server.shutdown=graceful`; since Spring Boot 3.4 this is the default (earlier versions defaulted to `immediate`). On shutdown the web server stops accepting new requests and waits for active ones, up to `spring.lifecycle.timeout-per-shutdown-phase` (default 30 s). The context then closes beans in order — Kafka listener containers stop, `@PreDestroy` methods run, the `DataSource` closes. A configuration that fits inside the default 30-second Kubernetes grace period:

```properties title="application.properties"
server.shutdown=graceful
spring.lifecycle.timeout-per-shutdown-phase=20s
```

```yaml title="deployment.yaml"
terminationGracePeriodSeconds: 30
containers:
  - name: api
    lifecycle:
      preStop:
        exec: { command: ["sleep", "5"] }
```

Five seconds of `preStop`, up to twenty of drain, and five of margin for the rest of the context to close.

### The core mechanism in plain Java

Under the framework, draining is the same idea as `ExecutorService.shutdown()` followed by `awaitTermination`: refuse new tasks, let accepted ones run, and fall back to interruption only when the budget runs out.

```java title="DrainDemo.java"
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

public class DrainDemo {
    public static void main(String[] args) throws Exception {
        ExecutorService workers = Executors.newFixedThreadPool(4);
        AtomicInteger completed = new AtomicInteger();

        for (int i = 0; i < 3; i++) {             // three requests already in flight
            workers.submit(() -> {
                try { Thread.sleep(300); } catch (InterruptedException e) { return; }
                completed.incrementAndGet();
            });
        }

        // SIGTERM arrives: stop taking new work, let accepted work finish.
        workers.shutdown();
        try {
            workers.submit(() -> System.out.println("never runs"));
        } catch (RejectedExecutionException e) {
            System.out.println("new request rejected after shutdown()");
        }

        boolean drained = workers.awaitTermination(2, TimeUnit.SECONDS);
        System.out.println("drained in time: " + drained + ", completed: " + completed.get());
        if (!drained) workers.shutdownNow();      // grace period over: interrupt the rest
    }
}
```

```output
new request rejected after shutdown()
drained in time: true, completed: 3
```

`shutdown()` is the drain: the three accepted tasks finish, the fourth is refused. If a task took longer than two seconds, `awaitTermination` would return `false` and `shutdownNow()` would interrupt it — the in-process equivalent of `SIGKILL`, except that interruption is cooperative and only stops code that checks for it. A real server's drain timeout should therefore be shorter than the platform's hard kill, so that your code, not the kernel, decides what happens to unfinished work.

### Work that cannot finish in time

Some work is longer than any reasonable grace period: a 10-minute batch job, a long-polling connection, a WebSocket. Draining cannot wait for these. Design them to be **interruptible and resumable** instead: checkpoint progress, make each step idempotent ([[c12-idempotency]]), and let the next instance continue. For Kafka consumers, committing offsets only for fully processed records means an interrupted batch is redelivered rather than lost. WebSocket servers send a close frame so clients reconnect to another instance.

Signals and `docker stop` behaviour are covered in [[c14-signals-graceful-stop]]. One container-level pitfall is worth repeating here: if the Java process is not PID 1 (for example, it is started by a shell script without `exec`), the shell may receive `SIGTERM` and not forward it, so the JVM is killed after the grace period with no shutdown at all.

## Rolling Deploy Safety {#c12-rolling-deploy-safety}

A **rolling deploy** replaces the instances of a service a few at a time, so the service keeps serving throughout. It is safe only if two things hold: an instance is not given traffic until it is really ready, and an old instance is not removed until its replacement has taken over. Health checks provide the first, graceful shutdown provides the second, and a few deployment settings decide how fast and how cautiously the roll proceeds.

### The controls

A Kubernetes Deployment's rolling-update strategy has two main knobs:

- **`maxSurge`**: how many extra Pods above the desired count may exist during the update (default 25%).
- **`maxUnavailable`**: how many Pods below the desired count may be unavailable (default 25%).

With 8 replicas and the defaults, Kubernetes may run up to 10 Pods and must keep at least 6 available. It creates new Pods, waits until they are **available** — ready, and ready for at least `minReadySeconds` (default 0) — and only then terminates old ones. Setting `maxUnavailable: 0` with `maxSurge: 1` gives the most cautious roll: capacity never drops, and only one new Pod is in trial at a time.

`minReadySeconds` matters more than it looks. A new version that passes readiness, takes traffic, and crashes 15 seconds later would, with the default of 0, be counted as available immediately, and the roll would continue replacing healthy old Pods with doomed new ones. A `minReadySeconds` of 30 means each new Pod must stay ready for 30 seconds before the next step.

```mermaid title="One step of a rolling update (maxSurge 1, maxUnavailable 0)"
flowchart LR
    A["Create 1 new Pod"] --> B{"Startup and readiness pass?"}
    B -- no --> F["Roll stalls; old Pods keep serving"]
    B -- yes --> C{"Still ready after minReadySeconds?"}
    C -- no --> F
    C -- yes --> D["Terminate 1 old Pod (graceful drain)"]
    D --> E{"All Pods new?"}
    E -- no --> A
    E -- yes --> G["Rollout complete"]
```

### What readiness protects you from, and what it does not

If a new version cannot start or cannot pass readiness, the roll **stalls** with old Pods still serving: the failure is contained. After `progressDeadlineSeconds` (default 600) without progress the Deployment reports a `Progressing=False` condition. Kubernetes does not roll back on its own; your deploy pipeline must watch that condition (for example `kubectl rollout status`, which exits non-zero) and run `kubectl rollout undo`, or a delivery tool must do it.

Readiness does not catch a version that starts fine but returns wrong results or errors on some endpoints. To catch those, safe rollouts add:

- **Canary analysis**: send a small share of traffic to the new version, compare its error rate and latency with the old one, and continue only if they match. Tools such as Argo Rollouts or Flagger automate this against metrics.
- **Feature flags**: ship code dark and enable it separately, so a bad behaviour can be switched off without a redeploy.
- **Backward-compatible changes**: during a roll, old and new versions run *at the same time*, against the same database and message topics. A migration that renames a column breaks every old Pod the moment it runs. Use expand-and-contract: add the new column, deploy code that writes both, backfill, switch reads, and remove the old column in a later release. Message schemas follow the same rule.

### Rolling back is also a rollout

A rollback is the old version rolled forward with the same mechanics, so it is only as fast as your probes and drain allow, and only safe if the old code can still read whatever the new code wrote. That is the strongest argument for keeping schema and message changes backward compatible for at least one release: the ability to undo depends on it.

[[c14-k8s-rolling-updates]] covers Deployment mechanics in more depth.

## In real systems

A typical Spring Boot service on Kubernetes ends up with: a startup probe and a liveness probe on `/actuator/health/liveness` containing only `livenessState`; a readiness probe on `/actuator/health/readiness` containing `readinessState` plus the primary database; management endpoints on a separate internal port; `server.shutdown=graceful` with a drain timeout well inside the grace period; a short `preStop` sleep; and a Deployment with `maxUnavailable: 0`, a modest `maxSurge` and a `minReadySeconds` long enough to catch early crashes.

Outside Kubernetes the same roles exist under other names. An AWS target group health check is a readiness check: failing it stops traffic, and the target group's deregistration delay is the drain period. An Amazon ECS container health check, or an EC2 Auto Scaling health check, can replace the task or instance — that is liveness, with the same warning about dependencies. Teams also run **synthetic checks** from outside: a scheduled job that logs in and places a test order. These complement in-process health: they see what users see, including DNS, TLS and the load balancer, but they cannot tell you which instance is broken.

## Trade-offs and alternatives

| Choice | Benefit | Cost |
|---|---|---|
| Shallow liveness | No restart storms from dependencies | Misses some internal failures (for example a stuck background thread) unless you add a targeted signal |
| Database in readiness | Per-instance pool problems drain automatically | Full database outage empties the Service; clients see connection errors, not clean `503`s |
| Short probe period | Faster detection | More load, more sensitivity to transient pauses |
| Cached deep checks | Much less dependency load | Detection delayed by up to the TTL |
| Long grace period | Long requests finish | Slower deploys and scale-downs |
| `maxUnavailable: 0` | Capacity never drops | Needs spare cluster capacity for surge Pods |

Running without probes is an option only for something you would happily restart by hand. Manual load-balancer drains work for a handful of servers and fail as soon as deploys become frequent.

## Common mistakes

- **Checking the database in liveness.** A database blip restarts the fleet. Keep liveness to the process; put the database, if anywhere, in readiness.
- **No startup probe for a slow-starting app.** The liveness probe kills the JVM before it finishes starting, forever. Add a startup probe with a budget longer than your worst real start.
- **Readiness that never goes false during shutdown.** New requests keep arriving at a stopping instance. Let the framework flip readiness on shutdown, and add a `preStop` delay for endpoint propagation.
- **Drain timeout longer than the grace period.** `SIGKILL` arrives mid-drain. Keep `preStop + drain + cleanup < terminationGracePeriodSeconds`.
- **Treating "rollout finished" as "release is healthy".** Readiness proves the app started, not that it is correct. Watch error rates during and after the roll.
- **Breaking schema changes in one deploy.** Old and new versions run together during the roll; changes must be compatible with both.

## Interview perspective

**"What is the difference between liveness and readiness?"** Lead with the action, not the definition: a liveness failure restarts the container, a readiness failure removes it from load balancing while it keeps running. Then give the consequence: so liveness should only detect states a restart fixes, and anything external belongs in readiness or nowhere.

**"Should a health check call the database?"** Not liveness. For readiness, say it depends on whether the failure is per instance or shared, describe the "all instances unready" outcome, and mention timeouts and caching. Interviewers listen for whether you reason about the fleet, not just one instance.

**"How do you deploy without dropping requests?"** Readiness gates new Pods; `maxUnavailable`/`maxSurge` control capacity; graceful shutdown with a `preStop` delay handles the SIGTERM-versus-endpoint-removal race; drain timeouts nest inside the grace period. Strong candidates mention backward-compatible migrations and that Kubernetes does not roll back automatically.

**Follow-up: "Kafka consumer lag — should it fail a health check?"** Never liveness: restarting a lagging consumer triggers a rebalance and makes lag worse. Readiness only if the same instance serves HTTP and lag means it is overloaded; otherwise alert on lag and scale consumers up to the partition count.

```quiz
Q: A service's liveness probe runs `SELECT 1` against a shared PostgreSQL primary. The primary fails over and is unreachable for 45 seconds. With `periodSeconds: 10` and `failureThreshold: 3`, what is the most likely outcome?
- [ ] Only the instances whose connections broke are restarted
- [x] Every instance fails liveness at about the same time and the whole fleet restarts
- [ ] Instances are removed from load balancing but keep running
- [ ] Nothing, because liveness ignores database errors
> All instances share the database, so all fail three consecutive probes within about 30 seconds and are restarted together, adding cold starts on top of the outage. Removal from load balancing without a restart is what a readiness failure does, which is why dependency checks belong there, if anywhere.
```

```quiz
Q: Why can an instance still receive new requests after it gets SIGTERM in Kubernetes?
- [ ] SIGTERM is delivered only after the grace period expires
- [ ] Readiness probes keep running after SIGTERM and re-add the Pod
- [x] Endpoint removal and SIGTERM happen in parallel, and removal takes time to reach every proxy
- [ ] Kubernetes waits for the preStop hook before removing the Pod from endpoints
> The control plane removes the Pod from EndpointSlices while the kubelet runs preStop and sends SIGTERM; proxies learn of the removal asynchronously. A short preStop sleep covers that window. Terminating Pods are not re-added to endpoints by readiness.
```

```quiz
Q: A new version passes readiness, serves traffic, and crashes after 20 seconds. Which setting most directly stops a rolling update from replacing all old Pods with it?
- [ ] A higher `maxSurge`
- [x] `minReadySeconds` longer than 20 seconds
- [ ] A shorter `periodSeconds` on the liveness probe
- [ ] `terminationGracePeriodSeconds: 60`
> With `minReadySeconds: 30`, a new Pod must stay ready for 30 seconds before it counts as available, so the crash happens before the roll advances and old Pods keep serving. A larger surge makes the roll faster, not safer.
```

## Practice

1. Take a service you know and list every dependency it uses. For each, decide: liveness, readiness, or neither, and write one sentence justifying it in terms of what restart or drain would achieve.
2. Modify `CachedProbe` so a failed check is cached for only 1 second while a successful one is cached for 5. Explain why you might want asymmetric TTLs.
3. Write the shutdown timing budget for a service with a 5-second `preStop`, requests that take up to 25 seconds, and 5 seconds of cleanup. What must `terminationGracePeriodSeconds` be?
4. Design an expand-and-contract plan for renaming `customer.phone` to `customer.mobile_phone` across three releases, saying what runs during each rolling deploy.

## Quick revision {#quick-revision}

- Liveness fails → restart; readiness fails → removed from endpoints, keeps running; startup holds off both until slow init completes.
- Liveness: process-only, shallow. Never shared dependencies.
- Readiness: warm-up, per-instance dependency failure, overload, shutting down.
- Kubernetes defaults: period 10 s, timeout 1 s, failure threshold 3; HTTP 200–399 passes.
- Spring Boot: `/actuator/health/liveness` and `/readiness` groups; opt dependencies into readiness with `management.endpoint.health.group.readiness.include`.
- Deep checks: timeout shorter than the probe's, cache a few seconds, use the real pool, read-only and cheap.
- Anti-patterns: dependencies on liveness, readiness equal to liveness, cascading checks, hard-coded UP, threshold 1, public details.
- Shutdown: preStop delay → stop accepting → drain → release → exit; `preStop + drain + cleanup < terminationGracePeriodSeconds` (default 30 s).
- `server.shutdown=graceful` (default from Spring Boot 3.4), `spring.lifecycle.timeout-per-shutdown-phase` (default 30 s).
- Rolling update: `maxSurge`/`maxUnavailable` (25% defaults), `minReadySeconds`, `progressDeadlineSeconds` (600 s); no automatic rollback.
- Old and new versions coexist during a roll: schema and message changes must be backward compatible.

## Key takeaways {#key-takeaways}

- Choose a check by the action its failure triggers: restart for liveness, traffic removal for readiness.
- A restart only fixes problems inside the process, so liveness must never depend on anything shared.
- Deep checks belong in readiness only for dependencies the instance cannot work without, and must be bounded and cached.
- Graceful shutdown is a sequence — delay, stop accepting, drain, release, exit — that has to fit inside the platform's grace period.
- Readiness makes rolling deploys stall safely on broken versions, but correctness needs canaries, metrics and backward-compatible changes.
