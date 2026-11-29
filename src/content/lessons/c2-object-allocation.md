---
summary: Every `new` in Java turns into a few machine instructions that carve memory out of the heap, write a header and zero the fields. You will learn how HotSpot makes allocation that cheap with thread-local buffers, what an object costs in bytes, how compressed pointers and escape analysis reduce that cost, and how an object moves through Eden, survivor spaces and the old generation.
difficulty: advanced
minutes: 55
objectives:
  - Explain what the JVM does when `new` executes, from TLAB bump to constructor call
  - Calculate the size of a simple object on 64-bit HotSpot, including header and padding
  - Explain how compressed oops and compressed class pointers work and when they are disabled
  - Describe escape analysis and scalar replacement and demonstrate their effect on allocation
  - Trace an object's lifecycle through Eden, survivor spaces and promotion to the old generation
---

## Introduction

Java programs allocate a lot. A web request that parses some JSON, builds a few domain objects and renders a response can easily create thousands of short-lived objects: strings, boxed numbers, iterators, lambdas, builders. If each `new` took a lock on a shared heap or searched a free list the way a general-purpose `malloc` might, Java would be slow. Instead, in HotSpot an ordinary allocation is usually a pointer increment in memory that belongs to the current thread, followed by writing a header and zeroing a few words.

This lesson follows one object from birth to old age. It starts with what happens on `new`, then looks at the **thread-local allocation buffer** that makes the fast path fast, the **object header** every object carries, the **compressed oops** trick that shrinks references, **escape analysis** that can make an allocation disappear altogether, and the generational **lifecycle** that decides where a surviving object ends up. Along the way you will learn to estimate what an object costs, which is the basis of reasoning about memory footprint and GC pressure.

Everything here describes HotSpot, the JVM in OpenJDK and most commercial JDKs, on a 64-bit platform. The Java language guarantees none of these details; they are implementation choices that have been stable for years, and where they changed recently the version is named.

## Before you start

- **Stack vs heap** — objects live on the shared heap; references live in stack frames or other objects. See [[c2-stack-vs-heap]] and [[c2-heap-area]].
- **Class loading** — a class is loaded and initialized before its first instance is created. See [[c2-class-loading]].
- **Garbage collection basics** — what reachability means and that the GC reclaims unreachable objects. See [[c2-garbage-collection]] and [[c2-gc-reachability]].
- **The JIT compiler** — hot methods are compiled to native code with optimisations. See [[c2-jit]].

## The intuition

Picture a bakery with one long counter of empty trays (the heap's Eden space). If every baker walked to a manager to ask for a tray each time they made a pastry, the manager would become the bottleneck. Instead, each baker takes a stack of twenty trays to their own station in one trip. Placing a pastry is then instant: put it on the next tray and move a finger along. Only when a baker's stack runs out do they go back for another twenty. That stack of trays is a TLAB.

Most pastries are eaten within minutes. Every so often, the counter is cleared: the few pastries still wanted are moved to a smaller holding shelf (a survivor space), and everything else is thrown out at once without looking at it. A pastry that is still wanted after many clearings goes to the long-term display (the old generation). The analogy is good on one point that matters: clearing cost depends on what *survives*, not on how much was made.

## What happens on `new`

When the bytecode `new com/shop/Point` runs, followed by the constructor call `invokespecial Point.<init>`, HotSpot goes through these steps:

1. **Make sure the class is ready.** Resolve the constant-pool reference and, on first use, load, link and initialize `Point` ([[c2-loading-linking-init]]). After that, the class's **instance size** is a known constant, computed when the class was laid out.
2. **Find memory.** Try the fast path: bump the pointer in the current thread's TLAB by the instance size. If the TLAB has too little room, take the slow path: get a new TLAB or allocate directly in Eden, and possibly trigger a garbage collection first.
3. **Zero the memory.** All fields are set to `0`, `false` or `null`. This is why Java fields have default values; the JVM pays for it by zeroing (often done in bulk when the TLAB is handed out).
4. **Write the header.** Set the mark word and the pointer to the class's metadata, so the object knows its type.
5. **Run the constructor.** Field initialisers and the constructor body execute, starting with the superclass constructor chain.
6. **Publish the reference.** The reference to the new object is pushed onto the operand stack and typically stored in a local or field.

In compiled code, steps 2–4 for a small object are inlined into roughly a dozen machine instructions. The interpreter does the same through a template. Only steps 1 (once per class) and the slow path in step 2 are expensive.

## TLAB Fast-Path Allocation {#c2-tlab}

A **Thread-Local Allocation Buffer (TLAB)** is a chunk of the heap's Eden space that is handed to one thread for its exclusive use. Inside its TLAB, a thread can allocate objects with no locking and no atomic instructions: it keeps two pointers, `top` (the next free byte) and `end`, and allocating `n` bytes means checking that `top + n <= end` and then setting `top += n`. This is called **bump-the-pointer allocation**.

### Why it is needed

Eden is shared by every thread. Without TLABs, two threads allocating at the same moment would race to move the same `top` pointer, so every allocation would need an atomic compare-and-swap on that shared pointer (see [[c3-cas]]). Under load from dozens of threads, that one memory location would bounce between CPU caches and become a bottleneck. TLABs move the contention from "every object" to "every TLAB refill", which is orders of magnitude less frequent. TLABs are on by default (`-XX:+UseTLAB`), and you should never need to turn them off.

### The fast path and the slow path

```mermaid title="Allocating an object of size n"
flowchart TD
  A["new Point()"] --> B{"top + n fits in TLAB?"}
  B -->|yes| C["top += n (fast path)"]
  B -->|no| D{"remaining TLAB space small?"}
  D -->|yes| E["retire TLAB, get a new one from Eden"]
  D -->|no| F["allocate this object directly in Eden"]
  E --> G{"Eden has room?"}
  G -->|no| H["minor GC, then retry"]
  G -->|yes| C
  F --> G
```

When the object does not fit, HotSpot decides between two options. If the space left in the TLAB is small (below a refill-waste threshold), it **retires** the TLAB, fills the unused tail with a filler object so the heap remains walkable, and takes a fresh TLAB from Eden with an atomic operation. If the space left is still large, throwing it away would waste memory, so it allocates *this one object* directly in Eden (an "outside TLAB" allocation, also using an atomic operation) and keeps the TLAB. Very large objects, bigger than any TLAB, always go outside. If Eden itself is full, the thread triggers a minor collection and retries.

### Sizing

TLABs are not fixed in size. With `-XX:+ResizeTLAB` (the default), HotSpot adapts each thread's TLAB size to its allocation rate, aiming for each thread to refill a modest number of times between collections. Threads that allocate a lot get larger TLABs. You can set `-XX:TLABSize` and related flags, but tuning them is rarely useful; the adaptive policy is good.

### Observing TLAB behaviour

Java Flight Recorder (JFR) records allocations with events `jdk.ObjectAllocationInNewTLAB` (an allocation that caused a TLAB refill) and `jdk.ObjectAllocationOutsideTLAB`, and since JDK 16 a throttled `jdk.ObjectAllocationSample` event that is cheap enough to leave on. Allocation profilers such as async-profiler sample these same slow-path points, which is why they can attribute allocations to stack traces with low overhead. See [[c2-jfr-jmc]] and [[c2-async-profiler]].

> [!NOTE] TLABs are private for allocation, not for reading
> Once allocated, an object in a TLAB is an ordinary heap object. Other threads can see it as soon as a reference is published to them. "Thread-local" refers only to who may carve new objects out of that chunk.

## Object Header, Mark Word & Klass Pointer {#c2-object-header}

Every object on the HotSpot heap starts with an **object header**, a few words of metadata that the JVM itself needs, placed before the object's fields. On 64-bit HotSpot with default settings, the header consists of an 8-byte **mark word** and a 4-byte compressed **klass pointer**: 12 bytes before the first field. Arrays add a 4-byte length field. The whole object is then padded so its size is a multiple of 8 bytes.

### The mark word

The **mark word** is a 64-bit field that HotSpot uses for several purposes, and its layout changes with the object's state. In the normal, unlocked state it holds:

- the **identity hash code** (31 bits), computed lazily the first time `System.identityHashCode` or a non-overridden `Object.hashCode()` is called, and stored so it never changes;
- the object's **GC age** (4 bits), the number of young collections it has survived, which is why the tenuring threshold cannot exceed 15;
- **lock bits** describing the object's locking state.

When a thread `synchronized`s on the object, the mark word is used for locking: it can point to a lock record on the owning thread's stack or to an inflated monitor structure, and the displaced hash code is kept there. During GC, the mark word can hold a forwarding pointer to the object's new location. Biased locking, which once also stored a thread ID here, was disabled by default in JDK 15 and removed in JDK 18. See [[c3-monitor-lock]].

### The klass pointer

The **klass pointer** points to the class's metadata (`Klass`) in Metaspace. It is how the JVM knows, given an object, what type it is: for virtual method dispatch, `instanceof`, casts, and for the GC to know which words are references. With **compressed class pointers** (the default on 64-bit), it is a 32-bit offset into the compressed class space rather than a full 64-bit address. See [[c2-metaspace]].

### Calculating object sizes

Fields follow the header. HotSpot reorders fields to pack them tightly (larger types first, and it can fill the 4-byte gap after the 12-byte header with an `int` or smaller fields), then pads to an 8-byte boundary.

| Object | Header | Fields | Padding | Total |
|---|---|---|---|---|
| `new Object()` | 12 | 0 | 4 | **16** |
| `record Point(int x, int y)` | 12 | 4 + 4 | 4 | **24** |
| class with one `boolean` | 12 | 1 | 3 | **16** |
| class with one `long` | 12 | 8 | 4 | **24** |
| `Integer` | 12 | 4 | 0 | **16** |
| `new int[0]` | 12 + 4 length | 0 | 0 | **16** |
| `new int[3]` | 16 | 12 | 4 | **32** |
| `new byte[10]` | 16 | 10 | 6 | **32** |

These figures assume compressed oops and compressed class pointers, the default for heaps under 32 GB. Without them (for example, with a heap of 32 GB or more), references grow to 8 bytes and, in older JDKs, the header to 16 bytes. You can measure layouts exactly with the OpenJDK tool JOL (Java Object Layout); the escape analysis demo later in this lesson also confirms 24 bytes per `Point` by measuring allocated bytes.

The consequence for design: small objects are mostly overhead. An `Integer` uses 16 bytes to carry 4 bytes of data, plus a 4-byte reference wherever it is stored. A `List<Integer>` of a million elements costs roughly 20 MB, while an `int[]` of a million elements costs 4 MB. That is why primitive arrays and primitive-specialised collections matter for bulk data. See [[c1-autoboxing]].

### Compact object headers

JDK 24 introduced **compact object headers** (JEP 450, experimental), which merge the klass pointer into the mark word to make the header 8 bytes; JDK 25 made it a product feature (JEP 519), still off by default and enabled with `-XX:+UseCompactObjectHeaders`. With it, `new Object()` and a one-`int` object both take 16 bytes and many small objects shrink by 4–8 bytes, and the JEP reports double-digit percentage reductions in heap use on some benchmarks. The rest of this lesson uses the default 12-byte header.

## Compressed Oops {#c2-compressed-oops}

An **oop** ("ordinary object pointer") is HotSpot's name for a reference to a heap object. On a 64-bit JVM, a raw pointer is 8 bytes. **Compressed oops** store references as 32-bit values instead, cutting the size of every reference field, every array of references and the klass pointer in half, while still letting the heap grow far beyond the 4 GB that 32 bits could normally address.

### How 32 bits can address 32 GB

The trick relies on alignment. HotSpot places every object at an address that is a multiple of 8 bytes, so the lowest three bits of any object address are always zero and carry no information. A compressed oop stores the address shifted right by three bits. To use it, the JVM shifts left by three and adds a heap base:

```text
address = heap_base + (compressed_oop << 3)
```

A 32-bit value can name 2^32 distinct 8-byte-aligned slots, which is 2^32 × 8 = 32 GB of addressable heap. The decode costs one shift and possibly one add, often folded into the addressing mode of the load instruction, so the overhead is negligible compared to the memory and cache savings.

HotSpot picks the cheapest encoding the heap's position allows. If the heap fits below 4 GB of virtual address space, no shift or base is needed ("unscaled"). If it fits below 32 GB, only the shift is needed ("zero-based"). Otherwise both shift and base are used. You can see the chosen mode with `java -Xlog:gc+heap+coops=info -version`.

### When they are on and off

Compressed oops are enabled by default on 64-bit HotSpot when the maximum heap is below about 32 GB (`-XX:+UseCompressedOops`). Set `-Xmx` to 32 GB or more and the JVM silently switches to full 64-bit references. This creates the well-known **32 GB cliff**: a heap of `-Xmx32g` can hold *fewer* objects than `-Xmx31g`, because every reference doubles in size. A common rule of thumb is to stay below roughly 31 GB, or jump well beyond it (48 GB or more) so the extra space outweighs the larger pointers. Raising object alignment with `-XX:ObjectAlignmentInBytes=16` extends compressed oops to 64 GB, at the cost of more padding per object.

**Compressed class pointers** (`-XX:+UseCompressedClassPointers`) apply the same idea to the klass pointer in each header. Since JDK 15 they are independent of compressed oops, so even large heaps keep a 4-byte klass pointer. ZGC does not use compressed oops at all; its references are always 64-bit because it stores metadata ("colour") bits in them. See [[c2-zgc]].

### Why it matters

Reference-heavy data structures such as `HashMap`, linked lists and object graphs are made largely of pointers. Halving each pointer shrinks them substantially, which means more objects fit in CPU caches, fewer GCs happen, and memory bandwidth goes further. For most applications compressed oops are free performance, and the main operational lesson is not to cross 32 GB by accident.

## Escape Analysis & Scalar Replacement {#c2-escape-analysis}

**Escape analysis** is an analysis performed by HotSpot's C2 JIT compiler to determine whether an object created in a method can be seen outside that method (or thread). An object **escapes** if a reference to it is returned, stored in a field or static, passed to a method that is not inlined, or otherwise made reachable from elsewhere. If the analysis proves that an object does not escape, the compiler can avoid allocating it on the heap at all.

### What the compiler does with the result

HotSpot uses the result for two optimisations:

- **Scalar replacement.** A non-escaping object is broken into its fields, which become ordinary local values that the compiler can keep in CPU registers or the stack frame. The object never exists as a block of memory with a header; there is nothing for the GC to track or collect. HotSpot does not allocate whole objects "on the stack"; scalar replacement is what it does instead.
- **Lock elision.** Synchronization on an object that no other thread can see is useless, so the compiler removes it (for example, the internal locks of a `StringBuffer` used only locally).

Escape analysis is on by default in the C2 compiler (`-XX:+DoEscapeAnalysis`). It applies only to compiled code, so it starts helping only once a method is hot enough for C2.

### A measurable demonstration

The following program creates ten million `Point` records in a loop, each used only within one iteration. It warms up the method so the JIT compiles it, then measures how many bytes the current thread allocated using HotSpot's `com.sun.management.ThreadMXBean`.

```java title="Escape.java"
import java.lang.management.ManagementFactory;

public class Escape {
    record Point(int x, int y) {}

    static long sumDistances(int n) {
        long total = 0;
        for (int i = 0; i < n; i++) {
            Point p = new Point(i, i + 1);   // never leaves this method
            total += p.x() + p.y();
        }
        return total;
    }

    public static void main(String[] args) {
        var bean = (com.sun.management.ThreadMXBean) ManagementFactory.getThreadMXBean();
        long id = Thread.currentThread().threadId();
        for (int warm = 0; warm < 20; warm++) sumDistances(1_000_000); // let the JIT compile it
        long before = bean.getThreadAllocatedBytes(id);
        long result = sumDistances(10_000_000);
        long after = bean.getThreadAllocatedBytes(id);
        System.out.println("result = " + result);
        System.out.println("allocated ~" + (after - before) / (1024 * 1024) + " MB for 10M points");
    }
}
```

Run with default settings (`java Escape`):

```output
result = 100000000000000
allocated ~0 MB for 10M points
```

Run with escape analysis turned off (`java -XX:-DoEscapeAnalysis Escape`):

```output
result = 100000000000000
allocated ~228 MB for 10M points
```

These outputs were produced on OpenJDK 26 on a 64-bit machine; they depend on the JIT having compiled `sumDistances` with C2 during warm-up, so on another JVM, with fewer warm-up iterations, or in an environment without C2 (such as an in-browser JVM), the first number may be larger. With escape analysis on, C2 inlines the `Point` constructor and accessors, sees that `p` never escapes, and replaces it with two `int` locals: no allocation happens. With it off, every iteration allocates a real 24-byte object, and 10,000,000 × 24 bytes ≈ 228 MB, which confirms the object size calculated in the header section.

### Why it is not guaranteed

Escape analysis is fragile, and you should treat it as a bonus rather than something to design around:

- It depends on **inlining**. If the constructor or a method the object is passed to is not inlined (too large, too deep, a megamorphic call), the compiler must assume the object escapes. See [[c2-inlining]].
- It only works in **C2-compiled** code; interpreted and C1-compiled code always allocate.
- An object that escapes on *any* path through the method (for example, stored in a field only in a rare error branch) is not scalar-replaced, although C2 can sometimes allocate only on that path.
- If compiled code is **deoptimized** (see [[c2-deoptimization]]), the JVM rematerialises scalar-replaced objects on the heap and continues in the interpreter.
- Arrays are scalar-replaced only when small and indexed by constants.

The practical advice: write clear code with small, short-lived objects, such as iterators, `Optional`, records for intermediate results. The JIT frequently removes them. Profile before restructuring code to avoid allocation.

## Eden, Survivor & Promotion {#c2-allocation-lifecycle}

The **allocation lifecycle** is the path an object follows through the generations of HotSpot's heap: it is born in **Eden**, may be copied between two **survivor spaces** while it keeps surviving young collections, and is **promoted** (tenured) to the **old generation** once it has survived long enough. Generational collectors (Serial, Parallel, G1, and generational ZGC and Shenandoah) are all built around this flow, because of the **weak generational hypothesis**: most objects die young, and the few that survive tend to live a long time.

### The spaces

The young generation consists of Eden plus two equally sized survivor spaces, often called S0 and S1 (or "from" and "to"). At any moment one survivor space holds objects and the other is empty. The old generation holds long-lived objects. In G1, these are not fixed contiguous areas but sets of regions, and the young generation's size is adjusted to meet pause-time goals, but the logical flow is the same. See [[c2-gc-generations]] and [[c2-g1-gc]].

### A minor collection, step by step

New objects are allocated in Eden via TLABs. When Eden fills up, a **minor GC** (young collection) runs:

1. The collector finds live young objects, starting from the GC roots (thread stacks, static fields, and so on) plus any old-generation objects that point into the young generation. Those old-to-young pointers are tracked by a **card table** (or G1's remembered sets), maintained by write barriers, so the collector does not have to scan the entire old generation. See [[c2-write-barriers]].
2. Live objects from Eden and the occupied survivor space are **copied** into the empty survivor space, and each copied object's age in its mark word goes up by one.
3. Objects whose age has reached the **tenuring threshold** are copied to the old generation instead.
4. Eden and the old survivor space are now entirely garbage and are reset in one step. The two survivor spaces swap roles.

The cost of a minor GC is proportional to the number of *live* objects copied, not the size of Eden. A gigabyte of Eden that contains only a few megabytes of live data is collected quickly. That is why allocating many short-lived objects is cheap in Java, and why the fast path can be a simple bump: memory is never freed object by object, but reclaimed wholesale.

### An example timeline

Suppose a service allocates a request-scoped `List` (dies at the end of the request) and loads a configuration object into a cache (lives forever), with a tenuring threshold of 3:

| Event | Request list | Cached config |
|---|---|---|
| Allocated | Eden, age 0 | Eden, age 0 |
| Request ends | unreachable | reachable from cache |
| Minor GC 1 | reclaimed with Eden, never copied | copied to S1, age 1 |
| Minor GC 2 | – | copied to S0, age 2 |
| Minor GC 3 | – | age reaches 3: promoted to old |
| Later | – | stays in old until a mixed/major collection finds it dead |

### Promotion rules

The tenuring threshold is adaptive. `-XX:MaxTenuringThreshold` sets its upper bound, 15 by default (the most the 4-bit age field can hold) for G1 and Parallel. HotSpot lowers the actual threshold when survivor spaces are getting full, aiming to keep their occupancy near `-XX:TargetSurvivorRatio` (50%). If survivors do not fit in the survivor space at all, the overflow is promoted immediately regardless of age, called **premature promotion**.

Some objects skip the young generation. In G1, an object of at least half a region's size is a **humongous object** and is allocated directly in contiguous old-generation regions. Region size is 1–32 MB depending on heap size (and up to 512 MB since JDK 18), so a 4 MB byte array on a heap with 4 MB regions is humongous. Serial and Parallel can also allocate very large objects directly in the old generation when they do not fit in the young generation.

### Why the lifecycle matters

Problems appear when objects live "medium" lengths: long enough to survive a few minor GCs and be promoted, but not forever. Session data, per-batch buffers or caches with short expiry may be promoted and then die in the old generation, where collecting them is more expensive (G1 mixed collections, or a full GC). This is **promotion pressure**, and symptoms are a steadily climbing old generation between collections and frequent mixed or full GCs. Fixes include reducing the lifetime or size of such objects, enlarging the young generation so they die there, or rethinking caches. Read GC logs (`-Xlog:gc*`) to see promotion rates. See [[c2-minor-major-full]] and [[c2-gc-logs]].

## How it works internally

The full path of `new Point(1, 2)` in a hot, compiled method that lets the object escape:

```mermaid title="From new to old generation"
sequenceDiagram
  participant T as Thread (compiled code)
  participant L as TLAB
  participant E as Eden
  participant G as Minor GC
  participant O as Old generation
  T->>L: bump top by 24 bytes
  L-->>T: address (header written, fields zeroed)
  T->>T: run constructor, store reference
  Note over L,E: TLAB exhausted later
  T->>E: request new TLAB
  E-->>G: Eden full, trigger minor GC
  G->>G: copy survivors to survivor space, age + 1
  G->>O: promote objects at tenuring threshold
```

Two further details complete the picture. First, the JIT's allocation fast path writes the header with the class's prototype mark word and the compressed klass pointer, and the memory is already zero because Eden memory is zeroed when TLABs are handed out (or as part of the fast path). Second, before an object reference is published to another thread, the constructor's writes must be visible; the Java Memory Model guarantees this for `final` fields ([[c3-final-field-semantics]]), and otherwise requires safe publication ([[c3-safe-publication]]).

## In real systems

**Allocation rate is a first-class metric.** A service allocating 1 GB/s with a 500 MB Eden does a minor GC every half second. Reducing allocation (avoiding needless boxing, reusing builders in hot loops, streaming instead of materialising lists) lowers GC frequency and CPU. Measure it with GC logs, `jstat -gc`, JFR allocation events, or async-profiler's allocation mode before optimising.

**Large heaps and the 32 GB cliff.** Teams sizing databases, search engines (Elasticsearch documents the advice to stay below the compressed oops threshold) and caches keep heaps under about 31 GB, and scale out instead of up.

**Footprint estimation.** Knowing that an empty `HashMap` entry costs about 32 bytes plus its key and value lets you estimate that caching 10 million entries of boxed `Long` to `String` needs well over a gigabyte, before writing the code.

**Pooling is usually wrong.** Object pools made sense with slow allocators. On HotSpot, pooled objects survive into the old generation and must be tracked by card tables, often costing more than they save. Pools still make sense for objects that are expensive to *initialise* (database connections, threads, direct buffers), not for cheap ones.

## Trade-offs and alternatives

TLAB bump allocation is extremely fast, but its speed depends on the collector being able to compact or copy memory so that free space stays contiguous; this is part of why Java's collectors move objects. Generational collection makes short-lived objects nearly free but penalises medium-lived ones. Compressed oops save memory at a negligible decoding cost, but impose a heap-size cliff. Escape analysis can remove allocations entirely, but is not reliable enough to design for.

Alternatives for allocation-sensitive code: primitive arrays instead of collections of boxed values; flat data layouts (parallel arrays, or one `long[]` encoding several fields); off-heap memory for very large data sets ([[c2-direct-memory]]); and, in the future, value classes from Project Valhalla, which aim to let identity-free objects be stored flat without headers. For most code, the right choice is to write normal object-oriented code and let TLABs, the young generation and the JIT do their work, then profile.

## Common mistakes

**Thinking `new` is expensive.** The common case is a few instructions. What costs is *keeping* objects alive (copying survivors, promotion) and very high allocation rates, not allocation itself.

**Assuming escape analysis allocates objects on the stack.** HotSpot performs scalar replacement, not stack allocation, and only in C2-compiled code when inlining succeeds. Do not rely on it.

**Setting `-Xmx32g` "for headroom".** Crossing the compressed oops threshold can reduce usable capacity. Use 31 GB or measure.

**Ignoring per-object overhead.** Modelling a million data points as a million small objects in an `ArrayList` can cost five times the memory of a primitive array.

**Tuning TLAB or tenuring flags without evidence.** The defaults are adaptive. Change `MaxTenuringThreshold` or survivor ratios only after GC logs show premature promotion or survivor overflow.

**Creating huge arrays repeatedly on G1.** Humongous allocations go straight to the old generation and can fragment it; reuse large buffers or raise the region size.

## Interview perspective

**"What happens when you execute `new Foo()`?"** Class check and initialization if needed, TLAB bump (fast path) or slow path refill/outside allocation/GC, zeroing, header write (mark word, klass pointer), constructor chain, reference returned. Mention why TLABs exist: no contention on a shared pointer.

**"How big is an object with one `int` field?"** 16 bytes on 64-bit HotSpot with compressed class pointers: 12-byte header plus 4. Explain the header contents and padding. Bonus: compact object headers (JDK 24+, opt-in) reduce the header to 8 bytes.

**"What are compressed oops and why does 32 GB matter?"** 32-bit references shifted by 3 due to 8-byte alignment, addressing 32 GB. Above that, references double in size.

**"How does escape analysis help, and why is it not guaranteed?"** Scalar replacement and lock elision for non-escaping objects; depends on C2 and inlining; reversed on deoptimization.

**"Describe an object's journey through the generations."** Eden, copied to survivor and aged at each minor GC, promoted at the tenuring threshold or on survivor overflow; humongous objects skip to old in G1. Explain why minor GC cost tracks live data, not Eden size.

```quiz
Q: Why can a thread allocate inside its TLAB without atomic instructions?
- [ ] Because TLAB objects are invisible to other threads forever
- [x] Because only the owning thread moves the TLAB's top pointer, so there is no race to synchronise
- [ ] Because the garbage collector pauses other threads during every allocation
- [ ] Because TLAB allocation happens on the thread's stack
> The TLAB is a chunk of Eden handed to one thread; only that thread bumps its pointer. Atomic operations are needed only when obtaining a new TLAB from shared Eden. Objects in a TLAB become visible to others once a reference is published, and they are on the heap, not the stack.
```

```quiz
Q: On 64-bit HotSpot with default settings and a 4 GB heap, how many bytes does `new int[3]` occupy?
- [ ] 12
- [ ] 24
- [x] 32
- [ ] 40
> The header is 12 bytes (mark word plus compressed klass pointer) plus a 4-byte array length, giving 16. Three ints add 12, totalling 28, and padding to a multiple of 8 gives 32.
```

```quiz
Q: A team raises `-Xmx` from 31g to 32g and sees more frequent GCs. What is the likely reason?
- [ ] The JVM caps the heap at 31 GB and ignores the flag
- [x] Compressed oops are disabled at 32 GB, so every reference becomes 8 bytes and the live data grows
- [ ] TLABs are disabled for heaps over 32 GB
- [ ] Escape analysis stops working on large heaps
> Compressed oops can address up to 32 GB with 8-byte alignment. At 32 GB or more the JVM uses full 64-bit references, which inflates reference-heavy data structures and can leave less usable space than before.
```

```quiz
Q: Why is a minor GC usually fast even when Eden is several gigabytes?
- [ ] It runs concurrently with the application and never pauses
- [ ] It only collects objects older than the tenuring threshold
- [x] It copies only live objects, and most objects in Eden are already dead, so its cost tracks survivors rather than Eden's size
- [ ] It skips objects allocated in TLABs
> A copying young collection traces and copies live objects, then resets Eden in one step. Dead objects are never visited individually. That is why short-lived allocations are cheap and medium-lived ones that survive are what cost.
```

## Practice

1. Add the JOL dependency (`org.openjdk.jol:jol-core`) to a scratch project and print `ClassLayout.parseClass(...).toPrintable()` for a class with a `boolean`, a `long` and a reference field. Compare it with your hand calculation, then rerun with `-XX:-UseCompressedOops` and, on JDK 25+, `-XX:+UseCompactObjectHeaders`.
2. Modify `Escape` so the `Point` is stored in a `static` field on every millionth iteration. Measure the allocation with and without that line and explain the result.
3. Run a program that allocates request-sized garbage in a loop with `-Xlog:gc*` and a small young generation, then add a cache that keeps 10% of objects for a few seconds. Compare promotion rates and old-generation growth in the logs.
4. Estimate the memory for a `HashMap<Long, String>` with one million entries of 10-character ASCII strings, then measure it with a heap histogram (`jcmd <pid> GC.class_histogram`).

## Quick revision {#quick-revision}

- `new`: class ready → TLAB bump (fast) or refill / outside-TLAB / minor GC (slow) → zero → header → constructor → reference.
- **TLAB**: per-thread chunk of Eden; bump pointer, no atomics; refill or outside-TLAB allocation when full; adaptive size; JFR `ObjectAllocationInNewTLAB`/`OutsideTLAB`/`ObjectAllocationSample`.
- **Header** (64-bit, defaults): 8-byte mark word (identity hash, 4-bit age, lock bits, GC forwarding) + 4-byte compressed klass pointer = 12; arrays + 4 length; pad to 8.
- Sizes: `Object` 16, one-`int` 16, `Point(int,int)` 24, `Integer` 16, `int[3]` 32.
- Compact object headers: 8-byte header, JDK 24 experimental, JDK 25 product, opt-in.
- Biased locking removed in JDK 18.
- **Compressed oops**: 32-bit refs, `addr = base + (oop << 3)`, up to 32 GB; off at ≥32 GB (cliff); `ObjectAlignmentInBytes=16` → 64 GB; compressed class pointers independent since JDK 15; ZGC uses none.
- **Escape analysis** (C2): non-escaping → scalar replacement + lock elision; needs inlining; undone on deopt; not stack allocation; not guaranteed.
- **Lifecycle**: Eden → minor GC copies live to survivor (age + 1) → promote at tenuring threshold (max 15, adaptive) or on survivor overflow; G1 humongous (≥ ½ region) go straight to old.
- Card table / remembered sets track old→young references so minor GC need not scan old.
- Minor GC cost ∝ live objects; medium-lived objects cause promotion pressure.

## Key takeaways {#key-takeaways}

- Allocation in HotSpot is usually a pointer bump in a thread-private TLAB, which is why creating short-lived objects is cheap.
- Every object carries a header (12 bytes by default on 64-bit), so small objects are mostly overhead; primitive arrays beat collections of boxed values for bulk data.
- Compressed oops halve references for heaps under 32 GB; crossing that line can shrink usable capacity.
- Escape analysis can remove allocations by scalar replacement, but only in C2-compiled code with successful inlining; treat it as a bonus.
- Objects are born in Eden, survive into survivor spaces with an age, and are promoted to the old generation; the cost of collection follows what survives.
- Measure allocation rate and promotion with GC logs, JFR or a profiler before optimising or tuning flags.
