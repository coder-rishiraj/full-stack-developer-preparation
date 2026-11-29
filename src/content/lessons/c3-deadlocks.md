---
summary: A deadlock is a set of threads that each hold something the others need, so none of them can ever continue. You will learn the four conditions that must all hold for a deadlock, how to design locking so a cycle cannot form, how to find a deadlock in a running JVM from a thread dump, and how timed acquisition lets a system recover instead of hanging.
difficulty: advanced
minutes: 60
objectives:
  - Explain the four Coffman conditions and show which one each prevention technique removes
  - Implement deadlock-free multi-lock code with a global lock order, including the bank-transfer case
  - Read a thread dump and locate a Java-level deadlock, and detect one programmatically with ThreadMXBean
  - Solve the dining philosophers problem and explain why the naive solution deadlocks
  - Use tryLock with timeouts and backoff to recover from contention, and recognise thread-pool self-deadlock
---

## Introduction

Imagine a payment service that moves money between accounts. A transfer must lock both accounts so nobody sees money that has left one account but not yet arrived in the other. Thread 1 transfers from Alice to Bob: it locks Alice, then reaches for Bob. At the same moment thread 2 transfers from Bob to Alice: it locks Bob, then reaches for Alice. Thread 1 now waits for Bob, which thread 2 holds. Thread 2 waits for Alice, which thread 1 holds. Neither will ever let go, because each releases its lock only after finishing a transfer it cannot finish.

That frozen state is a **deadlock**: a set of threads in which every thread is waiting for a resource held by another thread in the same set. Nothing inside the set can change, so the wait lasts forever. The process stays up, uses no CPU, and answers no requests on the affected paths. Health checks that only test whether the process is alive keep passing.

Deadlocks are dangerous for a second reason: they depend on timing. The transfer code above works in every unit test and on most days in production, because the two threads rarely interleave in exactly the wrong way. Then traffic rises, the window opens more often, and a server freezes at 3 a.m. You cannot test your way out of deadlocks reliably; you have to design them out, and you need to know how to diagnose one when it happens anyway.

This lesson covers both. It starts with the four conditions every deadlock needs, then shows how removing any one of them makes deadlock impossible. It then covers the diagnostic side (thread dumps and `ThreadMXBean`), the classic dining philosophers problem, and timed acquisition as a recovery mechanism.

## Before you start

- [[c3-synchronization]] — what `synchronized` does and that a thread blocks when another thread holds the monitor.
- [[c3-locks]] — `ReentrantLock`, `lock()`/`unlock()` in `try`/`finally`, and `tryLock`.
- [[c3-thread-lifecycle]] — the thread states, especially `BLOCKED` and `WAITING`, which appear in thread dumps.
- [[c3-thread-pools]] — helpful for the thread-pool deadlock later in the lesson.

## The intuition

Picture a narrow one-lane bridge with a car entering from each end. Each car occupies its half of the bridge and needs the other half to cross. Neither driver will reverse. Both cars stay there indefinitely.

Look at what had to be true for that to happen. The bridge sections can hold only one car each (**exclusive use**). Each driver keeps the section they have while waiting for the next (**holding while waiting**). Nobody can push a car off the bridge (**no forced removal**). And the waiting forms a loop: car 1 waits for car 2, which waits for car 1 (**a cycle**). Remove any one of these and the jam cannot happen: a two-lane bridge removes exclusivity, a rule that you must reverse if the far side is busy removes holding while waiting, a tow truck removes the "no forced removal" condition, and a traffic light that lets only one direction onto the bridge at a time removes the cycle.

The analogy stops working in one place: drivers can see each other and negotiate. Threads cannot. A blocked thread is parked by the JVM and executes no code at all until the lock becomes free, so it cannot notice the problem and back off unless you wrote it to use a timed wait.

## Four Coffman conditions {#c3-coffman-conditions}

The **Coffman conditions** are the four conditions that must all hold at the same time for a deadlock to exist. They are named after Edward Coffman, who described them with colleagues in a 1971 paper on resource allocation in operating systems. They are useful because they turn "avoid deadlock" into a concrete design question: which of the four will my design make impossible?

**1. Mutual exclusion.** At least one resource can be held by only one thread at a time. A Java monitor (`synchronized`), a `ReentrantLock`, the write side of a read-write lock, a database row lock, and a connection from a pool of size one are all exclusive. A resource that many threads can use at once cannot be the subject of a deadlock, because nobody has to wait for it.

**2. Hold and wait.** A thread holds at least one resource while waiting to acquire another. Nested `synchronized` blocks are the textbook case: inside `synchronized (a)` the thread asks for `b` without releasing `a`. A less obvious case is a thread holding a lock while it calls `Future.get()` or performs a blocking network call: the lock is held while waiting for something else.

**3. No preemption.** A resource cannot be taken away from the thread holding it; only the holder can release it. Java has no operation that forcibly releases another thread's monitor or `ReentrantLock`. (`Thread.stop`, which once did, was deprecated because it left objects half-updated, and it throws `UnsupportedOperationException` since Java 20.) Interrupting a thread does not release its locks either; it only wakes the thread if it is in an interruptible wait.

**4. Circular wait.** There is a cycle of threads T1, T2, …, Tn in which T1 waits for a resource held by T2, T2 waits for one held by T3, and Tn waits for one held by T1. With two threads, the cycle is the A-then-B / B-then-A pattern from the introduction.

The relationship between the four is easiest to see as a **wait-for graph**: draw an arrow from each waiting thread to the thread that holds what it wants. Conditions 1 to 3 explain why arrows exist and why they do not disappear by themselves. Condition 4 says the graph contains a cycle. A deadlock *is* a cycle in the wait-for graph.

```mermaid title="Wait-for graph of a two-thread deadlock"
flowchart LR
    T1["worker-1 holds lockA"] -- "waits for lockB" --> T2["worker-2 holds lockB"]
    T2 -- "waits for lockA" --> T1
```

The conditions are necessary, not sufficient: all four can hold in a program that has never deadlocked, because the cycle only forms under a particular interleaving. That is exactly why prevention focuses on making one condition impossible rather than hoping the bad timing never occurs. Each prevention technique in this lesson maps to one condition:

| Condition removed | Technique | Typical Java form |
|---|---|---|
| Mutual exclusion | Use resources that need no exclusive lock | Immutable objects, `ConcurrentHashMap`, atomics, lock-free structures |
| Hold and wait | Acquire everything at once, or release before waiting | `tryLock` that releases the first lock on failure; never block while holding a lock |
| No preemption | Let a waiter give up, or let a coordinator abort a victim | `tryLock(timeout)`, `lockInterruptibly`; database deadlock detection |
| Circular wait | Impose a total order on acquisitions | Lock ordering by id, resource hierarchy |

In practice, **breaking circular wait with lock ordering** is the most common technique, because it costs nothing at run time and keeps code simple. Removing mutual exclusion is the most robust when you can afford it: code that takes no locks cannot deadlock on locks. The other two are recovery-oriented and appear in the section on [[c3-timeouts-deadlocks|timed acquisition]].

Here is the classic deadlock as a complete program. A `CountDownLatch` makes both threads take their first lock before either asks for the second, so the deadlock happens on every run rather than occasionally. The main thread then uses the JVM's management interface to confirm the cycle; you will meet that interface properly in [[c3-deadlock-detection]].

```java title="DeadlockDemo.java"
import java.lang.management.ManagementFactory;
import java.lang.management.ThreadInfo;
import java.lang.management.ThreadMXBean;
import java.util.concurrent.CountDownLatch;

public class DeadlockDemo {
    static final Object lockA = new Object();
    static final Object lockB = new Object();

    public static void main(String[] args) throws Exception {
        // Both threads hold their first lock before either asks for the second.
        CountDownLatch bothHoldOne = new CountDownLatch(2);

        Thread t1 = new Thread(() -> {
            synchronized (lockA) {
                bothHoldOne.countDown();
                await(bothHoldOne);
                synchronized (lockB) { System.out.println("t1 finished"); }
            }
        }, "worker-1");
        Thread t2 = new Thread(() -> {
            synchronized (lockB) {
                bothHoldOne.countDown();
                await(bothHoldOne);
                synchronized (lockA) { System.out.println("t2 finished"); }
            }
        }, "worker-2");
        t1.setDaemon(true);   // daemon threads let the JVM exit despite the deadlock
        t2.setDaemon(true);
        t1.start();
        t2.start();

        ThreadMXBean mx = ManagementFactory.getThreadMXBean();
        long[] ids = null;
        while (ids == null) {          // poll until the cycle has formed
            Thread.sleep(50);
            ids = mx.findDeadlockedThreads();
        }
        for (ThreadInfo info : mx.getThreadInfo(ids)) {
            System.out.println(info.getThreadName() + " is " + info.getThreadState()
                    + ", waiting for a lock held by " + info.getLockOwnerName());
        }
    }

    static void await(CountDownLatch latch) {
        try { latch.await(); } catch (InterruptedException e) { throw new RuntimeException(e); }
    }
}
```

```output
worker-1 is BLOCKED, waiting for a lock held by worker-2
worker-2 is BLOCKED, waiting for a lock held by worker-1
```

Neither "finished" line is ever printed. All four conditions are visible in the code: monitors are exclusive, each thread holds one monitor while asking for another, nobody can take a monitor away, and the two acquisition orders form a cycle. The two output lines may appear in either order, because the JVM does not promise an order for the threads it reports. Marking the workers as daemon threads is only there so the demo exits; a real deadlocked service just stays frozen.

The timeline below shows the interleaving the latch forces. Without the latch, the same code usually completes, because one thread often takes both locks before the other starts.

| Step | worker-1 | worker-2 | lockA owner | lockB owner |
|---|---|---|---|---|
| 1 | enters `synchronized (lockA)` | — | worker-1 | — |
| 2 | — | enters `synchronized (lockB)` | worker-1 | worker-2 |
| 3 | requests lockB, `BLOCKED` | — | worker-1 | worker-2 |
| 4 | still `BLOCKED` | requests lockA, `BLOCKED` | worker-1 | worker-2 |
| 5 onward | nothing changes | nothing changes | worker-1 | worker-2 |

## Lock Ordering & Prevention {#c3-lock-ordering}

**Lock ordering** prevents deadlock by deciding, once for the whole program, a fixed order in which locks may be acquired, and making every thread follow it. If every thread that needs both A and B takes A first, the B-then-A half of the cycle can never exist, so circular wait is impossible.

Why does a global order rule out every cycle, not only two-thread ones? Number every lock. Suppose a cycle existed: T1 holds lock L1 and waits for L2, T2 holds L2 and waits for L3, and so on until Tn holds Ln and waits for L1. Because each thread acquires in increasing order, a thread holding Lk can only be waiting for a lock with a higher number, so L1 < L2 < … < Ln < L1. A number cannot be smaller than itself, so the cycle cannot exist. This argument is the whole reason the technique works, and it tells you the rule precisely: every thread that holds a lock may only request locks *later* in the order.

### The bank-transfer problem

The transfer from the introduction is hard to order by hand, because the code `transfer(from, to)` locks its arguments, and the caller decides which account is `from`. Writing `synchronized (from) { synchronized (to) { … } }` looks consistent but is not: `transfer(alice, bob)` locks Alice first and `transfer(bob, alice)` locks Bob first. The order must come from a property of the accounts themselves, not from the parameter positions.

The fix is to order by a stable, unique key, such as the account id:

```java title="OrderedTransfer.java"
import java.util.ArrayList;
import java.util.List;

public class OrderedTransfer {
    static final class Account {
        final long id;
        long balance;
        Account(long id, long balance) { this.id = id; this.balance = balance; }
    }

    static void transfer(Account from, Account to, long amount) {
        // Always lock the lower id first, whatever the direction of the transfer.
        Account first = from.id < to.id ? from : to;
        Account second = from.id < to.id ? to : from;
        synchronized (first) {
            synchronized (second) {
                from.balance -= amount;
                to.balance += amount;
            }
        }
    }

    public static void main(String[] args) throws InterruptedException {
        Account a = new Account(1, 1_000);
        Account b = new Account(2, 1_000);
        List<Thread> threads = new ArrayList<>();
        for (int i = 0; i < 4; i++) {
            boolean forward = i % 2 == 0;      // half send a->b, half send b->a
            Thread t = new Thread(() -> {
                for (int k = 0; k < 100_000; k++) {
                    if (forward) transfer(a, b, 1); else transfer(b, a, 1);
                }
            });
            threads.add(t);
            t.start();
        }
        for (Thread t : threads) t.join();
        System.out.println("a=" + a.balance + " b=" + b.balance
                + " total=" + (a.balance + b.balance));
    }
}
```

```output
a=1000 b=1000 total=2000
```

Four threads perform 400,000 transfers in opposite directions and the program always finishes. The balances end where they started because the two directions perform the same number of transfers; the total of 2000 shows that no transfer was lost to a race. Replace the ordering lines with `synchronized (from) { synchronized (to) { … } }` and the program will usually hang within a fraction of a second.

Two details matter in the ordering key. It must be **total** (every pair of locks is comparable) and **stable** (it never changes while locks are held). Database ids are ideal. Some textbooks order by `System.identityHashCode(obj)`, but two different objects can have the same identity hash code. If you use it, you need a tie-breaker for equal hashes, usually an extra global "tie lock" that is taken first only in that rare case. A unique id avoids the problem entirely. Also consider `from == to`: here it is harmless because Java monitors are reentrant, but with a non-reentrant lock a self-transfer would deadlock against itself.

### Ordering across a codebase

Ordering two accounts inside one method is easy. The difficulty in real systems is that the locks are spread across classes. Practical rules that keep an order enforceable:

- **Document a lock hierarchy.** For example: registry lock, then account locks in id order, then the audit-log lock. Code may only move down the list.
- **Never call unknown code while holding a lock.** Listeners, callbacks, overridable methods and anything passed in by a caller may take locks you do not know about, in an order you do not control. Brian Goetz calls this calling an *alien method*. Copy the data you need, release the lock, then call out. A method that calls other code with no lock held is an **open call**, and programs built from open calls are far easier to analyse.
- **Keep critical sections small**, so fewer locks are ever held at once.
- **Prefer one lock or no locks.** A single lock protecting both accounts cannot deadlock (it removes hold-and-wait, because there is only one thing to hold) but serialises all transfers. Concurrent collections and atomics remove mutual exclusion from your code entirely; see [[c3-atomics]].

Lock ordering applies to databases too. Two transactions updating the same two rows in opposite order deadlock exactly like two threads. PostgreSQL and MySQL detect the cycle and abort one transaction (PostgreSQL reports SQLSTATE `40P01`, `deadlock_detected`; MySQL InnoDB reports error 1213 with SQLSTATE `40001`), and the application must retry it. Updating rows in a consistent order, for example sorted by primary key, prevents most of these. That side is covered in [[c7-deadlocks]].

> [!INTERVIEW] The bank-transfer question
> When asked to make `transfer(from, to)` deadlock-free, state the cycle first (two opposite transfers), then the fix (order by account id, not by parameter position), then the edge cases: ties if the key is not unique, `from == to`, and the alternative of a single lock with its throughput cost.

## Thread Dumps & Deadlock Detection {#c3-deadlock-detection}

**Deadlock detection** means finding a cycle in the wait-for graph after it has formed. For Java locks, the JVM already knows which thread owns each monitor and each `ReentrantLock`, and which thread is waiting for which, so it can find the cycle for you. The two main tools are thread dumps, which you take from outside the process, and the `ThreadMXBean` interface, which code inside the process can call.

### Taking a thread dump

A **thread dump** is a snapshot of every platform thread in the JVM: its name, state, current stack trace, the locks it holds, and the lock it is waiting for. Take one with any of these:

- `jcmd <pid> Thread.print` — the recommended tool in modern JDKs. Find the pid with `jcmd` (no arguments) or `jps`.
- `jstack <pid>` — the older tool; prints the same information.
- `kill -3 <pid>` on Linux and macOS — sends `SIGQUIT`, and the JVM prints the dump to its standard output (so it ends up in the application's console log, not in your terminal).
- JDK Mission Control, VisualVM, or an Application Performance Monitoring (APM) agent, which do the same through a UI.

When the JVM produces a dump, it runs a deadlock search over Java monitors and `java.util.concurrent` locks built on `AbstractOwnableSynchronizer` (such as `ReentrantLock` and the write lock of `ReentrantReadWriteLock`). If it finds a cycle, it adds a section at the end. This is real output from running the classic two-lock deadlock and calling `jcmd <pid> Thread.print` (JDK 26; the addresses differ on every run):

```text
Found one Java-level deadlock:
=============================
"worker-1":
  waiting to lock monitor 0x000000796ecaa060 (object 0x0000007000e15e08, a java.lang.Object),
  which is held by "worker-2"

"worker-2":
  waiting to lock monitor 0x000000796ecaa140 (object 0x0000007000e15df8, a java.lang.Object),
  which is held by "worker-1"

Java stack information for the threads listed above:
===================================================
"worker-1":
	at Hang.lambda$main$0(Hang.java:4)
	- waiting to lock <0x0000007000e15e08> (a java.lang.Object)
	- locked <0x0000007000e15df8> (a java.lang.Object)
	...
"worker-2":
	at Hang.lambda$main$1(Hang.java:5)
	- waiting to lock <0x0000007000e15df8> (a java.lang.Object)
	- locked <0x0000007000e15e08> (a java.lang.Object)
	...

Found 1 deadlock.
```

Read it as the wait-for graph in text. Each thread entry says which object it waits for and who holds it. The stack section gives the exact line (`Hang.java:4`) and pairs `- locked <X>` with `- waiting to lock <Y>`. Match the object addresses: worker-1 holds `...df8` and wants `...e08`; worker-2 holds `...e08` and wants `...df8`. The two source lines tell you which code paths acquire the locks in opposite orders, which is what you fix.

This is also why **naming threads** matters. `"worker-1"` is readable; `"Thread-37"` and `"pool-4-thread-2"` are not. Give pools a `ThreadFactory` that sets meaningful names; see [[c3-threadfactory]].

### What the automatic detector cannot see

The JVM only finds cycles made of locks it tracks. Many real hangs are deadlocks in the general sense but are not reported:

- **Waits on conditions rather than locks.** A thread blocked in `Future.get()`, `CountDownLatch.await()`, `Semaphore.acquire()`, `BlockingQueue.take()` or `Object.wait()` is `WAITING` for an event, not for an owned lock. The JVM does not know which thread is supposed to produce that event, so it cannot draw the arrow. The thread-pool self-deadlock in [[c3-timeouts-deadlocks]] is invisible to the detector for this reason.
- **Resources outside the JVM.** Database row locks, file locks, and connections from a pool are invisible. A thread waiting for a JDBC connection while holding a monitor that the connection-holder needs is a real cycle that no tool reports as one.
- **Distributed deadlocks.** Service A holds a lock and calls service B, which calls back into A and needs the same lock. Each JVM sees only half the cycle.
- **Virtual threads.** `jcmd Thread.print` and `jstack` list platform threads only. Use `jcmd <pid> Thread.dump_to_file` for virtual threads; see [[c3-vt-observability]].

For these, read the dump manually. Look for many threads in `BLOCKED` or `WAITING` with the same stack frame, and for threads that hold a lock (`- locked`) while sitting in a waiting call. Take two or three dumps several seconds apart: a thread stuck on the same frame in all of them is stuck, while a thread that is merely busy will have moved.

| State in the dump | Meaning | Deadlock relevance |
|---|---|---|
| `BLOCKED (on object monitor)` | Waiting to enter a `synchronized` block | Classic monitor deadlock participant |
| `WAITING (parking)` | Parked, for example in `ReentrantLock.lock()` or `Future.get()` | Lock deadlock if the dump shows an owned synchronizer; otherwise a condition wait |
| `TIMED_WAITING` | Waiting with a timeout | Will wake up on its own; usually not a deadlock |
| `RUNNABLE` | Running or ready to run (also used while blocked in native I/O) | Not deadlocked, though possibly livelocked; see [[c3-livelock]] |

### Detecting deadlocks from code

`java.lang.management.ThreadMXBean` exposes the same search to Java code:

- `findMonitorDeadlockedThreads()` finds cycles of `synchronized` monitors only.
- `findDeadlockedThreads()` (Java 6 and later) also includes ownable synchronizers such as `ReentrantLock`. It returns `null`, not an empty array, when there is no deadlock.
- `getThreadInfo(ids, true, true)` returns stacks and lock information for the reported threads.

`DeadlockDemo` above uses this. Production systems sometimes run a scheduled check every minute that logs full thread info and raises an alert when `findDeadlockedThreads()` returns non-null. That is cheap insurance: you cannot fix a deadlock from inside the JVM (no preemption), but you can make it visible immediately and restart the instance, rather than discovering it from user complaints. The search pauses the application briefly at a safepoint, so call it every few seconds at most, not in a tight loop.

> [!TIP] A triage routine
> When a Java service stops responding: take three thread dumps a few seconds apart; search for "deadlock"; if absent, group threads by top stack frame and look for large groups in `BLOCKED` or `WAITING`; then find what the owner of the contended lock is itself waiting for.

## Dining Philosophers {#c3-dining-philosophers}

The **dining philosophers problem** is a teaching example, posed by Edsger Dijkstra and named by Tony Hoare, that packs the whole deadlock story into one picture. Five philosophers sit at a round table. Between each pair of neighbours lies one fork, so there are five forks. A philosopher alternates between thinking and eating, and needs both the fork on their left and the fork on their right to eat. Forks cannot be shared.

The obvious algorithm is: pick up the left fork, pick up the right fork, eat, put both down. It deadlocks. If all five philosophers pick up their left fork at the same moment, every fork is held, and every philosopher waits forever for their right fork, which is their neighbour's left fork. Check the Coffman conditions: forks are exclusive, each philosopher holds one fork while waiting for another, nobody snatches a fork, and the waits form a cycle around the table.

```mermaid title="Naive dining philosophers: every philosopher holds the left fork"
flowchart LR
    P0["P0 holds F0"] -- "wants F1" --> P1["P1 holds F1"]
    P1 -- "wants F2" --> P2["P2 holds F2"]
    P2 -- "wants F3" --> P3["P3 holds F3"]
    P3 -- "wants F4" --> P4["P4 holds F4"]
    P4 -- "wants F0" --> P0
```

The problem is valuable because its standard solutions map one-to-one onto the Coffman conditions:

| Solution | Condition broken | Cost |
|---|---|---|
| **Resource hierarchy**: number the forks; always pick up the lower-numbered one first | Circular wait | None at run time; needs a global numbering |
| **Waiter (arbitrator)**: a philosopher asks a waiter for permission and takes both forks or none | Hold and wait | The waiter is a single point of contention |
| **Limit seats**: at most four philosophers may try to eat at once (a semaphore with 4 permits) | Circular wait (a cycle needs all five) | Slight reduction in concurrency |
| **Try and back off**: take the left fork, `tryLock` the right, put the left down if that fails | Hold and wait / no preemption | Risk of livelock without random backoff |

The resource hierarchy is lock ordering by another name. With forks numbered 0 to 4, philosophers 0 to 3 pick up their left fork first (it has the lower number), but philosopher 4, whose forks are 4 and 0, picks up fork 0 first. That one philosopher reaching the "other" way breaks the cycle: in the worst case philosophers 0 to 3 each hold their left fork, philosopher 4 is waiting for fork 0, and fork 4 is free, so philosopher 3 can eat, finish, and release forks for the others.

```java title="Philosophers.java"
import java.util.concurrent.locks.ReentrantLock;

public class Philosophers {
    static final int N = 5;
    static final ReentrantLock[] forks = new ReentrantLock[N];
    static final int[] meals = new int[N];

    public static void main(String[] args) throws InterruptedException {
        for (int i = 0; i < N; i++) forks[i] = new ReentrantLock();
        Thread[] diners = new Thread[N];
        for (int p = 0; p < N; p++) {
            final int id = p;
            diners[p] = new Thread(() -> dine(id));
            diners[p].start();
        }
        for (Thread t : diners) t.join();
        int total = 0;
        for (int m : meals) total += m;
        System.out.println("meals eaten: " + total);
    }

    static void dine(int id) {
        int left = id;
        int right = (id + 1) % N;
        // Resource hierarchy: pick up the lower-numbered fork first.
        // Philosopher 4 therefore reaches for fork 0 before fork 4, breaking the cycle.
        int first = Math.min(left, right);
        int second = Math.max(left, right);
        for (int round = 0; round < 10_000; round++) {
            forks[first].lock();
            try {
                forks[second].lock();
                try {
                    meals[id]++;          // "eat": only this philosopher touches meals[id]
                } finally {
                    forks[second].unlock();
                }
            } finally {
                forks[first].unlock();
            }
        }
    }
}
```

```output
meals eaten: 50000
```

Each of the five philosophers eats 10,000 times and the program always terminates. Changing `first` and `second` to `left` and `right` gives the naive algorithm; it will typically hang within the first few thousand rounds. Reading `meals` after `join()` is safe because `join()` creates a happens-before edge from everything the thread did; see [[c3-jmm]].

Deadlock freedom is not the only property the problem tests. A solution can be deadlock-free but still let one philosopher go hungry while the neighbours keep eating: that is **starvation**, the subject of [[c3-starvation]]. `ReentrantLock` is non-fair by default, so the program above guarantees progress for the table as a whole but not equal meals per philosopher over short windows. The "try and back off" solution can also produce **livelock**, where everyone keeps picking up and putting down forks in lockstep; see [[c3-livelock]]. The problem is a compact way to remember that safety (no deadlock) and fairness are separate guarantees.

## Timed Acquisition & Recovery {#c3-timeouts-deadlocks}

**Timed acquisition** means asking for a lock with a deadline, so a thread that cannot get it gives up instead of waiting forever. Where lock ordering prevents the cycle from forming, timed acquisition lets a thread escape from a cycle, or from any long wait, and decide what to do next. It works on the hold-and-wait and no-preemption conditions: a thread that times out releases what it holds, which is a voluntary form of preemption.

`synchronized` cannot do this. A thread entering a monitor waits indefinitely and ignores interrupts. `ReentrantLock` offers three alternatives, covered in [[c3-reentrantlock]]:

- `tryLock()` returns `false` at once if the lock is not free. (It barges even on a fair lock.)
- `tryLock(timeout, unit)` waits up to the timeout, responds to interruption, and returns `false` if the lock was not acquired.
- `lockInterruptibly()` waits indefinitely but throws `InterruptedException` if the thread is interrupted, so a supervisor can cancel it.

### Try, release, back off, retry

The standard pattern for acquiring two locks is: try the first; try the second; if the second fails, **release the first** and retry after a short random delay. Releasing is the essential part. A thread that times out on the second lock while still holding the first has fixed nothing.

```java title="TryLockTransfer.java"
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.ReentrantLock;

public class TryLockTransfer {
    static final class Account {
        final String name;
        final ReentrantLock lock = new ReentrantLock();
        long balance;
        Account(String name, long balance) { this.name = name; this.balance = balance; }
    }

    // Returns false instead of hanging if both locks cannot be had within the deadline.
    static boolean transfer(Account from, Account to, long amount, long timeoutMs)
            throws InterruptedException {
        long deadline = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(timeoutMs);
        while (System.nanoTime() < deadline) {
            if (from.lock.tryLock(1, TimeUnit.MILLISECONDS)) {
                try {
                    if (to.lock.tryLock(1, TimeUnit.MILLISECONDS)) {
                        try {
                            from.balance -= amount;
                            to.balance += amount;
                            return true;
                        } finally {
                            to.lock.unlock();
                        }
                    }
                } finally {
                    from.lock.unlock();   // release the first lock: no hold-and-wait
                }
            }
            // Random backoff so two competing threads stop retrying in lockstep.
            Thread.sleep(ThreadLocalRandom.current().nextInt(1, 5));
        }
        return false;
    }

    public static void main(String[] args) throws InterruptedException {
        Account a = new Account("a", 1_000);
        Account b = new Account("b", 1_000);
        int[] failures = new int[2];
        Thread t1 = new Thread(() -> run(a, b, failures, 0));
        Thread t2 = new Thread(() -> run(b, a, failures, 1));
        t1.start(); t2.start();
        t1.join(); t2.join();
        System.out.println("total=" + (a.balance + b.balance)
                + " gave up=" + (failures[0] + failures[1]));
    }

    static void run(Account from, Account to, int[] failures, int slot) {
        try {
            for (int i = 0; i < 2_000; i++) {
                if (!transfer(from, to, 1, 500)) failures[slot]++;
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
```

```output
total=2000 gave up=0
```

The two threads lock in opposite orders, exactly the pattern that deadlocks with `synchronized`, yet the program finishes. When both threads hold their first lock, each fails to get the second within 1 ms, releases the first, sleeps a random 1 to 4 ms, and tries again. Because the sleeps differ, one thread soon gets both locks. "gave up=0" is what this program prints in normal runs; on a heavily overloaded machine a transfer could exceed its 500 ms budget and the count would be non-zero, which is the point of having the `false` return: the caller decides whether to retry, report an error, or queue the work.

Three design points follow from this example:

1. **Backoff must be randomised.** If both threads waited the same fixed time, they could repeat the same collision indefinitely: both busy, neither progressing. That is livelock, and randomised (often exponential) backoff is the standard cure.
2. **Recovery must leave state consistent.** Timing out halfway through a multi-step update is only safe if nothing was changed yet, or if changes are undone. In the example, balances change only after both locks are held.
3. **Timeouts do not replace ordering.** Ordered acquisition never fails; timed acquisition can fail and adds retry logic. Use ordering where you can and timeouts where the order cannot be known in advance, such as locks chosen at run time from user input.

### Thread-pool self-deadlock

Timeouts are also the main defence against a deadlock that involves no locks at all. In a pool with a fixed number of threads, a task that submits another task to the *same* pool and then waits for it can wait forever:

```java title="PoolDeadlock.java"
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

public class PoolDeadlock {
    public static void main(String[] args) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(1);
        Future<String> outer = pool.submit(() -> {
            // The only pool thread is running this task, so "inner" waits in the queue.
            Future<String> inner = pool.submit(() -> "inner result");
            return inner.get();            // waits for a task that can never start
        });
        try {
            System.out.println(outer.get(1, TimeUnit.SECONDS));
        } catch (TimeoutException e) {
            System.out.println("outer task still waiting after 1 s: pool self-deadlock");
        }
        pool.shutdownNow();                // interrupts the stuck worker
        System.out.println("terminated: " + pool.awaitTermination(1, TimeUnit.SECONDS));
    }
}
```

```output
outer task still waiting after 1 s: pool self-deadlock
terminated: true
```

Map it to the conditions. The resource is "a pool thread", and the pool has one. The outer task holds it while waiting for the inner task. The inner task cannot run until a thread is free, and the pool will not take the thread back from the outer task. The cycle is outer → queue slot → outer. The JVM's deadlock detector does not report it, because `inner.get()` is a condition wait, not a lock wait.

A larger pool only moves the threshold: with 10 threads, 10 outer tasks arriving together fill the pool and deadlock the same way. That is why "add more threads" is a wrong fix. Real fixes are to run dependent tasks on a **separate pool**, to avoid blocking inside pool tasks (compose with `CompletableFuture.thenCompose` instead; see [[c3-completablefuture]]), or to use a `ForkJoinPool`, whose `join()` lets the waiting worker run other tasks; see [[c3-forkjoin]]. This pattern is the deadlock end of a wider problem, [[c3-thread-pool-starvation]].

In the demo, the timed `outer.get(1, SECONDS)` turns an infinite hang into an exception the caller can handle, and `shutdownNow()` interrupts the stuck worker so the pool can terminate. In services, every blocking wait on another component, such as `Future.get`, a connection-pool checkout, an HTTP call or a lock acquisition, should have a timeout. A timeout does not remove the bug, but it turns a silent permanent hang into a visible, bounded error that can be logged, alerted on and retried.

### Recovery outside the JVM

Databases are the main example of detection plus recovery. PostgreSQL waits `deadlock_timeout` (1 second by default), then searches the wait-for graph and aborts one transaction in the cycle. The application receives an error and must retry the whole transaction, which is why transactional code should be written to be retried safely. Spring's `@Retryable` or a simple retry loop around the transaction method are common. In distributed systems, where no component sees the whole graph, the equivalent is timeouts and deadlines on every remote call; see [[d7-timeouts-deadlines]].

## In real systems

- **Lock-ordered transfers** appear in ledgers, inventory reservation, and any operation touching two entities. Teams usually order by primary key in both Java locks and SQL (`SELECT … FOR UPDATE` with `ORDER BY id`).
- **Callback deadlocks** happen in event buses, caches with listeners, and GUI toolkits, where a component holds its lock while notifying listeners that call back into it from another thread. The fix is open calls: copy the listener list under the lock and notify outside it.
- **Class initialisation deadlocks**: two classes whose static initialisers each touch the other, initialised from two threads at once, deadlock inside the JVM's initialisation lock. The thread dump shows threads waiting in `<clinit>`. Avoid cyclic static dependencies.
- **Connection-pool deadlocks**: a request takes a connection and, while holding it, calls a method that needs a second connection. With N concurrent requests and N connections, all wait. HikariCP's `connectionTimeout` (30 seconds by default) turns this into an exception.
- **Monitoring**: production JVMs often export a "deadlocked threads" metric via `ThreadMXBean`, and runbooks begin with "take three thread dumps".

## Trade-offs and alternatives

| Approach | Strength | Weakness |
|---|---|---|
| Global lock ordering | No run-time cost, never fails | Needs discipline across the codebase; hard when locks are chosen dynamically |
| One coarse lock | Impossible to deadlock on it | Serialises everything; throughput collapses under contention |
| `tryLock` with timeout and backoff | Works without a known order; recovers | Retry code, possible failures, livelock if backoff is not random |
| Lock-free or immutable design | No locks to deadlock on | Harder to design; only fits some data structures |
| Detection plus abort (databases) | Lets transactions lock freely | Wasted work and retries; needs idempotent transaction code |
| Actors or single-threaded ownership | Each entity owned by one thread; no shared locks | Message-passing design; cycles of synchronous request-reply can still hang |

## Common mistakes

**Ordering by parameter position.** `synchronized (from) { synchronized (to) {…} }` looks consistent but the caller controls which object is `from`. Order by a property of the objects.

**Releasing nothing on a failed `tryLock`.** Calling `tryLock` on the second lock and then waiting or retrying while still holding the first keeps hold-and-wait in place. Always unlock the first lock before backing off.

**Assuming `synchronized` prevents deadlock.** It prevents data races; nested `synchronized` blocks are the most common cause of deadlocks.

**Adding threads to fix a pool deadlock.** It moves the threshold; the deadlock returns under higher load. Separate the pools or stop blocking inside tasks.

**Calling listeners or overridable methods while holding a lock.** The callee can take any lock in any order. Make open calls.

**Using `identityHashCode` without a tie-breaker.** Distinct objects can share a hash; equal hashes need a deterministic fallback.

**Concluding "no deadlock" because the dump has no deadlock section.** Condition waits, external resources, and virtual threads are not covered by the automatic search.

## Interview perspective

**"What is a deadlock and what are the conditions for it?"** Define it as a cycle of threads each waiting for a resource held by the next, then list mutual exclusion, hold and wait, no preemption and circular wait. Strong answers add that all four are necessary and that each prevention strategy removes one.

**"How would you prevent deadlock in a money transfer?"** Order locks by account id; mention the `from == to` case and the non-unique key case; mention the single-lock alternative and its cost; mention the same rule for database rows.

**"How do you find a deadlock in production?"** `jcmd <pid> Thread.print` or `jstack`, look for "Found one Java-level deadlock", map holders and waiters to source lines. Add `ThreadMXBean.findDeadlockedThreads()` for automated alerts, and the limits: condition waits and external resources are not detected.

**"Deadlock vs livelock vs starvation?"** Deadlock: nobody in the cycle progresses, threads are blocked. Livelock: threads are active but keep undoing each other's progress. Starvation: the system progresses but some thread is repeatedly denied. See [[c3-starvation]].

**Follow-up: "Describe a deadlock with only one lock or no locks."** The single-thread executor whose task waits for another task on the same executor; or a thread that holds a monitor and blocks on a queue that only another thread needing that monitor can fill.

```quiz
Q: Two threads each run `transfer(x, y)` which does `synchronized (x) { synchronized (y) { ... } }`. Which change removes the possibility of deadlock?
- [ ] Make both account fields `volatile`
- [ ] Use `ReentrantLock.lock()` instead of `synchronized`
- [x] Lock the two accounts in order of a unique account id, regardless of which is `x`
- [ ] Add `Thread.yield()` between the two lock acquisitions
> Ordering by a property of the accounts removes circular wait, so no cycle can form. `volatile` affects visibility, not locking. `ReentrantLock.lock()` blocks forever just like `synchronized`. `yield` changes timing, which may make the deadlock rarer but not impossible.
```

```quiz
Q: A service hangs. The thread dump has no "Found one Java-level deadlock" section, but every pool thread is WAITING in `Future.get()` called from inside a task on that same pool. What is the most likely diagnosis?
- [ ] There is no deadlock, because the JVM would have reported it
- [x] A thread-pool self-deadlock: tasks hold all pool threads while waiting for queued tasks that need a thread
- [ ] A livelock caused by too many retries
- [ ] Garbage collection is pausing the threads
> The JVM's detector only finds cycles of owned locks. `Future.get()` is a condition wait, so the cycle of "pool threads waiting for tasks that need pool threads" is invisible to it. Livelocked threads would be RUNNABLE, and GC pauses do not show threads parked in `Future.get()`.
```

```quiz
Q: In the dining philosophers problem with forks numbered 0 to 4, why does "always pick up the lower-numbered fork first" prevent deadlock?
- [ ] It guarantees every philosopher eats equally often
- [ ] It removes mutual exclusion on forks
- [x] Philosopher 4 reaches for fork 0 first, so the waits can no longer form a cycle around the table
- [ ] It makes acquisition of the second fork non-blocking
> With a global order, every waiting arrow points to a higher-numbered fork, and a cycle would need some fork to be higher than itself. Forks are still exclusive and acquisition still blocks, and fairness is not guaranteed, which is a separate property.
```

## Practice

1. Change `OrderedTransfer` to lock `from` then `to` and run it until it hangs. Take a dump with `jcmd <pid> Thread.print` and identify the two source lines involved.
2. Write a `transferAll(List<Account> accounts)` that must lock an arbitrary set of accounts. Sort them by id before locking and explain why that is enough.
3. Replace the resource hierarchy in `Philosophers` with a `Semaphore` of four permits around the whole eating step. Explain which Coffman condition the semaphore now breaks.
4. Add a scheduled task to `DeadlockDemo` that checks `findDeadlockedThreads()` every second and prints full stack traces with `getThreadInfo(ids, true, true)`.
5. Rewrite `PoolDeadlock` so the outer work composes the inner work with `CompletableFuture` and never blocks a pool thread.

## Quick revision {#quick-revision}

- Deadlock: a cycle of threads, each waiting for a resource held by the next; nobody in the cycle can ever progress.
- Coffman conditions, all required: mutual exclusion, hold and wait, no preemption, circular wait. Remove one and deadlock is impossible.
- Lock ordering breaks circular wait: give locks a total, stable order (unique id) and always acquire in increasing order. Never order by parameter position.
- Open calls: do not call listeners, callbacks or alien methods while holding a lock.
- Detection: `jcmd <pid> Thread.print`, `jstack`, `kill -3`; look for "Found one Java-level deadlock". `ThreadMXBean.findDeadlockedThreads()` covers monitors and `ReentrantLock`; returns `null` if none.
- Not detected: condition waits (`Future.get`, latches, queues), external resources (DB, connection pools), cross-service cycles, virtual threads in `Thread.print`.
- Dining philosophers: naive left-then-right deadlocks; fixes are resource hierarchy, waiter, at most N−1 diners, or try-and-back-off.
- Timed acquisition: `tryLock(timeout)` and `lockInterruptibly()`; on failure release held locks and back off randomly to avoid livelock.
- Pool self-deadlock: task waits on a task in the same bounded pool; fix with separate pools or non-blocking composition, not more threads.
- Databases detect cycles and abort a victim (PostgreSQL `40P01`, MySQL 1213); retry the transaction and lock rows in key order.

## Key takeaways {#key-takeaways}

- A deadlock needs all four Coffman conditions at once; design your code so at least one can never hold.
- Consistent lock ordering by a unique, stable key is the simplest and cheapest prevention, and the same rule applies to database rows.
- Deadlocks are timing-dependent, so passing tests prove little; prevention must be structural.
- Thread dumps show monitor and `ReentrantLock` cycles directly, but many real hangs (pool self-deadlock, external resources) need manual reading of `WAITING` threads.
- Timeouts turn permanent hangs into recoverable errors; pair them with releasing held locks and randomised backoff.
- The safest lock is the one you never take: immutability, concurrent collections and ownership by a single thread remove the problem at its source.
