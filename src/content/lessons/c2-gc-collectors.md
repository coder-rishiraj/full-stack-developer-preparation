---
summary: HotSpot ships several garbage collectors that make different trade-offs between pause time, throughput and memory overhead. You will learn how Serial, Parallel, G1, ZGC and Shenandoah work, why CMS was removed, and how to choose and verify a collector for a real service.
difficulty: advanced
minutes: 50
objectives:
  - Explain the pause-time, throughput and footprint trade-off that separates the HotSpot collectors
  - Describe how Serial and Parallel GC collect the young and old generations with stop-the-world pauses
  - Trace a G1 young, mixed and concurrent-marking cycle over its region-based heap
  - Explain how ZGC and Shenandoah move objects while the application keeps running
  - Choose a collector for a given workload and verify which one a JVM is using
---

## Introduction

Every Java program allocates objects and never frees them by hand. Something has to find the objects that are no longer reachable and reclaim their memory. In HotSpot (the JVM inside OpenJDK, Oracle JDK, Temurin, Corretto and most other builds) that something is a **garbage collector (GC)**, and there is not just one. You pick one at startup with a flag, and the choice changes how long your application freezes, how much CPU it gives up to memory management, and how much extra memory it needs.

Why more than one? Because the goals conflict. A batch job that crunches data for an hour cares about total time: it does not mind a two-second freeze if the work finishes sooner. A trading API with a 10 ms latency budget cannot tolerate any freeze longer than a few milliseconds, and will happily spend extra CPU and memory to avoid one. A small container with one CPU and 512 MB cannot afford the bookkeeping that the low-latency collectors need. Each HotSpot collector is a different answer to this tension.

This lesson walks through the collectors in the order they were built, because each one exists to fix the weakness of the one before: **Serial**, **Parallel**, **G1**, **ZGC** and **Shenandoah**, plus **CMS**, which shaped the later designs and was removed in JDK 14.

## Before you start

- **Garbage collection basics** — reachability from GC roots and why unreachable objects are garbage. See [[c2-garbage-collection]] and [[c2-gc-reachability]].
- **GC algorithms** — mark-sweep, mark-compact and copying, which every collector here combines. See [[c2-gc-algorithms]] and [[c2-mark-sweep-compact]].
- **Generations** — young (eden and survivor spaces) and old generation, and minor versus major collections. See [[c2-gc-generations]] and [[c2-minor-major-full]].
- **Safepoints and barriers** helps for the concurrent collectors. See [[c2-safepoints]] and [[c2-write-barriers]].

## The three-way trade-off

Three numbers describe a collector's behaviour.

**Pause time (latency)** is how long application threads are stopped while the collector works. A pause in which every application thread is halted is called **stop-the-world (STW)**. A web request that arrives during a 300 ms pause waits 300 ms longer.

**Throughput** is the fraction of total CPU time spent running your code rather than collecting. A throughput of 99% means 1% of time went to GC.

**Footprint** is the extra memory the collector needs: headroom in the heap so it can keep running while the application allocates, plus its own data structures.

You can usually improve two at the cost of the third. Doing collection work concurrently (while application threads run) shortens pauses but costs throughput, because application threads now pay for **barriers** — small pieces of code the JIT inserts around reference reads or writes so the collector can track changes — and the GC threads compete for CPU. It also costs footprint, because the application keeps allocating during the cycle and needs room to do so. The phrase to remember is that low-latency collectors **trade CPU and memory for shorter pauses**. The lesson [[c2-pause-throughput]] develops this further.

| Collector | Default in | Pauses | Strength | Weakness |
|---|---|---|---|---|
| Serial | small machines (JDK 9+) | STW, single-threaded | tiny overhead | pauses grow with heap |
| Parallel | servers, JDK 5–8 | STW, multi-threaded | best throughput | long full pauses on big heaps |
| G1 | servers, JDK 9+ | short STW plus concurrent marking | balanced, pause goal | more barrier and memory overhead than Parallel |
| ZGC | — | sub-millisecond | pauses independent of heap size | more CPU and headroom |
| Shenandoah | — | very short | concurrent compaction | not in every JDK build |
| CMS | servers until JDK 9 | short STW plus concurrent sweep | low pauses for its era | fragmentation; removed in JDK 14 |

## Checking which collector a JVM is using

Before comparing collectors, it helps to see them. This program asks the JVM which collectors are active by listing the `GarbageCollectorMXBean`s from the `java.lang.management` API. Each collector registers one or more beans, named after the kind of collection they count.

```java title="WhichGc.java"
import java.lang.management.GarbageCollectorMXBean;
import java.lang.management.ManagementFactory;

public class WhichGc {
    public static void main(String[] args) {
        for (GarbageCollectorMXBean gc : ManagementFactory.getGarbageCollectorMXBeans()) {
            System.out.println(gc.getName() + " -> pools " + String.join(", ", gc.getMemoryPoolNames()));
        }
    }
}
```

Run it five times with a different selection flag each time. This is the output on OpenJDK 26 (compiled with `--release 21`); the names are the same on JDK 21 except where noted below.

```output
$ java -XX:+UseSerialGC WhichGc
Copy -> pools Eden Space, Survivor Space
MarkSweepCompact -> pools Eden Space, Survivor Space, Tenured Gen
$ java -XX:+UseParallelGC WhichGc
PS MarkSweep -> pools PS Eden Space, PS Survivor Space, PS Old Gen
PS Scavenge -> pools PS Eden Space, PS Survivor Space
$ java -XX:+UseG1GC WhichGc
G1 Young Generation -> pools G1 Eden Space, G1 Survivor Space, G1 Old Gen
G1 Concurrent GC -> pools G1 Old Gen
G1 Old Generation -> pools G1 Eden Space, G1 Survivor Space, G1 Old Gen
$ java -XX:+UseZGC WhichGc
ZGC Minor Cycles -> pools ZGC Young Generation, ZGC Old Generation
ZGC Minor Pauses -> pools ZGC Young Generation, ZGC Old Generation
ZGC Major Cycles -> pools ZGC Young Generation, ZGC Old Generation
ZGC Major Pauses -> pools ZGC Young Generation, ZGC Old Generation
$ java -XX:+UseShenandoahGC WhichGc
Shenandoah Pauses -> pools Shenandoah
Shenandoah Cycles -> pools Shenandoah
```

The names already reveal the designs. Serial has a copying young collector (`Copy`) and a mark-sweep-compact old collector. Parallel's beans are prefixed `PS` (Parallel Scavenge). G1 has a young collector, a counter for its concurrent cycle, and an "old generation" bean that only counts rare full collections. ZGC here is generational, with separate minor (young) and major (whole-heap) cycles. Shenandoah, in its default mode, has a single undivided heap pool. On JDK 21, `-XX:+UseZGC` alone selects the older non-generational ZGC, which reports `ZGC Cycles` and `ZGC Pauses`. In the browser runner, which is a different JVM, the output will differ; the command-line flags only apply to a HotSpot JVM you launch yourself.

If you pass no flag, HotSpot chooses for you using **ergonomics**: since JDK 9 it picks G1 on a "server-class machine" (at least 2 CPUs and at least 1792 MB of memory visible to the JVM) and Serial otherwise. That rule matters inside containers, where a pod limited to one CPU silently gets Serial GC. `java -Xlog:gc -version` prints the chosen collector on its first line, and `jcmd <pid> VM.flags` shows it for a running process (see [[c2-jcmd-jstat]]).

## Serial GC {#c2-serial-gc}

**Serial GC** is the simplest HotSpot collector: it does all garbage collection work on a single thread, and it stops every application thread while it does so. It is selected with `-XX:+UseSerialGC` and is the default when the JVM decides it is not on a server-class machine.

The heap is split into a **young generation** — **eden**, where new objects are allocated, and two **survivor spaces** — and an **old generation** (the "Tenured Gen" in the output above), which holds objects that have survived several collections.

A **minor collection** happens when eden fills. The collector stops the application, finds every live object in eden and the occupied survivor space by tracing from the GC roots plus any old-to-young references, and **copies** them into the empty survivor space (or into the old generation if they are old enough or do not fit). Then eden and the old survivor space are treated as empty, all at once. Copying costs time proportional to the *live* objects, not to the size of eden, which is why minor collections are cheap: most young objects are already dead (the weak generational hypothesis). To find old-to-young references without scanning the whole old generation, Serial uses a **card table**: the old generation is divided into 512-byte cards, and a write barrier marks a card dirty whenever a reference is stored into it. A minor collection only scans dirty cards.

A **major (full) collection** happens when the old generation fills. Serial runs a **mark-sweep-compact** over the whole heap: mark every reachable object, compute new addresses that slide live objects to the start of the space, update every reference, then move the objects. Compaction leaves one contiguous free block, so allocation stays a fast pointer bump, but the pause is proportional to the heap's live data. On a 200 MB heap that may be tens of milliseconds; on a 20 GB heap it could be many seconds.

```mermaid title="Serial GC: one GC thread, everything stopped"
sequenceDiagram
    participant App as Application threads
    participant GC as Single GC thread
    App->>App: allocate in eden
    App->>GC: eden full, stop the world
    GC->>GC: copy live young objects to survivor or old
    GC->>App: resume
    App->>App: allocate in eden
    App->>GC: old generation full, stop the world
    GC->>GC: mark, sweep and compact the whole heap
    GC->>App: resume
```

Serial's strength is that it has almost no overhead: no extra threads, no concurrent bookkeeping, a cheap write barrier. On one CPU, multiple GC threads would only take turns anyway. It is the right choice for small heaps (up to roughly a few hundred megabytes), single-CPU containers, command-line tools and short-lived processes. Its weakness is that pause time grows with the heap and cannot use extra cores.

> [!TIP] Small containers
> A microservice in a container limited to one CPU gets Serial GC by ergonomics. That is often fine. If its pauses are a problem, give the container a second CPU before switching to a concurrent collector that needs CPU it does not have.

## Parallel / Throughput GC {#c2-parallel-gc}

**Parallel GC**, also called the **throughput collector**, uses the same generational layout and the same stop-the-world algorithms as Serial, but runs them on many GC threads at once. It is selected with `-XX:+UseParallelGC` and was the default server collector from JDK 5 through JDK 8, which is why so much older production advice assumes it.

A minor collection divides the work of tracing and copying across threads. Each thread takes roots, copies the objects it reaches into survivor space, and **steals work** from other threads' queues when its own runs out, so that one thread with a huge object graph does not leave others idle. Each thread copies into its own private buffer (a PLAB, promotion-local allocation buffer) so they do not fight over a shared pointer. Full collections are also parallel: a parallel mark, then a parallel compaction that divides the heap into regions and slides each region's live objects. The number of threads is set by `-XX:ParallelGCThreads`, which defaults to the number of CPUs for up to 8 CPUs and about 5/8 of them beyond that.

The application is still completely stopped during every collection. What Parallel buys is that, given 8 cores, a pause takes roughly an eighth as long as Serial's, and nothing at all runs concurrently. There are no concurrent-marking barriers and no GC threads competing with the application between pauses, so the share of CPU left for your code is the highest of any HotSpot collector. That is the meaning of "throughput collector".

Parallel GC tunes itself toward goals rather than fixed sizes. `-XX:MaxGCPauseMillis=<n>` asks it to keep pauses under *n* milliseconds (no default goal), and `-XX:GCTimeRatio=<n>` sets the target ratio of application time to GC time as 1/(1+n); the default of 99 means "spend at most 1% of time in GC". The **adaptive size policy** grows or shrinks eden, survivors and the old generation between collections to meet those goals, pause goal first, throughput second, and footprint last.

It is the right choice for batch processing, data pipelines, offline analytics, build tools and any job measured by total completion time. It is a poor choice for interactive services with large heaps, because a full collection of a 16 GB old generation is still a multi-second stop-the-world pause however many threads share it.

> [!NOTE] Parallel versus ParallelOld
> JDK 6–8 had a separate `-XX:+UseParallelOldGC` flag for the parallel old-generation collector. It became the only option and the flag was deprecated in JDK 14 and removed in JDK 15. Old tuning scripts that pass it fail on modern JDKs.

## G1 GC {#c2-g1-gc}

**G1 (Garbage-First)** is HotSpot's default collector since JDK 9 (JEP 248). Its goal is predictable pauses on large heaps without giving up much throughput: you state a pause target with `-XX:MaxGCPauseMillis` (default 200 ms) and G1 sizes its work to meet it most of the time. It is selected explicitly with `-XX:+UseG1GC`.

### Regions instead of contiguous generations

Serial and Parallel lay out each generation as one contiguous block, so collecting the old generation means processing all of it. G1 divides the heap into many equal-sized **regions**, typically about 2048 of them, each a power of two between 1 MB and 32 MB (chosen from the heap size, or set with `-XX:G1HeapRegionSize`). Each region has a role at any moment: eden, survivor, old, free, or **humongous**. Young and old generations still exist, but they are just sets of regions, and their sizes can change after each collection.

An object of half a region or more is **humongous**: it is allocated directly into one or more contiguous dedicated regions in the old generation. Humongous objects waste the unused tail of their last region and can trigger collections early, so very large arrays on a small heap with small regions behave worse than you might expect. The OutOfMemoryError demo in [[c2-runtime-errors]] shows this effect.

### Young collections

When the eden regions fill, G1 does a **young collection**: a parallel, stop-the-world copy of live objects from the eden and survivor regions into fresh survivor or old regions — the same idea as Parallel's minor collection, but into regions. Old-to-young references are found through **remembered sets**: each region records which other regions' cards hold pointers into it, maintained by a write barrier. Because the collector knows each region's cost, it adjusts the number of eden regions so the next young pause fits the pause goal.

### Concurrent marking and mixed collections

When the old generation's occupancy passes a threshold (the **initiating heap occupancy**, adaptively tuned, starting at 45% via `-XX:InitiatingHeapOccupancyPercent`), G1 starts a **concurrent marking cycle** to learn how much live data each old region holds. Marking runs alongside the application using a **snapshot-at-the-beginning (SATB)** scheme: logically, everything reachable when marking started is treated as live, and a pre-write barrier records the old value of any reference the application overwrites so that no object can be hidden from the marker. The cycle has short pauses at the start (piggybacked on a young collection), at **remark** (to finish SATB buffers) and at **cleanup**, with the heavy tracing done concurrently.

After marking, G1 knows which old regions are mostly garbage. It then runs a series of **mixed collections**: young collections that also evacuate a chosen set of old regions — the ones with the most reclaimable space per unit of copying work. That is the origin of the name: collect the regions with the most **garbage first**. Each mixed pause takes only as many old regions as fit the pause target, so old-generation compaction is spread across many short pauses instead of one huge one.

```mermaid title="G1 cycle"
stateDiagram-v2
    [*] --> YoungOnly
    YoungOnly --> YoungOnly: "young collection (STW)"
    YoungOnly --> ConcurrentMark: "old occupancy passes IHOP"
    ConcurrentMark --> Remark: "concurrent tracing done"
    Remark --> Cleanup
    Cleanup --> Mixed: "old regions ranked by garbage"
    Mixed --> Mixed: "mixed collection (STW)"
    Mixed --> YoungOnly: "enough old space reclaimed"
    Mixed --> FullGC: "evacuation failure"
    FullGC --> YoungOnly
```

### When G1 falls back

If allocation outruns the collector — the heap fills before concurrent marking finishes, or there is no free region to copy survivors into (**evacuation failure**, logged as "to-space exhausted") — G1 performs a **full GC**: a stop-the-world mark-compact of the whole heap. Since JDK 10 (JEP 307) this full GC is multi-threaded, but it is still the long pause G1 is designed to avoid. Seeing `Pause Full` in the GC log ([[c2-gc-logs]]) means the heap is too small, the live set is too big, or marking starts too late.

G1 is a good default for most server applications with heaps from a few gigabytes to tens of gigabytes. Its remembered sets and barriers cost some throughput and memory (several percent of the heap for its data structures), so a pure batch job may run faster on Parallel, and an application that needs pauses well under 10 ms on a large heap belongs on ZGC or Shenandoah.

## ZGC {#c2-zgc}

**ZGC** is a low-latency collector that does almost all of its work — marking, relocating objects and updating references — concurrently with the application. Its pauses do not grow with heap size or live-set size; they are typically well under a millisecond, on heaps from a few hundred megabytes up to 16 TB. It is selected with `-XX:+UseZGC`.

Its history matters because flags changed:

| JDK | ZGC status |
|---|---|
| 11 | experimental, Linux x64 only (JEP 333) |
| 15 | production-ready (JEP 377) |
| 21 | generational mode added, enabled with `-XX:+UseZGC -XX:+ZGenerational` (JEP 439) |
| 23 | generational mode becomes the default (JEP 474) |
| 24 | non-generational mode removed (JEP 490) |

### How ZGC moves objects without stopping the application

The hard part of a concurrent collector is **compaction**: moving an object while application threads may be reading it. ZGC solves this with two ideas.

**Colored pointers.** ZGC stores metadata bits inside every object reference, alongside the address. These bits record the reference's state relative to the current GC phase — for example whether it has been marked through, and whether it is known to point at the object's current location. (Because the bits use pointer space, ZGC cannot use compressed object pointers; see [[c2-compressed-oops]].)

**Load barriers.** Whenever compiled code loads a reference from the heap into a local variable, ZGC's barrier checks the color bits. In the common case they are "good" and the check is a single test and branch. If they are stale — the object may have been relocated — the barrier takes a slow path: it looks up the object's new address in a forwarding table (or relocates the object itself if the GC has not yet), **repairs the reference in memory** so later loads take the fast path, and returns the correct address. This is a **self-healing** barrier: each stale reference is fixed at most once.

A ZGC cycle therefore looks like this. A short pause starts marking (scanning thread stacks for roots). Marking proceeds concurrently, with load barriers marking objects the application touches. A short pause ends marking. ZGC selects regions (it calls them pages, sized small, medium or large) with the most garbage as the **relocation set**. A short pause relocates objects referenced directly from roots, and then the rest of the relocation runs concurrently, with GC threads and load barriers racing to move objects and the forwarding tables ensuring every copy is done once. None of the pauses scans the heap, which is why they stay short whatever its size.

Generational ZGC (JDK 21+) adds separate young and old generations collected by independent cycles. Most objects die young, so collecting the young generation often reclaims memory with far less work, which lowers CPU use and the headroom ZGC needs, and reduces the risk of **allocation stalls** — the moment when the application allocates faster than ZGC can free memory and threads must wait. An allocation stall is ZGC's equivalent of G1's full GC, and the fix is usually more heap headroom or more GC threads.

ZGC suits latency-sensitive services with large heaps: APIs with strict tail-latency targets, in-memory caches and databases, trading systems. The costs are CPU spent in barriers and concurrent GC threads, the need for spare heap, and no compressed oops (so small heaps use more memory per reference than with G1).

> [!INTERVIEW] "Is ZGC pause-free?"
> No. ZGC still has stop-the-world pauses, but they only do work proportional to the number of threads and roots, not the heap. That is why they stay under about a millisecond on a 4 GB heap and a 4 TB heap alike. The trade is throughput: barrier checks and concurrent GC threads take CPU that Parallel GC would leave to the application.

## Shenandoah {#c2-shenandoah}

**Shenandoah** is a low-pause collector developed by Red Hat that, like ZGC, performs marking and compaction concurrently with the application, so pause times are independent of heap size. It was added as experimental in JDK 12 (JEP 189) and became production-ready in JDK 15 (JEP 379). It is selected with `-XX:+UseShenandoahGC`.

One practical point first: Shenandoah is part of OpenJDK, and is included in builds such as Red Hat's, Eclipse Temurin, Amazon Corretto and Azul Zulu, but **Oracle's own JDK builds do not include it**. On such a build the flag is rejected. Check the JDK you deploy before planning around it.

### How it differs from ZGC

Shenandoah's heap is divided into regions, and its cycle has the same shape as ZGC's: a short pause to start marking, concurrent marking (using SATB, like G1), a short pause to finish marking and pick a **collection set** of the regions with the most garbage, **concurrent evacuation** of live objects out of those regions, and a concurrent **update-references** phase that rewrites pointers to moved objects, followed by reclaiming the emptied regions.

The difference is in how it keeps the application safe while objects move. The original design (JDK 12) gave every object an extra word, a **Brooks forwarding pointer**, pointing to itself or to its new copy, and every read and write went through it. Since JDK 13, Shenandoah uses **load-reference barriers** instead: when a reference is loaded and it points into the collection set, the barrier returns (and, if needed, makes) the to-space copy, and stores the forwarding address in the old copy's header rather than in an extra word. The idea is close to ZGC's load barrier, but Shenandoah works with ordinary, uncolored pointers, so **it supports compressed oops**, which makes it attractive for smaller heaps where ZGC's 64-bit references cost memory.

Shenandoah offers modes and heuristics: the default `adaptive` heuristic starts cycles based on observed allocation rate, while others (`static`, `compact`, `aggressive`) suit special cases. When the application outruns it, Shenandoah degrades gradually — first **pacing** (slightly delaying allocating threads), then a **degenerated GC** that finishes the current cycle in a pause, and only as a last resort a full GC. A generational mode was added as experimental in JDK 24 (JEP 404) and became a product option in JDK 25 (JEP 521), enabled with `-XX:ShenandoahGCMode=generational`.

Shenandoah suits the same latency-sensitive services as ZGC, especially mid-size heaps where compressed oops help, on JDK distributions that ship it. Measure both on your workload: their behaviour under your allocation rate matters more than any general ranking.

## CMS (Historical / Removed) {#c2-cms-history}

**CMS (Concurrent Mark Sweep)** was HotSpot's first mostly-concurrent old-generation collector, introduced in JDK 1.4.1 and selected with `-XX:+UseConcMarkSweepGC`. It was widely used for low-latency services from about 2005 to 2017, was deprecated in JDK 9 (JEP 291), and **removed in JDK 14** (JEP 363). On a modern JDK the flag no longer works; on JDK 17, for example, `java -XX:+UseConcMarkSweepGC -version` prints `Unrecognized VM option 'UseConcMarkSweepGC'` and the JVM does not start. You still meet CMS in old tuning guides, legacy JDK 8 systems and interview questions, so it is worth knowing what it did and why it went away.

CMS collected the young generation with a parallel copying collector (ParNew) and the old generation in phases:

1. **Initial mark** (STW, short) — mark objects directly reachable from roots and the young generation.
2. **Concurrent mark** — trace the rest of the old generation while the application runs.
3. **Remark** (STW) — revisit objects whose references changed during concurrent mark, found through dirty cards.
4. **Concurrent sweep** — add dead objects' space to free lists while the application runs.

The crucial word is *sweep*: CMS **never compacted** the old generation during normal operation. Freed space stayed where it was, as holes tracked in free lists. Over hours, the old generation became **fragmented** — plenty of total free memory, but no hole big enough for a large promoted object. Allocating from free lists was also slower than pointer bumping, which slowed promotion and minor collections.

When CMS could not keep up — the old generation filled before a concurrent cycle finished (**concurrent mode failure**) or fragmentation left no suitable hole (**promotion failure**) — it fell back to a single-threaded, stop-the-world, compacting full GC. On a large heap that pause could last tens of seconds, which was exactly the outage CMS was meant to prevent.

CMS was also hard to tune (dozens of flags such as `CMSInitiatingOccupancyFraction`) and complicated to maintain alongside the rest of HotSpot. G1 solved its central problem by compacting incrementally in regions, and ZGC and Shenandoah later made compaction itself concurrent. The ideas CMS pioneered — concurrent marking, card-based remark, starting cycles early based on occupancy — live on in all of them.

## In real systems

Most Spring Boot services run on G1 because it is the default, and that is a sound starting point. Engineers usually change three things before considering another collector: set the heap explicitly (`-Xms`/`-Xmx` or `-XX:MaxRAMPercentage` in containers; see [[c2-xms-xmx]] and [[c2-container-memory]]), turn on GC logging with `-Xlog:gc*:file=gc.log:time,uptime`, and look at the actual pause distribution before tuning anything.

Teams with strict p99 or p999 latency targets — payment gateways, ad bidding, low-latency messaging — move to generational ZGC or Shenandoah and give the heap 20–30% more headroom. Batch and ETL jobs often switch to Parallel GC and measure total job time. Small sidecars and CLI tools run Serial, often without anyone choosing it.

There is also **Epsilon** (`-XX:+UnlockExperimentalVMOptions -XX:+UseEpsilonGC`, JDK 11+), a collector that allocates but never frees. It is useful for performance testing (to measure an application with zero GC cost) and for extremely short-lived processes; when memory runs out, the JVM exits with an OutOfMemoryError.

## Trade-offs and alternatives

| Situation | Usually best | Why |
|---|---|---|
| 1 CPU or heap under ~300 MB | Serial | no overhead, nothing to parallelise |
| Batch job, total time matters | Parallel | maximum throughput, pauses acceptable |
| General server, 1–32 GB heap | G1 | balanced, pause goal, default |
| Tail latency under ~10 ms, large heap | ZGC (generational) | pauses independent of heap |
| Low latency, mid-size heap, compressed oops wanted | Shenandoah | concurrent compaction with compact references |

The ordering of concerns matters more than the table. First, is the live set sized correctly? No collector fixes a heap that is too small for the data the application really holds, or a memory leak ([[c2-memory-leaks]]). Second, are pauses actually the problem? Measure with GC logs or JFR ([[c2-jfr-jmc]]) before changing collectors. Third, change one thing at a time and load-test with realistic traffic, because concurrent collectors behave differently under peak allocation than at idle.

## Common mistakes

**Switching collectors to fix an OutOfMemoryError.** A collector changes when and how memory is reclaimed, not how much the application keeps reachable. If live data exceeds the heap, every collector fails. Find out what is retained first ([[c2-heap-dumps]]).

**Copying flags from an old blog post.** `-XX:+UseConcMarkSweepGC`, `-XX:+UseParallelOldGC` and many CMS-specific flags no longer exist; unrecognised options stop the JVM from starting. Check every flag against the JDK version you run.

**Setting `MaxGCPauseMillis` very low on G1.** Asking G1 for 10 ms pauses makes it shrink the young generation so far that it collects constantly, lowering throughput and often causing more full GCs. If you need 10 ms, use a collector designed for it.

**Giving a concurrent collector no headroom.** ZGC and Shenandoah collect while the application allocates. With a heap barely larger than the live set they stall allocations or degenerate into pauses. Plan for spare heap.

**Assuming the default.** In a container limited to one CPU or under 1792 MB of memory, ergonomics selects Serial, not G1. Print the collector at startup (`-Xlog:gc`) so you know what you are running.

## Interview perspective

**"Name the HotSpot collectors and when you would use each."** Walk the trade-off: Serial for tiny heaps and single CPUs, Parallel for throughput, G1 as the balanced default, ZGC and Shenandoah for sub-10 ms latency on large heaps. A strong answer frames them as points on the pause/throughput/footprint triangle rather than a ranking.

**"How does G1 achieve a pause target?"** Regions, remembered sets, adaptive young sizing, and mixed collections that evacuate only as many of the most-garbage old regions as fit the target. Mention that evacuation failure leads to a full GC.

**"How can ZGC move an object while threads use it?"** Colored pointers plus self-healing load barriers and forwarding tables; pauses only scan roots. A good follow-up point is that it costs throughput and rules out compressed oops.

**"Why was CMS removed?"** No compaction meant fragmentation, concurrent mode failures caused long single-threaded full GCs, and it was costly to maintain once G1 and later ZGC/Shenandoah covered its use cases.

**Follow-up: "Your service has 2-second pauses on G1. What do you check?"** The GC log for `Pause Full` and evacuation failures, live-set size after collections, humongous allocations, and heap headroom — before considering a different collector.

## Practice

1. Run `WhichGc` with each selection flag on your own JDK and compare the bean names. Then run it with no flag inside a container limited to one CPU and explain the result.
2. Write a program that allocates 1 MB arrays in a loop, keeping every tenth one. Run it with `-Xmx256m -Xlog:gc` under Serial, Parallel and G1 and compare the number and length of pauses in the log.
3. Explain, without notes, why G1 calls itself "Garbage-First" and what a mixed collection contains.
4. A team's JDK 8 start script uses `-XX:+UseConcMarkSweepGC -XX:CMSInitiatingOccupancyFraction=70`. They are moving to JDK 21. What happens if they keep the flags, and what would you replace them with?

```quiz
Q: Why does a G1 young collection usually stay short even on a 30 GB heap?
- [ ] G1 never stops the application threads
- [x] It only evacuates live objects from eden and survivor regions, using remembered sets instead of scanning the old generation
- [ ] It compacts the whole old generation concurrently
- [ ] It skips marking and frees all of eden blindly
> A young collection is stop-the-world, but its cost is proportional to live young objects. Remembered sets tell it which old-region cards point into young regions, so it does not trace the old generation. G1 does not compact the old generation concurrently; that is ZGC and Shenandoah.
```

```quiz
Q: What is the main reason ZGC's pauses do not grow with heap size?
- [ ] It uses more GC threads than G1
- [ ] It never moves objects, so it has no compaction work
- [x] Marking and relocation run concurrently; pauses only handle roots such as thread stacks
- [ ] It limits the heap to a few gigabytes
> ZGC does move objects, but concurrently, using colored pointers and load barriers. The remaining pauses do work proportional to roots, not heap size. More threads alone would shorten a stop-the-world pause but not make it independent of the heap.
```

```quiz
Q: A legacy service on JDK 8 with CMS suffers occasional 20-second pauses after running for days. What is the most likely cause?
- [ ] The concurrent mark phase blocks all threads for 20 seconds
- [x] Old-generation fragmentation leads to a promotion or concurrent mode failure and a single-threaded compacting full GC
- [ ] Minor collections become slower as eden grows
- [ ] CMS compacts the heap every few days by design
> CMS swept but did not compact, so free space fragmented over time. When a promoted object found no hole, or the old generation filled before the cycle finished, CMS fell back to a stop-the-world full GC. Concurrent mark runs alongside the application.
```

## Quick revision {#quick-revision}

- Collectors trade **pause time**, **throughput** and **footprint**; concurrent ones buy short pauses with CPU (barriers, GC threads) and spare heap.
- Default: **G1** on server-class machines (2+ CPUs and 1792+ MB) since JDK 9; otherwise **Serial**.
- **Serial** (`-XX:+UseSerialGC`): one thread, STW; copying young collection, mark-sweep-compact full GC; best for tiny heaps and 1 CPU.
- **Parallel** (`-XX:+UseParallelGC`): same algorithms on many threads, STW; best throughput; goals `MaxGCPauseMillis`, `GCTimeRatio` (default 99 = 1% GC).
- **G1**: ~2048 regions (1–32 MB), humongous objects ≥ half a region; young collections; SATB concurrent marking from IHOP (45% start); mixed collections take the most-garbage old regions; evacuation failure → full GC (parallel since JDK 10); pause goal 200 ms.
- **ZGC**: colored pointers + self-healing load barriers; concurrent marking and relocation; sub-ms pauses up to 16 TB; production JDK 15, generational JDK 21, default generational JDK 23, non-generational removed JDK 24; no compressed oops; allocation stalls when outrun.
- **Shenandoah**: concurrent evacuation and update-refs; load-reference barriers since JDK 13 (Brooks pointers before); supports compressed oops; production JDK 15; not in Oracle JDK builds; pacing → degenerated GC → full GC.
- **CMS**: initial mark, concurrent mark, remark, concurrent sweep; no compaction → fragmentation, concurrent mode failure, long serial full GC; deprecated JDK 9, removed JDK 14.
- Check the collector: `-Xlog:gc`, `jcmd <pid> VM.flags`, `GarbageCollectorMXBean` names.

## Key takeaways {#key-takeaways}

- There is no best collector, only the best fit for a workload's latency target, throughput need and memory budget.
- Serial and Parallel stop the world for every collection; Parallel simply uses more threads to make each pause shorter and maximise throughput.
- G1 makes pauses predictable by splitting the heap into regions and compacting the old generation a few garbage-rich regions at a time.
- ZGC and Shenandoah move objects while the application runs, using load barriers, so their pauses stay tiny regardless of heap size, at a cost in CPU and headroom.
- CMS showed that concurrent marking works but that skipping compaction causes fragmentation and catastrophic fallbacks; it is gone since JDK 14.
- Fix heap sizing and leaks, and measure with GC logs, before changing collectors.
