---
summary: The JVM is built from three cooperating parts — a class loader subsystem that brings classes in, runtime data areas that hold everything a running program needs, and an execution engine that runs bytecode and reclaims memory. This lesson maps those parts so that later topics on class loading, memory, garbage collection and JIT compilation have a place to fit.
difficulty: intermediate
minutes: 45
objectives:
  - Describe the three main subsystems of the JVM and how a class flows through them
  - Explain the loading, linking and initialisation phases and the built-in class loaders
  - Classify each runtime data area as per-thread or shared and say what it stores
  - Explain how the interpreter, JIT compilers and garbage collector share the execution engine
  - Diagnose StackOverflowError and OutOfMemoryError by naming the area involved
---

## Introduction

When you type `java -jar app.jar`, an operating-system process starts, and inside it a program — the **Java Virtual Machine (JVM)** — has to do a lot before your `main` method runs. It must find your classes among jar files, check they are safe, lay out memory for objects and threads, and start executing bytecode, while later compiling the busiest code to machine instructions and cleaning up objects nobody uses.

**JVM architecture** is the name for how that work is divided up. The JVM specification describes an abstract machine; the implementation you almost certainly use is **HotSpot**, the JVM inside OpenJDK and the builds derived from it (Oracle, Temurin, Corretto and others). This lesson describes the specification's model and notes where HotSpot's choices matter.

Why learn the architecture? Because almost every production JVM problem is about one part of it. `ClassNotFoundException` is the class loader subsystem. `StackOverflowError` is a thread's stack. `OutOfMemoryError: Java heap space` and `OutOfMemoryError: Metaspace` are two different runtime data areas. Slow first requests after a deploy are the execution engine warming up. Knowing the map lets you go straight to the right part.

## Before you start

- **JDK, runtime and JVM** — what the `java` launcher is. See [[c2-jvm-jdk-jre]].
- **Bytecode and class files** — what the JVM loads and executes, including frames, operand stacks and the constant pool. See [[c2-bytecode]].
- **Threads** at the level of "a program can run several call stacks at once" is enough.

## The intuition: a factory

Picture the JVM as a factory. The **receiving department** (class loader subsystem) accepts parts — class files — checks them, and files them in the catalogue. The **warehouse and workbenches** (runtime data areas) hold everything: a shared storeroom of objects, a shared catalogue of class blueprints, and one private workbench per worker. The **workers** (the execution engine) follow the instructions in the blueprints; the more often a task is done, the more likely a specialist builds a dedicated machine for it (the JIT compiler). A cleaning crew (the garbage collector) removes objects nobody is using.

The analogy stops at timing: classes are not delivered in one batch at startup. The JVM loads each class lazily, the first time it is needed.

```mermaid title="The three subsystems of the JVM"
flowchart TB
  CF[".class files, jars, modules"] --> CL["Class loader subsystem: load, link, initialise"]
  CL --> MA["Method area / Metaspace"]
  subgraph RDA["Runtime data areas"]
    MA
    HP["Heap"]
    ST["Per thread: JVM stack, PC register, native stack"]
  end
  RDA <--> EE["Execution engine: interpreter, JIT, GC"]
  EE <--> NI["Native method interface (JNI)"]
  NI <--> NL["Native libraries"]
```

## Class Loader Subsystem {#c2-classloader-subsystem}

The **class loader subsystem** is the part of the JVM that finds a class's bytes, turns them into an in-memory class, checks and prepares it, and runs its static initialiser. It is how code gets *into* the JVM. Nothing executes until its class has gone through it.

The work happens in three phases, taught in depth in [[c2-loading-linking-init]]:

1. **Loading.** A class loader locates the binary representation — usually a `.class` entry in a jar or directory, but possibly bytes generated at runtime — and the JVM parses it into its internal class structure in the method area, creating a `java.lang.Class` object that represents it. Version checks happen here (an unsupported class file version throws `UnsupportedClassVersionError`).
2. **Linking**, in three steps. **Verification** proves the bytecode is type-safe and structurally valid ([[c2-bytecode-verifier]]). **Preparation** allocates the class's static fields and sets them to default values (`0`, `false`, `null`). **Resolution** turns symbolic references in the constant pool into direct references; HotSpot does this lazily, on first use.
3. **Initialisation.** The JVM runs the class's `<clinit>` method — the static field initialisers and `static {}` blocks in source order. This happens exactly once, on the class's first *active use*: creating an instance, calling a static method, reading or writing a non-constant static field, or initialising a subclass. The JVM guarantees it is thread-safe: if two threads trigger it together, one runs it and the other waits.

### The built-in loaders

Since Java 9 (the module system) a standard JVM has three built-in class loaders:

| Loader | Loads | Visible from Java as |
|---|---|---|
| **Bootstrap** | core modules such as `java.base` (`java.lang`, `java.util`) | `null` — it is part of the JVM itself, written in C++ |
| **Platform** | other Java SE and JDK modules, such as `java.sql` | `ClassLoader.getPlatformClassLoader()` |
| **Application** (system) | your classes from the classpath and module path | `ClassLoader.getSystemClassLoader()` |

Before Java 9 the platform loader was called the extension loader and loaded jars from `jre/lib/ext`; that mechanism was removed. This program shows the three:

```java title="Loaders.java"
public class Loaders {
    public static void main(String[] args) {
        System.out.println("String:  " + String.class.getClassLoader());
        System.out.println("Sql:     " + java.sql.Date.class.getClassLoader().getName());
        System.out.println("Loaders: " + Loaders.class.getClassLoader().getName());
        System.out.println("Parent:  " + Loaders.class.getClassLoader().getParent().getName());
    }
}
```

```output
String:  null
Sql:     platform
Loaders: app
Parent:  platform
```

`String` prints `null` because the bootstrap loader has no Java object. The application loader's parent is the platform loader, whose parent is the bootstrap loader.

The loaders cooperate through **parent delegation** ([[c2-parent-delegation]]): asked for a class, a loader first asks its parent, and only searches its own locations if the parent cannot find it. This is why your own `java.lang.String` on the classpath is never used instead of the real one — the bootstrap loader always answers first — and why each core class is loaded exactly once.

A class's runtime identity is the pair *(class name, defining loader)*. The same `.class` file loaded by two different loaders produces two different, incompatible classes, which is the source of the puzzling `ClassCastException: com.x.Foo cannot be cast to com.x.Foo`. Application servers, plugin systems and Spring Boot's fat-jar launcher deliberately create custom loaders to isolate applications or load classes from nested jars. A class (and the loader that loaded it) can be unloaded only when the loader itself is unreachable; see [[c2-class-unloading]].

Two errors come from this subsystem and are often confused ([[c2-cnfe-vs-ncdfe]]): `ClassNotFoundException` is a checked exception thrown when code *explicitly* asks for a class by name (`Class.forName`, `loadClass`) and none is found; `NoClassDefFoundError` is thrown when a class that was present at compile time cannot be found or initialised when the JVM needs it implicitly.

## Runtime Data Areas {#c2-runtime-data-areas}

The **runtime data areas** are the regions of memory the JVM sets up to run a program. The specification divides them by lifetime: some exist **per thread**, created when a thread starts and destroyed when it ends, and some are **shared** by all threads for the life of the JVM. That one distinction answers many questions: per-thread data needs no locking; shared data is where race conditions and memory leaks happen.

| Area | Scope | Holds | Typical error |
|---|---|---|---|
| PC register | per thread | address of the current bytecode instruction | — |
| JVM stack | per thread | one frame per method call: locals, operand stack, frame data | `StackOverflowError` |
| Native method stack | per thread | frames of native (C/C++) code | `StackOverflowError` |
| Heap | shared | all objects and arrays | `OutOfMemoryError: Java heap space` |
| Method area (Metaspace) | shared | class metadata, runtime constant pools, method bytecode | `OutOfMemoryError: Metaspace` |

### Per-thread areas

The **program counter (PC) register** ([[c2-pc-register]]) holds the address of the bytecode instruction the thread is executing, so each thread can be paused and resumed at its own place. While a thread runs a native method its value is undefined.

The **JVM stack** ([[c2-stack-frames]]) holds a **frame** for every method call in progress. A frame contains the method's local variable array, its operand stack, and a reference to its class's runtime constant pool plus the information needed to return. Calling a method pushes a frame; returning pops it. A thread's stack has a fixed maximum size (set with `-Xss`, commonly 1 MB by default on 64-bit Linux and macOS), so unbounded recursion eventually runs out:

```java title="Areas.java"
public class Areas {
    static int depth = 0;

    static void recurse() {
        depth++;
        recurse();
    }

    public static void main(String[] args) {
        try {
            recurse();
        } catch (StackOverflowError e) {
            // The exact depth depends on -Xss and on JIT state, so only check it is large.
            System.out.println("StackOverflowError after many frames: " + (depth > 1000));
        }
        System.out.println("thread: " + Thread.currentThread().getName());
    }
}
```

```output
StackOverflowError after many frames: true
thread: main
```

The program survives because only the `main` thread's stack overflowed and unwound; the heap and other threads were unaffected. See [[c2-stackoverflow]].

The **native method stack** ([[c2-native-method-stack]]) supports methods written in C or C++ through JNI. In HotSpot it is the same OS thread stack the Java frames use.

### Shared areas

The **heap** ([[c2-heap-area]]) is where every object and array lives, whatever method created it. Local *variables* live in frames, but if a variable is a reference, the object it points to is on the heap (the JIT may avoid some allocations through escape analysis, but the language model is "objects on the heap"). The heap's size is bounded by `-Xms` and `-Xmx`, and it is managed by the garbage collector, which reclaims objects no longer reachable. See [[c2-stack-vs-heap]] for the classic comparison.

The **method area** stores per-class data: the runtime constant pool, field and method descriptions, method bytecode and static-field metadata. The specification leaves its implementation open. HotSpot up to Java 7 used a fixed-size heap region called PermGen; since Java 8 it uses **Metaspace** ([[c2-metaspace]]), allocated in native memory and unbounded by default (cap it with `-XX:MaxMetaspaceSize`). Since Java 8, static field *values* and interned strings are stored on the heap, not in this area. Applications that generate many classes, or leak class loaders on redeploy, exhaust Metaspace.

The JVM also uses memory outside these areas: the **code cache** for JIT-compiled machine code ([[c2-code-cache]]), thread stacks, GC bookkeeping, and **direct buffers** allocated with `ByteBuffer.allocateDirect` ([[c2-direct-memory]]). This is why a JVM process's resident memory is always larger than `-Xmx`, which matters when you size containers.

> [!MISTAKE] "Primitives go on the stack, objects on the heap"
> Close, but imprecise. Local variables of primitive type live in frames. An `int` *field* lives inside its object on the heap, and a `static int` lives with the class's static data, also on the heap in HotSpot since Java 8. Where a value lives depends on whether it is a local variable or a field, not only its type.

## Execution Engine {#c2-execution-engine}

The **execution engine** is the part of the JVM that actually runs bytecode. It takes the methods that the class loader placed in the method area and executes them on each thread's stack, using the heap for objects. In HotSpot it has three cooperating components: an **interpreter**, **Just-In-Time (JIT) compilers**, and the **garbage collector**.

### Interpreter

The **interpreter** ([[c2-interpreter]]) executes bytecode one instruction at a time: read the opcode at the PC, perform it on the current frame, advance the PC. HotSpot's is a template interpreter, which generates a small piece of machine code for each opcode at startup. Interpreting starts instantly, with no compilation delay, but each instruction costs many machine instructions of dispatch overhead. That is fine for code that runs a few times and too slow for code that runs millions of times.

### JIT compilers

While interpreting, the JVM counts how often each method is called and how often loops iterate. When a method becomes **hot** ([[c2-hot-methods]]), a **JIT compiler** ([[c2-jit]]) compiles its bytecode to native machine code for the current CPU, stores it in the code cache, and future calls jump straight to it.

HotSpot has two compilers and uses them together in **tiered compilation** ([[c2-tiered-compilation]]), the default since Java 8. **C1** compiles quickly with light optimisation and adds profiling code; **C2** compiles slowly but optimises aggressively, using the profile gathered so far. Typical C2 optimisations include **inlining** ([[c2-inlining]]) small methods into their callers, **escape analysis** ([[c2-escape-analysis]]) to remove allocations of objects that never leave a method, and removing checks that the profile shows never fail. A long-running loop can even be switched to compiled code in the middle of its execution, called **On-Stack Replacement (OSR)** ([[c2-osr]]).

Because C2 optimises based on what it has seen, it sometimes guesses wrong — for example, it inlines the only implementation of an interface it has observed, and then a second implementation is loaded. The JVM then **deoptimises** ([[c2-deoptimization]]): it discards the compiled code and returns that method to the interpreter until it is recompiled. This speculation is why JIT-compiled Java can match or beat ahead-of-time compiled code on long-running workloads.

The practical consequence is **warm-up**: a freshly started service runs slower for its first seconds or minutes, until hot paths are compiled. Benchmarks must account for it ([[c2-jmh-warmup]]).

### Garbage collector

The **garbage collector (GC)** ([[c2-garbage-collection]]) belongs to the execution engine because it runs alongside your code and must cooperate with it: it finds heap objects that can no longer be reached from **roots** (local variables in live frames, static fields, JNI references and others) and reclaims their memory, often moving surviving objects to compact the heap. Many collectors need all application threads paused at a **safepoint** ([[c2-safepoints]]) for some phases. HotSpot ships several collectors with different trade-offs between pause time and throughput — G1 is the default for most server configurations, and ZGC targets very short pauses ([[c2-gc-collectors]]).

### The native interface

Finally, the execution engine can call code outside the JVM through the **Java Native Interface (JNI)**, used by the JDK itself for file and network I/O. See [[c2-jni]].

## Worked example: following one program through the JVM

Take `Loaders.java` above and follow `java Loaders`:

1. The launcher creates the JVM, which initialises the heap, Metaspace, GC threads and JIT compiler threads, and the bootstrap loader loads core classes such as `java.lang.Object`, `String` and `System`.
2. The application loader is asked for `Loaders`. It delegates to the platform loader, which delegates to the bootstrap loader; neither has it, so the application loader reads `Loaders.class` from the classpath. The class is verified, prepared and initialised.
3. The `main` thread gets a JVM stack and PC register. A frame for `main` is pushed and the interpreter starts at offset 0.
4. `String.class.getClassLoader()` — a resolved method reference — runs. The concatenated strings are allocated on the heap.
5. When `java.sql.Date` is first referenced, the platform loader loads it from the `java.sql` module, demonstrating lazy loading in the middle of the run.
6. `main` returns, its frame is popped, no non-daemon threads remain, and the JVM shuts down. Nothing ran long enough to be JIT-compiled.

## In real systems

A container that is killed by the kernel even though the heap never reached `-Xmx` is a runtime data area problem: Metaspace, thread stacks, code cache and direct memory also count ([[c2-container-memory]]). A service that is slow for the first minute after every deploy is the execution engine warming up, which teams address with traffic ramp-up, warm-up requests, or class data sharing. A memory leak after repeated hot redeploys in an application server is usually a class loader that cannot be unloaded. Diagnostics such as `jcmd`, Java Flight Recorder and heap dumps report on exactly these areas ([[c2-jcmd-jstat]], [[c2-jfr-jmc]]).

## Trade-offs and alternatives

The architecture trades startup cost for long-run performance and safety: lazy loading and verification add startup work, and interpreting before JIT compilation is slow, but in return code is checked before it runs and hot paths are optimised with real profile data. Garbage collection removes a whole class of manual memory bugs at the cost of CPU and occasional pauses. GraalVM Native Image shifts loading and compilation to build time for fast startup, giving up runtime class loading flexibility and adaptive optimisation.

## Common mistakes

- **Treating `-Xmx` as the process's memory limit.** It bounds only the heap. Leave room for Metaspace, stacks, code cache and direct memory.
- **Assuming all classes load at startup.** Classes load on first use, so `NoClassDefFoundError` can appear long after the application started.
- **Believing static fields live in PermGen.** PermGen no longer exists (removed in Java 8), and static values are on the heap in modern HotSpot.
- **Measuring performance in the first seconds.** Early timings measure the interpreter and C1, not steady state.

## Interview perspective

**"Describe the JVM architecture."** Name the three subsystems, the five runtime areas split into per-thread and shared, and the interpreter/JIT/GC inside the execution engine. Strong candidates trace a class from jar to execution.

**"What is stored on the stack versus the heap?"** Frames with local variables and partial results on the stack; all objects on the heap; class metadata in Metaspace. Follow-up: which errors each produces and which JVM flags size them (`-Xss`, `-Xmx`, `-XX:MaxMetaspaceSize`).

**"Why does Java get faster after running for a while?"** Tiered JIT compilation of hot methods using profile data; mention deoptimisation as the safety net for speculative optimisations.

## Practice

1. Run `Areas.java` with `-Xss256k` and with `-Xss4m`, printing `depth`. Explain the difference.
2. Run `java -Xlog:class+load Loaders` and find the line where `java.sql.Date` is loaded.
3. Run a small program with `-XX:+PrintCompilation` and identify which methods were compiled and at which tier.

```quiz
Q: Which runtime data areas are shared by all threads?
- [ ] JVM stack and PC register
- [x] Heap and method area
- [ ] Heap and native method stack
> The heap (objects) and the method area (class metadata) exist once per JVM. Each thread has its own PC register, JVM stack and native method stack, which is why local variables are thread-confined but objects can be shared.
```

```quiz
Q: Why does `String.class.getClassLoader()` return `null`?
- [ ] `String` has not been loaded yet
- [x] `String` is loaded by the bootstrap loader, which is part of the JVM and has no Java object
- [ ] Core classes are not loaded by any class loader
> Every class has a defining loader. For the bootstrap loader, which is implemented inside the JVM, the API returns `null` by convention.
```

```quiz
Q: A service in a 2 GB container with `-Xmx2g` is killed by the out-of-memory killer while its heap is half full. What is the most likely explanation?
- [ ] The garbage collector is not running
- [x] Non-heap memory such as Metaspace, thread stacks, code cache and direct buffers pushed the process above the container limit
- [ ] The JVM stack is stored in the heap
> `-Xmx` limits only the heap. The process also needs native memory for the other areas, so setting the heap equal to the container limit leaves no room for them.
```

## Quick revision {#quick-revision}

- Three subsystems: class loader subsystem, runtime data areas, execution engine (+ JNI to native libraries).
- Loading → linking (verify, prepare, resolve) → initialisation (`<clinit>`, once, on first active use, thread-safe).
- Loaders: bootstrap (`null`, `java.base`), platform (`java.sql` etc.), application (classpath). Parent delegation. Class identity = name + loader.
- Per thread: PC register, JVM stack (frames, `-Xss`, `StackOverflowError`), native method stack.
- Shared: heap (objects, `-Xmx`, GC), method area = Metaspace in HotSpot since Java 8 (native memory, `MaxMetaspaceSize`).
- Also native: code cache, direct buffers, thread stacks → process RSS > `-Xmx`.
- Execution engine: interpreter → C1 → C2 (tiered); inlining, escape analysis, OSR, deoptimisation; GC with safepoints.

## Key takeaways {#key-takeaways}

- The JVM loads classes lazily through cooperating class loaders, verifying and initialising each before use.
- Memory is divided into per-thread areas (stack, PC, native stack) and shared areas (heap, method area); each error names its area.
- HotSpot runs bytecode first in an interpreter and compiles hot methods with the C1 and C2 JIT compilers, which is why Java warms up.
- The garbage collector is part of the execution engine and reclaims unreachable heap objects.
- Heap size is not process size; Metaspace, stacks, code cache and direct memory add to it.
