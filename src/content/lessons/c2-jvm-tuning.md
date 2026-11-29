---
summary: JVM tuning is a measured process, not a list of magic flags. You will learn how to set goals, size the heap with -Xms and -Xmx, trade latency against throughput when choosing a garbage collector, run the JVM correctly inside containers, and benchmark code with JMH without falling into warm-up and dead-code traps.
difficulty: advanced
minutes: 55
objectives:
  - Describe a tuning loop that starts from a measurable goal and changes one thing at a time
  - Choose -Xms and -Xmx values from live-data measurements and explain what each flag controls
  - Compare latency and throughput goals and pick a garbage collector to match
  - Explain how the JVM detects container limits and size heap and non-heap memory to fit them
  - Write a JMH benchmark and explain why naive timing loops give misleading results
---

## Introduction

Every so often a team discovers a blog post with forty JVM flags, pastes them into its start-up script, and finds that nothing improved — or that something got worse and nobody knows which flag did it. The JVM in a modern JDK (17, 21 and later) already picks sensible defaults for most services: it chooses a garbage collector, sizes the heap from available memory and sizes thread pools from the CPU count. That process is called **ergonomics**.

**JVM tuning** means changing those defaults deliberately when measurements show they do not meet a specific goal: a 99th-percentile latency target, a throughput target, or a memory budget such as a container limit. The core of it is a small number of decisions — heap size, collector choice and pause goals, and memory layout inside containers — plus the discipline to measure before and after each change. This lesson covers those decisions and the measurement skills, including microbenchmarking with JMH, that make them trustworthy.

## Before you start

- **Heap structure and GC generations** — sizing decisions refer to young and old generations. See [[c2-heap-area]] and [[c2-gc-generations]].
- **The collectors** — Serial, Parallel, G1, ZGC and Shenandoah. See [[c2-gc-collectors]].
- **JIT compilation** — warm-up and benchmark traps come from tiered compilation. See [[c2-jit]] and [[c2-tiered-compilation]].
- **GC logs and profiling** — tuning is driven by these measurements. See [[c2-gc-logs]] and [[c2-profiling]].
- **Metaspace and direct memory** — they count against a container's memory limit too. See [[c2-metaspace]] and [[c2-direct-memory]].

## The intuition: tuning an engine on a test bench

A mechanic tuning a car engine does not change the fuel mixture, the ignition timing and the air intake all at once. They decide what they want — more power, or better fuel economy — measure the engine, adjust one setting, measure again. Two goals often conflict: settings that maximise power cost fuel.

JVM tuning works the same way. **Goals** come first, because the important ones conflict: lower pause times usually cost some throughput or memory. **Measurements** come next — GC logs, latency percentiles, CPU usage, a profile. Then a single change, and a measurement under the same load to see whether it helped. The analogy stops at one point: a JVM in production meets changing traffic, so a result from one load test is a hypothesis to watch in production, not a final answer.

## The tuning loop

1. **State the goal in numbers.** "p99 latency under 200 ms at 2,000 requests per second, in a 2 GiB container." Without numbers you cannot tell whether a change helped.
2. **Measure the baseline under realistic load** with GC logging on (`-Xlog:gc*`), latency percentiles from the application, and CPU and memory from the platform.
3. **Find the cause.** Is time lost to GC pauses, to GC CPU competing with the application, to code (profile it), or to something outside the JVM? Many "JVM tuning" problems are allocation-heavy code or slow queries, which no flag fixes.
4. **Change one thing**, preferably the smallest one: heap size first, then collector choice, then a pause-time goal. Specialised flags last.
5. **Re-measure** under the same load and keep the change only if it moves the goal metric.
6. **Record** why each flag is there, so that the next JDK upgrade can remove flags that the new defaults make unnecessary.

> [!IMPORTANT] Fix the code before the flags
> If an allocation profile shows one method creating most of the garbage, reducing that allocation usually beats any GC flag. Tuning compensates for costs; it does not remove them.

## -Xms, -Xmx & Heap Sizing {#c2-xms-xmx}

The Java heap is the memory area where objects live. Two flags control its size. **`-Xmx`** sets the **maximum heap size**: the JVM will never let the heap grow beyond it, and if live objects need more, it throws `OutOfMemoryError: Java heap space` ([[c2-oome-heap]]). **`-Xms`** sets the **initial heap size**: how much heap the JVM commits at start-up. Between the two, the JVM grows the heap when collections become too frequent and may shrink it when it is underused. They are shorthands for `-XX:MaxHeapSize` and `-XX:InitialHeapSize`, and accept suffixes such as `512m` or `4g`.

You can see what the JVM chose with a small program:

```java title="HeapInfo.java"
import java.lang.management.ManagementFactory;

public class HeapInfo {
    public static void main(String[] args) {
        Runtime rt = Runtime.getRuntime();
        long mb = 1024 * 1024;
        System.out.println("processors: " + rt.availableProcessors());
        System.out.println("max heap MB: " + rt.maxMemory() / mb);
        System.out.println("flags: " + ManagementFactory.getRuntimeMXBean().getInputArguments());
    }
}
```

Run with `java -Xms256m -Xmx256m -XX:ActiveProcessorCount=2 HeapInfo` on JDK 26 with G1, it prints:

```output
processors: 2
max heap MB: 256
flags: [-Xms256m, -Xmx256m, -XX:ActiveProcessorCount=2]
```

`maxMemory()` reports the usable maximum. With G1 it matches `-Xmx`; with Serial or Parallel GC it can be slightly lower, because one survivor space is excluded. `-XX:ActiveProcessorCount` overrides the CPU count the JVM sees, which also changes defaults such as the number of GC threads. Without any flags, the max heap comes from ergonomics: by default a quarter of the physical memory (or container limit) the JVM sees, controlled by `-XX:MaxRAMPercentage` (default 25), and the initial heap is 1/64 of it (`-XX:InitialRAMPercentage`, default about 1.56).

### Choosing the maximum

The right `-Xmx` comes from the **live data set**: the memory still in use right after a full or mixed collection, read from GC logs under peak load. A common starting rule is a maximum heap of three to four times the live data set. Too close to the live set, and the collector runs constantly and risks `OutOfMemoryError` on a traffic spike. Far larger, and you waste memory; with older collectors you also lengthen full-GC pauses, while with G1 and ZGC extra headroom mostly reduces how often collections run.

For example, GC logs show about 700 MB in use after mixed collections at peak. A heap of 2–3 GB gives the collector room to work. If post-GC usage instead keeps climbing over hours, no `-Xmx` is right: that is a leak to investigate with a heap dump ([[c2-heap-dump-analysis]]).

### Setting -Xms equal to -Xmx

On servers it is common to set `-Xms` equal to `-Xmx`. The JVM then commits the full heap at start-up, so it never pauses to grow, its memory use is predictable from the first minute, and a container that lacks the memory fails at start rather than hours later. Adding `-XX:+AlwaysPreTouch` makes the JVM touch every page at start-up so the operating system really backs it with RAM; start-up is slower but there are no page faults later. The cost is that the process holds that memory even when idle, which matters on shared desktop machines more than in a dedicated container.

### The heap is not the whole process

A JVM process uses memory outside the heap: **Metaspace** for class metadata, the **code cache** for JIT-compiled code ([[c2-code-cache]]), a stack for every thread (often 1 MB of reserved space each, set by `-Xss`), **direct buffers** used by NIO and network libraries, GC data structures, and native libraries. A service with a 4 GB heap can easily use 5 GB of resident memory. Native Memory Tracking (`-XX:NativeMemoryTracking=summary`, then `jcmd <pid> VM.native_memory summary`) breaks the total down by category. This gap is why heap sizing and container limits must be planned together.

## Latency vs Throughput {#c2-pause-throughput}

Garbage collectors are designed around two competing goals. **Throughput** is the fraction of total time the application spends doing its own work rather than collecting garbage — 98% throughput means 2% of time goes to GC. **Latency**, in GC terms, is how long the application is paused during collections, measured as maximum or high-percentile pause times. A third quantity, **footprint** (memory used), trades against both.

The trade-off exists because of how collectors work. The cheapest way to collect, in total CPU, is to stop all application threads and use every core to copy or compact as fast as possible (stop-the-world). It is efficient, but the pause grows with the amount of live data. To shrink pauses, a collector must do most of its work **concurrently**, while application threads keep running. That requires **barriers** — small pieces of code the JIT inserts around reference reads or writes so the collector can track changes the application makes ([[c2-write-barriers]]) — plus extra bookkeeping and spare memory headroom so the application can keep allocating while collection is in progress. Concurrency buys short pauses with some CPU and memory.

### Matching collectors to goals

| Collector | Optimises for | Typical pauses | When to choose |
|---|---|---|---|
| Serial (`-XX:+UseSerialGC`) | Small footprint | Proportional to heap; fine for small heaps | Single-CPU or tiny containers, CLI tools |
| Parallel (`-XX:+UseParallelGC`) | Throughput | Can be hundreds of ms to seconds on large heaps | Batch jobs, where only total run time matters |
| G1 (default since JDK 9) | Balance, with a pause goal | Tens of ms, targeted by `MaxGCPauseMillis` (default 200) | Most services |
| ZGC (`-XX:+UseZGC`) | Low latency | Typically under 1 ms, independent of heap size | Latency-critical services, large heaps |
| Shenandoah (`-XX:+UseShenandoahGC`) | Low latency | Typically a few ms | Similar to ZGC; available in many OpenJDK builds |

ZGC became production-ready in JDK 15; generational ZGC arrived in JDK 21 and became the only mode in JDK 23. Shenandoah is included in most OpenJDK distributions but not in Oracle's JDK builds. Details are in [[c2-g1-gc]], [[c2-zgc]], [[c2-shenandoah]] and [[c2-parallel-gc]].

Note that ergonomics may not pick G1: when the JVM sees fewer than two CPUs or less than about 1792 MB of memory, it treats the machine as a client-class machine and chooses Serial GC. That surprises teams running small containers, so check with `jcmd <pid> VM.flags` or the first GC log line (`Using G1`).

### Reasoning about a choice

Consider two workloads. A nightly batch job processes 50 million records; nobody waits on any individual record, and the goal is to finish sooner. Parallel GC is a strong candidate: it spends the least total CPU on collection, and a two-second pause every few minutes harms no one. An order API has a p99 latency target of 50 ms. A single 300 ms pause breaks the target for every request in flight, so G1 with a lower pause goal (`-XX:MaxGCPauseMillis=50`) or ZGC is the better fit, accepting a few per cent more CPU.

`MaxGCPauseMillis` is a goal, not a guarantee. G1 meets it by collecting fewer regions per pause, which means collecting more often; setting it absurdly low (say 5 ms) causes more frequent collections and lower throughput without reliably reaching the target. Also remember that GC is only one source of latency: a lock, a slow query or a cold JIT path can dominate p99, which a wall-clock profile reveals.

> [!NOTE] Measure the right percentile
> Average latency hides GC pauses, because most requests never meet one. Track p99 and p99.9 and the maximum, and line them up with the pause times in the GC log.

## Container Memory Awareness {#c2-container-memory}

Containers (Docker, Kubernetes pods) limit a process's memory and CPU with Linux **control groups (cgroups)**. If the process exceeds its memory limit, the kernel's **OOM killer** terminates it immediately — the JVM gets no chance to throw `OutOfMemoryError`, write a heap dump or log anything. Kubernetes reports the pod as `OOMKilled`, with exit code 137. Avoiding that is the purpose of container memory awareness.

### How the JVM sees the container

Old JVMs read the host machine's total RAM and CPU count, so a JVM in a 1 GiB container on a 64 GiB host would size its default heap at 16 GiB and be killed. Since **JDK 10** (backported to 8u191), the JVM is **container-aware**: on Linux it reads the cgroup limits and uses them as the machine's memory and CPU count (`-XX:+UseContainerSupport`, on by default). Support for cgroups v2, used by most current Linux distributions, arrived in JDK 15 and was backported to 11.0.16 and 8u372. Older JDK patch levels on a cgroup-v2 host fall back to seeing the host's memory — a reason to keep JDK updates current.

`java -XshowSettings:system -version` prints what the JVM detected (on Linux), and `-Xlog:os+container=info` logs it at start-up.

### Sizing heap as a percentage

Inside containers, prefer percentage flags to fixed sizes, so the heap follows the limit when the deployment changes:

```bash title="Container-friendly heap sizing"
java -XX:MaxRAMPercentage=75 -XX:InitialRAMPercentage=75 -jar app.jar
```

The default `MaxRAMPercentage` of 25% is deliberately conservative and wastes most of a dedicated container; 50–75% is a common choice for a single-process container. The right value depends on non-heap usage: a service with many threads, large direct buffers (Netty, Kafka clients) or heavy class loading needs more room outside the heap. A worked budget for a 2 GiB container:

| Component | Estimate |
|---|---|
| Heap (`MaxRAMPercentage=70`) | about 1,434 MiB |
| Metaspace and compressed class space | 150 MiB |
| Code cache | 50 MiB |
| 200 threads' stacks (resident, not reserved) | 50–100 MiB |
| Direct buffers, GC structures, native libraries | 150–250 MiB |
| Total | close to 2 GiB |

That is tight; 60–65% would leave safer headroom. Measure the real numbers with Native Memory Tracking under load and compare the container's working-set memory metric with the limit. Caps such as `-XX:MaxMetaspaceSize` and `-XX:MaxDirectMemorySize` turn a native-memory runaway into a diagnosable Java error instead of an OOM kill.

### CPU limits matter too

The JVM also derives its CPU count from cgroup limits (CPU quotas). That count sizes GC threads, the JIT compiler threads and `ForkJoinPool.commonPool()`. A pod limited to 1 CPU sees one processor, gets Serial GC by default and one-thread parallel streams. A low CPU limit with a large heap can make GC slow, and Kubernetes CPU throttling shows up as latency spikes. `-XX:ActiveProcessorCount=n` overrides the detected value when the default is unsuitable.

> [!WARNING] Request and limit
> If a Kubernetes pod's memory request is lower than its limit, the node may be overcommitted and the pod evicted under pressure. Many teams set memory request equal to limit for JVM services and set `-Xms` equal to `-Xmx`, so memory use is fixed and predictable from start-up.

## JMH, Warm-up & Benchmark Traps {#c2-jmh-warmup}

A **microbenchmark** measures the speed of a small piece of code — a method, a data-structure operation, two ways of building a string. On the JVM, writing one by hand with `System.nanoTime()` around a loop almost always gives wrong numbers, because the JVM changes the code while you are timing it. **JMH (Java Microbenchmark Harness)** is the OpenJDK project's tool for doing it correctly; it is used by the JDK developers themselves.

### Why naive timing lies

Several JVM behaviours distort hand-written benchmarks:

- **Warm-up.** Code starts in the interpreter and is compiled by C1 and then C2 only after it becomes hot ([[c2-tiered-compilation]]). The first iterations measure the interpreter and the compilers' work, not the steady-state code. Long loops may also be replaced mid-run by On-Stack Replacement ([[c2-osr]]), which optimises differently from normal compilation.
- **Dead-code elimination.** If the result of a computation is never used, C2 can delete the computation entirely. A loop that computes `Math.log(i)` and discards it may measure nothing at all and report impossibly fast times.
- **Constant folding.** If inputs are constants the compiler can see, it can compute the answer at compile time.
- **Loop optimisations and inlining.** Unrolling, hoisting and inlining a benchmark loop make the measured code differ from how it runs in a real call path.
- **Profile pollution.** Benchmarking implementation A then B in the same JVM means B runs with type profiles gathered from A; call sites that were monomorphic become polymorphic and slower ([[c2-inlining]]). The order of tests changes the result.
- **GC and noise.** A collection that happens during one measurement inflates it; CPU frequency scaling and other processes add noise.

### How JMH addresses them

JMH generates benchmark code that runs each benchmark in **separate forked JVMs**, performs **warm-up iterations** that are discarded, then **measurement iterations**, and reports a mean with an error margin. It provides `Blackhole` to consume results so the JIT cannot treat them as dead, and `@State` objects whose fields the JIT cannot constant-fold. The following benchmark needs the JMH dependency (`org.openjdk.jmh:jmh-core` plus its annotation processor, normally set up with the JMH Maven archetype or a Gradle plugin), so it does not run on its own as shown:

```java title="ConcatBenchmark.java"
import org.openjdk.jmh.annotations.*;
import org.openjdk.jmh.infra.Blackhole;
import java.util.concurrent.TimeUnit;

@BenchmarkMode(Mode.AverageTime)
@OutputTimeUnit(TimeUnit.NANOSECONDS)
@Warmup(iterations = 5, time = 1)
@Measurement(iterations = 5, time = 1)
@Fork(2)
@State(Scope.Thread)
public class ConcatBenchmark {
    @Param({"10", "100"})
    int parts;               // a field, so the JIT cannot constant-fold it

    @Benchmark
    public String plusInLoop() {
        String s = "";
        for (int i = 0; i < parts; i++) s += i;
        return s;            // returned values are consumed by JMH
    }

    @Benchmark
    public void builder(Blackhole bh) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < parts; i++) sb.append(i);
        bh.consume(sb.toString());   // explicit sink for results
    }
}
```

Each annotation answers one of the traps: `@Warmup` discards early iterations, `@Fork(2)` runs two fresh JVMs so profile pollution and run-to-run variance are visible, `@State` with `@Param` keeps inputs opaque to the compiler, and returning the result or calling `bh.consume` defeats dead-code elimination. JMH prints a table with a score and an error per benchmark and parameter; if the error is as large as the difference between two scores, the difference is not meaningful. Its `-prof gc` option adds allocation per operation, and `-prof perfasm` (Linux) shows the generated assembly.

### What a benchmark can and cannot tell you

A JMH result tells you how fast a piece of code is in isolation, in a warmed-up JVM, on this machine and JDK. It does not tell you whether that code matters to your service — only a profile does — and real call sites may inline it differently. Use microbenchmarks to compare alternatives for code a profile has already identified as hot, then confirm the effect in a realistic load test.

Warm-up also matters outside benchmarks. A freshly started service runs slowly until the JIT compiles its hot paths, so a new instance that receives full traffic immediately may breach latency targets. Common responses include readiness probes that wait for a warm-up phase, sending synthetic requests before taking traffic, and, in newer JDKs, ahead-of-time class loading and profiling caches from Project Leyden (JDK 24 onwards) that shorten warm-up.

## In real systems

A typical production configuration for a Spring Boot service on JDK 21 in Kubernetes is short: memory request equal to limit, `-XX:MaxRAMPercentage=70` (or `-Xms` equal to `-Xmx`), the default G1 collector, `-XX:+HeapDumpOnOutOfMemoryError` with a persistent path, `-XX:+ExitOnOutOfMemoryError`, and rotating GC logs. Only when GC logs and latency percentiles show a specific problem do teams add `MaxGCPauseMillis` or move to ZGC.

Flags accumulate across years and JDK upgrades. Flags tuned for CMS (removed in JDK 14, see [[c2-cms-history]]) or for Java 8 heap layouts (`-XX:PermSize`, removed in JDK 8) sometimes survive in start-up scripts, where they are ignored, rejected, or actively harmful. Each upgrade is a good moment to remove flags and re-measure on defaults.

## Trade-offs and alternatives

Tuning flags trades simplicity for control. Every non-default flag must be understood by whoever operates the service and re-validated on each JDK upgrade. The alternatives often give more: reducing allocation in hot code, scaling horizontally with more smaller instances, caching expensive results, or upgrading the JDK, which regularly improves GC and JIT behaviour with no flags at all.

Larger heaps reduce GC frequency but increase memory cost; fewer, larger instances save per-JVM overhead but make each restart and each full GC more painful. Low-latency collectors protect tail latency at the cost of CPU. There is no setting that wins on every axis, which is why the goal must be explicit.

## Common mistakes

**Copying flags from the internet.** Flags tuned for another workload, JDK or collector can hurt. Start from defaults and change only what measurements justify.

**Setting `-Xmx` equal to the container limit.** Non-heap memory pushes the process over the limit and the kernel kills it without a heap dump. Leave room for Metaspace, threads, code cache and direct memory.

**Running an old JDK patch on cgroups v2.** The JVM may see the host's RAM and size its heap far too large. Upgrade to a release with cgroup-v2 support.

**Reading only average latency.** GC pauses hide in the tail. Measure p99, p99.9 and maximum.

**Timing code with a `nanoTime` loop.** Warm-up, dead-code elimination and constant folding make results meaningless. Use JMH.

**Benchmarking code that does not matter.** A 3x faster method that accounts for 0.1% of request time changes nothing. Profile first.

**Changing several flags at once.** When the result changes, you cannot tell which flag caused it. One change per measurement.

## Interview perspective

"How would you tune a JVM?" Interviewers want the process: define goals, measure with GC logs and percentiles, find the bottleneck, change one thing, re-measure. Saying "I would first check whether allocation-heavy code is the cause" shows maturity.

"What do `-Xms` and `-Xmx` do, and why set them equal?" Initial and maximum heap; equal values avoid resizing and make memory predictable, at the cost of holding memory when idle.

"Throughput or latency?" Explain the trade-off through stop-the-world versus concurrent collection, and match Parallel to batch jobs and G1 or ZGC to latency-sensitive services. A follow-up may ask why `MaxGCPauseMillis` is only a goal.

"Your Java pod is `OOMKilled` but you never saw an `OutOfMemoryError`. Why?" The process exceeded the cgroup limit — usually heap plus non-heap memory — and the kernel killed it. Fix with a lower `MaxRAMPercentage`, caps on Metaspace and direct memory, and Native Memory Tracking to find the consumer.

"Why is JMH needed?" Warm-up, dead-code elimination, constant folding, profile pollution and forking; name the annotations and `Blackhole`.

```quiz
Q: A Kubernetes pod with a 2 GiB memory limit runs a JVM with `-Xmx2g`. It is repeatedly `OOMKilled` (exit code 137) without any `OutOfMemoryError` in the logs. What is the most likely cause?
- [ ] The heap is too small and should be raised to `-Xmx3g`
- [x] Heap plus non-heap memory (Metaspace, thread stacks, code cache, direct buffers) exceeds the container limit, so the kernel kills the process
- [ ] The JVM is not container-aware and ignores `-Xmx`
- [ ] G1 does not work inside containers
> `-Xmx` limits only the Java heap; the process also needs native memory, so a heap the size of the limit guarantees overrun. The kernel's OOM killer acts before the JVM can throw anything. Raising the heap makes it worse; an explicit `-Xmx` is always respected.
```

```quiz
Q: A batch job's goal is to finish 50 million records as fast as possible; nobody waits on individual records. Which collector is the natural first choice?
- [x] Parallel GC, because it maximises throughput and long pauses do not matter here
- [ ] ZGC, because sub-millisecond pauses always mean faster completion
- [ ] Serial GC, because it uses the fewest threads
- [ ] G1 with `MaxGCPauseMillis=5`
> Throughput-oriented collection spends the least total CPU on GC, which shortens total run time. Low-latency collectors spend extra CPU on concurrent work and barriers to keep pauses short, which this job does not need. A very low pause goal makes G1 collect more often and lowers throughput.
```

```quiz
Q: A hand-written benchmark times a loop that computes `Math.sqrt(i)` and discards the result, and reports 0.1 ns per iteration. What most likely happened?
- [ ] `Math.sqrt` is implemented by a single CPU instruction that takes 0.1 ns
- [x] The JIT removed the unused computation as dead code, so the loop measured almost nothing
- [ ] The timer resolution was too high
- [ ] The loop ran in the interpreter, which is faster for small loops
> When a result is never used, C2 can eliminate the work entirely; impossibly fast numbers are the symptom. JMH prevents this by consuming results through a returned value or a `Blackhole`. The interpreter is much slower than compiled code, not faster.
```

## Practice

1. Run `HeapInfo` with no flags, then with `-XX:MaxRAMPercentage=50`, and explain the difference in `max heap MB`.
2. Run a Docker container with `--memory=512m` and `java -XshowSettings:system -version` to see the detected limit; then run `HeapInfo` inside it.
3. Run an allocation-heavy program with `-XX:+UseParallelGC` and then with `-XX:+UseZGC`, logging with `-Xlog:gc`. Compare maximum pause and total GC time.
4. Write a naive `nanoTime` benchmark of a method whose result is discarded, then the same benchmark in JMH with a `Blackhole`. Explain the difference.
5. Draft a memory budget for a 4 GiB container running a service with 400 threads and heavy Netty direct buffers, and choose `MaxRAMPercentage`.

## Quick revision {#quick-revision}

- Tuning loop: numeric goal → baseline under load → find cause → change one thing → re-measure → document.
- `-Xmx` = max heap (OOME beyond it); `-Xms` = initial heap. Defaults: 25% (`MaxRAMPercentage`) and about 1/64 of visible RAM.
- Size `-Xmx` at roughly 3–4x the live data set measured after GC; equal `-Xms`/`-Xmx` on servers for predictability; `AlwaysPreTouch` commits pages up front.
- Process memory = heap + Metaspace + code cache + thread stacks + direct buffers + GC/native; check with Native Memory Tracking.
- Throughput = share of time not in GC; latency = pause length. Concurrent collectors trade CPU and memory for short pauses.
- Serial (small), Parallel (throughput/batch), G1 (default, `MaxGCPauseMillis=200` goal), ZGC (sub-ms, generational since 21), Shenandoah.
- Fewer than 2 CPUs or under about 1792 MB visible → Serial chosen by default.
- Container-aware since JDK 10 / 8u191; cgroups v2 since JDK 15 / 11.0.16 / 8u372. Exceeding limit → kernel OOM kill, exit 137, no heap dump.
- Use `MaxRAMPercentage` (often 50–75%) and leave non-heap headroom; CPU limits size GC threads and common pool.
- Naive benchmarks fail from warm-up, dead-code elimination, constant folding, OSR, profile pollution, GC noise.
- JMH: `@Warmup`, `@Measurement`, `@Fork`, `@State`, `@Param`, `Blackhole`; read the error margin.

## Key takeaways {#key-takeaways}

- Tune from measured goals, one change at a time; modern JVM defaults are good, and code changes often beat flags.
- Size the heap from the live data set and remember the process needs substantial memory beyond the heap.
- Latency and throughput pull in opposite directions; choose the collector that matches which one the workload values.
- In containers, the JVM reads cgroup limits on current JDKs; size the heap as a percentage and leave room so the kernel never kills the process.
- Microbenchmarks need JMH because the JIT changes code during measurement; benchmark only what a profile shows is hot.
