---
summary: Profiling replaces guessing with evidence about where a running JVM spends CPU time, allocates memory and waits on locks. You will learn how sampling profilers work, how to record and read Java Flight Recorder data, how to produce and read flame graphs with async-profiler, and which JDK command-line tools give you a first look in seconds.
difficulty: advanced
minutes: 60
objectives:
  - Explain how a sampling profiler works and why it is cheaper than instrumentation
  - Choose between CPU, wall-clock, allocation and lock profiling for a given symptom
  - Start, dump and analyse a Java Flight Recorder recording with jcmd and JDK Mission Control
  - Read a flame graph and identify the code path worth optimising
  - Use jcmd, jstat and jstack to triage a live JVM before reaching for a full profiler
---

## Introduction

A service that was fine last week now takes 800 ms per request instead of 120 ms. Someone suggests the JSON library, someone else blames the database driver, and a third person wants to add timing `println` calls everywhere. All three are guesses. The JVM can tell you the answer directly, if you ask it the right way.

**Profiling** means measuring where a running program spends its resources — CPU time, memory allocations, time blocked on locks or I/O — and attributing that cost to specific methods and call paths. A **profiler** is the tool that collects those measurements. For the JVM the main tools are **Java Flight Recorder (JFR)**, an event recorder built into the JDK; **JDK Mission Control (JMC)**, the desktop application that analyses JFR recordings; **async-profiler**, an open-source sampling profiler that produces flame graphs; and the JDK's own command-line tools `jcmd`, `jstat` and `jstack`.

Profiling matters because performance intuition is unreliable. The JIT compiler inlines and rearranges code ([[c2-jit]]), the garbage collector runs on its own threads ([[c2-garbage-collection]]), and the method you suspect is often cheap while an innocent-looking `String.format` in a loop dominates. Measuring first means you fix the code that actually costs time, and measuring again afterwards proves the fix worked.

## Before you start

- **JIT compilation and inlining** — profiles show compiled, inlined code, so you need to know that the JVM rewrites hot methods at runtime. See [[c2-jit]] and [[c2-inlining]].
- **Safepoints** — some older profilers can only sample at safepoints, which biases their results. See [[c2-safepoints]].
- **Garbage collection basics** — allocation profiling only makes sense once you know that allocation rate drives GC work. See [[c2-garbage-collection]].
- **Thread states** — wall-clock profiles and thread dumps report states such as `RUNNABLE` and `BLOCKED`. See [[c3-thread-states]].
- **General profiling ideas** — if you have profiled frontend code, the vocabulary carries over. See [[b1-profiling-basics]].

## The intuition: photographs, not a video

Imagine you want to know how a chef spends a four-hour shift. You could follow them with a stopwatch and write down every action — exact, but your presence slows them down and you produce a mountain of notes. Or you could take a photograph of the kitchen once every ten seconds. After four hours you have 1,440 photographs. If the chef appears at the chopping board in 600 of them, you can say with good confidence that chopping takes about 40% of the shift, even though you never timed a single cut.

A **sampling profiler** takes the second approach. Many times per second it interrupts (or inspects) each running thread and records its current **stack trace** — the chain of method calls from `main` or `Thread.run` down to the method executing right now. One sample tells you almost nothing. Thousands of samples tell you statistically where the time goes: a method that appears in 30% of samples is responsible for roughly 30% of the measured time.

The alternative, **instrumentation**, inserts timing code at the entry and exit of every method — the stopwatch approach. It gives exact call counts but adds overhead to every call, and that overhead distorts small, frequently called methods most, which are exactly the ones you care about. Instrumentation also changes how the JIT inlines code. For production diagnosis, sampling wins.

The analogy has a limit: photographs at fixed intervals can miss rare, short events entirely. A request that stalls for 2 ms once a minute will rarely be caught. That is why JFR also records **events** with exact timestamps for things like GC pauses and long lock waits, rather than relying only on samples.

## What to measure: four kinds of profile

The first decision is not which tool to use but which question you are asking. The same application can look completely different under different profiling modes.

| Mode | A sample is taken… | Answers | Typical symptom |
|---|---|---|---|
| CPU | while a thread is running on a CPU core | Which code burns processor time? | High CPU usage, slow computation |
| Wall-clock | for every thread at fixed intervals, whatever its state | Where does elapsed time go, including waiting? | Slow requests while CPU is low |
| Allocation | when objects are allocated (sampled by size) | Who creates the most garbage? | Frequent GC, high allocation rate |
| Lock | when a thread waits to acquire a contended lock | Which locks cause threads to queue? | Throughput stops scaling with threads |

**CPU profiling** is the right choice when the process is busy. If a request spends 700 ms waiting for a database and 20 ms computing, a CPU profile will show only the 20 ms — the waiting thread is not on a CPU, so it is not sampled. **Wall-clock profiling** samples threads regardless of state, so blocked and sleeping time appears too. It is the right lens for latency, but it is noisy: idle pool threads waiting for work also show up, so you usually filter to the request-handling threads.

**Allocation profiling** attributes allocated bytes to the code that allocated them. Allocation is cheap in the JVM (a pointer bump inside a thread-local buffer, see [[c2-tlab]]), but every allocated byte must eventually be dealt with by the garbage collector. Cutting allocation rate is often the most effective way to reduce GC pauses. **Lock profiling** records time spent waiting for contended monitors and `java.util.concurrent` locks; it explains why adding threads stopped making the service faster.

> [!IMPORTANT] Profile under realistic load
> A profile of an idle JVM shows background threads and timers and nothing else. Run the profiler while the service handles representative traffic — production, a canary, or a load test with production-like data — and long enough to include the behaviour you are chasing.

## Safepoint bias: why the choice of profiler matters

Older Java profilers, including the sampler in VisualVM, ask the JVM for stack traces through a standard API that only returns a stack once the thread reaches a **safepoint** — a point where the JVM knows the exact state of the thread, such as a method return or a loop back-edge. The JIT removes safepoint polls from some code, for example inside counted `int` loops. The result is **safepoint bias**: samples pile up on the next safepoint after the hot code, not on the hot code itself. A tight loop doing the real work can be invisible, with its cost attributed to the method that called it.

Both JFR and async-profiler avoid this. JFR's execution sampler walks thread stacks from inside the JVM without waiting for a safepoint. async-profiler uses the HotSpot-internal function `AsyncGetCallTrace`, which can walk a Java stack at any instruction, combined with operating-system signals or Linux `perf_events` to decide when to sample. This is one reason those two tools are the default recommendation for modern JVMs.

## Java Flight Recorder & Mission Control {#c2-jfr-jmc}

**Java Flight Recorder (JFR)** is a low-overhead event recorder built into the HotSpot JVM. Like an aircraft's flight recorder, it runs in the background, keeps a record of what happened, and lets you inspect the record afterwards. **JDK Mission Control (JMC)** is a separate desktop application that opens JFR recordings and turns them into charts, tables and automated findings.

JFR was a commercial feature of Oracle JDK until it was open-sourced in JDK 11 (JEP 328). It is available, free, in every OpenJDK build from 11 onwards, and was backported to OpenJDK 8u262. JMC is distributed separately from the JDK — by Oracle, Eclipse Adoptium, Azul and others — and is not included in a JDK download.

### What JFR records

JFR is organised around **events**. An event is a small, timestamped record of something that happened in the JVM, the operating system or your code. The JDK defines well over a hundred event types, and you can enable or disable each one. Some examples:

- `jdk.ExecutionSample` — a periodic stack-trace sample of a running Java thread; the basis for CPU hot-method views.
- `jdk.ObjectAllocationSample` (JDK 16+) — a throttled sample of allocations with the allocating stack trace.
- `jdk.GarbageCollection`, `jdk.GCPhasePause` — each collection and pause with its duration and cause.
- `jdk.JavaMonitorEnter` — a thread waited longer than a threshold (20 ms by default) to enter a `synchronized` block.
- `jdk.ThreadPark` — a thread parked, for example inside a `ReentrantLock` or a blocking queue.
- `jdk.SocketRead`, `jdk.FileRead` — I/O operations above a duration threshold.
- `jdk.CPULoad`, `jdk.GCHeapSummary` — periodic samples of machine CPU load and heap occupancy.

Events are first written to thread-local buffers, then to global buffers, then to disk in a binary `.jfr` file. Nothing is formatted as text during recording, which is why the overhead is low. Durations are filtered with **thresholds**: a lock wait shorter than the threshold costs almost nothing because it is never written.

### Settings: default and profile

Which events are enabled, and with what thresholds and sampling periods, is controlled by a settings file. The JDK ships two in `$JAVA_HOME/lib/jfr/`:

- `default.jfc` — designed to stay under about 1% overhead, suitable for running continuously in production. It samples Java execution every 20 ms per thread.
- `profile.jfc` — more detail (execution samples every 10 ms, lower thresholds, more events), with overhead Oracle describes as about 2%. Use it for a focused investigation of limited duration.

Those percentages are typical figures from the JDK documentation, not guarantees; an application that allocates or locks unusually heavily can see more. JMC includes a template editor for custom `.jfc` files, and from JDK 17 the `jfr configure` command can generate one from the command line.

### Starting a recording

There are three common ways to start JFR. At JVM start-up, use `-XX:StartFlightRecording`:

```bash title="Record from start-up"
java -XX:StartFlightRecording=duration=120s,filename=/var/log/app/startup.jfr,settings=profile \
     -jar app.jar
```

On a JVM that is already running, use `jcmd` — no restart, no agent, no prior flag needed:

```bash title="Record a running JVM"
jcmd 4321 JFR.start name=incident settings=profile duration=60s filename=/tmp/incident.jfr
jcmd 4321 JFR.check            # list active recordings
# after 60 s the file is written automatically; to grab data earlier:
jcmd 4321 JFR.dump name=incident filename=/tmp/incident-partial.jfr
jcmd 4321 JFR.stop name=incident
```

The third pattern is **continuous recording**: start a recording with no duration but with a size or age limit, so JFR keeps a rolling window of recent history on disk. When an incident happens, you dump the last few minutes — data from *before* anyone noticed the problem.

```bash title="Always-on rolling recording"
java -XX:StartFlightRecording=name=continuous,maxage=30m,maxsize=250m,dumponexit=true,filename=/var/log/app/ \
     -jar app.jar
# during an incident:
jcmd <pid> JFR.dump name=continuous filename=/tmp/last-30-minutes.jfr
```

### Reading a recording

JMC is the main analysis tool. Opening a `.jfr` file shows an **Automated Analysis** page that runs rules over the data and flags problems such as "high GC pause times", "contended locks" or "a large share of time in a single method". Beneath it are pages for Method Profiling (hot methods and their call trees, from execution samples), Memory (allocation by class and stack), Lock Instances, Threads, Garbage Collections, File I/O and Socket I/O. Recent JMC versions can also draw flame graphs from execution samples.

Without a desktop, the `jfr` command shipped with the JDK reads recordings directly:

```bash title="Inspect a recording on a server"
jfr summary /tmp/incident.jfr                 # event types and counts
jfr print --events jdk.GCPhasePause /tmp/incident.jfr
jfr view hot-methods /tmp/incident.jfr        # JDK 21+: predefined tabular views
jfr view gc-pauses /tmp/incident.jfr
```

`jfr view` was added in JDK 21 and provides text tables such as `hot-methods`, `allocation-by-class` and `contention-by-site`, which is often enough to triage over SSH.

### Custom events and the JFR API

JFR is also an API. You can define your own event types by extending `jdk.jfr.Event`, and they are recorded with the same low overhead as built-in ones. That lets you put business operations — "order processed", "cache refresh" — on the same timeline as GC pauses and lock waits. The `jdk.jfr.consumer` package reads recordings back in Java code. The program below records five custom events and reads them back:

```java title="JfrDemo.java"
import jdk.jfr.*;
import jdk.jfr.consumer.*;
import java.nio.file.*;

public class JfrDemo {
    @Name("demo.OrderProcessed")
    @Label("Order Processed")
    static class OrderEvent extends Event {
        @Label("Order id") long orderId;
        @Label("Items") int items;
    }

    public static void main(String[] args) throws Exception {
        Path file = Files.createTempFile("demo", ".jfr");
        try (Recording rec = new Recording()) {
            rec.enable("demo.OrderProcessed");
            rec.start();
            for (int i = 1; i <= 5; i++) {
                OrderEvent e = new OrderEvent();
                e.begin();
                e.orderId = 1000 + i;
                e.items = i * 2;
                e.commit();          // written to the recording buffer
            }
            rec.stop();
            rec.dump(file);
        }
        int count = 0;
        long totalItems = 0;
        for (RecordedEvent e : RecordingFile.readAllEvents(file)) {
            if (e.getEventType().getName().equals("demo.OrderProcessed")) {
                count++;
                totalItems += e.getInt("items");
            }
        }
        System.out.println("events read back: " + count);
        System.out.println("total items: " + totalItems);
        Files.delete(file);
    }
}
```

```output
events read back: 5
total items: 30
```

`begin()` records the start time and `commit()` records the end time and writes the event, so each event carries a duration. If the event type is not enabled, `commit()` returns almost immediately, which is why it is safe to leave such events in production code. In a real service you would not read the file yourself; you would open it in JMC and see the custom events alongside everything else. Since JDK 14, `RecordingStream` also lets a program consume events live as they happen (JEP 349), which some monitoring agents use to export JFR data as metrics.

## async-profiler & Flame Graphs {#c2-async-profiler}

**async-profiler** is an open-source sampling profiler for HotSpot-based JVMs on Linux and macOS. It is not part of the JDK; you download a release from its GitHub project. It is popular for two reasons: it does not suffer from safepoint bias, and it sees **native and kernel frames** as well as Java frames, so time spent in the JVM's own C++ code, in the garbage collector, in system calls or in JNI libraries appears in the same picture as your Java methods. Its standard output format is the flame graph.

### How it samples

For CPU profiling on Linux, async-profiler uses `perf_events`, the kernel's performance-counter interface, to receive a signal after a thread has consumed a given amount of CPU time (by default every 10 ms of CPU). In the signal handler it records the native stack and calls `AsyncGetCallTrace` to obtain the Java part of the stack, then merges the two. If `perf_events` is not available — common in containers, where the kernel setting `perf_event_paranoid` or seccomp rules block it — it falls back to an `itimer` mode that still works but loses kernel frames. On macOS, only `itimer`-style sampling is available.

Other modes use other triggers. **Allocation** profiling (`-e alloc`) hooks into the JVM's allocation slow path — when a thread's TLAB fills up or an object is too large for it — so it samples by allocated bytes with very low overhead. **Lock** profiling (`-e lock`) records contended monitor and lock waits. **Wall-clock** profiling (`-e wall`) samples all threads at a fixed interval regardless of state.

### Running it

Recent releases (3.x and later) ship an `asprof` launcher; older releases used `profiler.sh`. The options are the same:

```bash title="Common async-profiler invocations"
# 30 s CPU profile of process 4321 written as an interactive HTML flame graph
asprof -d 30 -e cpu -f /tmp/cpu.html 4321

# where does the garbage come from?
asprof -d 30 -e alloc -f /tmp/alloc.html 4321

# wall-clock profile of request threads only, for latency questions
asprof -d 30 -e wall -t -I 'http-nio-*' -f /tmp/wall.html 4321

# start as an agent with the JVM, writing a JFR-format file
java -agentpath:/opt/async-profiler/lib/libasyncProfiler.so=start,event=cpu,file=/tmp/out.jfr -jar app.jar
```

`-t` splits the graph by thread and `-I` includes only stacks matching a pattern. Attaching to a running JVM uses the same Dynamic Attach mechanism as `jcmd`, so the profiler must run as the same operating-system user as the target process (or root), and inside containers the attach socket must be reachable. For the most accurate attribution of inlined frames, the JVM flags `-XX:+UnlockDiagnosticVMOptions -XX:+DebugNonSafepoints` are recommended; without them some samples are attributed to the enclosing method.

### Reading a flame graph

A **flame graph** is a visualisation of many stack-trace samples merged together. Every rectangle is a stack frame — one method on one call path.

- The **vertical axis** is stack depth. The bottom frame is the thread's entry point; each frame above it was called by the frame directly below.
- The **width** of a frame is the number of samples in which that frame appeared on the stack, which is proportional to the time (or bytes, for allocation profiles) spent in that method *including everything it called*.
- The **horizontal order** is alphabetical within each level, not chronological. Left-to-right position means nothing about time.
- The frames at the **top edge** of the graph, with nothing above them, are where the CPU actually was. A wide frame with a flat top is spending time in its own code; a wide frame covered by narrower children is mostly delegating.

Suppose a CPU flame graph of a request handler shows `handleRequest` spanning 100% of the width. Above it sit `loadUser` (15%), `renderResponse` (80%) and `audit` (5%). Above `renderResponse`, `ObjectMapper.writeValueAsString` takes 10% and `String.format` takes 65%, with a wide top made of `Formatter.parse` and regex frames. The reading is clear: string formatting inside rendering dominates request CPU. JSON serialisation, which everyone suspected, is a tenth of the cost. Replacing `String.format` in that loop with a `StringBuilder` or a precompiled formatter is the fix to try first, and a second profile will show whether the 65% shrinks.

async-profiler colours frames by type: by default green for Java code, yellow for C++ JVM internals, red for native user-space code and orange for kernel code (the exact palette has varied between versions). A large yellow tower labelled with GC thread names in a CPU profile means the garbage collector is consuming significant CPU — a hint to switch to an allocation profile next.

> [!TIP] Invert the question
> Many flame-graph viewers, including async-profiler's HTML output, offer a reversed or "icicle" view that merges stacks from the top instead. That view answers "which leaf methods are hottest overall, from whichever caller", useful when a cost such as `HashMap.get` is spread across many call sites.

### async-profiler or JFR?

The two tools overlap more each year, and async-profiler can even write JFR-format output. A practical rule: use JFR when you want broad, always-on visibility with many event types and no extra installation; use async-profiler when you need native and kernel frames, precise CPU attribution in mixed Java/native code, or a quick flame graph from a process you cannot restart. Both are sampling profilers with low overhead, and both should be run for a bounded time during focused investigations.

## jcmd, jstat & jstack {#c2-jcmd-jstat}

Before attaching a full profiler, the JDK's own command-line tools answer the first questions in seconds: which JVMs are running, how they were started, how the heap and GC are doing, and what every thread is doing right now. They live in the JDK's `bin` directory (a JRE-only or `jlink`-trimmed image may lack them, see [[c2-runtime-image]]) and connect to a local JVM through the **Attach API**, which requires running as the same user as the target.

### jcmd: the Swiss-army knife

**`jcmd`** sends diagnostic commands to a running JVM. Run with no arguments, it lists local Java processes with their process IDs (PIDs). `jcmd <pid> help` lists every command that JVM supports. Since JDK 9 it is the recommended replacement for most older single-purpose tools.

```bash title="Frequently used jcmd commands"
jcmd                                  # list JVMs: pid and main class or jar
jcmd 4321 VM.version                  # exact JDK build
jcmd 4321 VM.flags                    # flags in effect, including ergonomic defaults
jcmd 4321 VM.system_properties
jcmd 4321 VM.uptime
jcmd 4321 GC.heap_info                # heap regions and occupancy right now
jcmd 4321 GC.class_histogram          # live objects per class (forces a full GC)
jcmd 4321 Thread.print -l             # thread dump with lock details
jcmd 4321 GC.heap_dump /tmp/heap.hprof
jcmd 4321 JFR.start ...               # see the JFR section
jcmd 4321 VM.native_memory summary    # needs -XX:NativeMemoryTracking=summary at start-up
jcmd 4321 Compiler.codecache          # JIT code cache usage
```

`VM.flags` is especially useful in containers: it shows the heap size and GC the JVM actually chose, which may differ from what you assumed (see [[c2-container-memory]]). Be aware that `GC.class_histogram` and `GC.heap_dump` trigger a full stop-the-world collection by default; on a large heap that is a noticeable pause.

### jstat: GC statistics over time

**`jstat`** prints JVM statistics at a fixed interval. Its most useful mode is `-gcutil`, which shows the occupancy of each heap space as a percentage and cumulative GC counts and times:

```bash title="Sample GC statistics every second"
jstat -gcutil 4321 1000
```

```text
  S0     S1     E      O      M     CCS    YGC     YGCT    FGC    FGCT    CGC    CGCT     GCT
  0.00 100.00  37.50  61.20  97.10  92.40    812    4.310     0    0.000    24    0.410    4.720
  0.00 100.00  81.25  61.20  97.10  92.40    812    4.310     0    0.000    24    0.410    4.720
  0.00 100.00  12.50  61.85  97.10  92.40    813    4.316     0    0.000    24    0.410    4.726
```

(The numbers above are illustrative; the exact columns depend on the JDK version and collector.) `S0`/`S1` are the survivor spaces, `E` is Eden, `O` is the old generation, `M` is Metaspace and `CCS` is the compressed class space, all as percentages of their current capacity. `YGC`/`YGCT` are young collection count and total seconds, `FGC`/`FGCT` full collections, `CGC`/`CGCT` concurrent cycles (for G1 and ZGC), and `GCT` total GC time. Reading the trend is the point: Eden filling and emptying is normal; `O` climbing after every young collection and never coming down, with `FGC` rising, is the classic signature of a memory leak or an undersized heap ([[c2-memory-leaks]]). Dividing the change in `GCT` by elapsed time gives the fraction of time spent in GC.

`jstat` reads a shared-memory performance-data file that the JVM writes under `/tmp/hsperfdata_<user>`. If a container mounts `/tmp` differently, or the JVM runs with `-XX:-UsePerfData`, `jstat` and the no-argument form of `jcmd` cannot see the process.

### jstack: what are the threads doing?

**`jstack <pid>`** prints a **thread dump**: the stack trace and state of every Java thread at that instant. `jstack -l` adds information about owned `java.util.concurrent` locks. It produces the same output as `jcmd <pid> Thread.print`. A thread dump is the fastest answer to "the service is stuck" or "CPU is pinned": take three dumps a few seconds apart and see which threads stay in the same place. Reading thread dumps — states, lock owners, deadlock reports — is covered in detail in [[c2-thread-dumps]].

A useful combination for a CPU spike on Linux: `top -H -p <pid>` lists threads by CPU usage with decimal thread IDs; convert the hottest one to hexadecimal (`printf '%x\n' 12345` prints `3039`) and find the thread whose `nid=0x3039` appears in the `jstack` output. Its stack shows what is burning the CPU.

### Other tools you will meet

`jps` lists Java processes (largely superseded by `jcmd` with no arguments). `jmap` prints heap histograms and writes heap dumps; `jinfo` reads and sets some flags. Both still exist but Oracle's documentation recommends `jcmd` for new use. **VisualVM** is a free GUI that combines monitoring, thread views, heap-dump browsing and a basic sampler; it is convenient for local development but its sampler has the safepoint bias described earlier. All of these attach the same way and share the same user-permission requirement.

## How it fits together: a triage workflow

```mermaid title="From symptom to profile"
flowchart TD
    A["Symptom: slow or overloaded service"] --> B{"Process CPU high?"}
    B -->|yes| C["top -H plus jstack: which threads?"]
    C --> D["CPU profile: async-profiler -e cpu or JFR"]
    B -->|no| E{"GC time high in jstat?"}
    E -->|yes| F["Allocation profile and GC logs"]
    E -->|no| G["Thread dumps and wall-clock or lock profile"]
    D --> H["Fix widest frame, re-profile"]
    F --> H
    G --> H
```

The workflow starts with the cheapest tools. `jcmd`, `jstat` and a couple of thread dumps take a minute and narrow the question to "CPU", "memory" or "waiting". Only then do you choose a profiling mode, record for a bounded time under real load, change one thing, and record again to confirm.

## In real systems

Teams that handle production incidents well usually have profiling prepared before they need it. A common setup is a continuous JFR recording with `default` settings and a rolling `maxage`, plus a runbook entry with the exact `jcmd JFR.dump` command for the container platform. Some organisations go further with **continuous profiling** services (open-source options include Pyroscope and Parca; most observability vendors offer one) that run a sampler on every instance and store flame graphs over time, so a regression after a deploy can be compared directly with last week's profile.

Profiles become far easier to read when threads have meaningful names. Executors created with a named `ThreadFactory` (`order-consumer-3` rather than `pool-7-thread-3`) let you filter flame graphs and thread dumps to the component you care about. Correlate the profile's time window with metrics — request rate, latency percentiles, GC time — so you know the profile covers the bad period.

Security policy matters too. Attaching to a production process needs shell access as the service user; `perf_events` may be disabled by the platform. Agree in advance which tools are allowed, or profile a canary instance that receives a slice of real traffic.

## Trade-offs and alternatives

| Tool | Strengths | Limits |
|---|---|---|
| JFR + JMC | Built into the JDK, many event types, always-on capable, custom events | Java-level view; native frames limited; JMC is a separate download |
| async-profiler | No safepoint bias, native and kernel frames, excellent flame graphs | Extra binary; Linux and macOS only; `perf_events` may be restricted |
| jcmd / jstat / jstack | Zero setup, seconds to run, always available in a JDK | Snapshots and counters, not attribution of cost to code |
| VisualVM | Friendly GUI for local work | Sampler is safepoint-biased; awkward for remote production use |
| Distributed tracing | Shows time across services and external calls | Does not show which code inside a service is slow |

Profiling is the wrong first tool when the slowness is outside the JVM — a slow downstream service, network latency, a database lock. A wall-clock profile will show threads waiting in socket reads, but tracing and database diagnostics explain *why*. For comparing two implementations of a small piece of code, a controlled microbenchmark ([[c2-jmh-warmup]]) is more appropriate than a production profile.

## Common mistakes

**Profiling an idle or warming-up JVM.** The first minute after start-up is dominated by class loading and the interpreter; the JIT has not compiled the hot paths yet. Profile after warm-up and under load.

**Using CPU mode for a latency problem.** If requests are slow because they wait on a connection pool, CPU samples never see the waiting. Switch to wall-clock or lock profiling, or take thread dumps.

**Reading flame-graph x-position as time.** Left-to-right order is alphabetical. Width is the only quantity.

**Optimising the tallest tower instead of the widest.** Deep stacks are normal in frameworks such as Spring. What matters is width, especially at the top edge.

**Trusting one short profile.** A 10-second profile can miss a periodic job that runs every minute. Record long enough to cover the behaviour, and repeat after the fix.

**Forgetting that `GC.class_histogram` and heap dumps pause the JVM.** They trigger full collections. Use them deliberately, ideally on an instance taken out of the load balancer.

**Attaching as the wrong user.** `jcmd`, `jstack` and async-profiler fail with attach errors if you are not the same user as the JVM. In containers, run the tool inside the container (`kubectl exec`) as the application user.

## Interview perspective

"How would you find a CPU hotspot in production?" A strong answer starts with confirmation (`top`, `jstat`, metrics), then names a low-overhead sampling profiler — async-profiler or JFR — runs it for a bounded time under real load, reads the flame graph by width, fixes the widest frame and re-profiles. Mentioning that thread IDs from `top -H` can be matched to `nid` values in `jstack` shows hands-on experience.

"What is the difference between CPU and wall-clock profiling?" CPU profiling samples only threads on a CPU and finds compute hotspots; wall-clock samples all threads and shows where elapsed time goes, including waiting. Use wall-clock for latency, CPU for throughput and high CPU.

"Why are some profilers inaccurate?" Explain safepoint bias: samples taken only at safepoints land after the hot code, not in it. JFR and async-profiler avoid this. Interviewers also like hearing that profiling is statistical — more samples, more confidence — and that sampling overhead is low but not zero.

"JFR or async-profiler?" Both are good answers if justified: JFR for built-in, always-on, multi-event recordings analysed in JMC; async-profiler for native frames and flame graphs.

```quiz
Q: A service's requests take 900 ms, but process CPU usage is 5%. A CPU flame graph shows almost nothing in the request handler. What is the most likely explanation?
- [ ] The profiler is broken because flame graphs always show request handlers
- [x] The threads spend most of their time waiting, and CPU profiling only samples threads that are running on a core
- [ ] The JIT compiler has removed the request handler code
- [ ] Flame graphs only show GC threads at low CPU
> CPU sampling triggers on consumed CPU time, so a thread blocked on a socket or lock is never sampled. Low CPU with high latency points to waiting; a wall-clock profile, lock profile or thread dumps will show where. The JIT inlines code but does not make real work disappear from a profile.
```

```quiz
Q: In a flame graph, frame `parseRows` is wide and its top edge is flat with nothing above it. What does that tell you?
- [ ] `parseRows` ran first in time
- [ ] `parseRows` was called the most times
- [x] A large share of samples were inside `parseRows`'s own code rather than in methods it called
- [ ] `parseRows` allocates the most memory
> Width is the share of samples containing the frame; a flat top means no callee frames sit above it, so the CPU was executing that method itself. Horizontal position is alphabetical, not chronological, and sample counts measure time rather than call counts. Allocation only appears in an allocation-mode profile.
```

```quiz
Q: You need to record a running production JVM for 60 seconds without restarting it and analyse the result in JDK Mission Control. Which command fits?
- [ ] `jstat -gcutil <pid> 60000`
- [ ] `jstack -l <pid> > rec.jfr`
- [x] `jcmd <pid> JFR.start duration=60s filename=rec.jfr`
- [ ] `java -XX:StartFlightRecording -jar app.jar`
> `jcmd` can start a Flight Recorder recording on a live JVM, and the `.jfr` file opens in JMC. `-XX:StartFlightRecording` only works at JVM start-up, `jstat` prints counters, and `jstack` writes a text thread dump, not a recording.
```

## Practice

1. Write a small program with two methods: one that concatenates strings in a loop with `+` and one that uses a `StringBuilder`. Run it for a minute under JFR with `settings=profile` and use `jfr view hot-methods` (JDK 21+) or JMC to compare where the samples land.
2. Run the same program under `jstat -gcutil <pid> 1000`. Which columns change fastest, and how does the allocation-heavy method affect `YGC`?
3. Start a program that deliberately deadlocks two threads, take a thread dump with `jcmd <pid> Thread.print`, and find the deadlock report at the end.
4. On Linux, use `top -H -p <pid>` to find the busiest thread of a CPU-bound program and locate it in `jstack` output by converting its thread ID to hexadecimal.
5. Given a flame graph where GC threads occupy 40% of a CPU profile, write down which profile you would take next and why.

## Quick revision {#quick-revision}

- Profiling attributes CPU time, allocations and waiting to specific code paths; measure before and after every optimisation.
- Sampling profilers record stack traces periodically; cost is low and results are statistical. Instrumentation is exact but distorts small hot methods.
- Modes: CPU (on-core time), wall-clock (all elapsed time, including waits), allocation (bytes by call site), lock (contended waits).
- Safepoint bias: profilers that sample only at safepoints misattribute time. JFR and async-profiler avoid it.
- JFR: built into OpenJDK 11+ (and 8u262+); events written to binary `.jfr` files; `default.jfc` for always-on (about 1% overhead), `profile.jfc` for investigations (about 2%).
- `jcmd <pid> JFR.start/JFR.dump/JFR.stop`; `-XX:StartFlightRecording` at start-up; continuous recording with `maxage`/`maxsize`.
- JMC analyses recordings (separate download); `jfr summary`, `jfr print`, and `jfr view` (JDK 21+) work in a terminal. Custom events extend `jdk.jfr.Event`.
- async-profiler: `asprof -d 30 -e cpu|wall|alloc|lock -f out.html <pid>`; uses `perf_events` plus `AsyncGetCallTrace`; shows native and kernel frames.
- Flame graph: width = samples including callees; y = stack depth; x-order alphabetical; flat wide tops are self time.
- `jcmd` replaces most old tools; `jstat -gcutil` shows heap occupancy and GC counts over time; `jstack`/`Thread.print` produce thread dumps.
- Tools attach as the same OS user; heap histograms and dumps trigger full GCs.

## Key takeaways {#key-takeaways}

- Never optimise from intuition: profile under realistic load, fix the widest frame, and profile again to prove the improvement.
- Pick the profiling mode from the symptom: CPU for busy processes, wall-clock or lock for slow but idle ones, allocation for GC pressure.
- JFR is the always-available, low-overhead recorder in every modern JDK; JMC and the `jfr` tool turn its events into answers.
- async-profiler gives bias-free CPU, allocation and lock flame graphs that include JVM-internal and native code.
- `jcmd`, `jstat` and `jstack` are the one-minute triage kit that tells you which deeper tool to use.
