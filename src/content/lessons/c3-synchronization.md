---
summary: Synchronization is how Java threads take turns on shared mutable state and see each other's writes. You will learn how the `synchronized` keyword and every object's built-in monitor give you mutual exclusion and visibility, which object a given lock actually uses, why monitors are reentrant, and how `wait`/`notify` let threads wait for a condition without burning CPU.
difficulty: intermediate
minutes: 55
objectives:
  - Explain the two guarantees synchronization provides, mutual exclusion and visibility, and why a race loses updates without them
  - Identify which monitor a synchronized method or block locks, and predict which critical sections exclude each other
  - Explain monitor reentrancy and trace the hold count through nested and recursive calls
  - Implement a correct guarded block with wait and notifyAll, and justify the while loop around wait
  - Choose between synchronized, explicit locks, volatile, atomics and concurrent collections for a given problem
---

## Introduction

Two threads share one `int` counter and each adds one to it a million times. The final value should be two million. Run it without any coordination and you get something like 1,999,963, a different number each run. Nothing crashed, no exception was thrown, and some increments were silently lost.

The reason is that `count++` is not one action. It is three: read `count`, add one, write the result back. If both threads read `41` before either writes, both write `42`, and one increment disappears. Code like this, where the result depends on how threads happen to interleave, has a **race condition**. A stretch of code that touches shared state and must not interleave with other threads doing the same is a **critical section**.

**Synchronization** is the set of tools that coordinate threads around shared mutable state so that invariants hold despite interleaving. In Java it covers the `synchronized` keyword, `volatile` fields, the explicit locks in `java.util.concurrent.locks`, atomic variables and concurrent collections, all tied together by the Java Memory Model (JMM). When an interviewer says "synchronization", they usually mean this whole toolkit, not one keyword.

This lesson concentrates on the part that is built into the language and into every object: the **intrinsic lock**, or **monitor**, and the `synchronized` keyword that uses it, plus `wait`/`notify` for waiting on conditions. The explicit-lock alternatives are taught in [[c3-locks]]. You need this material for any server code that shares a cache, a counter, a connection pool or a queue between threads, which in a Spring application means almost every singleton bean with mutable fields.

## Before you start

- **Threads** — what a thread is and how `start` and `join` work. See [[c3-thread-lifecycle]] and [[c3-sleep-yield-join]].
- **Shared mutable state and races** — why sharing is the root of the problem. See [[c3-shared-mutable-state]] and [[c3-race-conditions]].
- **The Java Memory Model** — helpful but not required; this lesson explains the one rule you need. See [[c3-jmm]] and [[c3-happens-before]].

## The intuition

Picture a small shop with one changing room and one key on a hook. To use the room you take the key; anyone else who arrives waits by the hook; when you leave you hang the key back and one of the waiting people takes it. Only one person is ever inside: that is **mutual exclusion**.

There is a second guarantee that the analogy needs stretching to show. Suppose each person who leaves also writes a note on a whiteboard inside the room. Because the next person can only enter after the previous one left, they always see the latest note. In a computer, this is not automatic: each core has caches and the compiler and CPU reorder memory operations, so a write by one thread may not be visible to another thread for an unbounded time. A lock fixes that too. Everything a thread wrote before releasing a lock is guaranteed visible to the next thread that acquires the same lock. That is **visibility**.

Where the analogy stops working: a real changing room protects itself, but a Java lock protects nothing on its own. It only works if *every* piece of code that touches the shared data agrees to take the same key first. A thread that reads the field without taking the lock walks straight in.

## What synchronization guarantees

Every coordination mechanism in Java offers some mix of three properties, which the JMM lessons treat in detail ([[c3-atomicity-visibility-ordering]]):

- **Atomicity** — a group of operations appears to happen all at once to other threads that respect the same rules.
- **Visibility** — writes made by one thread become visible to another.
- **Ordering** — other threads do not observe the operations in a surprising order.

A lock provides all three for the code it guards. `volatile` provides visibility and ordering for single reads and writes, but not atomicity of a read-modify-write such as `count++` ([[c3-volatile-not-atomic]]). Atomic classes provide atomic updates of one variable. The table summarises the choices; the rest of this lesson is about the first row.

| Mechanism | Mutual exclusion | Visibility | Typical use |
|---|---|---|---|
| `synchronized` | Yes | Yes | Guarding a few fields that must change together |
| `ReentrantLock` | Yes | Yes | Same, plus `tryLock`, timeouts, several conditions |
| `volatile` field | No | Yes | A flag or a reference written by one thread, read by many |
| `AtomicInteger`, `LongAdder` | Per-variable compare-and-set | Yes | Counters, single-variable state |
| Concurrent collections | Internal | Yes | Shared maps and queues |

The race in the introduction is fixed by marking the increment `synchronized`:

```java title="CounterRace.java"
public class CounterRace {
    private int unsafeCount = 0;
    private int safeCount = 0;

    void incrementUnsafe() { unsafeCount++; }            // read, add, write: three steps
    synchronized void incrementSafe() { safeCount++; }   // same three steps, one thread at a time

    public static void main(String[] args) throws InterruptedException {
        CounterRace c = new CounterRace();
        Runnable work = () -> {
            for (int i = 0; i < 1_000_000; i++) {
                c.incrementUnsafe();
                c.incrementSafe();
            }
        };
        Thread t1 = new Thread(work);
        Thread t2 = new Thread(work);
        t1.start(); t2.start();
        t1.join(); t2.join();   // join also makes the threads' writes visible to main
        System.out.println("unsafe = " + c.unsafeCount);
        System.out.println("safe   = " + c.safeCount);
    }
}
```

```output
unsafe = 1999963
safe   = 2000000
```

The `safe` line is always `2000000`. The `unsafe` value depends on scheduling: on one run it was `1999963`; on yours it may be lower, or even exactly two million by luck on a lightly loaded machine. A race is a bug even on the runs where it does not show. The JMM also allows the compiler to keep `unsafeCount` in a register inside the loop, which can lose far more updates.

Notice that `incrementSafe` still performs a read, an add and a write. Synchronization does not make those steps faster or fewer; it makes them happen without another thread's steps in between.

## synchronized {#c3-synchronized}

`synchronized` is Java's built-in locking keyword. It marks a method or a block of code so that a thread must acquire a particular object's lock before running it, and releases the lock when it leaves. At most one thread can hold a given lock at a time, so any two pieces of code synchronized on the *same* object never run at the same time.

There are three forms, and the difference between them is only *which object* is locked:

```java
class Account {
    private long balance;
    private final Object lock = new Object();

    synchronized void deposit(long amount) {      // locks this
        balance += amount;
    }

    static synchronized void audit() {            // locks Account.class
        // class-wide work
    }

    void withdraw(long amount) {
        validate(amount);                         // runs without the lock
        synchronized (lock) {                     // locks the private object
            if (balance < amount) throw new IllegalStateException("insufficient funds");
            balance -= amount;
        }
    }

    private void validate(long amount) {
        if (amount <= 0) throw new IllegalArgumentException("amount must be positive");
    }
}
```

This is a fragment: it compiles, but has no `main`. A **synchronized instance method** locks `this`, the object the method was called on. A **static synchronized method** locks the `Class` object (`Account.class`). A **synchronized block** locks whatever expression is in the parentheses, which must be a reference, not a primitive.

The block form is usually preferable for two reasons. First, it keeps the critical section small: `validate` does not touch shared state, so there is no reason to make other threads wait while it runs. Second, it lets you lock a `private final` object that no outside code can see, which the common mistakes section explains.

### What happens on entry and exit

When a thread reaches a synchronized method or block, it tries to acquire the monitor. If the monitor is free, it takes it and continues. If another thread holds it, the thread is **blocked**: it stops running and its state becomes `Thread.State.BLOCKED` until the holder releases the monitor and it wins the competition to acquire it. Blocked threads queue in no particular order. `synchronized` makes no fairness promise, and a thread can, in principle, lose that competition repeatedly.

The lock is released when the thread leaves the method or block **by any route**: normal return, `return` from the middle, `break` out of a block, or an exception. That automatic release is one of the strongest arguments for `synchronized` over manual locks: there is no `unlock` to forget. The compiler implements a synchronized block with the `monitorenter` and `monitorexit` bytecode instructions, plus an exception handler that runs `monitorexit` if the body throws. Synchronized methods carry an `ACC_SYNCHRONIZED` flag instead, and the JVM does the equivalent.

### The visibility rule

The JMM's **monitor lock rule** says: an unlock of a monitor *happens-before* every subsequent lock of that same monitor. In plain words, if thread A writes some fields and then releases monitor `m`, and thread B later acquires `m`, then B sees all of A's writes, including writes to fields that are not themselves mentioned in the block. That is why the reading side must synchronize too. A getter that reads `balance` without the lock has no happens-before edge with the writer and may see a stale value forever.

```java
class Temperature {
    private double celsius;
    synchronized void set(double c) { celsius = c; }
    synchronized double get() { return celsius; }   // the lock on the read side matters
}
```

Removing `synchronized` from `get` turns this into a visibility bug that might never reproduce on a developer laptop and appear only under load on a server with many cores.

### The cost

An uncontended `synchronized` is cheap on HotSpot: acquiring a free monitor is roughly one atomic compare-and-set on the object's header. The JIT can also remove locks on objects that never escape a thread (lock elision through escape analysis) and merge adjacent synchronized regions on the same object (lock coarsening). Contention is what costs: blocked threads are parked by the operating system and must be woken, and only one thread at a time makes progress through the critical section. The practical rule is to keep critical sections short and never do blocking I/O while holding a monitor that other threads need.

> [!NOTE] Virtual threads and pinning
> On JDK 21 to 23, a virtual thread that blocks while inside `synchronized` (or in `Object.wait`) **pins** its carrier platform thread, so it cannot unmount. That was a common reason to prefer `ReentrantLock` in virtual-thread code. JDK 24 (JEP 491) removed this for the usual cases: virtual threads now unmount while blocked on a monitor or in `wait`. Pinning remains in rarer situations such as native frames. See [[c3-vt-pinning]].

## Object Monitor & Mutual Exclusion {#c3-monitor-lock}

A **monitor** is the lock-plus-waiting-room that every Java object carries. Any object, whether a `String`, an `ArrayList` or a `new Object()`, can be used as a lock, because the JVM can associate a monitor with it. The monitor has three parts: an **owner** (the thread holding it, or none), a **recursion count** (how many times the owner has entered it), and two queues: an **entry set** of threads blocked trying to get in, and a **wait set** of threads that called `wait()` on this object and are waiting to be notified.

**Mutual exclusion** means that while one thread owns a monitor, no other thread can own it. It is a property of the *monitor*, not of the code or the data. Two different synchronized methods of the same object exclude each other because they lock the same monitor (`this`). Two calls to the same synchronized method on *different* objects run in parallel because they lock different monitors.

Mutual exclusion also says nothing about code that does not synchronize. If one method of a class is synchronized and another is not, the unsynchronized one runs freely while a thread holds the lock. A synchronized method does not "lock the object" in the sense of freezing its fields; it only stops other threads from acquiring the same monitor.

```mermaid title="Monitor states for one object"
stateDiagram-v2
    [*] --> EntrySet: thread reaches synchronized
    EntrySet --> Owner: monitor free, thread wins
    Owner --> [*]: leaves block, monitor released
    Owner --> WaitSet: calls wait(), monitor released
    WaitSet --> EntrySet: notified, timed out or interrupted
```

The diagram shows one rule that surprises many people: a thread that is woken from `wait()` does not go straight back to running. It must re-enter the entry set and compete for the monitor again like any newcomer, and only after reacquiring it does `wait()` return.

### How HotSpot implements it

You do not need these details to write correct code, but they explain performance behaviour. Each object's header contains a **mark word**, a machine word that encodes the hash code, garbage-collector age and lock state. When a thread locks an object that nobody else wants, HotSpot uses a lightweight scheme that only updates the header with an atomic instruction. When a second thread contends, or a thread calls `wait()`, the lock is **inflated** to a full `ObjectMonitor` structure in native memory that holds the entry and wait queues. Contended threads may spin briefly, hoping the owner finishes soon, and then park in the operating system.

These mechanics have changed over time and you should not rely on any specific one. **Biased locking**, an optimisation that let a single thread re-lock an object without any atomic instruction, was disabled by default in JDK 15 and removed entirely in JDK 18, because its revocation cost outweighed its benefit on modern hardware. Recent releases have also reworked the lightweight path. The guarantees, mutual exclusion and happens-before on unlock, are what the language promises, and they have not changed.

### Mutual exclusion is not deadlock freedom

Monitors guarantee that only one thread is inside, but not that threads keep moving. If thread A holds monitor `x` and waits for `y`, while thread B holds `y` and waits for `x`, both block forever. `synchronized` has no timeout, so nothing breaks the cycle. The standard defence is a global **lock ordering**: always acquire `x` before `y` everywhere. See [[c3-deadlocks]] and [[c3-lock-ordering]]. The `jstack` tool and a thread dump report "Found one Java-level deadlock" when monitors form a cycle.

## Instance vs Class Lock {#c3-instance-vs-class-lock}

Java has two kinds of intrinsic lock that people often confuse. An **instance lock** is the monitor of a particular object; a synchronized instance method, or `synchronized (this)`, uses it. A **class lock** is the monitor of the class's `java.lang.Class` object; a static synchronized method, or `synchronized (Account.class)`, uses it. There is nothing special about the class lock: `Account.class` is an ordinary object that the JVM creates once per class per class loader, so it behaves like a single global lock for that class.

The consequence is that **an instance lock and the class lock never exclude each other**. A thread inside a static synchronized method does not stop another thread from running a synchronized instance method of the same class, and the reverse holds too. Different instances also have different instance locks, so two threads calling `deposit` on two different `Account` objects run at the same time, which is usually what you want.

`Thread.holdsLock(obj)` reports whether the current thread owns `obj`'s monitor, which makes the rule visible:

```java title="LockTargets.java"
public class LockTargets {
    synchronized void instanceMethod() {
        System.out.println("instance method holds this:        " + Thread.holdsLock(this));
        System.out.println("instance method holds the Class:   "
                + Thread.holdsLock(LockTargets.class));
    }

    static synchronized void staticMethod() {
        System.out.println("static method holds the Class:     "
                + Thread.holdsLock(LockTargets.class));
    }

    private final Object lock = new Object();

    void blockForm() {
        synchronized (lock) {
            System.out.println("block holds lock, not this:        "
                    + Thread.holdsLock(lock) + ", " + Thread.holdsLock(this));
        }
    }

    public static void main(String[] args) {
        LockTargets a = new LockTargets();
        a.instanceMethod();
        staticMethod();
        a.blockForm();
        System.out.println("after the block, lock is released: " + Thread.holdsLock(a.lock));
    }
}
```

```output
instance method holds this:        true
instance method holds the Class:   false
static method holds the Class:     true
block holds lock, not this:        true, false
after the block, lock is released: false
```

Read the second line carefully: inside a synchronized instance method, the thread does *not* hold the class lock. That is exactly why static and instance synchronized methods can run concurrently.

### The bug this causes

Mixing the two on the same data is a classic mistake:

```java
class HitCounter {
    private static int hits;

    static synchronized void reset() { hits = 0; }     // class lock
    synchronized void record() { hits++; }              // instance lock: different monitor
}
```

`hits` is static, shared by every instance, but `record` locks only the instance it was called on. Two threads calling `record` on two different `HitCounter` objects race on `hits`, and `reset` does not exclude either of them. The rule is: **the lock must have the same scope as the data it guards**. Static data needs a static lock, either `static synchronized` methods throughout or a `private static final Object LOCK = new Object()` used in every access.

| You write | Lock object | Excludes |
|---|---|---|
| `synchronized void m()` | `this` | Other code locking that same instance |
| `static synchronized void m()` | `Foo.class` | Other code locking `Foo.class` |
| `synchronized (lock) { … }` | `lock` | Other code locking that same `lock` object |

A private class-level lock object is generally better than `static synchronized`, because any code in the JVM can write `synchronized (Foo.class)` and accidentally contend with or deadlock against you.

## Monitor Reentrancy {#c3-monitor-reentrancy}

A lock is **reentrant** when a thread that already holds it can acquire it again without blocking. Java monitors are reentrant. When the owner enters another synchronized region on the same object, the monitor increments its recursion count instead of making the thread wait on itself. Each exit decrements the count, and the monitor is released only when the count returns to zero.

Without reentrancy, ordinary object-oriented code would deadlock constantly. A synchronized method that calls another synchronized method of the same object would block forever waiting for a lock its own thread holds. So would recursion, and so would a subclass's synchronized override calling `super.method()`, which is also synchronized on `this`.

```java title="Reentry.java"
public class Reentry {
    private int depth = 0;

    synchronized void outer() {
        depth++;
        System.out.println("outer: depth " + depth);
        inner();                       // needs the monitor this thread already owns
        depth--;
    }

    synchronized void inner() {
        depth++;
        System.out.println("inner: depth " + depth + ", holds lock " + Thread.holdsLock(this));
        depth--;
    }

    synchronized int factorial(int n) {   // recursion re-enters the monitor n times
        return n <= 1 ? 1 : n * factorial(n - 1);
    }

    public static void main(String[] args) {
        Reentry r = new Reentry();
        r.outer();
        System.out.println("5! = " + r.factorial(5));
        System.out.println("held after return: " + Thread.holdsLock(r));
    }
}
```

```output
outer: depth 1
inner: depth 2, holds lock true
5! = 120
held after return: false
```

The `depth` field here is the program's own counter, not the monitor's, but it moves exactly as the monitor's recursion count does. During `factorial(5)` the monitor's count reaches 5. After the outermost call returns, the count is zero and the lock is free, as the last line shows.

Reentrancy is **per thread**, not per call chain or per object graph. It does not help a *different* thread, even one your code started from inside the critical section: if a synchronized method starts a thread and joins it, and that thread calls another synchronized method on the same object, the program deadlocks.

### Reentrancy and wait

When the owner calls `wait()` while holding the monitor several times over, `wait()` releases the monitor **completely**, whatever the count, so that other threads can enter. When the thread is woken and reacquires the monitor, the JVM restores the original count. Code that calls `wait()` from a nested synchronized call therefore behaves as expected, but it does release state protected by the outer frames too, so those invariants must hold at the moment of the `wait()`.

### A subtle hazard

Reentrancy means a thread can observe its own half-finished update. If a synchronized method temporarily breaks an invariant and then calls out to code that calls back into the same object (a listener, an overridable method), the callback is allowed in, because it is the same thread, and sees the broken state. The lock offers no protection against yourself. Restore invariants before calling foreign code, or call it after leaving the critical section.

## wait(), notify() & notifyAll() {#c3-wait-notify}

Mutual exclusion lets threads take turns; it does not let a thread wait for something to become true. Suppose a consumer thread wants to take an item from a shared queue that is currently empty. Looping and checking (`while (queue.isEmpty()) {}`) burns a CPU core and, without synchronization, may never even see the producer's write. Releasing the lock, sleeping 10 ms and trying again wastes time and still polls. What the consumer needs is "release the lock and sleep until someone changes the state I care about".

That is what the monitor's **wait set** is for. Three methods on `java.lang.Object` use it:

- `wait()` — atomically releases this object's monitor and suspends the calling thread in the wait set. It returns after the thread is notified, interrupted (it then throws `InterruptedException`), times out (`wait(millis)`), or wakes spuriously, and in every case only after the thread has **reacquired** the monitor.
- `notify()` — moves one arbitrary thread from this object's wait set toward the entry set. Which one is unspecified.
- `notifyAll()` — moves every waiting thread toward the entry set. They then compete for the monitor one at a time.

All three must be called by a thread that **owns the object's monitor**, otherwise they throw `IllegalMonitorStateException`. This rule is not bureaucracy. The waiting thread checks a condition and then sleeps; the notifying thread changes the condition and then notifies. If those could interleave without the lock, the notification could arrive between the check and the sleep and be lost, leaving the waiter asleep forever. Holding the lock makes "check, then release and sleep" one indivisible step relative to "change, then notify".

```java title="NoMonitor.java"
public class NoMonitor {
    public static void main(String[] args) throws InterruptedException {
        Object o = new Object();
        try {
            o.wait();                      // not inside synchronized (o)
        } catch (IllegalMonitorStateException e) {
            System.out.println("caught " + e.getClass().getSimpleName());
        }
        synchronized (o) {
            o.wait(10);                    // allowed: owns o's monitor, times out after 10 ms
            System.out.println("timed wait returned while holding the lock again: "
                    + Thread.holdsLock(o));
        }
    }
}
```

```output
caught IllegalMonitorStateException
timed wait returned while holding the lock again: true
```

Two more facts complete the picture. `notify` does not release the lock; the notifier keeps running until it leaves its synchronized block, and only then can a woken thread reacquire the monitor. And notifications are not stored: a `notify()` when no thread is waiting does nothing at all, which is why waiters must check the state rather than rely on having "received" a signal.

### A bounded buffer

The classic use is a producer-consumer buffer with a fixed capacity: producers wait while it is full, consumers wait while it is empty.

```java title="BoundedBuffer.java"
import java.util.ArrayDeque;
import java.util.Deque;

public class BoundedBuffer {
    private final Deque<Integer> items = new ArrayDeque<>();
    private final int capacity;

    BoundedBuffer(int capacity) { this.capacity = capacity; }

    public synchronized void put(int x) throws InterruptedException {
        while (items.size() == capacity) {   // guard re-checked after every wake-up
            wait();
        }
        items.addLast(x);
        notifyAll();                         // a taker may be waiting for "not empty"
    }

    public synchronized int take() throws InterruptedException {
        while (items.isEmpty()) {
            wait();
        }
        int x = items.removeFirst();
        notifyAll();                         // a putter may be waiting for "not full"
        return x;
    }

    public static void main(String[] args) throws InterruptedException {
        BoundedBuffer buf = new BoundedBuffer(2);
        Thread producer = new Thread(() -> {
            try {
                for (int i = 1; i <= 100; i++) buf.put(i);
                buf.put(-1);                 // sentinel: no more items
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        });
        producer.start();

        long sum = 0;
        int count = 0;
        for (int x = buf.take(); x != -1; x = buf.take()) {
            sum += x;
            count++;
        }
        producer.join();
        System.out.println("consumed " + count + " items, sum = " + sum);
    }
}
```

```output
consumed 100 items, sum = 5050
```

The output is deterministic even though the interleaving of `put` and `take` calls differs from run to run: the buffer guarantees every item is delivered exactly once and in order. Walk through one moment. The consumer calls `take`, finds the deque empty, and calls `wait()`, which releases the monitor. The producer can now enter `put`, adds an item, and calls `notifyAll()`. When the producer leaves `put`, the consumer reacquires the monitor, `wait()` returns, the `while` re-checks `isEmpty()`, finds an item, and takes it. The `-1` sentinel is a small version of the poison-pill pattern ([[c3-poison-pill]]).

### notify or notifyAll

`notifyAll` is the safe default. In `BoundedBuffer`, producers and consumers wait in the *same* wait set for *different* conditions. With `notify`, a consumer that just emptied a slot could wake another consumer instead of a waiting producer; that consumer finds the buffer still empty and waits again, and the producer that could have made progress stays asleep. With enough threads, everyone can end up waiting. `notify` is correct only when every waiter waits for the same condition and any one of them can make use of the change, and even then one bug in that reasoning produces a hang. The price of `notifyAll` is some needless wake-ups, which a `while` guard absorbs. The [[c3-lock-condition]] API fixes the root cause by giving each condition its own wait set.

In production you would rarely write this class: `ArrayBlockingQueue` already implements it correctly ([[c3-blockingqueue]]). Knowing how it works lets you read such code, debug hangs in thread dumps (threads shown as `WAITING (on object monitor)`), and answer the interview question that asks you to write one.

## Guarded Blocks & Spurious Wakeups {#c3-spurious-wakeup}

A **guarded block** is code that must not proceed until a condition, the **guard**, is true: "wait until the queue is non-empty", "wait until the connection is ready". The correct shape in Java is always the same:

```java
synchronized (lock) {
    while (!condition) {
        lock.wait();
    }
    // condition is true here, and the lock is held, so it stays true until we change it
    doTheWork();
}
```

The `while` is the whole point. Writing `if (!condition) lock.wait();` instead is one of the most common concurrency bugs in Java, and there are three separate reasons it fails.

**First, spurious wakeups.** A **spurious wakeup** is a return from `wait()` that no `notify`, interrupt or timeout caused. The Javadoc for `Object.wait` explicitly allows this, because some operating-system primitives that the JVM builds on can wake a thread for internal reasons, and permitting it lets the JVM use them efficiently. They are rare in practice, but the specification allows them, so correct code must assume they happen.

**Second, stolen conditions.** Even a genuine notification only means "the condition was true at some moment". Between the notifier leaving the monitor and the woken thread reacquiring it, a third thread can get the monitor first and change the state. Suppose the buffer holds zero items and consumers A and B are waiting. The producer adds one item and calls `notifyAll`. A reacquires the monitor first and takes the item. Then B reacquires it. With `if`, B proceeds and calls `removeFirst()` on an empty deque, which throws `NoSuchElementException`. With `while`, B re-checks, sees the buffer is empty, and waits again.

| Step | Thread | Action | Buffer size |
|---|---|---|---|
| 1 | A | `take`: empty, `wait()` releases monitor | 0 |
| 2 | B | `take`: empty, `wait()` releases monitor | 0 |
| 3 | P | `put`: add, `notifyAll()`, leave | 1 |
| 4 | A | reacquires, guard false, removes item | 0 |
| 5 | B | reacquires; `if` proceeds and fails, `while` waits again | 0 |

**Third, shared wait sets.** As the previous section showed, `notifyAll` wakes threads waiting for different conditions. Each must re-check its own guard.

The `while` loop handles all three cases with one rule: **after waking, check the guard again; proceed only while holding the lock and having just observed it true**. The same rule applies to `Condition.await` in explicit locks, which has the same allowance for spurious wakeups.

### Timeouts and interruption

When a guarded block needs a deadline, compute it once and wait for the remaining time on each pass, because each spurious or stolen wake-up would otherwise restart the full timeout:

```java
synchronized boolean awaitReady(long timeoutMillis) throws InterruptedException {
    long deadline = System.nanoTime() + timeoutMillis * 1_000_000;
    while (!ready) {
        long remainingMillis = (deadline - System.nanoTime()) / 1_000_000;
        if (remainingMillis <= 0) return false;      // gave up: still not ready
        wait(remainingMillis);
    }
    return true;
}
```

`wait` throws `InterruptedException` if the thread is interrupted while waiting (after reacquiring the monitor). Let it propagate, or restore the flag with `Thread.currentThread().interrupt()` if you cannot; swallowing it hides a cancellation request. See [[c3-interruption]].

## How it works internally

Putting the pieces together, here is what the JVM does for one synchronized block that waits:

```mermaid title="Consumer waits, producer notifies"
sequenceDiagram
    participant C as Consumer
    participant M as Monitor of buf
    participant P as Producer
    C->>M: monitorenter (acquire)
    C->>C: guard false
    C->>M: wait() releases monitor, joins wait set
    P->>M: monitorenter (acquire)
    P->>P: add item
    P->>M: notifyAll() moves C to entry set
    P->>M: monitorexit (release)
    M->>C: C reacquires, wait() returns
    C->>C: re-check guard, take item
    C->>M: monitorexit (release)
```

At the bytecode level the block becomes `monitorenter` on the lock reference, the body, and `monitorexit` on every exit path. The JIT turns `monitorenter` into an inline fast path that tries to lock the header with a compare-and-set; only on failure does it call into the runtime, which may spin and then inflate the lock and park the thread. `monitorexit` makes the critical section's writes visible before the next owner can see the monitor as free; on the hardware level this is achieved with the memory-ordering instructions that the JMM's happens-before rules require. `wait` requires an inflated monitor, because the wait set lives in the `ObjectMonitor` structure.

Thread states in a thread dump map directly onto this: a thread trying to enter is `BLOCKED (on object monitor)`, a thread in `wait()` is `WAITING (on object monitor)` or `TIMED_WAITING`, and the dump names the object's class and identity hash so you can see which monitor each thread holds and wants. See [[c3-thread-states]].

## In real systems

Most production code uses intrinsic locks indirectly. `Collections.synchronizedList`, `Vector`, `Hashtable` and `StringBuffer` synchronize every method on the collection itself. That makes each call atomic but not compound operations such as "check if absent, then add", which still need a client-side `synchronized (list)` block around the pair ([[c3-synchronized-wrappers]], [[c3-check-then-act]]). Iterating a synchronized wrapper also needs the caller to hold its lock for the whole loop.

Direct uses of `synchronized` are common in a few places: lazily initialised fields (or double-checked locking with a `volatile` field, [[c3-double-checked-locking]]), small mutable singletons such as a rate limiter's token count, and libraries guarding internal state such as logging appenders. Long-lived servers mostly reach for higher-level tools: `ConcurrentHashMap` for shared maps, `AtomicLong` or `LongAdder` for counters, `BlockingQueue` for hand-offs, and executors instead of hand-written worker threads. Those tools are faster under contention and much harder to misuse than `wait`/`notify`.

A recurring production incident is a synchronized method that performs I/O: a cache-refresh method that calls a remote service while holding `this`. When the service slows down, every request thread that touches the cache blocks behind it, and the thread dump shows dozens of `BLOCKED` threads waiting on one monitor. The fix is to do the slow work outside the lock and only swap in the result inside it.

## Trade-offs and alternatives

`synchronized` is the simplest correct choice for a small critical section guarding a few fields. It cannot be forgotten to release, it is reentrant, and the JIT optimises it well. Its limits are real, though: a blocked thread cannot give up after a timeout, cannot be interrupted while waiting to enter, there is no fairness option, and each monitor has only one wait set. When you need any of those, use `ReentrantLock` with `Condition` objects ([[c3-locks]]).

Locks are not the only answer to shared state, and often not the best. **Immutable objects** can be shared freely once safely published ([[c3-immutable-state]], [[c3-safe-publication]]). **Thread confinement** keeps data owned by one thread ([[c3-thread-confinement]]). **Atomics** update single variables without blocking ([[c3-atomics]]). **Concurrent collections** handle the locking internally with much finer granularity ([[c3-concurrent-collections]]). A design that shares less needs less synchronization.

Coarse locks, such as one lock for an entire service object, are easy to reason about but serialise everything. Fine-grained locks, one per bucket or per account, scale better but introduce lock-ordering problems. Start coarse, measure, and split only where contention shows up.

## Common mistakes

> [!MISTAKE] Locking on a boxed value or a string literal
> `synchronized (Integer.valueOf(1))` and `synchronized ("lock")` look private but are not: small boxed integers are cached and string literals are interned, so unrelated code in the same JVM can end up locking the same object. Locking a field you later reassign (`lock = new Object()`) is worse: threads lock different objects and exclusion vanishes. Use `private final Object lock = new Object();`.

**Synchronizing only the writer.** A synchronized setter with an unsynchronized getter has no visibility guarantee for readers. Every access to the guarded fields, reads included, must hold the same lock, or the field must be `volatile` if a single-variable guarantee is enough.

**Locking on public `this` in library code.** If callers can synchronize on your object, they can hold your lock for arbitrarily long or acquire it in an order that deadlocks with your internal locking. A private lock object keeps the lock's users under your control.

**Assuming synchronized methods make compound operations atomic.** `if (!list.contains(x)) list.add(x);` on a synchronized list makes two atomic calls, not one atomic decision. Another thread can add `x` between them.

**Using `if` around `wait()`.** It fails on spurious wakeups and on stolen conditions; always use `while`.

**Calling `notify()` when waiters wait for different conditions.** A wake-up can go to a thread that cannot use it while the thread that could stays asleep. Prefer `notifyAll()` or separate `Condition` objects.

**Holding a lock while calling unknown code.** Callbacks, listeners and overridable methods can block, re-enter or take other locks, causing deadlocks you cannot see from your class alone.

## Interview perspective

**"What does `synchronized` guarantee?"** A strong answer names both halves: mutual exclusion among threads using the same monitor, and visibility, because an unlock happens-before the next lock on that monitor. Mentioning that both reader and writer must synchronize shows you understand the second half.

**"What is the difference between a static and an instance synchronized method?"** The instance method locks `this`, the static method locks the `Class` object; they are different monitors, so they do not exclude each other. Follow up by pointing out the static-field bug that results.

**"Is `synchronized` reentrant? Why does it need to be?"** Yes, with a per-thread hold count; without it, a synchronized method calling another synchronized method on the same object, or recursion, would self-deadlock.

**"Why must `wait()` be called in a loop? Why must the caller hold the lock?"** Spurious wakeups, stolen conditions and shared wait sets for the first; the lost-wakeup race between checking and sleeping for the second.

**"`synchronized` versus `volatile`?"** `volatile` gives visibility and ordering for one variable but no mutual exclusion, so `count++` on a volatile is still a race. Use `volatile` for a flag written by one thread; use a lock when several steps or several fields must change together.

**"Write a thread-safe bounded buffer."** Write the `while`/`wait`/`notifyAll` version above, then say you would use `ArrayBlockingQueue` in real code, or `ReentrantLock` with two conditions to avoid waking the wrong side.

## Practice

1. Take `CounterRace` and replace the synchronized method with an `AtomicInteger`. Then make the unsafe counter `volatile` and observe that updates are still lost. Explain why.
2. Write a class with a static `int` field and two methods, one `static synchronized` and one instance `synchronized`, both incrementing it. Run four threads on two instances and show the lost updates. Fix it with a single private static lock.
3. Add a `peek()` method to `BoundedBuffer` that waits up to a given number of milliseconds for an item and returns `null` on timeout. Make sure a spurious wakeup does not restart the timeout.
4. Rewrite `BoundedBuffer` using `notify()` instead of `notifyAll()`, with three producers and three consumers and capacity 1. Run it repeatedly and explain any hang you observe using a thread dump (`jstack <pid>`).

```quiz
Q: Thread A is inside a `static synchronized` method of class `Cache`. Thread B calls a non-static `synchronized` method on a `Cache` instance. What happens?
- [ ] B blocks until A leaves, because both methods are synchronized on Cache
- [x] B runs at the same time as A, because the two methods lock different monitors
- [ ] B throws IllegalMonitorStateException
- [ ] It depends on whether the instance was created before A entered
> The static method locks `Cache.class`; the instance method locks the instance (`this`). Different monitors never exclude each other. "Both are synchronized" is the tempting answer, but synchronization is always about a specific object, not the keyword.
```

```quiz
Q: Why should a consumer use `while (queue.isEmpty()) wait();` rather than `if`?
- [ ] Because `if` does not release the lock before waiting
- [ ] Because `wait()` returns immediately the first time it is called
- [x] Because the condition can be false when `wait()` returns, after a spurious wakeup or because another thread took the item first
- [ ] Because `notifyAll()` only wakes threads that are inside a loop
> `wait()` releases the lock in both versions. The difference is what happens after it returns: the guard may no longer hold because another consumer reacquired the monitor first, a notification was meant for a different condition, or the wakeup was spurious. Only re-checking under the lock is safe.
```

```quiz
Q: A synchronized method calls another synchronized method on the same object. What happens?
- [ ] Deadlock, because the thread waits for a lock it already holds
- [x] The thread re-enters the monitor; its hold count rises to 2 and falls back as each method returns
- [ ] The second method runs without any lock
- [ ] The JVM throws IllegalMonitorStateException
> Java monitors are reentrant per thread. The owner can enter again, and the lock is released only when the count returns to zero. Without reentrancy this common pattern would self-deadlock.
```

## Quick revision {#quick-revision}

- Race condition: result depends on interleaving; `count++` is read, add, write.
- Synchronization gives mutual exclusion plus visibility; unlock happens-before next lock on the same monitor.
- Every object has a monitor: owner, recursion count, entry set, wait set.
- Instance synchronized method locks `this`; static locks `Foo.class`; block locks the given object.
- Instance and class locks are different monitors and never exclude each other; lock scope must match data scope.
- Lock released on any exit, including exceptions; no timeout, no interruptible entry, no fairness.
- Reentrant: same thread re-enters, count increments; `wait()` releases fully and restores the count.
- `wait`/`notify`/`notifyAll` require owning the monitor, else `IllegalMonitorStateException`.
- `notify` does not release the lock; notifications are not remembered.
- Prefer `notifyAll`; always `while (!guard) wait();` because of spurious wakeups and stolen conditions.
- Lock on `private final Object`, never on boxed values, string literals or reassigned fields.
- Biased locking removed in JDK 18; synchronized no longer pins virtual threads in the usual cases since JDK 24.

## Key takeaways {#key-takeaways}

- Synchronization exists because compound operations on shared state interleave and writes are not automatically visible across threads; a lock fixes both for the code it guards.
- `synchronized` always locks a specific object. Know which one, and make sure every access to the guarded data, reads included, uses the same one.
- Monitors are reentrant per thread, which keeps nested and recursive synchronized calls from deadlocking but does not protect an object from its own callbacks.
- `wait` and `notifyAll` implement guarded blocks: hold the lock, loop on the guard, wait, re-check. Never `if`, and prefer `notifyAll` unless every waiter is interchangeable.
- Keep critical sections short and free of I/O, and prefer higher-level tools (concurrent collections, atomics, blocking queues) when they fit the problem.
