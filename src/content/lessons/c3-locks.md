---
summary: The explicit locks in `java.util.concurrent.locks` do what `synchronized` does and more, with timed and interruptible acquisition, several wait conditions per lock, shared read access and optimistic reads. You will learn when each lock is worth its extra ceremony, and how all of them are built on parking threads and the AbstractQueuedSynchronizer framework.
difficulty: advanced
minutes: 60
objectives:
  - Use ReentrantLock correctly, with unlock in finally, tryLock with a timeout and lockInterruptibly
  - Implement a bounded buffer with two Condition objects and explain why it beats a single wait set
  - Choose between ReentrantReadWriteLock, StampedLock and synchronized for a read-heavy structure, and explain upgrade and downgrade rules
  - Compare fair and non-fair locks in terms of throughput and starvation
  - Explain how LockSupport park/unpark and AbstractQueuedSynchronizer implement blocking synchronizers
---

## Introduction

`synchronized` covers most locking needs, but it has fixed limits. A thread waiting to enter a monitor waits forever: it cannot give up after 100 milliseconds, and an interrupt will not get it out. A monitor has exactly one wait set, so producers and consumers that wait for opposite conditions get woken together. Readers exclude each other even when none of them modifies anything. And there is no way to ask for first-come, first-served ordering.

Java 5 added the package `java.util.concurrent.locks` to lift those limits. Its locks are ordinary objects with methods: you call `lock()` and `unlock()` yourself. In exchange for that responsibility you get **timed** and **interruptible** acquisition, any number of **conditions** per lock, **read/write** locks that let readers share, **optimistic** reads that take no lock at all, and an optional **fairness** policy. Underneath, almost all of them are built on one framework, the **AbstractQueuedSynchronizer** (AQS), which in turn blocks threads with `LockSupport.park`.

This lesson teaches each of these in turn. It assumes you know how `synchronized`, monitors and `wait`/`notify` work, because every explicit lock is best understood as a variation on them.

## Before you start

- **Intrinsic locks** — `synchronized`, reentrancy, `wait`/`notify` and guarded blocks. See [[c3-synchronization]].
- **Happens-before** — why a lock also gives visibility. See [[c3-happens-before]].
- **Compare-and-set** — the atomic instruction AQS uses to change lock state. See [[c3-cas]].
- **Interruption** — how threads are asked to stop. See [[c3-interruption]].

## The intuition

Think of `synchronized` as a door with a key on a hook, and explicit locks as a door managed by a receptionist. The receptionist can tell you "it is taken" so you can leave (`tryLock`), let you wait only five minutes (`tryLock(timeout)`), let you leave the queue when your phone rings (`lockInterruptibly`), keep separate waiting rooms for people waiting for different things (`Condition`), let many visitors in at once to look but only one to rearrange (`ReadWriteLock`), or serve people strictly in arrival order (fairness). The cost is that the receptionist does not notice when you leave: you must hand the key back yourself, on every path out.

## Locks and the Lock interface

The interface `java.util.concurrent.locks.Lock` defines the operations: `lock()`, `lockInterruptibly()`, `tryLock()`, `tryLock(long, TimeUnit)`, `unlock()` and `newCondition()`. A `Lock` gives the same memory guarantees as a monitor: a successful `unlock` happens-before every later successful `lock` of the same lock, so writes made in one critical section are visible in the next.

Because nothing releases the lock automatically, every use follows one idiom:

```java
lock.lock();          // outside the try: if lock() throws, there is nothing to unlock
try {
    // critical section
} finally {
    lock.unlock();    // runs on return, break and exceptions
}
```

The `lock()` call sits *before* the `try`. If it were inside and failed (for example `lockInterruptibly` being interrupted), the `finally` would call `unlock` on a lock the thread does not hold and throw `IllegalMonitorStateException`, hiding the real error. A missing `finally` is the most damaging explicit-lock bug: one exception leaves the lock held forever, and every later caller hangs.

## ReentrantLock {#c3-reentrantlock}

`ReentrantLock` is the general-purpose explicit lock: a mutual-exclusion lock with the same basic behaviour as a monitor, including reentrancy, plus the extra acquisition modes. "Reentrant" means what it means for `synchronized`: the owner can lock again, a **hold count** tracks how many times, and the lock is released only after the same number of `unlock` calls.

The program below shows the hold count, a timed `tryLock` that gives up, and `lockInterruptibly` responding to an interrupt:

```java title="TryLockDemo.java"
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.ReentrantLock;

public class TryLockDemo {
    public static void main(String[] args) throws InterruptedException {
        ReentrantLock lock = new ReentrantLock();

        lock.lock();
        lock.lock();                                   // reentrant: hold count goes to 2
        System.out.println("hold count: " + lock.getHoldCount());

        Thread other = new Thread(() -> {
            try {
                boolean got = lock.tryLock(100, TimeUnit.MILLISECONDS);
                System.out.println("other thread acquired? " + got);
                if (got) lock.unlock();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        });
        other.start();
        other.join();                                  // main still holds the lock

        lock.unlock();
        lock.unlock();                                 // one unlock per lock
        System.out.println("locked after two unlocks? " + lock.isLocked());

        lock.lock();
        Thread interruptible = new Thread(() -> {
            try {
                lock.lockInterruptibly();
                try {
                    System.out.println("never printed");
                } finally {
                    lock.unlock();
                }
            } catch (InterruptedException e) {
                System.out.println("lockInterruptibly gave up: interrupted");
            }
        });
        interruptible.start();
        while (!lock.hasQueuedThread(interruptible)) Thread.onSpinWait();
        interruptible.interrupt();
        interruptible.join();
        lock.unlock();
    }
}
```

```output
hold count: 2
other thread acquired? false
locked after two unlocks? false
lockInterruptibly gave up: interrupted
```

Step through it. Main locks twice, so the hold count is 2. The other thread asks for the lock with a 100 ms limit; main still holds it, so after 100 ms `tryLock` returns `false` and the thread can do something else instead of hanging. Two `unlock` calls bring the count to zero. In the last part main holds the lock, the second thread queues in `lockInterruptibly`, main waits until it is really queued (`hasQueuedThread`), then interrupts it. The thread leaves the queue with `InterruptedException`. With plain `lock()` the interrupt would be recorded but the thread would keep waiting.

The acquisition methods differ in exactly two ways, whether they wait and whether an interrupt stops the wait:

| Method | Waits? | Interrupt while waiting |
|---|---|---|
| `lock()` | Until acquired | Ignored (flag stays set) |
| `lockInterruptibly()` | Until acquired | Throws `InterruptedException` |
| `tryLock()` | Never | Not applicable, returns at once |
| `tryLock(t, unit)` | Up to `t` | Throws `InterruptedException` |

`ReentrantLock` also has monitoring methods `synchronized` lacks: `isLocked`, `isHeldByCurrentThread`, `getHoldCount`, `getQueueLength`, `hasQueuedThreads`. They are for assertions, tests and metrics, not for control flow, because the answer can be out of date by the time you use it.

### tryLock and deadlock

Timed `tryLock` is a practical way to back out of a potential deadlock: a transfer between two accounts can try to lock both, and if the second lock is not available in time, release the first, wait a random short time and retry. That converts a permanent deadlock into a retry, but under heavy contention threads can keep backing off in step, which is **livelock** ([[c3-livelock]]). `tryLock` does not remove the need for a consistent lock order ([[c3-lock-ordering]]); it is a safety net.

### When to choose it

Pick `ReentrantLock` over `synchronized` when you need one of: timed or non-blocking acquisition, interruptible acquisition, several conditions, fairness, or lock state for monitoring. Do not pick it for speed: on modern JVMs the two perform similarly. In virtual-thread code on JDK 21 to 23, `ReentrantLock` was also preferred because blocking in `synchronized` pinned the carrier thread; since JDK 24 (JEP 491) that is no longer a reason on its own ([[c3-vt-pinning]]). One more difference shows in thread dumps: a thread waiting for a monitor is `BLOCKED`, while one waiting for a `ReentrantLock` is `WAITING` (parked), listed with the lock's AQS object.

## Condition {#c3-lock-condition}

A **Condition** is a wait set that belongs to an explicit lock. It plays the role that `wait`/`notify` play for a monitor: a thread holding the lock calls `await()` to release it and sleep until signalled, and another thread holding the lock calls `signal()` or `signalAll()` to wake waiters. The difference is that one lock can have **many** conditions, created with `lock.newCondition()`, each with its own queue of waiters.

That fixes the problem of the monitor-based bounded buffer, where producers waiting for "not full" and consumers waiting for "not empty" share one wait set and must be woken together with `notifyAll`. With two conditions, a consumer wakes exactly one producer and vice versa:

```java title="ConditionBuffer.java"
import java.util.concurrent.locks.Condition;
import java.util.concurrent.locks.ReentrantLock;

public class ConditionBuffer {
    private final int[] items;
    private int head, tail, count;
    private final ReentrantLock lock = new ReentrantLock();
    private final Condition notFull = lock.newCondition();
    private final Condition notEmpty = lock.newCondition();

    ConditionBuffer(int capacity) { items = new int[capacity]; }

    public void put(int x) throws InterruptedException {
        lock.lock();
        try {
            while (count == items.length) notFull.await();   // releases lock while waiting
            items[tail] = x;
            tail = (tail + 1) % items.length;
            count++;
            notEmpty.signal();                                // wake one taker, not putters
        } finally {
            lock.unlock();
        }
    }

    public int take() throws InterruptedException {
        lock.lock();
        try {
            while (count == 0) notEmpty.await();
            int x = items[head];
            head = (head + 1) % items.length;
            count--;
            notFull.signal();
            return x;
        } finally {
            lock.unlock();
        }
    }

    public static void main(String[] args) throws InterruptedException {
        ConditionBuffer buf = new ConditionBuffer(3);
        Thread producer = new Thread(() -> {
            try {
                for (int i = 1; i <= 1000; i++) buf.put(i);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        });
        producer.start();
        long sum = 0;
        for (int i = 0; i < 1000; i++) sum += buf.take();
        producer.join();
        System.out.println("sum = " + sum);
    }
}
```

```output
sum = 500500
```

This is essentially how `ArrayBlockingQueue` is written in the JDK. `signal` is safe here, where `notify` was risky, because everyone waiting on `notEmpty` waits for the same thing, so whichever taker is woken can use the new item.

The rules mirror the monitor rules exactly. You must hold the lock to call `await` or `signal`; `ReentrantLock`'s conditions throw `IllegalMonitorStateException` otherwise. `await` releases the lock fully, even if held reentrantly, and reacquires it with the same hold count before returning. The specification permits **spurious wakeups**, so `await` always goes in a `while` loop that re-checks the guard ([[c3-spurious-wakeup]]). Signals are not remembered if nobody is waiting.

Conditions add useful variants: `await(time, unit)` and `awaitNanos(nanos)`, which returns the remaining time so a loop can keep one overall deadline; `awaitUntil(Date)`; and `awaitUninterruptibly()`. Never call `wait()` on a `Condition` object by mistake: it is also an `Object`, so `notEmpty.wait()` compiles, but it uses the condition object's *monitor*, which you do not hold, and throws.

## ReadWriteLock {#c3-readwritelock}

Many shared structures are read far more often than written: a configuration snapshot, a routing table, an in-memory cache. Readers do not interfere with each other, so making them take turns wastes parallelism. A **read-write lock** is a pair of locks: a **read lock** that any number of threads can hold together, and a **write lock** that is exclusive, held by one thread with no readers. The JDK's implementation is `ReentrantReadWriteLock`.

```java title="RwDemo.java"
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.locks.ReentrantReadWriteLock;

public class RwDemo {
    public static void main(String[] args) throws InterruptedException {
        ReentrantReadWriteLock rw = new ReentrantReadWriteLock();
        CountDownLatch bothReading = new CountDownLatch(2);
        CountDownLatch release = new CountDownLatch(1);

        Runnable reader = () -> {
            rw.readLock().lock();
            try {
                bothReading.countDown();
                release.await();               // hold the read lock until main says go
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            } finally {
                rw.readLock().unlock();
            }
        };
        Thread r1 = new Thread(reader), r2 = new Thread(reader);
        r1.start(); r2.start();
        bothReading.await();
        System.out.println("readers holding at once: " + rw.getReadLockCount());
        System.out.println("writer can enter now? " + rw.writeLock().tryLock());
        release.countDown();
        r1.join(); r2.join();

        // Upgrade is not supported: a read-lock holder cannot take the write lock.
        rw.readLock().lock();
        System.out.println("upgrade while reading? " + rw.writeLock().tryLock());
        rw.readLock().unlock();

        // Downgrade is supported: take read while holding write, then drop write.
        rw.writeLock().lock();
        rw.readLock().lock();
        rw.writeLock().unlock();
        System.out.println("after downgrade: write held? " + rw.isWriteLocked()
                + ", reads held: " + rw.getReadLockCount());
        rw.readLock().unlock();
    }
}
```

```output
readers holding at once: 2
writer can enter now? false
upgrade while reading? false
after downgrade: write held? false, reads held: 1
```

Two readers hold the read lock at the same time; while they do, the write lock is unavailable. The next two parts show the most important rules. **Upgrading**, acquiring the write lock while holding the read lock, is not supported: the `tryLock` fails even though this thread is the only reader. With a blocking `writeLock().lock()` it would wait forever for itself to stop reading, a self-deadlock; and if two readers both tried to upgrade, each would wait for the other. To change data you read, release the read lock, take the write lock and **re-check** the data, because another writer may have changed it in between. **Downgrading** is allowed: holding the write lock, take the read lock, then release the write lock. That lets a writer publish a change and keep reading a consistent view without letting another writer in between.

Both locks are reentrant (up to 65,535 holds each), and only the write lock supports `newCondition()`. In the default non-fair mode, the implementation has a heuristic that makes a new reader wait if the thread at the head of the queue is a writer, which reduces but does not eliminate **writer starvation** under a constant stream of readers. The fair mode serves waiting threads roughly in arrival order.

A read-write lock is not automatically faster. Acquiring the read lock still performs an atomic update on shared state, so many readers on many cores contend on that one cache line. When critical sections are tiny, a plain lock is often as fast and simpler. Read-write locks pay off when reads are frequent, relatively long and writes rare. And for the most common case, a shared map, `ConcurrentHashMap` beats `ReentrantReadWriteLock` around a `HashMap` ([[c3-concurrenthashmap]]).

## StampedLock {#c3-stampedlock}

`StampedLock` (Java 8) is a lock with three modes, write, read and **optimistic read**, where every acquisition returns a `long` **stamp** that you pass back to release or validate. Its distinctive feature is the optimistic read: a reader takes no lock at all, reads the fields, and then asks whether any writer acquired the lock in the meantime. If not, the read was consistent and cost almost nothing. If so, it retries under a real read lock.

```java title="Point.java"
import java.util.concurrent.locks.StampedLock;

public class Point {
    private double x, y;
    private final StampedLock sl = new StampedLock();

    void move(double dx, double dy) {
        long stamp = sl.writeLock();
        try {
            x += dx;
            y += dy;
        } finally {
            sl.unlockWrite(stamp);
        }
    }

    double distanceFromOrigin() {
        long stamp = sl.tryOptimisticRead();   // no lock taken, just a version number
        double cx = x, cy = y;                  // copy fields into locals first
        if (!sl.validate(stamp)) {              // a write happened: copies may be torn
            stamp = sl.readLock();
            try {
                cx = x;
                cy = y;
            } finally {
                sl.unlockRead(stamp);
            }
        }
        return Math.sqrt(cx * cx + cy * cy);
    }

    public static void main(String[] args) {
        Point p = new Point();
        p.move(3, 4);
        System.out.println("distance = " + p.distanceFromOrigin());

        long s = p.sl.tryOptimisticRead();
        System.out.println("valid before write: " + p.sl.validate(s));
        p.move(1, 1);
        System.out.println("valid after write:  " + p.sl.validate(s));
    }
}
```

```output
distance = 5.0
valid before write: true
valid after write:  false
```

Internally the stamp is a version counter. `tryOptimisticRead` returns the current version (or zero if a writer holds the lock), each write lock acquisition changes it, and `validate` checks that it is unchanged. The main method shows that directly: the stamp taken before `move(1, 1)` is invalid afterwards.

The pattern has strict rules. Read **all** fields into locals before validating, then use only the locals; between the read and the validate, the values may be a mix of old and new (a **torn read**), so you must not act on them, for example by indexing an array with them, until validation succeeds. Optimistic reads are only safe for reading simple fields that a concurrent write cannot make dangerous to read.

`StampedLock` is **not reentrant**: a thread holding the write lock that tries to take it again deadlocks itself. It does not support `Condition`s, and its stamps are not tied to an owner thread. It also offers `tryConvertToWriteLock(stamp)`, which upgrades when possible, unlike `ReentrantReadWriteLock`. Use it in performance-sensitive, read-dominated code you have measured, inside a small class, as the JDK documentation intends; do not use it as a drop-in replacement for `ReentrantLock`.

## Fair vs Non-Fair Locks {#c3-fairness}

A lock is **fair** when it grants access to waiting threads in the order they started waiting; it is **non-fair** when a thread that arrives just as the lock is released can take it ahead of threads already queued, called **barging**. `ReentrantLock` and `ReentrantReadWriteLock` are non-fair by default; `new ReentrantLock(true)` creates a fair one. `synchronized` makes no fairness promise at all.

Non-fair is the default because it is much faster under contention. When a lock is released, waking a parked thread takes the operating system microseconds; during that gap, a thread that is already running can grab the lock, do its short critical section and release it, often before the woken thread is even scheduled. The lock stays busy instead of idle. A fair lock forbids this and forces every hand-off through a slow wake-up, so throughput under contention can drop by a large factor.

| | Non-fair (default) | Fair |
|---|---|---|
| Who gets a released lock | Any arriving thread, else the queue head | The longest-waiting thread |
| Throughput under contention | High | Considerably lower |
| Starvation | Possible in principle | Avoided among lock waiters |
| Latency spread | Wider | More predictable |

The cost of non-fairness is that one unlucky thread can, in principle, be overtaken many times, which is **starvation** ([[c3-starvation]]). In practice the queue head usually gets the lock reasonably soon. Choose a fair lock when bounded waiting really matters more than throughput, and measure the effect.

Three fine points. Fairness covers only the order of acquiring the lock; it does not make the thread scheduler fair, so a fair lock can still be held repeatedly by the thread the OS keeps running. The untimed `tryLock()` **barges even on a fair lock**; use `tryLock(0, TimeUnit.SECONDS)` to respect fairness. And fairness does not prevent deadlock. See also [[c3-fairness-throughput]] and [[c3-priority-inversion]].

## LockSupport park/unpark {#c3-locksupport}

`java.util.concurrent.locks.LockSupport` is the low-level primitive that explicit locks use to block and wake threads. It has two core operations. `park()` suspends the current thread until a **permit** is available, and consumes it. `unpark(thread)` makes the permit available for that thread. Each thread has at most one permit: it is a single bit, not a counter.

Unlike `wait`/`notify`, park and unpark need no lock, and the order of the calls does not matter: an `unpark` that arrives before the `park` is not lost, because it leaves the permit set and the later `park` returns immediately. That removes the lost-wakeup race that forced `wait` to require holding a monitor.

```java title="ParkDemo.java"
import java.util.concurrent.locks.LockSupport;

public class ParkDemo {
    public static void main(String[] args) throws InterruptedException {
        // A permit given before park() makes the next park() return at once.
        LockSupport.unpark(Thread.currentThread());
        LockSupport.park();
        System.out.println("park returned immediately: permit was waiting");

        // Permits do not accumulate: two unparks still give only one permit.
        LockSupport.unpark(Thread.currentThread());
        LockSupport.unpark(Thread.currentThread());
        LockSupport.park();
        long t0 = System.nanoTime();
        LockSupport.parkNanos(50_000_000);     // no permit left: waits ~50 ms
        System.out.println("second park waited: " + ((System.nanoTime() - t0) >= 40_000_000));

        Thread sleeper = new Thread(() -> {
            LockSupport.park();
            System.out.println("worker woke up");
        });
        sleeper.start();
        while (sleeper.getState() != Thread.State.WAITING) Thread.onSpinWait();
        System.out.println("worker state: " + sleeper.getState());
        LockSupport.unpark(sleeper);
        sleeper.join();
    }
}
```

```output
park returned immediately: permit was waiting
second park waited: true
worker state: WAITING
worker woke up
```

The second line is only very likely, not guaranteed: `park` may also return **spuriously**, for no reason, so a spurious early return would print `false`. That is part of the contract. `park` also returns, without throwing, when the thread is interrupted, and it leaves the interrupt flag set. Code that parks therefore always loops: `while (!conditionMet) LockSupport.park(this);`, checking `Thread.interrupted()` if it should respond to interrupts. The `park(Object blocker)` overloads record what the thread is waiting for so thread dumps can show it ("parking to wait for <...ReentrantLock$NonfairSync>").

A parked thread is `WAITING` (or `TIMED_WAITING` for `parkNanos` and `parkUntil`). For virtual threads, parking is what lets the thread unmount from its carrier. Application code rarely calls `LockSupport` directly; it is the building block for AQS and for custom synchronizers.

## AbstractQueuedSynchronizer {#c3-aqs}

`AbstractQueuedSynchronizer` (AQS) is the framework most `java.util.concurrent` synchronizers are built on. It manages the hard part, a queue of waiting threads with parking, waking, timeouts, interruption and conditions, around a single `volatile int` called **state**. A synchronizer built on AQS only decides what `state` means and when a thread may acquire or release.

`ReentrantLock` uses `state` as the hold count (0 means free). `Semaphore` uses it as the number of permits, `CountDownLatch` as the remaining count, and `ReentrantReadWriteLock` splits it into 16 bits of read holds and 16 bits of write holds. `ThreadPoolExecutor`'s workers also use it. `StampedLock` is a notable exception with its own implementation.

A subclass overrides a few protected methods:

| Method | Mode | Meaning |
|---|---|---|
| `tryAcquire(arg)` | Exclusive | Try to take; return true on success |
| `tryRelease(arg)` | Exclusive | Release; return true if waiters may now proceed |
| `tryAcquireShared(arg)` | Shared | Negative: fail; zero or more: success |
| `tryReleaseShared(arg)` | Shared | Release; return true if waiters may now proceed |
| `isHeldExclusively()` | Exclusive | Needed for conditions |

AQS supplies the public `acquire`, `acquireInterruptibly`, `tryAcquireNanos`, `release` and their shared versions. `acquire` calls your `tryAcquire`; if it fails, AQS enqueues the thread and parks it, and each `release` that succeeds unparks the next waiter, which calls `tryAcquire` again. A minimal non-reentrant mutex shows how little the subclass writes:

```java title="Mutex.java"
import java.util.concurrent.locks.AbstractQueuedSynchronizer;

public class Mutex {
    // state 0 = free, 1 = held. AQS supplies the queue, parking and wake-ups.
    private static final class Sync extends AbstractQueuedSynchronizer {
        @Override
        protected boolean tryAcquire(int ignored) {
            if (compareAndSetState(0, 1)) {
                setExclusiveOwnerThread(Thread.currentThread());
                return true;
            }
            return false;
        }

        @Override
        protected boolean tryRelease(int ignored) {
            if (getExclusiveOwnerThread() != Thread.currentThread()) {
                throw new IllegalMonitorStateException();
            }
            setExclusiveOwnerThread(null);
            setState(0);                       // volatile write publishes the critical section
            return true;
        }
    }

    private final Sync sync = new Sync();
    public void lock()   { sync.acquire(1); }
    public void unlock() { sync.release(1); }

    static int counter = 0;

    public static void main(String[] args) throws InterruptedException {
        Mutex m = new Mutex();
        Runnable work = () -> {
            for (int i = 0; i < 500_000; i++) {
                m.lock();
                try {
                    counter++;
                } finally {
                    m.unlock();
                }
            }
        };
        Thread[] ts = new Thread[4];
        for (int i = 0; i < ts.length; i++) (ts[i] = new Thread(work)).start();
        for (Thread t : ts) t.join();
        System.out.println("counter = " + counter);
    }
}
```

```output
counter = 2000000
```

Four threads make two million increments with no lost updates. `tryAcquire` uses `compareAndSetState(0, 1)`: only one thread can change 0 to 1, so only one wins. `tryRelease` writes `state` back to 0 last; because `state` is volatile, that write happens-before the next successful compare-and-set that reads it, which is how an AQS lock provides visibility.

### The queue

The wait queue is a variant of the **CLH queue** (after Craig, Landin and Hagersten): a doubly linked list of nodes, one per waiting thread, with a head and a tail. Enqueueing appends a node to the tail with a compare-and-set, so threads join without a lock. The thread at the front tries to acquire; the others park. A release unparks the successor of the head. The JDK 14 rewrite of AQS simplified the details, but the shape is the same.

```mermaid title="ReentrantLock acquire through AQS"
flowchart TD
    A["lock()"] --> B{"CAS state 0 to 1?"}
    B -- yes --> C["owner = current thread"]
    B -- "no, owner is me" --> D["state + 1 (reentry)"]
    B -- no --> E["enqueue node at tail"]
    E --> F["park thread"]
    F --> G["unparked by release"]
    G --> B
```

Fairness is a one-line difference in this design: a fair `tryAcquire` refuses to compare-and-set when other threads are queued ahead (`hasQueuedPredecessors()`), while the non-fair version tries the compare-and-set first. AQS also provides `ConditionObject`, the implementation of `Condition`: `await` moves a thread from the lock queue to a condition queue and fully releases the state; `signal` moves it back to the lock queue.

You will seldom write an AQS subclass at work, since the JDK already provides latches, semaphores, barriers and locks ([[c3-synchronizers]]). Knowing AQS explains why they all share the same interruption, timeout and thread-dump behaviour.

## In real systems

`ReentrantLock` appears throughout the JDK and libraries: `ArrayBlockingQueue` and `LinkedBlockingQueue` use it with two conditions, `ThreadPoolExecutor` uses a main lock for its worker set, and connection pools use timed acquisition so a request fails fast with "timeout waiting for connection" rather than hanging. Read-write locks guard read-mostly registries and configuration that is swapped occasionally, though many teams prefer replacing an immutable snapshot through a `volatile` or `AtomicReference` field, which gives readers no locking at all. `StampedLock` shows up in performance-tuned code such as geometry or metrics structures with tiny, frequent reads.

Operationally, explicit locks are easier to observe: `getQueueLength()` can feed a metric, and thread dumps show the AQS object each parked thread waits for, plus "Locked ownable synchronizers" for each thread that owns one, which `jstack -l` prints.

## Trade-offs and alternatives

Explicit locks are more flexible and more dangerous. Their flexibility is timed and interruptible waits, multiple conditions, shared modes and introspection. Their danger is that release is your job, and that structure is no longer enforced: you can lock in one method and unlock in another, which is occasionally useful (hand-over-hand locking through a linked list) and usually a source of bugs.

Use `synchronized` for simple critical sections; `ReentrantLock` when you need its features; `ReentrantReadWriteLock` for read-heavy, longer critical sections; `StampedLock` only after measuring. Consider alternatives first: atomics and `LongAdder` for counters ([[c3-atomics]], [[c3-longadder]]), `ConcurrentHashMap` for maps, `BlockingQueue` for hand-offs, and higher-level synchronizers such as `Semaphore` and `CountDownLatch`.

## Common mistakes

> [!MISTAKE] Unlocking outside finally, or locking inside try
> `lock.lock(); doWork(); lock.unlock();` leaks the lock when `doWork` throws, and every later caller blocks forever. Always `lock()` immediately before `try`, and `unlock()` in `finally`.

**Unlocking from the wrong thread.** `ReentrantLock.unlock` by a non-owner throws `IllegalMonitorStateException`. Locks are owned by threads, so an asynchronous callback cannot release a lock taken by the request thread. (`Semaphore` and `StampedLock` have no owner, which is a different trap.)

**Upgrading a read lock.** Calling `writeLock().lock()` while holding the read lock of `ReentrantReadWriteLock` deadlocks the thread. Release the read lock first and re-check after acquiring the write lock.

**Using a StampedLock reentrantly, or acting on unvalidated optimistic reads.** It is not reentrant; and values read optimistically must not be used until `validate` succeeds.

**Calling `wait()` or `notify()` on a lock or condition.** They compile because these are objects, but they use the object's monitor, not the lock. Use `await` and `signal`.

**Assuming tryLock ends deadlocks.** It only lets you back out; without a lock order you can still get livelock and wasted work.

**Turning on fairness by default.** It can reduce throughput substantially; use it only when ordering matters and you have measured.

## Interview perspective

**"Why use ReentrantLock instead of synchronized?"** Name concrete features: `tryLock` with a timeout, `lockInterruptibly`, multiple `Condition`s, fairness, and queue introspection. Add that performance is no longer a reason, and that since JDK 24 virtual-thread pinning is not either. Always mention `unlock` in `finally`.

**"How would you implement a bounded blocking queue?"** One lock, two conditions, `while` loops around `await`, `signal` on the opposite condition. Explain why that beats `notifyAll` on a single monitor.

**"When is a read-write lock appropriate, and what can go wrong?"** Read-heavy, write-rare data with non-trivial read sections. Pitfalls: no upgrade, writer starvation, and reader contention on the lock state making it no faster than a mutex for short reads.

**"Explain StampedLock's optimistic read."** Get a stamp, copy fields to locals, validate, fall back to a read lock if invalid. Mention non-reentrancy and no conditions.

**"What is AQS?"** A framework with a volatile `int` state changed by compare-and-set and a CLH-style FIFO queue of parked threads; subclasses define `tryAcquire`/`tryRelease` (or shared versions). `ReentrantLock`, `Semaphore`, `CountDownLatch` and `ReentrantReadWriteLock` use it.

**"Fair versus non-fair?"** Non-fair allows barging for throughput; fair is FIFO with less starvation and lower throughput; untimed `tryLock` barges anyway.

## Practice

1. Write `transfer(Account from, Account to, long amount)` using `tryLock` with a timeout on both accounts' `ReentrantLock`s, releasing and retrying with a random back-off. Then rewrite it with a consistent lock order and compare.
2. Build a cache using `ReentrantReadWriteLock` with a `computeIfAbsent`-style method: check under the read lock, and on a miss, take the write lock and check again before computing.
3. Turn `Mutex` into a reentrant lock by storing a hold count in `state`, and add an `isHeldExclusively` override so it can support `Condition`s.
4. Measure throughput of a fair and a non-fair `ReentrantLock` with eight threads incrementing a counter for two seconds, and explain the difference.

```quiz
Q: Why does `lock.lock()` go immediately before the `try` block rather than inside it?
- [ ] Because `lock()` must not be called inside a try block
- [x] So that if acquiring the lock fails, the `finally` does not call `unlock()` on a lock this thread never held
- [ ] So the lock is acquired faster
- [ ] Because `finally` blocks cannot see variables declared in `try`
> If `lockInterruptibly()` is interrupted inside the try, the finally would run `unlock()` without ownership and throw `IllegalMonitorStateException`, masking the original problem. Putting it before `try` means the finally runs only once the lock is held.
```

```quiz
Q: A thread holds the read lock of a `ReentrantReadWriteLock` and calls `writeLock().lock()`. What happens?
- [ ] The lock upgrades atomically because the thread is the only reader
- [ ] It throws IllegalMonitorStateException
- [x] It blocks forever, because the write lock waits for all readers, including itself, to release
- [ ] It succeeds, because both locks are reentrant
> `ReentrantReadWriteLock` does not support upgrading. The write lock needs zero readers, and the thread's own read hold never goes away while it waits. Downgrading, write then read, is the supported direction.
```

```quiz
Q: What does `LockSupport.unpark(t)` do if thread `t` has not yet called `park()`?
- [ ] Nothing; the wake-up is lost
- [x] It makes t's permit available, so t's next `park()` returns immediately
- [ ] It queues one wake-up per call, so two unparks allow two parks to return
- [ ] It throws IllegalStateException
> Each thread has a single-bit permit. An early unpark sets it and the next park consumes it, which avoids lost wake-ups. Permits do not accumulate, so a second unpark before the park adds nothing.
```

## Quick revision {#quick-revision}

- `Lock` gives the same mutual exclusion and happens-before as a monitor, but you release it: `lock()` before `try`, `unlock()` in `finally`.
- ReentrantLock: hold count, `tryLock()`, `tryLock(t, unit)`, `lockInterruptibly()`, conditions, fairness, introspection.
- Condition: per-lock wait sets; `await` in `while`; `signal`/`signalAll` need the lock; `awaitNanos` returns remaining time.
- Two conditions (`notFull`, `notEmpty`) let `signal` replace `notifyAll`.
- ReentrantReadWriteLock: many readers or one writer; no upgrade (deadlock), downgrade allowed; writer starvation reduced, not prevented.
- StampedLock: write, read and optimistic read; validate the stamp before using copied values; not reentrant, no conditions.
- Non-fair (default) allows barging, higher throughput; fair is FIFO, slower; untimed `tryLock()` barges on fair locks.
- LockSupport: one permit per thread; unpark before park is not lost; park can return spuriously or on interrupt (no exception).
- AQS: volatile `int` state + CAS + CLH-style queue of parked threads; subclasses implement `tryAcquire`/`tryRelease` or shared versions.
- Built on AQS: ReentrantLock, ReentrantReadWriteLock, Semaphore, CountDownLatch; StampedLock is not.

## Key takeaways {#key-takeaways}

- Explicit locks exist for the cases `synchronized` cannot handle: giving up, being interrupted, waiting on several conditions, sharing reads and choosing fairness.
- Their price is manual release; the `lock(); try { … } finally { unlock(); }` idiom is not optional.
- Conditions are monitors' wait sets done right: one per predicate, still awaited in a `while` loop.
- Read-write and stamped locks pay off only for read-heavy workloads you have measured; know their upgrade and reentrancy rules before using them.
- Non-fair locks are the default because barging keeps the lock busy; fairness trades throughput for predictable waiting.
- Under the hood, park/unpark and AQS's state-plus-queue design implement nearly every blocking synchronizer in `java.util.concurrent`.
