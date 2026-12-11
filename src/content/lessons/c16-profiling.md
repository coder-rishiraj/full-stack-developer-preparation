---
summary: Metrics say a service got slower and traces say which request, but neither says which line of code is burning the CPU or allocating the garbage. You will learn how CPU and heap profiles answer that, why profiling continuously in production beats profiling on demand, which JVM runtime signals (GC, memory, threads) to watch, and how to catch performance regressions before they finish rolling out.
difficulty: advanced
minutes: 55
objectives:
  - Explain how sampling CPU, wall-clock and allocation profilers work and read a flame graph
  - Choose between an allocation profile and a heap dump for a memory problem
  - Explain how continuous profiling works and what it adds to metrics and traces
  - Interpret JVM GC, memory and thread-state signals and connect them to user-visible latency
  - Design release checks that catch latency and CPU regressions using canaries and profile comparison
---

## Introduction

Observability's first three signals narrow a problem down. Metrics show that `orders-api` p99 latency doubled after Tuesday's deploy ([[c16-metrics]]). Traces show that the time is inside `orders-api` itself, not a downstream call ([[c16-tracing]]). And then the trail stops, because a span covering 400 ms of Java code does not say which of the thousands of methods it ran was slow.

A **profile** answers that. It records where a program spends a resource (CPU time, wall-clock time, memory allocation, lock waiting) broken down by call stack. **Continuous profiling** runs a low-overhead profiler in production all the time, so the profile for Tuesday afternoon already exists when you need it. Alongside profiles, the JVM publishes **runtime signals** about garbage collection, memory and threads that explain latency no application metric can. This lesson covers all of them and finishes with the practical use: catching a performance regression while it is still on a canary.

## Before you start

- [[c2-garbage-collection]] and [[c2-gc-collectors]]: what a GC pause is and how G1 and ZGC differ. The runtime-signals section uses them.
- [[c2-profiling]], [[c2-jfr-jmc]] and [[c2-async-profiler]]: the JVM profiling tools in depth. This lesson focuses on using them as production telemetry.
- [[c2-thread-dumps]] and [[c2-heap-dumps]]: the on-demand diagnostics that profiles complement.
- [[c16-latency-percentiles]]: p99 and why tails matter.

## The intuition

Imagine finding out where a city's traffic jams are. You could install a sensor on every street corner and record every car's full route, which is accurate but expensive enough to slow traffic down itself. Or you could take an aerial photo every ten milliseconds and count the cars on each street. After a minute you have six thousand photos, and the streets with the most cars across those photos are where traffic spends its time.

A **sampling profiler** takes the photos: at a fixed interval it records the call stack of each running thread, and the stacks that appear most often are where time goes. The analogy holds in an important way: sampling is statistical, so rare short events may not appear in any photo, and more samples give a more accurate picture. Where it stops working is that a profiler can choose *which* resource to photograph: threads using CPU, all threads whether running or waiting, or the code that is allocating memory.

## CPU & Heap Profiles {#c16-cpu-heap-profiles}

A **CPU profile** shows which call stacks consumed CPU time. A **heap profile** shows memory: either which call stacks *allocated* memory (an allocation profile) or what is *occupying* the heap right now (a live-heap view, of which a heap dump is the extreme). Both are built by sampling, and both are read the same way, usually as a flame graph.

### How sampling profilers work

A sampling CPU profiler interrupts at a fixed rate (often around 100 times per second per CPU) and records the stack of the thread currently running there. Counting identical stacks gives a profile: if `JsonEncoder.writeString` appears at the top of 30 % of samples, about 30 % of CPU went there. The overhead is low and predictable, typically one to a few percent, because the cost depends on the sampling rate, not on how many methods run.

The alternative, **instrumentation**, adds timing code to every method entry and exit. It gives exact call counts but distorts what it measures: small, frequently called methods become far slower, and the JIT compiler can no longer inline them. That is why production profiling is nearly always sampling.

On the JVM, how stacks are captured matters. Older profilers asked the JVM for stacks through standard JVMTI APIs that only work at **safepoints**, points where the JVM can pause a thread, so they over-reported code near safepoints and missed tight loops. This is **safepoint bias**. **Java Flight Recorder (JFR)**, built into the JDK, and **async-profiler** both sample without waiting for a safepoint, which is why they are the standard tools. async-profiler also captures native and kernel frames, showing time in the JIT compiler, GC threads or system calls.

### CPU time versus wall-clock time

A **CPU profile** samples only threads that are running on a CPU. A **wall-clock profile** samples all threads, including those that are waiting: blocked on a lock, sleeping, waiting for a socket. The difference matters. A request that takes 400 ms but uses 20 ms of CPU spends most of its life waiting, and a CPU profile will hardly show it. A wall-clock profile filtered to the request-handling threads shows where those threads waited, such as `SocketInputStream.read` under the JDBC driver, or `ReentrantLock.lock` in a connection pool. Use CPU profiles when CPU usage is high and wall-clock profiles when latency is high but CPU is not. Lock profiles (JFR's `jdk.JavaMonitorEnter` events, async-profiler's `lock` mode) narrow waiting down to contention specifically.

### Reading a flame graph

A **flame graph** draws each sampled stack as a column of boxes, root at the bottom and the function that was executing at the top, and merges identical prefixes. Box width is proportional to the number of samples containing that frame. The x-axis is *not* time; frames are sorted alphabetically so identical stacks merge.

```mermaid title="Reading a flame graph (simplified, widths in % of samples)"
flowchart BT
  T["Thread.run 100%"] --> H["OrderController.create 92%"]
  H --> S["OrderService.place 70%"]
  H --> J["Jackson serialize 22%"]
  S --> R["PricingRules.apply 55%"]
  S --> D["OrderRepository.save 15%"]
  R --> X["regex Pattern.compile 48%"]
```

Read it from the widest boxes downward to the widest *plateau*: a frame that is wide and has little stacked on top of it is spending the time itself (**self time**). Here `Pattern.compile` takes 48 % of samples under `PricingRules.apply`, the classic bug of compiling a regular expression on every call instead of once into a `static final Pattern`. The fix is obvious once you see it, and invisible in metrics or traces.

### Heap profiles: allocation versus live objects

Memory problems come in two kinds, and each needs a different profile.

**Too much allocation** causes frequent garbage collection and so CPU use and pauses, even with no leak. An **allocation profile** samples allocations by stack: JFR's `jdk.ObjectAllocationSample` event (JDK 16 and later, rate-limited so it is cheap enough for production) or async-profiler's `alloc` mode. It answers "which code creates the most bytes per second", for example a logging statement that builds a large string even when its level is disabled.

**Too much retained memory** (a leak or an oversized cache) shows as heap usage after GC climbing over time until `OutOfMemoryError`. Here you need to know what is *live* and what keeps it alive. A **heap dump** (`jcmd <pid> GC.heap_dump /path/heap.hprof`) is a full snapshot of every live object; tools like Eclipse MAT compute the **retained size** of objects and show the path from a GC root. It is precise but expensive: it pauses the JVM for the duration and writes a file about the size of the used heap, so take it deliberately, not continuously. JFR's `jdk.OldObjectSample` event is a lighter-weight middle ground that tracks a sample of long-lived objects with their allocation stacks. [[c2-heap-dump-analysis]] covers the dump workflow.

### Capturing a profile on demand

```bash title="JFR from the command line (JDK 11+)"
# Start a recording at launch, writing a file after 60 seconds
java -XX:StartFlightRecording=duration=60s,filename=/app/startup.jfr -jar app.jar

# Or attach to a running JVM, then dump it
jcmd <pid> JFR.start name=incident settings=profile duration=120s filename=/app/incident.jfr
jfr print --events jdk.ExecutionSample /app/incident.jfr | head
```

The `default` settings are designed for always-on use with about 1 % overhead; `profile` samples more often and records more events, with somewhat higher overhead. Open the file in JDK Mission Control or convert it to a flame graph. These commands were not run in this lesson because they depend on your process; the flags and subcommands are those of JDK 21.

> [!WARNING]
> Profiling is affected by the JIT compiler. During the first minutes after start, code runs interpreted and profiles show interpreter and compiler work that disappears once the code is compiled. Profile a warmed-up service, and compare like with like.

## Continuous Profiling {#c16-continuous-profiling}

**Continuous profiling** means running a low-overhead sampling profiler on every instance in production all the time, shipping the profiles to a central store in short intervals (commonly every 10 to 60 seconds), and making them queryable by service, instance, version and time range. It turns profiling from an emergency procedure into another telemetry signal, alongside metrics, logs and traces.

### Why on-demand profiling falls short

On-demand profiling has a timing problem. Performance incidents are often short (a two-minute CPU spike), intermittent (once a day under a particular batch job), or over by the time someone has shell access to the right pod. Attaching a profiler in production often needs elevated access, and the pod that misbehaved may already have been replaced by the autoscaler. With continuous profiling, the profile for the incident window already exists, so you go from "p99 spiked at 14:02" to "this is what the CPU was doing at 14:02" in one query.

It also enables things on-demand profiling cannot do. You can **compare** two time ranges or two versions and see a **differential flame graph** highlighting which stacks grew. You can **aggregate** across the whole fleet and find that one library function is a few percent of all CPU in the company, which is a straightforward cost saving. And you can see slow drift that no single snapshot would reveal.

### How it works

```mermaid title="A continuous profiling pipeline"
flowchart LR
  A["JVM with JFR or async-profiler agent"] -->|"profile every 10-60 s"| C["Profile ingest"]
  E["eBPF agent on the node"] -->|"all processes"| C
  C --> S["Profile store, labelled by service, version, pod"]
  S --> Q["Query: flame graph, diff, time range"]
  Q --> L["Linked from traces and dashboards"]
```

There are two collection styles. **Language agents** run inside the process, for Java usually async-profiler or JFR, and understand the runtime well: Java method names, inlined frames, allocation and lock profiles. **eBPF agents** run once per node, use the Linux kernel's eBPF facility to sample stacks of every process without changing them, and need symbol information to name frames; for JIT-compiled languages like Java they rely on extra help such as perf maps to name compiled methods. Open-source back ends include Grafana Pyroscope and Parca; commercial observability vendors and cloud providers offer their own. Profiles are usually stored in the **pprof** format or something similar: a compact table of stacks and sample counts.

OpenTelemetry has been adding profiles as a fourth signal, with a data model and OTLP support, but at the time of writing it is still in development, so check its current status before depending on it in production.

### Linking profiles to traces

The most useful integration attaches the active trace and span id to each profile sample, so from a slow span in a trace you can open "the CPU profile of this span". Pyroscope's span profiles and several vendor agents do this. It answers the question this lesson opened with: the span says 400 ms in `orders-api`, and the span-scoped profile says 300 ms of it was `Pattern.compile`.

### Cost and safety

The overhead of a well-configured continuous profiler is usually around 1 to 2 % CPU, which is the main cost alongside storage. Profiles contain method and class names, and some agents capture thread names or labels, but they should never contain request data; review what any custom labels add. As with metrics, labels on profiles must have bounded cardinality ([[c16-high-cardinality-labels]]): label by service, version and pod, never by user.

## JVM Runtime Signals (GC, Threads) {#c16-jvm-runtime-signals}

**JVM runtime signals** are the metrics the Java Virtual Machine publishes about itself: garbage collection activity, memory use per area, thread counts and states, class loading and JIT compilation. They explain latency that application metrics cannot, because a request can be slow without any of your code being slow: the JVM paused it for GC, or it waited for a thread from a starved pool.

### Where they come from

The JVM exposes these through the `java.lang.management` MXBeans (`GarbageCollectorMXBean`, `MemoryPoolMXBean`, `ThreadMXBean`) and through JFR events. Micrometer's JVM binders, enabled automatically by Spring Boot Actuator, turn them into metrics such as `jvm_gc_pause_seconds`, `jvm_memory_used_bytes`, `jvm_threads_states_threads` and `jvm_gc_overhead` in Prometheus naming ([[c16-micrometer]]). The OpenTelemetry Java agent publishes equivalents under `jvm.*` names.

### Garbage collection

The signals that matter most:

| Signal | What it tells you | Worry when |
|---|---|---|
| GC pause time (max and rate of `jvm_gc_pause_seconds_sum`) | Time application threads were stopped | Pauses approach your latency SLO, or pause time is a growing share of each second |
| GC overhead (share of time in GC) | CPU spent collecting rather than serving | Sustained above roughly 10 % |
| Heap used *after* GC | Live data size | It rises steadily across collections: a leak or a growing cache |
| Allocation rate | Bytes allocated per second | It jumps after a release: more garbage, more GC |

Heap used before GC is mostly noise, a sawtooth that rises with allocation and drops at each collection; the floor of the sawtooth is the live set and is the number to trend. With G1, the default collector, young pauses of tens of milliseconds are normal; a full GC pause, which can take seconds on a large heap, means the collector could not keep up and is always worth investigating. With ZGC (generational by default from JDK 23), pauses are typically below a millisecond, so GC shows up more as CPU use and allocation stalls than as pauses. GC logs (`-Xlog:gc*`) give the per-collection detail; see [[c2-gc-logs]].

A pause stops every request in flight, so GC pauses appear directly in the latency tail: if p50 is 20 ms and p99 is 220 ms, and pauses of around 200 ms happen several times a minute, the p99 is the GC. Correlating the two on one dashboard is often the fastest diagnosis.

### Threads

Thread counts by state show how the service is spending its concurrency. `RUNNABLE` threads are running or ready to run. `BLOCKED` threads are waiting to enter a `synchronized` block held by another thread. `WAITING` and `TIMED_WAITING` threads are parked: idle pool threads, threads waiting on a `Future`, or sleeping. A rising `BLOCKED` count means lock contention, and a request pool where every thread is `WAITING` on a connection pool means the pool, not the CPU, is the bottleneck. A total thread count that only grows is a thread leak.

The JVM can tell you which lock a thread is blocked on and who owns it, which is what a thread dump shows. This program creates one blocked and one sleeping thread and reads their state through `ThreadMXBean`:

```java title="ThreadStates.java"
import java.lang.management.ManagementFactory;
import java.lang.management.ThreadInfo;
import java.lang.management.ThreadMXBean;

public class ThreadStates {
    private static final Object LOCK = new Object();

    public static void main(String[] args) throws Exception {
        Thread sleeper = Thread.ofPlatform().name("sleeper").daemon().start(() -> {
            try { Thread.sleep(60_000); } catch (InterruptedException ignored) { }
        });
        Thread blocked;
        synchronized (LOCK) {
            blocked = Thread.ofPlatform().name("blocked-worker").daemon().start(() -> {
                synchronized (LOCK) { }   // waits here while main holds LOCK
            });
            // poll until both threads reach the state we want to observe
            while (blocked.getState() != Thread.State.BLOCKED
                    || sleeper.getState() != Thread.State.TIMED_WAITING) {
                Thread.onSpinWait();
            }
            ThreadMXBean mx = ManagementFactory.getThreadMXBean();
            for (ThreadInfo info : mx.getThreadInfo(
                    new long[] {sleeper.threadId(), blocked.threadId()}, 1)) {
                System.out.printf("%-15s %-14s lock=%s owner=%s%n",
                        info.getThreadName(), info.getThreadState(),
                        info.getLockName() == null ? "-" : info.getLockName().split("@")[0],
                        info.getLockOwnerName() == null ? "-" : info.getLockOwnerName());
            }
        }
        blocked.join();
        System.out.println("blocked-worker finished once main released the lock");
    }
}
```

```output
sleeper         TIMED_WAITING  lock=- owner=-
blocked-worker  BLOCKED        lock=java.lang.Object owner=main
blocked-worker finished once main released the lock
```

The main thread holds `LOCK` while starting `blocked-worker`, so that thread's `synchronized (LOCK)` cannot proceed and it enters `BLOCKED`. The spin loop waits until both threads have reached their states, which keeps the output the same on every run; without it, the snapshot could be taken before the new threads had started. `getThreadInfo` then reports the lock's class and owner, exactly the information a thread dump gives for every thread. Once `main` leaves its `synchronized` block, the worker acquires the lock and finishes, and `join` returns. The `sleeper` is a daemon, so it does not keep the JVM alive.

### Virtual threads

With virtual threads (Java 21), a service may run millions of threads, so per-state thread counts from `ThreadMXBean` cover only platform threads and are less useful. The signals to watch move to the carrier threads and to **pinning**: in JDK 21, a virtual thread blocking inside a `synchronized` block cannot unmount from its carrier, which can starve the small carrier pool. JFR's `jdk.VirtualThreadPinned` event records this. JDK 24 (JEP 491) removed pinning for `synchronized` in most cases, so this signal matters mostly on JDK 21 to 23.

> [!TIP]
> In containers, also watch the cgroup's CPU throttling metric next to the JVM's. A JVM limited to two CPUs that is throttled each period shows latency spikes that look like GC or lock problems but are the kernel pausing the whole process.

## Catching Perf Regressions in Prod {#c16-perf-regression-signals}

A **performance regression** is a change that makes software slower or more expensive without breaking its functional behaviour: higher latency, more CPU or memory per request, lower throughput per instance. Catching them in production means comparing the new version against the old under real traffic, with signals precise enough to see a 10 % change and early enough to stop the rollout.

### Why regressions slip through

Functional tests pass, because the code is correct. Load tests in staging often miss regressions, because staging data, traffic mix and hardware differ from production. And regressions are often small per release: a 5 % CPU increase does not trip any alert, but ten such releases in a year double the cost of the service. Even large regressions can hide in averages if they affect only the tail, or only one route.

### The signals to compare

The best comparisons normalise by work done, so traffic changes do not look like regressions:

- **Latency percentiles per route**, especially p95 and p99, from server-side histograms. Compare the same route, not a global number.
- **CPU per request**: CPU seconds used divided by requests served (`rate(process_cpu_seconds_total[5m]) / rate(http_server_requests_seconds_count[5m])`). This is the most sensitive cost signal.
- **Allocation rate per request** and **GC overhead**, which often move before latency does.
- **Heap after GC**, over hours, to catch slow leaks.
- **Differential profiles** between versions, which show *which code* changed.

### Canary comparison

Comparing before and after a full rollout mixes the release with everything else that changed that hour: traffic, a downstream deploy, a noisy neighbour. A **canary** runs the new version on a small share of instances *at the same time* as the old one, with the same traffic, so the comparison isolates the release. Automated canary analysis tools (Kayenta with Spinnaker, Argo Rollouts analysis, Flagger) query metrics for the canary and baseline groups and fail the rollout when a metric is worse by more than a threshold.

```js title="canary-check.js"
// Canary vs baseline: compare latency percentiles and CPU per request
function percentile(values, p) {
  const s = [...values].sort((a, b) => a - b);
  return s[Math.ceil((p / 100) * s.length) - 1];
}

// Latency samples (ms); the canary is slower only in its tail
const baseline = Array.from({ length: 1000 }, (_, i) => 40 + (i % 50));
const canary = baseline.map((v, i) => (i % 25 === 0 ? v + 300 : v));

const report = (name, xs) =>
  `${name.padEnd(8)} p50=${percentile(xs, 50)} p95=${percentile(xs, 95)} p99=${percentile(xs, 99)}`;
console.log(report('baseline', baseline));
console.log(report('canary', canary));

const cpuMsPerReq = { baseline: 3.1, canary: 4.0 };  // CPU seconds / requests, in ms
const change = (cpuMsPerReq.canary / cpuMsPerReq.baseline - 1) * 100;
console.log(`CPU per request +${change.toFixed(0)}%`);
const regressed = percentile(canary, 99) > percentile(baseline, 99) * 1.2 || change > 10;
console.log(regressed ? 'REGRESSION: hold the rollout' : 'ok');
```

```output
baseline p50=64 p95=87 p99=89
canary   p50=66 p95=89 p99=365
CPU per request +29%
REGRESSION: hold the rollout
```

One request in 25 (4 %) on the canary takes 300 ms longer. The median and p95 barely move, because 96 % of requests are unaffected, but p99 jumps from 89 to 365 ms, since the slowest 4 % now sit above the 99th percentile. A check on averages or medians would pass this release. The CPU-per-request figures are typed in for the example; in practice they come from the query above, per instance group. Real canary analysis also applies a statistical test (Kayenta uses the Mann-Whitney U test) because with few samples, a difference can be noise; a 10-minute canary with ten requests per second gives 6,000 samples, enough for p99 but thin for p99.9.

### From detection to cause

Once a regression is flagged, the differential flame graph between the canary and baseline versions usually names the cause directly: a new stack that did not exist before, or an existing one that grew. Without continuous profiling, you would roll back, then reproduce the problem under a profiler, which is slower and sometimes impossible.

Some teams add **continuous benchmarks** before production, microbenchmarks with JMH for hot code paths run in CI against the previous commit. They catch algorithmic regressions cheaply but cannot replace production comparison, since they do not exercise real data, real concurrency or real GC pressure.

## How it works internally

On Linux, async-profiler sets up `perf_events` or interval timers that deliver a signal to the running thread; the signal handler walks the Java stack using HotSpot's internal `AsyncGetCallTrace` API (which does not need a safepoint) together with the native stack. JFR is built into HotSpot: it samples a set number of threads at its configured interval, writes events into thread-local buffers, and flushes them to a file or a stream, which is how it keeps overhead around 1 % by default. Allocation profilers do not record every allocation; they sample when an allocation crosses a new thread-local allocation buffer (TLAB) or a byte threshold, weighting each sample by size. Continuous profilers wrap these mechanisms in an agent that rotates the recording every few seconds, converts it to pprof and uploads it with labels.

## In real systems

A typical production Java service has Micrometer JVM metrics on its service dashboard, next to its RED metrics ([[c16-red-use-boards]]), with GC pause and thread-state panels aligned to the latency graph. A continuous profiler agent (Pyroscope's Java agent based on async-profiler, or a vendor agent) runs on every pod, labelled by service and version. Deployments go through a canary stage whose analysis checks error ratio, p99 latency and CPU per request against the baseline. Investigations start from a dashboard anomaly, move to a trace, and end on a flame graph, often a differential one.

## Trade-offs and alternatives

| Tool | Good for | Cost and limits |
|---|---|---|
| Continuous profiling | Always-on history, version diffs, fleet-wide cost analysis | 1–2 % CPU, storage, another system to run |
| On-demand JFR or async-profiler | Deep detail, extra event types | Needs access and luck with timing |
| Heap dump | Exact retained-memory analysis | Pauses the JVM, large files, may contain sensitive data |
| JVM metrics | Cheap, alertable trends | Show *that* GC or threads are a problem, not *which code* |
| JMH benchmarks in CI | Catching hot-path regressions before merge | Synthetic; miss production data and contention |

## Common mistakes

- **Using a CPU profile to explain high latency with low CPU.** The time is in waiting, which a CPU profile does not sample. Use a wall-clock or lock profile.
- **Trending heap used instead of heap after GC.** The sawtooth hides leaks; the post-GC floor reveals them.
- **Taking heap dumps routinely.** They pause the service and can contain personal data in strings. Prefer allocation and old-object sampling for routine use.
- **Profiling a cold JVM.** Interpreter and JIT work dominate; profile after warm-up.
- **Comparing releases by average latency.** Tail-only regressions vanish in averages and medians. Compare per-route p99 and CPU per request, against a concurrent baseline.

## Interview perspective

- *"Latency doubled after a deploy and CPU is flat. How do you find the cause?"* Flat CPU means waiting: check traces for downstream time, then wall-clock and lock profiles, connection-pool and thread-state metrics. Contrast with a CPU-bound regression, where a CPU flame graph diff between versions points at the new stack.
- *"Memory keeps growing. What do you look at?"* Heap after GC over time to confirm a leak, allocation rate to separate garbage from retention, then old-object samples or a carefully timed heap dump to find what retains it.
- *"What is safepoint bias?"* Profilers that can only sample at safepoints misattribute time; JFR and async-profiler avoid it.

## Practice

1. A service's p99 is 300 ms with p50 at 25 ms. GC pause metrics show G1 young pauses of about 250 ms every 20 seconds. Explain the connection and two ways to reduce it.
2. Read the flame graph diagram above and estimate the CPU saved by compiling the pattern once. What would remain at the top of the graph afterwards?
3. Modify `ThreadStates` to add a third thread that waits on a different monitor with `synchronized (other) { other.wait(); }`, and predict the state and lock it reports before running it.
4. Design a canary analysis for a service with 50 requests per second: which metrics, which thresholds, and how long the canary must run to judge p99.

```quiz
Q: A request takes 800 ms, but a CPU flame graph of the service shows nothing unusual. What is the most likely explanation?
- [ ] The profiler's sampling rate is too low to see an 800 ms request
- [x] The request spends most of its time waiting (I/O, locks, pools), which a CPU profile does not sample
- [ ] Flame graphs cannot show requests longer than 500 ms
> A CPU profiler samples only threads on a CPU, so waiting time is invisible to it; a wall-clock or lock profile shows it. 800 ms is ample time for many samples, and flame graphs have no duration limit since they aggregate samples, not requests.
```

```quiz
Q: Which signal best reveals a slow memory leak in a Java service?
- [ ] The maximum value of heap used
- [ ] The number of GC pauses per minute
- [x] Heap used after each GC, rising steadily over hours
> Heap used before collection is a sawtooth driven by allocation, so its maximum mostly reflects allocation rate and heap size. Pause count rises with allocation too. The post-GC floor is the live set, and a leak makes it climb.
```

```quiz
Q: Why compare a canary against a baseline running at the same time rather than against last week's metrics?
- [ ] Prometheus cannot query data older than a day
- [x] Traffic mix, dependencies and infrastructure change over time, and a concurrent baseline isolates the effect of the release
- [ ] Canaries always receive more traffic than the baseline
> Comparing against the past mixes the release with every other change since then. Prometheus can query any retained range, and canaries usually receive less traffic than the baseline, not more.
```

## Quick revision {#quick-revision}

- **Sampling profilers** record stacks at intervals; overhead about 1–2 %. Instrumentation is exact but distorting. JFR and async-profiler avoid **safepoint bias**.
- **CPU profile** for high CPU; **wall-clock** or **lock profile** for high latency with low CPU.
- **Flame graph**: width = share of samples, x-axis is not time, look for wide plateaus (self time).
- **Allocation profile** (`jdk.ObjectAllocationSample`, async-profiler `alloc`) for GC pressure; **heap dump** (`jcmd GC.heap_dump`) for leaks, expensive and pauses the JVM; `jdk.OldObjectSample` in between.
- **Continuous profiling**: always-on agents (in-process or eBPF), profiles every 10–60 s labelled by service and version, diffs between versions, span-linked profiles. OTel profiles signal still in development.
- **JVM signals**: GC pause time and overhead, heap after GC, allocation rate, thread states (`BLOCKED` = lock contention), virtual-thread pinning on JDK 21–23, container CPU throttling.
- **Regressions**: compare canary vs concurrent baseline on per-route p99, CPU per request, allocation rate; use statistical tests; diff flame graphs to find the cause.

## Key takeaways {#key-takeaways}

- Metrics and traces locate a problem to a service and a span; profiles locate it to a line of code.
- Choose the profile type by the symptom: CPU for busy, wall-clock and lock for waiting, allocation for GC pressure, heap dump for leaks.
- Continuous profiling makes the profile for any past moment available, and version diffs make regressions self-explaining.
- GC pauses, heap after GC and thread states explain latency that no application metric shows.
- Catch regressions with a concurrent canary, tail percentiles and CPU per request, never averages.
