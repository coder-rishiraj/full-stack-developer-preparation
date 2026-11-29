---
summary: Every JVM garbage collector is assembled from a small set of building blocks — marking, sweeping, compacting and copying — held together by safepoints that pause threads, barriers that track the program's writes, and special reference types that let code cooperate with the collector. This lesson explains each block, why it exists, and what it costs, so the behaviour of real collectors and the tools for resource cleanup make sense.
difficulty: advanced
minutes: 60
objectives:
  - Compare mark-sweep, mark-compact and copying collection by cost, fragmentation and memory overhead
  - Explain what a safepoint is, why stop-the-world pauses need one, and why time-to-safepoint can dominate a pause
  - Explain how write barriers, card tables and remembered sets make young and concurrent collections correct
  - Choose between soft, weak and phantom references for caches, metadata maps and cleanup hooks
  - Replace finalize() with try-with-resources and Cleaner, and explain why finalization was deprecated
---

## Introduction

[[c2-garbage-collection]] answered *what* a collector frees: objects unreachable from GC roots, organised into generations so that most collections only touch young objects. This lesson is about *how*. A collector has to do three jobs: find the live objects, reclaim the space of the dead ones, and keep free memory usable for future allocations. There are only a handful of classic techniques for each, and every collector in HotSpot — Serial, Parallel, G1, ZGC, Shenandoah — is a particular combination of them.

On top of the core algorithms sits supporting machinery that you meet in production even if you never write a collector. **Safepoints** explain why a "2 ms" GC pause can take 200 ms of wall time. **Write barriers** explain why low-pause collectors cost some throughput. **Reference types** and **Cleaner** are the APIs through which ordinary code cooperates with the collector, for caches and for releasing native resources. Knowing these makes the difference between reading a GC log and understanding it.

## Before you start

- **Reachability, GC roots and generations** — the vocabulary this lesson builds on. See [[c2-garbage-collection]], [[c2-gc-reachability]] and [[c2-gc-generations]].
- **Object headers** — collectors store mark bits and forwarding information there. See [[c2-object-header]].
- **Try-with-resources** — the right way to release resources, used in the last section. See [[c1-try-with-resources]].
- **Threads** — basic understanding that several threads run concurrently and share the heap.

## The intuition: cleaning a crowded library

Picture a library where readers (your threads) keep taking books off shelves and leaving them in heaps. Periodically the librarian (the collector) must work out which books are still wanted and free the shelf space. One librarian approach is to tag every book someone is holding, then walk the shelves removing untagged ones, leaving gaps (**mark-sweep**). Another is to tag, then slide all remaining books to the left so free space is one big block (**mark-compact**). A third is to have a second, empty room: carry each wanted book there, then declare the first room empty (**copying**).

The librarian also needs readers to hold still while some of this happens — asking everyone to pause at a convenient moment is a **safepoint**. If the librarian works while readers keep moving books, every reader must leave a note when they put a book somewhere the librarian has already checked — that note is a **write barrier**. The analogy stops at speed: the JVM does this for millions of objects in milliseconds, using many threads.

## Mark, sweep, compact and copy {#c2-mark-sweep-compact}

These are the four basic operations of tracing garbage collection. **Marking** finds every live object. **Sweeping** reclaims the dead ones in place. **Compacting** slides live objects together to remove gaps. **Copying** evacuates live objects into a fresh area, reclaiming the old one wholesale. Real collectors combine them.

### Marking

Marking is a graph traversal starting from GC roots. The collector keeps a **mark stack** (or queue) of objects to visit. It pushes all roots, then repeatedly pops an object, sets its **mark bit**, and pushes every object it references that is not yet marked. When the stack is empty, every marked object is live and everything unmarked is garbage.

Collectors describe this with **tri-colour marking**: **white** objects have not been seen (and are garbage if they stay white), **grey** objects have been seen but their references not yet scanned (they are on the mark stack), and **black** objects are fully scanned. Marking ends when no grey objects remain. The colours matter once marking runs concurrently with the program, as explained under write barriers.

Mark bits may live in the object header or in a separate **mark bitmap** — G1 and ZGC use bitmaps, which avoid writing to every live object and make clearing all marks cheap. Marking cost is proportional to the number of **live** objects and references, because dead objects are never visited.

### Sweeping

After marking, a **sweep** walks the heap linearly and adds every unmarked object's space to a **free list**. Future allocations search the free list for a gap large enough.

Sweeping does not move objects, which is its strength: no references need updating, and it can run concurrently fairly easily. Its weakness is **fragmentation**. After many cycles the heap looks like a comb: plenty of total free space but split into small gaps. A request for a large array can fail even though the total free memory would have been enough, and free-list allocation is slower than the **bump-pointer** allocation that contiguous free space allows (move a pointer forward by the object size — a few instructions). Sweep cost is proportional to the **heap size**, since it visits dead and live objects alike. CMS, the old concurrent collector removed in JDK 14, was a mark-sweep collector for the old generation and suffered exactly these problems (see [[c2-cms-history]]).

### Compacting

**Mark-compact** fixes fragmentation by moving all live objects to one end of the area, leaving a single contiguous free block. A classic sliding compaction (the Lisp-2 algorithm, which Serial and Parallel use in variants for the old generation) takes several passes over the heap:

1. Compute a **forwarding address** for each live object — where it will move to — and record it.
2. Update every reference (in roots and in live objects) to point to the forwarding address.
3. Move each object to its new address.

Afterwards allocation can use bump-pointer again and there is no fragmentation. The cost is several passes over the heap and, in a simple implementation, a stop-the-world pause during which nothing else runs, because references are temporarily inconsistent. Sliding compaction also preserves allocation order, which tends to keep related objects together in memory — helpful for CPU caches.

### Copying

A **copying** collector divides space into a *from* area and a *to* area. It traces from the roots, and as it finds each live object it copies it into the to-area, leaving a **forwarding pointer** in the old copy so that later references to the same object are redirected rather than copied twice. When tracing finishes, everything live is in the to-area, packed tightly, and the entire from-area is free.

Cheney's algorithm does this breadth-first using the to-area itself as the queue — no separate mark stack needed. Copying combines marking and compaction into one pass, and its cost is proportional to the **live** data only. The catch is space: you need an empty to-area large enough for all survivors. Copying half the heap at a time would waste half the memory, which is why it suits areas with **few survivors** — exactly the young generation. HotSpot's young collections copy from Eden and one survivor space into the other survivor space (and old space for promoted objects). G1 calls this **evacuation**: it copies live objects out of a chosen set of regions into free regions, then frees the evacuated regions, and it applies this to old regions too during mixed collections.

### Comparison

| Technique | Work proportional to | Fragmentation | Moves objects | Extra space | Typical use |
|---|---|---|---|---|---|
| Mark-sweep | Live (mark) + heap (sweep) | Yes | No | Mark bits, free lists | CMS old gen (removed) |
| Mark-compact | Live + heap, several passes | No | Yes | Forwarding info | Serial/Parallel old gen, full GCs |
| Copying | Live only | No | Yes | An empty to-space | Young generation; G1 evacuation |

```mermaid title="Three ways to reclaim the same heap"
flowchart TB
  H["Heap: A dead B dead C"] --> MS["Mark-sweep: A gap B gap C"]
  H --> MC["Mark-compact: A B C, then one free block"]
  H --> CP["Copy: A B C in to-space, from-space emptied"]
```

### How collectors combine them

**Serial** and **Parallel** copy the young generation and mark-compact the old generation, stop-the-world (Parallel uses many threads for both). **G1** copies (evacuates) young regions and selected old regions, using concurrent marking to choose old regions with the most garbage — hence "Garbage-First" — and falls back to a full mark-compact if it runs out of free regions. **ZGC** and **Shenandoah** mark *and* relocate concurrently with the application, using barriers to fix up references as threads read them, so their pauses do not grow with heap size. Details belong to [[c2-gc-collectors]], [[c2-g1-gc]] and [[c2-zgc]]; the building blocks are the ones above.

## Safepoints and stop-the-world {#c2-safepoints}

A **safepoint** is a point in a thread's execution where the JVM knows the exact state of that thread — in particular, where every object reference in its stack frames and registers is located — so that the JVM can safely inspect or change the heap. A **stop-the-world (STW)** pause is a period during which all Java threads have been brought to safepoints and held there while the JVM does work that requires them not to run.

### Why the JVM needs them

A collector that moves objects must update every reference to them, including references sitting in a thread's registers and stack slots. A thread halfway through an instruction sequence might have a reference in a register that compiled code has not yet written anywhere, or might be in the middle of initialising an object. If the collector moved the object at that moment, the thread would continue with a stale address. So the JVM can only scan or modify a thread's references at points where compiled code has published a precise **stack map** (oop map) saying which slots hold references. Those points are the safepoints.

Many non-GC operations need all threads at safepoints too: deoptimization of many methods ([[c2-deoptimization]]), revoking certain locks, class redefinition by agents, taking thread dumps (`jstack`), and some JVM housekeeping.

### How threads get there

Threads are not interrupted at arbitrary instructions. Instead, the JVM sets a flag, and each thread checks it at its next **safepoint poll**. In HotSpot, polls are placed at method returns and at loop back edges in compiled code, and the interpreter checks between bytecodes. Since JDK 10, HotSpot uses **thread-local handshakes**: each thread has its own polling page or word that the VM can arm individually, so operations that need to affect only some threads (or each thread one at a time) do not have to stop all of them.

Threads running native code (JNI) or blocked (waiting on a lock, sleeping, doing I/O) are already considered safe, because they cannot touch Java references in the meantime; if they try to return to Java code during a pause, they block until it ends. This state is sometimes called a **safe region**.

A global safepoint goes through phases:

| Phase | What happens |
|---|---|
| Request | VM thread arms the polls |
| Time-to-safepoint (TTSP) | Each running thread reaches its next poll and stops; the VM waits for the slowest |
| Operation | GC work (or other VM operation) runs while all threads are held |
| Resume | Polls disarmed, threads continue |

### Time-to-safepoint problems

The pause the application experiences is TTSP plus the operation. TTSP is normally microseconds, but one thread that takes long to reach a poll delays everybody. The classic cause is a **counted loop**: a loop with an `int` induction variable and a known bound. To make such loops faster, C2 historically omitted the safepoint poll inside them, so a loop over a large array might run for hundreds of milliseconds without checking. JDK 10 introduced **loop strip mining** (enabled by default with G1 and other collectors that care about latency), which splits long counted loops into chunks with a poll between chunks, largely fixing this. Large `System.arraycopy` calls and some intrinsics can still delay safepoints.

`-Xlog:safepoint` reports each safepoint's reason, TTSP and duration. When a GC log reports a 5 ms pause but request latency shows 100 ms stalls, TTSP is a prime suspect.

### Stop-the-world versus concurrent

Not all GC work is stop-the-world. **Concurrent** phases run on GC threads while application threads keep going — G1's concurrent marking, ZGC's concurrent mark and relocate. Even the most concurrent collectors still have brief STW phases, for example to scan thread stacks or to flip between phases; ZGC and Shenandoah keep these to well under a millisecond in typical configurations and, in current versions, process thread stacks concurrently too. "Pauseless" in marketing means "pauses not proportional to heap size", not zero.

> [!NOTE] Safepoint bias in profilers
> Some profilers sample threads only at safepoints, which makes code with polls look hotter than code without them. Tools such as async-profiler avoid this. See [[c2-async-profiler]].

## Write barriers and remembered sets {#c2-write-barriers}

A **write barrier** is a small piece of code the JIT and interpreter insert around every store of a reference into a heap object (such as `node.next = other`), so the collector can learn about pointer updates it would otherwise miss. A **remembered set** is the data structure, filled in by those barriers, that records which areas of the heap contain references into some other area.

They solve two different problems: partial collections need to find references *into* the area they collect, and concurrent collections need to stay correct while the program keeps changing the object graph.

### Problem 1: collecting part of the heap

A young collection traces only the young generation. But an old object might hold the only reference to a young object:

```java title="Fragment"
oldCache.latest = new Event();   // old object now refers to a young one
```

If the young collection ignores the old generation, it will think the new `Event` is unreachable and free it. Scanning the whole old generation on every young collection would be correct but would make young collections as expensive as full ones.

The solution is to treat **old-to-young references as extra roots**, and to track them as they are created. HotSpot divides the old generation into 512-byte **cards** and keeps a **card table** — one byte per card. The write barrier after each reference store marks the card containing the updated field as dirty:

```text
// after: obj.field = value
card_table[address_of(obj.field) >> 9] = DIRTY
```

That is a shift and a byte store — a couple of instructions. At the next young collection, the collector scans only the dirty cards for references into the young generation, then cleans them. Serial and Parallel use this unconditional card-marking barrier.

G1 refines it. It collects arbitrary sets of regions, so it needs to know, for each region, which other regions point into it. Its post-write barrier filters out stores that do not cross regions or that store `null`, and enqueues the remaining dirty cards; background refinement threads process them into a **per-region remembered set**. When G1 collects a region, it scans that region's remembered set rather than the whole heap. Remembered sets cost memory (sometimes a significant percentage of the heap in older JDK versions; newer releases reduced this considerably) and the refinement work costs CPU.

### Problem 2: marking while the program runs

When marking is concurrent, the program can change references behind the collector's back. Using the tri-colour vocabulary from earlier, the dangerous case is:

1. The collector has finished scanning object A (black) but not yet object B (grey), which refers to C (white).
2. The program executes `A.f = C` and then `B.g = null`.
3. Now C is reachable only from A, which the collector will not scan again, and no grey object refers to C. C stays white and is freed while still in use.

Collectors prevent this with one of two barrier strategies:

| Strategy | Barrier records | Used by |
|---|---|---|
| **Snapshot-at-the-beginning (SATB)** | The *old* value before a reference is overwritten (pre-write barrier), so everything reachable at the start of marking is marked | G1, Shenandoah |
| **Incremental update** | The *new* reference being stored into a black object, so the object is re-scanned | CMS (removed) |

In the example, SATB's pre-write barrier records C's old reference when `B.g = null` overwrites it, so C gets marked. The cost is that objects which die during marking survive this cycle (**floating garbage**) and are collected next time.

### Load barriers

ZGC and Shenandoah also *move* objects concurrently, which needs a different kind of barrier: a **load barrier** (read barrier) on reference loads from the heap. When a thread reads a reference, the barrier checks whether it points to an object that has been relocated; if so, it fixes the reference to the new address (and, in ZGC, may help relocate the object). ZGC encodes state in metadata bits of the pointer itself ("coloured pointers") so the check is a test of a few bits. This is why these collectors can compact without long pauses — and why they spend more CPU on ordinary code: loads are much more frequent than stores.

### The cost

Barriers are on the hot path of ordinary code, so they cost throughput. Card marking costs a few percent at most in typical code; G1's filtering and SATB barriers cost more; load barriers more still. Choosing a collector is partly choosing which barriers your code pays for, in exchange for shorter pauses. The JIT can omit barriers it proves unnecessary, for example on stores into an object just allocated in the young generation.

## Soft, weak and phantom references {#c2-reference-types}

Java's `java.lang.ref` package lets you hold a reference to an object *without* keeping it strongly reachable. An ordinary reference (`Object x = ...`) is a **strong reference**: as long as it is reachable, so is its target. A `SoftReference`, `WeakReference` or `PhantomReference` is an object that wraps a reference to another object, the **referent**, which the collector treats as less important, so the referent can be collected even while the wrapper is reachable.

### The reachability ladder

The collector classifies objects by the strongest kind of path that reaches them:

| Strength | Reached through | Collector behaviour | `get()` returns | Typical use |
|---|---|---|---|---|
| Strong | Ordinary references | Never collected | — | Normal code |
| Soft | Only via `SoftReference` | Cleared when memory is needed; always before `OutOfMemoryError` | Referent until cleared | Memory-sensitive caches (with caveats) |
| Weak | Only via `WeakReference` | Cleared at the next collection that processes it | Referent until cleared | Canonicalising maps, metadata attached to objects |
| Phantom | Only via `PhantomReference` | Enqueued after the referent is finalized-or-unreachable; used to trigger cleanup | Always `null` | Post-mortem cleanup (`Cleaner`) |

An object is *weakly reachable* if no strong or soft path reaches it but a weak one does, and so on. The ladder is about paths: an object referenced by a `WeakReference` *and* by a local variable is strongly reachable and safe.

### Reference queues

Each kind can be registered with a `ReferenceQueue`. When the collector clears a reference (or, for phantom references, decides the referent is phantom reachable), it **enqueues** the reference object, and your code can poll or block on the queue to learn that the referent has gone. This is how you clean up associated state — remove a map entry, release a native handle — without polling every reference.

```java title="Refs.java"
import java.lang.ref.Reference;
import java.lang.ref.ReferenceQueue;
import java.lang.ref.WeakReference;

public class Refs {
    public static void main(String[] args) throws InterruptedException {
        ReferenceQueue<Object> queue = new ReferenceQueue<>();
        Object strong = new Object();
        WeakReference<Object> onlyWeak = new WeakReference<>(new Object(), queue);
        WeakReference<Object> alsoStrong = new WeakReference<>(strong, queue);

        System.gc(); // a request; default HotSpot collectors honour it

        System.out.println("onlyWeak cleared:   " + (onlyWeak.get() == null));
        System.out.println("alsoStrong cleared: " + (alsoStrong.get() == null));
        Reference<?> polled = queue.remove(1_000);   // wait up to 1 s
        System.out.println("queued ref is onlyWeak: " + (polled == onlyWeak));

        Reference.reachabilityFence(strong);          // keep 'strong' alive to here
    }
}
```

```output
onlyWeak cleared:   true
alsoStrong cleared: false
queued ref is onlyWeak: true
```

This output was produced on OpenJDK 26 with G1 and with ZGC. It depends on `System.gc()` actually running a collection, which the specification does not guarantee (it would differ under `-XX:+DisableExplicitGC`), so treat it as a demonstration, not a test you can rely on. The object created inline had only the weak path, so its reference was cleared and enqueued. The other referent was still held by `strong`; the `reachabilityFence` call prevents the JIT from deciding `strong` is dead early.

### WeakHashMap

`WeakHashMap` holds its **keys** weakly. When a key becomes otherwise unreachable, its entry disappears on a later map operation (the map drains an internal reference queue). It is the standard tool for attaching extra data to objects you do not own, without preventing them from being collected:

```java title="WeakMap.java"
import java.util.Map;
import java.util.WeakHashMap;

public class WeakMap {
    public static void main(String[] args) throws InterruptedException {
        Map<Object, String> meta = new WeakHashMap<>();
        Object session = new Object();
        meta.put(session, "user=42");
        meta.put(new Object(), "orphan");
        System.out.println("before GC: " + meta.size());

        System.gc();
        Thread.sleep(100);
        System.out.println("after GC:  " + meta.size() + " " + meta.get(session));
    }
}
```

```output
before GC: 2
after GC:  1 user=42
```

(Again this relies on `System.gc()` running a collection.) Two pitfalls: values are held **strongly**, so a value that refers back to its own key keeps the key alive forever and the entry never goes; and keys are compared with `equals`, so `String` literals — which are interned and effectively permanent — make poor keys.

### Soft references and caches

Soft references look ideal for caches: keep data until memory is short. In practice they behave poorly. HotSpot clears soft references based on how recently they were accessed and how much free heap there is (governed by `-XX:SoftRefLRUPolicyMSPerMB`, 1,000 ms per free megabyte by default), so behaviour depends on heap size and collector. A large soft cache keeps the heap nearly full, causing more frequent and more expensive collections, and when it is cleared, everything tends to vanish at once. Most production systems use a bounded cache with explicit size or time-based eviction (Caffeine, for example) instead.

### Phantom references

A `PhantomReference`'s `get()` always returns `null`, so it can never resurrect its referent. Its only purpose is to tell you, through its queue, that the referent has become unreachable, so you can release resources that belonged to it. Since Java 9 the collector clears phantom references automatically when it enqueues them. Writing your own phantom-reference handling is rarely necessary; `Cleaner`, described next, packages it correctly.

> [!MISTAKE] Holding the referent strongly by accident
> A `WeakReference` stored next to a strong reference to the same object (in the same map value, a field, a lambda's captured variable) does nothing — the object stays strongly reachable. Check every path, including captures.

## Finalization, Cleaner and resource lifecycle {#c2-finalization-cleaner}

Some objects own resources the garbage collector knows nothing about: a file descriptor, a socket, a block of native memory, a lock in another process. Reclaiming the Java object does not release those resources. **Finalization** was Java's original mechanism for running cleanup when an object became unreachable; it is deprecated for removal. Its replacements are **explicit closing** with try-with-resources, and **`java.lang.ref.Cleaner`** as a safety net.

### Why finalize() failed

A class could override `Object.finalize()`. When the collector found such an object unreachable, instead of freeing it, it queued it for a dedicated **finalizer thread**, which called `finalize()`; only at a later collection, if the object was still unreachable, was its memory reclaimed. This design has serious problems:

- **No timing guarantee.** `finalize()` runs at some point after a collection notices the object, which may be much later or never (the JVM may exit first). A program that relies on it to close files can run out of file descriptors while plenty of unreachable `FileInputStream`s wait for finalization.
- **Resurrection.** `finalize()` can store `this` somewhere reachable, bringing the object back to life in a half-cleaned state; it will not be finalized again.
- **Performance.** Finalizable objects take at least two collections to reclaim, are tracked specially at allocation, and are processed by one thread; if objects are created faster than that thread runs `finalize()`, the queue and the heap grow until `OutOfMemoryError`.
- **No ordering, unpredictable threads, swallowed exceptions.** Exceptions thrown from `finalize()` are ignored, and finalizers can run in any order, even while other objects they use are being finalized.
- **Security.** A subclass's finalizer could run on an object whose constructor threw, a known attack vector.

`finalize()` was deprecated in Java 9, and JEP 421 (Java 18) deprecated finalization for removal. `java --finalization=disabled` (Java 18+) turns it off entirely so you can test whether your application or libraries depend on it.

### First choice: close explicitly

The correct way to release a resource is to release it **when you are done**, deterministically. Make the owning class implement `AutoCloseable` and use try-with-resources:

```java title="Fragment"
try (var in = Files.newInputStream(path)) {
    // use in
} // in.close() runs here, even if an exception was thrown
```

This is immediate, ordered, exception-aware and independent of the collector. Everything else in this section is a backup for code that forgets.

### Safety net: Cleaner

`java.lang.ref.Cleaner` (Java 9+) lets you register a cleanup action to run after an object becomes phantom reachable. It uses phantom references internally, so the object cannot be resurrected, and the action runs on the Cleaner's own thread. The recommended pattern combines it with `AutoCloseable`, so explicit `close()` does the work in the normal case and the Cleaner catches objects that were never closed:

```java title="CleanerDemo.java"
import java.lang.ref.Cleaner;

public class CleanerDemo {
    private static final Cleaner CLEANER = Cleaner.create();

    // The cleanup action must not refer back to the NativeBuffer itself.
    private record Release(String name) implements Runnable {
        public void run() { System.out.println("released " + name); }
    }

    static final class NativeBuffer implements AutoCloseable {
        private final Cleaner.Cleanable cleanable;

        NativeBuffer(String name) {
            System.out.println("allocated " + name);
            this.cleanable = CLEANER.register(this, new Release(name));
        }

        @Override
        public void close() { cleanable.clean(); } // runs the action at most once
    }

    public static void main(String[] args) throws InterruptedException {
        try (NativeBuffer b = new NativeBuffer("A")) {
            System.out.println("using A");
        }
        new NativeBuffer("B"); // never closed: only the Cleaner can help
        System.gc();
        Thread.sleep(200);
        System.out.println("main done");
    }
}
```

```output
allocated A
using A
released A
allocated B
released B
main done
```

Buffer A is released deterministically by `close()`, at the end of the `try` block. Buffer B is never closed; after it became unreachable and `System.gc()` ran a collection, the Cleaner thread ran its action. The line `released B` depends on that collection happening within the 200 ms sleep, so in a real program its timing is unpredictable — which is exactly why the Cleaner is a safety net and not the plan.

Three rules make Cleaner work:

1. **The action must not capture the object being cleaned.** If `Release` held a reference to the `NativeBuffer` (a lambda using `this`, or a non-static inner class), the object would stay reachable from the Cleaner forever and never be cleaned. Put only the resource handle — a file descriptor number, a native address — in the action, and make it a static nested class or record.
2. **`clean()` runs the action at most once**, whether called by `close()` or by the Cleaner, so double release cannot happen.
3. **Share a Cleaner.** Each `Cleaner.create()` starts a thread; a library typically uses one static instance.

### Resource lifecycle in practice

The JDK follows this pattern: direct `ByteBuffer`s free their native memory through a Cleaner, and file streams have replaced their finalizers with Cleaner-based cleanup. That is also why heavy use of direct buffers without explicit control can exhaust native memory while the heap looks fine — the native memory is released only when a GC finds the buffers unreachable (see [[c2-direct-memory]]).

For long-lived resources, owners such as connection pools, executors and frameworks (Spring's bean destruction callbacks, `@PreDestroy`) give the resource an explicit lifecycle tied to the application, not to garbage collection.

## In real systems

**Collector selection** is a choice among these building blocks: Parallel's STW copy and compact give the highest throughput; G1's evacuation and SATB marking bound pauses; ZGC's load barriers and concurrent relocation keep pauses independent of heap size at the cost of more CPU. Knowing the mechanisms tells you what each will cost on your workload.

**Long pauses that GC logs do not explain** are often time-to-safepoint problems; check `-Xlog:safepoint` and JFR's safepoint events.

**Cleanup bugs** — file-descriptor exhaustion, native memory growth — usually come from resources left to the collector. Look for missing try-with-resources and for libraries still using finalizers (run with `--finalization=disabled` in a test environment).

**Caches** built on `SoftReference` or `WeakHashMap` should be reviewed against their actual behaviour; a bounded cache with explicit eviction is usually more predictable.

## Trade-offs and alternatives

| Choice | Gains | Costs |
|---|---|---|
| Copying | Fast for few survivors, no fragmentation, bump allocation | Needs empty space; poor for areas where most objects live |
| Mark-compact | No fragmentation, no spare space | Multiple passes; STW in simple forms |
| Mark-sweep | No moving, easy to make concurrent | Fragmentation, slower allocation |
| Concurrent marking + barriers | Short pauses | Barrier CPU cost, floating garbage, complexity |
| Weak/soft references | Collector-aware caches and metadata | Unpredictable timing; soft refs hurt GC |
| Cleaner | Safe fallback cleanup | Unpredictable timing; must avoid capturing the object |

## Common mistakes

**Relying on `finalize()` or Cleaner to close resources.** Both run at an unpredictable time, if at all. Close explicitly; use Cleaner only as a backstop.

**Capturing `this` in a Cleaner action.** The object then never becomes phantom reachable. Use a static nested class or record holding only the raw resource.

**Using `SoftReference` as a general cache.** It produces full heaps and sudden mass eviction. Use a bounded cache.

**Expecting `WeakHashMap` to evict entries whose value references the key.** The strong value keeps the key reachable.

**Blaming the GC for a long pause without checking time-to-safepoint.** The pause includes waiting for all threads to reach a poll; a thread stuck in a long loop or copy can dominate.

**Assuming concurrent collectors are free.** Their barriers cost CPU on ordinary code, and they need headroom to finish concurrent cycles before allocation outpaces them.

## Interview perspective

**"Compare copying and mark-compact collection."** Copying is proportional to live data and needs spare space, so it suits the young generation; mark-compact needs no spare space but makes several passes over the heap, so it suits the old generation and full GCs. Mark-sweep avoids moving but fragments.

**"What is a safepoint?"** A point where a thread's references are precisely known, reached via polls at back edges and returns. Stop-the-world operations wait for every thread to reach one. A strong answer mentions time-to-safepoint and counted loops (and loop strip mining as the fix).

**"Why do we need write barriers?"** Partial collections need old-to-young (or cross-region) references as roots — card tables and remembered sets track them. Concurrent marking needs to know about pointer changes during marking — SATB in G1. Follow-up: load barriers in ZGC for concurrent relocation.

**"Difference between weak and soft references? When would you use phantom?"** Weak: cleared at the next relevant GC; for metadata maps and canonicalisation. Soft: cleared under memory pressure; caches, with caveats. Phantom: `get()` is always `null`; post-mortem cleanup through a queue, as Cleaner does.

**"Why is finalize() deprecated and what replaces it?"** Unpredictable timing, resurrection, performance and security problems; replaced by try-with-resources for deterministic release and Cleaner as a safety net.

## Practice

1. Draw the heap after a mark-sweep, a mark-compact and a copy of the same five-object heap where objects 2 and 4 are dead. Mark where the next allocation goes in each.
2. Run any allocation-heavy program with `-Xlog:safepoint` and find the slowest time-to-safepoint.
3. Write a `WeakHashMap` example where the value refers to its key, and show the entry is never removed.
4. Convert a class that overrides `finalize()` to close a native handle into one that implements `AutoCloseable` and registers a Cleaner action. Explain why your action class is static.

```quiz
Q: Why are HotSpot's young collections implemented by copying rather than mark-sweep?
- [ ] Copying never needs to stop application threads
- [x] Copying costs work proportional to live objects, which are few in the young generation, and leaves contiguous free space for fast allocation
- [ ] Mark-sweep cannot handle cycles
- [ ] Copying uses less memory than any other technique
> Most young objects are dead, so copying only the survivors is cheap, and emptying Eden wholesale lets allocation continue with a simple bump pointer. Copying needs an empty to-space, so it uses more memory, not less, and all tracing collectors handle cycles.
```

```quiz
Q: A GC log shows a 3 ms young pause, but your service saw a 250 ms stall at the same moment. Which explanation fits best?
- [ ] The log rounds pause times down
- [ ] Concurrent marking was running
- [x] Time-to-safepoint: one thread took a long time to reach a safepoint poll, and the others were already stopped waiting for it
- [ ] The survivor space overflowed
> A stop-the-world pause starts when the VM requests a safepoint, but the collector cannot begin until every thread arrives. A thread in a long poll-free loop or copy delays the start, and every already-stopped thread waits. `-Xlog:safepoint` shows this separately from the GC pause.
```

```quiz
Q: You need to attach extra data to objects owned by a library, without preventing those objects from being garbage collected. What should you use?
- [ ] A `HashMap` from object to data
- [ ] A map of `SoftReference` values
- [x] A `WeakHashMap` keyed by the library objects, with values that do not refer back to their keys
- [ ] A `PhantomReference` per object
> `WeakHashMap` holds keys weakly, so entries go away once the library drops its objects. A plain `HashMap` keeps them alive forever. Phantom references cannot return their referent, so they cannot be used to look data up.
```

```quiz
Q: In a Cleaner-based class, why must the cleanup action not be a lambda that uses `this`?
- [ ] Lambdas cannot implement `Runnable`
- [ ] The Cleaner runs actions on another thread, and `this` is not thread-safe
- [x] The Cleaner holds the action strongly, so capturing `this` keeps the object reachable and it is never cleaned
- [ ] `clean()` would run the action twice
> Cleaner keeps registered actions reachable until they run. If the action refers to the object, that object never becomes phantom reachable, so the action never runs and the resource leaks. Keep only the raw resource handle in a static nested class or record.
```

## Quick revision {#quick-revision}

- Mark: traverse from roots; tri-colour (white unseen, grey queued, black scanned); cost ∝ live.
- Sweep: free unmarked in place; free lists; fragmentation; cost ∝ heap.
- Compact: compute forwarding addresses, update references, move; no fragmentation; several passes.
- Copy: evacuate live objects to to-space with forwarding pointers; cost ∝ live; needs empty space; young gen and G1 evacuation.
- Serial/Parallel: copy young, mark-compact old (STW). G1: evacuate regions, concurrent mark. ZGC/Shenandoah: concurrent mark and relocate.
- Safepoint: thread state precisely known; polls at back edges/returns; JNI and blocked threads already safe.
- STW pause = time-to-safepoint + operation; counted loops once delayed TTSP; loop strip mining (JDK 10) fixes most.
- Thread-local handshakes (JDK 10): per-thread operations without a global safepoint.
- Write barrier: code on every reference store. Card table (512-byte cards) for old-to-young; G1 per-region remembered sets.
- Concurrent marking barriers: SATB (G1, Shenandoah) vs incremental update (CMS). Floating garbage is the cost.
- Load barriers (ZGC, Shenandoah) fix references to moved objects on read.
- Strong > soft > weak > phantom. Soft: cleared under pressure; weak: next GC; phantom: `get()` null, used for cleanup.
- `ReferenceQueue` tells you a referent is gone. `WeakHashMap`: weak keys, strong values.
- `finalize()` deprecated (Java 9), finalization deprecated for removal (JEP 421, Java 18). Use try-with-resources; Cleaner as safety net; action must not capture the object.

## Key takeaways {#key-takeaways}

- All HotSpot collectors are combinations of marking, sweeping, compacting and copying, chosen per generation or region.
- Copying is ideal where few objects survive; compaction avoids fragmentation where most do.
- Stop-the-world work needs every thread at a safepoint, and waiting for the slowest thread can dominate a pause.
- Write barriers and remembered sets let collectors collect part of the heap or run concurrently without missing references, at a throughput cost.
- Weak references and `WeakHashMap` suit metadata and canonical maps; soft references make unpredictable caches; phantom references power cleanup.
- Release resources explicitly with try-with-resources; Cleaner is a backstop, and finalization is on its way out.
