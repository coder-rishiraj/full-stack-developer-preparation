---
summary: Load testing measures how a system behaves under realistic and extreme traffic — its throughput, latency percentiles, error rate and resource use — before real users find the limits. You will learn to design load, stress, spike and soak tests, turn SLOs into pass/fail thresholds, avoid the measurement traps that make results lie, gate releases on performance, and inject faults to test resilience.
difficulty: intermediate
minutes: 60
objectives:
  - Explain throughput, concurrency and latency percentiles and why averages hide user-visible problems
  - Compare k6, JMeter and Gatling and choose an open or closed workload model for a test
  - Design load, stress, spike, soak and breakpoint profiles and say which failure each one reveals
  - Turn a latency SLO into automated thresholds and a performance regression gate in CI
  - Inject faults such as latency and dropped connections in a test environment and judge the system's response
---

## Introduction

Unit and integration tests answer "does it work?" for one request. They say nothing about what happens when ten thousand requests arrive per second. That is where a large share of production incidents come from: a database connection pool that runs dry at 400 concurrent requests, garbage-collection pauses that only appear once the heap fills, a cache that works perfectly until it is cold after a deploy, a lock that is never contended in tests but serialises everything under load.

**Load testing** is the practice of generating synthetic traffic against a system, in a controlled environment, and measuring how it behaves: how many requests per second it completes (**throughput**), how long they take (**latency**, usually as percentiles), how many fail (**error rate**), and how close its resources come to their limits (**saturation**: CPU, memory, connection pools, queue depths). The goal is evidence. Capacity estimates on a whiteboard are guesses; a load test shows whether "10,000 requests per second with 99% of them under 200 ms" is actually true for this build on this infrastructure.

Engineers run load tests before launches and big marketing events, after architecture changes (new database, new framework version, moving to virtual threads), when tuning autoscaling, and — increasingly — continuously in CI to catch performance regressions the way unit tests catch functional ones. This lesson covers what to measure, how to generate load correctly, the main test profiles, how to automate pass/fail decisions, and how to combine load with injected faults.

## Before you start

- [[c12-latency-percentiles]] — what p50, p95 and p99 mean. This lesson builds on them heavily.
- [[c12-sli-slo-sla]] and [[c12-slos]] — service level indicators and objectives, which become the pass/fail criteria of a load test.
- [[c12-saturation-signals]] — the resource metrics you watch while the test runs.
- [[c13-testing-strategy]] — where performance tests sit relative to unit and integration tests.

## The intuition

Think of a load test as a fire drill for traffic. You do not wait for a real fire to discover that the stairwell door is locked; you rehearse with a controlled number of people and watch where they get stuck. A load generator plays the crowd — thousands of **virtual users** sending requests — while dashboards watch the building: response times, errors, CPU, database connections.

The most important picture to keep in mind is the **latency–throughput curve**. As you increase offered load, throughput rises in step and latency stays nearly flat, because the system has spare capacity. At some point a resource saturates — a pool, a CPU, a lock — and requests start to queue. From there, throughput stops growing while latency climbs steeply. That bend is called the **knee** of the curve. A load test is largely the work of finding the knee, making sure your expected peak sits comfortably to its left, and understanding which resource causes it.

## Measuring the right things

### Throughput, concurrency and latency

Three numbers describe load, and they are linked. **Throughput** is completed requests per second. **Concurrency** is how many requests are in progress at once. **Latency** is how long each takes. Little's Law ties them together for a stable system: concurrency = throughput × latency. At 1,000 requests per second with 50 ms average latency, about 50 requests are in flight at any moment. If latency grows to 500 ms at the same throughput, 500 are in flight — and if your thread or connection pool holds only 200, requests start queuing and latency grows further. This feedback loop is why systems tend to fail abruptly rather than gracefully once they pass the knee.

### Why percentiles, not averages

An average blends fast and slow requests into one number that describes no actual user. If 99 requests take 10 ms and one takes 2 seconds, the average is about 30 ms — which looks healthy while one user in a hundred waits two seconds. Percentiles describe the distribution: **p50** (the median) is the typical experience, **p95** and **p99** describe the slowest 5% and 1%. Because a single page often makes many backend calls, the "rare" slow tail is hit by a large fraction of page loads. That is why SLOs and load-test thresholds are written on high percentiles.

Two practical rules follow. First, **percentiles cannot be averaged**: the p99 of a whole test is not the mean of per-minute p99s, and the p99 across ten servers is not the mean of their p99s. Tools compute them from the full distribution (often with a histogram such as HdrHistogram). Second, a percentile needs enough samples: a p99 from 200 requests is decided by the two slowest requests and will swing wildly between runs.

### Coordinated omission

The most damaging measurement trap is **coordinated omission**: the load generator slows down when the system slows down, so it fails to send — and therefore fails to measure — the requests that would have suffered most. It happens with **closed-model** generators, where each virtual user sends a request, waits for the reply, and only then sends the next. If the server stalls for two seconds, each virtual user sends nothing during the stall. Only the requests already in flight record the stall; all the requests that real users would have sent during those two seconds are simply missing from the data.

The program below simulates exactly this. The intended load is one request every 10 ms for 10 seconds; the server answers in 10 ms except for a single 2-second stall at t = 5 s. A closed-loop client measures one slow request. An open-loop client keeps sending on schedule and measures latency from the time each request *should* have been sent.

```java title="LatencyDemo.java"
import java.util.*;

public class LatencyDemo {
    // Nearest-rank percentile over a sorted copy of the samples.
    static long percentile(long[] samples, double p) {
        long[] s = samples.clone();
        Arrays.sort(s);
        int rank = (int) Math.ceil(p / 100.0 * s.length);
        return s[Math.max(rank, 1) - 1];
    }

    static void report(String label, long[] ms) {
        double avg = Arrays.stream(ms).average().orElse(0);
        System.out.printf("%-22s n=%4d avg=%6.1f p50=%5d p95=%5d p99=%5d max=%5d%n",
            label, ms.length, avg, percentile(ms, 50), percentile(ms, 95),
            percentile(ms, 99), Arrays.stream(ms).max().orElse(0));
    }

    public static void main(String[] args) {
        // Scenario: one request every 10 ms is intended for 10 s (1,000 requests).
        // Every request takes 10 ms, except the server stalls for 2,000 ms at t = 5 s.
        int intervalMs = 10, durationMs = 10_000, stallAt = 5_000, stallMs = 2_000;

        // Closed loop: one client sends the next request only after the previous returns,
        // so during the stall it sends nothing, and only one request records the stall.
        List<Long> closed = new ArrayList<>();
        for (long t = 0; t < durationMs; ) {
            long latency = (t <= stallAt && stallAt < t + intervalMs) ? stallMs : intervalMs;
            closed.add(latency);
            t += latency;
        }

        // Open loop: requests are sent on schedule; those that arrive during the stall
        // wait until it ends, and latency is measured from the intended send time.
        List<Long> open = new ArrayList<>();
        for (long t = 0; t < durationMs; t += intervalMs) {
            long latency = (t >= stallAt && t < stallAt + stallMs)
                ? (stallAt + stallMs - t) + intervalMs : intervalMs;
            open.add(latency);
        }

        report("closed loop (omits)", closed.stream().mapToLong(Long::longValue).toArray());
        report("open loop (correct)", open.stream().mapToLong(Long::longValue).toArray());
    }
}
```

```output
closed loop (omits)    n= 801 avg=  12.5 p50=   10 p95=   10 p99=   10 max= 2000
open loop (correct)    n=1000 avg= 211.0 p50=   10 p95= 1510 p99= 1910 max= 2010
```

Read the two lines carefully. The closed-loop run sent only 801 requests instead of 1,000, and its p99 is 10 ms: by that report the system is excellent. The open-loop run shows what users actually experienced — 20% of the test window was a stall, so the p95 is 1.5 seconds and the p99 almost 2 seconds. Same server, same stall, and the reported p99 differs by a factor of 190. The simplification here (one stall, perfectly regular arrivals) exaggerates nothing about the mechanism: real closed-model tests with many virtual users hide stalls in the same way, proportionally to how many users were blocked.

The fix is to use an **open workload model** — requests arrive at a target rate regardless of how fast earlier ones complete, as real independent users do — whenever you are testing a public-facing service. Closed models are still the right fit when the real clients are themselves closed, such as a fixed pool of worker processes pulling jobs.

## k6 / JMeter / Gatling Overview {#c13-k6-jmeter-gatling}

Three open-source tools dominate HTTP load testing for JVM backends: **k6**, **Apache JMeter** and **Gatling**. All three let you describe a scenario (which requests, in what order, with what data), a load profile (how many users or requests per second, over what time), and success criteria; all three produce latency percentiles, throughput and error counts. They differ in how tests are written, how efficiently they generate load, and how well they fit into code review and CI.

### k6

**k6** (from Grafana Labs) is a single binary written in Go; tests are JavaScript files. Each virtual user runs the script's default function in a loop. Load profiles are described by **scenarios** and **executors**: `ramping-vus` and `constant-vus` are closed models (a number of users looping), while `constant-arrival-rate` and `ramping-arrival-rate` are open models (a number of iterations started per time unit, independent of response time). **Thresholds** turn metrics into pass/fail: if any threshold fails, `k6 run` exits with a non-zero code, which is what a CI pipeline needs.

```js title="checkout-load.js (run with: k6 run checkout-load.js)"
import http from 'k6/http';
import { check } from 'k6';

export const options = {
  scenarios: {
    checkout: {
      executor: 'ramping-arrival-rate', // open model: requests/s, not users
      startRate: 50,
      timeUnit: '1s',
      preAllocatedVUs: 200,
      maxVUs: 1000,
      stages: [
        { target: 500, duration: '2m' },  // ramp up
        { target: 500, duration: '10m' }, // hold at expected peak
        { target: 0, duration: '1m' },    // ramp down
      ],
    },
  },
  thresholds: {
    http_req_duration: ['p(95)<200', 'p(99)<400'],
    http_req_failed: ['rate<0.01'],
    dropped_iterations: ['count<100'], // generator could not keep up
  },
};

export default function () {
  const res = http.get('https://staging.shop.example/api/products?page=1');
  check(res, { 'status is 200': (r) => r.status === 200 });
}
```

This script cannot run in the page's JavaScript runner, because `k6/http` exists only inside the k6 binary. Its structure is the important part: the arrival-rate executor keeps sending 500 requests per second even if the service slows down, spinning up more virtual users (up to `maxVUs`) to do so. If even 1,000 users cannot sustain the rate, k6 records `dropped_iterations` — a signal that either the service or the generator has hit a limit, which is why the script sets a threshold on it. A `check` records a pass or fail but does not stop the test or fail the run on its own; thresholds do that.

### Apache JMeter

**JMeter** is the oldest of the three, a Java desktop application from the Apache Software Foundation. Tests are built in a GUI as a tree of elements — thread groups, samplers (HTTP requests), timers, assertions, listeners — and saved as `.jmx` XML files. For real runs you use the command-line mode (`jmeter -n -t plan.jmx -l results.jtl`), because the GUI itself consumes significant resources. JMeter's strengths are breadth (HTTP, JDBC, JMS, LDAP, many plugins) and a GUI that non-programmers can use. Its weaknesses are that XML test plans are hard to review in pull requests, and that its classic thread groups dedicate one Java thread per virtual user, which limits how much load one machine can generate. Its standard thread groups are closed-model; open-model behaviour needs timers configured for throughput or plugins.

### Gatling

**Gatling** is written in Scala and runs on the JVM. Tests are code, written in a DSL available in Scala, Java (since Gatling 3.7) and Kotlin, which makes them easy to review, refactor and keep beside the application. Its engine is asynchronous and non-blocking, so one machine can simulate many thousands of concurrent users without one thread each. Injection profiles are explicitly open (`injectOpen`, for example `rampUsersPerSec(10).to(200).during(...)`) or closed (`injectClosed`), and **assertions** such as `global().responseTime().percentile(99.0).lt(400)` fail the build. It produces a detailed HTML report after each run.

### Choosing

| | k6 | JMeter | Gatling |
|---|---|---|---|
| Test format | JavaScript code | GUI-built XML (`.jmx`) | Scala/Java/Kotlin DSL code |
| Engine | Go, goroutine per VU | Java, thread per VU (classic) | JVM, asynchronous |
| Open model | Arrival-rate executors | Via timers/plugins | `injectOpen` |
| CI pass/fail | Thresholds, exit code | Assertions + result parsing / plugins | Assertions, build failure |
| Sweet spot | CI-friendly API tests, teams comfortable with JS | Protocol breadth, GUI users, legacy plans | JVM teams wanting tests as code, high load per machine |

For a Spring Boot team, Gatling's Java DSL or k6 are the usual choices for new work; JMeter remains common where plans already exist or non-HTTP protocols are tested. The tool matters less than the design of the test: realistic scenarios, an appropriate workload model, enough data, and thresholds tied to SLOs.

Whatever the tool, check that the **load generator is not the bottleneck**. If its CPU is near 100%, or it runs out of sockets, it will under-deliver load and its own queuing will inflate measured latency. Watch generator metrics during the run, and distribute generation across several machines for high loads.

## Soak, Spike & Stress Profiles {#c13-soak-spike}

A **load profile** describes how traffic changes over the course of a test: how fast it ramps up, how high it goes, how long it holds. Different profiles answer different questions, because different bugs only appear under particular patterns. A single "throw a lot of traffic at it" run answers none of them well.

| Profile | Shape | Question it answers | Typical failures found |
|---|---|---|---|
| **Load** (baseline) | Ramp to expected peak, hold 10–30 min | Do we meet our SLOs at expected peak? | Slow queries, undersized pools, missing caches |
| **Stress** | Keep increasing beyond peak | Where is the breaking point, and how do we fail? | Cascading timeouts, crash instead of shedding load |
| **Breakpoint** | Slow, steady increase until an SLO breaks | What is our real capacity? | The resource that saturates first |
| **Spike** | Jump from normal to several times normal within seconds | Can we absorb sudden bursts? | Autoscaling too slow, cold caches, JIT warm-up, connection storms |
| **Soak** (endurance) | Moderate load for hours | Does behaviour drift over time? | Memory leaks, connection leaks, growing queues, log or disk fill-up |

### Load and stress

The **load test** is the baseline: ramp to the expected peak (for example the busiest hour of last year plus growth margin), hold long enough for caches, pools and the JIT compiler to settle, and compare percentiles and errors with the SLO. The ramp matters: jumping straight to peak measures a cold start, which is a spike test, not a load test.

A **stress test** keeps pushing past the peak. Its purpose is not to pass but to learn *how* the system fails. A good failure is graceful: latency rises, the service starts rejecting excess requests quickly with `429` or `503` (load shedding, see [[c12-load-shedding]]), and it recovers once load drops. A bad failure is a cliff: timeouts cascade through dependencies, thread pools fill with waiting requests, health checks fail, instances restart and the remaining ones are overloaded further. The breakpoint test is the measured version of the same idea, increasing load slowly enough that you can pin the exact throughput at which p99 crosses the SLO, and correlate it with the first saturated resource.

### Spike

A **spike test** models a flash sale, a push notification sent to every user, or traffic failing over from another region. Traffic jumps within seconds. Systems that handle the same load when ramped gently can fail under a spike because new instances take time to start (container scheduling, JVM start-up, JIT warm-up), caches are cold, and every client opens new connections at once. The test answers: how much burst do we absorb with current headroom, how quickly does autoscaling react, and do queues and back-pressure ([[c12-backpressure]]) protect the core while scaling catches up?

### Soak

A **soak test** runs a realistic, moderate load for hours — commonly 4 to 24 — and looks for trends rather than levels. Heap usage that grows after each full garbage collection suggests a memory leak. Database connections that slowly climb suggest a leak in error paths. Latency that drifts upward suggests growing data structures, fragmentation, or a table that grows without an index. Short tests cannot see these failures because they have not run long enough for the leak to matter.

### Making any profile realistic

A profile is only as good as the traffic it sends. Realistic tests mix endpoints in production-like proportions (90% reads, 10% writes, say), use a variety of ids instead of hitting the same cached product, include think time for closed models, and run against a dataset of production scale — an empty database produces different query plans and fits entirely in memory. Run against an environment with production-like topology and the same instance sizes; test results from a laptop say little about a cluster. And never point a load test at production without an explicit plan, limits and the owners' agreement; pipelines should block production hostnames.

> [!TIP] Watch the server, not just the client
> Client-side numbers tell you *that* latency rose; server-side metrics tell you *why*. During every run, watch CPU, heap and GC pauses, thread and connection pool usage, database slow-query logs, and queue lag, on the same timeline as the test.

## Latency SLOs in Load Tests {#c13-latency-slos-in-tests}

A **latency SLO** (Service Level Objective) is a target such as "99% of checkout requests complete in under 400 ms, measured over 30 days". Using SLOs in load tests means turning those targets into **automated pass/fail thresholds** on the test's results, so that a test does not end with someone eyeballing a graph and saying "looks fine". The SLO is the contract with users; the load test checks that a build can honour it at the expected traffic.

### From SLO to threshold

An SLO usually contains a percentile, a latency bound, a scope (which requests) and a time window. A load test adapts each part:

- **Percentile and bound** carry over directly: `p(99) < 400` for checkout.
- **Scope** should match. A single threshold over all endpoints lets a fast, frequently called endpoint hide a slow one. Tag requests by endpoint and set thresholds per tag (k6 supports thresholds on tagged sub-metrics, such as `'http_req_duration{name:checkout}': ['p(99)<400']`).
- **Error rate** belongs beside latency. A service that fails fast has excellent latency. Count non-2xx responses and timeouts, and set a threshold such as `rate < 0.1%` consistent with the availability SLO.
- **Window** cannot be 30 days in a test, so you test at the expected peak, where the SLO is most at risk, for long enough after warm-up to collect many samples.

It is sensible to set the test threshold somewhat tighter than the SLO, leaving headroom for differences between the test environment and production and for traffic above forecast. If the SLO is p99 < 400 ms, a gate at 300 ms in the test environment gives early warning.

### Measuring the right latency

Latency should be measured from the client's perspective, including the network and the time a request waits to be sent, using an open workload model to avoid coordinated omission (see the demonstration above). Exclude the warm-up period from the measurement window: JIT compilation, cache filling and connection establishment in the first minute are not representative of steady state (but they are exactly what a spike test should include). Finally, record the full distribution or a high-resolution histogram, not pre-aggregated averages, so that percentiles can be computed correctly across the whole run.

### Server-side SLIs during the test

The same **SLIs** (Service Level Indicators) that production dashboards use — server-side request duration histograms from Micrometer, for instance — should be recorded during the test. If client and server percentiles diverge sharply, the difference is in between: the network, a load balancer, connection set-up, or the generator itself. This cross-check is one of the fastest ways to tell a genuine regression from a test artefact.

> [!INTERVIEW] "The average is fine but users complain it is slow"
> Explain that averages hide the tail, ask for p95/p99 per endpoint, and look for tail causes: GC pauses, lock contention, connection-pool waits, slow queries for particular inputs, cold caches. Then mention reproducing it with an open-model load test and correlating with server metrics and traces.

## Performance Regression Gates {#c13-perf-regressions}

A **performance regression gate** is an automated check in the delivery pipeline that fails a build when performance gets measurably worse than a baseline — the same way a failing unit test blocks a functional regression. Without one, performance degrades in small, individually acceptable steps: an extra query here, a heavier serialiser there, until a launch-day load test reveals that p99 has doubled since last quarter and nobody knows which change did it.

### Two kinds of gate

**Absolute gates** compare results with fixed limits, typically derived from the SLO: "p99 of checkout under 300 ms at 500 requests per second, error rate under 0.1%". They are simple and directly meaningful, but they only fire once you are close to the limit.

**Relative gates** compare with a baseline from a previous run (the last release, or the main branch last night): "fail if p95 is more than 10% worse than baseline". They catch gradual drift long before the absolute limit is reached. Their difficulty is noise: two runs of the same build never produce identical numbers, so a tolerance that is too tight produces flaky failures, and one that is too loose catches nothing.

### Taming noise

Performance gates are only useful if their signal is stronger than their noise. Practical measures:

- Run on **dedicated, consistent hardware** with the same instance types and no noisy neighbours. Shared CI runners can easily vary by 20–30%.
- Use **fixed data and fixed versions** of dependencies, and reset state between runs.
- **Warm up** before measuring, and run long enough for stable percentiles.
- **Repeat** runs and compare distributions or medians of several runs rather than single numbers.
- Track **resource-normalised metrics** as well, such as CPU time per request or allocations per request, which are often more stable than latency.
- Keep a **history chart**, not just the gate. A trend line shows creeping regressions that never cross a single-run threshold.

### Where gates run

Full load tests are too slow and expensive for every pull request. A common arrangement is layered: micro-benchmarks for hot code paths (with JMH, the Java Microbenchmark Harness, which handles JIT warm-up and dead-code elimination that naive timing loops get wrong) on relevant pull requests; a short, smaller-scale load test on merges to main; and the full load and soak suite nightly or before releases (see [[c13-pr-vs-nightly]]). When a gate fails, the pipeline should report the comparison — which metric, how much worse, against which baseline — so the developer can act without rerunning everything.

> [!MISTAKE] Updating the baseline to make the gate pass
> If every failure is "fixed" by accepting the new numbers as the baseline, the gate measures nothing. Baseline changes should be deliberate and reviewed, with a reason (for example, a new feature that is expected to cost 5 ms).

## Fault Injection in Test Envs {#c13-chaos-in-test}

**Fault injection** means deliberately introducing failures — slow responses, dropped connections, errors, crashed instances, full disks — into a test environment to check that the system's resilience mechanisms actually work. Timeouts, retries with backoff, circuit breakers, fallbacks and bulkheads (see [[c12-timeouts]], [[c12-retries]], [[c12-circuit-breakers]]) are all code that only runs when something goes wrong. If nothing ever goes wrong in tests, that code is untested, and you discover its bugs during the incident it was written for.

It is the test-environment counterpart of production chaos engineering ([[c12-chaos-testing]]): same idea, smaller blast radius, and it can run automatically in CI.

### Levels of fault injection

| Level | Tool examples | Good for |
|---|---|---|
| Inside a unit/integration test | WireMock (`withFixedDelay`, `withFault(Fault.CONNECTION_RESET_BY_PEER)`), Mockito throwing exceptions | One client's timeout, retry and fallback logic |
| Network proxy between service and dependency | Toxiproxy (with the Testcontainers module) | Latency, bandwidth limits, connection cuts against real databases, Kafka, Redis |
| Application-level | Chaos Monkey for Spring Boot (codecentric) | Random latency or exceptions in Spring beans during a load test |
| Infrastructure | Killing containers/pods, network policies, cloud fault-injection services | Instance loss, zone failure, failover behaviour |

The most informative tests combine **faults with load**. A retry policy that looks fine for one request can triple traffic to a struggling dependency under load (retry amplification, [[c12-retry-amplification]]); a circuit breaker that opens correctly in a unit test may never see enough calls in its window to open at all. Running a steady load test and then injecting 2 seconds of latency into the payment dependency shows the real behaviour: do threads pile up, does the breaker open, do unrelated endpoints stay fast (bulkheads), and does everything recover when the fault is removed?

### Designing a fault experiment

Treat each experiment as a small scientific test:

1. **State the hypothesis.** "If the recommendations service responds in 3 s, product pages still return in under 300 ms with an empty recommendations section, and the breaker opens within 10 s."
2. **Establish steady state** under normal load, with SLIs recorded.
3. **Inject one fault** at a time, with a defined scope and duration.
4. **Observe** client SLIs and server metrics: latency per endpoint, errors, pool usage, breaker state.
5. **Remove the fault and check recovery**: the breaker closes, latency returns to baseline, no requests are stuck.
6. **Record** the result and turn confirmed behaviour into an automated regression test where possible.

The recovery step is easy to forget and frequently fails. Systems that degrade gracefully can still fail to recover: connection pools stuck with broken connections, a breaker that never half-opens, queues that take an hour to drain.

> [!WARNING] Keep the blast radius inside the test environment
> Fault injection tools change network and process behaviour. Make sure the experiment targets only test resources, has a duration limit and an abort switch, and that nobody else's tests share the environment without knowing.

## In real systems

A typical mature setup looks like this. Each service has a k6 or Gatling scenario in its repository, reviewed like any other code. A short load test runs on merge to main against a performance environment and enforces absolute SLO-based thresholds and a relative regression gate. Nightly, a longer load test and a fault-injection suite run (latency and connection resets on each critical dependency, under load). Before major launches, the team runs stress and spike tests to confirm headroom and autoscaling behaviour, and a soak test over a weekend. Results are stored with the build, so a regression can be bisected to a range of commits. Some teams also replay or mirror sampled production traffic into a test environment, which gives realistic request mixes that scripted scenarios miss.

## Trade-offs and alternatives

Load testing is expensive: realistic environments cost money, realistic data is hard to build and must be anonymised, and good tests take time to design and maintain. The results are also only as realistic as the scenario: a test cannot reveal a problem with traffic patterns it does not generate. Alternatives and complements include **production traffic shadowing** (copying real requests to a new version without returning its responses), **canary releases** watched against SLOs, and **capacity modelling** from production metrics. Analytical modelling alone is risky because the bottleneck is often something the model did not include. For a small internal tool with a handful of users, a full load-testing programme is overkill; a quick check that nothing is pathologically slow is enough.

## Common mistakes

- **Reporting averages.** Use percentiles per endpoint, and error rate beside latency.
- **Closed-model tests for public traffic.** They suffer from coordinated omission and under-report stalls. Use arrival-rate (open) models.
- **Unrealistic data.** An empty database or a single repeated id measures cache hits, not your system.
- **No warm-up, or no ramp.** Mixing cold-start effects into steady-state numbers, or calling a sudden jump a load test.
- **A saturated load generator.** Watch its CPU and dropped iterations; distribute it when needed.
- **Watching only the client.** Without server metrics you cannot find the bottleneck.
- **Fault tests without recovery checks**, or without load, which hides the behaviours that matter most.

## Interview perspective

**"How would you verify the service can handle 50,000 requests per second?"** Clarify the request mix and the SLO; build an open-model scenario with realistic data; run in a production-like environment with distributed generators; ramp, hold at target, and check p95/p99 and errors per endpoint against thresholds; watch saturation signals to find the first bottleneck; then run stress and spike tests for headroom and failure behaviour.

**"Load test vs stress test vs soak test?"** Load checks SLOs at expected peak; stress pushes beyond to find the breaking point and failure mode; soak runs for hours to find leaks and drift; spike checks sudden bursts and autoscaling.

**"p99 spikes but the average is fine. How do you investigate?"** Tail causes: GC pauses, lock and pool contention, slow queries for particular inputs, cold caches, noisy neighbours; use traces of slow requests and correlate with server metrics. A strong candidate also mentions checking the measurement itself — coordinated omission and too few samples.

**"How do you stop performance regressions?"** Thresholds from SLOs, relative gates against a baseline with controlled noise, history charts, JMH for hot paths, layered PR/main/nightly runs.

## Practice

1. Change `LatencyDemo` so the stall lasts 500 ms instead of 2,000 ms. Predict both lines of output before running it.
2. Write a k6 scenario for a service with 80% `GET /products/{id}` (random ids from a list of 10,000) and 20% `POST /cart`, using `constant-arrival-rate`, with per-endpoint thresholds.
3. Design a spike test for a ticket sale that opens at 10:00 and expect 20× normal traffic. What do you measure, and what would count as passing?
4. Pick one dependency of a service you know. Write a fault-injection hypothesis for it, the fault you would inject, and the metrics that would confirm or refute the hypothesis.

```quiz
Q: A closed-model load test reports p99 = 12 ms, but users report multi-second stalls. What is the most likely measurement problem?
- [ ] The test used too many virtual users
- [x] Coordinated omission: virtual users stopped sending during stalls, so the slow period was barely sampled
- [ ] p99 is too high a percentile to be reliable
- [ ] The test should report the average instead
> In a closed model each user waits for a response before sending the next request, so a stall pauses the load itself and almost no requests record it. An open (arrival-rate) model keeps sending at the intended rate and measures from the intended send time, revealing the stall.
```

```quiz
Q: Which test profile is best suited to finding a slow connection leak in an error path?
- [ ] Spike test
- [ ] Breakpoint test
- [x] Soak test
- [ ] A 5-minute load test at peak
> Leaks grow slowly and only cause failures after hours, so a soak test at moderate load, watching connection pool usage and heap over time, is the profile that exposes them. Short tests end before the leak matters.
```

```quiz
Q: Why should a load-test threshold include an error-rate limit next to a latency limit?
- [ ] Errors make the load generator slower
- [x] A service that fails requests quickly can show excellent latency while being broken
- [ ] Latency percentiles cannot be computed when there are errors
- [ ] SLOs never mention latency
> Fast `500` or `503` responses lower measured latency. Without an error-rate threshold, a regression that makes requests fail would look like a performance improvement.
```

```quiz
Q: A relative regression gate keeps failing randomly on unchanged code. What is the best first fix?
- [ ] Update the baseline after every failure
- [ ] Remove the gate
- [x] Reduce noise: dedicated hardware, warm-up, repeated runs and a tolerance based on measured run-to-run variation
- [ ] Compare averages instead of percentiles
> A gate is useful only if its signal exceeds its noise. Controlling the environment and comparing several runs gives a stable baseline; accepting every new result as the baseline makes the gate meaningless.
```

## Quick revision {#quick-revision}

- Measure **throughput, latency percentiles (p50/p95/p99), error rate and saturation**; never averages alone. Little's Law: concurrency = throughput × latency.
- Find the **knee**: where throughput stops rising and latency climbs; keep expected peak well to its left.
- **Coordinated omission**: closed-model generators stop sending during stalls and under-report them. Use **open (arrival-rate)** models for public traffic.
- Percentiles cannot be averaged; need many samples; exclude warm-up.
- **k6**: JS scripts, Go binary, executors (`ramping-vus` closed, `*-arrival-rate` open), thresholds → exit code. **JMeter**: Java GUI, `.jmx` XML, thread per VU, CLI mode for runs. **Gatling**: Scala/Java/Kotlin DSL, async engine, `injectOpen`/`injectClosed`, assertions.
- Profiles: **load** (SLO at peak), **stress/breakpoint** (limits and failure mode), **spike** (bursts, autoscaling, cold caches), **soak** (leaks, drift over hours).
- Realism: production-like topology, data volume, request mix, varied ids; generator not saturated; watch server metrics.
- **SLO → thresholds**: per-endpoint percentiles plus error rate, tighter than the SLO.
- **Regression gates**: absolute (SLO-based) and relative (baseline + tolerance); control noise; JMH for hot paths; PR/main/nightly layers.
- **Fault injection**: WireMock, Toxiproxy, Chaos Monkey for Spring Boot, killing instances; combine with load; hypothesis → inject → observe → recover.

## Key takeaways {#key-takeaways}

- Load testing replaces capacity guesses with evidence about throughput, tail latency, errors and saturation.
- Percentiles describe what users experience; averages and closed-model generators can make a broken system look healthy.
- Each profile finds a different failure: load for SLOs, stress for limits, spike for bursts, soak for leaks.
- SLOs become automated thresholds, and regression gates catch slow drift — but only when run-to-run noise is controlled.
- Resilience code only runs when something fails, so inject faults under load and check both degradation and recovery.
