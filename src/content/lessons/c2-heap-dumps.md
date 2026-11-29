---
summary: Heap dumps, thread dumps and GC logs are the three snapshots that explain a misbehaving JVM after the fact — what is filling memory, what every thread is doing, and how the garbage collector has been coping. You will learn how to capture each one safely, how to read them, and how dominator trees and retained size turn a multi-gigabyte heap dump into a single answer.
difficulty: advanced
minutes: 60
objectives:
  - Capture heap dumps manually and automatically on OutOfMemoryError, and explain their cost
  - Distinguish shallow size from retained size and use the dominator tree to find what holds memory
  - Take and read thread dumps, including thread states, lock owners and deadlock reports
  - Configure Unified JVM Logging for GC and read pause, heap-occupancy and cause information
  - Choose which artefact to collect for a given production symptom
---

## Introduction

A Java service crashes at 3 a.m. with `java.lang.OutOfMemoryError: Java heap space`. Another one stops answering requests while its process stays alive and CPU sits at zero. A third gets slower every hour until it is restarted. Logs from the application usually say nothing useful about any of these, because the problem is not in what the code reported — it is in the state of the JVM itself.

The JVM can export that state in three forms. A **heap dump** is a snapshot of every object on the Java heap and the references between them, written to a file (usually in HPROF format). A **thread dump** is a text listing of every thread's stack trace, state and held locks at one instant. **GC logs** are a running record, written by the JVM, of every garbage collection: when it happened, why, how long it paused the application and how much memory it reclaimed.

Each answers a different question. Heap dumps answer "what is using the memory, and who is keeping it alive?" Thread dumps answer "what is every thread doing right now, and who is waiting for whom?" GC logs answer "how has memory behaved over time, and how much has collection cost us?" Knowing which to capture, how to capture it without making things worse, and how to read it is a core production skill for any Java backend engineer.

## Before you start

- **The heap and object reachability** — a heap dump is a graph of reachable objects starting from GC roots. See [[c2-heap-area]] and [[c2-gc-reachability]].
- **Garbage collection and generations** — GC logs describe young, mixed and full collections. See [[c2-garbage-collection]], [[c2-gc-generations]] and [[c2-minor-major-full]].
- **Memory leaks and OutOfMemoryError** — heap dumps are the main tool for diagnosing them. See [[c2-memory-leaks]] and [[c2-oome-heap]].
- **Thread states and monitors** — thread dumps report `BLOCKED`, `WAITING` and lock ownership. See [[c3-thread-states]] and [[c3-monitor-lock]].
- **The diagnostic tools** — `jcmd` and `jstack` are introduced in [[c2-jcmd-jstat]].

## The intuition: three kinds of evidence

Think of investigating a warehouse that keeps running out of space. A heap dump is a complete inventory taken at one moment: every box, its size, and which box is stacked on or tied to which. A thread dump is a photograph of every worker at that moment: who is carrying what, who is standing at a locked door, and who holds the key. GC logs are the cleaning crew's diary: each time they cleared space, how long the warehouse was closed while they did it, and how full it was before and after.

The inventory is detailed but expensive to produce and only shows one instant. The photograph is cheap, but one photograph cannot tell you whether a worker is stuck or just paused for a second — you need several. The diary is cheap to keep all the time and shows trends, but says nothing about which boxes are the problem. Real investigations often use all three: GC logs show memory is not being reclaimed, a heap dump shows which objects are retained, and thread dumps show what the application was doing when it stalled.

## Capturing a heap dump

### Manually, from a running JVM

```bash title="Ways to write a heap dump"
# recommended: jcmd (dumps only live objects by default, forcing a full GC first)
jcmd 4321 GC.heap_dump /var/tmp/heap-$(date +%s).hprof

# include unreachable objects too (no GC first)
jcmd 4321 GC.heap_dump -all /var/tmp/heap-all.hprof

# older equivalent
jmap -dump:live,format=b,file=/var/tmp/heap.hprof 4321
```

Dumping only **live** objects means the JVM first runs a full collection and writes just the objects that are still reachable. That is usually what you want: garbage waiting to be collected is noise when you are hunting a leak. `-all` keeps unreachable objects, occasionally useful when investigating allocation patterns.

Programs can also dump themselves through `com.sun.management.HotSpotDiagnosticMXBean.dumpHeap(path, live)`, which some services expose behind an authenticated admin endpoint.

### Automatically, on OutOfMemoryError

The most valuable heap dump is the one taken at the moment of failure, and you will not be awake for it. Every production JVM should start with:

```bash title="Production start-up flags"
java -XX:+HeapDumpOnOutOfMemoryError \
     -XX:HeapDumpPath=/var/dumps/ \
     -XX:+ExitOnOutOfMemoryError \
     -jar app.jar
```

`HeapDumpOnOutOfMemoryError` writes an HPROF file the first time a Java-heap (or certain other) `OutOfMemoryError` is thrown. When `HeapDumpPath` is a directory, the file is named `java_pid<pid>.hprof`. `ExitOnOutOfMemoryError` (JDK 8u92+) then terminates the process so that an orchestrator such as Kubernetes restarts it, rather than leaving a half-broken JVM running. Make sure the dump directory is on a volume with free space at least the size of the heap and that it survives a container restart — a dump written to the container's ephemeral filesystem disappears with the container.

### What dumping costs

> [!WARNING] A heap dump stops the application
> Writing a heap dump is a stop-the-world operation: application threads are paused while the JVM walks the heap, and a live dump adds a full GC first. On a heap of tens of gigabytes this can take from seconds to minutes. The file is roughly the size of the used heap and contains every value in memory — passwords, tokens, personal data. Take the instance out of load balancing first, store dumps as sensitive data, and delete them when the investigation ends.

## Heap Dominators & Retained Size {#c2-heap-dump-analysis}

A heap dump of a production service may contain hundreds of millions of objects. Listing them is useless; you need a way to ask "which few objects are responsible for most of the memory?" The answer comes from two ideas — **retained size** and the **dominator tree** — implemented by heap-analysis tools such as **Eclipse Memory Analyzer (MAT)**, VisualVM and the IntelliJ IDEA profiler.

### Shallow size and retained size

The **shallow size** of an object is the memory the object itself occupies: its header plus its fields ([[c2-object-header]]). Reference fields count as the size of a pointer, not the size of what they point to. An `ArrayList` object has a shallow size of a couple of dozen bytes whether it holds zero elements or ten million, because its elements live in a separate `Object[]` array.

The **retained size** of an object is the total memory that would be freed if that object became unreachable — its own shallow size plus everything reachable *only* through it. It answers "how much memory is this object responsible for keeping alive?"

The word *only* is essential. Consider this small graph, where arrows are references:

```mermaid title="Retained size depends on exclusive paths"
flowchart LR
    R["GC root (static field)"] --> C["Cache (32 B)"]
    C --> M["HashMap (48 B)"]
    M --> E1["Entry 1 (2 KB)"]
    M --> E2["Entry 2 (2 KB)"]
    S["GC root (thread stack)"] --> E2
```

If `Cache` became unreachable, the `HashMap` and `Entry 1` would become garbage, but `Entry 2` would not, because the thread's stack still references it. So the retained size of `Cache` is 32 B + 48 B + 2 KB, not including `Entry 2`. Its shallow size is only 32 B. A class histogram sorted by shallow size would show millions of small `byte[]` or `String` objects and hide the single cache that keeps them all alive. Retained size points straight at the owner.

### Dominators and the dominator tree

Object X **dominates** object Y if every path from the GC roots to Y passes through X. In the graph above, `Cache` dominates `HashMap` and `Entry 1`, but not `Entry 2`, which can be reached from the thread stack without passing through `Cache`. The **immediate dominator** of Y is the closest such X.

If you draw each object under its immediate dominator, you get the **dominator tree**. Its key property is that the retained size of any object is exactly the sum of the shallow sizes of its subtree. Analysis tools compute the tree once (efficient algorithms exist, such as Lengauer–Tarjan) and then answer every retained-size question instantly. Objects that are reachable from several independent paths, like `Entry 2`, end up directly under the root of the tree, because no single object dominates them.

In MAT, the **Dominator Tree** view lists the top-level dominators sorted by retained heap. On a leaking heap, the first row typically shows something like a single `ConcurrentHashMap` retaining 70% of the heap. Expanding it shows what it contains; the **Path to GC Roots** query (excluding weak and soft references) shows the chain that keeps it alive — for example a `static` field in a class, held by a thread-local, held by a pooled thread.

### A diagnosis walkthrough

A service fails with `OutOfMemoryError: Java heap space` after running for about a day. The automatically written dump is 3.8 GB. In MAT:

1. The **Leak Suspects** report runs automatically. It reports that one instance of `com.example.SessionRegistry` retains 2.9 GB (76% of the heap), and that the memory accumulates in an instance of `java.util.HashMap$Node[]`.
2. The **Histogram** sorted by retained size confirms it: 1.4 million `UserSession` objects, each retaining around 2 KB through a `byte[]` buffer.
3. **Path to GC Roots** from the `SessionRegistry` shows `SessionRegistry.INSTANCE` — a `static` field — holding the map. No code path ever removes sessions on logout or timeout.

The fix is not a larger heap; it is an eviction policy (a bounded cache with expiry) or removal on logout. A second dump after the fix, or a comparison of histograms from two dumps taken an hour apart, verifies that `UserSession` counts stay flat. MAT's "compare to another heap dump" feature does this directly. The broader catalogue of leak patterns — static collections, listeners never unregistered, `ThreadLocal`s on pooled threads, class-loader leaks — is in [[c2-retention-leaks]].

### Reading histograms without a full dump

A full dump is heavy. A **class histogram** — a count and total shallow size of live objects per class — is far cheaper and often enough to spot a growing class:

```bash title="Live-object histogram"
jcmd 4321 GC.class_histogram | head -12
```

```text
 num     #instances         #bytes  class name (module)
-------------------------------------------------------
   1:       1406112     2879717376  [B (java.base@21)
   2:       1406001       45000032  com.example.UserSession
   3:         98213        3142816  java.lang.String (java.base@21)
```

(Illustrative output.) `[B` is the JVM's internal name for `byte[]`, `[C` for `char[]`, `[Ljava.lang.Object;` for `Object[]`. Taking two histograms some minutes apart and comparing counts per class is a quick leak test. The histogram triggers a full GC, so it pauses the JVM, but far more briefly than a dump.

### Pitfalls in heap analysis

Retained size of very common objects (for example a `Class` object or a class loader) can look enormous because they dominate everything static in a framework; that is not necessarily a leak. Soft and weak references can make a heap look full when the memory is actually reclaimable — exclude them when computing paths to GC roots. Opening a large dump needs memory too: MAT typically needs a heap of a similar order to the dump size, so analyse big dumps on a machine with enough RAM, or use MAT's headless `ParseHeapDump.sh` script on a server to produce reports.

## Thread Dumps {#c2-thread-dumps}

A **thread dump** is a text snapshot of every thread in the JVM at one instant: its name, its state, its stack trace, and the locks it holds or is waiting for. It is the first thing to collect when a Java service hangs, slows down or burns CPU, because it shows exactly what the code is doing — not what the logs claim it is doing.

### Capturing one

```bash title="Thread dump commands"
jcmd 4321 Thread.print -l > dump-1.txt     # -l adds java.util.concurrent lock info
jstack -l 4321 > dump-1.txt                # same content
kill -3 4321                               # SIGQUIT: JVM prints the dump to its own stdout
```

`kill -3` is useful when no JDK tools are present: the JVM writes the dump to its standard output, which in a container usually means the container log. Thread dumps do pause the JVM at a safepoint, but only for milliseconds to tens of milliseconds even with thousands of threads, so they are safe to take repeatedly in production.

For applications with many **virtual threads** (JDK 21+), the classic dump shows only platform threads, including the carrier threads that run virtual threads. `jcmd <pid> Thread.dump_to_file -format=json /tmp/threads.json` writes a dump that includes virtual threads as well.

### Reading a thread entry

A single entry looks like this (formats vary slightly between JDK versions):

```text
"http-nio-8080-exec-7" #41 daemon prio=5 os_prio=31 cpu=812.44ms elapsed=3605.12s tid=0x00007f8a1c0a3000 nid=0x6a03 waiting for monitor entry  [0x000070000d2f1000]
   java.lang.Thread.State: BLOCKED (on object monitor)
        at com.example.InventoryService.reserve(InventoryService.java:58)
        - waiting to lock <0x00000007d5a1b2c8> (a java.lang.Object)
        at com.example.OrderController.place(OrderController.java:31)
        ...
```

The first line gives the thread name (the single most useful field, if threads are named well), whether it is a daemon thread, CPU time used, the JVM's internal thread address (`tid`) and the operating-system thread ID in hexadecimal (`nid`). The state line follows, then the stack from the current method downwards. Lines starting with `-` describe locks: `locked <addr>` means this thread holds that monitor; `waiting to lock <addr>` means it is trying to get it; `parking to wait for <addr>` means it is parked on a `java.util.concurrent` lock or condition. Searching the dump for the same address shows which thread owns the lock.

### Thread states and what they really mean

| State | Meaning | Common cause |
|---|---|---|
| `RUNNABLE` | Running, or ready to run, from the JVM's point of view | Computing — or blocked in native I/O such as a socket read |
| `BLOCKED` | Waiting to enter a `synchronized` block or method held by another thread | Monitor contention |
| `WAITING` | Waiting indefinitely for another thread to act | `Object.wait()`, `LockSupport.park()`, `Thread.join()`, idle pool threads on `take()` |
| `TIMED_WAITING` | Same, with a timeout | `Thread.sleep`, `wait(ms)`, `poll(timeout)` |

The trap is `RUNNABLE`. A thread inside `SocketInputStream.read` or `sun.nio.ch.Net.poll` is reported as `RUNNABLE` because, from the JVM's view, it is executing native code. It is actually waiting for the network and using no CPU. So "200 threads RUNNABLE" does not mean 200 threads are burning CPU. Look at the top frame. Equally, `WAITING` on a queue's `take()` is how an idle worker looks; it is healthy, not stuck.

### Deadlocks

When threads wait for each other's monitors in a cycle, the JVM detects it and appends a report to the thread dump, headed `Found one Java-level deadlock:`, listing each thread, the lock it waits for and the thread that holds it. The same detection is available programmatically through `ThreadMXBean`:

```java title="DeadlockDemo.java"
import java.lang.management.*;
import java.util.concurrent.CountDownLatch;

public class DeadlockDemo {
    static final Object A = new Object();
    static final Object B = new Object();

    public static void main(String[] args) throws Exception {
        CountDownLatch bothHoldOne = new CountDownLatch(2);
        Thread t1 = new Thread(() -> lock(A, B, bothHoldOne), "transfer-1");
        Thread t2 = new Thread(() -> lock(B, A, bothHoldOne), "transfer-2");
        t1.setDaemon(true);
        t2.setDaemon(true);   // let the JVM exit even though they never finish
        t1.start();
        t2.start();
        Thread.sleep(500);    // give both threads time to block on the second lock

        ThreadMXBean mx = ManagementFactory.getThreadMXBean();
        long[] ids = mx.findDeadlockedThreads();
        System.out.println("deadlocked threads: " + (ids == null ? 0 : ids.length));
        for (ThreadInfo info : mx.getThreadInfo(ids)) {
            System.out.println(info.getThreadName() + " is " + info.getThreadState()
                    + ", waiting for lock held by " + info.getLockOwnerName());
        }
    }

    static void lock(Object first, Object second, CountDownLatch latch) {
        synchronized (first) {
            latch.countDown();
            try { latch.await(); } catch (InterruptedException e) { return; }
            synchronized (second) {
                System.out.println("never printed");
            }
        }
    }
}
```

```output
deadlocked threads: 2
transfer-1 is BLOCKED, waiting for lock held by transfer-2
transfer-2 is BLOCKED, waiting for lock held by transfer-1
```

The latch guarantees each thread holds its first lock before either tries its second, so the deadlock happens every time; the order of the two lines can differ between runs. `transfer-1` holds `A` and wants `B`; `transfer-2` holds `B` and wants `A`. Neither can proceed. Running `jstack` against this program while it sleeps would show both threads `BLOCKED` and the deadlock section at the end. The fix is a consistent lock order ([[c3-lock-ordering]]); restarting only resets the clock until the next time.

The built-in detector finds cycles of monitors and `java.util.concurrent` ownable synchronizers such as `ReentrantLock`. It does not find "soft" hangs — every thread waiting on a connection pool that is empty, or a thread waiting forever on a `Future` that nobody will complete. Those show up as many threads `WAITING` or `TIMED_WAITING` at the same frame. Deadlock theory is covered in [[c3-deadlocks]] and [[c3-deadlock-detection]].

### Why take several dumps

One dump is one instant. A thread seen inside a slow method might have entered it a microsecond ago. Take **three to five dumps, a few seconds apart**, and compare. Threads in the same frame, with the same lock, across all dumps, are stuck. Threads whose stacks change are working. A single dump that happens to coincide with a GC pause can make everything look frozen; a series rules that out. Tools such as fastThread, TDA (Thread Dump Analyzer) and IntelliJ's thread-dump viewer group identical stacks, which makes "180 threads all waiting on `HikariPool.getConnection`" jump out.

## Unified GC Logs {#c2-gc-logs}

**GC logs** are the JVM's own record of garbage collection. Since JDK 9 they are produced by **Unified JVM Logging** (JEP 158 and JEP 271), a single logging framework configured with the `-Xlog` option, which replaced the older collection of flags such as `-XX:+PrintGCDetails` and `-Xloggc`. The old flags are gone or mapped to `-Xlog` in modern JDKs, so any article recommending `PrintGCDateStamps` is describing Java 8.

GC logging is cheap — a few lines per collection, written asynchronously or with negligible overhead — and it is the only artefact that shows memory behaviour over hours or days. It is common practice to keep it on in production permanently.

### The -Xlog syntax

The general form is `-Xlog:<tags>[=level]:<output>:<decorators>:<output-options>`.

- **Tags** select which subsystem logs: `gc` for one summary line per collection, `gc*` for every tag set that starts with `gc` (phases, heap, ergonomics, and so on), `safepoint` for safepoint pauses.
- **Level** is `error`, `warning`, `info`, `debug` or `trace`; `info` is the default.
- **Output** is `stdout`, `stderr` or `file=<path>`.
- **Decorators** prefix each line: `uptime` (seconds since start), `time` (wall-clock date), `level`, `tags`, `pid` and more.
- **Output options** control rotation: `filecount=` and `filesize=`.

```bash title="A sensible production setting"
java -Xlog:gc*,safepoint:file=/var/log/app/gc-%p-%t.log:time,uptime,level,tags:filecount=5,filesize=20m \
     -jar app.jar
```

`%p` and `%t` in the file name expand to the process ID and start time, so restarts do not overwrite the previous log. Rotation keeps disk use bounded. Remember to quote the argument in shells such as zsh, where `*` would otherwise be treated as a glob.

### Reading the log

Running a small program that allocates 64 KB arrays in a loop with `-Xmx64m -Xlog:gc` on JDK 26 with the default G1 collector prints lines like these:

```text
[0.003s][info][gc] Using G1
[0.014s][info][gc] GC(0) Pause Young (Normal) (G1 Evacuation Pause) 5M->1M(10M) 0.298ms
[0.015s][info][gc] GC(1) Pause Young (Normal) (G1 Evacuation Pause) 4M->1M(10M) 0.164ms
[0.015s][info][gc] GC(2) Pause Young (Normal) (G1 Evacuation Pause) 4M->2M(30M) 0.209ms
[0.017s][info][gc] GC(3) Pause Young (Normal) (G1 Evacuation Pause) 19M->3M(30M) 0.300ms
```

Read one line from left to right: `[0.014s]` is uptime; `GC(0)` is the collection number, which ties together all the detail lines of one collection when you log with `gc*`; `Pause Young (Normal)` is the kind of pause; `(G1 Evacuation Pause)` is the **cause** — here, the young generation filled up; `5M->1M(10M)` means heap usage was 5 MB before and 1 MB after, with 10 MB currently committed; `0.298ms` is how long the application was stopped. Between `GC(1)` and `GC(2)` the committed heap grew from 10 MB to 30 MB, because the JVM expanded the heap towards `-Xmx` when it found collections too frequent ([[c2-xms-xmx]]).

Other entries you will meet with G1 include `Pause Young (Concurrent Start)` (a young pause that also starts concurrent marking of the old generation), `Pause Remark` and `Pause Cleanup` (short pauses during the concurrent cycle), `Pause Young (Mixed)` (collects young regions plus some old regions), and `Pause Full (Allocation Failure)` or `Pause Full (G1 Compaction Pause)` — a full, single-pass stop-the-world collection of the whole heap. ZGC logs `Garbage Collection (Allocation Rate)` and similar cycle summaries; its pauses are sub-millisecond and most work is concurrent. The collectors themselves are compared in [[c2-gc-collectors]].

### What to look for

The log answers specific questions:

- **Pause times**: are any pauses longer than the latency budget? Long young pauses suggest too large a young generation or too much surviving data; full GCs are the real problem with G1.
- **Post-GC occupancy trend**: the "after" number of each collection is the live data set. If it climbs steadily over hours — 1.2 GB, 1.5 GB, 1.9 GB after successive mixed or full collections — the application is retaining more and more objects. That is a leak, or a working set that has outgrown the heap. Capture a heap dump.
- **Frequency and GC overhead**: total pause time divided by elapsed time. More than a few per cent in a latency-sensitive service is worth investigating; very frequent young collections mean a high allocation rate, which an allocation profile ([[c2-async-profiler]]) can attribute to code.
- **Causes**: `Allocation Failure`, `Humongous Allocation` (G1 objects larger than half a region, often huge arrays), `Metadata GC Threshold` (Metaspace filling, see [[c2-metaspace]]), `System.gc()` (explicit calls, frequently from libraries).

Text logs are hard to read at scale, so most teams load them into a GC log analyser — GCViewer and GCeasy are common choices — which charts pause times, heap after GC, and allocation rate over time.

> [!TIP] Logs, dump, threads — in that order
> When memory looks wrong, start with GC logs: they are already on disk and show whether the live set is growing. If it is, take a heap dump to see what it is. If the service hangs instead, take a series of thread dumps. Each step is more expensive than the last, so let the cheap evidence decide whether you need the expensive one.

## In real systems

Production Java services typically ship with the same small set of flags: `-XX:+HeapDumpOnOutOfMemoryError` with a persistent `HeapDumpPath`, `-XX:+ExitOnOutOfMemoryError`, and rotating `-Xlog:gc*` to a file collected by the log pipeline. Kubernetes deployments often mount a dedicated volume for dumps and add a `preStop` hook or sidecar that uploads `.hprof` files to object storage before the pod is recycled.

For hangs, mature teams automate thread dumps: an alert on request latency or on thread-pool saturation triggers a script that runs `jcmd Thread.print` three times at five-second intervals and attaches the output to the incident, with rate limits so an alert storm does not itself overload the service. Well-named threads (`kafka-consumer-orders-2`, `http-nio-8080-exec-17`) make those dumps readable at a glance.

Because heap dumps contain everything in memory, many organisations treat them like production database exports: restricted storage, access logging, short retention. Some disable `HeapDumpOnOutOfMemoryError` in highly regulated environments and rely on class histograms and JFR's `OldObjectSample` event, which records sampled long-lived objects and their paths to GC roots without a full dump.

## Trade-offs and alternatives

| Artefact | Cost to capture | Shows | Does not show |
|---|---|---|---|
| Heap dump | Seconds to minutes of pause; file as large as the heap; sensitive | Every live object, references, retained sizes | Behaviour over time; which code allocated objects |
| Class histogram | Full GC pause; tiny output | Instance counts and shallow sizes by class | Who retains the objects |
| Thread dump | Milliseconds; small text file | Stacks, states, locks, deadlocks | Memory; history (needs a series) |
| GC log | Negligible, continuous | Pauses, causes, heap trend, allocation rate | Which objects or code are responsible |
| JFR recording | About 1–2% while running | Allocation sites, lock waits, GC, old-object samples | A full object graph |

The main alternative to heap dumps for leak hunting is JFR with the `OldObjectSample` event, or async-profiler's allocation and live-object modes, which are lighter but statistical. For hangs, JFR's `jdk.ThreadPark` and `jdk.JavaMonitorEnter` events give timed history of waits that a dump cannot.

## Common mistakes

**Raising `-Xmx` to "fix" a leak.** A larger heap only delays the `OutOfMemoryError`. If post-GC occupancy keeps rising, find the retainer in a heap dump.

**Sorting a histogram by shallow size and blaming `byte[]`.** Primitive arrays are almost always the leaves. Use retained size and the dominator tree to find the object that owns them.

**Writing dumps to ephemeral container storage.** The pod restarts and the evidence vanishes. Mount a persistent volume or upload the file.

**Taking a single thread dump and declaring a hang.** One snapshot cannot distinguish stuck from busy. Take a series.

**Treating `RUNNABLE` as "using CPU".** Native socket reads report `RUNNABLE`. Check the top frame, or compare with per-thread CPU from `top -H`.

**Increasing the thread pool when all threads are `BLOCKED` on the same lock.** More threads only lengthen the queue at that lock. Reduce the work done while holding it.

**Using Java 8 GC flags on modern JDKs.** `-XX:+PrintGCDetails` and `-Xloggc` are obsolete; use `-Xlog:gc*`.

## Interview perspective

"Your service throws `OutOfMemoryError` in production. What do you do?" A good answer: confirm the OOM type from the message (heap, Metaspace, direct memory — see [[c2-runtime-errors]]); check GC logs for a rising post-GC baseline; analyse the automatically captured heap dump in MAT using the dominator tree and paths to GC roots; fix the retention; verify with a second dump or flat histograms. Mentioning `HeapDumpOnOutOfMemoryError` set up in advance, and that dumps pause the JVM and contain sensitive data, signals production experience.

"What is the difference between shallow and retained size?" Shallow is the object itself; retained is what would be freed if it became unreachable, computed from the dominator tree. Follow-up: "Why can retained size be smaller than everything reachable from an object?" Because objects also reachable by another path are not exclusively retained.

"How do you diagnose a hung service?" Several thread dumps a few seconds apart; look for threads stuck at the same frame, `BLOCKED` threads and their lock owner, and the JVM's deadlock report; correlate with pool metrics. "Why several?" To separate stuck from momentarily paused.

"How do you read a G1 GC log line?" Explain pause type, cause, before→after(committed), and pause duration, and what a rising "after" value implies.

```quiz
Q: In a heap dump, a `Registry` object has a shallow size of 24 bytes and a retained size of 1.8 GB. What does that mean?
- [ ] The object is corrupted, because shallow and retained size should be equal
- [ ] The `Registry` object itself occupies 1.8 GB
- [x] About 1.8 GB of objects are reachable only through `Registry` and would be freed if it became unreachable
- [ ] 1.8 GB of objects reference `Registry`
> Shallow size counts only the object's header and fields; retained size adds everything it exclusively keeps alive, i.e. its subtree in the dominator tree. A small object that holds a huge map is the classic leak owner. Retained size is about what an object references, not what references it.
```

```quiz
Q: Three thread dumps taken five seconds apart show 150 request threads, all `TIMED_WAITING` in `HikariPool.getConnection`. The JVM reports no deadlock. What is the most reasonable conclusion?
- [ ] The JVM's deadlock detector is broken
- [ ] The threads are consuming CPU while waiting
- [x] The threads are starved for database connections — the pool is exhausted, perhaps by slow queries or leaked connections
- [ ] Increasing the HTTP thread pool to 300 will fix it
> The deadlock detector finds lock cycles; waiting for a resource that is in short supply is not a cycle, so it reports nothing. Waiting threads use no CPU. More request threads would only queue more callers at the same empty pool; the fix is to find why connections are held so long or not returned.
```

```quiz
Q: A GC log shows `Pause Young (Normal) (G1 Evacuation Pause) 812M->790M(1024M) 45.1ms`, and over several hours the value after `->` keeps rising. What should you do next?
- [ ] Nothing — young pauses are always harmless
- [x] Suspect growing retained data (a leak or an outgrown working set) and capture a heap dump to see what is retained
- [ ] Switch off GC logging because it is causing the pauses
- [ ] Add `-XX:+PrintGCDetails` to get more information
> The after-GC figure approximates live data; if it climbs steadily, objects are being kept alive, and a heap dump shows which ones. GC logging is very cheap and does not cause pauses. `PrintGCDetails` is a Java 8 flag; modern JDKs use `-Xlog:gc*`.
```

## Practice

1. Write a program that adds 1 MB arrays to a static `List` in a loop. Run it with `-Xmx128m -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=/tmp/` and open the dump in MAT or VisualVM. Find the list in the dominator tree and its path to GC roots.
2. Run the same program with `-Xlog:gc` and describe how the post-GC numbers change before the failure.
3. Modify `DeadlockDemo` so both threads acquire the locks in the same order, and confirm `findDeadlockedThreads()` returns `null`.
4. Take three thread dumps of a running Spring Boot application under light load. Which threads are `WAITING`, and why is that healthy?
5. Draw the dominator tree for a graph where two caches both reference the same 10 MB array, and give each cache's retained size.

## Quick revision {#quick-revision}

- Heap dump: snapshot of all objects and references (HPROF). `jcmd <pid> GC.heap_dump file` (live objects, full GC first); `-all` keeps garbage.
- Production flags: `-XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=<persistent dir> -XX:+ExitOnOutOfMemoryError`.
- Dumps pause the JVM (seconds to minutes), are as large as the used heap, and contain sensitive data.
- Shallow size = object header + fields. Retained size = memory freed if the object became unreachable.
- X dominates Y if every root path to Y passes through X; retained size = sum of the object's dominator subtree.
- MAT: Leak Suspects, Dominator Tree, Histogram by retained size, Path to GC Roots (exclude weak/soft), dump comparison.
- `GC.class_histogram`: cheap per-class counts; compare two over time.
- Thread dump: `jcmd <pid> Thread.print -l`, `jstack -l`, `kill -3`; millisecond pause; virtual threads via `Thread.dump_to_file`.
- States: `BLOCKED` = waiting for a monitor; `WAITING`/`TIMED_WAITING` = park/wait/sleep; `RUNNABLE` includes native I/O waits.
- JVM reports `Found one Java-level deadlock`; take 3–5 dumps seconds apart.
- GC logs: `-Xlog:gc*:file=gc-%p-%t.log:time,uptime,level,tags:filecount=5,filesize=20m` (JDK 9+).
- Line: uptime, GC id, pause type, cause, before→after(committed), duration. Rising after-GC baseline means retained data growth.

## Key takeaways {#key-takeaways}

- Heap dumps, thread dumps and GC logs answer different questions — memory contents, thread activity, and memory behaviour over time — so choose the artefact from the symptom.
- Configure automatic heap dumps and rotating GC logs before you need them; the evidence from the moment of failure is the most valuable.
- Retained size and the dominator tree turn a huge heap dump into the one object responsible; shallow-size histograms point at leaves.
- Thread dumps need to be read with care: take several, check lock owners, and do not mistake `RUNNABLE` native I/O for CPU use.
- A steadily rising post-GC heap in the logs is the signal to capture a heap dump; a bigger heap is not a fix.
