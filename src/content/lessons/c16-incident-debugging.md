---
summary: Dashboards, logs, traces and profiles only help in an incident if you use them in a disciplined order. You will learn the symptom-signal-hypothesis-proof loop, how to put customer impact and mitigation before root cause, how to follow a problem across service boundaries, how to turn an incident's blind spots into telemetry fixes, and how to answer observability questions in interviews.
difficulty: advanced
minutes: 60
objectives:
  - Apply the symptom, signal, hypothesis, prove loop to a production problem and explain why each step exists
  - Triage an incident by customer impact first, choosing a mitigation before the root cause is known
  - Trace a latency or error problem across services using self time, dependency metrics and lock and pool signals
  - Classify the telemetry gaps an incident exposed and write action items that close them
  - Design and defend an observability baseline for a Java service in an interview
---

## Introduction

At 14:02 the checkout error rate alert fires. Twelve services are involved in a checkout, four teams are now in the incident channel, and every dashboard has at least one red line on it. Some of those red lines are the cause, most are consequences, and a few have been red for months. Knowing how metrics, logs and traces work ([[c16-observability-foundations]]) does not by itself tell you what to look at first, what to do while you are still unsure, or when you have actually found the cause.

An **incident debugging playbook** is a repeatable way of working through a production problem. It is not a list of commands for one failure; it is a method that works for failures nobody has seen before. This lesson teaches five parts of it:

- The **debug loop**: from the symptom a user feels, to a signal that measures it, to a hypothesis that explains it, to evidence that proves or kills the hypothesis.
- **Customer-impact-first triage**: deciding how bad it is and stopping the harm before understanding it.
- **Cross-service investigation**: finding which of many services is the source when they all look unhealthy.
- **Post-incident telemetry gaps**: turning "we could not see X" into concrete instrumentation work.
- An **observability interview checklist**: the baseline a production service should have, and how to talk about it.

The examples are Java services (Spring Boot 3, HikariCP, PostgreSQL 16), but the method applies to any stack.

## Before you start

- [[c16-metrics]], [[c16-structured-logging]] and [[c16-tracing]]: the three signals this lesson combines. You should know what a histogram, a structured log line and a span are.
- [[c16-correlation-ids]]: how one request's id reaches every service and log line. Cross-service investigation depends on it.
- [[c16-latency-percentiles]] and [[c16-error-rates]]: why p99 and per-route error ratios are the signals to start from.
- [[c16-alerting]]: symptom-based alerts and runbooks, which are how an incident starts.
- [[c16-profiling]]: CPU, wall-clock and heap profiles, the last step when the cause is inside one service.
- Helpful: [[c12-timeouts]], [[c12-retries]] and [[c4-connection-pooling]], because pools, timeouts and retries are behind a large share of real incidents.

## The intuition

Think of an emergency room doctor. A patient arrives with chest pain. The doctor does not start by ordering every test available and reading the results for patterns. First they check that the patient is breathing and stable, because a diagnosis is useless to a patient who does not survive the next ten minutes. Then they form a short list of likely causes given the symptoms, and order the test that best separates those causes. Each result either rules something out or narrows the list. They treat as soon as they are confident enough, and they write down what happened so the next doctor has a better starting point.

Incident debugging has the same shape. **Stabilise first** (customer impact and mitigation), then **narrow with targeted evidence** (the debug loop), then **record what was hard to see** (post-incident telemetry). The analogy stops working in one place: a patient has one body, while a distributed system's "symptoms" can appear in a service that is perfectly healthy, because it is waiting on a sick one. That is why cross-service investigation needs its own technique.

## Symptom → Signal → Hypothesis → Prove {#c16-debug-loop}

The **debug loop** is a method for finding the cause of a production problem in four steps: state the **symptom** (what is wrong, for whom, since when), find the **signal** that measures it precisely, form a **hypothesis** that would explain the signal, and **prove** or disprove it with evidence that would look different if the hypothesis were false. If the hypothesis dies, the evidence you gathered narrows the next one, and you go round again.

The loop exists because incidents attack your judgement. Under pressure, people fix on the first plausible story ("it must be the deploy"), scroll dashboards looking for anything red, or apply several fixes at once and never learn which one worked. The loop forces each step to produce something that can be checked.

```mermaid title="The debug loop"
flowchart LR
  S["Symptom: what users feel"] --> G["Signal: metric, trace or log that measures it"]
  G --> H["Hypothesis: a cause that predicts the signal"]
  H --> P{"Prove: does a discriminating test agree?"}
  P -->|"no, evidence narrows the search"| H
  P -->|"yes"| F["Fix or mitigate, then confirm the signal recovers"]
  F --> S
```

### Step 1: the symptom

A good symptom statement is specific about **what**, **who**, **since when** and **how much**: "Since 14:00, about 10 % of `POST /checkout` requests in both regions return 500; other routes are normal." A bad one is "checkout is broken" or, worse, a cause disguised as a symptom: "the database is slow". Starting from a cause skips the step that would have told you whether the cause is real.

The symptom should be expressed from the user's side, because that is the thing you must eventually make normal again. This is the same distinction as symptom-based versus cause-based alerting ([[c16-symptom-vs-cause]]): a CPU graph at 90 % is not a symptom until it hurts a request.

### Step 2: the signal

A **signal** is a measurement that moves with the symptom and can be sliced. For request problems it is almost always one of the RED metrics ([[c16-use-red-golden]]): rate, errors, duration, per route. You need it for three reasons. It confirms the symptom is real and not one angry customer. It gives you a start time, which you line up against deploys, config changes, traffic shifts and dependency incidents. And it can be broken down by dimension (route, version, region, instance, status code), which is often where the first hypothesis comes from.

```promql title="Starting signals for a checkout incident (not run)"
# Error ratio for checkout, per application version
sum by (version) (rate(http_server_requests_seconds_count{uri="/checkout", outcome="SERVER_ERROR"}[5m]))
/
sum by (version) (rate(http_server_requests_seconds_count{uri="/checkout"}[5m]))

# p99 latency for checkout from the server histogram
histogram_quantile(0.99,
  sum by (le) (rate(http_server_requests_seconds_bucket{uri="/checkout"}[5m])))
```

These queries assume Spring Boot Actuator's Micrometer metrics exported to Prometheus with percentile histograms enabled and a `version` common tag added by the application; they were not run here. The timing matters more than the exact query: note the minute the signal moved, because "what changed at 14:00" is the most productive question in incident response.

### Step 3: the hypothesis

A **hypothesis** is a specific cause that, if true, would produce exactly the signal you see. "Something with the database" is not a hypothesis. "The `inventory` service's connection pool is exhausted because a query became slower, so checkout requests wait for a connection and time out" is one, because it makes predictions you can check: pool pending count is high, connection-acquire time is high, query duration went up, and the errors are timeouts, not SQL errors.

Good hypotheses come from three places: **what changed** (deploys, flags, config, traffic, a dependency), **which slice is affected** (one version, one region, one route, one customer), and **known failure modes** (pool exhaustion, retry storms, GC pauses, lock contention, a full disk, certificate expiry, DNS). Write the hypotheses down in the incident channel. It stops two people silently testing the same one, and it leaves a record for the review.

### Step 4: prove it

To **prove** a hypothesis, find evidence that would look *different* if it were false. This is the step most often skipped. "The deploy happened at 13:58 and errors started at 14:00" is consistent with the deploy being the cause, but it is also consistent with a traffic spike at 14:00 that the deploy did not cause. A **discriminating test** separates the two: are errors confined to instances running the new version? If the old version's instances are equally broken, the deploy hypothesis is dead, however good the timing looked.

Useful discriminating evidence includes slicing by version or instance, comparing a slow trace with a normal trace of the same route, a thread dump showing where threads are blocked ([[c2-thread-dumps]]), a differential profile, a database view of what queries are waiting on, and, when it is safe, an **intervention**: roll back one canary, turn off one flag, and see whether the signal moves on that slice only. An intervention that changes one thing on part of the traffic is the strongest proof you can get in production.

### A worked example: proving pool exhaustion

Suppose `inventory` serves 200 requests per second, each needing one database connection from a pool of 10. A query normally takes 40 ms. At 14:00 the p99 of `POST /reserve` jumps from about 60 ms to several seconds and errors start. CPU on `inventory` is low. The hypothesis: the query got slower, so the pool ran out of capacity, and requests now queue for a connection.

**Little's Law** gives the prediction before any data is pulled: the average number of requests in a system equals arrival rate times time spent inside, `L = λ × W`. Connections in use are `200/s × 0.040 s = 8`, which fits in 10. If the query takes 60 ms, the pool would need `200 × 0.060 = 12` connections. Put the other way, 10 connections can serve at most `10 / 0.060 s ≈ 167` queries per second, less than the 200 arriving, so a queue must grow for as long as the load lasts. The program below models exactly that, without threads, so it is deterministic.

```java title="PoolHypothesis.java"
import java.util.PriorityQueue;

// Discrete-event model of a fixed-size connection pool. Requests arrive at a
// steady rate; each holds a connection for `queryMs`. We measure how long requests
// wait for a connection, which is the latency the caller sees on top of the query.
public class PoolHypothesis {
    static void run(String label, int poolSize, int arrivalGapMs, int queryMs, int requests) {
        // Each entry is the time at which one connection becomes free again.
        PriorityQueue<Integer> freeAt = new PriorityQueue<>();
        for (int i = 0; i < poolSize; i++) freeAt.add(0);

        long totalWait = 0;
        int maxWait = 0;
        int lastWait = 0;
        for (int r = 0; r < requests; r++) {
            int arrival = r * arrivalGapMs;
            int connFree = freeAt.poll();             // earliest free connection
            int start = Math.max(arrival, connFree);  // wait if none is free yet
            int wait = start - arrival;
            totalWait += wait;
            maxWait = Math.max(maxWait, wait);
            lastWait = wait;
            freeAt.add(start + queryMs);
        }
        int rps = 1000 / arrivalGapMs;
        double capacity = poolSize * 1000.0 / queryMs;
        System.out.printf("%-9s load=%d rps capacity=%.0f rps avgWait=%d ms maxWait=%d ms lastWait=%d ms%n",
                label, rps, capacity, totalWait / requests, maxWait, lastWait);
    }

    public static void main(String[] args) {
        int pool = 10, gapMs = 5, requests = 2_000;  // 200 rps for 10 seconds
        run("before", pool, gapMs, 40, requests);    // DB query 40 ms
        run("incident", pool, gapMs, 60, requests);  // DB query 60 ms
        run("bigger", 16, gapMs, 60, requests);      // pool raised to 16
    }
}
```

```output
before    load=200 rps capacity=250 rps avgWait=0 ms maxWait=0 ms lastWait=0 ms
incident  load=200 rps capacity=167 rps avgWait=995 ms maxWait=1990 ms lastWait=1990 ms
bigger    load=200 rps capacity=267 rps avgWait=0 ms maxWait=0 ms lastWait=0 ms
```

The priority queue holds, for each connection, the time it becomes free. Each request takes the earliest free connection and starts either on arrival or when that connection frees up, whichever is later; the difference is its wait. Before the incident, capacity (250 per second) exceeds load (200), so nobody waits. With a 60 ms query, capacity drops to 167 per second, about 33 requests per second cannot be served, and after 10 seconds roughly 333 are queued, so the last request waits about 2 seconds. The wait keeps growing as long as the overload lasts; in a real service it stops growing only because requests hit the pool's acquire timeout (HikariCP's `connectionTimeout`, 30 seconds by default) or the caller's timeout and fail.

Two lessons come out of this. First, a 50 % slowdown in a query caused a latency increase of thousands of percent, because a system near capacity is non-linear. This is why "the database is only a little slower" is often the cause of a large outage. Second, the model makes **predictions you can check against real signals**: HikariCP's `hikaricp_connections_pending` should be high and `hikaricp_connections_acquire_seconds` should dominate request time, while `hikaricp_connections_active` sits at the maximum. If pending is zero, the hypothesis is dead and you move on.

The third line shows a fix that works in the model: a pool of 16 restores spare capacity. Be careful with it in reality. The model assumes the database runs 16 queries as fast as 10. If the query slowed down because of lock contention or a saturated database, more connections add more contention and the query gets slower still. Proving the hypothesis about the pool does not prove what slowed the query; that is the next turn of the loop.

> [!TIP]
> Before pulling data, say what you expect to see if the hypothesis is true *and* what you would see if it is false. If both outcomes look the same, the check cannot prove anything, so pick a different one.

### Stopping the loop

The loop ends when a hypothesis is proven *and* the fix or mitigation makes the original signal recover. "We restarted it and it's fine now" without understanding is a mitigation, not a conclusion: write it down as an open question. Also notice when the loop is not converging. If three hypotheses have died and the impact continues, that is a signal to escalate, bring in the owners of other services, or choose a broader mitigation, which is the subject of the next section.

## Customer-Impact-First Triage {#c16-customer-impact-first}

**Customer-impact-first triage** means that in the first minutes of an incident you answer "who is hurt, how badly, and how do we stop it" before "why is it happening". It sets the severity, the people involved and the communication, and it often leads to a mitigation that ends the impact long before anyone understands the root cause.

### Why impact comes before cause

Root-cause analysis can take hours. Rolling back a deploy, turning off a feature flag or draining a bad region can take minutes. Every minute spent on diagnosis while a mitigation was available is a minute of failed checkouts that did not need to happen. Google's SRE book puts the priority as stopping the bleeding and restoring service before hunting for the cause, and it is standard in incident management practice.

There is a second reason. The impact assessment decides how much disruption is justified. A 0.1 % error rate on an internal report does not justify paging four teams and freezing deploys; a 10 % checkout failure does. Without an impact number, severity is decided by whoever shouts loudest.

### The questions to answer first

1. **Is it real and ongoing?** Confirm with a user-side signal (error ratio, latency, synthetic checks, support tickets), not only an internal alert.
2. **How many users or requests, and which ones?** A percentage of requests, a count of affected users or tenants, and which journeys: checkout matters more than avatar uploads.
3. **Since when, and is it getting worse?** The start time points at changes; the trend decides urgency.
4. **What slice is broken?** One version, region, route, client type or tenant. A concentrated slice is both the best clue and often the mitigation (route around it).
5. **What can we stop doing?** The most recent change in that slice is the first candidate to undo.

The slice question deserves a worked example, because it turns a vague "10 % of requests fail" into an actionable statement.

```js title="triage.js"
// Customer-impact triage: who is affected, and which slice of traffic is broken?
// Each record is one request from the last 15 minutes (normally a metrics query).
const regions = ['eu-west', 'us-east'];
const versions = ['v41', 'v42'];
const routes = ['GET /orders', 'POST /checkout'];

const requests = [];
let id = 0;
for (let i = 0; i < 4000; i++) {
  const region = regions[i % 2];
  const version = versions[Math.floor(i / 2) % 2];
  const route = routes[Math.floor(i / 4) % 2];
  const userId = `u${i % 900}`;
  // The fault: v42 fails 40% of checkouts, in both regions.
  const failed = version === 'v42' && route === 'POST /checkout' && i % 5 < 2;
  requests.push({ id: id++, region, version, route, userId, failed });
}

const failed = requests.filter((r) => r.failed);
const users = new Set(failed.map((r) => r.userId));
console.log(`failed ${failed.length}/${requests.length} requests ` +
  `(${((failed.length / requests.length) * 100).toFixed(1)}%), ${users.size} users affected`);

// Failure ratio for each value of each dimension. The dimension whose values
// differ most is the one that separates broken traffic from healthy traffic.
for (const dim of ['region', 'version', 'route']) {
  const byValue = {};
  for (const r of requests) {
    byValue[r[dim]] ??= { total: 0, failed: 0 };
    byValue[r[dim]].total++;
    if (r.failed) byValue[r[dim]].failed++;
  }
  const parts = Object.entries(byValue).map(
    ([v, c]) => `${v}=${((c.failed / c.total) * 100).toFixed(1)}%`);
  console.log(dim.padEnd(8), parts.join('  '));
}

// Two dimensions light up, so look at their intersection.
const slice = requests.filter((r) => r.version === 'v42' && r.route === 'POST /checkout');
const sliceFailed = slice.filter((r) => r.failed).length;
console.log(`v42 + POST /checkout: ${((sliceFailed / slice.length) * 100).toFixed(1)}% ` +
  `of ${slice.length} requests`);
```

```output
failed 400/4000 requests (10.0%), 180 users affected
region   eu-west=10.0%  us-east=10.0%
version  v41=0.0%  v42=20.0%
route    GET /orders=0.0%  POST /checkout=20.0%
v42 + POST /checkout: 40.0% of 1000 requests
```

The generated traffic is evenly split across two regions, two versions and two routes, and only `v42` checkouts fail. The first line is the impact statement: 10 % of requests and 180 distinct users. Counting users separately matters, because 400 failures could be 400 people or one retrying client. The per-dimension breakdown then shows that region does not discriminate (both 10 %) while version and route both do. Neither alone tells the whole story: "v42 is broken" would suggest all its routes fail, and "checkout is broken" would suggest all versions do. Intersecting them shows the real slice: 40 % of checkouts on `v42`, zero elsewhere. The mitigation follows directly: roll back `v42` or shift traffic to `v41`, and the impact stops even though nobody yet knows which line of `v42` is wrong. In production the same breakdown is a `sum by (version, uri)` query or a group-by in the trace or log tool.

### Choosing a mitigation

| Mitigation | Use when | Watch out for |
|---|---|---|
| Roll back the deploy | Impact started with a release and is confined to the new version | Database migrations that the old version cannot read; roll back only if the schema change was backward compatible |
| Disable a feature flag | The failing path sits behind a flag ([[c10-feature-flags]]) | Flags that other features depend on |
| Shift traffic away from a region, zone or instance | Impact is confined to one location | The remaining capacity must absorb the extra load |
| Scale out | Saturation (CPU, pool, queue) under a real traffic increase | Does nothing if the bottleneck is a shared database; more instances can add more load to it |
| Shed load or rate-limit | Overload threatens everything ([[c12-load-shedding]]) | Choose what to drop; protect the most valuable traffic |
| Fail over a dependency | A database primary or a provider is down | Replication lag and split-brain risk |

Mitigations should be **reversible and small first**. Restarting everything at once destroys evidence (heap state, thread dumps, in-memory queues) and can cause a thundering herd as all instances reconnect together. If a restart is the only option, capture a thread dump and a heap or JFR snapshot from one bad instance first, if it can be done in a minute or two.

### Roles and communication

For anything beyond a small incident, separate the jobs. An **incident commander** owns decisions and priorities and does not debug. One or more **investigators** run the debug loop. A **communications lead** updates status pages, support and stakeholders on a fixed rhythm ([[c14-incident-comms]]). Without this split, the most senior engineer ends up debugging, deciding and answering "any update?" messages at once, and does all three badly.

> [!IMPORTANT]
> Severity is set by customer impact, not by how interesting or how technically deep the cause is. A trivial config typo that blocks all payments is a top-severity incident; a fascinating JIT bug that slows one batch job by 5 % is not an incident at all.

## Cross-Service Investigation {#c16-cross-service-investigation}

**Cross-service investigation** is the work of finding which service, dependency or shared resource is the source of a problem when a request passes through many services, and most of them show symptoms. In a call chain, a slow or failing service makes every service upstream of it slow or failing too, so the service that alerted first is usually not the one at fault.

### Why everything turns red at once

Consider `gateway → checkout → inventory → PostgreSQL`. If PostgreSQL holds a lock for a second, `inventory` requests take a second. `checkout` waits for `inventory`, so its latency rises and its threads fill up. The gateway's p99 rises. If `checkout` retries timed-out calls, `inventory` gets even more load ([[c12-retry-amplification]]). Within a minute, four services have red latency panels and, if thread pools fill, red error panels too. Their dashboards look alike, and only one of them is the source.

The rule that cuts through this: **a service that is waiting is a victim; the service where the time is actually spent is the suspect.** The tools below all measure the same thing from different angles: where time is spent, not where it is observed.

### Self time in traces

A span's **duration** includes the time spent waiting on its children. Its **self time** is its duration minus the time its children cover. A gateway span of 1,450 ms with a 1,430 ms child has 20 ms of self time; it did almost nothing except wait. Comparing self time per service between a slow trace and a normal trace of the same route shows which service changed.

```java title="SelfTime.java"
import java.util.*;

// Given the spans of a trace, compute each span's self time (its duration minus the
// time covered by its children) and total it per service. Self time says where the
// time was spent; total duration only says who was waiting.
public class SelfTime {
    record Span(String id, String parent, String service, String name, int start, int end) {
        int duration() { return end - start; }
    }

    static Map<String, Integer> selfTimeByService(List<Span> spans) {
        Map<String, List<Span>> children = new HashMap<>();
        for (Span s : spans) {
            if (s.parent() != null) {
                children.computeIfAbsent(s.parent(), k -> new ArrayList<>()).add(s);
            }
        }
        Map<String, Integer> result = new LinkedHashMap<>();
        for (Span s : spans) {
            // Union of child intervals, so parallel children are not double-counted.
            List<Span> kids = new ArrayList<>(children.getOrDefault(s.id(), List.of()));
            kids.sort(Comparator.comparingInt(Span::start));
            int covered = 0, curStart = -1, curEnd = -1;
            for (Span k : kids) {
                if (k.start() > curEnd) {
                    covered += curEnd - curStart;
                    curStart = k.start();
                    curEnd = k.end();
                } else {
                    curEnd = Math.max(curEnd, k.end());
                }
            }
            covered += curEnd - curStart;
            result.merge(s.service(), s.duration() - covered, Integer::sum);
        }
        return result;
    }

    public static void main(String[] args) {
        List<Span> slow = List.of(
            new Span("a", null, "gateway",  "POST /checkout",        0, 1450),
            new Span("b", "a",  "checkout", "placeOrder",           10, 1440),
            new Span("c", "b",  "pricing",  "GET /price",           20,  90),
            new Span("d", "b",  "inventory","POST /reserve",        95, 1405),
            new Span("e", "d",  "inventory","SELECT stock FOR UPDATE", 100, 1390),
            new Span("f", "b",  "payments", "POST /authorize",      95,  400));
        List<Span> normal = List.of(
            new Span("a", null, "gateway",  "POST /checkout",        0,  420),
            new Span("b", "a",  "checkout", "placeOrder",           10,  410),
            new Span("c", "b",  "pricing",  "GET /price",           20,   90),
            new Span("d", "b",  "inventory","POST /reserve",        95,  160),
            new Span("e", "d",  "inventory","SELECT stock FOR UPDATE", 100, 150),
            new Span("f", "b",  "payments", "POST /authorize",      95,  400));

        System.out.println("slow trace   " + selfTimeByService(slow));
        System.out.println("normal trace " + selfTimeByService(normal));
    }
}
```

```output
slow trace   {gateway=20, checkout=50, pricing=70, inventory=1310, payments=305}
normal trace {gateway=20, checkout=25, pricing=70, inventory=65, payments=305}
```

Each span records its parent, as real spans do through the trace context ([[c16-spans-traces]]). For every span, the program sorts its children by start time and merges overlapping intervals, because `checkout` calls `inventory` and `payments` in parallel (both start at 95 ms); adding their durations would count the overlap twice and give a negative self time. Self time is then totalled per service.

The slow trace's gateway took 1,450 ms, but its self time is the same 20 ms as in the normal trace: the gateway is a victim. `pricing` and `payments` are unchanged. `inventory` went from 65 ms to 1,310 ms, and almost all of it is inside the `SELECT stock FOR UPDATE` span. The investigation has moved from "checkout is slow" to "inventory's locking query is slow" in one comparison. `checkout`'s self time doubled from 25 to 50 ms, which in a real trace might be serialisation, a retry gap or thread scheduling; it is too small to matter here, which is itself a useful conclusion. Trace tools show this view as a critical-path or self-time breakdown; [[c16-trace-driven-debug]] covers reading them.

### When there is no trace: dependency metrics from both sides

Traces are often sampled, and the one slow request a customer reported may not have been kept ([[c16-trace-sampling]]). The same reasoning works with metrics if each service measures its **outgoing calls** (client-side latency and errors per dependency) as well as its incoming requests. Compare the two sides of each edge:

- If `checkout` sees `inventory` calls taking 1.3 s and `inventory`'s own server metrics also show 1.3 s, the time is inside `inventory`.
- If `checkout` sees 1.3 s but `inventory` reports 60 ms, the time is **between** them: network, a load balancer, a service mesh sidecar, DNS, connection establishment, or `checkout`'s own HTTP client pool queueing the request before it is sent ([[c4-httpclient-pooling]]).
- If `checkout`'s client calls fail with timeouts but `inventory` shows no errors, `inventory` may be finishing the work after the caller gave up, which is wasted load and a sign that timeouts are misaligned ([[c12-timeout-budget]]).

### Following time into shared resources

Often the trail ends at a shared resource rather than a service: a database, a cache, a queue, a thread pool. Each has its own signals for "where is time spent":

- **Database**: in PostgreSQL, `pg_stat_activity` shows each session's current query, `state` and `wait_event_type`; a value of `Lock` means it is waiting for a lock, and `pg_blocking_pids(pid)` returns which sessions block it. `pg_stat_statements` shows which statements' mean or total time grew. In the example, a long transaction holding the row lock on a popular product is the classic cause of slow `FOR UPDATE` queries ([[c7-deadlocks]]).
- **Connection pools**: pending threads and acquire time, as in the debug-loop example.
- **Thread pools and JVM**: a thread dump (`jcmd <pid> Thread.print`) showing most request threads `BLOCKED` on one monitor or `WAITING` in a pool's `getConnection`, and GC pause metrics ([[c16-jvm-runtime-signals]]).
- **Message queues**: consumer lag growing means consumers cannot keep up; see whether the producers sped up or the consumers slowed down.

```sql title="Who is blocking whom in PostgreSQL 16 (not run)"
SELECT pid, pg_blocking_pids(pid) AS blocked_by, wait_event_type, state,
       now() - xact_start AS xact_age, left(query, 60) AS query
FROM pg_stat_activity
WHERE wait_event_type = 'Lock' OR pid IN (
  SELECT unnest(pg_blocking_pids(pid)) FROM pg_stat_activity)
ORDER BY xact_age DESC;
```

The query lists sessions waiting on locks and the sessions blocking them, oldest transaction first. Typically the blocker is `idle in transaction`: an application opened a transaction, took a lock, and then went off to do something slow (an HTTP call inside `@Transactional`) before committing. It was not run here because no database is available; the functions and columns are PostgreSQL's.

```mermaid title="Cascading latency: where the time is spent versus where it is seen"
sequenceDiagram
  participant G as gateway
  participant C as checkout
  participant I as inventory
  participant DB as PostgreSQL
  G->>C: POST /checkout
  C->>I: POST /reserve
  I->>DB: SELECT ... FOR UPDATE
  Note over DB: waits 1.29 s for a row lock held by another transaction
  DB-->>I: row
  I-->>C: 200 after 1.31 s
  C-->>G: 200 after 1.43 s
  Note over G,C: both look slow, but their self time is unchanged
```

### Coordination across teams

Cross-service incidents are also people problems. Each team tends to prove its own service is fine and stop there. The incident commander should ask for the same artefact from every team, such as self time from a shared trace or both sides of each dependency edge, so the evidence can be compared. Shared conventions make this possible: one trace context propagated everywhere ([[c16-header-propagation]]), the same metric names and labels for HTTP clients and servers ([[c16-otel-semantic-conventions]]), and logs that carry trace ids ([[c16-log-metric-trace-join]]).

> [!WARNING]
> Deploy markers are the cheapest cross-service clue. If every service's dashboards show vertical lines for its own and its dependencies' deploys and config changes, "what changed at 14:00" takes seconds. Without them it takes a round of messages to every team.

## Post-Incident Telemetry Gaps {#c16-post-incident-telemetry}

A **post-incident telemetry gap** is something the responders needed to see during an incident and could not: a missing metric, a log that was sampled out, a trace that was not kept, a label that was not recorded, an alert that never fired. Finding and fixing these gaps is the part of the incident review ([[c12-postmortem-loop]]) that makes the *next* incident shorter, even if it has a completely different cause.

### Use the timeline to find gaps

The incident timeline is the best tool for finding gaps, because each long interval in it usually has a visibility problem behind it. Split the incident into phases and ask what slowed each one:

| Phase | Measures | Typical gap behind a long phase |
|---|---|---|
| Impact start → detection | Time to detect | No alert on the user-facing symptom; customers or support noticed first |
| Detection → localisation | Time to find the faulty component | No dependency metrics; traces missing or not linked from dashboards; no deploy markers |
| Localisation → diagnosis | Time to explain the cause | Missing labels (version, tenant), errors logged without context, no attempt-level metrics, logs sampled at the wrong level |
| Diagnosis → mitigation | Time to stop impact | No flag to disable the path, rollback slow or unsafe, runbook missing ([[c16-runbook-links]]) |
| Mitigation → confirmed recovery | Time to be sure | No signal that reflects the specific failure, so recovery was assumed |

A review that only produces "fix the bug" leaves all of these in place. One that says "we were blind for 40 minutes because `checkout` did not record attempt-level errors for its `inventory` client" produces work that pays off across many future incidents.

### A worked example: the retry gap

A common gap is that a client records only the final outcome of a call, after retries. During an incident, its dashboard shows a healthy error rate while the dependency is failing a large fraction of attempts and receiving extra load from the retries. The program below shows both views of the same traffic.

```java title="RetryGap.java"
import java.util.*;

// A client retries a flaky downstream up to 3 times. Before the incident it only
// recorded the final outcome of each call; afterwards it also records every attempt.
// The difference between the two views is the telemetry gap.
public class RetryGap {
    static int callNo = 0;

    // Deterministic stand-in for a downstream where 3 attempts in every 10 fail,
    // spread out so that a retry almost always lands on a success.
    static boolean attempt() {
        int slot = callNo++ % 10;
        return slot != 0 && slot != 4 && slot != 7;
    }

    public static void main(String[] args) {
        int calls = 1_000;
        int outcomeFailures = 0, attempts = 0, attemptFailures = 0;
        Map<Integer, Integer> attemptsPerCall = new TreeMap<>();

        for (int c = 0; c < calls; c++) {
            int tries = 0;
            boolean ok = false;
            while (!ok && tries < 3) {
                tries++;
                attempts++;
                ok = attempt();
                if (!ok) attemptFailures++;   // the new metric: one count per failed attempt
            }
            if (!ok) outcomeFailures++;      // the old metric: one count per failed call
            attemptsPerCall.merge(tries, 1, Integer::sum);
        }
        System.out.printf("outcome error rate: %.1f%%%n", 100.0 * outcomeFailures / calls);
        System.out.printf("attempt error rate: %.1f%% (%d of %d attempts)%n",
                100.0 * attemptFailures / attempts, attemptFailures, attempts);
        System.out.println("attempts per call: " + attemptsPerCall);
        System.out.printf("downstream load amplification: %.2fx%n", (double) attempts / calls);
    }
}
```

```output
outcome error rate: 0.0%
attempt error rate: 30.0% (429 of 1429 attempts)
attempts per call: {1=571, 2=429}
downstream load amplification: 1.43x
```

The downstream fails 3 attempts out of every 10, spaced so that each failure is followed by a success. Every call eventually succeeds, so the outcome metric, the only one the client had before, reports 0 % errors. The attempt metric shows the truth: 30 % of attempts fail, 429 calls needed a second attempt, and the downstream received 1.43 times the traffic the client thought it was sending. During the incident the `checkout` team saw a clean dashboard while `inventory` was failing and being pushed harder by the retries. The action item is concrete: record attempts and retries as separate metrics labelled by dependency and outcome, and alert on the retry ratio. Resilience libraries such as Resilience4j publish retry metrics (calls succeeded with and without retry, failed with and without retry) through Micrometer, so this is often a configuration change rather than new code.

### Writing good telemetry action items

A good action item names the **signal**, the **question it answers**, and **how it will be verified**: "Add `hikaricp_connections_pending` and acquire-time p99 to the inventory dashboard and an alert at pending > 0 for 5 minutes; verify in the next game day by throttling the test database." A poor one is "improve monitoring". Other common gaps and their fixes:

- **The trace was sampled out.** Head sampling at 1 % keeps 1 % of errors too. Tail sampling in the OpenTelemetry Collector can keep all error and slow traces ([[c16-trace-sampling]], [[c16-adaptive-sampling]]).
- **The error was logged without context.** `log.error("payment failed")` without the trace id, order id, dependency and exception. Fix with MDC context and structured fields ([[c16-mdc-context]]).
- **A label was missing.** Metrics without `version` cannot separate canary from baseline; without a bounded `tenant_tier` label, a single large tenant's problem is invisible. Add labels with bounded cardinality ([[c16-high-cardinality-labels]]).
- **The alert fired on a cause, not the symptom**, or did not fire at all. Add an SLO burn-rate alert on the user journey ([[c16-burn-rate-alerts]]).
- **No way to see what was in flight**: queue depths, pool usage and thread states were not exported.

Verify fixes. An alert that has never fired in a test might never fire at all. Replaying the incident in a staging game day, or injecting the fault with a chaos tool, is the way to check that the gap is closed. And be honest about cost: every new signal costs storage and attention ([[c16-telemetry-budgets]]), so add the signal that would have shortened the timeline, not every signal that could exist.

> [!NOTE]
> Reviews are blameless for the same reason the debug loop is evidence-driven: the goal is to change the system, including its telemetry, so the next person in the same position can see more. Blaming the engineer who missed a signal teaches people to hide what they missed, which hides the gaps.

## Observability Interview Checklist {#c16-observability-checklist}

The **observability interview checklist** is the baseline of telemetry and practices a production backend service should have, organised so you can both build it and explain it. Interviewers ask about it in several forms: "How would you know your service is healthy?", "Walk me through debugging a latency spike", "What would you add to this design to operate it?" A strong answer is structured, starts from users, and connects each signal to a decision it enables.

### The baseline for a Java service

| Area | What the service should have | Question it answers |
|---|---|---|
| User-facing SLIs and SLOs | Availability and latency SLIs per critical route, with SLOs ([[c12-slos]]) | Are users OK, and how much error budget is left? |
| RED metrics | Request rate, error ratio, latency histograms per route and status | Which route is unhealthy and since when? |
| Dependency metrics | Client-side latency, errors and retries per downstream | Is the problem mine or a dependency's? |
| Saturation (USE) | CPU, heap after GC, GC pauses, thread pools, connection pools, queue depths ([[c16-saturation-signals]]) | How close to a limit are we? |
| Structured logs | JSON logs with trace id, request id, user-safe context, no personal data ([[c16-pii-redaction]]) | What exactly happened to this request? |
| Distributed traces | W3C trace context propagated through HTTP and messaging; error and slow traces kept | Where in the call chain did time go? |
| Correlation | Exemplars or links from metrics to traces, trace ids in logs | How do I jump from a graph to an example request? |
| Profiling | Continuous or on-demand CPU, wall-clock and allocation profiles ([[c16-profiling]]) | Which code is responsible? |
| Change events | Deploy, config and flag markers on dashboards | What changed when it broke? |
| Alerting | Symptom-based SLO burn-rate alerts with runbook links, few and actionable ([[c16-pager-hygiene]]) | Who needs to wake up, and what do they do first? |
| Cost control | Bounded label cardinality, sampling, retention per signal ([[c16-cardinality-cost]]) | Can we afford this telemetry at ten times the traffic? |

### How to answer "walk me through a latency spike"

A good answer follows the structure of this lesson, out loud:

1. **Impact**: "First I check which routes and users are affected and how badly, on the SLO dashboard, and whether a recent deploy or flag lines up. If one version or region is the slice, I mitigate first by rolling back or shifting traffic."
2. **Signal**: "I look at p99 per route and the error ratio, and whether rate changed. More traffic and slower responses are different problems."
3. **Localise**: "I open a slow trace from an exemplar and compare self time per service with a normal one. If there is no trace, I compare client-side and server-side latency on each dependency edge."
4. **Hypothesise and prove inside the service**: "If CPU is high, a CPU profile. If CPU is low, the time is waiting: pool pending and acquire time, thread dump, wall-clock profile, database lock waits. I pick the check that would distinguish my top two hypotheses."
5. **Confirm and follow up**: "After the fix, I confirm p99 is back on the same signal, and in the review I list what we could not see."

Interviewers often follow up with variations, and each has a crisp answer:

- *"Average latency is fine but users complain."* Averages hide the tail; look at p99 and per-route or per-tenant breakdowns ([[c16-avg-lies]]).
- *"Errors are fine but users complain."* The errors may be absorbed by retries, returned as 200 with an error body, or happening on the client; check attempt metrics, response content checks and real user monitoring ([[c16-rum]]).
- *"Why not log everything at DEBUG?"* Cost and noise: volume grows with traffic, personal data risk grows, and search slows; use structured INFO logs, sampled DEBUG and traces instead ([[c16-log-volume-cost]]).
- *"Why not put `userId` in a metric label?"* Each value creates a time series, so cardinality explodes; put user ids in logs and traces, and keep metric labels bounded.
- *"What would you monitor for a new feature?"* Its user-facing success rate and latency, its dependencies, a flag to turn it off, and a dashboard panel and alert before launch, not after the first incident.

> [!INTERVIEW]
> When asked "how would you monitor this?", resist listing tools. Start with "what does a user need from this service", define one or two SLIs for that, then add the signals that explain those SLIs (RED, dependencies, saturation), then correlation (traces and logs) and finally cost control. Naming Prometheus or Grafana is fine, but the interviewer is listening for the reasoning that links each signal to a decision.

## A full incident, end to end

Here is the checkout incident from the introduction as a timeline, showing how the parts fit together.

| Time | What happened | Part of the playbook |
|---|---|---|
| 14:00 | `inventory` v42 deployed with a change that keeps a transaction open across an HTTP call to `pricing` | Change, not yet visible |
| 14:02 | Checkout SLO burn-rate alert fires; error ratio 10 %, p99 4 s | Detection by symptom |
| 14:05 | Incident commander assigned; impact: 10 % of checkouts, all regions; slices show only `POST /checkout` | Customer impact first |
| 14:09 | Slow vs normal trace: self time moved to `inventory`'s `SELECT ... FOR UPDATE` | Cross-service investigation |
| 14:12 | Hypothesis: row-lock contention from long transactions in v42; prediction: `pg_blocking_pids` shows v42 sessions `idle in transaction` | Debug loop: hypothesis with a prediction |
| 14:14 | Database view confirms; deploy marker for `inventory` v42 at 14:00 | Debug loop: proof |
| 14:16 | `inventory` rolled back to v41 | Mitigation |
| 14:21 | Lock waits gone, checkout p99 back to 400 ms, error ratio at baseline | Confirmed recovery on the original signal |
| Review | Gaps: `checkout` had no attempt-level metrics, so its dashboard looked healthy; no deploy markers for dependencies on the checkout board; no alert on database lock wait time | Post-incident telemetry gaps |

Notice the order. Mitigation was possible at 14:14 because a specific, proven hypothesis pointed at one deploy; if the proof had taken longer, the commander could have rolled back `inventory` at 14:09 on the self-time evidence alone, accepting a small risk of rolling back the wrong thing in exchange for ending the impact sooner. That trade is the commander's to make, and it is easier when the rollback is cheap.

## In real systems

Most organisations formalise this as an incident process: severity levels defined by customer impact, an on-call rotation with paging tied to SLO alerts, an incident channel created automatically with roles assigned, a status page, and a review template whose sections include a timeline, contributing factors and action items with owners. Tools vary (PagerDuty or Opsgenie for paging, incident bots in Slack, Grafana or vendor dashboards, trace back ends such as Jaeger, Tempo or commercial APM), but the method above is the same.

Mature teams also invest in making the playbook fast. Dashboards are organised top-down: an SLO overview, then per-service RED with deploy markers, then dependencies and saturation, with links from each panel to traces and runbooks ([[c16-dashboard-design]]). Service catalogues list owners and dependencies, so the incident commander knows whom to call. Game days and chaos experiments rehearse the playbook against injected faults, which is where many telemetry gaps are found before a real incident finds them.

## Trade-offs and alternatives

**Mitigate first versus understand first.** Rolling back immediately ends impact sooner but can destroy evidence and may not help if the release was not the cause. Capture a minimal set of evidence (a thread dump, a JFR snapshot, the slow trace ids) from one bad instance, then mitigate. If impact is small and contained, you can afford to investigate in place.

**Depth of telemetry versus cost.** Keeping every trace and every debug log makes investigations easier and bills larger. Tail sampling, per-signal retention and bounded labels keep the useful evidence (errors, slow requests) at a fraction of the cost.

**Structured method versus intuition.** Experienced engineers often jump straight to the right answer, and that is fine when it is quickly proven. The loop's value is that it stops wrong intuitions from wasting an hour, and lets the less experienced members of the team contribute evidence instead of guesses.

**Automated root-cause tools.** Some observability products correlate anomalies across services and suggest a cause. They are useful for generating hypotheses, but they still need proving, because correlation across many red signals is exactly the trap cross-service investigation is about.

## Common mistakes

- **Debugging before assessing impact.** An hour spent on a fascinating trace while a rollback would have ended the outage in five minutes. Answer who is hurt and how to stop it first.
- **Starting from a cause instead of a symptom.** "The database is slow" leads to tuning the database while the real problem is a client pool. State the symptom from the user's side, then find the signal.
- **Accepting a consistent story as proof.** Timing alone does not prove a deploy is guilty. Look for evidence that would differ if the hypothesis were false: slice by version, compare instances, intervene on part of the traffic.
- **Blaming the first service that alerted.** Upstream services show the symptoms of downstream problems. Compare self time and both sides of each dependency edge.
- **Changing several things at once.** Restart, scale out and change a timeout together, and you will not know which helped, or whether one made things worse. Change one thing, watch the signal, then decide.
- **Restarting everything immediately.** It destroys the state needed to diagnose and can cause a reconnect storm. Capture a dump from one instance, restart gradually.
- **Calling it resolved without checking the original signal.** Confirm that the user-facing metric that started the incident has recovered.
- **Review action items like "improve monitoring".** Name the signal, the question it answers and how you will verify it.

## Interview perspective

- *"Several services are alerting at once. How do you find the source?"* Explain that upstream services inherit downstream latency, then describe self-time comparison in traces, client versus server latency on each edge, deploy markers, and following time into shared resources such as databases and pools.
- *"A deploy went out and errors rose. Is it the deploy?"* Not necessarily. Check whether errors are confined to instances running the new version, compare to a concurrent baseline, and if cheap, roll back a portion of traffic and watch whether that slice recovers.
- *"What do you do in the first five minutes of an incident?"* Confirm impact on a user-side signal, size it (requests, users, journeys), find the slice, assign roles, and look for a reversible mitigation tied to the most recent change in that slice.
- *"What did you learn from an incident you handled?"* A strong answer names a telemetry gap the incident revealed and what was added, showing that the incident changed the system, not only the code.
- *"Latency rose but CPU is flat. What does that suggest?"* Waiting: pool or thread exhaustion, lock contention, slow dependencies, or GC. Check pending and acquire metrics, thread dumps, wall-clock profiles and database waits. Little's Law explains why a small slowdown near capacity causes a large queue.

## Practice

1. Re-run `PoolHypothesis` with a query time of 50 ms. Before running it, use Little's Law to predict whether a queue forms, then check. What is the largest query time a pool of 10 can absorb at 200 requests per second?
2. Add a second `inventory` call to the slow trace in `SelfTime` that overlaps the first one in time, and predict each service's self time before running it. What would go wrong if you removed the interval merging?
3. Change `triage.js` so the fault affects only `us-east` checkouts on both versions. Which dimensions now discriminate, and what mitigation follows?
4. Change `RetryGap` so the failures are consecutive (slots 0, 1 and 2). Predict the outcome error rate and amplification, then run it. What does this say about when retries hide failures and when they do not?
5. Write the telemetry action items for this review: an outage was reported by customers 25 minutes before any alert, responders could not tell whether the new version was involved because metrics had no version label, and the slow traces had all been dropped by 1 % head sampling.

```quiz
Q: Errors began two minutes after a deploy. Which check best proves or disproves that the deploy caused them?
- [ ] Confirm that the deploy timestamp is close to the start of the errors
- [x] Compare the error ratio on instances running the new version against instances still on the old version
- [ ] Check that CPU usage rose after the deploy
> Timing is consistent with the deploy being the cause, but also with any other change at that time, so it cannot discriminate. Slicing by version can: if old-version instances fail equally, the deploy hypothesis is dead. CPU rising says nothing about which change caused it.
```

```quiz
Q: The gateway, checkout and inventory services all show p99 latency above 1 s. A slow trace shows gateway self time 20 ms, checkout self time 50 ms and inventory self time 1,310 ms. What should you conclude?
- [ ] The gateway is the source, because it alerted first and is closest to users
- [ ] All three services have independent problems that started together
- [x] Inventory is the likely source; the other services are waiting on it
> Duration includes waiting on children, so upstream services inherit downstream latency. Self time shows where time was spent, and only inventory's changed substantially. The order of alerts reflects where the symptom was measured, not where the cause is.
```

```quiz
Q: A client's error-rate dashboard shows 0 % errors to a dependency, yet the dependency's team reports a 30 % failure rate and higher load. What is the most likely telemetry gap?
- [ ] The dependency is counting errors twice
- [x] The client records only final outcomes after retries, so failed attempts that were retried successfully are invisible
- [ ] The client's metrics are sampled at 1 %
> Retries convert failed attempts into successful calls, so an outcome-only metric shows no errors while the dependency sees every failed attempt plus the extra retry traffic. Metrics are counters, not sampled like traces, and double counting would not explain the client seeing zero.
```

```quiz
Q: In the first minutes of an incident, 40 % of checkouts on release v42 fail and v41 is healthy. The root cause is not known. What is the best next step?
- [ ] Keep investigating until the faulty code is identified, so the right fix can be shipped
- [x] Roll back to v41 or shift traffic to it, after capturing minimal evidence from one bad instance
- [ ] Restart all instances of both versions to clear any bad state
> Customer impact comes first, and a reversible mitigation that targets the broken slice ends the harm while diagnosis continues. Investigating first prolongs the outage. Restarting everything destroys evidence, does not change the faulty code, and touches healthy v41 instances for no reason.
```

## Quick revision {#quick-revision}

- **Debug loop**: symptom (what, who, since when, how much, from the user's side) → signal (RED per route, sliceable, with a start time) → hypothesis (a specific cause with predictions) → prove (evidence that would differ if it were false; slice by version, compare traces, intervene on part of traffic). Repeat until the original signal recovers.
- **Little's Law** `L = λ × W`: pool of 10 at 200 rps holds up to 50 ms per query; at 60 ms capacity is 167 rps and the queue grows without bound. Small slowdowns near capacity cause huge latency.
- **Customer impact first**: is it real, how many users and requests, since when, which slice, what can we stop doing. Mitigate with reversible, targeted actions (rollback, flag off, shift traffic, shed load); capture evidence from one instance before restarting.
- **Roles**: incident commander decides, investigators debug, communications lead updates stakeholders.
- **Cross-service**: waiting services are victims; find where time is *spent*. Self time = duration minus union of child intervals. Compare client-side and server-side latency per edge. Follow into databases (`pg_stat_activity`, `pg_blocking_pids`), pools, thread dumps, queue lag. Use deploy markers.
- **Telemetry gaps**: split the timeline into detect, localise, diagnose, mitigate, confirm; each long phase points at a gap. Examples: outcome-only retry metrics, sampled-out traces, missing labels, context-free error logs, cause-based alerts. Action items name the signal, the question and the verification.
- **Interview checklist**: SLOs, RED, dependency metrics, saturation, structured logs with trace ids, propagated traces, correlation, profiling, change markers, symptom alerts with runbooks, cardinality and cost control. Answer from users down, connecting each signal to a decision.

## Key takeaways {#key-takeaways}

- Incident debugging is a method, not a set of tools: state the symptom, measure it, hypothesise a specific cause and prove it with evidence that could have come out the other way.
- Customer impact and mitigation come before root cause; a reversible rollback aimed at the broken slice usually beats an hour of diagnosis.
- In a call chain the services that look slowest are often only waiting; self time and both sides of each dependency edge show where time is really spent.
- Systems near capacity respond non-linearly, so a modest slowdown in a database or dependency can produce an outage upstream.
- Every incident review should name the telemetry that was missing and add it, with a way to verify it works.
- In interviews, start from what users need, define SLIs, then explain which signals let you detect, localise and diagnose problems, and what they cost.
