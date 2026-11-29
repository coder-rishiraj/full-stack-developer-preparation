---
summary: The JVM divides its memory into areas with different owners, lifetimes and failure modes. You will learn what lives on each thread's stack and what lives on the shared heap, and how Metaspace, the PC register, the JIT code cache and direct memory fit around them, so you can reason about where data lives and diagnose the error each area produces when it fills up.
difficulty: intermediate
minutes: 55
objectives:
  - Explain what a thread stack holds and what the shared heap holds, and why Java splits memory this way
  - Trace the stack frames, local variable slots and operand stack for a simple method
  - Identify which memory area an OutOfMemoryError or StackOverflowError refers to and its likely cause
  - Describe Metaspace, the PC register, the code cache and direct memory and when each matters
  - Choose the JVM flags that size each area
---

## Introduction

Every running Java program uses memory for two very different purposes. Some data exists only while one method is running: its parameters, loop counters, intermediate values. Other data outlives the method that created it: a `User` returned from a repository, a `HashMap` cached for an hour, a list shared by two threads. The JVM keeps these in different places. Short-lived, per-call data goes on the **stack** that each thread owns; objects go on the **heap** that all threads share.

Knowing which is which explains a surprising amount of everyday Java. It is why changing a parameter inside a method does not affect the caller, but changing a field of an object parameter does. It is why infinite recursion gives `StackOverflowError` while a growing cache gives `OutOfMemoryError: Java heap space`. It is why local variables are thread-safe without locks while fields are not.

The stack and heap are not the whole story, though. The JVM Specification defines several **runtime data areas** (see [[c2-runtime-data-areas]]), and HotSpot adds a few of its own. This lesson starts with the stack-versus-heap distinction and then visits each area in turn: the heap, Metaspace (class metadata), stack frames, the per-thread program counter, the JIT code cache, and direct (off-heap) memory. For each one you will learn what it holds, who owns it, how it is sized, and the error you see when it runs out.

## Before you start

- **Primitive and reference types** — that an `int` variable holds a number while a `String` variable holds a reference to an object. See [[c1-primitives]] and [[c1-reference-types]].
- **How Java passes arguments** — Java always passes by value, including reference values. See [[c1-method-parameters]].
- **Class loading** — classes are loaded into the JVM and their metadata kept somewhere. See [[c2-class-loading]].
- **Recursion** — a method calling itself. See [[c1-recursion-java]].

## The intuition

Imagine an office. Each worker (a thread) has a personal notepad (the stack). When a worker starts a task (calls a method), they tear off a fresh sheet and jot down the task's inputs and scratch calculations. If the task needs a sub-task, a new sheet goes on top. When a task finishes, its sheet is thrown away and the worker continues on the sheet underneath. Nobody else reads a worker's notepad.

The office also has a shared warehouse (the heap) where actual things are kept: documents, folders, boxes. A worker's sheet does not contain the box; it contains a note saying "box 4127, aisle C" (a reference). Two workers can have notes pointing to the same box. When nobody holds a note for a box any more, the cleaning crew (the garbage collector) takes it away, at a time of its choosing.

The analogy has one limit worth naming: the JIT compiler can sometimes avoid putting an object in the warehouse at all, if it can prove the object never leaves one task. That is an optimisation, covered in [[c2-escape-analysis]], and does not change what your program means.

## Stack vs heap: the core distinction

Each Java thread has its own **JVM stack**, created with the thread. It holds one **frame** per method call that is currently in progress. A frame contains that call's local variables (including parameters) and a small working area for the bytecode. When the method returns, its frame is popped and everything in it is gone. Stacks are private: no other thread can see or touch them.

The **heap** is one region shared by all threads in the JVM. Every object and every array is created there, whether by `new`, a literal such as `"hello"`, autoboxing, or a library call. Objects stay on the heap for as long as they are reachable from some live reference, and the garbage collector reclaims them afterwards (see [[c2-garbage-collection]]).

The bridge between the two is the **reference**: a value, stored in a local variable slot or in an object's field, that points to a heap object. So the precise statement is: *local variables live in frames on the stack; a local variable of reference type holds a reference; the object it refers to lives on the heap.* Fields are part of their object, so a field, even an `int` field, lives on the heap with its object.

| | JVM stack | Heap |
|---|---|---|
| Owner | One per thread | Shared by all threads |
| Holds | Frames: local variables (primitives and references), operand stack, frame data | All objects and arrays, including their fields |
| Lifetime | A frame lives exactly as long as its method call | An object lives until it is unreachable and the GC reclaims it |
| Allocation | Push a frame on call, pop on return | Bump pointer in a thread-local buffer, occasionally slower paths ([[c2-tlab]]) |
| Thread safety | Inherently thread-confined | Needs synchronization if shared and mutable |
| Sized by | `-Xss` (per thread) | `-Xms`, `-Xmx` |
| When full | `StackOverflowError` | `OutOfMemoryError: Java heap space` |

### Seeing it in code

The following program shows the consequences: what a called method can and cannot change, and what happens when the stack fills up.

```java title="Frames.java"
public class Frames {
    static int depth = 0;
    static void recurse() { depth++; recurse(); }

    static void rename(StringBuilder sb, int n) {
        sb.append("-changed");   // mutates the shared heap object
        sb = new StringBuilder("new"); // only rebinds this frame's local slot
        n = 99;                  // only changes this frame's copy
    }

    public static void main(String[] args) {
        StringBuilder name = new StringBuilder("order");
        int count = 1;
        rename(name, count);
        System.out.println(name + " " + count);

        try {
            recurse();
        } catch (StackOverflowError e) {
            System.out.println("StackOverflowError; more than 1000 frames deep? " + (depth > 1000));
        }
        java.nio.ByteBuffer heap = java.nio.ByteBuffer.allocate(1024);
        java.nio.ByteBuffer direct = java.nio.ByteBuffer.allocateDirect(1024);
        System.out.println("heap buffer direct? " + heap.isDirect() + ", hasArray? " + heap.hasArray());
        System.out.println("direct buffer direct? " + direct.isDirect() + ", hasArray? " + direct.hasArray());
    }
}
```

```output
order-changed 1
StackOverflowError; more than 1000 frames deep? true
heap buffer direct? false, hasArray? true
direct buffer direct? true, hasArray? false
```

When `main` calls `rename(name, count)`, a new frame is pushed. Its slot `sb` receives a *copy of the reference* in `main`'s `name`, so both point to the same `StringBuilder` on the heap, and `append` changes that shared object; `main` sees "order-changed". Assigning `sb = new StringBuilder("new")` only overwrites `rename`'s own slot, and `n = 99` only overwrites `rename`'s copy of the number. When `rename` returns, its frame is discarded along with both changes, and the `"new"` builder becomes garbage.

`recurse()` pushes frames without end until the thread's stack is full, and the JVM throws `StackOverflowError`. The exact depth depends on the stack size, the frame size, and whether the method was compiled by the JIT, so the program only prints that it got past 1000; on a typical 64-bit desktop with default settings it reaches tens of thousands. The last two lines preview direct memory, covered at the end of this lesson.

> [!IMPORTANT] "Primitives on the stack, objects on the heap" is only half right
> Primitive *local variables* live in frames. Primitive *fields* live inside their object on the heap, and static fields live with their class's `Class` object, also on the heap. Where a value lives depends on whether it is a local, an instance field or a static field, not on its type.

## Heap Area {#c2-heap-area}

The **heap** is the runtime data area, shared by every thread, where the JVM allocates all class instances and arrays. It is created when the JVM starts, its contents are managed entirely by the garbage collector, and Java code has no way to free an object explicitly. When you write `new Order()`, the memory for that `Order` comes from the heap; when no live reference can reach it any more, the collector reclaims it.

### Sizing

Two flags set the bounds. `-Xms` is the initial heap size and `-Xmx` the maximum. The heap can grow from the first towards the second as needed (and some collectors shrink it again). Without flags, HotSpot picks defaults from the machine: the maximum is a quarter of physical memory, and the initial size about 1/64 of it. In containers, Java 10+ (and 8u191+) read the container's memory limit instead of the host's, and `-XX:MaxRAMPercentage` (default 25) is the usual knob there. Setting `-Xms` equal to `-Xmx` avoids resizing pauses for long-running servers. See [[c2-xms-xmx]] and [[c2-container-memory]].

The heap is not the JVM's whole memory footprint. A process with `-Xmx4g` routinely uses noticeably more than 4 GB of resident memory, because thread stacks, Metaspace, the code cache, GC data structures and direct buffers all live outside it.

### Internal layout

The JVM Specification says nothing about how the heap is organised; that is up to the collector. HotSpot's collectors are mostly **generational**, built on the observation that most objects die young. The heap is split into a **young generation**, made of **Eden** (where new objects are allocated) and two **survivor** spaces, and an **old generation** for objects that have survived several collections. Collecting only the young generation (a minor GC) is cheap because most of it is garbage. The default collector since Java 9, G1, divides the whole heap into equal-sized regions and assigns each region a role (Eden, survivor, old, or humongous for very large objects). ZGC gained a generational mode in JDK 21 (the non-generational mode was removed in JDK 24). The path an object takes through these spaces is covered in [[c2-allocation-lifecycle]] and [[c2-gc-generations]].

### What lives on the heap that you might not expect

- **Static fields.** Since JDK 7 (JDK-7017732), static fields are stored with the class's `java.lang.Class` object on the heap, not in the method area.
- **Interned strings.** The string pool has been on the heap since Java 7. See [[c1-string-pool]].
- **The `Class` objects themselves.** The metadata behind them is in Metaspace, but `Foo.class` is an ordinary heap object.
- **Lambda instances, boxed numbers, enum constants, exceptions, and the `byte[]` inside a heap `ByteBuffer`.**

### When it runs out

If, after a full garbage collection, the JVM still cannot find room for an allocation, it throws `java.lang.OutOfMemoryError: Java heap space`. A variant, `GC overhead limit exceeded`, means the JVM was spending nearly all its time collecting while recovering almost nothing (the Parallel collector reports it). `Requested array size exceeds VM limit` means an array larger than the JVM can address. The causes are either a heap that is genuinely too small for the workload or, more often, a leak: objects kept reachable by mistake, through an unbounded cache, a static collection or a listener that is never removed. Capture a heap dump with `-XX:+HeapDumpOnOutOfMemoryError` and look for the dominating objects. See [[c2-oome-heap]] and [[c2-memory-leaks]].

## Method Area & Metaspace {#c2-metaspace}

The **method area** is the runtime data area, shared by all threads, that stores per-class structures: each class's runtime constant pool, field and method descriptions, method bytecode, and the code of constructors and initialisers. The JVM Specification names the area but leaves its location and management to the implementation. In HotSpot since Java 8, the method area is implemented by **Metaspace**, a region of native memory (outside the Java heap) dedicated to class metadata.

### PermGen and why it was replaced

Before Java 8, HotSpot kept class metadata in the **permanent generation** (PermGen), a fixed-size part of the heap set by `-XX:MaxPermSize`. Its size was hard to guess: too small, and applications that loaded many classes (application servers, heavy use of proxies and generated classes) died with `OutOfMemoryError: PermGen space`. JDK 8 removed PermGen (JEP 122). Class metadata moved to Metaspace in native memory, while interned strings and static fields had already moved to the heap in JDK 7.

### What Metaspace holds

For each loaded class, Metaspace holds the internal class structure (HotSpot's `Klass`), method metadata and bytecode, the constant pool, annotations and other attributes, and resolution caches. Memory is allocated per **class loader**: each loader gets its own chunks, and when a loader is unloaded, its chunks are returned all at once. That is why class unloading frees Metaspace only in whole-loader units (see [[c2-class-unloading]]).

When compressed class pointers are enabled (the default on 64-bit with heaps under 32 GB), the `Klass` structures live in a separate, contiguous **compressed class space** within Metaspace, reserved at 1 GB by default (`-XX:CompressedClassSpaceSize`). This lets each object header refer to its class with 32 bits; see [[c2-compressed-oops]].

### Sizing and failure

By default Metaspace is limited only by available native memory, which means a leak grows it until the operating system or container intervenes. Set `-XX:MaxMetaspaceSize` to cap it, so a leak fails fast with a clear error instead of an out-of-memory kill. `-XX:MetaspaceSize` is not the initial size, despite the name: it is the threshold at which the first Metaspace-triggered GC happens, which is a chance to unload classes.

The two errors are `OutOfMemoryError: Metaspace` and `OutOfMemoryError: Compressed class space`. The usual causes are a class loader leak on redeploy, or code that generates classes without bound (some scripting engines, misused proxy or bytecode libraries). Check usage with `jcmd <pid> VM.metaspace` or `jstat -gc <pid>` (the `MU`/`MC` columns). See [[c2-oome-metaspace]].

> [!NOTE] Metaspace is not the heap
> A heap dump shows `Class` objects and loaders, but not Metaspace itself, and `-Xmx` does not limit it. When triaging an `OutOfMemoryError`, read the text after the colon first; it names the area.

## Stack Frames: Locals, Operand Stack & Frame Data {#c2-stack-frames}

A **stack frame** is the block of memory the JVM pushes onto a thread's stack each time a method is called, and pops when that call completes, whether normally or by throwing. It holds everything that one invocation needs: its local variables, a working stack for computing values, and bookkeeping that links it to its caller. Only one frame per thread is active at a time, the **current frame**, belonging to the method that is executing.

A frame has three parts.

### Local variable array

The **local variable array** is a numbered set of slots, one per variable. Its size is computed by `javac` and recorded in the class file (`max_locals`), so the JVM knows how big the frame is before the call starts. For an instance method, slot 0 holds `this`; parameters follow in declaration order; then the method's own locals. A slot holds an `int`, `float`, reference or other 32-bit-or-smaller value; `long` and `double` take two slots. `javac` can reuse a slot for different variables whose scopes do not overlap.

### Operand stack

The JVM's bytecode is stack-based: instructions take their inputs from and push their results onto the **operand stack**, a small last-in-first-out work area within the frame, whose maximum depth (`max_stack`) is also computed by `javac`. Consider this method:

```java title="Calc.java"
public class Calc {
    static int area(int w, int h) {
        int a = w * h;
        return a + 1;
    }
}
```

Compile it and disassemble it with `javap -c` (see [[c2-javap]]):

```bash
javac --release 21 Calc.java && javap -c Calc
```

```output
  static int area(int, int);
    Code:
         0: iload_0
         1: iload_1
         2: imul
         3: istore_2
         4: iload_2
         5: iconst_1
         6: iadd
         7: ireturn
```

(The output also shows the default constructor, omitted here.) Here is the frame during a call `area(3, 4)`, one row per instruction:

| Instruction | Effect | Locals [w, h, a] | Operand stack (top on right) |
|---|---|---|---|
| (entry) | parameters copied into slots 0 and 1 | [3, 4, –] | [] |
| `iload_0` | push local 0 | [3, 4, –] | [3] |
| `iload_1` | push local 1 | [3, 4, –] | [3, 4] |
| `imul` | pop two, push product | [3, 4, –] | [12] |
| `istore_2` | pop into local 2 | [3, 4, 12] | [] |
| `iload_2` | push local 2 | [3, 4, 12] | [12] |
| `iconst_1` | push constant 1 | [3, 4, 12] | [12, 1] |
| `iadd` | pop two, push sum | [3, 4, 12] | [13] |
| `ireturn` | pop and return to caller | – | – |

`area` is static, so there is no `this` and `w` is in slot 0. When `area` returns, the value 13 is pushed onto the *caller's* operand stack and `area`'s frame is gone. When a method calls another, the caller pushes the arguments onto its operand stack, and the invocation moves them into the new frame's local slots.

### Frame data

The rest of the frame is bookkeeping, which the specification describes in terms of what it must support rather than layout: a reference to the **runtime constant pool** of the current method's class (so instructions like `invokevirtual #7` can be resolved), the information needed to **return** to the caller (where to resume, and how to restore its frame), and support for **exception dispatch** (the method's exception table, consulted when something is thrown to find a matching `catch`). When no handler matches, the frame is popped and the search continues in the caller, which is how a stack trace forms.

### Interpreted vs compiled frames

The description above is the JVM Specification's abstract model and what the interpreter does. When the JIT compiles a method, HotSpot lays out a native frame instead, keeping values in CPU registers where it can and possibly inlining callees so their frames disappear altogether. The JVM can still reconstruct the abstract frames when it needs to (for a stack trace, a debugger, or deoptimization). See [[c2-jit]] and [[c2-deoptimization]].

### Stack size and StackOverflowError

Each thread's stack has a fixed maximum, set with `-Xss` (for example `-Xss512k`) or per thread through the `Thread` constructor's `stackSize` argument. The default on 64-bit Linux and macOS is 1 MB. When a call would need more room than is left, the JVM throws `StackOverflowError`. The usual causes are recursion without a correct base case, mutual recursion between `equals`/`hashCode`/`toString` of objects that reference each other, and very deep legitimate recursion (a recursive descent parser on deeply nested input). The fix is almost always to correct or remove the recursion; raising `-Xss` is a last resort that costs memory on every thread. See [[c2-stackoverflow]].

The opposite pressure exists too: each platform thread reserves its stack's address space, so ten thousand threads at 1 MB each reserve about 10 GB of virtual memory. Exhausting native memory or process limits gives `OutOfMemoryError: unable to create native thread`. Virtual threads (Java 21) avoid this by storing their stacks on the heap as small, growable chunks when they are not running. See [[c3-virtual-threads]].

Native methods called through the Java Native Interface (JNI) run on a **native method stack**. HotSpot uses the same thread stack for both Java and native frames. See [[c2-native-method-stack]].

## Per-Thread PC Register {#c2-pc-register}

The **program counter (PC) register** is a small per-thread area that records which instruction the thread is executing. Every JVM thread has its own. While a thread executes a Java method, its PC register holds the address of the current bytecode instruction within that method (the `0:`, `1:`, `2:` offsets in the `javap` listing above, relative to the method's code). While it executes a native method, the value is undefined by the specification, because the native code is not bytecode.

The PC register is what makes it possible for many threads to run the *same* method at once. The bytecode for `Calc.area` exists once, in Metaspace. Thread A might be at offset 2 (`imul`) with its own frame holding `[3, 4]`, while thread B is at offset 6 (`iadd`) in its own frame. Each thread's PC and stack together are its complete position in the program. When the operating system switches between threads, or the JVM parks one, the PC is part of the state that is saved and restored; that is how a thread resumes exactly where it stopped.

The interpreter updates the PC after each instruction: usually to the next one, or to a jump target for branches (`goto`, `if_icmpge`), or to an exception handler. It is also why a stack trace can name a line: each frame's saved bytecode index is mapped through the method's `LineNumberTable` to a source line.

In HotSpot practice, the abstract PC register corresponds to the interpreter's bytecode pointer, which lives in a CPU register while interpreting; compiled code uses the real CPU instruction pointer, and HotSpot maps that back to a bytecode index when needed. The PC register is the one runtime data area for which the specification defines no `OutOfMemoryError`: it is tiny and fixed-size.

> [!INTERVIEW] Why must the PC register be per-thread?
> Threads run concurrently and independently through shared code. A single shared counter could not describe where several threads are at once, and context switches would lose each thread's position. Per-thread PC plus per-thread stack is exactly a thread's execution state.

## JIT Code Cache {#c2-code-cache}

The **code cache** is a native memory region where HotSpot stores machine code generated at runtime, chiefly methods compiled by the Just-In-Time (JIT) compilers. A Java method starts out interpreted from its bytecode; when it becomes hot, the JIT compiles it to native instructions for the actual CPU, and the result has to live somewhere the processor can execute it. That somewhere is the code cache.

Besides compiled methods (called **nmethods** in HotSpot), the code cache holds the interpreter itself (generated at JVM startup), adapters that convert between interpreted and compiled calling conventions, and runtime stubs. It is outside the heap, so neither `-Xmx` nor the garbage collector's normal heap collection governs it, although compiled code that is no longer needed is reclaimed during GC cycles (since JDK 20, which removed the separate code sweeper).

### Segmented code cache

Since JDK 9 (JEP 197), with tiered compilation enabled, the code cache is split into three segments, so code with different lifetimes does not fragment one another:

| Segment | Holds |
|---|---|
| non-method | Interpreter, adapters, stubs (live for the whole run) |
| profiled | C1-compiled code with profiling counters (short-lived; replaced by C2 code) |
| non-profiled | Fully optimised C2 code (long-lived) |

The total is set with `-XX:ReservedCodeCacheSize`, which defaults to 240 MB when tiered compilation is on (48 MB without it). Tiered compilation and the C1/C2 compilers are covered in [[c2-tiered-compilation]].

### When it fills up

If the code cache becomes full, the JVM logs a warning such as `CodeCache is full. Compiler has been disabled.` and stops compiling new methods. The application keeps running, but any method not yet compiled stays interpreted, which can make it many times slower; this often appears as a sudden, unexplained performance drop hours into a run rather than as an error. Large applications with lots of code, heavy use of generated classes, or repeated deoptimization and recompilation are at risk. Monitor it with `jcmd <pid> Compiler.codecache` or the `CodeHeap` memory pools in JMX, and raise `-XX:ReservedCodeCacheSize` if it is near its limit. See [[c2-jit]].

## Direct / Off-Heap Memory {#c2-direct-memory}

**Direct memory** (also called off-heap memory) is native memory that Java code allocates and uses explicitly, outside the garbage-collected heap. The common way to get it is `ByteBuffer.allocateDirect(size)`, which returns a `DirectByteBuffer` whose contents live in memory obtained from the operating system rather than in a Java `byte[]`. The earlier `Frames` program showed the difference: a heap buffer reports `hasArray() == true` because it wraps a `byte[]`, while a direct buffer has no backing array.

### Why it exists

The reason is input/output (I/O). When Java writes a heap `byte[]` to a socket or file, the JVM cannot hand the array's address to the operating system directly, because the garbage collector may move the array during the call. So it first copies the data into a temporary native buffer and passes that. A direct buffer is already in native memory at a fixed address, so the operating system can read from or write into it without the extra copy. That is why NIO channels, Netty and most high-throughput networking and storage code use direct buffers. Memory-mapped files (`FileChannel.map`, returning a `MappedByteBuffer`) are a related form of off-heap memory backed by the page cache.

Off-heap storage is also used to hold large data sets (caches, columnar data) without making the garbage collector scan or copy them: a gigabyte of direct memory is invisible to GC, apart from the small `DirectByteBuffer` object that points to it.

### Lifecycle and limits

A direct buffer's native memory is freed when its small heap-side `DirectByteBuffer` object is garbage collected, via a `Cleaner` (see [[c2-finalization-cleaner]]). That creates a classic trap: the tiny heap objects put no pressure on the heap, so GC may not run for a long time while native memory piles up. To bound this, HotSpot limits total direct buffer memory with `-XX:MaxDirectMemorySize`; by default the limit equals the maximum heap size. When a new allocation would exceed it, the JDK triggers a GC to free unreachable buffers and, if that is not enough, throws `OutOfMemoryError: Direct buffer memory`. See [[c2-oome-direct]].

Allocating a direct buffer is also slower than allocating a heap array, so the advice is to allocate them once and reuse them (pools), which is what Netty does.

Since Java 22, the **Foreign Function & Memory API** (`java.lang.foreign`, JEP 454) is the supported way to manage off-heap memory explicitly: an `Arena` allocates `MemorySegment`s and frees them deterministically when the arena is closed, with bounds checks. It replaces most uses of the unsupported `sun.misc.Unsafe` memory methods, which are deprecated for removal (JEP 471, JDK 23). Memory allocated by native libraries through JNI is off-heap too, and is not tracked by any JVM limit; leaks there show up only as growing process memory. Native Memory Tracking (`-XX:NativeMemoryTracking=summary`, then `jcmd <pid> VM.native_memory`) breaks down the JVM's own native usage by area. See [[c2-native-memory-leaks]].

## How it works internally

Putting all the areas together for one JVM process:

```mermaid title="Runtime data areas in a HotSpot JVM"
flowchart TB
  subgraph T1["Thread 1 (private)"]
    P1["PC register"]
    S1["JVM stack: frames"]
  end
  subgraph T2["Thread 2 (private)"]
    P2["PC register"]
    S2["JVM stack: frames"]
  end
  H["Heap: objects, arrays, statics, string pool"]
  M["Metaspace: class metadata, bytecode"]
  C["Code cache: JIT-compiled code"]
  D["Direct memory: off-heap buffers"]
  S1 --> H
  S2 --> H
  H --> M
  S1 -.-> D
```

Arrows show references: locals in frames point to heap objects; every heap object's header points to its class metadata in Metaspace. The thread-private areas are created and destroyed with their thread. The shared areas are created at JVM startup.

| Area | Shared? | Holds | Sized by | Error when exhausted |
|---|---|---|---|---|
| Heap | Yes | Objects, arrays | `-Xms`, `-Xmx` | `OutOfMemoryError: Java heap space` |
| Metaspace | Yes | Class metadata | `-XX:MaxMetaspaceSize` | `OutOfMemoryError: Metaspace` |
| JVM stack | Per thread | Frames | `-Xss` | `StackOverflowError`; `OutOfMemoryError: unable to create native thread` |
| PC register | Per thread | Current bytecode index | fixed | none |
| Code cache | Yes | Compiled native code | `-XX:ReservedCodeCacheSize` | warning; compilation stops |
| Direct memory | Yes | Off-heap buffers | `-XX:MaxDirectMemorySize` | `OutOfMemoryError: Direct buffer memory` |

## In real systems

**Container memory budgets.** A pod with a 2 GB limit cannot use `-Xmx2g`: thread stacks (say 200 threads × 1 MB), Metaspace (often 100–300 MB for a Spring Boot service), the code cache, GC structures and Netty's direct buffers all need room. A common starting point is a heap of 50–75% of the container limit, then verify with Native Memory Tracking. A container that is killed by the kernel's out-of-memory killer with no Java error was often fine on heap but over budget in these other areas.

**Reading errors in production.** The message names the area: `Java heap space` (heap), `Metaspace` (class metadata), `Direct buffer memory` (NIO buffers), `unable to create native thread` (stacks / OS limits). `StackOverflowError` is almost always a recursion bug, and its stack trace shows the repeating frames.

**Thread safety from stack confinement.** Request handlers in Spring are singletons shared by all request threads; they are safe as long as per-request state is in local variables (each thread's frames) rather than fields (the shared heap). See [[c3-thread-confinement]].

## Trade-offs and alternatives

Stack allocation is nearly free and needs no GC, but it is limited to values whose lifetime matches a method call and whose size is known in advance, and Java exposes it only for primitives and references. The heap is flexible, supports sharing and objects of any lifetime, but costs allocation work, GC time and memory overhead per object (headers, padding; see [[c2-object-header]]).

Off-heap memory removes GC cost and copies for I/O, but brings back manual lifetime management, gives up the safety of the garbage collector, and is harder to observe. Use it for I/O buffers and very large, long-lived data; keep ordinary objects on the heap.

Project Valhalla's value classes, available only in early-access builds at the time of writing, aim to let objects without identity be stored flat in arrays and fields, narrowing the gap between primitives and objects. Until they ship in a release, assume every object has a header and lives on the heap (subject to escape analysis).

## Common mistakes

**"Objects created in a method live on the stack."** The object is on the heap; only the reference is in the frame. If the method returns the reference or stores it in a field, the object outlives the method. The JIT may scalar-replace objects that provably never escape, but that is an invisible optimisation, not a language rule.

**"Static fields live in the method area / PermGen."** That was true before Java 7/8. In current HotSpot, static fields are stored with the `Class` object on the heap.

**Fixing StackOverflowError with `-Xss`.** It hides a recursion bug and multiplies memory use across all threads. Fix the base case, or convert deep recursion to iteration with an explicit stack.

**Setting `-Xmx` equal to the container limit.** Leaves no room for non-heap memory and invites the out-of-memory killer.

**Allocating direct buffers per request.** Allocation is expensive and freeing waits for GC; pool and reuse them.

**Assuming `MetaspaceSize` is an initial size.** It is a GC threshold; use `MaxMetaspaceSize` to cap growth.

## Interview perspective

**"Stack vs heap in Java?"** One stack per thread holding frames with local variables and an operand stack; a shared heap holding all objects and arrays. References link them. Give the error for each, and the thread-safety consequence.

**"Where are static variables stored?"** With the class's `Class` object on the heap in Java 8+ HotSpot; class metadata in Metaspace. Mentioning the PermGen history shows depth.

**"Can an object be allocated on the stack in Java?"** Not by the language. HotSpot's escape analysis can scalar-replace a non-escaping object so no heap allocation happens; it does not allocate whole objects on the stack.

**"Your service has `-Xmx2g` but uses 3 GB of RSS. Why?"** Thread stacks, Metaspace, code cache, GC data, direct buffers and native libraries. Diagnose with Native Memory Tracking.

**"What is in a stack frame?"** Local variable array, operand stack, and frame data (constant pool reference, return information, exception handling). Walking through a `javap` trace is a strong answer.

```quiz
Q: A method declares `int[] counts = new int[10];` as a local variable. Where do the variable and the array live?
- [ ] Both on the stack, because the array is a local
- [x] The reference `counts` is in the method's frame; the array (including its ten ints) is on the heap
- [ ] Both on the heap, because arrays are objects
- [ ] The reference is in Metaspace and the array is on the stack
> Every array is an object, so it is allocated on the heap regardless of where its reference is stored. The local variable holds only a reference, in a slot of the current frame. The ints are elements of the heap array, not stack locals.
```

```quiz
Q: A service logs `OutOfMemoryError: Metaspace` after several hot redeploys. Which change addresses the cause?
- [ ] Increase -Xmx
- [ ] Increase -Xss
- [x] Find what keeps old application class loaders reachable and release it on undeploy
- [ ] Increase -XX:MaxDirectMemorySize
> Metaspace holds class metadata and is freed only when a class loader becomes unreachable. Growth per redeploy means old loaders are leaking. The heap, stack and direct memory limits govern different areas.
```

```quiz
Q: Why does each thread need its own PC register?
- [ ] Because bytecode is copied into each thread
- [x] Because threads execute shared bytecode independently, and each needs its own record of its current instruction
- [ ] Because the PC register stores the thread's heap objects
- [ ] Because only one thread may run a method at a time
> Bytecode exists once in Metaspace. Many threads can be at different points in the same method simultaneously, so each needs its own instruction pointer, saved and restored on context switches.
```

```quiz
Q: What happens when the JIT code cache fills up?
- [ ] OutOfMemoryError: Code cache is thrown and the JVM exits
- [x] The JVM warns and stops compiling, so not-yet-compiled methods stay interpreted and slower
- [ ] Compiled methods are moved to the heap
- [ ] The garbage collector deletes all compiled code and starts over
> A full code cache disables the JIT compiler. The program keeps running correctly, but hot methods compiled later stay in the interpreter, which shows up as a performance drop, not an exception.
```

## Practice

1. Run the `Frames` program with `-Xss256k` and with `-Xss4m`, printing `depth` exactly. Explain the difference, then run it with `-Xint` (interpreter only) and compare again.
2. Write three small methods and trace their frames with `javap -c`, as in the `area` table. Include an instance method (slot 0 is `this`) and one with a `long` parameter (two slots).
3. Start a Spring Boot or other sizeable app with `-XX:NativeMemoryTracking=summary` and run `jcmd <pid> VM.native_memory summary`. Write down the committed size of Java Heap, Class (Metaspace), Thread, Code and Other.
4. Allocate direct buffers in a loop without keeping references, with `-XX:MaxDirectMemorySize=64m`, and observe when GC frees them. Then keep references in a list and observe the `Direct buffer memory` error.

## Quick revision {#quick-revision}

- **Stack**: one per thread; frames per call; holds locals (primitives + references), operand stack, frame data; popped on return; `-Xss`; `StackOverflowError`.
- **Heap**: shared; all objects and arrays, their fields, static fields (with `Class` objects), string pool; managed by GC; `-Xms`/`-Xmx`; `OutOfMemoryError: Java heap space`.
- Reference values live wherever the variable or field is; objects always on the heap (escape analysis may scalar-replace, invisible to semantics).
- Java passes reference values by copy: callee can mutate the shared object but not rebind the caller's variable.
- Default max heap = 1/4 of RAM (container-aware); RSS > `-Xmx` because of non-heap areas.
- **Metaspace** (Java 8+, replaced PermGen): native memory for class metadata; per-loader chunks; unbounded unless `-XX:MaxMetaspaceSize`; compressed class space 1 GB default; `MetaspaceSize` is a GC threshold.
- **Frame**: local variable array (`max_locals`, slot 0 = `this` for instance methods, long/double = 2 slots), operand stack (`max_stack`), frame data (constant pool ref, return info, exception table).
- **PC register**: per thread; current bytecode index; undefined in native methods; no OOM.
- **Code cache**: native memory for JIT code; segmented since JDK 9; 240 MB default with tiered; when full, compilation stops (slowdown, no exception).
- **Direct memory**: `allocateDirect`, mapped files, FFM `Arena`; avoids copy for I/O; freed via Cleaner on GC; capped by `MaxDirectMemorySize` (default = max heap); `OutOfMemoryError: Direct buffer memory`.
- 1 MB default stack × many platform threads → `unable to create native thread`; virtual threads keep stacks on the heap.

## Key takeaways {#key-takeaways}

- Each thread's stack holds one frame per active method call with its locals and operand stack; the shared heap holds every object, and references connect them.
- Where a value lives depends on whether it is a local, an instance field or a static field, not on whether it is primitive.
- The JVM uses more than the heap: Metaspace, thread stacks, the code cache and direct memory all live in native memory and need room in your budget.
- Every memory error names its area; read that part of the message before changing any flag.
- Stack confinement is why locals are thread-safe and why stateless singletons work; anything on the heap that is shared and mutable needs synchronization.
- Off-heap memory trades GC cost for manual lifetime management; use it for I/O buffers and very large data, and reuse it.
