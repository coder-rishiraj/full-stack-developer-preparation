---
summary: Java has a garbage collector, yet Java services still leak memory — by keeping references to objects they no longer need, or by holding native memory the collector does not manage. You will learn the common retention patterns, how to find a leak's path to a GC root, and how to track down native memory growth.
difficulty: intermediate
minutes: 40
objectives:
  - Explain why a garbage-collected program can still leak memory
  - Identify cache, listener, static-collection and ThreadLocal retention leaks in code and fix them
  - Diagnose a heap leak from GC trends and a heap dump's path to GC roots
  - Distinguish native memory leaks from heap leaks and investigate them with Native Memory Tracking
---

## Introduction

"Java has garbage collection, so it can't leak memory." That sentence is half right. The garbage collector frees every object that is **unreachable** — that no chain of references leads to from a GC root such as a static field, a live thread's stack or a JNI reference ([[c2-gc-reachability]]). What it cannot do is guess which *reachable* objects you will never use again. If your code keeps a reference to an object, the collector must assume you still need it.

So in Java, a **memory leak** is almost always **unintended retention**: objects that are logically dead but still reachable, accumulating over time. A map that gains an entry per request and never loses one, a listener registered by every screen and never removed, a `ThreadLocal` value left on a pooled thread. Each holds a little, and a long-running service multiplies that by millions of requests until it fails with `OutOfMemoryError: Java heap space` ([[c2-runtime-errors]]), or spends ever more time in garbage collection first.

There is a second family: **native memory leaks**, where the growth is outside the Java heap — in direct buffers, Metaspace, thread stacks, or memory allocated by native libraries. The heap looks healthy, but the process's resident memory climbs until the operating system or container kills it. This lesson covers both.

## Before you start

- **Reachability** — GC roots and why only unreachable objects are collected. See [[c2-gc-reachability]] and [[c2-garbage-collection]].
- **Reference types** — strong, soft, weak and phantom references. See [[c2-reference-types]].
- **ThreadLocal** — per-thread values and thread pools. See [[c3-threadlocal]].
- **JVM memory areas** — heap versus native memory. See [[c2-runtime-data-areas]] and [[c2-direct-memory]].

## The intuition: leak as forgotten ownership

Picture memory as a warehouse where a cleaner throws out any box that has no label pointing to it from the front office. The cleaner is thorough and never makes mistakes. A leak happens when the office keeps writing labels — "keep box 4,812", "keep box 4,813" — on a list that nobody ever erases. The cleaner sees a label on every box and can throw nothing out. The fix is never "a better cleaner" (a different GC). It is finding the list and erasing the labels you no longer need.

That leads to the central diagnostic idea: for any leaked object there is a **path from a GC root** to it, and somewhere on that path is a reference that should not exist, or a collection that should have been bounded. Finding the leak means finding that path.

## How to tell a leak from a busy heap

Heap usage in a healthy Java application looks like a saw: it climbs as objects are allocated and drops at each collection. Two shapes matter. In a healthy service, the **low points after full or old-generation collections** stay roughly level over hours. In a leaking service, those low points **rise steadily**, independent of traffic, until there is no room left.

A rising line is not proof on its own: caches warming up, or a gradual increase in the number of logged-in users, also raise the baseline before levelling off. The confirming evidence is a heap dump that shows one structure owning a large and growing share of the heap. Take two dumps some hours apart (`jcmd <pid> GC.heap_dump /path/file.hprof`; see [[c2-heap-dumps]]) and compare them: the leaking class's instance count grows between them.

In a tool such as Eclipse Memory Analyzer (MAT), the **dominator tree** lists objects by **retained size** — the memory that would be freed if that object became unreachable. A leaking `HashMap` usually appears near the top, retaining hundreds of megabytes. "Path to GC roots" (excluding weak references) then shows the chain that keeps it alive, for example `Thread main → static field ReportService.CACHE → HashMap → table[] → entries`. That chain names the code to fix ([[c2-heap-dump-analysis]]).

## Caches, Listeners & ThreadLocal Leaks {#c2-retention-leaks}

A **retention leak** is a heap leak caused by a long-lived object keeping references to short-lived ones. The long-lived holder is usually a static field, a singleton, a framework-managed bean or a pooled thread; the short-lived objects are per-request or per-session data that should have died when the request or session ended. The lifetime mismatch is the bug. This section covers the four patterns behind most retention leaks.

### Unbounded caches and static collections

The most common leak is a map used as a cache with no size limit and no expiry:

```java title="ReportService.java"
import java.util.HashMap;
import java.util.Map;

public class ReportService {
    // Lives as long as the class is loaded: effectively forever.
    private static final Map<String, byte[]> CACHE = new HashMap<>();

    byte[] render(String requestId) {
        return CACHE.computeIfAbsent(requestId, id -> new byte[64 * 1024]);
    }
}
```

The key is a request id, which is unique per request, so nothing is ever read twice and every entry stays forever. At 1,000 requests per second and 64 KB per entry, that is about 230 GB per hour — this service would fail within minutes on any realistic heap. Real leaks are slower and harder to spot: a key that is *almost* repetitive (a user id plus a timestamp), or a map that only grows on an error path.

Every cache needs a **bound**: a maximum size, an expiry time, or both. The JDK's `LinkedHashMap` can implement a small least-recently-used (LRU) cache by overriding `removeEldestEntry`:

```java title="BoundedCache.java"
import java.util.LinkedHashMap;
import java.util.Map;

public class BoundedCache<K, V> extends LinkedHashMap<K, V> {
    private final int maxEntries;

    BoundedCache(int maxEntries) {
        super(16, 0.75f, true); // access order: get() moves an entry to the end
        this.maxEntries = maxEntries;
    }

    @Override
    protected boolean removeEldestEntry(Map.Entry<K, V> eldest) {
        return size() > maxEntries; // evict least recently used
    }

    public static void main(String[] args) {
        BoundedCache<String, Integer> cache = new BoundedCache<>(3);
        cache.put("a", 1);
        cache.put("b", 2);
        cache.put("c", 3);
        cache.get("a");     // a is now most recently used
        cache.put("d", 4);  // evicts b, the least recently used
        System.out.println(cache.keySet());
        for (int i = 0; i < 1_000_000; i++) {
            cache.put("key" + i, i);
        }
        System.out.println("size after a million puts: " + cache.size());
    }
}
```

```output
[c, a, d]
size after a million puts: 3
```

The third constructor argument `true` switches the map from insertion order to **access order**, so `get("a")` moves `a` to the end and `b` becomes the eldest. After every `put`, `LinkedHashMap` calls `removeEldestEntry`, and returning `true` evicts the eldest entry. However many puts happen, the map never exceeds its bound. This class is not thread-safe; for production use a library cache such as Caffeine, which offers thread-safe size bounds, time-based expiry and hit-rate metrics:

```java title="CaffeineCache.java"
// Requires the com.github.ben-manes.caffeine:caffeine dependency.
Cache<String, byte[]> cache = Caffeine.newBuilder()
        .maximumSize(10_000)
        .expireAfterWrite(Duration.ofMinutes(10))
        .recordStats()
        .build();
```

Static collections used as registries — a `static List` of "all active sessions", a `static Map` from id to connection — leak the same way when the code that adds entries has no matching removal, or the removal is skipped when an exception is thrown. Pair every add with a removal in a `finally` block or a lifecycle callback.

### Listeners and callbacks

The **lapsed listener** leak happens when a short-lived object registers itself with a long-lived publisher and is never unregistered. The publisher's listener list holds a strong reference to the listener, and the listener — often a lambda or inner class — holds a reference to its enclosing object and everything that object owns.

```java title="ListenerLeak.java"
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

public class ListenerLeak {
    // Long-lived: lives as long as the application.
    static final List<Consumer<String>> EVENT_BUS = new ArrayList<>();

    static class ReportScreen {
        private final byte[] chartCache = new byte[1024 * 1024]; // 1 MiB per screen

        ReportScreen() {
            EVENT_BUS.add(this::onEvent); // the lambda captures this
        }

        void onEvent(String e) { }
    }

    public static void main(String[] args) {
        for (int i = 0; i < 200; i++) {
            new ReportScreen(); // "closed" immediately, never unregistered
        }
        System.gc(); // a hint; collects nothing here because all are reachable
        Runtime rt = Runtime.getRuntime();
        long usedMiB = (rt.totalMemory() - rt.freeMemory()) / (1024 * 1024);
        System.out.println("listeners registered: " + EVENT_BUS.size());
        System.out.println("heap used is still over 200 MiB: " + (usedMiB > 200));
    }
}
```

```output
listeners registered: 200
heap used is still over 200 MiB: true
```

The program never stores a `ReportScreen` in a variable, yet none of the 200 screens can be collected: the method reference `this::onEvent` is an object that holds `this`, and the static list holds the method reference. That is 200 MiB retained by objects the program considers gone. Run with `-Xmx128m`, the same program fails with `OutOfMemoryError: Java heap space`. (The output was produced on OpenJDK 26 with its default heap; the browser runner's heap may be smaller, in which case it will fail with that error instead.)

The fix is to give registration a matching unregistration tied to the owner's lifecycle — a `close()` or `dispose()` method that removes the listener, or a subscription handle returned by `register` that the owner closes. Event libraries and UI toolkits that hold listeners weakly avoid the leak, at the cost of listeners disappearing if nothing else references them, which surprises people who register an anonymous lambda and see it never fire.

### ThreadLocal in thread pools

A `ThreadLocal` gives each thread its own copy of a value ([[c3-threadlocal]]). Internally, each `Thread` object has a `ThreadLocalMap`; the map's keys are weak references to the `ThreadLocal` objects, but its **values are strong references**. The value lives as long as the thread lives, unless it is removed.

With a thread created per task, that is harmless: the thread dies and its map goes with it. With a **thread pool** — every servlet container, every `ExecutorService` — threads live for the life of the application and serve thousands of tasks. A value set during one task and never removed survives into the next task on that thread. That causes two problems: the value's memory is retained (one stale value per pool thread, which may be a large object graph), and the **next task sees the previous task's data**, which can be a security bug.

```java title="ThreadLocalLeak.java"
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class ThreadLocalLeak {
    static final ThreadLocal<String> CURRENT_USER = new ThreadLocal<>();

    static void handle(String user, boolean cleanUp) {
        String before = CURRENT_USER.get();
        System.out.println("request for " + user + " sees leftover user: " + before);
        CURRENT_USER.set(user);
        try {
            // ... request work that reads CURRENT_USER ...
        } finally {
            if (cleanUp) {
                CURRENT_USER.remove();
            }
        }
    }

    public static void main(String[] args) throws Exception {
        ExecutorService pool = Executors.newSingleThreadExecutor(); // one reused thread
        pool.submit(() -> handle("alice", false)).get();
        pool.submit(() -> handle("bob", true)).get();
        pool.submit(() -> handle("carol", true)).get();
        pool.shutdown();
    }
}
```

```output
request for alice sees leftover user: null
request for bob sees leftover user: alice
request for carol sees leftover user: null
```

The single-thread executor runs all three tasks on the same thread, so the output is deterministic. Alice's task skips cleanup, and Bob's request starts with Alice still set as the current user. Bob's task calls `remove()` in `finally`, so Carol starts clean. The rule is: **every `set` on a pooled thread needs a `remove()` in a `finally` block**. Frameworks follow it for their own thread-locals (Spring's `RequestContextHolder`, logging MDC filters); your own must too.

ThreadLocals also cause classloader leaks in application servers: if the value's class was loaded by a web application's class loader and the value stays on a server-owned pool thread after undeploy, it pins the entire old application in memory and Metaspace ([[c2-oome-metaspace]]). Java 21's virtual threads are not pooled, so this particular retention is less likely with them, but large per-thread values multiplied across millions of virtual threads cost memory of their own; scoped values are the newer alternative ([[c3-scoped-vs-threadlocal]]).

### Weak and soft references: helpful, not a default

`WeakHashMap` holds its keys through weak references, so an entry disappears once nothing else references its key. It suits metadata attached to objects owned elsewhere — but it only works if the key is not reachable from the value, and string literals or boxed small integers as keys are effectively never collected. `SoftReference` values are cleared only under memory pressure, which sounds ideal for caches but in practice makes the GC behaviour unpredictable and lets caches fill the heap before shrinking. A size-bounded cache is usually the better tool ([[c2-reference-types]]).

> [!MISTAKE] Nulling a local variable to fix a leak
> Setting `report = null` in a method does nothing if the same object is still in a static map or a listener list. Locals stop being roots when the method returns anyway. The fix is always to remove the reference held by the long-lived owner.

## Native Memory Leaks {#c2-native-memory-leaks}

A **native memory leak** is unbounded growth in memory that the JVM process uses **outside the Java heap**. The garbage collector does not manage this memory directly, heap dumps do not show it, and `-Xmx` does not limit it. The symptom is a process whose resident set size (RSS) keeps climbing while heap usage after GC is flat — and eventually the kernel's OOM killer, or the container runtime, ends the process (exit code 137 in Kubernetes) with no Java error at all.

### Where native memory goes

A JVM process uses native memory for many things besides the heap: **Metaspace** for class metadata, the **code cache** for JIT-compiled code ([[c2-code-cache]]), a **stack for every thread**, GC data structures such as G1's remembered sets, **direct byte buffers** ([[c2-direct-memory]]), memory-mapped files, symbol tables, and anything native libraries allocate with `malloc` — JDK code such as `java.util.zip` included. Any of these can leak:

- **Unreleased direct buffers.** Pooled buffers from Netty that are never `release()`d, or a growing pool. Bounded by `-XX:MaxDirectMemorySize` and reported as `OutOfMemoryError` when that limit is hit ([[c2-oome-direct]]).
- **Thread leaks.** An executor created per request and never shut down, or threads blocked forever. Each platform thread reserves a stack (1 MB default on 64-bit Linux) plus kernel resources. A growing thread count in a thread dump ([[c2-thread-dumps]]) is the tell.
- **Metaspace growth** from classloader leaks or runtime class generation, unlimited unless capped.
- **Unclosed native resources.** `java.util.zip.Inflater` and `Deflater` (used by `GZIPInputStream`, `ZipFile`) hold native zlib buffers until `end()` or `close()` is called. Since JDK 9 a Cleaner frees them after the Java object is collected, but if the objects are small and the heap is quiet, collection may not happen for a long time, just like direct buffers. Always close them with try-with-resources.
- **JNI and third-party native code.** A native library that `malloc`s and never frees, or JNI code that leaks global references ([[c2-jni]]).
- **Allocator fragmentation.** Not strictly a leak: glibc's `malloc` creates multiple arenas (up to 8 per core on 64-bit by default) and may not return freed memory to the operating system, so RSS grows and stays high on hosts with many threads. Setting the environment variable `MALLOC_ARENA_MAX=2`, or using jemalloc, is a common mitigation in containers.

### Investigating with Native Memory Tracking

HotSpot's **Native Memory Tracking (NMT)** reports the JVM's own native allocations by category. Enable it at startup (it adds a small overhead, roughly 5–10% in `detail` mode and less in `summary`), take a baseline, and compare later:

```bash
java -XX:NativeMemoryTracking=summary -jar app.jar

jcmd <pid> VM.native_memory baseline
# ... let the service run under load for a while ...
jcmd <pid> VM.native_memory summary.diff
```

The diff lists categories such as `Java Heap`, `Class` (Metaspace), `Thread` (stacks), `Code`, `GC`, `Internal`, `Symbol` and `Other` (which includes direct buffers on recent JDKs) with how much each has grown since the baseline. A growing `Thread` category with a growing thread count points to a thread leak; growing `Class` to classloaders; growing `Other` to direct buffers. These commands were not run for this lesson against a live service; the category names are those printed by recent OpenJDK versions and can vary slightly between releases.

NMT's crucial limitation: it only tracks memory the JVM allocates through its own allocator. Memory that a third-party native library allocates directly with `malloc` is **invisible to NMT**. If the operating system's view of RSS (`ps`, `/proc/<pid>/status`, or container metrics) grows much faster than NMT's total "committed" figure, the leak is in native code outside the JVM. Then tools such as jemalloc's profiling (`MALLOC_CONF=prof:true`), `pmap -x <pid>` to find growing anonymous mappings, or async-profiler's native allocation profiling ([[c2-async-profiler]]) are needed.

```mermaid title="Finding where the memory went"
flowchart TD
    A["Process RSS keeps growing"] --> B{"Heap after GC growing?"}
    B -->|yes| C["Heap leak: take heap dumps, dominator tree, path to GC roots"]
    B -->|no| D["Enable NMT, compare baseline and summary.diff"]
    D --> E{"Which category grows?"}
    E -->|Thread| F["Thread leak: thread dump, find who creates threads"]
    E -->|Class| G["Classloader leak or class generation"]
    E -->|Other| H["Direct buffers: check BufferPoolMXBean, release and pool"]
    E -->|"none, but RSS grows"| I["Native library or malloc: jemalloc profiling, pmap"]
```

## In real systems

Production teams watch a small set of signals: heap used after GC, old-generation occupancy, GC time share, loaded class count, thread count, direct buffer memory, and process RSS versus the container limit. Leaks usually announce themselves as a slow upward trend in one of these across days, and as instances that need a restart "every week or so". A scheduled restart hides a leak; it does not fix it, and the leak rate tends to grow with traffic.

Typical root causes found in post-mortems: a per-tenant or per-user cache with no eviction, metrics libraries given unbounded tag values (a request id or URL with query string as a tag creates a new time series per request), an HTTP client created per request instead of shared, Netty buffers leaked on an error path (Netty's `ResourceLeakDetector` reports these when enabled), and `ThreadLocal` values set in filters without `finally`.

## Trade-offs and alternatives

Bounding a cache trades memory for hit rate in a predictable way: you choose the size and accept more misses. Weak and soft references move that decision to the garbage collector, which is easier to write but harder to reason about. Moving a large cache out of the JVM — to Redis, or to off-heap storage with explicit freeing — removes it from the heap, but off-heap memory must be freed by hand and brings native-leak risk. Restarting instances periodically keeps a leaking service alive and can be a reasonable stopgap during an incident, but it costs warm caches, JIT warm-up and capacity, and the leak remains.

## Common mistakes

**Assuming a GC bug.** Collector bugs are extremely rare. Retention by application or library code is almost always the cause.

**Calling `System.gc()` as a fix.** If objects are reachable, no collection frees them. Explicit GC only causes pauses.

**Raising `-Xmx` until it goes away.** It extends the time to failure and makes the eventual heap dump larger and slower to analyse.

**Confusing native growth with a heap leak.** A heap dump of a process killed for native memory shows nothing unusual. Compare RSS with heap committed, and use NMT.

**Using `ThreadLocal.set` without `remove()` in a pool.** It leaks memory and can show one user's data to another.

**Mistaking a normal sawtooth or a warming cache for a leak.** Judge by the trend of the post-GC baseline over long periods, and confirm with two heap dumps.

## Interview perspective

**"Can Java leak memory?"** Yes: the GC frees unreachable objects only, so unintended references to unneeded objects accumulate. Give two concrete examples (unbounded static map, ThreadLocal in a pool) and the fix for each.

**"How would you find a leak in production?"** Confirm a rising post-GC baseline, capture heap dumps (on OOM and two at intervals), use the dominator tree and path to GC roots to find the holder, then fix the reference or bound the collection. A strong answer mentions comparing dumps and checking which code path adds entries.

**"Why do ThreadLocals leak in thread pools?"** Values are strongly referenced from the thread's `ThreadLocalMap`, and pooled threads never die; always `remove()` in `finally`. Bonus: they can pin a web app's class loader after undeploy.

**Follow-up: "Heap is flat but the pod keeps getting OOM-killed."** Native memory: NMT baseline and diff, thread count, direct buffers, Metaspace, and if NMT does not account for the growth, native libraries or `malloc` arenas.

## Practice

1. Change `ListenerLeak` so each `ReportScreen` has a `close()` method that unregisters its listener, call it, and show that heap use after `System.gc()` drops (note that `System.gc()` is a hint and results may vary).
2. Find a place in a codebase you know where a map gains entries keyed by a request-scoped value. Decide what bound or eviction it needs.
3. Run any small Java program with `-XX:NativeMemoryTracking=summary` and inspect `jcmd <pid> VM.native_memory summary`. Identify the heap, class, thread and code categories.
4. Explain in three sentences why `WeakHashMap<String, Data>` with string literal keys never loses entries.

```quiz
Q: Which statement best describes a Java memory leak?
- [ ] The garbage collector fails to free unreachable objects
- [x] Objects the program no longer needs remain reachable from a GC root, so they cannot be collected
- [ ] Objects are freed too early and must be reallocated
- [ ] Local variables are not cleared when a method returns
> The collector reliably frees unreachable objects. Leaks come from references the program forgot it holds, such as an unbounded static map or a registered listener. Locals stop being roots when their method returns.
```

```quiz
Q: In a thread pool, a filter calls `CONTEXT.set(user)` but never calls `CONTEXT.remove()`. What happens?
- [ ] The value is collected when the request ends because ThreadLocal keys are weak
- [x] The value stays on the pooled thread, retaining memory, and the next task on that thread can see it
- [ ] Each new task gets a fresh ThreadLocalMap automatically
- [ ] The JVM throws an exception when the thread is reused
> Only the keys of `ThreadLocalMap` are weak; the values are strong and live as long as the thread. Pool threads are reused, so the stale value persists and leaks into later tasks.
```

```quiz
Q: A container's process RSS grows steadily but heap usage after GC is flat. What is the best next step?
- [ ] Increase `-Xmx`
- [ ] Take a heap dump and look at the dominator tree
- [x] Enable Native Memory Tracking and compare a baseline with a later summary diff
- [ ] Switch to a different garbage collector
> Flat post-GC heap with rising RSS points to native memory: threads, Metaspace, direct buffers or native libraries. A heap dump does not show native allocations, and raising the heap makes the container limit easier to hit.
```

## Quick revision {#quick-revision}

- Leak in Java = **unintended reachability**: unneeded objects still reachable from a GC root; the GC cannot help.
- Signs: rising heap baseline after full/old collections, more GC time, eventually `OutOfMemoryError: Java heap space`.
- Diagnose: two heap dumps hours apart, dominator tree by retained size, path to GC roots (excluding weak refs).
- **Caches/static collections**: always bound by size and/or expiry (`LinkedHashMap.removeEldestEntry` for simple LRU, Caffeine in production); pair adds with removals in `finally`.
- **Listeners**: lambdas and inner classes capture `this`; unregister on close or use subscription handles.
- **ThreadLocal**: values strongly held by the thread's map; pooled threads live forever; `remove()` in `finally`; can pin classloaders after undeploy.
- Weak/soft references are niche tools, not a default fix.
- **Native leaks**: RSS grows, heap flat; sources are direct buffers, thread stacks, Metaspace, unclosed `Inflater`/`ZipFile`, JNI/native libraries, malloc arenas (`MALLOC_ARENA_MAX`).
- NMT: `-XX:NativeMemoryTracking=summary`, `jcmd <pid> VM.native_memory baseline` then `summary.diff`; it cannot see raw `malloc` from native libraries.

## Key takeaways {#key-takeaways}

- Garbage collection removes unreachable objects; leaks are reachable objects the program forgot it holds.
- Most heap leaks come from a long-lived owner — a static map, a singleton, an event bus or a pooled thread — holding short-lived data.
- Bound every cache, unregister every listener, and remove every ThreadLocal value in a `finally` block.
- A heap dump's path to GC roots identifies exactly which reference to break.
- When RSS grows but the heap does not, look at native memory with NMT, thread counts and direct buffer metrics, then at native libraries.
- Restarts and bigger heaps buy time; only removing the retention fixes a leak.
