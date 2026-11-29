---
summary: Starvation is when the system as a whole keeps making progress but one thread or task is repeatedly denied the lock, CPU or worker it needs. You will learn where starvation comes from in Java, how it differs from deadlock and livelock, why priority inversion happens, and how to trade throughput for fairness deliberately.
difficulty: advanced
minutes: 50
objectives:
  - Distinguish starvation, deadlock and livelock by what the threads are doing and whether the system progresses
  - Identify common starvation sources in Java, including non-fair locks, read-write locks and shared executors
  - Explain livelock and fix it with randomised backoff
  - Explain priority inversion and the role of priority inheritance
  - Choose between fair and non-fair locking using measured throughput and latency
---

## Introduction

A reporting service shares one thread pool between two kinds of work: user requests that take a few milliseconds, and nightly export jobs that take minutes each. One night a hundred export jobs are queued. Nothing deadlocks, CPU usage looks healthy, and the pool is busy doing real work. But a user who clicks "refresh" waits for every export ahead of them in the queue, and their request times out. The system is making progress; that user is not.

That is **starvation**: a thread or task that is ready to make progress is denied the resource it needs for an unbounded or unacceptably long time, because other threads keep getting it first. The resource can be a lock, a CPU core, a worker thread in a pool, or a database connection.

Starvation sits beside two other **liveness failures** (failures where the program stays correct but stops making the progress it should). In a [[c3-deadlocks|deadlock]], a set of threads wait for each other in a cycle and none of them can ever proceed. In a **livelock**, threads keep running and changing state, but in a way that undoes each other's work, so nothing completes. In starvation, the program as a whole proceeds, and only some participants are left behind.

Starvation is harder to spot than deadlock. There is no cycle to find and no thread is stuck forever in a thread dump; the starved thread may get the lock eventually, after seconds instead of microseconds. It shows up as latency outliers, timeouts on one kind of request, stale caches, or a housekeeping job that never seems to run. This lesson covers its main causes, the two related failures (livelock and priority inversion), and the central trade-off behind every fix: fairness costs throughput.

## Before you start

- [[c3-deadlocks]] — the deadlock definition, so the differences in this lesson are clear.
- [[c3-locks]] — `ReentrantLock`, read-write locks and the fairness flag; this lesson builds on [[c3-fairness]].
- [[c3-thread-pools]] — how an executor's queue and worker threads interact.
- [[c3-thread-lifecycle]] — thread states such as `RUNNABLE` and `WAITING`.

## The intuition

Picture a busy café counter with no queue: whoever reaches the counter when the barista looks up gets served. Most of the time this is efficient, since the barista never waits for a customer to walk forward. But a shy customer who steps back every time someone else pushes in might never be served, even though the café is serving drinks all day. That is starvation. A formal queue fixes it: everyone is served in arrival order. The price is that the barista sometimes waits for the next customer in line to walk up even though someone else is standing right there.

Now picture two very polite people meeting in a corridor. Both step left to let the other pass, then both step right, then left again. Both are moving constantly, yet neither gets anywhere. That is livelock.

The analogies stop working on one point: people notice when they are being skipped, and threads do not. A starving thread does not complain; it only gets slower. You find starvation by measuring wait times, not by reading the code.

## What causes starvation

Starvation always has the same shape: a resource is handed out by a policy that does not guarantee every waiter a turn. The common Java sources are below.

**Non-fair locks.** `synchronized` and `new ReentrantLock()` are non-fair. When a lock is released, a thread that happens to request it at that moment can take it ahead of threads that have been waiting in the queue. This is called **barging**. Barging is fast, because the running thread does not have to be descheduled and a sleeping thread woken, but it means a waiting thread can lose the race many times in a row. With a fair lock, `new ReentrantLock(true)`, the lock goes to the longest-waiting thread. The fairness section below measures the cost.

**Read-write locks.** A read-write lock lets many readers in at once but a writer needs exclusive access, so a writer must wait until no reader holds the lock. If readers arrive continuously and overlap, a naive implementation never reaches the moment of zero readers, and the writer starves. Java's `ReentrantReadWriteLock` reduces this: in non-fair mode, a new reader blocks if the thread at the head of the wait queue is a writer, and in fair mode the lock is granted in arrival order. Its documentation still says non-fair mode may postpone readers or writers indefinitely, because that heuristic is not a guarantee. `StampedLock` has no fairness policy at all. The result in practice: a cache refreshed by a writer under a read-heavy load can stay stale far longer than expected. See [[c3-readwritelock]] and [[c3-stampedlock]].

**Shared executors and queues.** A thread pool serves tasks from a queue, usually in arrival order. A short, urgent task submitted behind long ones waits for all of them. The pool is fully used and nothing is wrong with it; the task is simply behind the wrong neighbours. This happens with a single-threaded `ScheduledExecutorService` too: one slow scheduled task delays every other task scheduled on it.

```java title="QueueStarvation.java"
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class QueueStarvation {
    public static void main(String[] args) throws Exception {
        ExecutorService single = Executors.newSingleThreadExecutor();
        for (int i = 0; i < 3; i++) {
            single.submit(() -> sleep(200));     // slow batch jobs, queued first
        }
        long submitted = System.nanoTime();
        var quick = single.submit(() -> (System.nanoTime() - submitted) / 1_000_000);
        long waitedMs = quick.get();
        System.out.println("quick task waited at least 600 ms: " + (waitedMs >= 600));
        single.shutdown();
    }

    static void sleep(long ms) {
        try { Thread.sleep(ms); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
    }
}
```

```output
quick task waited at least 600 ms: true
```

The quick task needs almost no time to run, but it is measured from submission, and it cannot start until the three 200 ms jobs ahead of it finish. Scale this up to a shared pool with thousands of slow tasks and the quick task can wait minutes. The fix is not a bigger pool, which only shifts the threshold, but **isolation**: give latency-sensitive work its own pool so slow work cannot queue in front of it. That pattern is called a bulkhead; see [[c3-pool-isolation]] and [[c3-thread-pool-starvation]].

**CPU oversubscription.** When there are far more runnable threads than cores, the operating system scheduler time-slices them. Linux schedulers are designed to be fair between threads, so true CPU starvation of an ordinary thread is rare, but a thread doing a small amount of work per time slice is still delayed by every other runnable thread. Hundreds of busy threads on eight cores make every one of them slow. Right-sizing pools for CPU work (about one thread per core) avoids this; see [[c3-pool-sizing]].

**Thread priorities.** Java offers `Thread.setPriority(1..10)`, but priorities are only hints to the operating system. On Linux, HotSpot ignores them by default, and on other systems their effect varies. Virtual threads always have priority `NORM_PRIORITY`, and `setPriority` has no effect on them. Priorities are therefore neither a reliable cause of starvation in server Java nor a reliable fix for it.

| Cause | Symptom | Mitigation |
|---|---|---|
| Non-fair lock barging | Some threads show long lock-wait outliers | Shorter critical sections; fair lock if measured necessary |
| Read-heavy read-write lock | Writer waits a long time; stale data | Fair mode, shorter read sections, copy-on-write or immutable snapshots |
| Shared pool or single-thread scheduler | Short tasks time out behind long ones | Separate pools per workload, priority queue, deadlines and rejection |
| CPU oversubscription | Everything slow, high run-queue length | Size CPU pools to cores; use backpressure |
| Thread priorities | Unpredictable behaviour across platforms | Do not rely on priorities; isolate workloads instead |

To detect starvation, measure **waiting**, not running. Useful signals are executor queue depth and task wait time (time from submit to start), lock wait time (Java Flight Recorder records `jdk.JavaMonitorEnter` and `jdk.ThreadPark` events above a threshold), and per-request latency percentiles split by request type. A thread dump can help too: a thread that appears in `BLOCKED` on the same monitor across several dumps, while the monitor's owner changes, is losing the race repeatedly. See [[c3-pool-metrics]].

## Livelock {#c3-livelock}

A **livelock** is a liveness failure in which threads are not blocked, but they keep reacting to each other in a way that prevents any of them from completing its work. In a deadlock, threads sit still. In a livelock, they are busy: they run, change state, retry, and use CPU, yet the useful work count stays at zero.

The corridor example is the classic picture, and it has a direct software equivalent. Suppose two threads each need two locks, and each uses the polite "try and back off" strategy from [[c3-timeouts-deadlocks]]: take your first lock, try the second, and if it is busy, release the first and retry. If the two threads always retry after exactly the same delay, they can collide forever: both take their first lock, both find the second busy, both release, both wait the same time, both try again.

The program below models two such workers tick by tick in a single thread, so the result is deterministic. A tick is one attempt. When both workers attempt on the same tick, both collide and back off; if only one attempts, it gets both resources.

```java title="LivelockSim.java"
import java.util.Random;

public class LivelockSim {
    // Two workers each need both resources. Each grabs "its" resource, sees the
    // other one taken, politely releases, and tries again on the next tick.
    public static void main(String[] args) {
        System.out.println("fixed retry delay: " + simulate(null));
        System.out.println("random retry delay: " + simulate(new Random(42)));
    }

    static String simulate(Random rnd) {
        int nextTry0 = 0, nextTry1 = 0;
        for (int tick = 0; tick < 1_000; tick++) {
            boolean try0 = tick == nextTry0, try1 = tick == nextTry1;
            if (try0 && try1) {
                // Both grab their first resource, both see a conflict, both back off.
                nextTry0 = tick + 1 + (rnd == null ? 0 : rnd.nextInt(4));
                nextTry1 = tick + 1 + (rnd == null ? 0 : rnd.nextInt(4));
            } else if (try0 || try1) {
                return "worker " + (try0 ? 0 : 1) + " got both resources at tick " + tick;
            }
        }
        return "no progress after 1000 ticks";
    }
}
```

```output
fixed retry delay: no progress after 1000 ticks
random retry delay: worker 1 got both resources at tick 1
```

With a fixed delay the workers stay in perfect lockstep, so every attempt collides: 1,000 attempts each and no work done. With a random delay of 0 to 3 extra ticks, their attempts soon fall on different ticks and one of them succeeds (here at the second tick, with seed 42; other seeds take a few more ticks). Real threads rarely stay in perfect lockstep for long, because scheduling adds its own jitter, but under load near-lockstep collisions can repeat often enough to burn most of the CPU on retries. The simulation shows the mechanism without depending on timing.

The standard cure is **randomised backoff**, often **exponential backoff with jitter**: after the n-th consecutive failure, wait a random time between 0 and some base × 2ⁿ, up to a cap. Randomness breaks symmetry; the exponential growth reduces the collision rate when many threads compete. The same technique appears far from locks: Ethernet's collision handling, retries of failed HTTP calls, and optimistic transaction retries all use it.

Other livelock patterns worth recognising:

- **Message processing that requeues on failure.** A consumer takes a message, fails to process it, and puts it back at the head of the queue. It takes the same message again immediately, fails again, and never reaches the other messages. The fix is a retry limit and a dead-letter queue.
- **Optimistic retries under heavy contention.** A compare-and-set loop such as `AtomicLong.updateAndGet` always lets *some* thread succeed, so the system as a whole progresses; that property is called lock-freedom. But an individual thread can lose many times in a row, which is starvation rather than livelock. Under extreme contention, `LongAdder` spreads updates across cells to avoid this; see [[c3-atomics]] and [[c3-lock-free-progress]].
- **Mutual cancellation.** Two components that each cancel and restart work when the other changes state, such as two auto-scaling rules reacting to each other, can oscillate indefinitely.

How do you tell livelock from deadlock in production? In a thread dump, deadlocked threads are `BLOCKED` or `WAITING` on the same frames every time. Livelocked threads are `RUNNABLE` or briefly `TIMED_WAITING`, with stacks that change between dumps, while CPU is high and business throughput is near zero. Metrics such as "retries per second" or "requeued messages" rising while "completed operations" stays flat are the clearest sign.

## Priority Inversion {#c3-priority-inversion}

**Priority inversion** is a situation in which a high-priority thread waits for a low-priority thread, and a medium-priority thread that needs nothing from either keeps the low-priority thread from running. The effective priority order is inverted: medium runs, while high, which should run first, waits indefinitely.

It needs three ingredients: a scheduler that strictly prefers higher priorities, a lock shared by a high-priority and a low-priority thread, and some medium-priority work that is ready to run. The timeline shows how they combine on a single core.

| Time | Low (L) | Medium (M) | High (H) | Lock owner |
|---|---|---|---|---|
| t1 | acquires lock, starts critical section | not ready | not ready | L |
| t2 | preempted | — | becomes ready, runs | L |
| t3 | — | — | requests lock, blocks | L |
| t4 | ready but lower priority than M | becomes ready, runs | blocked | L |
| t5 onward | waits for CPU while M runs | runs for as long as it has work | blocked on L's lock | L |

H is blocked on L, which is normal and short-lived if L can finish. But L cannot run while M has work, because the scheduler always prefers M over L. So H is effectively waiting for M, a thread it has no relationship with. If M is a long-running job, H waits as long as M runs.

The best-known real case is NASA's Mars Pathfinder lander in 1997. A low-priority meteorological task held a mutex on a shared information bus; a high-priority bus-management task waited for it; medium-priority communication tasks kept running. A watchdog noticed that the high-priority task had not completed in time and reset the computer, repeatedly. Engineers fixed it remotely by enabling **priority inheritance** on that mutex in the VxWorks real-time operating system.

**Priority inheritance** is the standard fix: while a high-priority thread waits for a lock, the lock's holder temporarily runs at the waiter's priority. In the timeline, L would inherit H's priority at t3, run ahead of M, finish its critical section, release the lock, and drop back to low priority, letting H proceed. A related protocol, **priority ceiling**, raises any thread that takes a given lock to a fixed ceiling priority as soon as it acquires it. Real-time operating systems and POSIX mutexes (`PTHREAD_PRIO_INHERIT`) offer these; the Linux kernel implements priority inheritance for real-time mutexes.

How much does this matter in Java? Less than in embedded systems, for three reasons. Java thread priorities are hints that HotSpot ignores on Linux by default, so there is usually no strict priority scheduling to invert. Ordinary operating-system schedulers give every runnable thread some CPU time, so a low-priority lock holder eventually runs. And Java locks (`synchronized`, `ReentrantLock`) do not implement priority inheritance, so if you do rely on priorities, the JVM will not protect you. Real-time Java specifications exist for that niche, but standard server Java does not use them.

The same *shape* still appears in server systems with no priorities involved: an important request waits for a lock or connection held by an unimportant one, and the unimportant one is slowed by unrelated load. For example, a health check or payment request blocks on a cache lock held by a background refresh thread that is itself waiting for CPU behind a batch job. Treat it like priority inversion: keep critical sections short, never do slow I/O while holding a lock that urgent work needs, and isolate urgent and bulk work onto separate pools and connection pools so that bulk load cannot slow down a lock holder that urgent work depends on.

> [!INTERVIEW] Explaining priority inversion
> Draw the three-thread timeline and say the key sentence: high waits for low, and low cannot run because medium is running. Then give priority inheritance as the fix and Mars Pathfinder as the example. Add that standard Java locks do not do priority inheritance and HotSpot on Linux ignores priorities by default.

## Fairness vs Throughput {#c3-fairness-throughput}

**Fairness** is the guarantee that every waiting thread eventually gets the resource, usually in roughly the order it asked. **Throughput** is how much work the system completes per unit of time. For contended locks these two pull in opposite directions, and choosing between them is the main design decision when fixing starvation.

Why is a fair lock slower? When a non-fair lock is released, the thread releasing it, or any running thread that asks next, can take it immediately while its CPU cache is warm and without a context switch. A fair lock must hand the lock to the thread at the head of the queue, which is parked. The operating system has to wake that thread and schedule it onto a core, which takes on the order of microseconds. Meanwhile the lock is free but unusable, and any running thread that wants it must itself park and join the queue. Under contention, a fair lock turns almost every handover into a context switch. The underlying queue is the AbstractQueuedSynchronizer (AQS) wait queue; see [[c3-aqs]].

The program below measures the difference. Four threads repeatedly take a lock around a tiny critical section for half a second, first with a non-fair lock, then with a fair one. It reports the total number of acquisitions and the ratio between the least and most successful thread (1.00 means perfectly even).

```java title="FairnessDemo.java"
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.locks.ReentrantLock;

public class FairnessDemo {
    public static void main(String[] args) throws InterruptedException {
        for (boolean fair : new boolean[] {false, true}) {
            run(fair);
        }
    }

    static void run(boolean fair) throws InterruptedException {
        ReentrantLock lock = new ReentrantLock(fair);
        AtomicBoolean stop = new AtomicBoolean();
        long[] counts = new long[4];
        Thread[] threads = new Thread[4];
        for (int i = 0; i < threads.length; i++) {
            final int id = i;
            threads[i] = new Thread(() -> {
                while (!stop.get()) {
                    lock.lock();
                    try {
                        counts[id]++;        // tiny critical section, then straight back
                    } finally {
                        lock.unlock();
                    }
                }
            });
        }
        for (Thread t : threads) t.start();
        TimeUnit.MILLISECONDS.sleep(500);
        stop.set(true);
        long total = 0, min = Long.MAX_VALUE, max = 0;
        for (Thread t : threads) t.join();
        for (long c : counts) { total += c; min = Math.min(min, c); max = Math.max(max, c); }
        System.out.printf("fair=%-5b total=%,12d  min/max per thread=%.2f%n",
                fair, total, (double) min / max);
    }
}
```

```output
fair=false total=  33,137,646  min/max per thread=0.93
fair=true  total=     201,141  min/max per thread=0.99
```

This output is from one run on a multi-core laptop with JDK 26; the numbers change on every run and every machine, because they depend on scheduling. The shape is consistent: the fair lock completed more than 100 times fewer acquisitions, and it distributed them slightly more evenly. Two lessons come from this. First, the throughput cost of fairness under heavy contention is not a few percent; it can be orders of magnitude for very short critical sections. Second, a non-fair lock often looks quite fair on average. Its problem is not the average share but the **tail**: in a given period, one unlucky thread can lose many handovers in a row, so its worst-case wait is unbounded. If what you care about is the 99.9th-percentile wait time of a particular thread, averages will hide the issue.

The cost falls as contention falls. When the critical section is long compared with the handover, or threads rarely collide, fair and non-fair locks perform similarly, because the expensive wake-up happens rarely relative to the useful work.

Some details of Java's fair locks:

- Fairness applies to lock acquisition order, not to thread scheduling. A fair lock cannot make the operating system run a thread sooner.
- `tryLock()` with no arguments ignores fairness and barges even on a fair lock. `tryLock(0, TimeUnit.SECONDS)` respects it.
- `synchronized` has no fair mode. If you need fairness on a monitor, switch to `ReentrantLock(true)`.
- `Semaphore(permits, true)` and `ReentrantReadWriteLock(true)` offer the same trade-off.

So which should you choose? Default to non-fair, as the JDK does, and keep critical sections short; a short critical section reduces contention, which improves both throughput and fairness at once. Switch to a fair lock only when measurements show a real starvation problem, such as a writer that cannot get in or a thread with unacceptable tail latency, and when the lock is not on a hot path where the throughput loss matters. Often a better fix is structural rather than a fairness flag:

- **Reduce contention**: split one lock into several (lock striping), use concurrent collections, or publish immutable snapshots that readers access without locking.
- **Isolate workloads**: separate pools, queues and connection pools for urgent and bulk work, so fairness inside each one matters less.
- **Bound waiting**: use deadlines and rejection, so a starved task fails visibly and quickly instead of waiting forever. Bounded queues with backpressure turn invisible starvation into an explicit signal.
- **Prioritise explicitly**: a `PriorityBlockingQueue` in front of an executor lets urgent tasks overtake bulk ones, at the risk of starving low-priority tasks; adding ageing (raising a task's priority the longer it waits) bounds that risk.

The same trade-off appears in operating-system schedulers, network switches, and database lock managers. Every scheduler that guarantees fairness spends some capacity to do so.

> [!WARNING] Fair locks everywhere is a performance bug
> Turning on fairness by default throws away most of a contended lock's throughput to fix a problem you may not have. Measure lock wait times first.

## Starvation, deadlock and livelock compared

| | Deadlock | Livelock | Starvation |
|---|---|---|---|
| Do threads run? | No, blocked | Yes, busy | The victim waits; others run |
| Does the system progress? | Not the threads in the cycle | No useful progress by those threads | Yes, except the victim |
| Lasts | Forever | Until the symmetry breaks | Until the victim wins, possibly never |
| In a thread dump | `BLOCKED`/`WAITING`, same frames, often "Found one Java-level deadlock" | `RUNNABLE`, stacks change, high CPU | Victim waiting while lock owners change |
| Typical fix | Lock ordering, timeouts | Randomised backoff, retry limits | Fairness, isolation, shorter critical sections |

## In real systems

- **Bulkheads**: production services use separate executors for request handling, background jobs and outbound calls, so one workload's backlog cannot starve another. Resilience libraries such as Resilience4j provide bulkhead implementations.
- **Read-mostly caches** are often rebuilt off to the side and published with a single `volatile` reference swap, so writers never compete with readers for a lock at all.
- **Retry policies** in HTTP clients and message consumers use exponential backoff with jitter and a maximum attempt count, which addresses both livelock and retry storms.
- **Schedulers**: a single-threaded `ScheduledExecutorService` running both a 10-second housekeeping job and a 1-second heartbeat will delay the heartbeat; teams separate them or use a pool.
- **Databases**: a long-running reporting query holding locks, or a flood of small transactions, can starve a schema migration waiting for an exclusive table lock. Lock timeouts on the migration bound the damage.

## Common mistakes

**Calling starvation a deadlock.** If some threads progress and nothing waits in a cycle, it is starvation. The fix is different: ordering will not help.

**Enlarging the pool to fix queue starvation.** More threads drain the queue faster for a while, but the short task still waits behind long ones. Isolate the workloads.

**Using `Thread.setPriority` as a fix.** It is ignored on Linux by default and has no effect on virtual threads.

**Retrying with a fixed delay.** Fixed delays keep competing threads in lockstep. Add jitter.

**Making every lock fair.** It costs throughput heavily under contention and rarely addresses the real cause, which is usually long critical sections or shared queues.

**Monitoring only averages.** Starvation lives in the tail. Watch maximum and high-percentile wait times per workload.

## Interview perspective

**"What is starvation and how is it different from deadlock?"** Starvation: the system progresses, but a particular thread is repeatedly denied a resource. Deadlock: a cycle of waiting threads, none of which can progress. Give a concrete source such as a non-fair lock or a shared executor.

**"What is a livelock?"** Threads actively respond to each other and keep undoing progress, like two people in a corridor. Mention randomised backoff as the fix and how to tell it apart from deadlock (`RUNNABLE`, high CPU).

**"Why can a read-write lock starve writers?"** Overlapping readers can keep the read count above zero. Strong answers add that Java's `ReentrantReadWriteLock` mitigates this by blocking new readers when a writer is first in the queue, but does not guarantee it in non-fair mode.

**"What is the cost of a fair lock?"** FIFO handover forces a context switch on each contended handover; throughput can drop dramatically. Use it only when measured starvation matters more than throughput.

**Follow-up: "Explain priority inversion."** Three-thread timeline, priority inheritance as the fix, Mars Pathfinder, and the Java caveat.

```quiz
Q: Production metrics show CPU near 100%, thousands of retries per second, and almost no completed orders. Thread dumps show the worker threads RUNNABLE with different stacks each time. What is the most likely problem?
- [ ] Deadlock
- [x] Livelock
- [ ] Priority inversion
- [ ] Garbage-collection pause
> Livelocked threads keep running and retrying, which explains the CPU and retry counts with no progress. Deadlocked threads would be BLOCKED or WAITING on the same frames with low CPU. Priority inversion leaves a high-priority thread blocked, and a GC pause stops threads rather than letting them retry.
```

```quiz
Q: Why does `new ReentrantLock(true)` usually have much lower throughput than `new ReentrantLock()` under heavy contention?
- [ ] Fair locks use more memory per waiting thread
- [ ] Fair locks must check for deadlocks on every acquisition
- [x] Each contended release hands the lock to a parked thread that must be woken and scheduled, instead of letting a running thread take it immediately
- [ ] Fair locks disable the JIT compiler's lock optimisations entirely
> A non-fair lock lets a running thread barge in with no context switch. A fair lock must wait for the queued thread to wake up, so almost every handover costs a context switch. Neither lock performs deadlock detection on acquisition.
```

```quiz
Q: In a priority inversion, why does the high-priority thread H effectively wait for the medium-priority thread M?
- [ ] M holds the lock that H needs
- [x] H waits for a lock held by low-priority L, and L cannot run while the scheduler prefers M
- [ ] M has a higher priority than H while it runs
- [ ] The JVM gives medium priorities precedence on Linux
> M holds nothing H needs. H is blocked on L's lock, and L is runnable but always loses the CPU to M, so H's wait lasts as long as M keeps running. Priority inheritance fixes this by temporarily raising L to H's priority.
```

## Practice

1. Modify `QueueStarvation` to submit the quick task to a second single-thread executor and confirm it now waits only a few milliseconds.
2. Run `FairnessDemo` with a critical section that sleeps 1 ms and compare the throughput gap with the original tiny critical section. Explain the change.
3. Implement a retry helper with exponential backoff and full jitter (`random(0, min(cap, base × 2ⁿ))`) and use it in a two-lock `tryLock` transfer.
4. Write a program with ten reader threads that hold a `ReentrantReadWriteLock` read lock in overlapping 5 ms windows and one writer. Measure the writer's wait time in fair and non-fair mode.
5. Draw the priority-inversion timeline again, this time with priority inheritance, and mark the moment L's priority changes back.

## Quick revision {#quick-revision}

- Starvation: system progresses, but a ready thread or task is repeatedly denied a resource (lock, CPU, pool thread, connection).
- Sources: non-fair lock barging, read-heavy read-write locks, shared executors and single-thread schedulers, CPU oversubscription. Priorities are unreliable (ignored on Linux by default; fixed for virtual threads).
- `ReentrantReadWriteLock` non-fair mode blocks new readers when a writer heads the queue, which reduces but does not guarantee against writer starvation; `StampedLock` has no fairness policy.
- Detect by measuring waits: queue depth, submit-to-start time, lock wait events in JFR, tail latency per workload.
- Livelock: threads busy reacting to each other, no useful progress; cure with randomised (exponential, jittered) backoff and retry limits. Dump shows `RUNNABLE`, changing stacks, high CPU.
- Priority inversion: H waits on L's lock; M runs instead of L. Fix: priority inheritance or priority ceiling. Mars Pathfinder 1997. Java locks have no priority inheritance.
- Fair locks: FIFO handover, context switch per contended handover, much lower throughput; non-fair locks are fine on average but have unbounded tail waits. `tryLock()` barges even when fair.
- Prefer structural fixes: shorter critical sections, less contention, workload isolation, deadlines and backpressure.

## Key takeaways {#key-takeaways}

- Starvation, deadlock and livelock are all liveness failures, but only starvation lets the rest of the system keep working, which makes it the hardest to notice.
- Shared queues and pools cause more starvation in real services than locks do; isolate latency-sensitive work.
- Livelock comes from symmetric retries, and randomness in backoff is what breaks the symmetry.
- Priority inversion is a high-priority thread blocked by unrelated medium work through a low-priority lock holder; priority inheritance fixes it, and standard Java does not provide it.
- Fairness is bought with throughput; measure tail waits before paying for it, and reduce contention first.
