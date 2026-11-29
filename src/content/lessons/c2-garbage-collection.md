---
summary: The JVM frees heap memory automatically by finding every object a running program can still reach and reclaiming the rest. You will learn what "reachable" means, which references count as GC roots, why HotSpot splits the heap into young and old generations, and what distinguishes a young, major and full collection in the logs you will read in production.
difficulty: intermediate
minutes: 50
objectives:
  - Explain reachability from GC roots and decide whether a given object is eligible for collection
  - List the main kinds of GC roots and explain why cycles are not a problem for a tracing collector
  - Describe Eden, the survivor spaces and the old generation, and trace an object's promotion through them
  - Distinguish young, major/old, mixed and full collections and read their causes in -Xlog:gc output
  - Explain why a Java memory leak is a reachability problem that the collector cannot fix
---

## Introduction

Every `new` in Java takes memory from the heap. Nothing in the language gives it back: there is no `free` or `delete`. Instead, the JVM runs a **garbage collector (GC)** that periodically works out which objects the program can never use again and reclaims their memory so later allocations can reuse it.

This removes a whole family of bugs that plague C and C++ programs — freeing memory twice, using memory after it was freed, forgetting to free it on some error path — and it makes concurrent code easier because no thread has to decide when shared data is "done". The price is that the runtime does extra work, sometimes pausing your threads to do it, and that memory problems become a question of *what is still referenced* rather than *who forgot to free*.

To work with a collector rather than against it you need three ideas: what makes an object garbage (reachability from GC roots), how HotSpot organises the heap to make collection cheap (generations), and what the different kinds of collection are and what triggers them. Those are the subjects of this lesson. How collectors actually mark, sweep, copy and compact — and the machinery of safepoints, barriers and special references — follows in [[c2-gc-algorithms]], and the specific collectors (G1, ZGC, Parallel and others) in [[c2-gc-collectors]].

## Before you start

- **Stack versus heap** — local variables live in stack frames, objects live on the heap, and variables hold references to objects. See [[c2-stack-vs-heap]].
- **Runtime data areas** — the heap, Metaspace, and per-thread stacks. See [[c2-runtime-data-areas]] and [[c2-heap-area]].
- **Object allocation** — how `new` gets memory, including thread-local allocation buffers. See [[c2-object-allocation]] and [[c2-tlab]].

## The intuition: what the program can still touch

Imagine your program's memory as a city of houses (objects) connected by roads (references). A few houses are on the main highway — the places the program can start from: the variables in currently running methods, static fields, and a handful of others. Starting from the highway, you drive along every road you can find and mark every house you reach. Any house you never reached has no road from anywhere the program can start; nobody can ever visit it again. Those houses can be demolished.

That is a **tracing** collector, and it is what every HotSpot collector is. Notice what it does *not* ask: it does not ask whether an object will be used again, or whether anybody points at it. It asks only whether a path exists from a starting point. That has two consequences you will rely on throughout. A group of objects pointing at each other but unreachable from the highway is garbage, however many roads connect them. And an object you will never use again, but that is still reachable — sitting in a forgotten map — is *not* garbage, and the collector will keep it forever.

## Reachability and GC roots {#c2-gc-reachability}

**Reachability** is the rule the JVM uses to decide which objects are alive: an object is **live** if there is a chain of references leading to it from a **GC root**, and **garbage** (eligible for collection) otherwise. A GC root is a reference the collector treats as alive by definition, because the running program can use it directly without first following another reference.

### What counts as a root

HotSpot's roots fall into a few groups:

| Root | Example | Why it is a root |
|---|---|---|
| Local variables and operand-stack slots in live stack frames | `var list = new ArrayList<>()` inside a running method | The method can read the variable at its next instruction |
| Static fields of loaded classes | `static final Map<…> CACHE` | Any code can read a static field at any time |
| Live threads (`Thread` objects) | A running worker thread | A thread exists as long as it runs |
| JNI references | Global references created by native code | Native code may use them at any time |
| Objects used as monitors | An object a thread holds a `synchronized` lock on | The lock must survive until released |
| JVM internals | `Class` objects of system classes, interned strings, pending exceptions | The runtime itself depends on them |

The first group dominates in practice. The JIT complicates it slightly: compiled code knows exactly where each live reference sits (in a register or a stack slot) at each point where a GC can happen, using **stack maps** (often called oop maps in HotSpot). A local variable that will not be read again may therefore stop being a root before the method returns, because compiled code no longer records it as live. You should not depend on that either way — if you need an object kept alive until a certain point, `Reference.reachabilityFence(obj)` (Java 9+) says so explicitly.

### A worked example

```java title="Reachability.java"
import java.util.ArrayList;
import java.util.List;

public class Reachability {
    static List<String> registry = new ArrayList<>();   // static field: root

    record Node(String name, Node next) {}

    public static void main(String[] args) {
        String kept = new String("kept");               // local: root while used
        registry.add(new String("registered"));         // reachable via a static

        String temp = new String("temp");
        temp = null;                                    // "temp" object now unreachable

        Node a = new Node("a", null);
        Node b = new Node("b", a);
        a = null;
        b = null;                                       // a and b unreachable together

        System.out.println(kept + " " + registry);
    }
}
```

```output
kept [registered]
```

After the assignments, the string `"kept"` is reachable from a local variable, and `"registered"` from the static `registry` through the `ArrayList` and its internal array. The string `"temp"` has no reference from anywhere: it is garbage. The two `Node` objects are garbage as well — `b` refers to `a`, but nothing refers to `b`. (Records are immutable, so this example cannot make a true cycle; a cycle of mutable objects behaves the same way.) "Eligible" does not mean "freed now": the memory is reclaimed only when a collection next runs over that part of the heap, which may be milliseconds or hours later.

### Why not reference counting

The other classic approach, **reference counting**, keeps a count of incoming references on each object and frees it when the count reaches zero. It is simple and prompt, but it has two problems that made the JVM avoid it. Cycles never reach zero: `a.next = b; b.next = a;` keeps both alive forever even when nothing else refers to them. And every reference assignment must update two counters, which is expensive and, across threads, requires atomic operations. Tracing has neither problem: unreachable cycles are never visited, so they are collected like any other garbage, and ordinary assignments cost nothing extra (aside from the barriers some collectors add, covered in [[c2-write-barriers]]).

### Reachability and leaks

Because the collector keeps everything reachable, the Java version of a **memory leak** is not memory nobody points to; it is memory that *something still points to* by mistake. Typical culprits are a static map used as a cache with no eviction, listeners registered and never removed, `ThreadLocal` values on pooled threads, and long-lived collections that grow without bound. The collector is working correctly in all of these cases; it is the program that holds on. Finding the culprit means finding the path from a GC root to the retained objects, which is exactly what heap-dump tools show as the "path to GC roots". See [[c2-memory-leaks]] and [[c2-retention-leaks]].

> [!WARNING] System.gc() does not fix a leak
> `System.gc()` asks the JVM to run a collection. It can only free unreachable objects, so it cannot reclaim leaked ones. It may also be ignored (`-XX:+DisableExplicitGC`) or trigger an expensive full collection. In production code it is almost always the wrong tool.

Reachability is not purely yes-or-no: Java also has soft, weak and phantom references, which let you refer to an object *without* keeping it reachable in the strong sense. They are covered in [[c2-reference-types]].

## Young, survivor and old generations {#c2-gc-generations}

**Generational collection** is HotSpot's practice of dividing the heap into regions by object age — a **young generation** for new objects and an **old generation** for objects that have survived for a while — and collecting the young part much more often than the old.

### The generational hypothesis

The design rests on an observation about real programs called the **weak generational hypothesis**: *most objects die young*. Think of what a web request allocates: a request object, some strings, a few DTOs, iterators, `StringBuilder`s, a response. Nearly all of it is garbage the instant the response is sent. Meanwhile a much smaller set of objects — caches, connection pools, configuration, Spring beans — lives for the life of the process.

If the young objects are kept together, a collector can examine *only* that area, find the few survivors, and reclaim everything else at once. Because survivors are few, the work is small, even though the area may have been completely filled. The cost of a young collection is proportional to the number of **live** objects, not to the amount of garbage. That is the economic trick behind generational GC.

### The layout

In the classic HotSpot layout used by the Serial and Parallel collectors, the young generation has three parts:

- **Eden**, where almost all new objects are allocated (each thread carves allocations out of its own buffer within Eden, a TLAB, to avoid contention).
- Two **survivor spaces**, usually called S0 and S1 (or "from" and "to"). At any moment one is empty.

The **old generation** (also called the tenured generation) holds objects that have survived several young collections, plus objects too large to be worth copying around.

G1, the default collector since JDK 9, keeps the same generations logically but implements them as a set of equal-sized **regions** rather than contiguous blocks; a region is marked as Eden, Survivor, Old or Humongous (for very large objects) and can change role after it is freed. The life cycle described next applies to it as well. ZGC was non-generational until JDK 21 introduced Generational ZGC, which became the default in JDK 23 and the only mode in JDK 24.

### An object's life

```mermaid title="How objects move between generations"
flowchart LR
  N["new Object()"] --> E["Eden"]
  E -->|"survives young GC"| S["Survivor space (age 1, 2, ...)"]
  S -->|"survives again"| S
  S -->|"age reaches tenuring threshold"| O["Old generation"]
  E -->|"dies"| X["Reclaimed"]
  S -->|"dies"| X
```

1. A new object is allocated in Eden.
2. When Eden fills, a **young collection** runs. Live objects in Eden and in the occupied survivor space are copied into the empty survivor space; each copy increments the object's **age** (stored in its header — see [[c2-object-header]]). Eden and the old survivor space are then empty and can be reused wholesale. The two survivor spaces swap roles.
3. An object whose age reaches the **tenuring threshold** is copied to the old generation instead — this is **promotion** (or tenuring). The maximum threshold is 15, because age is stored in 4 bits (`-XX:MaxTenuringThreshold`). The JVM adapts the actual threshold downwards if survivor spaces are filling up.
4. If the survivor space is too small to hold all live objects, the overflow is promoted early. **Premature promotion** is a common tuning problem: medium-lived objects that would have died in a few more young collections land in the old generation, which then fills faster than it should.

Very large objects can skip Eden. In G1, an allocation at least half a region in size is a **humongous object**, placed directly in its own contiguous run of old regions.

### Cross-generation references

A young collection examines only the young generation, but its roots must include any old object that refers to a young one — otherwise a young object referenced only from the old generation would be wrongly freed. Scanning the entire old generation on every young collection would destroy the point of generations. Instead, the JVM tracks old-to-young references as they are created, using a **write barrier** that records them in a **card table** or **remembered set**. This is explained in [[c2-write-barriers]].

### Seeing it

This program creates lots of short-lived arrays and keeps one in a hundred:

```java title="Gen.java"
import java.util.ArrayList;
import java.util.List;

public class Gen {
    public static void main(String[] args) {
        List<byte[]> keep = new ArrayList<>();
        for (int i = 0; i < 200_000; i++) {
            byte[] temp = new byte[1_024];               // dies almost at once
            if (i % 100 == 0) keep.add(new byte[1_024]); // survives
        }
        System.out.println("kept " + keep.size());
    }
}
```

Run with a small young generation and the Serial collector, `java -Xmx64m -Xmn8m -XX:+UseSerialGC -Xlog:gc Gen` printed (first lines shown; timings vary):

```output
[0.004s][info][gc] Using Serial
[0.017s][info][gc] GC(0) Pause Young (Allocation Failure) 7M->1M(15M) 0.276ms
[0.018s][info][gc] GC(1) Pause Young (Allocation Failure) 7M->1M(15M) 0.116ms
[0.018s][info][gc] GC(2) Pause Young (Allocation Failure) 7M->1M(15M) 0.140ms
...
[0.025s][info][gc] GC(12) Pause Young (Allocation Failure) 8M->2M(15M) 0.043ms
kept 2000
```

Each line says: a young collection (`Pause Young`) ran because an allocation could not fit in Eden (`Allocation Failure`); heap usage went from about 7 MB to 1 MB; total committed heap was 15 MB; the pause lasted a fraction of a millisecond. Six megabytes of garbage disappeared each time, at a cost proportional to the small live set. The slowly rising "after" figure (1M, then 2M) is the kept arrays accumulating in the old generation.

## Young, major and full GC {#c2-minor-major-full}

Collections are named by *which part of the heap they cover*. The names are used loosely across tools and articles, so it is worth fixing them precisely.

| Name | What it collects | Typical trigger | Cost |
|---|---|---|---|
| **Young GC** (minor GC) | Young generation only | Eden is full | Small, proportional to young live set; stop-the-world in all HotSpot collectors except generational ZGC's concurrent work |
| **Old / major GC** | The old generation (often with young) | Old occupancy crosses a threshold | Larger; may be largely concurrent (G1 marking, ZGC, Shenandoah) |
| **Mixed GC** (G1) | Young regions plus selected old regions | After a concurrent marking cycle finds old regions with lots of garbage | Medium, bounded by a pause target |
| **Full GC** | The entire heap (and usually class metadata) | Fallback when other collections cannot keep up; `System.gc()`; Metaspace threshold | Largest; stop-the-world |

### Young GC

A **young collection** (also called a minor GC) reclaims Eden and one survivor space by copying survivors as described above. It happens frequently — from several times a second to once every few minutes, depending on allocation rate and Eden size — and usually takes from well under a millisecond to tens of milliseconds. In G1 the log line is `Pause Young (Normal) (G1 Evacuation Pause)`. Young pauses are normal; a healthy service has many.

### Old and major GC

"Major GC" is the vaguest term. It usually means a collection that processes the old generation. How that happens depends heavily on the collector. **Parallel GC** collects the old generation in a single stop-the-world mark-compact pass, which on a large heap can take seconds. **G1** starts a **concurrent marking cycle** when old-generation occupancy passes the Initiating Heap Occupancy Percent (`-XX:InitiatingHeapOccupancyPercent`, 45% by default, adapted at runtime): it marks live old objects while the application runs, with short pauses at the start and end, and then reclaims old regions incrementally through **mixed collections**. **ZGC** and **Shenandoah** do nearly all old-generation work concurrently. Because of these differences, "a major GC happened" says little until you know the collector; read the specific log event instead.

### Full GC

A **full GC** collects the whole heap in one stop-the-world operation, typically with compaction, and is the expensive event to watch for. In G1, ZGC and Shenandoah a full GC is a *failure mode*: it means the concurrent machinery could not keep up. Common causes:

- **Allocation or promotion failure**: the old generation (or free regions, in G1's "to-space exhausted" case) has no room for objects being promoted or allocated, so the JVM falls back to a full compaction.
- **Explicit `System.gc()`**, unless disabled, or `-XX:+ExplicitGCInvokesConcurrent` makes it start a concurrent cycle instead.
- **Metaspace** reaching its high-water mark (`Metadata GC Threshold`), which needs a collection to unload classes.
- **Heap dumps** taken with `jmap -dump:live` or similar, which force a full collection first.

If the full GC frees little memory and the heap is nearly full again immediately, the application's live set is simply too large for the heap, or it is leaking. Eventually the JVM gives up with `OutOfMemoryError: Java heap space`, or with `GC overhead limit exceeded` when (in Parallel GC) more than 98% of time goes to GC while recovering less than 2% of the heap. See [[c2-oome-heap]].

### Reading causes in logs

With `-Xlog:gc*` (Java 9+ unified logging) each collection names its type and cause. A few real examples of the format:

```text
GC(12) Pause Young (Normal) (G1 Evacuation Pause) 220M->48M(512M) 6.1ms
GC(13) Pause Young (Concurrent Start) (G1 Humongous Allocation) 300M->60M(512M) 7.4ms
GC(14) Concurrent Mark Cycle
GC(15) Pause Young (Mixed) (G1 Evacuation Pause) 280M->90M(512M) 11.2ms
GC(40) Pause Full (System.gc()) 400M->95M(512M) 310.5ms
```

The format is `Pause <kind> (<subtype>) (<cause>) before->after(committed) duration`. The numbers above are illustrative, but the structure is exactly what G1 prints. Tracking how often each kind appears, the "after" heap size over time, and the pause durations is the basis of GC tuning; see [[c2-gc-logs]].

> [!INTERVIEW] "Minor GC is stop-the-world, major GC is concurrent"
> Not reliably. Young collections are stop-the-world in Serial, Parallel and G1, but old-generation work may be stop-the-world (Parallel), mostly concurrent (G1 marking) or almost entirely concurrent (ZGC). A precise answer names the collector.

## How a collection runs, end to end

Whatever the collector, a collection follows the same outline. Application threads — called **mutators** in GC literature, because they mutate the object graph — are brought to a **safepoint** where their stacks can be scanned safely (see [[c2-safepoints]]). The collector finds roots, traces the reachable graph within the area it is collecting, and reclaims or relocates objects. Then the mutators resume. Concurrent collectors do most tracing and relocation while mutators run, using barriers to stay consistent, and stop the world only for short phases.

```mermaid title="A stop-the-world young collection"
sequenceDiagram
  participant App as Application threads
  participant JVM as JVM
  participant GC as GC threads
  App->>JVM: allocation fails, Eden full
  JVM->>App: stop at safepoint
  GC->>GC: scan roots and remembered set
  GC->>GC: copy live objects to survivor or old
  GC->>JVM: Eden and from-space empty
  JVM->>App: resume
```

## In real systems

**Sizing the heap.** `-Xms` and `-Xmx` set the initial and maximum heap (see [[c2-xms-xmx]]). Production services usually set them equal, to avoid resizing, and, in containers, set the heap as a percentage of the container memory with `-XX:MaxRAMPercentage` so the JVM respects cgroup limits. Remember that the heap is not all the memory a JVM uses: Metaspace, thread stacks, the code cache and direct buffers live outside it (see [[c2-container-memory]]).

**Watching GC health.** The useful signals are pause times (especially p99 and maximum), the fraction of time spent in GC, allocation rate, promotion rate, and live heap after old collections over time. A sawtooth that returns to the same floor is healthy; a floor that climbs steadily points to a leak. JFR, GC logs and `jstat -gcutil` all expose these (see [[c2-jcmd-jstat]]).

**Reducing GC work.** The cheapest garbage is garbage never created. Allocation is fast, but allocation rate drives young GC frequency. Avoiding needless boxing, reusing buffers in hot paths and choosing appropriate data structures matter more than collector flags in most services.

## Trade-offs and alternatives

Automatic collection buys memory safety and simpler code. It costs CPU (often a few percent, more for low-pause collectors that use more barriers and concurrent threads), extra memory headroom (collectors work best when the heap is noticeably larger than the live set), and pauses whose length depends on the collector. Generational collection makes the common case cheap but needs barriers to track cross-generation references and can misbehave when objects live just long enough to be promoted and then die.

The alternatives are manual memory management (C, C++), compile-time ownership (Rust), and reference counting (Swift, CPython's main mechanism, backed by a cycle detector). Within Java, off-heap memory (direct `ByteBuffer`s, the Foreign Function and Memory API finalised in Java 22) lets you manage large data outside the collector, at the cost of doing lifetime management yourself.

## Common mistakes

**Thinking "unused" means "collectable".** The collector cannot know whether you will use an object again; it only knows whether you could. Clear references you no longer need from long-lived structures.

**Setting references to `null` everywhere.** Nulling a local variable at the end of a method achieves nothing; the frame disappears on return. Nulling matters only for fields of long-lived objects and elements of collections you manage yourself (for example the slot of a hand-written stack after `pop`).

**Calling `System.gc()` to fix memory problems.** It cannot free reachable objects, and may cause a long full pause.

**Assuming reference counting.** Cycles of unreachable objects are collected without help; there is no need to break cycles manually for the collector's sake.

**Treating every GC log line as a problem.** Frequent short young pauses are normal. Full GCs, steadily growing post-GC heap, and pause times above your latency budget are the warning signs.

## Interview perspective

**"How does the GC decide what to collect?"** Tracing from GC roots — thread stacks, static fields, JNI references, monitors, JVM internals; anything unreachable is eligible. Mention that cycles are not a problem and that collection happens at the collector's convenience.

**"Can Java have memory leaks?"** Yes: unintended strong reachability, such as an unbounded static cache or listeners never removed. The strong answer explains why the GC cannot help and how a heap dump's path-to-GC-roots finds the culprit.

**"Explain the generational heap."** Weak generational hypothesis; Eden, two survivors, old; copying survivors with age; promotion at the tenuring threshold; young GC cost proportional to live objects. Follow-up: how does a young GC find old-to-young references? Card table/remembered set via write barrier.

**"What triggers a full GC and why is it bad?"** Promotion/allocation failure, `System.gc()`, Metaspace threshold; it is stop-the-world over the whole heap, so it produces the longest pauses, and in modern collectors it signals that the concurrent cycle fell behind.

## Practice

1. In `Reachability`, add `static Node head;` and set `head = b;` before nulling `b`. Which objects are now reachable, and through which path?
2. Run `Gen` with `-XX:+UseSerialGC -Xmn8m -Xlog:gc+age=trace` and find the age distribution of survivors.
3. Change `Gen` so that every kept array is removed from `keep` after 50 iterations. Predict how the post-GC heap size changes, then check.
4. Write a short explanation, for a teammate, of why their service's heap graph shows a sawtooth with a rising floor.

```quiz
Q: Objects A and B reference each other, and nothing else references either of them. What happens to them?
- [ ] They are never collected, because each has a reference pointing to it
- [x] They are eligible for collection, because no chain of references reaches them from a GC root
- [ ] They are collected only if one of the references is set to null first
- [ ] They are moved to the old generation
> HotSpot uses tracing, not reference counting. Tracing starts at roots and never visits A or B, so both are garbage. The tempting answer describes reference counting, where cycles do leak.
```

```quiz
Q: Why is a young collection usually cheap even when Eden is completely full?
- [ ] Young objects are smaller than old objects
- [ ] Young collections skip marking and delete Eden directly
- [x] A copying young collection does work proportional to the live objects, and most young objects are already dead
- [ ] Young collections run concurrently with the application
> The collector copies only survivors out of Eden and then reuses Eden wholesale. By the generational hypothesis, survivors are few, so the work is small. Young collections in Serial, Parallel and G1 are stop-the-world, so concurrency is not the reason.
```

```quiz
Q: A G1 service logs `Pause Full (Allocation Failure)` several times an hour. What does this most likely indicate?
- [ ] Normal G1 operation
- [ ] That young collections are running too often
- [x] That G1's concurrent and mixed collections could not free space fast enough, so it fell back to a stop-the-world whole-heap compaction
- [ ] That `System.gc()` was called
> In G1 a full GC is a fallback. Likely causes are a heap too small for the live set, a leak, or concurrent marking starting too late. An explicit call would show `System.gc()` as the cause.
```

## Quick revision {#quick-revision}

- GC reclaims heap objects unreachable from GC roots; HotSpot collectors all use tracing.
- Roots: locals/operand slots in live frames, static fields, live threads, JNI references, monitors, JVM internals.
- Unreachable cycles are collected; reference counting would leak them.
- Java leak = unintended strong reachability (caches, listeners, ThreadLocals); `System.gc()` cannot fix it.
- Weak generational hypothesis: most objects die young.
- Young gen = Eden + two survivor spaces; survivors copied with age++; promoted at tenuring threshold (max 15).
- Premature promotion when survivors overflow; humongous objects (G1) go straight to old regions.
- Old-to-young references tracked by write barrier + card table / remembered set.
- Young GC: Eden full, cheap, frequent. Major/old: depends on collector (Parallel STW; G1 concurrent mark + mixed; ZGC concurrent). Full GC: whole heap STW, a fallback in modern collectors.
- Log format: `Pause <kind> (<cause>) before->after(committed) time`.

## Key takeaways {#key-takeaways}

- An object is garbage exactly when no reference chain from a GC root reaches it; usefulness does not matter.
- Memory leaks in Java are reachability bugs, found by tracing paths to GC roots in heap dumps.
- Generational collection exploits the fact that most objects die young: collecting only the young generation is cheap because survivors are few.
- Objects move from Eden to survivor spaces to the old generation as they age; tuning often targets premature promotion.
- Young, major, mixed and full collections differ in scope and cost; full GCs are the ones to investigate.
- Always interpret GC terms and logs in the context of the specific collector in use.
