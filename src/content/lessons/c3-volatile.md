---
summary: The volatile keyword makes one field's reads and writes synchronisation actions, so a write by one thread is visible to later reads in other threads and carries earlier writes with it. You will learn exactly what volatile guarantees, why it does not make ++ atomic, the patterns it fits, and how VarHandle exposes finer-grained memory modes.
difficulty: intermediate
minutes: 50
objectives:
  - Explain the visibility and release/acquire ordering guarantees of a volatile field using happens-before
  - Demonstrate why volatile does not make count++ atomic and choose a correct replacement
  - Apply volatile to stop flags, safe publication and single-writer state
  - Compare volatile with synchronized and atomic classes for a given piece of state
  - Choose a VarHandle access mode (plain, opaque, acquire/release, volatile) and justify it
---

## Introduction

A background worker loops `while (running) { ... }`. A shutdown hook sets `running = false`. On a modern JVM, with `running` declared as an ordinary `boolean`, the worker can keep looping forever: the JIT compiler is allowed to read `running` once and never again, because nothing in the loop changes it. Add one word — `volatile` — and the worker stops promptly.

**`volatile`** is a field modifier that turns every read and write of that field into a **synchronisation action** in the [[c3-jmm|Java Memory Model]]. Two things follow. A volatile write is **visible** to subsequent volatile reads of the same field in other threads. And it **orders** memory: everything a thread wrote before a volatile write is visible to a thread that reads that value. It does this without locks — no thread ever blocks on a volatile.

What `volatile` does *not* do is make compound operations atomic, and that is the most common misunderstanding in Java concurrency. `volatile int count; count++` still loses updates. Knowing exactly where the line is — visibility and ordering yes, atomicity of read-modify-write no — is what this lesson is about.

The sections cover the guarantees ([[c3-volatile-visibility]]), the atomicity limit ([[c3-volatile-not-atomic]]), the patterns where volatile is the right tool ([[c3-volatile-use-cases]]), and the finer-grained modes offered by `VarHandle` ([[c3-varhandle]]).

## Before you start

- **Atomicity, visibility and ordering** as separate properties. See [[c3-atomicity-visibility-ordering]].
- **Happens-before** — if A happens-before B, B sees A's effects; volatile write→read is one of the rules. See [[c3-happens-before]].
- **Lost updates and check-then-act.** See [[c3-check-then-act]].

## The intuition

Think of a volatile field as a noticeboard with a strict rule: whoever pins a note must first finish all their paperwork, and whoever reads a note is then entitled to rely on that paperwork. Pinning is a **release**; reading is an **acquire**. Plain fields are scribbles on a private notepad that others may see late, out of order, or never.

The noticeboard has only room for one note, and reading and pinning are separate trips. If two people each read "41", walk away, and pin "42", one increment is lost. A noticeboard gives visibility; it does not give you exclusive use of the board between reading and writing. For that you need a lock or an atomic instruction.

## Visibility & Release/Acquire Ordering {#c3-volatile-visibility}

The volatile guarantee is one happens-before rule (JLS §17.4.5): **a write to a volatile field happens-before every subsequent read of that field**. "Subsequent" means later in the JMM's single total order of synchronisation actions — in practice, any read that returns the written value or a later one. Two consequences come from that rule.

### Visibility

A volatile read always sees the latest volatile write to that field in the synchronisation order. The JIT may not cache a volatile in a register across reads, hoist it out of a loop or delete "redundant" reads. Here is the stop-flag program, which terminates every time:

```java title="StopFlag.java"
public class StopFlag {
    private static volatile boolean running = true;   // remove volatile and the loop may never end

    public static void main(String[] args) throws InterruptedException {
        Thread worker = new Thread(() -> {
            long spins = 0;
            while (running) {
                spins++;
            }
            System.out.println("worker saw running == false");
        });
        worker.start();
        Thread.sleep(100);
        running = false;          // volatile write: the worker's next read must see it
        worker.join();
        System.out.println("main: worker finished");
    }
}
```

```output
worker saw running == false
main: worker finished
```

The same program with `volatile` removed, run on OpenJDK 26, never finished; it was killed after five seconds. Once the loop is JIT-compiled, the plain read of `running` is hoisted out of it. That is not a CPU cache refusing to update — it is a legal compiler optimisation, and `volatile` forbids it.

### Ordering: release and acquire

A volatile **write** has **release** semantics: no earlier read or write in that thread may be reordered after it. A volatile **read** has **acquire** semantics: no later read or write may be reordered before it. Combined with transitivity, this lets one volatile carry a whole batch of plain writes from one thread to another:

```java title="Result.java"
class Result {
    private int[] rows;                  // plain
    private String summary;              // plain
    private volatile boolean done;       // the "pin"

    void finish(int[] r, String s) {     // producer thread
        rows = r;
        summary = s;
        done = true;                     // release: rows and summary go with it
    }

    String read() {                      // consumer thread
        if (done) {                      // acquire
            return summary + " (" + rows.length + " rows)";   // guaranteed to be set
        }
        return "pending";
    }
}
```

If `read` sees `done == true`, the writes to `rows` and `summary` happen-before it: program order puts them before the volatile write, the volatile rule links write to read, and program order puts the plain reads after. The order of statements matters: if `finish` set `done = true` *first*, the guarantee would cover nothing useful.

Volatile accesses are also **sequentially consistent among themselves**: all threads agree on a single order of all volatile reads and writes. That is stronger than pure release/acquire and is why making both fields volatile forbids the store-buffering outcome `r1 == r2 == 0` described in [[c3-reordering]]. It is also why a volatile write is the more expensive half: on x86 it needs a full fence (usually a `lock`-prefixed instruction) after the store, whereas a volatile read compiles to an ordinary load.

### What the guarantee does not cover

- **Other variables read without the volatile.** A reader that never reads `done`, or reads it before the write, gets no guarantee about `rows`.
- **Writes after the volatile write.** Changing `rows` after setting `done` is not covered; the reader may or may not see it.
- **The contents of objects reached through a volatile reference, when changed later.** `volatile List<String> list` makes the *reference* visible; adding to the list afterwards is a plain mutation of an `ArrayList` that needs its own synchronisation. "Volatile array" similarly makes the array reference volatile, not its elements; use `AtomicIntegerArray` or a `VarHandle` for per-element volatile access.
- **Long and double tearing** — actually covered: volatile `long` and `double` reads and writes are always atomic (JLS §17.7), unlike plain ones.

> [!NOTE] Reading the noticeboard from the right side
> Visibility always involves two threads acting on the *same* volatile field: one writes, the other reads and sees the value. A write to `volatile a` publishes nothing to a reader of `volatile b`.

## Why volatile Does Not Make ++ Atomic {#c3-volatile-not-atomic}

`count++` on any field is three steps: read the value, add one, write the result. Declaring `count` volatile makes the read a volatile read and the write a volatile write. Each step is now visible and ordered, but nothing stops another thread acting **between** them. Two threads can still both read 41 and both write 42. Volatile changes how individual accesses behave; it does not glue several accesses into one.

```java title="VolatileCount.java"
import java.util.concurrent.atomic.AtomicInteger;

public class VolatileCount {
    static volatile int hits = 0;                      // visible, but ++ is still 3 steps
    static final AtomicInteger safeHits = new AtomicInteger();

    public static void main(String[] args) throws InterruptedException {
        Thread[] ts = new Thread[4];
        for (int i = 0; i < ts.length; i++) {
            ts[i] = new Thread(() -> {
                for (int j = 0; j < 50_000; j++) {
                    hits++;
                    safeHits.incrementAndGet();
                }
            });
            ts[i].start();
        }
        for (Thread t : ts) t.join();
        System.out.println("volatile int: " + hits);
        System.out.println("AtomicInteger: " + safeHits.get());
    }
}
```

```output
volatile int: 125352
AtomicInteger: 200000
```

Four threads perform 200,000 increments in total. The volatile counter lost about 75,000 of them in this run; the number changes every run and depends on core count and timing. The `AtomicInteger` is always exactly 200,000.

| Step | Thread A | Thread B | `hits` |
|---|---|---|---|
| 1 | volatile read → 41 | | 41 |
| 2 | | volatile read → 41 | 41 |
| 3 | volatile write 42 | | 42 |
| 4 | | volatile write 42 | 42 |

Every access in the timeline obeys the volatile rules — B's write at step 4 is visible to everyone afterwards — and an increment is still lost. Visibility was never the problem.

### What to use instead

- **`AtomicInteger` / `AtomicLong`** — `incrementAndGet`, `addAndGet`, `updateAndGet`, `compareAndSet`. They perform the read-modify-write as one atomic hardware operation (a compare-and-swap loop or an atomic add instruction) and have volatile memory semantics. See [[c3-atomics]] and [[c3-cas]].
- **`LongAdder`** — for counters updated by many threads and read rarely (metrics). It spreads updates across cells to avoid contention; `sum()` is not an atomic snapshot. See [[c3-longadder]].
- **`synchronized` or a `Lock`** — when the update involves more than one variable, or a condition plus an update (for example "decrement only if positive" together with another field).

Every compound pattern has the same problem: `if (v == null) v = create()` (check-then-act), `max = Math.max(max, x)`, `version = version + 1`. If the new value depends on the old value and more than one thread writes, volatile is not enough.

### The one exception: a single writer

If **only one thread ever writes** the field, read-modify-write by that thread is safe — nobody else can interleave a write. Other threads only read, and volatile gives them visibility of the latest value. That is the single-writer pattern in the next section.

## Flags, Publication & Single-Writer State {#c3-volatile-use-cases}

Volatile is the right tool when three conditions hold: writes to the field do not depend on its current value (or only one thread writes it); the field does not take part in an invariant with other variables; and no locking is needed for any other reason while it is accessed. Those conditions describe a handful of patterns that cover nearly all good uses.

### 1. Status flags

A flag written by one thread and polled by others: `running`, `shutdownRequested`, `initialized`, `cancelled`. The write is a plain assignment of a constant (`running = false`), which does not depend on the old value, so many threads may even write it safely. The `StopFlag` program above is the canonical example.

For cancelling work in thread pools, prefer the built-in mechanisms — [[c3-interruption|interruption]] or `Future.cancel` — because they also wake threads that are blocked in `sleep`, `wait` or I/O-like library calls; a volatile flag is only checked when the code polls it.

### 2. Safe publication of an object

Writing a reference to a volatile field publishes the object safely: a reader that sees the reference sees everything the constructor and any earlier code wrote. This covers immutable configuration swapped at runtime:

```java title="ConfigHolder.java"
final class ConfigHolder {
    record Config(String dbUrl, int poolSize) { }

    private volatile Config current = new Config("jdbc:postgresql://db/app", 10);

    Config get() { return current; }          // one volatile read, consistent snapshot

    void reload(Config next) { current = next; }   // whole-object replacement
}
```

Readers read once and use the snapshot for the rest of the request. Writers replace the whole object instead of mutating it. If two writers might race and both derive their new config from the old one (read-modify-write again), use `AtomicReference.updateAndGet` instead. This pattern is developed in [[c3-immutable-state]].

The volatile instance field in [[c3-double-checked-locking]] is the same pattern: it publishes the lazily constructed object to fast-path readers who never take the lock.

### 3. Single-writer state

When exactly one thread owns a value and updates it, and other threads only observe it, volatile is enough — and cheaper than atomics because no compare-and-swap is needed:

```java title="Progress.java"
final class Progress {
    private volatile long processed;     // written only by the worker thread

    void onRecordDone() {                // called only by the worker
        processed = processed + 1;       // safe: no other writer can interleave
    }

    long processed() {                   // called by monitoring threads
        return processed;                // always a whole, recent value (no tearing)
    }
}
```

The safety rests entirely on a convention the compiler cannot check, so document it (`// written only by the worker thread`). If a second writer appears, this becomes the lost-update bug. Low-latency designs such as the LMAX Disruptor build on single-writer sequence counters for this reason.

### 4. The "cheap read, locked write" pattern

For a value read very often and written rarely, under an invariant that writers must preserve, you can make the field volatile, do all writes inside `synchronized`, and let reads skip the lock:

```java title="CheapRead.java"
final class Limits {
    private volatile int max = 100;      // reads: no lock

    int max() { return max; }

    synchronized void raise(int by) {    // writes: locked, so read-modify-write is safe
        max = max + by;
    }
}
```

The lock gives atomicity between writers; volatile gives visibility to unlocked readers. This works only because a reader needs a single variable. If readers need two fields to be consistent, use a lock for reads too or an immutable snapshot.

### When not to use volatile

| Situation | Better tool |
|---|---|
| Counter with several writers | `AtomicInteger`, `LongAdder` |
| Check-then-act on the field | `AtomicReference.compareAndSet`, a lock |
| Several fields forming one invariant | a lock, or one immutable object in a volatile/atomic field |
| Mutable collection shared across threads | a concurrent collection |
| Waiting for a condition without spinning | `CountDownLatch`, `Lock`/`Condition`, `BlockingQueue` |

### Volatile versus synchronized

| | `volatile` | `synchronized` |
|---|---|---|
| Visibility | yes, write→read of the same field | yes, unlock→lock of the same monitor |
| Ordering | release/acquire around the access | release/acquire at block boundaries |
| Atomicity | single reads/writes only (including `long`/`double`) | everything inside the block |
| Blocking | never | threads wait for the monitor |
| Deadlock risk | none | possible with several locks |
| Scope | one field | any code and any number of fields |

Volatile reads are usually close to the cost of plain reads; volatile writes cost a fence. Uncontended locking is also cheap on modern JVMs. The choice should follow correctness — does one variable suffice? — not micro-benchmarks.

## VarHandle Memory Modes {#c3-varhandle}

A **`VarHandle`** (package `java.lang.invoke`, Java 9 and later) is a typed reference to a variable — an instance field, a static field or an array element — through which you choose the **memory ordering mode** of each individual access, and perform atomic operations such as compare-and-set. It replaced most uses of the unsupported `sun.misc.Unsafe` and is how `java.util.concurrent` classes are implemented internally. Where `volatile` fixes one mode for every access to a field, a `VarHandle` lets the same field be read plainly in one place and with acquire semantics in another.

### The four modes, weakest to strongest

| Mode | Methods | Guarantee |
|---|---|---|
| Plain | `get`, `set` | Same as an ordinary field access: no ordering, no visibility guarantee (and non-volatile `long`/`double` may tear) |
| Opaque | `getOpaque`, `setOpaque` | Access is atomic and really performed (not hoisted or removed); all threads see writes to *this variable* in one consistent order; no ordering of other variables |
| Release/Acquire | `setRelease`, `getAcquire` | Release: earlier accesses are not reordered after the store. Acquire: later accesses are not reordered before the load. Enough for publication |
| Volatile | `getVolatile`, `setVolatile` | Same as a `volatile` field: release/acquire plus a single total order over all volatile accesses |

Atomic read-modify-write methods — `compareAndSet`, `getAndAdd`, `getAndSet`, `getAndBitwiseOr` and others — have volatile semantics by default, with `...Acquire`, `...Release` and `...Plain` variants (for example `weakCompareAndSetPlain`, `getAndAddRelease`). `VarHandle` also offers explicit fences: `fullFence`, `acquireFence`, `releaseFence`.

Why the weaker modes exist: **opaque** suits a progress counter or stop flag where you need the read to really happen and eventually see the write, but you publish no other data with it. **Release/acquire** is the exact pattern needed for message passing (write data, then flag) and avoids the full store-load fence a volatile write needs, which is measurable on hot paths. Most code should use volatile or the atomic classes; the weaker modes are for library authors who have measured a need.

### Example

```java title="Handles.java"
import java.lang.invoke.MethodHandles;
import java.lang.invoke.VarHandle;

public class Handles {
    private int count;          // a plain field; the VarHandle chooses the memory mode per access
    private int[] payload;
    private boolean ready;

    private static final VarHandle COUNT;
    private static final VarHandle READY;
    static {
        try {
            MethodHandles.Lookup l = MethodHandles.lookup();
            COUNT = l.findVarHandle(Handles.class, "count", int.class);
            READY = l.findVarHandle(Handles.class, "ready", boolean.class);
        } catch (ReflectiveOperationException e) {
            throw new ExceptionInInitializerError(e);
        }
    }

    public static void main(String[] args) throws InterruptedException {
        Handles h = new Handles();

        Thread[] ts = new Thread[4];
        for (int i = 0; i < ts.length; i++) {
            ts[i] = new Thread(() -> {
                for (int j = 0; j < 50_000; j++) COUNT.getAndAdd(h, 1);   // atomic RMW
            });
            ts[i].start();
        }
        for (Thread t : ts) t.join();
        System.out.println("count = " + (int) COUNT.getVolatile(h));

        boolean swapped = COUNT.compareAndSet(h, 200_000, 0);
        System.out.println("CAS 200000 -> 0: " + swapped + ", now " + h.count);
        System.out.println("CAS 200000 -> 1: " + COUNT.compareAndSet(h, 200_000, 1));

        Thread consumer = new Thread(() -> {
            while (!(boolean) READY.getAcquire(h)) Thread.onSpinWait();
            System.out.println("consumer read payload length " + h.payload.length);
        });
        consumer.start();
        h.payload = new int[] {1, 2, 3};    // plain write...
        READY.setRelease(h, true);          // ...published by the release store
        consumer.join();
    }
}
```

```output
count = 200000
CAS 200000 -> 0: true, now 0
CAS 200000 -> 1: false
consumer read payload length 3
```

Walking through it:

- The handles are created once, in a static initialiser, with `MethodHandles.lookup().findVarHandle(declaringClass, fieldName, fieldType)`. They are `static final` so the JIT can treat them as constants and compile each access down to a plain machine instruction plus whatever fence the mode requires.
- `COUNT.getAndAdd(h, 1)` is an atomic increment of `h.count`, so four threads produce exactly 200,000 — unlike `volatile int` in the previous section. The field itself is not declared volatile; atomicity and ordering come from the access mode.
- `compareAndSet(h, expected, newValue)` succeeds only if the current value equals `expected`. The first succeeds and sets 0; the second fails because the value is no longer 200,000.
- The consumer spins with `getAcquire` while `main` writes `payload` with a plain store and then `ready` with `setRelease`. When the acquire read sees `true`, the release/acquire pairing guarantees the plain write to `payload` is visible. `Thread.onSpinWait()` hints to the CPU that this is a busy-wait loop.
- `VarHandle` methods are **signature-polymorphic**: their parameter and return types are taken from the call site. That is why the return of `getVolatile` is cast to `(int)` and `getAcquire` to `(boolean)`; a wrong type throws `WrongMethodTypeException` at runtime rather than failing to compile.

Mixing modes on one variable is allowed, but each access only gets its own mode's guarantees. A plain `h.count` read elsewhere in the program would still be a racy plain read.

For per-element atomic access to arrays use `MethodHandles.arrayElementVarHandle(int[].class)`, or the simpler `AtomicIntegerArray`. Older code uses `AtomicIntegerFieldUpdater` for the same purpose as field `VarHandle`s; see [[c3-field-updaters]].

## How it works internally

The JIT implements volatile and VarHandle modes by restricting its own reordering and emitting the barriers the CPU needs:

| Access | x86-64 | ARM64 |
|---|---|---|
| plain / opaque read | `mov` | `ldr` |
| acquire / volatile read | `mov` (x86 loads are already acquire) | `ldar` |
| release write | `mov` (x86 stores are already release) | `stlr` |
| volatile write | `mov` + `lock add` (full fence) | `stlr` |
| compare-and-set | `lock cmpxchg` | `casal` or an `ldaxr`/`stlxr` loop |

The table shows why release/acquire is "free" on x86 and why the volatile write's extra fence is the main cost of volatile on that platform. On ARM64, `ldar`/`stlr` together already give the sequential consistency that volatile requires. Opaque differs from plain mainly at the compiler level: the access must actually be performed each time.

## In real systems

- **Shutdown flags** in long-running workers and server loops.
- **Configuration and routing snapshots** swapped into a volatile field or `AtomicReference` on reload.
- **Lazy initialisation** of instance fields with volatile double-checked locking.
- **Metrics** written by one thread and scraped by another (single writer), or `LongAdder` for many writers.
- **Library internals**: `ConcurrentHashMap`, `FutureTask`, `AbstractQueuedSynchronizer` and `CompletableFuture` use `VarHandle` modes and CAS on volatile fields to build their guarantees. See [[c3-aqs]].

## Trade-offs and alternatives

Volatile is the lightest construct that gives cross-thread visibility and ordering: no blocking, no deadlock, near-plain read cost. Its limit is scope — one variable, no compound atomicity. Atomic classes add atomic read-modify-write on one variable at the cost of CAS retries under contention. Locks cover any invariant at the cost of blocking. Immutable snapshots make one volatile reference cover arbitrarily rich state. `VarHandle` weaker modes trade simplicity for small performance gains and belong in libraries.

## Common mistakes

**`volatile int count; count++`.** Lost updates. Use `AtomicInteger` or `LongAdder`.

**Setting the flag before the data.** `ready = true; data = x;` publishes nothing. The volatile write must come last.

**Expecting a volatile reference to protect the object's contents.** `volatile Map map` makes the reference visible; mutating the `HashMap` later is still a race.

**Two volatiles for one invariant.** `volatile int low, high` with "`low <= high`" can be observed broken between two writes. Use one immutable object or a lock.

**Spinning on a volatile instead of blocking.** Busy-waiting burns a core. Use a latch, queue or condition unless the wait is known to be extremely short.

**Believing volatile "flushes main memory" for everything.** Only threads that read the same volatile get the guarantee.

## Interview perspective

**"What does volatile do?"** Visibility and ordering for one field: a volatile write happens-before subsequent reads of it; release on write, acquire on read; no caching in registers; atomic `long`/`double`.

**"Is `volatile int i; i++` thread-safe?"** No — read-modify-write. Give the timeline and `AtomicInteger`. Bonus: safe if only one thread writes.

**"volatile vs synchronized vs AtomicInteger?"** Volatile: visibility only. Atomic: plus atomic RMW on one variable. Synchronized: atomicity over any code, with blocking.

**"Why does DCL need volatile?"** Fast-path readers take no lock; only the volatile read gives them an edge to the construction.

**"What are VarHandle access modes?"** Plain, opaque, release/acquire, volatile; plus CAS and atomic RMW. Release/acquire is enough for message passing and avoids the volatile store's full fence.

## Practice

1. Write a `Worker` with a volatile stop flag and a `stop()` method; then explain what changes if the worker blocks in `queue.take()` and how interruption fixes it.
2. Find the bug: `volatile boolean initialised; Map<String, String> cache;` where `init()` sets `initialised = true` and then fills `cache`. Fix it.
3. Replace `volatile int maxSeen; void observe(int v) { if (v > maxSeen) maxSeen = v; }` with a correct version two ways (`AtomicInteger.accumulateAndGet`, and `synchronized`).
4. Rewrite the `Handles` consumer to use opaque mode. Explain why the payload read is no longer guaranteed.
5. Decide for each: hit counter in a web server; feature-flag snapshot; current leader id written only by the election thread; pair of `(start, end)` timestamps.

```quiz
Q: Four threads each run `hits++` 50,000 times on `static volatile int hits`. What is guaranteed about the final value?
- [ ] It is exactly 200,000, because volatile writes are visible to all threads
- [x] It is at most 200,000 and often less, because ++ is a read, an add and a write that other threads can interleave
- [ ] It is exactly 50,000, because each thread sees only its own writes
- [ ] The program throws because volatile fields cannot be incremented
> Volatile makes each read and write visible and ordered, but two threads can still read the same value and both write value + 1. Atomic classes or a lock make the whole increment one indivisible step.
```

```quiz
Q: A producer writes `data = x;` and then `ready = true;` (only `ready` is volatile). Which change breaks the guarantee that a consumer seeing `ready == true` also sees `data`?
- [ ] Making `data` volatile too
- [x] Swapping the two statements so `ready = true` comes first
- [ ] Running on an ARM CPU instead of x86
- [ ] Reading `ready` in a loop
> The guarantee covers writes made before the volatile write. If `ready` is written first, `data` is written after the release and has no happens-before edge to the consumer.
```

```quiz
Q: When is release/acquire mode on a VarHandle enough instead of volatile mode?
- [ ] Never; they are identical
- [ ] When several threads increment the same counter
- [x] For one-way message passing: write data, then setRelease a flag that the reader reads with getAcquire
- [ ] When you need all threads to agree on the order of writes to two different flags
> Release/acquire carries earlier writes to a reader that sees the flag, which is all publication needs. Volatile mode adds a single total order over all volatile accesses, needed for patterns like store buffering across two variables.
```

## Quick revision {#quick-revision}

- `volatile` field: every access is a synchronisation action. Write happens-before subsequent reads of the same field.
- Visibility: no register caching or hoisting; reads see the latest write. Without it a spin loop may never stop.
- Ordering: write = release (earlier accesses stay before), read = acquire (later accesses stay after); volatiles are sequentially consistent among themselves.
- Publish by writing data first, volatile flag or reference last.
- Volatile `long`/`double` are never torn.
- Not atomic for `++`, check-then-act, `max = max(...)`: use `Atomic*`, `LongAdder`, locks.
- Exception: a single writer may read-modify-write safely.
- Good uses: flags, immutable-snapshot publication, DCL instance field, single-writer state, cheap-read/locked-write.
- Volatile reference does not protect the referenced object's later mutations; volatile array does not make elements volatile.
- `VarHandle` (Java 9+): plain < opaque < release/acquire < volatile; CAS and `getAndAdd` have volatile semantics by default; handles are `static final`, calls are signature-polymorphic.
- x86: volatile write costs a full fence; reads are ordinary loads. ARM64: `ldar`/`stlr`.

## Key takeaways {#key-takeaways}

- Volatile gives one field visibility and release/acquire ordering, with no locking and no blocking.
- A volatile write carries every earlier write with it to any thread that reads that value, so write the data first and the flag last.
- Volatile never makes a read-modify-write atomic; use atomic classes, `LongAdder` or a lock whenever the new value depends on the old one and several threads write.
- Reach for volatile for flags, published immutable snapshots, lazily initialised references and single-writer state — and for nothing that spans several variables.
- `VarHandle` exposes the same machinery mode by mode; most code should stay with volatile and the atomic classes.
