---
summary: Health metrics tell you whether a service instance can do its job right now, and saturation metrics warn you before it stops being able to. You will learn liveness, readiness and startup probes, Spring Boot Actuator health groups, and how to read CPU, memory, queue and pool saturation.
difficulty: intermediate
minutes: 45
objectives:
  - Distinguish liveness, readiness and startup probes and the action an orchestrator takes when each fails
  - Design health checks that remove broken instances without causing restart storms
  - Configure Spring Boot Actuator health groups and a custom HealthIndicator
  - Identify saturation in CPU, memory, thread pools, connection pools and queues from their metrics
  - Describe a graceful shutdown sequence that avoids failed in-flight requests
---

## Introduction

A Java process can be running and still be useless. Its database may be unreachable, its thread pool may be full, it may still be loading a cache, or it may be stuck in a long garbage collection pause. A load balancer that keeps sending traffic to such an instance turns its problem into user-facing errors.

**Health metrics** answer the question "should this instance receive traffic, and is it alive at all?" They come in two forms. **Health checks (probes)** are endpoints an orchestrator such as Kubernetes or a load balancer calls to decide whether to route traffic or restart a container. **Saturation metrics** are continuous measurements of how full each resource is — CPU, memory, threads, connections, queues — and they warn you before a resource runs out. Saturation is the fourth golden signal ([[c16-use-red-golden]]), alongside latency, traffic and errors.

## Before you start

- **Spring Boot Actuator** — the health endpoint and its configuration. See [[c6-actuator]].
- **Kubernetes basics** — pods, containers, Services. See [[c14-kubernetes]].
- **Throughput and Little's Law** — saturation is what happens when load exceeds capacity. See [[c16-rps-concurrency]].

## The intuition

Think of an airport gate. "Is there a plane at the gate?" is one question; "is the plane fuelled, crewed and cleared for boarding?" is another. If there is no plane, you need to bring a new one (restart). If the plane is there but not ready, you stop sending passengers to that gate until it is (stop routing traffic) — towing it away and bringing a new plane would not help if the problem is that the fuel truck is late. And a plane that has just arrived needs time for cleaning before either question makes sense.

Those three questions are the three probe types. The analogy stops at saturation: an airport gate is either boarding or not, while a server degrades gradually as it fills up, which is why probes alone are not enough.

## Liveness, readiness and startup

| Probe | Question | Fails when | Orchestrator action |
|---|---|---|---|
| **Liveness** | Is the process able to make progress at all? | Deadlock, the application's internal state is broken | Kill and restart the container |
| **Readiness** | Can this instance serve requests right now? | Warming up, a critical dependency down, shutting down | Remove from load balancing; no restart |
| **Startup** | Has the application finished starting? | Still initialising | Hold off liveness and readiness checks until it succeeds |

The most important design rule follows from the actions: **a liveness failure causes a restart, so liveness must only fail when a restart would fix the problem.** A deadlocked thread pool is fixed by a restart. A database outage is not — every instance would fail liveness at once, Kubernetes would restart them all, and they would all fail again: a **restart storm** that turns a dependency blip into a full outage and slows recovery once the database returns. External dependencies therefore belong, if anywhere, in readiness.

Even readiness needs care with shared dependencies. If every instance's readiness fails because the shared database is down, every instance leaves the load balancer and users get connection errors instead of a fast, clear error response. Many teams include only dependencies that are *specific to an instance* (its local cache, its disk) in readiness, and handle shared outages with circuit breakers ([[c12-circuit-breakers]]) and fallback responses. [[c12-health-check-anti-patterns]] covers more cases.

**Startup probes** exist for slow-starting applications. A large Spring Boot service may take 60 seconds to start. Without a startup probe, the liveness probe would have to tolerate 60 seconds of failure, which also delays detecting a real deadlock later. With one, Kubernetes waits for startup to succeed (up to `failureThreshold × periodSeconds`) before liveness checks begin.

### Kubernetes configuration

```yaml title="deployment.yaml (container excerpt)"
startupProbe:
  httpGet: { path: /actuator/health/liveness, port: 8081 }
  periodSeconds: 5
  failureThreshold: 30        # allow up to 150 s to start
livenessProbe:
  httpGet: { path: /actuator/health/liveness, port: 8081 }
  periodSeconds: 10
  timeoutSeconds: 2
  failureThreshold: 3         # restart only after 30 s of failures
readinessProbe:
  httpGet: { path: /actuator/health/readiness, port: 8081 }
  periodSeconds: 5
  failureThreshold: 2
```

The thresholds matter as much as the paths. A single failed liveness check during a long GC pause should not restart a healthy JVM, so liveness tolerates several failures. Readiness reacts faster, because removing an instance from rotation is cheap and reversible. Port 8081 here is a separate management port, which keeps health endpoints off the public listener.

## Health checks in Spring Boot

Spring Boot Actuator's `/actuator/health` aggregates **health indicators**: built-in ones for the DataSource, disk space, Redis and others, plus any you write. Each reports a status — `UP`, `DOWN`, `OUT_OF_SERVICE` or `UNKNOWN` — and the endpoint returns HTTP 200 for `UP` and 503 for `DOWN` or `OUT_OF_SERVICE` by default.

Since Boot 2.3, Actuator also tracks the application's **availability state**. When it detects it is running on Kubernetes it enables the `liveness` and `readiness` health groups automatically; elsewhere enable them with `management.endpoint.health.probes.enabled=true`. Readiness becomes `ACCEPTING_TRAFFIC` only after the application has fully started, and switches to `REFUSING_TRAFFIC` when shutdown begins. You choose which indicators join each group:

```properties title="application.properties"
management.server.port=8081
management.endpoint.health.probes.enabled=true
# Liveness: only the JVM's own state. Never external dependencies.
management.endpoint.health.group.liveness.include=livenessState
# Readiness: startup/shutdown state plus instance-specific checks
management.endpoint.health.group.readiness.include=readinessState,localCache
management.endpoint.health.show-details=never
```

A custom indicator is a bean implementing `HealthIndicator`. Its bean name minus the `HealthIndicator` suffix becomes its id (`localCache` below). This needs a Spring Boot application to run:

```java title="LocalCacheHealthIndicator.java"
import org.springframework.boot.actuate.health.Health;
import org.springframework.boot.actuate.health.HealthIndicator;
import org.springframework.stereotype.Component;

@Component
class LocalCacheHealthIndicator implements HealthIndicator {
    private final ProductCache cache;

    LocalCacheHealthIndicator(ProductCache cache) {
        this.cache = cache;
    }

    @Override
    public Health health() {
        // Cheap in-memory check: probes run every few seconds on every instance.
        if (!cache.isWarm()) {
            return Health.outOfService().withDetail("loaded", cache.size()).build();
        }
        return Health.up().build();
    }
}
```

Keep indicators cheap and fast: they run on every probe, on every instance. A health check that runs a heavy database query every five seconds across 50 pods is a load generator. Protect the endpoint too — `show-details=never` stops it leaking hostnames and versions, and a management port that is reachable only inside the cluster keeps it from being an anonymous attack surface.

### Graceful shutdown

Readiness also prevents errors during deploys. When Kubernetes stops a pod, it sends `SIGTERM` and, in parallel, removes the pod from Service endpoints — but the removal takes a moment to reach every load balancer and proxy. If the application stops at once, requests already routed to it fail. The safe sequence:

1. Pod is marked for termination; readiness goes `DOWN` (Spring sets `REFUSING_TRAFFIC`), and endpoint removal propagates. A short `preStop` sleep (5–10 s) gives it time.
2. The application stops accepting new requests and finishes in-flight ones. Enable this with `server.shutdown=graceful` and bound it with `spring.lifecycle.timeout-per-shutdown-phase`.
3. The process exits before Kubernetes' `terminationGracePeriodSeconds` (default 30 s) expires.

See [[c14-signals-graceful-stop]] for the signal handling.

## CPU, Memory, Queue & Pool Saturation {#c16-saturation-signals}

**Saturation** measures how close a resource is to its limit, and in particular whether work is *waiting* for it. Utilisation says how busy a resource is; saturation says whether demand exceeds it. A thread pool at 100% utilisation with an empty queue is fully used; the same pool with 500 tasks queued is saturated, and each of those tasks is accumulating latency. The USE method ([[c16-use-red-golden]]) asks for utilisation, saturation and errors for every resource.

Saturation signals matter because they lead the other golden signals. A queue that has been growing for ten minutes will soon show up as latency, then as timeouts and errors. Watching saturation lets you act — scale out, shed load — before users notice. And when latency does rise, saturation metrics tell you *which* resource is the bottleneck ([[c16-throughput]]).

### CPU

**Utilisation:** process and system CPU usage (`process_cpu_usage`, `system_cpu_usage` in Micrometer, both 0–1). **Saturation:** the system load average relative to core count, and, in containers, **CPU throttling**. A container with a CPU limit in Kubernetes gets a fixed quota per scheduling period; once it uses the quota it is paused until the next period. Average CPU can read 60% while the container is throttled for a part of every second, adding latency. Watch `container_cpu_cfs_throttled_periods_total` relative to `container_cpu_cfs_periods_total` from cAdvisor.

Remember that the JVM's own threads compete for the same CPU: JIT compilation at startup and garbage collection both consume it.

### Memory and the JVM heap

For a JVM, total memory used is not a useful health signal on its own, because the garbage collector lets the heap fill up before collecting. The meaningful signals are:

- **Heap used after GC** — how much live data survives a collection. If it creeps up over hours, there is a leak or growing cache.
- **GC time fraction** — the share of time spent in GC pauses (`rate(jvm_gc_pause_seconds_sum[5m])`). A JVM near its heap limit collects more and more often, and throughput falls long before an `OutOfMemoryError`. See [[c2-garbage-collection]] and [[c16-jvm-runtime-signals]].
- **Container memory vs limit** — heap plus metaspace, thread stacks and direct buffers. If this reaches the container limit, the kernel kills the process (`OOMKilled`) with no Java exception at all.

### Thread pools and queues

A thread pool's saturation is visible in two numbers: **active threads** against the maximum, and **queue size**. The program below submits 12 tasks to a pool of 4 threads with a queue of 6, while every task waits on a slow dependency:

```java title="PoolSaturation.java"
import java.util.concurrent.*;

public class PoolSaturation {
    public static void main(String[] args) throws Exception {
        CountDownLatch slowDependency = new CountDownLatch(1);
        ThreadPoolExecutor pool = new ThreadPoolExecutor(
                4, 4, 0, TimeUnit.SECONDS, new ArrayBlockingQueue<>(6));
        int rejected = 0;
        for (int i = 1; i <= 12; i++) {
            try {
                pool.execute(() -> {
                    try { slowDependency.await(); } catch (InterruptedException e) { }
                });
            } catch (RejectedExecutionException e) {
                rejected++;
            }
            System.out.printf("submitted %2d  active=%d  queued=%d  rejected=%d%n",
                    i, pool.getActiveCount(), pool.getQueue().size(), rejected);
        }
        slowDependency.countDown();
        pool.shutdown();
        pool.awaitTermination(5, TimeUnit.SECONDS);
        System.out.println("completed tasks = " + pool.getCompletedTaskCount());
    }
}
```

```output
submitted  1  active=1  queued=0  rejected=0
submitted  2  active=2  queued=0  rejected=0
submitted  3  active=3  queued=0  rejected=0
submitted  4  active=4  queued=0  rejected=0
submitted  5  active=4  queued=1  rejected=0
submitted  6  active=4  queued=2  rejected=0
submitted  7  active=4  queued=3  rejected=0
submitted  8  active=4  queued=4  rejected=0
submitted  9  active=4  queued=5  rejected=0
submitted 10  active=4  queued=6  rejected=0
submitted 11  active=4  queued=6  rejected=1
submitted 12  active=4  queued=6  rejected=2
completed tasks = 10
```

The three phases are the three stages of saturation. Tasks 1–4 start immediately: utilisation rises, no waiting. Tasks 5–10 queue: the pool is saturated, and each queued task's latency now includes the wait. Tasks 11 and 12 are rejected: the bounded queue is full, so the pool fails fast instead of piling up more work. `getActiveCount()` is documented as approximate; on a quiet machine this program prints the output above every time, but a thread that has not yet started its task could briefly show a lower active count.

In production, Micrometer's `ExecutorServiceMetrics` exposes `executor_active_threads`, `executor_pool_max_threads`, `executor_queued_tasks` and completed-task counters for executors you register, and Tomcat publishes `tomcat_threads_busy_threads` against `tomcat_threads_config_max_threads`. Alert on sustained queueing and on rejections, not on a single busy reading. With virtual threads ([[c3-virtual-threads]]) the thread pool stops being the limit, and saturation moves to whatever the threads wait for — usually connections.

### Connection pools

Database connection pools are the most common saturation point in Java backends. HikariCP publishes, through Micrometer:

| Metric | Meaning |
|---|---|
| `hikaricp_connections_active` | Connections in use |
| `hikaricp_connections_max` | Pool size |
| `hikaricp_connections_pending` | Threads waiting for a connection — the saturation signal |
| `hikaricp_connections_acquire_seconds` | Time spent waiting to get a connection |
| `hikaricp_connections_timeout_total` | Requests that gave up waiting (default after 30 s) |

Any sustained non-zero `pending` count means requests are queueing for the database. By Little's Law, the pool needs `queries per second × average hold time` connections; when a query slows down, the same traffic needs more connections, the pool saturates, and request threads back up behind it.

### Message queues

For asynchronous consumers, saturation is **backlog**: the number of messages waiting (SQS `ApproximateNumberOfMessagesVisible`) or **consumer lag** in Kafka (latest offset minus committed offset). A useful derived signal is **age of the oldest message**, which tells you directly how stale the work is. Backlog that grows steadily means consumers are below arrival rate; backlog that spikes and drains is normal burstiness.

## In real systems

A service's dashboard has a saturation row next to its RED panels: CPU with throttling, heap after GC and GC time, Tomcat busy threads, Hikari active and pending, and queue lag for its consumers. During an incident where p99 latency rises, the on-call engineer checks that row first. Hikari pending is at 40 while CPU sits at 30% — the database is the bottleneck, not the service — and a slow-query log confirms one query lost its index.

Alerting usually puts the page on symptoms (error rate, latency SLO burn) and uses saturation alerts as warnings or tickets, because saturation often resolves on its own and paging on it creates noise ([[c16-alert-noise]]). Health probe failures are tracked as metrics too: frequent readiness flapping or container restarts (`kube_pod_container_status_restarts_total`) are signs of a probe set too aggressively or a real instability.

## Trade-offs and alternatives

Probes give automatic, fast recovery from instance-level failures, but a misconfigured probe is one of the easiest ways to cause an outage: too-strict liveness kills healthy JVMs during GC pauses, dependency checks in liveness cause restart storms, and heavy checks load the database. External synthetic monitoring complements internal probes by checking the service the way a user reaches it. Load balancers such as AWS ALB run their own health checks ([[c15-lb-health-checks]]); align their path and thresholds with the readiness probe so the two do not disagree.

## Common mistakes

- **Checking the database in liveness.** A database blip restarts every pod. Keep liveness to the process's own state.
- **One endpoint for liveness and readiness.** Draining during shutdown then looks like a crash and triggers restarts.
- **No startup probe for a slow JVM.** The liveness probe kills it before it finishes starting, in a loop.
- **Readiness that never fails during shutdown.** In-flight and newly routed requests get `502`. Use graceful shutdown and a `preStop` delay.
- **Watching CPU only.** I/O-bound services saturate threads and connections at low CPU.
- **Unbounded queues.** Saturation becomes invisible latency until everything times out; bound them and count rejections.

## Interview perspective

**"Liveness vs readiness?"** Liveness failure restarts the container; readiness failure removes it from traffic without restarting. A strong answer explains the consequence: only put checks in liveness that a restart would fix.

**"The database is down. Which probe should fail?"** Not liveness, to avoid a restart storm. Readiness is debatable for shared dependencies — if all instances go unready, users get connection errors — so many teams prefer circuit breakers and degraded responses.

**"How would you know a service is close to its limit?"** Saturation metrics: queueing in thread pools, pending connections in Hikari, CPU throttling, GC time, consumer lag. They rise before latency and errors do.

**Follow-up: "Describe graceful shutdown on Kubernetes."** `SIGTERM` and endpoint removal happen together; a `preStop` sleep lets removal propagate, readiness reports refusing traffic, the server drains in-flight requests, and the process exits before the grace period ends.

## Practice

1. For each, choose liveness, readiness, both or neither: database reachable; local disk full; cache still warming; a deadlocked request-handling pool; a third-party email API down.
2. Change `PoolSaturation` to use a `SynchronousQueue` and predict the output before running it.
3. A service shows `hikaricp_connections_pending` averaging 15 with 10 connections in the pool. Using Little's Law, what two changes could fix it?
4. Write Kubernetes probe settings for an application that takes up to 3 minutes to start.
5. List the saturation panels you would add for a Kafka consumer service.

```quiz
Q: Why should a database check not be part of the liveness probe?
- [ ] Liveness probes cannot make network calls
- [x] A database outage would fail liveness on every pod and trigger restarts that cannot fix the database
- [ ] Database checks are too slow for readiness as well
- [ ] Spring Boot does not support database health indicators
> Liveness failure means "restart me". Restarting does not repair an external dependency, so every pod restarts repeatedly, losing warm state and adding load when the database recovers. Liveness should reflect only problems a restart fixes, such as a deadlock.
```

```quiz
Q: A thread pool shows 100% of threads busy and an empty queue. Another shows 100% busy and 300 queued tasks. Which statement is right?
- [ ] Both are equally saturated
- [x] Both are fully utilised, but only the second is saturated: work is waiting and accumulating latency
- [ ] Neither is a concern because rejections are zero
- [ ] The first is saturated because utilisation is 100%
> Utilisation measures how busy a resource is; saturation measures whether demand exceeds it, which shows as waiting. Queued tasks add their wait time to latency and will time out if the queue keeps growing, long before any rejections appear.
```

```quiz
Q: During a deploy, users see some 502 errors as old pods stop. What is the most likely fix?
- [ ] Make the liveness probe stricter
- [ ] Remove the readiness probe
- [x] Add a preStop delay and graceful shutdown so the pod stops receiving traffic and drains before exiting
- [ ] Increase the startup probe's failure threshold
> Endpoint removal propagates to load balancers asynchronously after SIGTERM. If the process exits immediately, requests still routed to it fail. A short preStop delay, readiness reporting refusing traffic, and graceful draining close that gap.
```

## Quick revision {#quick-revision}

- **Liveness** fail → restart; only for problems a restart fixes (deadlock). Never external dependencies.
- **Readiness** fail → removed from load balancing, no restart; warming up, shutting down, instance-specific problems.
- **Startup** probe → delays liveness/readiness for slow-starting JVMs.
- Liveness tolerates several failures (GC pauses); readiness reacts faster.
- Spring Boot: `/actuator/health/liveness` and `/readiness` groups, `HealthIndicator` beans, `show-details=never`, separate management port.
- Graceful shutdown: `preStop` sleep, readiness refusing traffic, `server.shutdown=graceful`, exit before grace period.
- **Saturation** = work waiting for a resource; it leads latency and errors.
- CPU: usage plus container throttling. JVM: heap after GC, GC time, container memory vs limit (`OOMKilled`).
- Thread pools: active vs max, queue size, rejections. Hikari: `pending`, acquire time, timeouts. Queues: backlog, lag, oldest message age.

## Key takeaways {#key-takeaways}

- Health probes let orchestrators restart broken instances and route around unready ones, and the action each probe triggers decides what it should check.
- Keep liveness narrow so a dependency outage cannot become a restart storm, and use startup probes for slow JVMs.
- Readiness and graceful shutdown together prevent errors during deploys.
- Saturation is about waiting, not busyness: queued tasks, pending connections, throttling and lag are the early warning before latency and errors rise.
- Watch every resource a request needs; an I/O-bound service usually saturates on threads or connections before CPU.
