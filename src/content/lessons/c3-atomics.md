---
summary: The classes in java.util.concurrent.atomic make a single variable safe to update from many threads without a lock, using the processor's compare-and-set instruction. You will learn how a CAS retry loop works, when AtomicLong, LongAdder, AtomicReference or a field updater is the right tool, what the ABA problem is, and what "lock-free" actually promises.
difficulty: intermediate
minutes: 70
objectives:
  - Explain how compare-and-set makes a read-modify-write indivisible and write a correct CAS retry loop
  - Choose between AtomicInteger/AtomicLong, LongAdder, LongAccumulator, AtomicReference and field updaters for a given workload
  - Trace the ABA problem on a lock-free structure and explain when AtomicStampedReference fixes it
  - Implement a lock-free stack with AtomicReference and reason about its correctness
  - Compare blocking, lock-free and wait-free progress guarantees and classify real JDK structures
---

## Introduction

A web service counts requests with a `static long count` and `count++` inside every request handler. Under load, the count comes out lower than the number of requests the load balancer sent. The reason, covered in [[c3-race-conditions]], is that `count++` is three steps — read the value, add one, write it back — and two threads can both read `41`, both compute `42` and both write `42`. One increment disappears.

There are two ways to repair it. You can put the increment inside a `synchronized` block, so only one thread at a time runs those three steps. That works, but every thread that finds the lock taken must wait, and if it waits long enough the JVM parks it — the operating system takes it off the CPU and later wakes it, which costs microseconds for an operation that should take nanoseconds. The other way is to ask the processor to do the read-modify-write as **one indivisible instruction**, so there is no window for another thread to sneak in. That is what the **atomic classes** in `java.util.concurrent.atomic` do.

```java
AtomicLong count = new AtomicLong();
count.incrementAndGet();   // safe from any number of threads, no lock
```

This lesson explains how that one line works, because the same mechanism — **compare-and-set (CAS)** — sits underneath `ConcurrentHashMap`, `ConcurrentLinkedQueue`, the locks in `java.util.concurrent.locks`, thread pools and `CompletableFuture`. Once you understand CAS you can read those classes' source and see why they are fast. You will also learn the limits: atomics protect exactly one variable, retry loops can burn CPU under contention, and "lock-free" is a precise guarantee that is often misunderstood.

## Before you start

- **Race conditions** — why `count++` loses updates and what a read-modify-write is. See [[c3-race-conditions]] and [[c3-check-then-act]].
- **`volatile`** — atomics give the same visibility guarantee as `volatile`, and `volatile` alone does not make `++` safe. See [[c3-volatile]] and [[c3-volatile-not-atomic]].
- **Happens-before** — the memory-ordering rule that makes a value written by one thread visible to another. See [[c3-happens-before]].
- **`synchronized`** — the lock-based alternative this lesson keeps comparing against. See [[c3-synchronized]].

## The intuition

Think of editing a shared online document that has no locking, only a version check. You load the document at version 7, make your edit, and press save. The server accepts the save only if the document is *still* at version 7. If a colleague saved in the meantime, the document is now at version 8, your save is rejected, and you reload, redo your edit on top of their changes and try again.

Nobody ever waits for anybody. A save either succeeds immediately or fails immediately, and failure just means "start over with fresh data". This is **optimistic concurrency**: assume no one will interfere, and detect it cheaply if they did. A lock is the pessimistic version — you would lock the document before reading it so that no one else can even open it until you are done.

CAS is optimistic concurrency for a single memory word. "Save only if the version is still 7" becomes "write `42` only if the variable still holds `41`". The analogy stops in one place: the document server compares a version number, but plain CAS compares the *value itself*. If the value went from `41` to `50` and back to `41` while you were computing, CAS cannot tell — that is the ABA problem, covered later.

## Compare-And-Set (CAS) {#c3-cas}

**Compare-and-set** (also called compare-and-swap) is an operation that takes a memory location, an **expected** value and a **new** value, and does the following as one indivisible step: if the location currently holds the expected value, store the new value and report success; otherwise change nothing and report failure. No other thread can observe or modify the location in the middle of it.

In Java you call it as `compareAndSet(expected, newValue)`, and it returns a `boolean`:

```java title="CasLoop.java"
import java.util.concurrent.atomic.AtomicInteger;

public class CasLoop {
    // The same algorithm incrementAndGet uses, written out by hand.
    static int increment(AtomicInteger value) {
        while (true) {
            int current = value.get();          // 1. read
            int next = current + 1;             // 2. compute
            if (value.compareAndSet(current, next)) {
                return next;                    // 3. publish if unchanged
            }
            // someone changed it between 1 and 3: loop and try again
        }
    }

    public static void main(String[] args) {
        AtomicInteger v = new AtomicInteger(10);
        System.out.println(v.compareAndSet(10, 11));   // expected 10, it is 10
        System.out.println(v.compareAndSet(10, 12));   // expected 10, it is 11
        System.out.println(v.get());
        System.out.println(increment(v));

        AtomicInteger max = new AtomicInteger(5);
        max.accumulateAndGet(3, Math::max);
        max.accumulateAndGet(9, Math::max);
        System.out.println("max = " + max.get());
        System.out.println("old = " + max.getAndUpdate(x -> x * 2) + ", new = " + max.get());
    }
}
```

```output
true
false
11
12
max = 9
old = 9, new = 18
```

The first `compareAndSet(10, 11)` succeeds because the value really is `10`. The second asks to change `10` to `12`, but the value is now `11`, so it fails and leaves `11` untouched. Notice that a failed CAS is not an error — it is information: "your picture of the world is out of date".

### The retry loop

The `increment` method shows the pattern that almost every lock-free algorithm is built from, the **CAS retry loop**:

1. Read the current value into a local variable.
2. Compute the new value from that local copy, using only local data.
3. Try to CAS from the value you read to the value you computed.
4. If the CAS fails, another thread got there first; go back to step 1.

Why is this correct? The CAS in step 3 succeeds only if the variable still holds exactly what you read in step 1. So whenever a thread's CAS succeeds, its computation was based on the true current value — just as if steps 1–3 had run with no other thread present. The window between "read" and "write" that broke `count++` still exists, but now it is *detected* instead of silently corrupting data.

Here is a two-thread interleaving with the variable starting at `41`:

| Step | Thread A | Thread B | Value |
|---|---|---|---|
| 1 | reads `41` | | 41 |
| 2 | | reads `41` | 41 |
| 3 | computes `42` | computes `42` | 41 |
| 4 | `CAS(41, 42)` succeeds | | 42 |
| 5 | | `CAS(41, 42)` **fails** (value is 42) | 42 |
| 6 | | re-reads `42`, computes `43` | 42 |
| 7 | | `CAS(42, 43)` succeeds | 43 |

With plain `count++` steps 4 and 5 would both write `42`. With CAS, thread B notices and retries, and both increments land.

You rarely write the loop yourself. The atomic classes provide it in three styles:

| Method family | What it does | Example |
|---|---|---|
| `incrementAndGet`, `getAndAdd`, `addAndGet`… | Fixed arithmetic | `hits.incrementAndGet()` |
| `updateAndGet(f)`, `getAndUpdate(f)` | Apply a function to the current value | `v.updateAndGet(x -> x * 2)` |
| `accumulateAndGet(x, f)`, `getAndAccumulate(x, f)` | Combine the current value with an argument | `max.accumulateAndGet(9, Math::max)` |

The `getAndX` forms return the value *before* the change, the `xAndGet` forms the value after. The function passed to `updateAndGet` or `accumulateAndGet` **may be called more than once** — once per retry — so it must be free of side effects. A function that logs, increments another counter or sends a message will do so a variable number of times under contention.

### What the hardware does

CAS exists as a machine instruction on every modern processor. On x86-64 it is `LOCK CMPXCHG`: the `LOCK` prefix makes the core take exclusive ownership of the cache line holding the variable for the duration of the instruction, so no other core can read or write that line mid-operation. ARMv8 originally provided a pair of instructions, load-exclusive and store-exclusive (`LDXR`/`STXR`), where the store fails if anyone touched the location since the load; ARMv8.1 added a single `CAS` instruction. The JVM's Just-In-Time (JIT) compiler turns `compareAndSet` into whichever instruction the CPU has. Some fixed operations have even better instructions: on x86 HotSpot, `getAndAdd` and `incrementAndGet` typically compile to a single `LOCK XADD` (fetch-and-add), which cannot fail and needs no loop at all.

Because the instruction operates on a cache line that must move to the core doing the CAS, a heavily contended atomic variable becomes a bottleneck: every successful update drags the line across cores, and every failed CAS is wasted work. This is the problem `LongAdder` solves, later in this lesson.

### Memory effects

An atomic variable is also a visibility tool. In the Java Memory Model ([[c3-jmm]]), `get()` has the effect of reading a `volatile` field, `set()` of writing one, and a successful `compareAndSet` of both a volatile read and a volatile write. So whatever a thread wrote before publishing a value with `set` or `compareAndSet` is visible to a thread that later reads that value with `get`. That is why an `AtomicReference` can safely publish a freshly built object to other threads.

Since Java 9 the atomic classes also expose weaker modes for experts — `getPlain`/`setPlain`, `getOpaque`/`setOpaque`, `getAcquire`/`setRelease`, `lazySet` (an older name for a release write) and `weakCompareAndSetPlain`/`weakCompareAndSetVolatile`. A **weak CAS** is allowed to fail spuriously, even when the value matched, which lets it map to a cheaper instruction on ARM; it is only usable inside a retry loop. Stick to the default methods unless you have measured a reason and understand the ordering rules — the same modes exist on `VarHandle` ([[c3-varhandle]]).

### What CAS cannot do

CAS works on **one** memory location. If an invariant spans two variables — `balance` and `lastUpdated`, or the "from" and "to" accounts of a transfer — two separate atomics give you two separate atomic updates, and another thread can see the state between them. There are two fixes. Either use a lock, or put all the related fields into one immutable object and swap a reference to it with a single CAS (the `AtomicReference` section shows this).

> [!MISTAKE] Reading, then CAS-ing once without a loop
> `if (v.get() < limit) v.incrementAndGet();` is a check-then-act race: two threads can both see `limit - 1` and both increment past the limit. Either loop with `compareAndSet(current, current + 1)` after checking `current`, or use `v.getAndUpdate(x -> x < limit ? x + 1 : x)`.

## The atomic classes at a glance

The package contains four families. Each wraps a `volatile` field and adds CAS-based operations.

| Family | Classes | Typical use |
|---|---|---|
| Scalars | `AtomicInteger`, `AtomicLong`, `AtomicBoolean` | Counters, sequence numbers, once-only flags |
| References | `AtomicReference<V>`, `AtomicStampedReference<V>`, `AtomicMarkableReference<V>` | Swapping immutable snapshots, lock-free data structures |
| Arrays | `AtomicIntegerArray`, `AtomicLongArray`, `AtomicReferenceArray<E>` | Per-slot atomic updates (each element has volatile and CAS semantics) |
| Accumulators | `LongAdder`, `DoubleAdder`, `LongAccumulator`, `DoubleAccumulator` | High-contention sums and running maxima |
| Field updaters | `AtomicIntegerFieldUpdater`, `AtomicLongFieldUpdater`, `AtomicReferenceFieldUpdater` | CAS on a `volatile` field of your own class |

There is no `AtomicFloat` or `AtomicDouble`; when you need one, store `Double.doubleToRawLongBits(x)` in an `AtomicLong`, or use `DoubleAdder` for sums. Note that an `AtomicIntegerArray` is not the same as an array of `AtomicInteger` objects: it is one `int[]` with atomic access to each slot, which uses far less memory.

Here is the lost-update counter from the introduction, written both ways:

```java title="CounterDemo.java"
import java.util.concurrent.atomic.AtomicInteger;

public class CounterDemo {
    static int plain = 0;
    static final AtomicInteger atomic = new AtomicInteger();

    public static void main(String[] args) throws InterruptedException {
        Runnable work = () -> {
            for (int i = 0; i < 1_000_000; i++) {
                plain++;                    // read, add, write: three steps
                atomic.incrementAndGet();   // one indivisible step
            }
        };
        Thread t1 = new Thread(work), t2 = new Thread(work);
        t1.start(); t2.start();
        t1.join(); t2.join();
        System.out.println("plain  = " + plain);
        System.out.println("atomic = " + atomic.get());
    }
}
```

```output
plain  = 1272636
atomic = 2000000
```

The `atomic` line is always `2000000`. The `plain` line is different on every run and every machine — this run lost about 700,000 increments — and on a single-core machine it might occasionally come out right, which is exactly why such bugs survive testing.

## AtomicReference & AtomicStampedReference {#c3-atomicreference}

**`AtomicReference<V>`** holds a reference to an object and lets you replace it atomically with `compareAndSet(expectedRef, newRef)`. The comparison is **reference identity** (`==`), not `equals()`: the CAS succeeds only if the field still points at the very same object you read.

That makes `AtomicReference` the tool for two jobs: keeping several related values consistent by bundling them into one immutable object, and building lock-free linked structures.

### Swapping an immutable snapshot

Suppose a rate limiter tracks both a token count and the time it was last refilled, and the two must always change together. Two `AtomicLong`s cannot do that. Put them in an immutable record instead and swap the whole record:

```java title="RateState.java"
import java.util.concurrent.atomic.AtomicReference;

record Bucket(long tokens, long refilledAtMillis) {}

class RateLimiter {
    private final AtomicReference<Bucket> state =
            new AtomicReference<>(new Bucket(10, System.currentTimeMillis()));

    boolean tryAcquire() {
        while (true) {
            Bucket current = state.get();
            if (current.tokens() == 0) return false;
            Bucket next = new Bucket(current.tokens() - 1, current.refilledAtMillis());
            if (state.compareAndSet(current, next)) return true;
        }
    }
}
```

Any thread that calls `state.get()` sees a complete `Bucket` — never a new token count paired with an old timestamp — because the fields are `final` and the record is published through a volatile-semantics reference ([[c3-safe-publication]], [[c3-immutable-state]]). The cost is one small allocation per update, which modern garbage collectors handle well. This "immutable value plus one atomic reference" pattern also appears in [[c3-thread-confinement]].

### A lock-free stack

The classic lock-free structure is the **Treiber stack** (R. K. Treiber, 1986): a singly linked list whose top node is held in an `AtomicReference`. `push` builds a new node pointing at the current head and CASes the head to it; `pop` CASes the head to the head's successor.

```java title="TreiberStack.java"
import java.util.concurrent.atomic.AtomicReference;

public class TreiberStack<T> {
    private record Node<T>(T value, Node<T> next) {}

    private final AtomicReference<Node<T>> head = new AtomicReference<>();

    public void push(T value) {
        while (true) {
            Node<T> oldHead = head.get();
            Node<T> newHead = new Node<>(value, oldHead);
            if (head.compareAndSet(oldHead, newHead)) return;
        }
    }

    public T pop() {
        while (true) {
            Node<T> oldHead = head.get();
            if (oldHead == null) return null;
            if (head.compareAndSet(oldHead, oldHead.next())) return oldHead.value();
        }
    }

    public static void main(String[] args) throws InterruptedException {
        TreiberStack<Integer> stack = new TreiberStack<>();
        Thread[] pushers = new Thread[4];
        for (int t = 0; t < 4; t++) {
            pushers[t] = new Thread(() -> {
                for (int i = 0; i < 10_000; i++) stack.push(i);
            });
            pushers[t].start();
        }
        for (Thread p : pushers) p.join();

        int popped = 0;
        while (stack.pop() != null) popped++;
        System.out.println("popped " + popped + " items");
    }
}
```

```output
popped 40000 items
```

Walk through `push`. The new node is built with `next = oldHead` *before* anyone else can see it, so when the CAS makes it the head, the list is already correctly linked. If another thread pushed in between, `head` no longer equals `oldHead`, the CAS fails, and the loop builds a new node on top of the newer head. No pushed node is ever lost — the program always prints `40000`. Nodes are immutable records, which also guarantees that a thread reading a node sees its `value` and `next` fully initialised.

### AtomicStampedReference and AtomicMarkableReference

**`AtomicStampedReference<V>`** pairs a reference with an `int` **stamp** (a version number) and updates both together: `compareAndSet(expectedRef, newRef, expectedStamp, newStamp)` succeeds only if *both* the reference and the stamp match. Internally it holds an immutable `Pair` object and CASes a reference to that pair, so each update allocates. Reading both at once uses an out-parameter: `V ref = asr.get(int[] stampHolder)`.

**`AtomicMarkableReference<V>`** is the same idea with a `boolean` mark instead of an `int`. Lock-free linked lists use the mark to say "this node is logically deleted", so that a concurrent insert after it can be rejected.

Why would you need a stamp? Because comparing references alone can be fooled — the subject of the next section.

## ABA Problem {#c3-aba-problem}

The **ABA problem** is a failure of CAS-based algorithms in which a variable changes from value A to B and back to A while a thread is between its read and its CAS. The CAS sees A, concludes "nothing changed", and succeeds — but something did change, and the thread's computation was based on a world that no longer exists.

CAS answers the question "is the value the same?", while the algorithm usually needs the answer to "has anything happened?". Most of the time those agree. ABA is the case where they do not.

### A concrete trace

Imagine a lock-free stack in a language without garbage collection, or a Java stack that **reuses node objects** from a pool to avoid allocation. The stack holds `A → B → C`.

| Step | Thread 1 (pop) | Thread 2 | Stack |
|---|---|---|---|
| 1 | reads `head = A`, `next = B` | | A → B → C |
| 2 | *paused by scheduler* | pops A | B → C |
| 3 | | pops B (returns B's node to the pool) | C |
| 4 | | pushes A back | A → C |
| 5 | `CAS(head, A, B)` **succeeds** | | B → ? |

At step 5 the head really is A, so the CAS succeeds and sets the head to B — a node that was removed from the stack and may now be reused for something else entirely. Node C is lost, and the stack points into garbage. Nothing failed loudly; the structure is simply corrupt.

### Why Java is mostly protected, and when it is not

In the Treiber stack above, every `push` allocates a **new** node. While thread 1 holds a reference to node A, the garbage collector cannot free A or hand its memory to another object, so a "new A" can never have the same identity as the old one. Reference-identity CAS in a garbage-collected language is therefore immune to the memory-reuse form of ABA that plagues C and C++ lock-free code.

ABA comes back in Java in three situations:

- **You recycle objects** — node pools, or caches of mutable objects reused to reduce allocation.
- **You CAS on values, not identities** — an `AtomicInteger` balance that goes 100 → 50 → 100, or an `AtomicReference<Integer>` holding boxed values from the `Integer` cache, where every `Integer.valueOf(100)` is the same object.
- **The meaning depends on history** — for example, "the head is A" is supposed to imply "the list below A is the one I read", which is false if A was popped and pushed back on top of a different list.

For a pure counter, ABA is harmless: if the value is 100 again, incrementing it to 101 is correct whatever happened in between. It only matters when the algorithm relies on the value implying something about other state.

### Fixing it with a stamp

Attach a version number that increases on every change. Even if the reference returns to A, the stamp does not return to its old value, so the CAS fails. The program below simulates thread 2's interference in one thread so the outcome is deterministic:

```java title="AbaDemo.java"
import java.util.concurrent.atomic.AtomicReference;
import java.util.concurrent.atomic.AtomicStampedReference;

public class AbaDemo {
    public static void main(String[] args) {
        String a = "A", b = "B";

        AtomicReference<String> plain = new AtomicReference<>(a);
        String seen = plain.get();          // thread 1 reads A, then is paused
        plain.set(b);                       // thread 2: A -> B
        plain.set(a);                       // thread 2: B -> A
        System.out.println("plain CAS succeeds: " + plain.compareAndSet(seen, "C"));

        AtomicStampedReference<String> stamped = new AtomicStampedReference<>(a, 0);
        int[] stampHolder = new int[1];
        String seenRef = stamped.get(stampHolder);   // reads A with stamp 0
        int seenStamp = stampHolder[0];
        stamped.compareAndSet(a, b, 0, 1);           // A -> B, stamp 1
        stamped.compareAndSet(b, a, 1, 2);           // B -> A, stamp 2
        boolean ok = stamped.compareAndSet(seenRef, "C", seenStamp, seenStamp + 1);
        System.out.println("stamped CAS succeeds: " + ok
                + " (value " + stamped.getReference() + ", stamp " + stamped.getStamp() + ")");
    }
}
```

```output
plain CAS succeeds: true
stamped CAS succeeds: false (value A, stamp 2)
```

The plain `AtomicReference` is fooled; the stamped one notices that two changes happened and refuses. Thread 1 would then re-read and retry with fresh data. (The example uses string literals, which the JVM interns, so `"A"` is the same object every time — exactly the "same identity comes back" condition.)

Other fixes exist. You can avoid recycling and let the garbage collector guarantee unique identities, which is what the JDK's own lock-free classes do. You can bundle a version counter into the immutable value you swap with `AtomicReference`. Or, in very low-level code, use hazard pointers or epoch-based reclamation — techniques from C++ that delay reusing memory until no thread can be holding it. The stamp is an `int`, so in theory it wraps around after about four billion updates; for a thread paused between read and CAS, that is not a realistic concern.

> [!INTERVIEW] "Explain ABA"
> A strong answer has three parts: the trace (A read, A→B→A by others, stale CAS succeeds), the consequence (a lock-free structure links to a removed node), and the Java nuance — garbage collection prevents the memory-reuse version unless you pool objects or compare values, and `AtomicStampedReference` or a version field fixes the rest.

## LongAdder vs AtomicLong {#c3-longadder}

**`LongAdder`** is a counter designed for the case where many threads update the same sum often and read it rarely. Instead of one variable that every thread fights over, it keeps a base value plus an array of **cells**, lets different threads add to different cells, and computes the total only when you ask for it with `sum()`. It was added in Java 8 alongside `LongAccumulator`, `DoubleAdder` and `DoubleAccumulator`.

### The problem with one hot variable

An `AtomicLong` under heavy contention suffers twice. Each update needs exclusive ownership of the variable's cache line, so with 16 cores incrementing, the line moves from core to core on every increment and the cores spend most of their time waiting for it. And where the update is a CAS loop, many attempts fail and retry. Throughput can *fall* as you add threads. Counters for requests served, bytes sent or cache hits in a busy server are exactly this pattern: written on every request, read once per metrics scrape.

### How LongAdder spreads the load

`LongAdder` extends an internal class, `Striped64`, which holds a `long base` and a lazily created `Cell[] cells`.

1. With no contention, `increment()` CASes `base` — as cheap as an `AtomicLong`.
2. When a CAS on `base` fails, the adder knows threads are colliding. It creates the cell array and from then on maps each thread, through a per-thread random probe value, to one cell, and CASes that cell instead.
3. If a thread's cell is also contended, the thread re-hashes to a different cell, and the array can double in size, up to the smallest power of two at least equal to the number of CPUs.
4. `sum()` returns `base` plus every cell's value.

Each `Cell` is annotated with the JDK-internal `@Contended`, which pads it so that two cells never share a cache line. Without that padding, two cores updating "different" cells on the same line would still fight over the line — **false sharing** — and the striping would achieve nothing.

```mermaid title="LongAdder: threads update separate cells, sum() adds them"
flowchart LR
    T1["Thread 1"] --> C0["cell[0]"]
    T2["Thread 2"] --> C1["cell[1]"]
    T3["Thread 3"] --> C2["cell[2]"]
    T4["Thread 4"] --> C1
    B["base"] --> S["sum() = base + all cells"]
    C0 --> S
    C1 --> S
    C2 --> S
```

### Using it, and LongAccumulator

```java title="AdderDemo.java"
import java.util.concurrent.atomic.LongAccumulator;
import java.util.concurrent.atomic.LongAdder;

public class AdderDemo {
    public static void main(String[] args) throws InterruptedException {
        LongAdder requests = new LongAdder();
        LongAccumulator slowest = new LongAccumulator(Long::max, 0);

        Thread[] workers = new Thread[4];
        for (int t = 0; t < workers.length; t++) {
            final int id = t;
            workers[t] = new Thread(() -> {
                for (int i = 0; i < 250_000; i++) {
                    requests.increment();
                    slowest.accumulate(id * 100 + i % 50);   // fake latency in ms
                }
            });
            workers[t].start();
        }
        for (Thread w : workers) w.join();

        System.out.println("requests = " + requests.sum());
        System.out.println("slowest  = " + slowest.get() + " ms");
        System.out.println("sumThenReset = " + requests.sumThenReset() + ", after = " + requests.sum());
    }
}
```

```output
requests = 1000000
slowest  = 349 ms
sumThenReset = 1000000, after = 0
```

**`LongAccumulator`** generalises the adder to any function: `new LongAccumulator(Long::max, 0)` tracks a running maximum with the same cell striping. The function must be **associative and commutative** and free of side effects, because cells are combined in no particular order and an update may be retried. `Long::sum`, `Long::max` and `Long::min` qualify; subtraction does not.

### The catch: sum() is not a snapshot

`sum()` reads `base` and each cell one after another without stopping writers. If increments happen during the read, some are counted and some are not, so the result is a value the counter may never have held at any single instant. Once all updates have finished — as after the `join()` calls above — `sum()` is exact. `sumThenReset()` has the same weakness: an increment that lands between reading a cell and zeroing it can be lost, so use it only when updates are quiescent or when a small error is acceptable.

The adder also has no `compareAndSet`, no `incrementAndGet` that returns the new value, and a larger memory footprint once cells exist (each padded cell occupies at least a cache line, typically 64–128 bytes).

| Need | Use |
|---|---|
| Unique IDs or sequence numbers (`getAndIncrement` must return distinct values) | `AtomicLong` |
| A value that drives decisions (`if (count.incrementAndGet() > limit)`) | `AtomicLong` |
| CAS on the value, or a precise read during updates | `AtomicLong` |
| Hot metric counter, many writers, occasional reads | `LongAdder` |
| Running max/min across many writers | `LongAccumulator` |
| Per-key counts in a map | `ConcurrentHashMap<K, LongAdder>` with `computeIfAbsent(k, x -> new LongAdder()).increment()` |

With one or two threads the two perform about the same, since `LongAdder` stays on `base`. The gap appears when many cores update concurrently; measure with JMH on your hardware before switching hot paths.

## Atomic Field Updaters {#c3-field-updaters}

An **atomic field updater** gives CAS and atomic arithmetic on an ordinary `volatile` field of your own class, without wrapping that field in a separate `AtomicInteger`, `AtomicLong` or `AtomicReference` object. One updater instance, stored in a `static final` field, serves every instance of the class.

### Why they exist

An `AtomicInteger` is a separate object: on a 64-bit HotSpot JVM with compressed pointers it costs a 12-byte header plus the 4-byte value, plus a 4-byte reference to it from the owning object — roughly 20 bytes and an extra pointer hop instead of 4 bytes inline. That is irrelevant for one global counter and significant for a class with millions of instances, such as nodes in a concurrent queue, network buffers with a reference count, or futures with a state field. Field updaters let those classes keep a plain `volatile int` field and still CAS it.

```java title="UpdaterDemo.java"
import java.util.concurrent.atomic.AtomicIntegerFieldUpdater;

public class UpdaterDemo {
    static class Connection {
        // Must be volatile, non-static and an int (not Integer).
        volatile int state;   // 0 = open, 1 = closed
        void close() {
            if (STATE.compareAndSet(this, 0, 1)) {
                System.out.println("closing socket once");
            } else {
                System.out.println("already closed, nothing to do");
            }
        }
    }

    // One updater shared by every Connection: no extra object per instance.
    static final AtomicIntegerFieldUpdater<Connection> STATE =
            AtomicIntegerFieldUpdater.newUpdater(Connection.class, "state");

    public static void main(String[] args) {
        Connection c = new Connection();
        c.close();
        c.close();
        System.out.println("state = " + c.state);
    }
}
```

```output
closing socket once
already closed, nothing to do
state = 1
```

The updater's methods take the target object as their first argument: `STATE.compareAndSet(this, 0, 1)` means "on this connection, change `state` from 0 to 1". Two threads calling `close()` at the same time will see exactly one "closing socket once" — the close-once idiom without a lock.

### The rules

`newUpdater` uses reflection once and checks the field, throwing at class initialisation if anything is wrong:

- The field must be declared `volatile` (otherwise `IllegalArgumentException`).
- It must be an instance field, not `static`.
- Its type must match exactly: `int` for `AtomicIntegerFieldUpdater`, `long` for `AtomicLongFieldUpdater`, and for `AtomicReferenceFieldUpdater.newUpdater(Owner.class, Value.class, "field")` the declared reference type.
- The calling code must have access to the field under normal Java access rules.

The updater's atomicity only covers updates made *through the updater*. A plain assignment `state = 1` elsewhere is a volatile write that does not take part in CAS, so mixing the two can lose updates. Updaters also do slightly more checking per call than `AtomicInteger` (they verify the target object's class).

### VarHandle: the modern replacement

Java 9 added `java.lang.invoke.VarHandle`, which does the same job with more access modes, works on array elements and static fields, and avoids the per-call type check because the JIT can specialise it. The JDK's own concurrency classes were moved from `sun.misc.Unsafe` and field updaters to `VarHandle`. The equivalent of the example above:

```java title="VhDemo.java"
import java.lang.invoke.MethodHandles;
import java.lang.invoke.VarHandle;

public class VhDemo {
    static class Connection {
        volatile int state;
        private static final VarHandle STATE;
        static {
            try {
                STATE = MethodHandles.lookup().findVarHandle(Connection.class, "state", int.class);
            } catch (ReflectiveOperationException e) {
                throw new ExceptionInInitializerError(e);
            }
        }
        boolean close() { return STATE.compareAndSet(this, 0, 1); }
    }

    public static void main(String[] args) {
        Connection c = new Connection();
        System.out.println(c.close() + " " + c.close());
    }
}
```

```output
true false
```

For new library code, prefer `VarHandle` ([[c3-varhandle]]); field updaters remain common in existing code (Netty and many older libraries use them) and are slightly easier to read. For application code, a plain `AtomicInteger` is almost always the right choice: the memory saving matters only when you have very many instances.

## Blocking, Lock-Free & Wait-Free {#c3-lock-free-progress}

**Progress guarantees** describe what a concurrent algorithm promises about threads making headway when other threads are slow, paused or dead. They are the precise meaning behind words like "lock-free", which are often used loosely to mean "uses CAS".

### The hierarchy

| Guarantee | Promise | Example |
|---|---|---|
| **Blocking** | None if a thread holding a resource stops. Others can wait forever. | `synchronized`, `ReentrantLock`, `BlockingQueue.take` |
| **Obstruction-free** | A thread running in isolation (others paused) finishes in a bounded number of steps. | Rare in practice; some software transactional memory |
| **Lock-free** | At any moment, *some* thread finishes its operation in a bounded number of steps. The system as a whole always progresses. | Treiber stack, `ConcurrentLinkedQueue`, CAS retry loops |
| **Wait-free** | *Every* thread finishes its operation in a bounded number of its own steps, whatever others do. | Fetch-and-add counters on hardware with an atomic add instruction; `AtomicLong.get()` |

Each level implies the ones above it: wait-free code is lock-free, and lock-free code is obstruction-free.

### Why a CAS loop is lock-free but not wait-free

Look at the retry loop again. A thread's CAS fails only if another thread's CAS on the same variable *succeeded* in between. So every failure is evidence that someone else made progress — the system as a whole never stalls. That is lock-freedom.

But nothing guarantees that a *particular* thread ever wins. Under extreme contention an unlucky thread can lose the race every time and loop indefinitely while others succeed. That is **starvation** ([[c3-starvation]]), and it is why lock-free is weaker than wait-free. In practice, hardware arbitration makes indefinite losing very unlikely for simple loops, but the guarantee is not there.

Now compare a lock. If the thread holding a lock is descheduled, page-faults, or is stopped in a debugger, every other thread that needs the lock waits — no thread progresses. A lock-free algorithm has no such dependency: pause any thread at any instruction and the others carry on. This is the real benefit. It also makes lock-free code immune to deadlock ([[c3-deadlocks]]) and to priority inversion ([[c3-priority-inversion]]), since there is no lock to hold.

```mermaid title="What happens when one thread is paused mid-operation"
flowchart TD
    P["Thread X paused mid-operation"] --> L{"Algorithm type?"}
    L -->|Blocking| B["X holds the lock: everyone needing it waits"]
    L -->|Lock-free| F["Others' CAS succeed: system keeps going"]
    L -->|Wait-free| W["Every other thread finishes in bounded steps"]
```

### Lock-free is not automatically faster

A common misconception is that lock-free means fast. It means *resilient to stalled threads*. Under low contention, an uncontended lock in modern JVMs is also one CAS, and the two perform similarly. Under high contention, a CAS loop wastes CPU on failed attempts while a lock parks waiting threads and frees their cores — so a lock can win on throughput, especially when the critical section is long. And lock-free algorithms are much harder to write correctly: the Michael–Scott queue behind `ConcurrentLinkedQueue` is a published research result, not something to improvise. The practical rule is to use lock-free structures from the JDK and keep your own CAS code to simple single-variable updates.

### Where the JDK uses each

- **Lock-free:** `ConcurrentLinkedQueue` and `ConcurrentLinkedDeque`, `ConcurrentSkipListMap`, the atomic classes' update methods, and `ConcurrentHashMap` reads and inserts into empty bins.
- **Blocking:** `ConcurrentHashMap` updates to non-empty bins (`synchronized` on the bin's first node), `LinkedBlockingQueue`, everything built on `AbstractQueuedSynchronizer` ([[c3-aqs]]). Note that AQS-based locks *use* CAS internally to acquire the lock, yet are still blocking, because a thread that holds the lock and stops prevents others from progressing.
- **Wait-free:** plain reads of atomic or `volatile` variables, and `getAndAdd` where the hardware has a fetch-and-add instruction.

## How it works internally

Every atomic class is a thin layer over a `volatile` field and a low-level access mechanism. In JDK 9 and later, `AtomicInteger` stores `private volatile int value` and calls methods of the JDK-internal `jdk.internal.misc.Unsafe` (for example `compareAndSetInt(this, VALUE_OFFSET, expect, update)` and `getAndAddInt`), where `VALUE_OFFSET` is the field's byte offset inside the object. `AtomicReference` and the field updaters use `VarHandle` or `Unsafe` in the same way. These methods are **intrinsics**: HotSpot's JIT does not compile the Java body at all, but replaces each call with the matching machine instruction (`LOCK CMPXCHG`, `LOCK XADD`, ARM `CAS`/`LDADD` or an exclusive-load/store loop), plus whatever memory barriers the access mode requires. On x86 the `LOCK` prefix itself acts as a full barrier, so volatile-mode CAS costs nothing extra in ordering.

Three performance facts follow. An uncontended CAS costs on the order of tens of cycles, mostly the barrier. A contended one costs the time to move a cache line between cores, typically 50–200 cycles or more across sockets. And unrelated atomics placed next to each other in memory can share a cache line and slow each other down even though no two threads touch the same variable — false sharing — which is why `LongAdder`'s cells are padded.

## In real systems

**Metrics.** Micrometer, Dropwizard Metrics and similar libraries use `LongAdder` (or striped equivalents) for counters and timers, because every request updates them and a scrape reads them every few seconds.

**ID generation.** An in-process sequence (`AtomicLong.getAndIncrement()`) gives unique, increasing IDs within one JVM. Across multiple instances you need a database sequence or a scheme like Snowflake IDs, where each node combines a timestamp, a node ID and a local atomic counter.

**Configuration hot-reload.** A service holds its current configuration in an `AtomicReference<Config>` with an immutable `Config`. A reload builds a new `Config` and calls `set`; request threads call `get()` and always see a whole configuration, old or new.

**Lifecycle flags.** `AtomicBoolean started` with `if (started.compareAndSet(false, true))` guarantees that `start()` runs once even when called concurrently. The same pattern guards `close()` in connection pools and servers.

**Inside the JDK.** `ConcurrentHashMap` uses CAS to install the first node of an empty bin and a `LongAdder`-like set of counter cells to track its size. `ThreadPoolExecutor` packs the pool state and worker count into one `AtomicInteger` called `ctl`, so both change in a single CAS. `FutureTask` and `CompletableFuture` CAS a state field to make completion happen exactly once.

## Trade-offs and alternatives

| Approach | Strengths | Weaknesses |
|---|---|---|
| Atomic variable | No blocking, no deadlock, cheap when uncontended, simple API | One variable only; retries waste CPU under heavy contention |
| `LongAdder` / `LongAccumulator` | Scales with many writers | No CAS, no exact read during updates, more memory |
| `synchronized` / `ReentrantLock` | Protects any number of variables and any logic; waiting threads free their CPU | Blocking; deadlock possible; context switches under contention |
| Immutable snapshot + `AtomicReference` | Multi-field consistency without locks | Allocation per update; retry cost grows with update cost |
| Thread confinement | No sharing, no coordination at all | Needs a design where each thread owns its data |

Use atomics for counters, flags, sequence numbers and single references. Move to a lock when the update involves several variables, I/O, or a long computation that would be wasteful to retry. Move to `LongAdder` when profiling shows an `AtomicLong` as a contention hotspot. See [[c3-locks]] for the lock side of this choice.

## Common mistakes

**Assuming `volatile` makes `++` atomic.** `volatile` gives visibility, not atomicity; `v++` on a volatile field is still read-add-write and still loses updates. Use `AtomicInteger.incrementAndGet()`. See [[c3-volatile-not-atomic]].

**Combining two atomic calls and expecting atomicity.** `if (map.get() == null) ref.set(x)` or `a.incrementAndGet(); b.incrementAndGet();` are two separate atomic operations with a gap between them. Use one CAS on one variable, an immutable snapshot, or a lock.

**Side effects inside `updateAndGet`.** The lambda can run several times under contention. Keep it pure; perform side effects after the update returns, based on its result.

**Expecting `AtomicReference.compareAndSet` to use `equals`.** It compares identity. `ref.compareAndSet("a" + x, ...)` with a freshly built string will fail even if the contents match. Always pass the exact object you got from `get()`.

**Using `LongAdder` for IDs or limits.** `LongAdder` has no way to return the post-increment value atomically, and `sum()` can be stale during updates. Use `AtomicLong` when the value drives a decision.

**Writing your own lock-free structures in application code.** Beyond a single-variable CAS loop, correctness arguments become subtle (ABA, memory reclamation, linearisability). Use the JDK's concurrent collections ([[c3-concurrent-collections]]).

**Thinking atomics make a class thread-safe.** An atomic counter inside a class with other unsynchronised mutable fields leaves those fields as unsafe as before.

## Interview perspective

**"How does `AtomicInteger.incrementAndGet()` work?"** Describe the CAS retry loop (read, compute, CAS, retry on failure), then mention that the JIT maps CAS to an instruction like `LOCK CMPXCHG`, and that on x86 the increment usually becomes a single `LOCK XADD`. Add that the value field is `volatile`, so results are visible to other threads.

**"Atomic vs `synchronized` for a counter?"** Atomic: non-blocking, cheaper uncontended, no deadlock, but only for one variable. `synchronized`: needed for compound invariants. Under extreme contention both suffer; `LongAdder` is the answer for a hot counter.

**"When would `LongAdder` be worse than `AtomicLong`?"** When you need the exact current value during updates, a CAS, a post-increment result, or when memory per counter matters and contention is low.

**"What is the ABA problem, and does it occur in Java?"** Trace it, then give the Java nuance: GC prevents identity reuse while a reference is held, so freshly allocated nodes are safe; pooling or value-based CAS reintroduces it; `AtomicStampedReference` fixes it.

**"Is a CAS loop wait-free?"** No — lock-free. Some thread always succeeds, but a given thread can retry indefinitely. Strong candidates distinguish "lock-free" from "fast" and from "uses no `synchronized`".

**"`VarHandle` vs field updater?"** Both CAS a field without a wrapper object; `VarHandle` (Java 9+) has more access modes, supports arrays and static fields, and has less per-call checking. Field updaters require a `volatile`, non-static, accessible field.

## Practice

1. Write `boolean tryIncrementBelow(AtomicInteger v, int limit)` that increments only if the result stays below `limit`, first with an explicit `compareAndSet` loop and then with `getAndUpdate`. Test it with eight threads trying 10,000 times each against `limit = 1000` and assert the final value is exactly 999.
2. Implement an `AtomicDouble` class backed by an `AtomicLong` that stores `Double.doubleToRawLongBits(x)`, with `get`, `set` and `addAndGet`. Explain why `compareAndSet(0.0, 1.0)` might behave surprisingly for `-0.0` and `NaN`.
3. Add a `peek()` and a `size()` to the Treiber stack. Which of them can be made exact, and what does "exact" even mean while other threads are pushing?
4. Use JMH (or a careful timing loop with warm-up) to compare `AtomicLong.incrementAndGet()` and `LongAdder.increment()` with 1, 2, 4 and 8 threads. Plot throughput and explain the shape.
5. Modify the Treiber stack to reuse popped nodes from a free list. Write a test with many threads that detects lost or duplicated items, then fix it with `AtomicStampedReference`.

```quiz
Q: Thread A reads an AtomicInteger as 5 and computes 6. Before A calls compareAndSet(5, 6), thread B changes the value to 7. What happens to A's call?
- [ ] It succeeds and sets the value to 6, overwriting B's change
- [x] It returns false and leaves the value at 7, so A must re-read and retry
- [ ] It blocks until B's update is visible, then succeeds
- [ ] It throws ConcurrentModificationException
> CAS writes only if the current value equals the expected one. The value is 7, not 5, so nothing is
> written and the call returns false. It never blocks and never throws; overwriting B's update is
> exactly the lost update that CAS exists to prevent.
```

```quiz
Q: Which workload is the best fit for LongAdder rather than AtomicLong?
- [ ] Generating unique order IDs with getAndIncrement
- [ ] Enforcing a limit of 100 concurrent requests with incrementAndGet
- [x] Counting HTTP requests from 32 threads, read once every 15 seconds by a metrics scraper
- [ ] A counter updated by a single background thread
> LongAdder spreads many concurrent writes across padded cells and sums them on read, which suits
> write-heavy, read-rare metrics. IDs and limits need the exact post-increment value, which LongAdder
> cannot return atomically, and a single writer has no contention to remove.
```

```quiz
Q: Why does a lock-free stack in Java that always allocates a new node for push not suffer from the memory-reuse form of the ABA problem?
- [ ] AtomicReference.compareAndSet compares with equals(), which detects changes
- [ ] The JVM inserts a version stamp into every object header
- [x] While a thread holds a reference to a node, the garbage collector cannot free it, so no new node can have the same identity
- [ ] CAS instructions on x86 detect intermediate writes
> Reference-identity CAS is fooled only if the same object returns to the slot. Garbage collection keeps a
> referenced node alive, so a newly allocated node is always a different object. CAS compares identity
> (not equals), there is no hidden stamp, and the hardware compares only the current value.
```

```quiz
Q: A CAS retry loop guarantees which progress property?
- [ ] Wait-free: every thread completes in a bounded number of steps
- [x] Lock-free: whenever a CAS fails, some other thread's CAS succeeded, so the system always progresses
- [ ] Blocking: threads wait on the variable until it is free
- [ ] None: a CAS loop can deadlock if two threads retry together
> A CAS fails only because another update succeeded, so collectively threads always make progress, but an
> individual thread can keep losing, which rules out wait-freedom. There is no lock to wait on or deadlock
> over.
```

## Quick revision {#quick-revision}

- **CAS**: `compareAndSet(expected, new)` writes only if the current value equals `expected`; returns success. One indivisible hardware instruction (`LOCK CMPXCHG` on x86).
- **Retry loop**: read → compute from the local copy → CAS → on failure re-read and retry. `updateAndGet`/`accumulateAndGet` do it for you; their lambdas must be side-effect free.
- Atomics have `volatile` memory semantics: `get` = volatile read, `set` = volatile write, CAS = both.
- **One variable only.** Multi-field invariants need a lock or an immutable object swapped through `AtomicReference`.
- `AtomicReference` CAS compares **identity** (`==`). Use it for immutable snapshots and lock-free linked structures (Treiber stack).
- **ABA**: A→B→A fools CAS. Java's GC prevents identity reuse for fresh nodes; pooling and value comparisons bring it back. Fix with `AtomicStampedReference` (ref + int stamp) or a version field. `AtomicMarkableReference` = ref + boolean.
- **LongAdder**: base + padded cells (`@Contended`), threads hash to cells, `sum()` adds them. Scales for hot write-heavy counters; `sum()` is not an atomic snapshot; no CAS or return value. `LongAccumulator` for max/min with an associative, commutative function.
- **Field updaters**: CAS on a `volatile`, non-static, accessible field without a wrapper object; one static updater per field. `VarHandle` (Java 9+) is the modern equivalent.
- **Progress**: blocking (a stalled holder stops others) < obstruction-free < lock-free (some thread always progresses) < wait-free (every thread finishes in bounded steps). CAS loops are lock-free, not wait-free. Lock-free means resilient, not necessarily faster.

## Key takeaways {#key-takeaways}

- Compare-and-set turns a read-modify-write into an optimistic operation: do the work on a private copy, publish it only if nothing changed, and retry otherwise.
- The atomic classes are the right tool for a single shared variable — counters, flags, IDs and references to immutable state — and the wrong tool for invariants spanning several variables.
- `AtomicReference` plus an immutable value gives multi-field consistency without locks, and `AtomicStampedReference` adds a version to defeat the ABA problem when identity alone is not enough.
- `LongAdder` trades an exact instantaneous read for much better write scalability; choose it for hot metrics and `AtomicLong` for anything whose value drives a decision.
- Field updaters and `VarHandle` exist to avoid a wrapper object per instance in memory-sensitive classes; application code rarely needs them.
- Lock-free is a progress guarantee — no stalled thread can stop the others — not a promise of speed, and correct lock-free algorithms beyond a simple CAS loop are best taken from the JDK.
