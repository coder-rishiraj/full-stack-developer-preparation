---
summary: A race condition is a bug whose appearance depends on how threads happen to interleave. You will learn to see the gaps inside operations that look like one step, to protect invariants with critical sections, to publish objects safely to other threads, and to sidestep the whole problem with immutable snapshots.
difficulty: intermediate
minutes: 60
objectives:
  - Explain why count++ and "if absent, then put" fail under concurrency, using an interleaving timeline
  - Distinguish atomicity, visibility and ordering, and name which tool fixes which
  - Identify the invariant a critical section protects and size the section to cover it
  - Publish an object to other threads using one of the safe-publication idioms
  - Design shared state as immutable snapshots swapped through a single atomic reference
  - Compare a race condition with a data race in Java Memory Model terms
---

## Introduction

Here is a Java method that looks too simple to be wrong:

```java title="Counter.java"
class Counter {
    private int count;

    void increment() {
        count++;
    }

    int get() {
        return count;
    }
}
```

Call `increment()` two hundred thousand times from one thread and `get()` returns 200,000. Call it a hundred thousand times from each of two threads and you get a number somewhere below 200,000 — and a different one each run. Nothing threw an exception, no log line appeared, and the code passed every single-threaded test. Some increments simply vanished.

That is a **race condition**: a bug where the correctness of the result depends on the relative timing of threads, so that some interleavings give the right answer and others do not. The name comes from the picture of two threads "racing" to the same piece of state; whichever arrives in the wrong order corrupts it.

Race conditions matter more than most bugs for three reasons. They are **rare**: the bad interleaving might need two threads to touch the same field within the same few nanoseconds, so it appears once in a million requests. They are **load-dependent**: they hide on a developer laptop and appear in production under real traffic or on a CI server with more cores. And they are **silent**: the usual result is wrong data — a balance off by one transfer, a duplicate order, two copies of a singleton — rather than a crash that points at the cause.

This lesson teaches you to see races before they happen. You will learn the three separate properties a concurrent operation needs ([[c3-atomicity-visibility-ordering|atomicity, visibility and ordering]]), the two code shapes behind most races ([[c3-check-then-act|check-then-act and read-modify-write]]), how to protect multi-field rules with [[c3-critical-section|critical sections]], how to hand an object to another thread without it being seen half-built ([[c3-safe-publication|safe publication]]), and how [[c3-immutable-state|immutable snapshots]] remove most of the problem.

## Before you start

- **Threads and their lifecycle** — what `start()`, `join()` and the scheduler do. See [[c3-thread-lifecycle]].
- **Shared mutable state** — which variables two threads can reach at the same time (instance fields of shared objects, static fields, shared collections). See [[c3-shared-mutable-state]] and [[c3-thread-safety]].
- **Basic `synchronized`** — that a `synchronized` method lets only one thread at a time hold an object's lock. The full rules are in [[c3-synchronized]], but this lesson explains what you need.

## The intuition

Imagine a shared whiteboard showing the number of visitors to a museum, and two guards at two doors. Each time someone enters, a guard walks to the board, reads the number, works out the number plus one in their head, wipes the board and writes the new number.

If the guards take turns, the count is perfect. Now suppose both see a visitor at the same moment. Guard A reads "41". Before A writes, guard B also reads "41". A writes "42". B, who also computed 42, writes "42". Two people entered; the board went up by one. Neither guard did anything wrong by their own rules. The bug lives in the *gap* between reading and writing, a gap each guard assumed nobody else would use.

Every race condition has that shape: an operation that its author thought of as one step is really several steps, and another thread can act in between. The fixes all work by closing the gap — by making the steps indivisible (a lock on the whiteboard), by giving each guard their own tally (no sharing), or by never erasing anything and instead swapping in a whole new board (immutability).

The analogy stops working at one point, and it is the subject of the next section. The guards can see the board. Threads on real hardware may not even see each other's writes in time, or in order, unless the code asks for it.

## Atomicity, Visibility & Ordering {#c3-atomicity-visibility-ordering}

When several threads share a variable, three separate things can go wrong, and each needs to be guaranteed separately. Beginners often treat "thread-safe" as one property; experienced engineers ask three questions about every shared access: *Is it atomic? Is it visible? Is it ordered?* Mixing them up is the source of the most common mistakes, such as believing that `volatile` makes `count++` safe.

### Atomicity

An operation is **atomic** if no other thread can observe it half-done or act in the middle of it. It either has happened completely or not at all, from every other thread's point of view.

`count++` is not atomic. The Java compiler turns it into separate bytecode instructions. For an instance field the bytecode is:

```text
aload_0          // push 'this'
dup
getfield count   // 1. read the current value
iconst_1
iadd             // 2. add one
putfield count   // 3. write the result back
```

A thread can be paused, or simply run in parallel on another core, between `getfield` and `putfield`. Here is the lost update from the introduction as a timeline. Time runs down the table.

| Step | Thread A | Thread B | `count` in memory |
|---|---|---|---|
| 1 | reads `count` → 41 | | 41 |
| 2 | | reads `count` → 41 | 41 |
| 3 | computes 42 | computes 42 | 41 |
| 4 | writes 42 | | 42 |
| 5 | | writes 42 | 42 |

Two increments, one effect. The program below runs exactly this race at scale and puts an atomic alternative next to it.

```java title="LostUpdate.java"
import java.util.concurrent.atomic.AtomicInteger;

public class LostUpdate {
    static int plain = 0;
    static final AtomicInteger atomic = new AtomicInteger();

    public static void main(String[] args) throws InterruptedException {
        Runnable work = () -> {
            for (int i = 0; i < 100_000; i++) {
                plain++;                   // read, add, write: three steps
                atomic.incrementAndGet();  // one indivisible step
            }
        };
        Thread a = new Thread(work);
        Thread b = new Thread(work);
        a.start(); b.start();
        a.join();  b.join();   // join makes both threads' writes visible here
        System.out.println("expected: 200000");
        System.out.println("plain:    " + plain);
        System.out.println("atomic:   " + atomic.get());
    }
}
```

```output
expected: 200000
plain:    181951
atomic:   200000
```

The `plain` line is from one real run on a multi-core machine; a second run printed 196476. Your number will differ and may occasionally even be 200000, which is exactly why races escape testing. The `atomic` line is always 200000, because `incrementAndGet` performs the read, add and write as one hardware-level atomic instruction (a compare-and-swap loop or an atomic add, depending on the CPU). See [[c3-atomics]] for how.

Java guarantees that a few individual operations are atomic: reads and writes of references and of every primitive type except `long` and `double`. For non-volatile `long` and `double`, the Java Language Specification (JLS §17.7) allows a 64-bit write to be split into two 32-bit halves, so another thread could read a "torn" value made of half the old and half the new number. Modern 64-bit JVMs do not tear in practice, but the specification permits it; declaring the field `volatile` removes the permission. None of this makes *compound* operations atomic. A single write is atomic; read-then-write never is unless you make it so.

### Visibility

**Visibility** is whether a write made by one thread is guaranteed to be seen by a read in another thread. It sounds automatic — there is one variable, so of course everyone sees the latest value — but it is not.

The Just-In-Time (JIT) compiler is allowed to keep a field's value in a CPU register instead of reading memory each time, as long as the single thread running that code cannot tell the difference. CPUs buffer writes before they reach the shared cache. So a thread spinning on a plain boolean flag may never see another thread set it:

```java title="Spin.java"
static boolean running = true;   // plain field

// Thread 1                     // Thread 2
while (running) { }             running = false;
```

Running this kind of loop on OpenJDK 26, the worker never stopped: the JIT compiled `while (running)` into the equivalent of `if (running) while (true)`, because nothing in the loop body could legally change `running` from the worker's point of view. The fix — declaring the field `volatile` — is covered in [[c3-volatile]].

Visibility is not "eventually it shows up". Without a synchronising action between the threads, the Java Memory Model gives **no guarantee that the reader ever sees the write**.

### Ordering

**Ordering** is whether other threads see a thread's writes in the order the code wrote them. Within one thread, the program always behaves *as if* statements ran in source order — that is the "as-if-serial" rule. But the compiler and the CPU may reorder independent memory operations when no single thread could notice, and a second thread *can* notice.

```java title="Publish.java"
int data;
boolean ready;

// Writer thread                 // Reader thread
data = 42;                       if (ready) {
ready = true;                        System.out.println(data);   // may print 0
                                 }
```

The writer's two stores are independent, so either can become visible first. The reader may see `ready == true` and still read `data == 0`. Reordering at the compiler and CPU level is explained in detail in [[c3-reordering]].

### One tool per property — or one tool for all three

| Need | Plain field | `volatile` | `synchronized` / `Lock` | `Atomic*` |
|---|---|---|---|---|
| Atomic single read or write | yes (except non-volatile `long`/`double`) | yes | yes | yes |
| Atomic compound action (`++`, check-then-act) | no | no | yes, for code inside the lock | yes, for that one variable's methods |
| Visibility to other threads | no guarantee | yes | yes, between threads using the same lock | yes |
| Ordering of surrounding writes | no guarantee | yes (release/acquire) | yes | yes |

The table shows why `volatile` fixes the flag and the publication example but not the counter: it provides visibility and ordering, and atomicity for single reads and writes only. A lock provides all three for everything inside it, which is why it is the general-purpose answer. The precise rules that make these guarantees hold are the **happens-before** relation of the [[c3-jmm]]. For this lesson, one sentence is enough: if one action *happens-before* another, the second is guaranteed to see the effects of the first, and unlocking a lock, writing a `volatile`, starting a thread and joining a thread all create happens-before edges.

## Check-Then-Act & Read-Modify-Write {#c3-check-then-act}

Almost every race condition you will meet in real code is one of two shapes. Learning to recognise them on sight is the most practical skill in this lesson.

**Read-modify-write** means reading a shared value, computing a new value from it, and writing that back: `count++`, `balance = balance - amount`, `list = append(list, x)`, `max = Math.max(max, v)`. The race is the lost update you have already seen: two threads read the same old value, and the second write erases the first.

**Check-then-act** means testing a condition on shared state and then acting on the assumption that the condition still holds: "if the key is absent, insert it"; "if the file does not exist, create it"; "if the seat is free, book it"; "if `instance` is null, construct it". The race is that the condition can stop being true between the check and the act. The check result is a **stale observation** the moment it is made.

### A check-then-act race you can watch

The program below has eight threads all asking a cache for the same key. Each thread checks whether the key is present and, if not, loads the value (a slow call — think database query) and stores it.

```java title="CheckThenAct.java"
import java.util.Map;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

public class CheckThenAct {
    static final AtomicInteger loads = new AtomicInteger();

    static String load(String key) {
        loads.incrementAndGet();
        try { Thread.sleep(50); } catch (InterruptedException e) { }  // a slow lookup
        return key.toUpperCase();
    }

    static void run(String label, Map<String, String> cache, boolean atomic)
            throws InterruptedException {
        loads.set(0);
        CountDownLatch go = new CountDownLatch(1);
        try (ExecutorService pool = Executors.newFixedThreadPool(8)) {
            for (int i = 0; i < 8; i++) {
                pool.submit(() -> {
                    go.await();
                    if (atomic) {
                        cache.computeIfAbsent("user:42", CheckThenAct::load);
                    } else if (!cache.containsKey("user:42")) {     // check
                        cache.put("user:42", load("user:42"));      // act
                    }
                    return null;
                });
            }
            go.countDown();   // release all eight threads at once
        }                     // close() waits for every task to finish
        System.out.println(label + " loads = " + loads.get());
    }

    public static void main(String[] args) throws InterruptedException {
        run("check-then-act   ", new ConcurrentHashMap<>(), false);
        run("computeIfAbsent  ", new ConcurrentHashMap<>(), true);
    }
}
```

```output
check-then-act    loads = 8
computeIfAbsent   loads = 1
```

Walk through what happens. The `CountDownLatch` holds all eight tasks at the starting line, then `countDown()` releases them together. In the first run, all eight call `containsKey` within microseconds of each other. All eight see `false`, because nobody has finished the 50 ms load yet. All eight load, all eight `put`. The value is the same each time, so the map looks fine afterwards — the bug shows only as eight database calls instead of one. If `load` had side effects (charging a card, sending an email, allocating an ID), you would have eight of those.

The count of 8 depends on timing; the deliberate 50 ms sleep makes the window wide enough that every thread falls in it on every run. Without the sleep the race would still exist, just less often.

The important observation: **the map was a `ConcurrentHashMap`, and it still raced**. Each individual call — `containsKey`, `put` — is thread-safe. The *sequence* of two thread-safe calls is not. Thread-safe building blocks do not compose into thread-safe operations automatically.

In the second run, `computeIfAbsent` performs the check and the insert as one atomic operation inside the map. `ConcurrentHashMap` locks the hash bin for that key while the mapping function runs, so the other seven threads wait and then find the value present. Exactly one load.

### The fixes, by shape

| Race | Broken code | Atomic replacement |
|---|---|---|
| Counter | `count++` | `AtomicInteger.incrementAndGet()`, `LongAdder.increment()` for hot counters ([[c3-longadder]]) |
| Running maximum | `if (v > max) max = v;` | `AtomicInteger.accumulateAndGet(v, Math::max)` |
| Insert if absent | `if (!m.containsKey(k)) m.put(k, v);` | `m.putIfAbsent(k, v)` or `m.computeIfAbsent(k, f)` |
| Update an entry | `m.put(k, m.get(k) + 1);` | `m.merge(k, 1, Integer::sum)` or `m.compute(k, ...)` |
| Replace only if unchanged | `if (ref == old) ref = next;` | `AtomicReference.compareAndSet(old, next)` ([[c3-cas]]) |
| Anything spanning several variables | — | a lock around the whole sequence (next section) |

The general principle is to **push the check and the act into a single operation owned by whatever holds the state** — the map, the atomic variable, the database (`INSERT ... ON CONFLICT DO NOTHING`, a unique constraint, a conditional `UPDATE ... WHERE version = ?`). Code outside the state's owner can only ever make a stale check. The concurrent map's atomic methods are covered in [[c3-chm-atomic-operations]].

> [!WARNING] Check-then-act is not only about memory
> The same race appears across processes: two service instances both checking "does this username exist?" in the database and both inserting. Locks inside one JVM cannot fix that. The fix is again to let the owner decide atomically — here, a unique index, so the second insert fails.

### Lazy initialisation is check-then-act

```java title="LazyRace.java"
private ExpensiveClient client;

ExpensiveClient client() {
    if (client == null) {             // check
        client = new ExpensiveClient(); // act
    }
    return client;
}
```

Two threads can both see `null` and both construct a client; worse, without synchronisation the second thread might see a reference to a client whose fields are not yet visible (a [[c3-safe-publication|publication]] problem). Correct lazy-initialisation patterns — a synchronized method, the holder-class idiom, and [[c3-double-checked-locking]] — are compared in the Java Memory Model lesson.

## Critical Sections & Invariants {#c3-critical-section}

A **critical section** is a stretch of code that must not run concurrently with certain other code, because while it runs, shared state is temporarily inconsistent. The word that explains *which* code needs protecting, and how much, is **invariant**.

An **invariant** is a rule about your data that should always be true when no operation is in progress. "The sum of checking and savings equals the customer's total money." "`size` equals the number of non-null slots in `items`." "`lower <= upper`." "A seat belongs to at most one booking."

Almost every update that touches more than one variable breaks the invariant temporarily. Moving money from checking to savings means subtracting from one and then adding to the other; between the two statements the money exists nowhere. That is fine in a single thread, because nobody can look at the data in the middle. With threads, somebody can. The job of a critical section is to make the in-between states **invisible**: every thread that reads or writes the related variables must do so under the same lock, so no thread can see — or act on — a broken invariant.

```java title="Transfer.java"
import java.util.concurrent.*;

public class Transfer {
    // Invariant: checking + savings == 1_000, whenever no transfer is in progress.
    private int checking = 1_000;
    private int savings = 0;

    synchronized void moveToSavings(int amount) {
        if (checking < amount) return;   // check and act inside one critical section
        checking -= amount;              // invariant broken here...
        savings += amount;               // ...and restored here
    }

    synchronized void moveToChecking(int amount) {
        if (savings < amount) return;
        savings -= amount;
        checking += amount;
    }

    synchronized int total() { return checking + savings; }

    public static void main(String[] args) throws InterruptedException {
        Transfer acct = new Transfer();
        int[] badTotals = {0};
        try (ExecutorService pool = Executors.newFixedThreadPool(3)) {
            pool.submit(() -> { for (int i = 0; i < 1_000_000; i++) acct.moveToSavings(7); });
            pool.submit(() -> { for (int i = 0; i < 1_000_000; i++) acct.moveToChecking(7); });
            pool.submit(() -> {
                for (int i = 0; i < 1_000_000; i++) if (acct.total() != 1_000) badTotals[0]++;
            });
        }
        System.out.println("final total: " + acct.total());
        System.out.println("bad totals observed: " + badTotals[0]);
    }
}
```

```output
final total: 1000
bad totals observed: 0
```

Two writer threads move money back and forth a million times each while a third thread audits the total a million times. Because all three methods are `synchronized` on the same object, the auditor can never run between a subtraction and its matching addition, and the writers can never interleave their read-modify-write steps. (`badTotals` is written only by the auditor thread and read by `main` after `close()` has waited for all tasks, so it needs no lock of its own.)

Now consider what happens if you remove `synchronized` from only `total()`. The writers still exclude each other, so the final total is still 1000. But the auditor can read `checking` after a subtraction and `savings` before the addition, and report 993. That is the meaning of the rule **every access to the variables of an invariant, reads included, must hold the lock that guards it**. Locking only the writers is one of the most common mistakes in reviewed code. Remove `synchronized` from the writers too and you get lost updates as well, and the final total drifts away from 1000.

### Sizing a critical section

A critical section must be **big enough** to cover every step from the moment you read the state you rely on until the moment the invariant is restored. Putting the check (`checking < amount`) inside the lock is what makes the overdraft rule hold; if the check ran before `synchronized`, two threads could both pass it and overdraw the account.

It should also be **no bigger than necessary**. Code inside the lock runs one thread at a time, so slow work there — network calls, disk I/O, logging to a remote sink, calling unknown code such as listeners — serialises all threads and invites deadlock if that code takes other locks. Compute what you can before entering, do the minimal read-check-write inside, and act on the result after leaving.

### One invariant, one lock

Two rules follow from thinking in invariants:

1. **All variables that participate in one invariant must be guarded by the same lock.** Making `checking` and `savings` two separate `AtomicInteger`s does not help: each update is atomic, but the pair is not, and a reader can still see money in neither account.
2. **Document which lock guards which state.** A comment such as `// guarded by this` (or the `@GuardedBy("this")` annotation from the JCIP or Error Prone libraries) lets reviewers check that every access holds it.

When state spans objects — two different accounts — you need either one lock for both or several locks taken in a consistent order to avoid deadlock; see [[c3-lock-ordering]] and [[c3-deadlocks]].

## Safe Publication {#c3-safe-publication}

**Publishing** an object means making it reachable by code running in another thread: storing it in a shared field, putting it into a shared collection, passing it to an executor, returning it from a method another thread calls. **Safe publication** means doing so in a way that guarantees the other thread sees the object *fully constructed* — all the field values the constructor wrote — rather than a partially built or default-valued version.

This feels like it cannot go wrong. The constructor finishes before the reference is assigned, so how could anyone see the object before it is ready? The answer is the ordering problem from earlier. Creating an object involves writes to its fields and then a write of its reference to the shared variable. Those are independent memory writes, and without synchronisation another thread may see the reference write before the field writes.

```java title="UnsafePublication.java"
class Holder {
    private int n;
    Holder(int n) { this.n = n; }

    void assertSanity() {
        if (n != n) throw new AssertionError("n changed between two reads");
    }
}

class Publisher {
    public Holder holder;                       // plain, non-final, non-volatile

    void initialize() { holder = new Holder(42); }
}
```

This example comes from *Java Concurrency in Practice* (Goetz et al.). If one thread calls `initialize()` and another calls `publisher.holder.assertSanity()`, the Java Memory Model permits the second thread to read `n` as `0` (the default) the first time and `42` the second, and throw. It also permits seeing `holder` as `null` long after it was assigned. You are unlikely to reproduce the `AssertionError` on a given machine, but code that relies on "unlikely" fails when the JIT, CPU or JVM version changes.

### The safe-publication idioms

An object is safely published if both the reference *and* the object's state become visible to the other thread at the same time. The ways to achieve that are:

1. **Initialise it from a static initialiser.** `static final Config CONFIG = new Config();` — the JVM runs class initialisation under an internal lock, and every thread that uses the class synchronises with its completion.
2. **Store the reference in a `volatile` field or an `AtomicReference`.** The volatile write happens after the constructor's writes in program order, and a reader that sees the reference through a volatile read sees everything before it.
3. **Store the reference in a `final` field of a properly constructed object.** Final fields have special guarantees, described below.
4. **Store the reference in a field guarded by a lock**, with both writer and reader holding that lock.
5. **Hand it over through a thread-safe container** whose documentation promises a happens-before edge: putting into a `ConcurrentHashMap`, `BlockingQueue` or `CopyOnWriteArrayList`, submitting a task to an `ExecutorService`, completing a `Future` or `CompletableFuture`. The `java.util.concurrent` package documentation lists these "memory consistency effects".

Starting a thread also publishes everything the starting thread wrote before `start()`, which is why passing an object to a `new Thread(...)` constructor and then starting it is safe.

### Final fields and immutability

The JMM gives `final` fields a guarantee no other field has (JLS §17.5): once a constructor finishes, any thread that obtains a reference to the object — even through a data race — sees the final fields with the values the constructor assigned, along with the contents of any objects reachable through those final fields *as they were at the end of the constructor*. This is why truly immutable objects (all fields final, state never changed after construction) can be shared freely without any synchronisation; `String` and `Integer` rely on it.

The guarantee has one condition: the object must be **properly constructed**, meaning `this` does not **escape** during construction. If the constructor registers `this` as a listener, starts a thread that uses `this`, or stores `this` in a static field, another thread can reach the object before the constructor finishes and see its final fields unset. The rule: **never let `this` escape from a constructor**. If an object needs to register itself, use a static factory method that constructs first and registers afterwards.

Final fields guarantee a consistent snapshot of the object; they do not guarantee that a reader sees the *reference* promptly. A reader that obtains the reference through a race may still see `null` or an older object. The full rules are in [[c3-final-field-semantics]].

### Effectively immutable objects

An object whose fields are not declared `final` but which nobody modifies after publication is called **effectively immutable**. It is safe to use without locks *only if it was safely published*. A `Date` or a `java.util.HashMap` filled once at startup, put into a `ConcurrentHashMap`, and only read afterwards is safe; the same map assigned to a plain static field from a background thread is not.

> [!NOTE] Publication versus later changes
> Safe publication only covers the state at the moment of publishing. If the object is mutable and is changed later, every access after that needs its own synchronisation. Safe publication is enough on its own for immutable and effectively immutable objects only.

## Immutable Snapshots {#c3-immutable-state}

The easiest race to fix is the one that cannot happen. A race needs shared **mutable** state; take away the mutation and there is nothing to race on. An **immutable snapshot** is an object that represents the complete state of something at one moment — a configuration, a routing table, a price list — and never changes once built. To "change" the state, you build a new snapshot and replace the reference to the old one in a single atomic step.

This gives you four properties at once:

- **Readers never lock and never see half-updated state.** A reader takes one reference and then works with an object that cannot change under it, so every value it reads is consistent with every other.
- **Invariants are checked once**, in the constructor. If the constructor rejects bad input, no broken snapshot ever exists.
- **The update is a single reference swap**, so atomicity comes down to one variable — the easiest kind.
- **Old readers keep a consistent view.** A request that started on version 1 finishes on version 1, even if version 2 arrives meanwhile.

```java title="Snapshot.java"
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

public class Snapshot {
    // An immutable snapshot: every field is final and the list cannot be modified.
    record Routing(int version, List<String> backends) {
        Routing {
            backends = List.copyOf(backends);   // defensive, unmodifiable copy
        }
        Routing withBackend(String b) {
            var next = new java.util.ArrayList<>(backends);
            next.add(b);
            return new Routing(version + 1, next);
        }
    }

    static final AtomicReference<Routing> current =
            new AtomicReference<>(new Routing(1, List.of("10.0.0.1")));

    public static void main(String[] args) throws InterruptedException {
        Routing seenByReader = current.get();          // a reader grabs a snapshot

        Thread[] writers = new Thread[4];
        for (int i = 0; i < writers.length; i++) {
            String ip = "10.0.1." + i;
            writers[i] = new Thread(() -> current.updateAndGet(r -> r.withBackend(ip)));
            writers[i].start();
        }
        for (Thread w : writers) w.join();

        System.out.println("reader still sees: " + seenByReader);
        System.out.println("latest version:    " + current.get().version());
        System.out.println("latest size:       " + current.get().backends().size());
        try {
            current.get().backends().add("evil");
        } catch (UnsupportedOperationException e) {
            System.out.println("mutation rejected: " + e.getClass().getSimpleName());
        }
    }
}
```

```output
reader still sees: Routing[version=1, backends=[10.0.0.1]]
latest version:    5
latest size:       5
mutation rejected: UnsupportedOperationException
```

Step by step:

- `Routing` is a **record** ([[c1-records]]), so its fields are `private final`. The compact constructor replaces the incoming list with `List.copyOf`, which produces an unmodifiable list. This matters: a final field holding a mutable `ArrayList` would make the *reference* immutable but not the contents, and a caller who kept the original list could still change it. Deep immutability needs every reachable object to be immutable too — see [[c1-immutability]].
- `withBackend` never changes `this`. It returns a new `Routing` with the version bumped.
- `current.updateAndGet(f)` reads the current snapshot, applies `f` to build a new one, and installs it with `compareAndSet`. If another writer swapped in a different snapshot in the meantime, the compare fails and `updateAndGet` calls `f` again on the newer value. That retry is why four concurrent writers produce version 5 with five backends — no update is lost — and why the function passed to `updateAndGet` must have no side effects: it may run more than once.
- The reader that grabbed version 1 before the writers ran still holds version 1, unchanged.
- `AtomicReference` also provides safe publication: its `set` and `compareAndSet` have volatile-write semantics, so a reader who sees a snapshot also sees all of its fields.

The order of the writers varies between runs, so the order of the four `10.0.1.x` entries in the final list varies; the version and size do not.

### When snapshots fit, and when they do not

Snapshots work best when reads vastly outnumber writes and the state is small to moderate: configuration, feature flags, routing and service-discovery tables, cached reference data, the current set of subscribers. `CopyOnWriteArrayList` ([[c3-copyonwritearraylist]]) is the same idea packaged as a list.

They work poorly when writes are frequent and the state is large: copying a 100,000-entry map to change one entry, thousands of times a second, creates a lot of garbage and many `updateAndGet` retries under contention. For that, use a concurrent data structure such as `ConcurrentHashMap`, or a lock. Snapshots also cannot express "update two separate snapshots atomically" — if two pieces of state must change together, put them in the same snapshot.

## How it works internally

Three layers decide whether a race shows up and what it looks like.

**The compiler.** `javac` turns `count++` on a field into `getfield`/`iadd`/`putfield`. The JIT then compiles hot bytecode to machine code and is allowed, for plain fields, to keep values in registers, merge repeated reads into one, sink writes out of loops, and reorder independent loads and stores. That is how `while (running)` became an infinite loop. The JIT is not allowed to do these things across `synchronized` boundaries, `volatile` accesses or atomic operations in ways that would break their guarantees.

**The CPU.** Each core has store buffers and caches. Cache coherence protocols (such as MESI) keep caches agreeing on a single value per location eventually, but a write can sit in a store buffer before reaching the cache, and loads can be satisfied out of order. x86 allows a later load to pass an earlier store to a different address; ARM (including Apple silicon and AWS Graviton) allows much more reordering. Code with a race may therefore behave differently on a laptop with an ARM CPU than on an x86 server.

**The Java Memory Model.** The JMM sits above both and defines which outcomes a Java program may produce, independently of hardware. It defines a **data race** precisely: two accesses to the same variable from different threads, at least one a write, not ordered by happens-before. For programs with no data races, the JMM guarantees **sequential consistency** — every execution looks like some interleaving of the threads' statements in program order ([[c3-sequential-consistency]]). For programs with data races, surprising results such as `ready == true` with `data == 0` are allowed. Locks, volatiles and atomics compile to the memory barriers each CPU needs to keep the JMM's promise.

### Race condition versus data race

These terms are related but not the same, and interviewers like the distinction.

- A **data race** is a JMM-level fact about memory accesses: conflicting, unordered accesses to one variable.
- A **race condition** is a correctness bug: the program's result depends on timing.

The check-then-act example on `ConcurrentHashMap` was a race condition with *no* data race — every access went through a thread-safe map. Conversely, `String.hashCode()` deliberately has a data race on its cached `hash` field without being a race condition: every thread that computes the hash computes the same value, and `int` writes are atomic, so the worst case is computing it twice. Benign data races like that are a technique for JDK authors; in application code, assume every data race is a bug.

## In real systems

**Spring singletons.** A Spring `@Service` or `@Controller` is a single instance shared by every request thread. A mutable instance field on it — a counter, a "last request" field, a `SimpleDateFormat` — is shared mutable state hit concurrently by every request. Keep such beans stateless, or use thread-safe types.

**Caches.** `if (cache.get(k) == null) cache.put(k, load(k))` causes a "cache stampede": many requests for a missing key all hit the database at once. `computeIfAbsent`, or caches such as Caffeine that load each key once, fix it inside one JVM; distributed caches need a lock or "single flight" in the cache layer.

**Databases.** Read-modify-write through an ORM — load the entity, change a field in Java, save it — loses updates when two requests do it concurrently. The fixes are the same ideas in SQL: a single atomic statement (`UPDATE account SET balance = balance - ? WHERE id = ? AND balance >= ?`), optimistic locking with a version column (the database's compare-and-set), or `SELECT ... FOR UPDATE`.

**Configuration reload.** Services that reload configuration without restarting usually build a new immutable config object and swap it into a volatile field or `AtomicReference`, so in-flight requests keep a consistent view.

**Iteration during modification.** Iterating a plain `ArrayList` or `HashMap` while another thread modifies it may throw `ConcurrentModificationException`, but the check is best-effort: it can also silently skip or repeat elements, or (in old `HashMap` versions) corrupt the structure. Seeing the exception is luck, not protection.

**Testing.** Races are found by stress tests run many times on many cores, by tools that explore interleavings such as [[c3-jcstress]] and [[c3-lincheck]], and above all by code review that asks "what state is shared, what invariant covers it, and which lock or atomic guards it?". See [[c3-concurrency-testing]].

## Trade-offs and alternatives

| Approach | Strength | Cost | Use when |
|---|---|---|---|
| Don't share ([[c3-thread-confinement]]) | No synchronisation at all | State must be split per thread or per request | Request-scoped data, per-thread buffers |
| Immutable snapshots | Lock-free reads, consistent views | Copy cost on every write | Read-mostly state, config, routing |
| Atomic variables | Fast single-variable updates, no blocking | One variable only; retries under heavy contention | Counters, flags, single references |
| Concurrent collections | Atomic per-key operations, scalable | Multi-key operations are not atomic | Shared maps, queues, caches |
| Locks | Protect any invariant over any number of variables | Contention, risk of deadlock, blocking | Multi-field invariants, complex updates |
| Single-writer / actor / event loop | One thread owns state; others send messages | Queueing latency, more design work | High-contention state, ordered processing |

The choice usually goes in that order: first ask whether the state needs to be shared at all, then whether it needs to be mutable, and only then pick the narrowest coordination tool that covers the invariant. Adding `synchronized` everywhere "to be safe" costs throughput, can create deadlocks, and often still misses the real invariant because the locks are on the wrong objects.

## Common mistakes

**Believing `volatile` makes `count++` safe.** `volatile` gives visibility and ordering, not atomicity of read-modify-write. Use `AtomicInteger`, `LongAdder` or a lock. See [[c3-volatile-not-atomic]].

**Locking writers but not readers.** A reader without the lock can see a broken invariant and has no visibility guarantee for the writers' changes. Guard reads with the same lock, or make the readable state a single immutable snapshot.

**Composing thread-safe calls and expecting a thread-safe result.** `if (!map.containsKey(k)) map.put(k, v)` on a `ConcurrentHashMap`, or `if (!list.contains(x)) list.add(x)` on a `Collections.synchronizedList`, is still check-then-act. Use the collection's atomic methods or hold the collection's lock across the whole sequence.

**Using different locks for related state.** Two `synchronized` methods on different objects, or `synchronized (this)` in one method and `synchronized (lock)` in another, do not exclude each other. One invariant needs one lock.

**Letting `this` escape from a constructor.** Registering a listener or starting a thread inside a constructor exposes a partly built object, defeating even `final` field guarantees.

**Treating "it passed the test" as evidence.** A race-free run proves only that one interleaving worked. Reason about all interleavings, and stress-test on multiple cores.

**Making the snapshot's fields final but its contents mutable.** A `final List<String>` holding an `ArrayList` is not immutable. Copy into unmodifiable collections.

## Interview perspective

**"What is a race condition? Give an example."** Define it as correctness depending on thread interleaving, then show the lost update with a timeline: both threads read 41, both write 42. Strong answers name the gap between read and write and propose `AtomicInteger` or a lock.

**"Is `count++` thread-safe? What if `count` is volatile?"** No in both cases. Explain the three bytecode steps and that `volatile` provides visibility, not atomicity. Mention `LongAdder` for highly contended counters.

**"How would you make 'load once per key' safe?"** `computeIfAbsent` on a `ConcurrentHashMap`. Follow-up: the mapping function runs while the bin is locked, so it must be short and must not modify the same map.

**"What is the difference between a race condition and a data race?"** Data race: unordered conflicting accesses, defined by the JMM. Race condition: a timing-dependent bug. Give one without the other (check-then-act on a concurrent map; `String.hashCode` caching).

**"What does safe publication mean? List ways to achieve it."** Static initialiser, volatile or atomic reference, final field of a properly constructed object, lock-guarded field, handing off via a concurrent collection or executor. Mention `this` escape as the way to break final-field safety.

**"Why are immutable objects thread-safe?"** No mutation means no write-write or read-write conflict after construction, and final-field semantics guarantee that constructed values are visible. Updating means swapping a reference — one atomic variable.

## Practice

1. Write a `UniqueIdRegistry` with a method `boolean register(String id)` that returns `true` only for the first caller with a given id. Write a broken version with `HashSet.contains` + `add`, then fix it two ways: with `synchronized`, and with `ConcurrentHashMap.newKeySet().add(...)`. Explain why the second is atomic.
2. Take the `Transfer` program and remove `synchronized` from `total()` only. Run it several times and count bad totals. Then remove it from all methods and observe the final total. Explain each result in terms of atomicity and visibility.
3. Find the race: a `RateLimiter` stores `long windowStart` and `int count` as two `volatile` fields and resets both when the window expires. Show an interleaving that admits too many requests, and fix it with a single immutable `Window` record in an `AtomicReference`.
4. For each of the following, say whether it is safely published and why: a `static final Map` built in a static block; a `HashMap` assigned to a `volatile` field after being filled; a `HashMap` assigned to a plain field and then filled; an object passed to `executor.submit(...)`.
5. A Spring `@Component` has a field `private SimpleDateFormat fmt`. Explain the bug and give two fixes.

```quiz
Q: Two threads each call `map.containsKey(k)` and then `map.put(k, load(k))` on the same `ConcurrentHashMap`. What can go wrong?
- [ ] Nothing — `ConcurrentHashMap` makes every operation on it thread-safe
- [x] Both threads can see the key as absent and both run `load`, because the check and the put are two separate operations
- [ ] The map's internal structure can be corrupted
- [ ] `put` throws `ConcurrentModificationException`
> Each call is individually thread-safe, so the map is never corrupted, but the pair is a check-then-act sequence: the check is stale as soon as it returns. `computeIfAbsent` performs both steps atomically.
```

```quiz
Q: A class keeps `checking` and `savings` in two `AtomicInteger` fields and transfers by calling `checking.addAndGet(-x)` then `savings.addAndGet(x)`. Is the invariant "checking + savings is constant" safe?
- [ ] Yes, because each update is atomic
- [ ] Yes, because `AtomicInteger` has volatile semantics
- [x] No, a reader can run between the two updates and see the money in neither account
- [ ] No, because `addAndGet` can lose updates
> Atomicity of each variable does not make the pair atomic. An invariant across two variables needs one lock covering both, or both values inside one immutable object swapped atomically.
```

```quiz
Q: Which of these guarantees that another thread sees a fully constructed object?
- [ ] Assigning it to a plain `public` field after the constructor returns
- [ ] Calling `Thread.sleep(100)` before reading the field
- [x] Assigning it to a `volatile` field that the reader reads
- [ ] Making the object's class `public final`
> A volatile write happens-before a later volatile read of the same field, so the reader sees the constructor's writes too. Sleeping creates no happens-before edge, and a plain field allows the reader to see the reference before the field values.
```

## Quick revision {#quick-revision}

- **Race condition**: result depends on thread interleaving; rare, load-dependent and silent.
- Three separate properties: **atomicity** (no one sees it half-done), **visibility** (others see the write), **ordering** (others see writes in program order).
- `count++` = read, add, write (`getfield`, `iadd`, `putfield`); two threads can both read 41 and write 42.
- Non-volatile `long`/`double` writes may tear per JLS §17.7; references and other primitives never tear.
- `volatile`: visibility + ordering, not compound atomicity. Locks: all three. `Atomic*`: all three for one variable.
- **Check-then-act**: the condition can change between check and act. **Read-modify-write**: lost updates.
- Fix by moving check and act into one operation owned by the state: `computeIfAbsent`, `merge`, `compareAndSet`, unique constraints, conditional `UPDATE`.
- Thread-safe calls do not compose into thread-safe sequences.
- **Critical section** protects an **invariant**; every read and write of the invariant's variables holds the same lock; keep slow work outside.
- **Safe publication**: static initialiser, volatile/atomic reference, final field, lock-guarded field, concurrent collection or executor hand-off, `Thread.start`.
- Final fields are visible correctly to any thread if `this` did not escape the constructor.
- **Immutable snapshot** + `AtomicReference.updateAndGet`: lock-free consistent reads; update function must be side-effect free (it may retry).
- Data race (JMM: unordered conflicting accesses) is not the same as race condition (timing bug).

## Key takeaways {#key-takeaways}

- A race condition hides in the gap inside an operation that looks like one step; find the gap and close it.
- Ask three questions of every shared access: is it atomic, is it visible, is it ordered? Choose a tool that answers all three.
- Read-modify-write and check-then-act cause most races; let the owner of the state perform the whole operation atomically.
- Name the invariant before choosing a lock, and guard every access to its variables — reads included — with that one lock.
- An object is not safe to share just because its constructor finished; publish it through a volatile, atomic, final, locked or concurrent channel.
- Prefer immutable snapshots swapped through one atomic reference for read-mostly state; they remove most races by removing mutation.
