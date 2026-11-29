---
summary: HotSpot starts every method in an interpreter, watches which code runs often, and compiles that hot code to machine code at runtime — first quickly with C1, then aggressively with C2 using the profile it has gathered. You will learn how that pipeline works, why it relies on speculation that can be undone, and what it means for warm-up, benchmarks and production performance.
difficulty: advanced
minutes: 60
objectives:
  - Explain why the JVM interprets bytecode first and compiles only hot code
  - Trace a method through HotSpot's tiers (0, 3, 4) and say what C1 and C2 each contribute
  - Describe how invocation and back-edge counters trigger compilation, including On-Stack Replacement
  - Explain inlining and speculative optimisation, and why deoptimization makes speculation safe
  - Read -XX:+PrintCompilation output and design a benchmark that accounts for warm-up
---

## Introduction

A Java program is compiled twice. `javac` turns source code into **bytecode** — compact, portable instructions for an abstract machine. Your CPU cannot run bytecode, so something on the machine must translate it. The JVM could translate every method to native code before running anything, or it could read the bytecode one instruction at a time and act on it. HotSpot, the JVM inside OpenJDK, does both, at different moments, for different code.

**Just-In-Time (JIT) compilation** means compiling code to native machine instructions *while the program runs*, at the moment the JVM decides it is worth it. The decision is based on observation: code that runs once at startup is not worth the cost of optimising; a method called millions of times in a request loop is. And because the JIT compiles late, it knows things no ahead-of-time compiler could — which classes are actually loaded, which branch of an `if` is taken 99.9% of the time, which concrete type arrives at an interface call. It uses that knowledge to produce code faster than a conservative compiler would dare to.

This is why a freshly started Java service handles its first requests slowly and then speeds up, why microbenchmarks without warm-up lie, and why "Java is interpreted, so it is slow" has been wrong for two decades. This lesson covers the whole pipeline: the interpreter, tiered compilation with C1 and C2, the counters that find hot methods, On-Stack Replacement for long loops, inlining and speculation, and the deoptimization that lets the JVM back out when a guess was wrong.

## Before you start

- **Bytecode** — what javac produces and how the JVM's operand stack works. See [[c2-bytecode]].
- **JVM architecture** — where the execution engine sits relative to the class loader and runtime data areas. See [[c2-jvm-architecture]] and [[c2-execution-engine]].
- **Stack frames** — each method call gets a frame with local variables and an operand stack. See [[c2-stack-frames]].
- **Polymorphism** — a call through an interface can reach different implementations. See [[c1-polymorphism]].

## The intuition: a translator who learns the job

Imagine you move to a new country and must follow instruction manuals written in a language you read slowly. At first you translate each sentence as you go. That works but is slow. After a week you notice that you read the same three pages every morning, so you write out a translation of those pages and use it directly. A month later you rewrite them again, more cleverly: you noticed that step 7 always says "if the machine is blue…" and every machine you have seen is blue, so your rewrite just assumes blue — with a note to yourself to go back to the original manual if a red machine ever turns up.

That is the JVM. Translating sentence by sentence is the **interpreter**. The quick first translation is the **C1** compiler. The clever rewrite built on observed habits is **C2**. The note to go back if a red machine appears is **deoptimization**. The analogy stops at one point: the JVM keeps the original bytecode forever and can recompile any number of times, and it does all of this for thousands of methods concurrently on background compiler threads.

```mermaid title="The life of a method in HotSpot"
flowchart LR
  A["Bytecode loaded"] --> B["Tier 0: interpreter, counting"]
  B -->|"warm"| C["Tier 3: C1 code with profiling"]
  C -->|"hot"| D["Tier 4: C2 optimised code"]
  D -->|"assumption broken"| E["Deoptimize"]
  E --> B
```

## Interpreter {#c2-interpreter}

The **interpreter** is the part of the JVM that executes bytecode directly, one instruction at a time, without first compiling it to native code. Every method in HotSpot begins life in the interpreter. It is what runs your `main` method, your class initialisers, and every piece of code that is never hot enough to deserve compilation — which, in a typical application, is most of the code.

### What it does

Take this method and its bytecode (from `javap -c`):

```java title="Add.java"
static int add(int a, int b) {
    return a + b;
}
```

```output
0: iload_0
1: iload_1
2: iadd
3: ireturn
```

A naive interpreter is a loop: fetch the opcode at the current bytecode index, `switch` on it, do the work, advance. For `iload_0` it pushes local 0 onto the frame's operand stack; for `iadd` it pops two ints, adds them, and pushes the result. HotSpot's real interpreter is smarter than a `switch`: it is a **template interpreter**. At JVM startup it generates a small piece of native machine code for each bytecode (the template) and dispatches by jumping straight from one template to the next. It also keeps the top of the operand stack in a CPU register where it can. That makes it far faster than a C `switch` loop — but each bytecode is still handled in isolation. The interpreter cannot notice that `a + b` could live in registers for the whole method, or that a loop's bounds check is always true.

### Why start here

Interpreting has three real advantages. **Startup is instant**: there is nothing to compile before the first instruction runs. **Cold code costs nothing extra**: an error-handling path that runs once is never compiled, saving compile time and code-cache memory. And **the interpreter is where profiling starts**: while it runs a method, it increments counters for calls and loop iterations, and (once a method has been running a little while) records which branches are taken and which classes appear at call sites. That profile is the raw material for every later optimisation.

The cost is speed. Interpreted code commonly runs an order of magnitude or more slower than optimised compiled code for compute-heavy loops; the exact ratio depends heavily on the workload, so treat any single number with suspicion. That gap is why the JVM does not stay in the interpreter for code that matters.

### When code goes back

The interpreter is not only the starting point; it is also the safety net. When compiled code hits a situation its assumptions did not cover, HotSpot rebuilds an interpreter frame and continues there (see [[c2-deoptimization|Deoptimization]] below). Being able to fall back to the interpreter at any moment is what makes aggressive compilation safe.

> [!NOTE] -Xint and -Xcomp
> `java -Xint` forces interpret-only mode; it is useful for seeing how much the JIT is doing (try it on a hot loop and watch the time grow). `-Xcomp` forces compilation on first call, without a useful profile. Neither is for production.

## Tiered compilation: C1 and C2 {#c2-tiered-compilation}

**Tiered compilation** is HotSpot's strategy of using two JIT compilers in sequence: a fast, lightly optimising compiler for code that is warm, and a slow, heavily optimising one for code that is hot. It has been the default since JDK 8 (`-XX:+TieredCompilation`).

### The two compilers

**C1**, historically the "client" compiler, compiles quickly and applies cheap optimisations: some inlining of small methods, constant folding, simple register allocation. Its output is much faster than interpreting and is ready within milliseconds. **C2**, the "server" compiler, takes much longer per method and uses far more memory while compiling, but performs deep optimisations: aggressive inlining driven by the profile, escape analysis (see [[c2-escape-analysis]]), loop unrolling, range-check elimination, auto-vectorisation with SIMD instructions, and speculative optimisations based on observed types and branches.

Before tiering, you chose one: `-client` for fast startup or `-server` for peak throughput. Tiered compilation gets both: C1 quickly gets warm code off the interpreter, and C2 later replaces the hottest of it with the best code.

### The five levels

HotSpot numbers its execution levels 0 to 4:

| Level | Who runs the code | Profiling | Typical role |
|---|---|---|---|
| 0 | Interpreter | Counters, then full profile | Every method starts here |
| 1 | C1, full optimisation | None | Trivial methods (getters) where C2 could not do better |
| 2 | C1 | Counters only | Used when the C2 queue is backed up |
| 3 | C1 | Full profile (types, branches) | The normal path for warm code |
| 4 | C2 | None | Hot code, fully optimised |

The **common path is 0 → 3 → 4**. Level 3 code is fast native code that *also* records a detailed profile, so C2 has accurate data when its turn comes. Level 3 is slower than level 1 or 2 code because of that instrumentation — roughly a third slower in commonly quoted figures — which is why the JVM wants to move on from it rather than stay. Level 1 is chosen for methods so simple (an accessor returning a field) that profiling them is pointless. Level 2 exists for overload: if C2's compile queue is long, HotSpot may compile at level 2 to save profiling overhead, then move the method to 3 and on to 4 once the queue drains.

### Why not C2 straight away?

C2 needs a profile to do its best work, and gathering a profile in the interpreter is slow. C1 level-3 code gathers the same profile at native speed. Compile time matters too: C2 compiles can take tens or hundreds of milliseconds for large methods, and compiler threads compete with application threads for CPU. Spending that effort only on code that has proved itself hot is the economic core of the design.

### The code cache

Compiled code lives in the **code cache**, a native-memory area outside the Java heap (see [[c2-code-cache]]). Since JDK 9 it is segmented by default into non-method code (JVM stubs), profiled code (level 2 and 3) and non-profiled code (levels 1 and 4). If it fills, the JVM logs `CodeCache is full. Compiler has been disabled.` and stops compiling new code; the application keeps running, but newly hot methods stay interpreted, which can look like a sudden, unexplained slowdown. `-XX:ReservedCodeCacheSize` raises the limit (the default is 240 MB with tiered compilation on 64-bit HotSpot).

> [!TIP] Graal
> Graal is a JIT compiler written in Java that can replace C2. It was shipped experimentally in some JDK releases (enabled with `-XX:+UseJVMCICompiler`) and is the default in GraalVM distributions. GraalVM's `native-image` uses it ahead of time instead, trading peak adaptivity for instant startup.

## Invocation counters and hot methods {#c2-hot-methods}

A **hot method** is one the JVM has observed running often enough that compiling it is likely to pay back the compile cost. HotSpot decides this with two counters kept for every method.

The **invocation counter** is incremented every time the method is called. The **back-edge counter** is incremented every time a loop in the method jumps backwards to its start — a *back edge* in the control-flow graph. The second counter matters because a method can be hot without being called often: `main` is called once, but if it contains a loop that runs a billion times, it is extremely hot.

### Thresholds

With tiered compilation, a method is queued for tier 3 when its counters pass thresholds roughly like these (HotSpot defaults on 64-bit; they can change between releases, and you can list current values with `java -XX:+PrintFlagsFinal -version | grep Tier`):

| Transition | Flag | Default |
|---|---|---|
| 0 → 3, calls | `Tier3InvocationThreshold` | 200 |
| 0 → 3, calls + loops | `Tier3CompileThreshold` | 2,000 |
| 0 → 3 loop (OSR) | `Tier3BackEdgeThreshold` | 60,000 |
| 3 → 4, calls | `Tier4InvocationThreshold` | 5,000 |
| 3 → 4, calls + loops | `Tier4CompileThreshold` | 15,000 |
| 3 → 4 loop (OSR) | `Tier4BackEdgeThreshold` | 40,000 |

The real predicate combines the counters (for example "invocations over the invocation threshold, *or* invocations over a minimum and invocations plus back edges over the compile threshold"), and the thresholds are **scaled dynamically** by the length of the compile queues: when compilers are busy, the effective thresholds rise so the queue does not grow without bound. So you should never reason about "exactly the 200th call compiles". You can reason about "a method called thousands of times will be compiled within a fraction of a second". The older flag `-XX:CompileThreshold` (10,000 by default) applies only when tiered compilation is turned off.

Compilation itself is **asynchronous**. When a counter trips, the method is put on a queue and the thread keeps running it in the interpreter (or at its current tier). A background compiler thread compiles it; the next call after installation uses the new code.

Counters also **decay**: HotSpot periodically halves invocation counts for methods that are not being compiled, so a method that was busy during startup and then went quiet does not stay "almost hot" forever.

### Watching it happen

`-XX:+PrintCompilation` prints a line each time a method is compiled or its compiled code is discarded. This program calls a tiny method from a loop:

```java title="HotLoop.java"
public class HotLoop {
    static int square(int x) { return x * x; }

    static long sumSquares(int n) {
        long sum = 0;
        for (int i = 0; i < n; i++) {
            sum += square(i);
        }
        return sum;
    }

    public static void main(String[] args) {
        long total = 0;
        for (int round = 0; round < 20_000; round++) {
            total += sumSquares(1_000);
        }
        System.out.println("total = " + total);
    }
}
```

```output
total = 6656670000000
```

Running `java -XX:+PrintCompilation HotLoop | grep HotLoop` on OpenJDK 26 printed the following (timings and compile IDs differ on every run and machine; older JDKs print the `made not entrant` lines without a reason):

```output
13    8       3       HotLoop::square (4 bytes)
13    9       4       HotLoop::square (4 bytes)
13    8       3       HotLoop::square (4 bytes)   made not entrant: not used
14   10 %     3       HotLoop::sumSquares @ 4 (25 bytes)
14   11       3       HotLoop::sumSquares (25 bytes)
14   12 %     4       HotLoop::sumSquares @ 4 (25 bytes)
16   10 %     3       HotLoop::sumSquares @ 4 (25 bytes)   made not entrant: OSR invalidation of lower level
16   13       4       HotLoop::sumSquares (25 bytes)
16   11       3       HotLoop::sumSquares (25 bytes)   made not entrant: not used
```

Read the columns as: milliseconds since start, compile ID, attribute flags (`%` means an OSR compile, `n` a native wrapper, `s` synchronized, `!` has exception handlers), tier, method, and size in bytecode bytes. The story is visible: `square` reached tier 3 and, within the same millisecond, tier 4; the tier-3 version was then discarded ("made not entrant") because nothing needed it any more. `sumSquares` was compiled while one of its loops was running — the `%` lines, explained next — and then normally at tiers 3 and 4. The whole program finished in a few dozen milliseconds, and almost all of its work ran in C2 code.

## On-Stack Replacement {#c2-osr}

**On-Stack Replacement (OSR)** is the technique of switching a method that is *currently executing* from its interpreted (or less-optimised) frame to newly compiled code, in the middle of a loop, without waiting for the method to return.

### The problem it solves

Normal compilation replaces a method's code for *future* calls. Consider:

```java title="LongMain.java"
public class LongMain {
    public static void main(String[] args) {
        long sum = 0;
        for (long i = 0; i < 3_000_000_000L; i++) {
            sum += i % 7;
        }
        System.out.println(sum);
    }
}
```

`main` is called once. Even after the JVM compiles it, nobody will call it again, so the compiled version would never run, and this loop would spend its whole life in the interpreter. The back-edge counter detects the hot loop; OSR makes the compiled code usable *now*.

### How it works

When the back-edge counter passes its threshold, HotSpot queues an **OSR compilation** for the method, with a specific entry point: the bytecode index of the loop header. In `PrintCompilation` this appears as `HotLoop::sumSquares @ 4` — "OSR-compiled, entering at bytecode index 4". The OSR version has a special prologue that, instead of setting up a fresh frame from arguments, takes the interpreter's current state — local variables, the values of `i` and `sum`, any locks held — and copies it into the layout the compiled code expects. The next time the interpreted loop takes its back edge, it checks for installed OSR code, migrates its state into it, and continues the loop at native speed. The method is now running compiled code without ever having returned.

OSR can also go from tier 3 to tier 4: in the output above, compile 10 was a tier-3 OSR version and compile 12 a tier-4 OSR version of the same loop; once the tier-4 one existed the tier-3 one was invalidated ("OSR invalidation of lower level").

### Its limits

OSR code is a compromise. Because it must accept the interpreter's state at an arbitrary point in the middle of a loop, the compiler has less freedom to restructure that loop than when it compiles the method from its normal entry, so OSR code can be somewhat slower than a normal compile of the same method. In practice this mostly matters for **benchmarks written as one big loop in `main`**: the measured loop runs in OSR code, which may not reflect how the same code performs when called normally in an application. Benchmark harnesses such as JMH call the benchmark method repeatedly precisely to avoid relying on OSR (see [[c2-jmh-warmup]]).

## Inlining and speculative optimisation {#c2-inlining}

**Inlining** is replacing a method call with the body of the called method, at the call site. It is the single most important optimisation the JIT performs, not because calls are expensive in themselves but because it lets every other optimisation see across method boundaries.

### Why it matters so much

A call costs a few instructions: pass arguments, jump, set up a frame, return. That alone is cheap. The real cost is that a call is an optimisation wall: the compiler, looking at the caller, does not know what the callee does with its arguments, so it cannot simplify. After inlining, `sum += square(i)` becomes `sum += i * i` inside the loop, and now C2 can keep `i` and `sum` in registers, unroll the loop, and possibly vectorise it. Escape analysis also depends on inlining: an object allocated in the caller and passed to a callee can only be proven not to escape if the callee's body is visible.

### How HotSpot decides

The main limits are **bytecode size** and **call frequency**. By default C2 inlines any method of up to 35 bytes of bytecode (`-XX:MaxInlineSize`), and methods up to 325 bytes (`-XX:FreqInlineSize`, platform-dependent) if the call site is hot. It inlines through nested calls up to a depth limit (`MaxInlineLevel`, 15 in current JDKs). It refuses if the callee is already huge when compiled (`InlineSmallCode`), and it never inlines through some constructs, such as a recursive call beyond a small depth. These are heuristics, not guarantees, and the flags differ between releases; the useful conclusion is that **small methods are free**. Splitting a long method into small, well-named helpers does not cost performance in hot code — the JIT puts them back together.

`-XX:+UnlockDiagnosticVMOptions -XX:+PrintInlining` shows decisions such as `inline (hot)`, `too big` or `callee is too large`.

### Virtual calls and speculation

Most Java calls are **virtual**: `shape.area()` could reach `Square.area`, `Circle.area`, or a class that has not been loaded yet. A static compiler must emit a dynamic dispatch (look up the method through the object's class) and cannot inline. HotSpot uses two kinds of knowledge to do better.

The first is **Class Hierarchy Analysis (CHA)**. If only one loaded class implements `Shape.area()`, the call has only one possible target *right now*, so C2 can inline it directly. The JVM records a **dependency**: "this compiled code assumes `Shape` has one implementor". If a class that breaks the assumption is later loaded, the code is invalidated.

The second is the **type profile** gathered at tier 0 and 3. For each virtual call site, the profile records which receiver classes appeared. The site is then classified:

| Profile | Name | What C2 does |
|---|---|---|
| One class seen | **Monomorphic** | Guard "is it a `Square`?", inline `Square.area`; otherwise trap |
| Two classes seen | **Bimorphic** | Two guards, two inlined bodies |
| Three or more | **Megamorphic** | Normal virtual dispatch through the vtable or itable; no inlining |

For a monomorphic site, the generated code is roughly:

```text
if (shape.getClass() != Square.class) uncommon_trap();  // cheap pointer compare
sum += shape.side * shape.side;                          // inlined body
```

This is **speculative optimisation**: the compiler optimises for what it has observed and inserts a cheap **guard** that checks the speculation still holds. The failing branch is not compiled as real code at all — it is an **uncommon trap**, a call into the runtime that will deoptimize. Because the fast path contains no call and no fallback logic, the compiler is free to optimise it as if `Square` were the only possibility.

The same idea applies to branches. If the profile says an `if` has never been taken, C2 may compile only the other side and put an uncommon trap where the never-taken branch was. Null checks are treated similarly: C2 often omits explicit checks and relies on the hardware trapping on a null memory access, falling back if that ever happens.

> [!IMPORTANT] Why megamorphic sites hurt
> A call site that sees many receiver types in a hot loop cannot be inlined, so every iteration pays the dispatch and, more importantly, none of the loop-level optimisations that inlining would have unlocked. Code that funnels many types through one hot call site (a generic visitor, a stream pipeline used with many lambda shapes) can be measurably slower than the same logic with fewer types at the hot site.

## Deoptimization {#c2-deoptimization}

**Deoptimization** is the JVM throwing away compiled code — or abandoning a frame that is currently running it — and continuing execution in the interpreter, because an assumption the compiled code relied on is no longer true. It is what makes speculative optimisation safe: the JIT can bet on what it has seen because it can always undo the bet.

### What triggers it

The common causes are:

- **An uncommon trap fires.** A type guard fails (a `Circle` reaches a site compiled for `Square` only), a branch that "never happened" happens, a null appears where none had been seen, or an arithmetic or array check that was optimised away is needed.
- **A class-hierarchy dependency breaks.** A newly loaded class adds a second implementation of a method that CHA had treated as having one.
- **Other invalidations.** A class is redefined by a debugger or Java agent; a lower-tier version is retired because a higher one exists ("made not entrant: not used" in the output above — this is normal housekeeping, not a problem).

### What happens

Deoptimization has two parts. First, the compiled method is marked **not entrant**: new calls no longer enter it and go to the interpreter (or another version) instead. Later, once no thread is running it, it becomes a **zombie** and its code-cache space is reclaimed (newer JDKs describe this lifecycle slightly differently, but the idea is the same).

Second, any frame *currently executing* the invalid code must be converted. Compiled frames look nothing like interpreter frames: values live in registers, inlined methods have no frames of their own, objects removed by escape analysis do not exist in the heap. So C2 stores **debug information** at every point where deoptimization might happen, describing how to rebuild the interpreter's view: for each (possibly inlined) method, the bytecode index and where each local variable's value is. The runtime uses it to construct one interpreter frame per inlined method, re-create any scalar-replaced objects on the heap, and resume interpreting at the exact bytecode where the trap happened. Execution continues with the same values; the program cannot observe the switch except through timing.

After a trap, the profile is updated (now it includes `Circle`), counters rise again, and the method is typically recompiled — this time as a bimorphic site. HotSpot also counts traps per method and per reason; if the same speculation keeps failing it stops making that speculation, so a method does not bounce between compiled and interpreted forever.

### Seeing a deoptimization

This program makes a call site monomorphic, lets C2 compile it, then introduces a second class:

```java title="Deopt.java"
public class Deopt {
    interface Shape { double area(); }
    record Square(double side) implements Shape {
        public double area() { return side * side; }
    }
    record Circle(double r) implements Shape {
        public double area() { return Math.PI * r * r; }
    }

    static double total(Shape[] shapes) {
        double sum = 0;
        for (Shape s : shapes) sum += s.area();
        return sum;
    }

    public static void main(String[] args) {
        Shape[] squares = new Shape[1_000];
        for (int i = 0; i < squares.length; i++) squares[i] = new Square(1);
        double t = 0;
        for (int i = 0; i < 20_000; i++) t += total(squares);
        System.out.println("phase 1 done: " + t);

        Shape[] mixed = new Shape[1_000];
        for (int i = 0; i < mixed.length; i++) {
            mixed[i] = (i % 2 == 0) ? new Square(1) : new Circle(1);
        }
        t = 0;
        for (int i = 0; i < 20_000; i++) t += total(mixed);
        System.out.printf("phase 2 done: %.1f%n", t);
    }
}
```

```output
phase 1 done: 2.0E7
phase 2 done: 41415926.5
```

With `-XX:+PrintCompilation | grep "Deopt::total"` on OpenJDK 26, the relevant lines were (exact IDs and times vary):

```output
15   17       3       Deopt::total (42 bytes)
17   19       4       Deopt::total (42 bytes)
39   19       4       Deopt::total (42 bytes)   made not entrant: uncommon trap
39   18 %     4       Deopt::total @ 11 (42 bytes)   made not entrant: uncommon trap
39   51       4       Deopt::total (42 bytes)
```

Compile 19, the C2 version built while only `Square` existed, died on its first `Circle` with an uncommon trap. The JVM fell back to the interpreter, re-profiled, and C2 produced compile 51, which handles both types. Both phases print correct results; only timing reveals the switch.

### Why it matters in production

A single deoptimization is cheap — microseconds. Problems come from patterns: a **deoptimization storm** after a feature flag flips and sends a new type through hot code, causing a brief latency spike while many methods recompile; or code that alternates between shapes so the JIT eventually gives up optimising it. JDK Flight Recorder records `jdk.Deoptimization` events with the method, reason and bytecode location (see [[c2-jfr-jmc]]), which is the right tool when you suspect this.

## How it all fits together

Putting the pieces in order for a single request handler in a new service:

| Time after start | What runs the handler | What the JVM is doing |
|---|---|---|
| First requests | Interpreter (tier 0) | Counting calls and loop iterations |
| After a few hundred calls | C1 code with profiling (tier 3) | Recording receiver types and branch frequencies |
| After thousands of calls | C2 code (tier 4) | Inlined, speculated, vectorised code from the profile |
| Traffic pattern changes | Interpreter briefly, then C2 again | Uncommon trap, deoptimize, re-profile, recompile |

Compilation runs on dedicated compiler threads (count set by `-XX:CICompilerCount`, chosen from the CPU count by default), so it consumes CPU alongside your application during warm-up. This is visible in production as high CPU in the first minute after a deploy even at low traffic.

## In real systems

**Warm-up after deploys.** A new instance is slower until its hot paths reach tier 4; p99 latency for the first requests can be many times the steady state. Common responses: send synthetic warm-up traffic before adding the instance to the load balancer, ramp traffic gradually, and keep enough capacity that cold instances are not overwhelmed. Kubernetes readiness probes are often tied to a warm-up step for this reason.

**Startup-sensitive deployments.** For serverless functions and command-line tools, the JIT may never reach steady state. Options include GraalVM native image (ahead-of-time compilation: fast startup, no JIT adaptivity), Class Data Sharing to speed class loading, and newer OpenJDK work under Project Leyden (JDK 24 added an ahead-of-time class loading and linking cache; later releases extend it to method profiles). Check the specific JDK release notes before relying on these.

**Diagnosing.** `-XX:+PrintCompilation` or JFR's `jdk.Compilation` events show what compiled and when; `jdk.CodeCacheFull` and `jdk.Deoptimization` show trouble. JITWatch visualises HotSpot's `-XX:+LogCompilation` output, including inlining decisions per call site.

**Benchmarking.** Measure only after warm-up, run the code the way the application calls it, and prevent the JIT from deleting work whose result you do not use (dead-code elimination). JMH handles all three; hand-written `System.nanoTime()` loops usually do not.

## Trade-offs and alternatives

| Approach | Startup | Peak throughput | Memory | Adapts to runtime behaviour |
|---|---|---|---|---|
| Interpreter only (`-Xint`) | Instant | Very low | Lowest | No |
| Tiered JIT (default) | Slow warm-up | Highest | Code cache plus compiler memory | Yes |
| AOT (GraalVM native image) | Fastest | Good, often below JIT peak | Small | Only via a recorded profile |

The JIT's strengths are that it optimises for the program's actual behaviour and that the deployment artefact stays portable bytecode. Its costs are warm-up time, compile-thread CPU, code-cache memory, and performance that is harder to predict: a code change, a different input mix, or a newly loaded class can move a method onto a different compiled path. For long-running servers those costs amortise to almost nothing; for short-lived processes they can dominate.

## Common mistakes

**Benchmarking without warm-up.** Timing the first 1,000 calls measures the interpreter and compile overhead, not steady-state code. Fix: use JMH with warm-up iterations, or at minimum discard early measurements.

**Writing benchmarks as one loop in `main`.** The loop runs in OSR code and may be optimised differently, and if the result is unused, C2 may eliminate the work entirely and report impossible speed. Fix: call the measured method repeatedly and consume its result (JMH's `Blackhole`).

**Avoiding small methods "for performance".** Hot small methods are inlined; manual inlining only makes code harder to read. Optimise for clarity unless a profiler shows a specific problem.

**Believing Java is interpreted.** Only cold code is. Hot code runs as optimised native code that can match or beat equivalent statically compiled code in some cases, because it uses runtime information.

**Ignoring the code cache.** Large applications with many generated classes (proxies, lambdas, scripting engines) can fill it. Watch for `CodeCache is full` in logs and size it accordingly.

**Treating "made not entrant" as an error.** Most such lines are routine — a tier-3 version retired after tier 4 arrived. Only frequent `uncommon trap` deoptimizations of the same hot methods deserve attention.

## Interview perspective

**"How does the JVM make Java fast if it runs bytecode?"** Describe the pipeline: interpret first and profile, compile warm code with C1 at tier 3 (which keeps profiling), compile hot code with C2 at tier 4 using that profile. Mention that compilation happens on background threads, triggered by invocation and back-edge counters.

**"What is deoptimization and why does it exist?"** C2 speculates — inlining a virtual call for the single type seen, dropping never-taken branches — and protects each speculation with a guard. When a guard fails, the compiled code is invalidated and the running frame is rebuilt as interpreter frames using debug information, then the method is re-profiled and recompiled. A strong answer adds that without deoptimization the JIT could only make provably safe optimisations, which would lose most of its advantage.

**"Why is inlining so important?"** Not because calls are slow, but because it exposes the callee's body to the caller's optimisations: register allocation across the boundary, escape analysis, loop optimisations. Follow-up: megamorphic call sites cannot be inlined.

**"What is OSR?"** Switching a running method to compiled code at a loop back edge, needed for long loops in methods called rarely. Follow-up: why it matters for microbenchmarks.

**"Your service is slow for the first minute after deploy. Why, and what would you do?"** JIT warm-up (plus class loading and cache warming). Use warm-up traffic before readiness, gradual traffic ramp, or for startup-critical cases consider AOT or CDS.

## Practice

1. Run `HotLoop` with `-Xint` and without it, timing each with `time`. Then run with `-XX:+PrintCompilation` and identify the tier-4 compile of `sumSquares`.
2. Change `square` to a method of 500 bytes of bytecode (for example a long chain of arithmetic) and run with `-XX:+UnlockDiagnosticVMOptions -XX:+PrintInlining`. Find the line that says why it was or was not inlined.
3. Extend `Deopt` with a third and fourth `Shape` implementation in phase 2. Predict what C2 can do at the `s.area()` call site now, and check the compile log.
4. Explain in two sentences why the tier-3 level both speeds up and slows down a method compared with alternatives.

```quiz
Q: A method is called only once but contains a loop that runs 10 billion iterations. How does HotSpot get it into compiled code?
- [ ] It cannot; the method stays interpreted because it is called only once
- [ ] It compiles the method on its first call because the loop is large
- [x] The back-edge counter triggers an OSR compilation, and the running frame transfers into compiled code at a loop back edge
- [ ] It restarts the method from the beginning using the compiled version
> The invocation counter stays at 1, but each loop iteration increments the back-edge counter. That triggers On-Stack Replacement: the loop is compiled with an entry at its header and the interpreter's live state is migrated in. Restarting the method would repeat side effects, so the JVM never does that.
```

```quiz
Q: C2 compiled a hot call site that had only ever seen `Square`, inlining `Square.area()`. A `Circle` now arrives. What happens?
- [ ] The program throws `ClassCastException`
- [ ] The inlined `Square.area()` runs on the `Circle`, giving a wrong answer until recompilation
- [x] The type guard fails, an uncommon trap deoptimizes to the interpreter, and the method is later recompiled with the new profile
- [ ] The JVM waits for the next garbage collection to recompile the method
> Speculative code is always protected by a guard. When it fails, the runtime rebuilds interpreter frames from the compiled code's debug information and continues correctly. Wrong results are never allowed; only performance changes.
```

```quiz
Q: Which call site is least likely to be inlined by C2?
- [ ] A static call to a 20-byte method inside a hot loop
- [ ] An interface call where the profile has seen exactly one receiver class
- [x] An interface call in a hot loop where the profile has seen five different receiver classes
- [ ] A call to a private helper method
> Five receiver types make the site megamorphic, so C2 uses ordinary virtual dispatch and inlines nothing. Small static or private methods have a single known target, and a monomorphic interface call can be inlined behind a type guard.
```

## Quick revision {#quick-revision}

- JIT: compile bytecode to native code at runtime, only for hot code, using runtime profile.
- Interpreter (tier 0): HotSpot template interpreter; instant start, slow, gathers counters and profile; also the fallback for deoptimization.
- Tiered compilation (default since JDK 8): usual path 0 → 3 (C1 with profiling) → 4 (C2). Level 1 for trivial methods, level 2 when C2 is backlogged.
- C1: fast compile, light optimisation. C2: slow compile, profile-guided inlining, escape analysis, loop opts, vectorisation.
- Hot detection: invocation counter + back-edge counter; thresholds (Tier3/Tier4 flags) scale with queue length; compiles are asynchronous on compiler threads.
- OSR: compile a loop with an entry at its header and migrate the running interpreter frame in; `%` in PrintCompilation.
- Inlining: the key optimisation because it unlocks the others; small methods (≤35 bytes always, larger if hot) inline. Mono/bimorphic sites inline behind type guards; megamorphic do not.
- Speculation: optimise for observed types and branches; guard failures hit an uncommon trap.
- Deoptimization: mark code not entrant, rebuild interpreter frames from debug info, re-profile, recompile. Also triggered by broken CHA dependencies.
- Code cache full → compiler disabled → newly hot code stays interpreted.
- Benchmarks: warm up, avoid single-loop OSR measurement, consume results (JMH).

## Key takeaways {#key-takeaways}

- HotSpot interprets first, then compiles code proportionally to how hot it is, so performance improves as the program warms up.
- C1 gets warm code off the interpreter quickly while collecting a profile; C2 uses that profile to produce the fastest code.
- Inlining is the foundation of JIT performance; keep hot call sites monomorphic when it matters and do not fear small methods.
- Speculative optimisation plus deoptimization lets the JVM optimise for what actually happens while staying correct when behaviour changes.
- OSR exists for long-running loops and is a common trap in hand-written benchmarks.
- Warm-up, code-cache size and compile CPU are real operational concerns for services; AOT approaches trade peak adaptivity for startup.
