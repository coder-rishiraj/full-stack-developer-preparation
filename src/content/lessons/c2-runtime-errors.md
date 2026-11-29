---
summary: The JVM reports exhausted memory areas with specific errors — OutOfMemoryError for the heap, Metaspace and direct buffers, and StackOverflowError for a thread's stack. You will learn what each message means, which memory area ran out, how to reproduce it, and how to diagnose and fix it in production.
difficulty: intermediate
minutes: 45
objectives:
  - Map each OutOfMemoryError message and StackOverflowError to the JVM memory area that ran out
  - Reproduce heap, Metaspace, direct-memory and stack exhaustion with small programs and limits
  - Distinguish a heap that is too small from a memory leak using GC behaviour and heap dumps
  - Configure the JVM to capture evidence and fail fast when memory runs out
  - Choose the right fix for each error instead of only raising limits
---

## Introduction

A Java service runs for three days and then starts failing requests with `java.lang.OutOfMemoryError`. Another crashes the moment a user uploads a deeply nested JSON document, with `StackOverflowError`. A third, after a dozen hot redeploys, dies with `OutOfMemoryError: Metaspace` even though the heap is half empty.

These are all the same kind of event: some region of memory the JVM manages reached its limit. But the JVM has several regions, each with its own limit and its own causes, and the fix for one is useless for another. Raising `-Xmx` does nothing for Metaspace or a thread stack. The single most useful skill here is reading the **message** on the error, because it tells you which region failed.

Both errors are subclasses of `java.lang.VirtualMachineError`, which is an `Error`, not an `Exception`. That signals that the JVM itself is in trouble and the application usually should not try to carry on as if nothing happened. This lesson covers the four you will meet most often.

| Error message | Memory area | Limit flag |
|---|---|---|
| `OutOfMemoryError: Java heap space` | heap | `-Xmx` |
| `OutOfMemoryError: Metaspace` | class metadata (native memory) | `-XX:MaxMetaspaceSize` |
| `OutOfMemoryError: Cannot reserve ... direct buffer memory` | NIO direct buffers (native memory) | `-XX:MaxDirectMemorySize` |
| `StackOverflowError` | one thread's stack | `-Xss` |

## Before you start

- **Runtime data areas** — heap, Metaspace, thread stacks and native memory. See [[c2-runtime-data-areas]], [[c2-heap-area]], [[c2-metaspace]] and [[c2-stack-frames]].
- **Garbage collection** — the heap only frees unreachable objects. See [[c2-garbage-collection]] and [[c2-gc-collectors]].
- **Heap sizing flags** — `-Xms` and `-Xmx`. See [[c2-xms-xmx]].
- **Recursion** — how each call adds a frame. See [[a1-recursion]].

## How the JVM decides to throw

An `OutOfMemoryError` is not thrown the instant a region looks full. For the heap, an allocation that does not fit first triggers garbage collection, possibly several collections including a full one. Only when the collector has done everything it can and the request still cannot be satisfied does the JVM throw. For Metaspace, the JVM first tries to unload classes (which needs a GC), and only then fails. So by the time you see the error, the JVM has already tried hard to recover, which is why a heap that is genuinely full rarely "comes back" after you catch the error.

The error is thrown **in whichever thread made the failing allocation**. That thread is often innocent: a small allocation by a logging call fails because some other thread's cache filled the heap. The stack trace of an `OutOfMemoryError` tells you who asked last, not who used the memory. That is why heap dumps, not stack traces, are the primary evidence.

## OutOfMemoryError: Java Heap Space {#c2-oome-heap}

**`OutOfMemoryError: Java heap space`** means an object could not be allocated on the heap because, even after garbage collection, there was not enough free heap left. The heap's upper limit is set by `-Xmx` (or `-XX:MaxRAMPercentage`; by default a JVM uses up to a quarter of the physical or container memory).

There are only two root causes, and telling them apart is the whole job. Either the heap is **too small for the legitimate working set** — the application really needs 3 GB of live data at peak and you gave it 2 GB — or the application has a **memory leak**: it keeps references to objects it no longer needs, so the live set grows without bound ([[c2-memory-leaks]]). A third, quicker pattern is a single **oversized allocation**: loading a 4 GB file into a `byte[]`, or a query that returns ten million rows into a `List`.

### Reproducing it

This program keeps every 1 MiB array reachable from a list, so the collector can free nothing.

```java title="HeapOom.java"
import java.util.ArrayList;
import java.util.List;

public class HeapOom {
    public static void main(String[] args) {
        List<byte[]> retained = new ArrayList<>();
        try {
            while (true) {
                retained.add(new byte[1024 * 1024]); // 1 MiB, kept reachable
            }
        } catch (OutOfMemoryError e) {
            int mib = retained.size();
            retained = null; // release the list so we have room to print
            System.out.println("Caught: " + e);
            System.out.println("Retained about " + mib + " MiB before failing");
        }
    }
}
```

```output
$ java -Xmx32m HeapOom
Caught: java.lang.OutOfMemoryError: Java heap space
Retained about 15 MiB before failing
```

The output above is from OpenJDK 26 on G1, the default collector. Notice that a 32 MB heap held only about 15 one-MiB arrays. On a heap this small G1 uses 1 MB regions, and an array of 1 MiB plus its header is a **humongous object** that needs two whole regions, so roughly half the heap is wasted ([[c2-g1-gc]]). With `-XX:+UseSerialGC` the same program retains noticeably more. The exact count depends on the collector, JDK version and heap size. Running the program in the browser uses a different JVM and limit, so the number will differ there.

The program sets `retained = null` before printing because catching the error does not free anything. Printing builds strings, which needs heap; with the list still reachable, the `println` itself could throw a second `OutOfMemoryError`.

### Related heap messages

**`GC overhead limit exceeded`** is thrown (by the Parallel collector, where `-XX:+UseGCOverheadLimit` is on by default) when the JVM is spending over 98% of its time in GC and recovering under 2% of the heap. The heap is not technically full, but the application is making no progress; the cause is the same as for "Java heap space". **`Requested array size exceeds VM limit`** means code asked for an array larger than the JVM supports (close to `Integer.MAX_VALUE` elements), regardless of heap size — usually a bug in size calculation.

### Diagnosing it

The decisive signal is the heap occupancy **after full collections** over time, visible in GC logs ([[c2-gc-logs]]) or in a monitoring dashboard. If the post-GC baseline is flat and the error happens at traffic peaks, the heap is too small or a single request is too large. If the baseline **rises steadily** over hours or days regardless of load, something is being retained: a leak.

Capture evidence automatically by starting every production JVM with:

```bash
java -Xmx2g \
     -XX:+HeapDumpOnOutOfMemoryError \
     -XX:HeapDumpPath=/var/dumps \
     -XX:+ExitOnOutOfMemoryError \
     -jar app.jar
```

`HeapDumpOnOutOfMemoryError` writes an `.hprof` file of the whole heap at the moment of the first failure. Opened in Eclipse Memory Analyzer (MAT) or a similar tool, its **dominator tree** shows which objects keep the most memory alive, and the path to GC roots shows *why* they are reachable ([[c2-heap-dump-analysis]]). `ExitOnOutOfMemoryError` makes the JVM exit instead of limping on, so an orchestrator such as Kubernetes restarts it cleanly. The dump is as large as the used heap, so the target disk needs that much space.

The fixes follow the diagnosis: raise `-Xmx` (and the container limit) when the working set is legitimately larger; fix the retention when it is a leak; stream or paginate when single operations load too much at once.

> [!WARNING] Catching OutOfMemoryError
> Catching `OutOfMemoryError` to log and rethrow is reasonable. Catching it to "recover" and continue usually is not: the failing allocation might have been halfway through updating a shared data structure, a lock, or a framework's internal state, leaving it corrupted. The demos in this lesson catch it only to print a message.

## OutOfMemoryError: Metaspace {#c2-oome-metaspace}

**`OutOfMemoryError: Metaspace`** means the JVM could not allocate memory for **class metadata**. Every loaded class needs a description of its fields, methods, bytecode, constant pool and so on; since JDK 8 that metadata lives in **Metaspace**, an area of native memory outside the Java heap ([[c2-metaspace]]). It replaced the old Permanent Generation (PermGen), whose equivalent error was `OutOfMemoryError: PermGen space`.

By default Metaspace has **no fixed upper limit**: it grows until the process runs out of native memory. The error appears when you set a cap with `-XX:MaxMetaspaceSize` and the classes exceed it, or as the related `Compressed class space` message when the compressed class space (1 GB by default, `-XX:CompressedClassSpaceSize`) fills.

### Why Metaspace fills

A normal application loads a fixed set of classes — maybe 10,000 to 30,000 for a Spring Boot service — and Metaspace levels off. It only keeps growing when classes keep being **created** and are never **unloaded**.

A class can only be unloaded when its **class loader** becomes unreachable, together with every class it loaded and every instance of those classes ([[c2-class-unloading]]). One stray reference to one object of one class pins the entire loader and all its classes. The common causes are:

- **Classloader leaks on redeploy.** An application server or a hot-reload tool creates a new class loader for each deployment. If anything outside the application — a JDBC driver registered with `DriverManager`, a thread the app started and never stopped, a `ThreadLocal` value on a server thread, a JVM-wide cache — still references an old class, the whole old deployment stays in Metaspace. After a few redeploys, Metaspace runs out.
- **Unbounded runtime class generation.** Libraries that generate classes at runtime — proxies (CGLIB, ByteBuddy, `java.lang.reflect.Proxy`), scripting engines like Groovy, serialisation frameworks — normally cache what they generate. Used carelessly (a new Groovy class per evaluated script, a new proxy class per request), they define classes forever.

### Reproducing it

This program defines the same small class over and over, each time with a **new class loader**. A class's identity is its name *plus* its loader, so each definition is a distinct class with its own metadata. The list keeps every class, and therefore every loader, reachable.

```java title="MetaspaceOom.java"
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

public class MetaspaceOom {
    public static class Payload {
        public int value() { return 42; }
    }

    // Each loader defines its own copy of Payload from the same bytes.
    static class OneShotLoader extends ClassLoader {
        Class<?> define(byte[] bytes) {
            return defineClass(Payload.class.getName(), bytes, 0, bytes.length);
        }
    }

    public static void main(String[] args) throws Exception {
        byte[] bytes;
        try (InputStream in = MetaspaceOom.class
                .getResourceAsStream("MetaspaceOom$Payload.class")) {
            bytes = in.readAllBytes();
        }
        List<Class<?>> pinned = new ArrayList<>(); // keeps every loader alive
        try {
            while (true) {
                pinned.add(new OneShotLoader().define(bytes));
            }
        } catch (OutOfMemoryError e) {
            int count = pinned.size();
            pinned = null;
            System.out.println("Classes defined: about " + (count / 1000) * 1000);
            System.out.println("Caught: " + e);
        }
    }
}
```

```output
$ java -XX:MaxMetaspaceSize=16m MetaspaceOom
Classes defined: about 2000
Caught: java.lang.OutOfMemoryError: Metaspace
```

This ran on OpenJDK 26; the count depends on the JDK version and Metaspace overheads. The program reads its own nested class's bytes from the class path with `getResourceAsStream`, then calls the protected `defineClass` from a `ClassLoader` subclass. If you delete `pinned.add(...)` and keep only the `define` call, the loaders become unreachable after each iteration, the collector unloads their classes, and the program runs indefinitely. That is the leak in miniature: the problem is not creating classes but keeping their loaders reachable.

### Diagnosing and fixing it

Watch the loaded-class count and Metaspace use over time: `jcmd <pid> VM.metaspace` or `jstat -gc <pid>` ([[c2-jcmd-jstat]]), or the `Metaspace` pool in JMX. A count that climbs with each redeploy or with traffic means classes are not being unloaded. `-Xlog:class+load` and `-Xlog:class+unload` show which classes are loaded and whether any are ever unloaded. In a heap dump, look for many instances of the same class loader type (for example several `WebappClassLoader`s or `LaunchedClassLoader`s) and follow their paths to GC roots to find what pins them.

Fixes target the pinning reference: deregister JDBC drivers and stop threads in shutdown hooks, remove `ThreadLocal` values, cache generated classes, or prefer a full restart over hot redeploys in production. Setting `MaxMetaspaceSize` is still good practice, because it turns slow native-memory growth into a clear error instead of a process killed by the operating system.

## OutOfMemoryError: Direct Buffer Memory {#c2-oome-direct}

**Direct buffer memory** is native memory allocated outside the Java heap by `ByteBuffer.allocateDirect` and used by NIO for I/O ([[c2-direct-memory]]). The error **`OutOfMemoryError: Cannot reserve N bytes of direct buffer memory`** (in older JDKs simply `Direct buffer memory`) means a new direct buffer would push the total over the JVM's limit.

Why use memory outside the heap? When Java writes a heap `byte[]` to a socket or file, the JVM must first copy it into native memory, because the garbage collector may move heap objects while the operating system is reading them. A direct buffer already lives in native memory at a fixed address, so the operating system can read and write it with no copy. Netty, gRPC, Kafka clients, database drivers and NIO-based HTTP servers rely on direct buffers for exactly this reason.

The limit is `-XX:MaxDirectMemorySize`. If you do not set it, it defaults to the maximum heap size (`-Xmx`). So a service with a 4 GB heap may use up to another 4 GB of direct memory, which surprises people sizing containers ([[c2-container-memory]]).

### Why it is tricky

A direct buffer has two parts: a small `DirectByteBuffer` object on the heap, and the large native block. The native block is freed only when the heap object is garbage-collected (a `Cleaner` registered on it then releases the memory; see [[c2-finalization-cleaner]]). If the heap is large and mostly idle, those small objects may sit in the old generation for a long time without a collection, holding gigabytes of native memory. To mitigate this, when a reservation fails, the JDK triggers `System.gc()` and retries a few times before throwing. That fallback is defeated by `-XX:+DisableExplicitGC`, a flag some tuning guides recommend — combining it with heavy direct buffer use is a known cause of this error.

### Reproducing it

```java title="DirectOom.java"
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.List;

public class DirectOom {
    public static void main(String[] args) {
        List<ByteBuffer> buffers = new ArrayList<>();
        try {
            while (true) {
                buffers.add(ByteBuffer.allocateDirect(1024 * 1024));
            }
        } catch (OutOfMemoryError e) {
            System.out.println("Buffers allocated: " + buffers.size());
            System.out.println("Caught: " + e.getMessage());
        }
    }
}
```

```output
$ java -XX:MaxDirectMemorySize=16m DirectOom
Buffers allocated: 16
Caught: Cannot reserve 1048576 bytes of direct buffer memory (allocated: 16777216, limit: 16777216)
```

Exactly sixteen 1 MiB buffers fit under a 16 MiB limit, and the message (OpenJDK 26 format) reports the request, what is already reserved, and the limit. The heap barely changed: sixteen `DirectByteBuffer` objects are a few kilobytes. A heap dump would make this look like a healthy JVM, which is why direct memory problems are often misdiagnosed.

### Diagnosing and fixing it

The JMX `BufferPoolMXBean` named `direct` reports the count and total capacity of direct buffers; frameworks such as Micrometer expose it as `jvm.buffer.memory.used`. Native Memory Tracking (`-XX:NativeMemoryTracking=summary`, then `jcmd <pid> VM.native_memory summary`) shows direct buffers in its `Other` category on recent JDKs ([[c2-native-memory-leaks]]).

Fixes: **reuse** direct buffers through a pool instead of allocating one per request (Netty's `PooledByteBufAllocator` does this, and its reference-counted buffers must be `release()`d, or they leak); set `MaxDirectMemorySize` deliberately and include it when sizing containers; avoid `-XX:+DisableExplicitGC` in applications that rely on direct buffers, or use `-XX:+ExplicitGCInvokesConcurrent` with G1 instead.

## StackOverflowError {#c2-stackoverflow}

**`StackOverflowError`** is thrown when a thread needs a new stack frame and its stack has no room left. Each thread has its own fixed-size stack ([[c2-stack-frames]]); every method call pushes a **frame** holding its local variables, operand stack and return address, and every return pops one. If calls nest too deeply, the stack runs out.

The usual cause is **unbounded recursion**: a recursive method with a missing or unreachable base case ([[a1-recursion]]). Less obvious causes are mutual recursion through framework code — `toString()`, `equals()` or `hashCode()` on two objects that reference each other, or a JSON serializer following a bidirectional JPA relationship back and forth — and legitimately deep recursion on large inputs, such as a recursive depth-first search on a graph with a million nodes in a chain, or parsing deeply nested data.

### Reproducing it

```java title="Overflow.java"
public class Overflow {
    static int depth = 0;

    static void recurse() {
        depth++;
        recurse(); // no base case
    }

    public static void main(String[] args) {
        try {
            recurse();
        } catch (StackOverflowError e) {
            System.out.println("StackOverflowError at depth " + depth);
        }
    }
}
```

```output
$ java Overflow
StackOverflowError at depth 47019
$ java -Xss256k Overflow
StackOverflowError at depth 1479
```

The numbers are from one run on OpenJDK 26 on macOS (AArch64) and will differ on your machine and between runs. The depth depends on the stack size, on how large each frame is, and on whether the method was running interpreted or JIT-compiled at the time (compiled frames are usually smaller, so depth often varies run to run). `-Xss` sets the stack size for new threads; the default on 64-bit Linux and macOS is 1 MB for most threads. Shrinking it to 256 KB cut the depth far more than proportionally here, because the interpreter frames used early in the run are large. A frame with more local variables and parameters is larger, so a method with many locals overflows sooner.

### Why the stack trace looks strange

The stack trace of a `StackOverflowError` is usually the same few lines repeated, and it is truncated: the JVM records at most 1024 frames by default (`-XX:MaxJavaStackTraceDepth`). The repeating cycle *is* the diagnosis — it shows which methods call each other. Look for where the cycle begins to find the entry point.

Catching `StackOverflowError` is safer than catching `OutOfMemoryError`, because unwinding the stack frees the space immediately. But code deep in the recursion may have been interrupted midway through updating state, so treat recovery with care. Some frameworks catch it at a request boundary to return an error for one malicious deeply-nested input without killing the server.

### Fixing it

Fix the base case if the recursion was never meant to be unbounded. Break cycles in `toString`/`equals`/`hashCode` and use annotations such as Jackson's `@JsonManagedReference`/`@JsonBackReference` or `@JsonIgnore` on bidirectional relationships. For legitimately deep algorithms, convert recursion to iteration with an explicit stack (`ArrayDeque`) on the heap, which can grow far larger than a thread stack. Raising `-Xss`, or creating one worker thread with a larger stack via the `Thread(ThreadGroup, Runnable, String, long stackSize)` constructor, is a valid targeted fix for a known-deep workload, but raising `-Xss` globally multiplies memory use by the number of threads. Note that Java does not perform tail-call optimisation, so rewriting a method in tail-recursive form does not help.

> [!NOTE] Running out of threads
> A related but different message, `OutOfMemoryError: unable to create native thread`, means the operating system refused to create another thread — because of a per-process thread limit, or not enough native memory for another stack. It is fixed by using fewer threads (pools, or virtual threads in Java 21), not by changing the heap.

## In real systems

Production JVMs are usually started with heap dump on OOM, exit on OOM, explicit `-Xmx` or `MaxRAMPercentage`, and capped Metaspace, so that failures are loud, recorded and followed by a clean restart. Dashboards track heap after GC, Metaspace used, loaded class count, direct buffer memory and thread count. The container memory limit must cover all of them plus thread stacks and the JVM's own overhead; when the total exceeds the container limit, the kernel's OOM killer ends the process with no Java error at all — a symptom people often confuse with an `OutOfMemoryError`.

## Common mistakes

**Raising `-Xmx` for every OutOfMemoryError.** It only helps the heap message, and even then only when there is no leak; with a leak it just delays the failure. Read the message first.

**Reading the OOM stack trace as the culprit.** It shows the last allocation, not the biggest consumer. Use the heap dump.

**Forgetting native memory when sizing containers.** Heap, Metaspace, direct buffers, code cache and thread stacks all count against the container limit. A 2 GB heap in a 2 GB container is guaranteed to be killed.

**Disabling explicit GC in a Netty or NIO-heavy service.** It removes the fallback that frees unreachable direct buffers, turning a recoverable situation into an error.

**Fixing StackOverflowError by raising `-Xss` everywhere.** It costs memory on every thread and hides an infinite recursion bug instead of fixing it.

## Interview perspective

**"What is the difference between OutOfMemoryError and StackOverflowError?"** OOM means a shared memory area (heap, Metaspace, direct memory) could not satisfy an allocation; SOE means one thread's stack ran out of frames. Both are `VirtualMachineError`s.

**"Your service throws OutOfMemoryError: Java heap space after two days. What do you do?"** Check heap-after-GC over time to separate leak from undersizing, capture a heap dump on OOM, look at the dominator tree and paths to GC roots, then fix retention or resize. Mention that raising the heap without understanding is a delay, not a fix.

**"Metaspace OOM after several redeploys?"** Classloader leak: something outside the app still references a class from the old deployment, pinning the loader and all its classes. Look for duplicate loaders in a heap dump.

**Follow-up: "Heap looks fine but the process is killed or you get direct buffer OOM."** Native memory: direct buffers, Metaspace, threads; check `BufferPoolMXBean`, NMT, and the container limit.

## Practice

1. Run `HeapOom` with `-Xmx32m` under G1 and then under `-XX:+UseSerialGC`. Explain the difference in retained MiB.
2. Remove `pinned.add` from `MetaspaceOom` so it only calls `define`. Run it with `-XX:MaxMetaspaceSize=16m -Xlog:class+unload` for a few seconds and describe what the log shows.
3. Write a recursive and an iterative depth-first search over a linked chain of 200,000 nodes. Show that only the recursive version overflows with default settings.
4. A Netty service with `-Xmx4g -XX:+DisableExplicitGC` in a 6 GB container fails with direct buffer OOM. List three changes you would consider and explain each.

```quiz
Q: A service has 40% of its heap free but fails with `OutOfMemoryError: Metaspace`. What is the right first step?
- [ ] Increase `-Xmx` so there is more room overall
- [x] Check whether loaded classes keep increasing and look for class loaders that are never unloaded
- [ ] Switch from G1 to ZGC
- [ ] Reduce the thread stack size with `-Xss`
> Metaspace holds class metadata in native memory, separate from the heap, so heap size and collector choice do not address it. A steadily rising class count points to runtime class generation or a classloader leak, where one reference pins a loader and all its classes.
```

```quiz
Q: Why can a JVM run out of direct buffer memory while its heap looks almost empty?
- [ ] Direct buffers are stored in Metaspace
- [ ] The heap is compacted, which frees direct buffers early
- [x] Each direct buffer's native block is freed only when its small heap object is collected, which may not happen for a long time
- [ ] Direct buffers are never freed in Java
> A `DirectByteBuffer` on the heap is tiny, so it creates little GC pressure, yet it owns a large native block released by a Cleaner after collection. Direct buffers are freed, just late; they are not in Metaspace.
```

```quiz
Q: The same `StackOverflowError` program reports different depths on different runs. Why?
- [ ] The stack size changes randomly between runs
- [x] Frame sizes differ between interpreted and JIT-compiled code, and when compilation happens varies
- [ ] The garbage collector frees stack frames during the run
- [ ] StackOverflowError is thrown at a random depth by design
> The stack size is fixed by `-Xss`, but each frame's size depends on how the method is executing. JIT timing varies between runs, so the number of frames that fit varies. Stack frames are not managed by the garbage collector.
```

## Quick revision {#quick-revision}

- Read the message: it names the exhausted area. Heap → `-Xmx`; Metaspace → `-XX:MaxMetaspaceSize`; direct buffers → `-XX:MaxDirectMemorySize`; stack → `-Xss`.
- OOM is thrown only after GC (and class unloading) fail to make room; it hits whichever thread allocates next, so its stack trace is weak evidence.
- **Heap space**: undersized heap, leak, or oversized single allocation; tell apart by heap-after-GC trend; `-XX:+HeapDumpOnOutOfMemoryError`, `-XX:+ExitOnOutOfMemoryError`; related: `GC overhead limit exceeded`, `Requested array size exceeds VM limit`.
- **Metaspace** (native, unlimited by default, replaced PermGen in JDK 8): classes created and never unloaded; a class unloads only when its loader is unreachable; redeploy classloader leaks and runtime class generation.
- **Direct buffer**: `ByteBuffer.allocateDirect`; limit defaults to `-Xmx`; native block freed by a Cleaner after the heap object is collected; JDK calls `System.gc()` before failing, so `DisableExplicitGC` hurts; pool and reuse buffers.
- **StackOverflowError**: unbounded or very deep recursion, cyclic `toString`/`equals`/serialisation; depth depends on `-Xss`, frame size and JIT; no tail-call optimisation; fix base case or convert to iteration.
- Container limit must cover heap + Metaspace + direct + code cache + thread stacks, or the kernel kills the process without a Java error.

## Key takeaways {#key-takeaways}

- `OutOfMemoryError` and `StackOverflowError` are JVM errors signalling that a specific memory area is exhausted; the message tells you which one.
- For heap OOM, the trend of heap usage after garbage collection separates a leak from an undersized heap, and a heap dump shows what is retained.
- Metaspace grows only when classes are created and not unloaded; keeping one class loader reachable keeps all its classes alive.
- Direct buffer memory lives outside the heap and is freed late, so a healthy-looking heap can coexist with a direct memory failure.
- Stack overflows come from recursion depth; fix the recursion before reaching for `-Xss`.
- Configure production JVMs to dump and exit on OOM, and size containers for all memory areas, not only the heap.
