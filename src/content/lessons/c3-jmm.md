---
summary: The Java Memory Model is the part of the Java Language Specification that says which values a read may see when threads share memory. You will learn the happens-before rules that make writes visible, why compilers and CPUs reorder memory operations, the strong guarantee you get for data-race-free programs, how final fields and double-checked locking work, and what the model still promises when a program does have races.
difficulty: advanced
minutes: 65
objectives:
  - Explain what the Java Memory Model specifies and why hardware and compilers make it necessary
  - Apply the happens-before rules to decide whether a read is guaranteed to see a write
  - Explain how compiler and CPU reordering produce outcomes such as r1 == r2 == 0
  - State the data-race-free guarantee and use it to reason about programs as simple interleavings
  - Implement lazy initialisation correctly with volatile double-checked locking or the holder idiom
  - Describe final-field semantics and the causality rules that forbid out-of-thin-air values
---

## Introduction

In a single-threaded program, a read of a variable returns the last value written to it. You never think about this; it is how programs work. With two threads sharing memory, the question "which write is the *last* one?" stops having an obvious answer. Thread A writes `x = 1` at roughly the same time thread B reads `x`. Does B see 1, or the old value? If A wrote `data` and then `ready`, can B see the new `ready` with the old `data`?

The **Java Memory Model (JMM)** is the set of rules that answers those questions. It is Chapter 17 of the Java Language Specification (JLS), rewritten for Java 5 by JSR-133 and essentially unchanged since. It does not describe caches or registers. It describes, for every read in a multithreaded program, **which writes that read is allowed to see**. Every JVM on every CPU must keep those rules, and is free to optimise in any way that does not break them.

Why should an application engineer care about a specification chapter? Because the JMM is the reason `synchronized`, `volatile`, `AtomicInteger`, `ConcurrentHashMap` and `ExecutorService` work, and the reason code without them breaks in ways that look impossible: loops that never see a flag change, objects seen with default field values, singletons constructed twice. With the JMM's central idea — **happens-before** — you can look at a piece of concurrent code and *prove* whether a read sees a write, rather than hoping.

This lesson builds the model in order: the problem ([[c3-reordering|reordering]]), the rules ([[c3-happens-before|happens-before]]), the payoff ([[c3-sequential-consistency|sequential consistency for data-race-free programs]]), two special cases every engineer meets ([[c3-final-field-semantics|final fields]] and [[c3-double-checked-locking|double-checked locking]]), and what the model still promises for racy code ([[c3-causality|causality]]).

## Before you start

- **Race conditions and the three properties** — atomicity, visibility and ordering. See [[c3-race-conditions]] and [[c3-atomicity-visibility-ordering]].
- **Threads** — `start()`, `join()`. See [[c3-thread-lifecycle]].
- **`synchronized` blocks** — mutual exclusion on a monitor. See [[c3-synchronized]].
- **The JIT compiler** helps but is optional: knowing that hot bytecode is compiled to optimised machine code is enough. See [[c2-jit]].

## The intuition

Picture each thread writing in its own notebook, with a shared filing cabinet in the middle. A thread may copy entries from the cabinet into its notebook and work there; it may file its notebook entries back to the cabinet later, and not necessarily in the order it wrote them. Another thread reading the cabinet might therefore see some of the first thread's updates but not others.

Synchronisation actions are the moments when a thread is *required* to file everything it has written (a **release**: unlocking a monitor, writing a `volatile`), or *required* to refresh its notebook from the cabinet (an **acquire**: locking a monitor, reading a `volatile`). If thread A releases and thread B later acquires *the same lock or variable*, B is guaranteed to see everything A wrote before its release.

The analogy is useful but not literal, and the JMM deliberately avoids it. Real hardware has coherent caches, and much reordering comes from the compiler, not from memory. The specification speaks only of which writes a read may see, which is why the rules below are written in terms of *actions* and *orders*, not caches.

## Compiler & CPU Reordering {#c3-reordering}

**Reordering** means that memory operations become visible to other threads in an order different from the order in the source code. It is not a bug in the compiler or CPU; it is a deliberate optimisation that is invisible to a single thread and visible only to another thread watching shared memory without synchronisation.

The rule that permits it is **as-if-serial** semantics: a thread's code must produce the same result *for that thread* as if it ran in program order. Two statements that touch different variables, such as `a = 1; b = 2;`, can run in either order without that thread noticing, so either order is allowed.

### Who reorders

**The compiler.** `javac` does little, but the JIT does a lot. It may hoist a read out of a loop (read once, reuse the register), eliminate redundant reads, sink or combine writes, and schedule loads early to hide memory latency. Hoisting is why this loop can spin forever:

```java title="Hoist.java"
static boolean stop;                   // plain field
// worker thread:
while (!stop) { }                      // JIT may compile to: if (!stop) while (true) { }
```

On OpenJDK 26, a program with exactly this loop and a main thread that set `stop = true` after 100 ms never terminated. Nothing in the loop writes `stop`, so for one thread, reading it once is equivalent to reading it every time.

**The CPU.** Processors execute out of order and buffer stores. A core writes into its **store buffer** and carries on; the write reaches the shared cache later. Meanwhile, that core's later *loads* from other addresses can complete first. x86 permits exactly this one reordering (a later load passing an earlier store, called store-load reordering). ARM and POWER also permit load-load, store-store and load-store reordering, which is why racy code that "works" on an x86 server can fail on an ARM laptop or Graviton instance.

### The store-buffering example

Two threads, two shared variables, both initially 0:

| Thread 1 | Thread 2 |
|---|---|
| `x = 1;` | `y = 1;` |
| `r1 = y;` | `r2 = x;` |

Under any interleaving of these four statements, at least one write runs before the other thread's read, so at least one of `r1`, `r2` must be 1. Yet the outcome `r1 == 0 && r2 == 0` is **allowed** by the JMM and observed on real x86 and ARM hardware. Each core puts its store in its store buffer, then reads the other variable from cache, where the other core's store has not yet arrived:

```mermaid title="Store buffering produces r1 == r2 == 0"
sequenceDiagram
    participant T1 as Thread 1 core
    participant M as Shared cache
    participant T2 as Thread 2 core
    T1->>T1: x = 1 (into store buffer)
    T2->>T2: y = 1 (into store buffer)
    T1->>M: read y
    M-->>T1: 0
    T2->>M: read x
    M-->>T2: 0
    T1->>M: drain x = 1
    T2->>M: drain y = 1
```

Seeing this outcome needs both threads to execute within nanoseconds of each other many times, so a simple loop with barriers rarely shows it (a test of 200,000 such trials on one machine saw it zero times — the coordination overhead kept the threads apart). The [[c3-jcstress]] harness exists to provoke exactly these cases, and on x86 it reports `0, 0` routinely for this test. If `x` and `y` are `volatile`, `0, 0` becomes forbidden.

### What reordering is not allowed to do

Reordering is constrained by synchronisation. A plain write before a `volatile` write or a monitor exit cannot be moved after it; a plain read after a `volatile` read or a monitor enter cannot be moved before it. Those constraints are the happens-before rules, seen from the compiler's side. The JVM enforces them by limiting its own optimisations and by emitting **memory barriers** (fence instructions) where the CPU would otherwise reorder: on x86 a volatile store is typically followed by a locked instruction or `mfence`; on ARM64 volatile accesses use `stlr`/`ldar` (store-release and load-acquire). You never write those instructions; you choose the Java construct and the JVM emits what the CPU needs.

## Happens-Before Rules {#c3-happens-before}

**Happens-before** is a relation between two actions in a program (reads, writes, locks, unlocks, thread starts). If action A *happens-before* action B, then A's effects are guaranteed to be visible to B, and A is ordered before B as far as B is concerned. If there is no happens-before path between a write and a read of the same variable, the read has no guarantee of seeing that write.

Note what happens-before does *not* mean. It is not about wall-clock time: a write can happen earlier in real time than a read and still not be visible to it, if no happens-before edge connects them. And it does not force the JVM to execute A first; it only forbids any execution in which B fails to see A's effects.

### The rules

The JLS (§17.4.5) defines happens-before as the transitive closure of these edges:

| Rule | Edge |
|---|---|
| Program order | Each action in a thread happens-before every later action in that same thread |
| Monitor lock | An unlock of monitor `m` happens-before every subsequent lock of `m` |
| `volatile` | A write to volatile field `v` happens-before every subsequent read of `v` |
| Thread start | A call to `t.start()` happens-before every action in thread `t` |
| Thread termination | Every action in `t` happens-before another thread detects that `t` ended (`t.join()` returns, or `t.isAlive()` returns false) |
| Interruption | `t.interrupt()` happens-before `t` detects the interrupt (via `InterruptedException`, `isInterrupted` or `interrupted`) |
| Default values | Writing the default value (0, `false`, `null`) of every field happens-before the first action of every thread |
| Transitivity | If A hb B and B hb C, then A hb C |

"Subsequent" for locks and volatiles means later in the **synchronisation order**, the single total order the JMM imposes on all synchronisation actions in an execution. In practice: if the reader's volatile read returns the value the writer's volatile write stored, the write came before the read in that order.

On top of these language rules, library classes document their own edges. The `java.util.concurrent` package specifies, among others: putting an object into a concurrent collection happens-before an access that retrieves it; submitting a `Runnable` to an `Executor` happens-before it runs; a `Future`'s computation happens-before `get()` returns; releasing a `Semaphore` permit or counting down a `CountDownLatch` happens-before a successful acquire or a return from `await()`.

### Using transitivity: the publication pattern

The most useful consequence is that a single volatile or lock edge carries *all* the earlier plain writes with it:

```java title="Publication.java"
int data;                    // plain
volatile boolean ready;

// Writer                          // Reader
data = 42;          // (1)         if (ready) {          // (3)
ready = true;       // (2)             use(data);        // (4)
                                   }
```

Program order gives (1) hb (2). If (3) reads `true`, it read the value written by (2), so the volatile rule gives (2) hb (3). Program order gives (3) hb (4). By transitivity, (1) hb (4): the reader is **guaranteed** to see `data == 42`. Remove `volatile` and the middle edge disappears; the reader may then see `ready == true` and `data == 0`.

The same reasoning explains why `start()` and `join()` are enough to share data with a thread without any other synchronisation:

```java title="StartJoin.java"
public class StartJoin {
    static int[] data;           // plain, non-volatile fields
    static int sum;

    public static void main(String[] args) throws InterruptedException {
        data = new int[] {3, 4, 5};              // written before start()
        Thread t = new Thread(() -> {
            int s = 0;
            for (int v : data) s += v;           // start() happens-before this read
            sum = s;
        });
        t.start();
        t.join();                                // everything t did happens-before join returns
        System.out.println("sum = " + sum);
    }
}
```

```output
sum = 12
```

`main` writes `data`, then calls `start()`: program order plus the start rule mean the new thread sees the array. The thread writes `sum`, then terminates; the termination rule means `main` sees `sum` once `join()` returns. No `volatile` is needed — the edges come from the thread lifecycle.

### The edges must use the same lock or variable

The monitor and volatile rules connect only actions on the **same** monitor or the **same** variable. A thread that unlocks `lockA` gives nothing to a thread that locks `lockB`. A volatile write to `flag1` gives nothing to a reader of `flag2`. This is the precise reason the rule from [[c3-critical-section]] holds: readers must take the *same* lock as writers, or they are not on any happens-before path from the writes.

> [!MISTAKE] "volatile flushes everything to main memory"
> That folk explanation suggests any later read anywhere sees the data. It does not. The guarantee is an edge from a write of `v` to a read of `v` that sees it. A reader that never reads `v` — or reads it before the write — gets nothing.

## Sequential Consistency for Data-Race-Free Programs {#c3-sequential-consistency}

**Sequential consistency** is the memory model most people assume without knowing it has a name: every execution behaves as if the actions of all threads were interleaved into one sequence, each thread's actions in program order, and every read sees the most recent write in that sequence. Under sequential consistency, the store-buffering outcome `r1 == r2 == 0` is impossible.

No modern CPU or optimising compiler gives sequential consistency for all code; it would forbid too many optimisations. The JMM instead makes a bargain known as the **data-race-free guarantee** (or "DRF-SC"):

> If a program is **correctly synchronised** — that is, no sequentially consistent execution of it contains a data race — then every execution of it is sequentially consistent.

A **data race**, in JMM terms, is a pair of accesses to the same variable from different threads, at least one of them a write, not ordered by happens-before. (Accesses to `volatile` variables never form data races; they are synchronisation actions.)

### Why this is the most useful rule in the chapter

The guarantee means you do not have to think about reordering, store buffers or JIT tricks at all, provided you eliminate data races. For a race-free program, you may reason with the simple interleaving model: imagine the threads' statements shuffled together in every possible order consistent with each thread's own order, and check that every such order is correct. All the strange outcomes from [[c3-reordering]] exist only in programs with data races.

Notice the check is made on sequentially consistent executions. You do not need to consider weird reordered executions to decide whether a program is race-free; you look at simple interleavings, and if none of them has two conflicting accesses unordered by happens-before, you are done.

### Race-free is not the same as correct

DRF-SC removes memory-model surprises; it does not remove logic bugs. A program where every access is inside `synchronized` but the check-then-act spans two separate synchronized blocks has no data race and is sequentially consistent — and it can still double-book a seat, because one valid interleaving does. Data-race freedom makes interleaving reasoning *valid*; you still have to *do* the reasoning. See [[c3-check-then-act]].

## Final-Field Semantics {#c3-final-field-semantics}

**Final-field semantics** are a special JMM guarantee (JLS §17.5) for fields declared `final`: once an object's constructor finishes, any thread that sees a reference to the object sees its final fields with their constructed values — **even if the reference was passed to it through a data race**. No other field kind has this property. It is what makes immutable objects such as `String` safe to share without synchronisation.

### How it works

The JMM describes a **freeze** action at the end of the constructor for each final field. Writes to a final field (and to objects reachable through it, such as the elements of an array it points to) that happen before the freeze are guaranteed visible to any thread that obtains the object's reference after construction, when it reads the field through that reference. In implementation terms, the JVM forbids moving the final-field stores past the store that publishes the reference; on weakly ordered CPUs it emits a store-store barrier at the end of such constructors.

```java title="Point.java"
final class Point {
    private final int x;
    private final int y;
    private final int[] coords;          // final reference to a mutable array

    Point(int x, int y) {
        this.x = x;
        this.y = y;
        this.coords = new int[] {x, y};  // contents written before the freeze: covered
    }
    int x() { return x; }
}

class Shared {
    static Point p;                      // plain field: a data race on publication
}
// Thread 1: Shared.p = new Point(3, 4);
// Thread 2: Point q = Shared.p; if (q != null) System.out.println(q.x());   // prints 3, never 0
```

Thread 2 may see `null` — the reference itself has no visibility guarantee — but if it sees the `Point`, it sees `x == 3`, `y == 4` and `coords` filled with `{3, 4}`. If `x` were not final, the JMM would allow thread 2 to print `0`.

### Limits of the guarantee

- **`this` must not escape.** If the constructor leaks `this` (registers a listener, starts a thread, stores it in a static field), another thread can read the final fields before the freeze and see defaults. The guarantee covers only properly constructed objects.
- **It covers state as of the freeze.** Changes made later to a mutable object reachable through a final field (say, `coords[0] = 9` after construction) have no guarantee; they need their own synchronisation.
- **It does not publish the reference.** Readers may see the reference late or not at all without a happens-before edge. Final fields make the object safe *once seen*; [[c3-safe-publication]] makes sure it is seen.
- **Reflection and deserialisation** can modify final fields; the guarantees then apply only in limited ways. Ordinary code should never rely on this.

Records ([[c1-records]]) have only final fields, which is part of why they make good immutable messages between threads.

## Double-Checked Locking {#c3-double-checked-locking}

**Double-checked locking (DCL)** is a lazy-initialisation pattern that checks a field without locking, takes a lock only if the field is still `null`, and checks again inside the lock before constructing the object. Its goal is to pay for the lock only on the first call. It is famous because the obvious version was broken for years, and it is a good test of whether someone understands happens-before.

### The broken version

```java title="BrokenDcl.java"
class Registry {
    private static Registry instance;              // NOT volatile: broken

    static Registry get() {
        if (instance == null) {                    // 1st check, no lock
            synchronized (Registry.class) {
                if (instance == null) {            // 2nd check, under lock
                    instance = new Registry();
                }
            }
        }
        return instance;                           // may be a half-built object
    }
}
```

The writer thread is fine: it constructs and assigns under the lock. The problem is a reader on the fast path that sees `instance != null` and never enters `synchronized`. It has no happens-before edge to the writer. `instance = new Registry()` is a reference store plus the constructor's field stores, and without an edge, the reader may see the reference store before the field stores and use a `Registry` whose fields are still defaults. Before Java 5, the language had no fix at all.

### The fix: make the field volatile (Java 5 and later)

```java title="Lazy.java"
public class Lazy {
    static final class Config {
        final String url;
        Config() {
            System.out.println("building Config");
            url = "jdbc:postgresql://db/app";
        }
    }

    // Double-checked locking: correct only because the field is volatile (Java 5+).
    private static volatile Config instance;

    static Config get() {
        Config c = instance;                 // one volatile read on the fast path
        if (c == null) {
            synchronized (Lazy.class) {
                c = instance;
                if (c == null) {
                    c = new Config();
                    instance = c;            // volatile write publishes the built object
                }
            }
        }
        return c;
    }

    // The holder idiom: the JVM's class-initialisation lock does the work.
    private static final class Holder {
        static final Config INSTANCE = new Config();
    }
    static Config holder() { return Holder.INSTANCE; }

    public static void main(String[] args) throws InterruptedException {
        Thread[] ts = new Thread[4];
        for (int i = 0; i < ts.length; i++) {
            ts[i] = new Thread(() -> { get(); holder(); }, "t" + i);
        }
        for (Thread t : ts) t.start();
        for (Thread t : ts) t.join();
        System.out.println("same DCL instance:    " + (get() == get()));
        System.out.println("same holder instance: " + (holder() == holder()));
    }
}
```

```output
building Config
building Config
same DCL instance:    true
same holder instance: true
```

`building Config` appears twice because there are two singletons — one from DCL, one from the holder — each constructed exactly once despite four racing threads.

Why the volatile version is correct: the constructor's writes come before `instance = c` in program order; the volatile write happens-before any volatile read that sees it; so a reader that finds `c != null` sees a fully constructed `Config`. The local variable `c` is a small optimisation: it reads the volatile field once on the fast path instead of twice.

### Usually, prefer the holder idiom

The **initialisation-on-demand holder** idiom is simpler and equally lazy. The JVM initialises the nested class `Holder` only when `holder()` first touches it, and class initialisation runs under a JVM-internal lock with its own happens-before guarantee (JLS §12.4.2). Every caller sees the fully built `INSTANCE`, with no `volatile` and no `synchronized` in your code. It works for static singletons; DCL remains useful for lazily initialising an **instance** field, where a holder class is not possible. An `enum` with a single constant is a third option for singletons.

> [!INTERVIEW] Why DCL needs volatile
> Say it in happens-before terms: the fast-path reader takes no lock, so only a volatile read of `instance` can give it an edge to the writer's construction. Without it, the reader can see the reference before the fields.

## JMM Causality & Data-Race Outcomes {#c3-causality}

The DRF guarantee says nothing about programs that *do* have data races, except that they lose sequential consistency. **Causality** is the part of the JMM that still limits what such programs can do. Its purpose is safety: even buggy, racy Java code must not be able to produce values out of nowhere — in particular, not forge references or read secrets — which matters for a language that runs untrusted code and promises memory safety.

### What racy code may see

For a racy read, the JMM uses **happens-before consistency**: a read may see the last write that happens-before it, or *any* write it is racing with (one not ordered with it by happens-before). That is how `r1 == r2 == 0` is allowed in the store-buffering example: each read is allowed to see the initial value, because the other thread's write is not ordered with it.

Happens-before consistency alone is too weak. It would allow **out-of-thin-air** values:

| Thread 1 | Thread 2 |
|---|---|
| `r1 = x;` | `r2 = y;` |
| `y = r1;` | `x = r2;` |

With `x` and `y` both starting at 0, could the result be `r1 == r2 == 42`? Each read sees a racing write that wrote 42, and each write wrote what its read saw — consistent, but circular: 42 justifies itself. The JMM forbids this. Its **causality requirements** (JLS §17.4.8) demand that every execution can be built up by "committing" actions step by step, where each write's value must be justified by an execution that does not already assume that value. A value cannot be the cause of itself. So racy reads of `int` fields see 0, or some value some thread actually wrote for a reason, never an invented 42; racy reads of references see `null` or a reference to a real object of the right type.

### What causality does still allow

Causality forbids self-justifying values, but it permits results that look strange: seeing writes "early" when a compiler could legally have done the write early in every execution (for example, a write that happens on both branches of an `if`). The formal rules are complex and have known corner cases debated by researchers; working engineers do not apply them by hand. The practical conclusions are:

- Racy Java programs are still **memory-safe** and **type-safe**: no out-of-thin-air values, no torn references, no crashes from races alone. This is a stronger promise than C and C++, where a data race is undefined behaviour.
- Racy programs are not sequentially consistent, and reasoning about them is very hard. Non-volatile `long` and `double` may also tear (JLS §17.7).
- Benign races (the `String.hashCode` cache) rely on these promises, are written by JDK experts, and are verified with tools like jcstress. Application code should be data-race-free.

## How it works internally

The JMM is enforced by the JIT and the CPU together. For each synchronisation construct the JVM restricts compiler optimisations and emits barriers that the target CPU needs:

| Construct | JMM meaning | Typical x86-64 code | Typical ARM64 code |
|---|---|---|---|
| plain read/write | no ordering | `mov` | `ldr` / `str` |
| volatile read | acquire | `mov` (x86 loads are already ordered) | `ldar` |
| volatile write | release, plus store-load fence for sequential consistency of volatiles | `mov` then `lock add` (or `xchg`) | `stlr` |
| monitor enter / exit | acquire / release | `lock cmpxchg` | `ldaxr`/`stlxr` or CAS instructions |

This is why the cost of `volatile` differs by CPU, and why the JIT can sometimes remove barriers it proves redundant. The JVM also guarantees that one thread's writes never "disappear" because of cache coherence; the visibility failures you see in racy code come from compiler optimisations and store buffers, not from caches that never sync.

## In real systems

**Libraries encode the rules for you.** Thread pools, `CompletableFuture`, `ConcurrentHashMap`, `BlockingQueue` and Spring's bean container all document happens-before guarantees. Handing an object to an executor or a queue is a safe publication; you rarely need raw `volatile` in application code.

**Spring singletons** are built and wired on the startup thread and published to request threads through the container's internal synchronisation. Fields set during construction or `@PostConstruct` are visible to request threads; fields changed later by request threads are not safe without synchronisation.

**Configuration hot-reload** typically stores an immutable config object in a `volatile` field or `AtomicReference`, relying on the volatile edge plus final fields.

**Lazy singletons** in modern code use the holder idiom, an enum, or a framework-managed bean, not hand-written DCL.

**Testing** for JMM bugs uses [[c3-jcstress]], which runs tiny concurrent snippets billions of times and tallies outcomes such as `0, 0`.

## Trade-offs and alternatives

The JMM is a compromise between programmer simplicity and performance. A sequentially consistent model for all code would forbid reordering optimisations and make Java markedly slower; a model with no guarantees for racy code (as in C++) would sacrifice safety. Java gives full simplicity for race-free code and memory safety for racy code.

For engineers the trade-off is in choosing constructs. Locks give the most guarantees and the simplest reasoning at the cost of blocking. `volatile` and atomics give release/acquire ordering without blocking, but only for a single variable. Weaker modes through [[c3-varhandle]] (acquire/release, opaque, plain) give more performance with more reasoning burden and belong in library code. Immutable objects with final fields avoid most of the question altogether.

## Common mistakes

**Thinking in wall-clock time.** "The write happened a second earlier, so the read sees it" is false without a happens-before edge. Use the rules, not timing.

**Synchronising writers only.** A reader that takes no lock and reads no volatile has no edge to the writer, whatever the writer does.

**Using different locks or variables.** Edges link the same monitor or the same volatile variable only.

**Writing DCL without `volatile`.** The fast-path reader can see a partially constructed object. Add `volatile` or use the holder idiom.

**Leaking `this` from constructors.** It voids final-field guarantees.

**Assuming DRF means correct.** Race-free programs can still have check-then-act bugs; DRF only makes interleaving reasoning valid.

**Expecting `Thread.sleep` or `System.out.println` to synchronise.** `sleep` has no happens-before semantics. `println` happens to take a lock inside `PrintStream`, which can make a buggy program appear to work; never rely on it.

## Interview perspective

**"What is the Java Memory Model?"** The JLS rules (Chapter 17) that define which writes a read may see in a multithreaded program, built on happens-before. Mention JSR-133 and Java 5.

**"Define happens-before and list the main rules."** If A hb B, B sees A's effects. Program order, monitor unlock→lock, volatile write→read, start, join, interrupt, transitivity. Strong candidates add library edges (executor submit, concurrent collections, futures).

**"Why can `ready` be true while `data` is still 0?"** No happens-before edge between the writer's plain writes and the reader; compiler or CPU reordering may make `ready` visible first. Making `ready` volatile creates the edge.

**"What does the DRF guarantee say?"** Correctly synchronised programs behave sequentially consistently. Follow-up: race-free does not mean free of race conditions.

**"Explain double-checked locking."** Show the code, explain why the unlocked read needs `volatile`, and offer the holder idiom.

**"Can a racy program print a value no thread wrote?"** No; causality forbids out-of-thin-air values. Racy programs are memory-safe in Java but not sequentially consistent.

## Practice

1. For each pair, say whether the second action is guaranteed to see the first, and name the rule: a write before `executor.submit(task)` and a read inside `task`; a write inside `synchronized (a)` and a read inside `synchronized (b)`; a write before `latch.countDown()` and a read after `latch.await()`.
2. Rewrite the broken DCL as the holder idiom, then as volatile DCL for an instance field `private Parser parser`.
3. Write the store-buffering test as a jcstress test (or describe the test) and list which outcomes are allowed with plain fields and with volatile fields.
4. A class has `final List<String> names = new ArrayList<>()` filled in the constructor, then later appended to by one thread and read by another. Which reads are guaranteed correct?
5. Show an interleaving of a fully synchronised `if (!set.contains(x)) set.add(x)` (two separate synchronized calls) that is race-free but still wrong.

```quiz
Q: Thread W runs `data = 42; ready = true;` where only `ready` is volatile. Thread R runs `if (ready) print(data);`. If R reads `ready` as true, what does it print?
- [ ] 0 or 42 — `data` is not volatile
- [x] 42, by program order, the volatile write-to-read edge, and transitivity
- [ ] 42 only on x86 CPUs
- [ ] Nothing — it throws because of the data race
> The write of `data` happens-before the volatile write by program order; the volatile write happens-before the read that sees it; that read happens-before the read of `data`. Transitivity carries the plain write across, on every CPU.
```

```quiz
Q: What does the data-race-free guarantee promise?
- [ ] Programs that use `synchronized` everywhere have no bugs
- [ ] Every Java program is sequentially consistent
- [x] If no sequentially consistent execution has a data race, all executions are sequentially consistent
- [ ] Data races are detected and reported at runtime
> DRF-SC lets you reason about race-free programs as simple interleavings. It says nothing about logic errors such as check-then-act, and racy programs are not sequentially consistent.
```

```quiz
Q: Why must the field be volatile in double-checked locking?
- [ ] To make the constructor atomic
- [ ] To prevent two threads from both entering the synchronized block
- [x] The fast-path reader takes no lock, so only a volatile read gives it a happens-before edge to the construction
- [ ] Because static fields are not visible across threads otherwise
> The lock already ensures one construction. The reader that skips the lock needs an edge to see the object's fields; without volatile it may see the reference before them.
```

## Quick revision {#quick-revision}

- JMM = JLS Chapter 17 (JSR-133, Java 5): which writes a read may see.
- **As-if-serial**: reordering allowed when one thread cannot tell. JIT hoists reads; CPUs buffer stores. x86 allows store-load reordering; ARM allows more.
- Store buffering: `r1 == r2 == 0` allowed with plain fields, forbidden with volatile.
- **Happens-before** rules: program order, unlock→lock (same monitor), volatile write→read (same variable), start, join/termination, interrupt, default values, transitivity; plus `java.util.concurrent` edges.
- Happens-before is not wall-clock time.
- **Data race**: conflicting accesses (one a write), different threads, unordered by hb. Volatile accesses never race.
- **DRF-SC**: race-free programs behave sequentially consistently; race-free is not bug-free.
- **Final fields**: frozen at constructor end; visible to any thread that sees the reference, if `this` did not escape; reference itself not published.
- **DCL** needs `volatile` (Java 5+); prefer holder idiom or enum for static singletons.
- **Causality**: no out-of-thin-air values; racy Java is memory-safe but not sequentially consistent; non-volatile `long`/`double` may tear.
- `sleep` and `println` are not synchronisation.

## Key takeaways {#key-takeaways}

- The JMM answers one question — which writes may a read see — and its answer is happens-before.
- Compilers and CPUs reorder freely when one thread cannot notice; only synchronisation stops another thread from noticing.
- A volatile write or unlock carries every earlier write with it to a thread that reads the same volatile or takes the same lock.
- Eliminate data races and you may reason with simple interleavings; you still have to check those interleavings.
- Final fields make properly constructed immutable objects safe once seen; safe publication makes sure they are seen.
- Double-checked locking works only with a volatile field; the holder idiom is the simpler choice for static singletons.
