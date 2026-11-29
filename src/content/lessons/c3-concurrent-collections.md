---
summary: The java.util.concurrent collections let many threads read and update a shared map, list, queue or sorted set without one global lock. You will learn how ConcurrentHashMap, CopyOnWriteArrayList, the lock-free queues and the skip-list collections work inside, which atomic operations replace check-then-act code, what weakly consistent iteration means, and when a synchronized wrapper is still enough.
difficulty: intermediate
minutes: 75
objectives:
  - Explain how ConcurrentHashMap achieves thread safety with CAS and per-bin locking, and why it rejects nulls
  - Replace racy check-then-act map code with putIfAbsent, computeIfAbsent, compute and merge
  - Choose between ConcurrentHashMap, CopyOnWriteArrayList, ConcurrentLinkedQueue/Deque, ConcurrentSkipListMap and blocking queues for a workload
  - Describe weakly consistent and snapshot iteration and contrast them with fail-fast iterators
  - Compare Collections.synchronizedX wrappers with concurrent collections and use wrappers safely when they are appropriate
---

## Introduction

A web service keeps an in-memory cache in a `HashMap`. In testing it is fine. In production, with two hundred request threads, it occasionally returns wrong values, sometimes throws `ConcurrentModificationException` from a monitoring endpoint that iterates the map, and once — on an old JDK — a resize race left a request thread spinning at 100% CPU forever in a corrupted bucket. `HashMap`, `ArrayList`, `TreeMap` and `ArrayDeque` are written for one thread at a time. Their internal state (bucket arrays, size fields, links between nodes) is updated in several steps, and another thread that sees those steps half-done sees a broken structure.

The first fix most people reach for is `Collections.synchronizedMap(new HashMap<>())`, which puts one lock around every method. It is correct for single calls, but it makes every thread queue for the same lock — even two threads reading unrelated keys — and it does nothing for code like "if the key is absent, put it", which is two calls with a gap between them.

The **concurrent collections** in `java.util.concurrent` take a different approach. Each is designed from the inside for concurrent use: `ConcurrentHashMap` locks only one bucket at a time and reads without locking at all; `CopyOnWriteArrayList` never modifies an array that a reader might be looking at; `ConcurrentLinkedQueue` uses compare-and-set instead of locks. They also add **atomic compound operations** — `putIfAbsent`, `computeIfAbsent`, `merge` — so that "check then act" becomes one indivisible call. This lesson explains how each works, which workload it suits, and the iteration rules that come with it.

## Before you start

- **The Java Collections Framework** — `Map`, `List`, `Queue` and how `HashMap` stores entries in buckets. See [[c1-list-set-map]] and [[c1-hashmap-internals]].
- **Fail-fast iterators** — why `HashMap` throws `ConcurrentModificationException`. See [[c1-fail-fast]].
- **Check-then-act races** — the bug that atomic map operations eliminate. See [[c3-check-then-act]].
- **Compare-and-set and atomics** — the lock-free building block used inside these classes. See [[c3-atomics]] and [[c3-cas]].
- **`synchronized`** — the locking used inside `ConcurrentHashMap` and by the wrappers. See [[c3-synchronized]].

## The intuition

Picture a library. The **synchronized wrapper** is a library with one librarian and one queue: whether you want to borrow a book, return one or just look something up, you wait in the single line. Everything is orderly, and slow when busy.

**`ConcurrentHashMap`** is a library where each shelf has its own small lock. Two people working at different shelves never wait for each other; two people at the same shelf take turns. And anyone can *read* any book's spine without taking a lock at all, because the library guarantees that shelves are never in a half-rearranged state that could mislead a reader.

**`CopyOnWriteArrayList`** is a notice board behind glass. Reading is free and instant. To change a notice, staff print a complete new board and swap it in; people already reading the old board finish reading the old board. Great when notices change once a week, terrible if they change every second.

The analogy stops in one place: real shelves hold physical books, whereas map buckets are found by hashing, so "different shelves" means "keys whose hashes land in different bins" — two different keys can still share a bin and contend.

## The family at a glance

| Class | Replaces | Thread-safety technique | Best for |
|---|---|---|---|
| `ConcurrentHashMap` | `HashMap`, `Hashtable` | CAS on empty bins, `synchronized` on a bin's head node, lock-free reads | Shared caches, registries, counters per key |
| `ConcurrentSkipListMap` / `Set` | `TreeMap` / `TreeSet` | Lock-free skip list (CAS) | Sorted concurrent data, range queries |
| `CopyOnWriteArrayList` / `ArraySet` | `ArrayList` / small `Set` | Copy whole array on every write | Read-mostly lists: listeners, config |
| `ConcurrentLinkedQueue` / `Deque` | `LinkedList`, `ArrayDeque` | Lock-free linked nodes (CAS) | Unbounded non-blocking hand-off |
| `ArrayBlockingQueue`, `LinkedBlockingQueue`, … | — | Locks and conditions; `put`/`take` block | Producer–consumer with backpressure |

The blocking queues have their own lessons ([[c3-blockingqueue]], [[c3-producer-consumer]], [[c3-offer-put-poll-take]]); this lesson covers the non-blocking collections and refers to blocking queues only for comparison.

## ConcurrentHashMap {#c3-concurrenthashmap}

**`ConcurrentHashMap<K, V>`** is a hash table that any number of threads can read and update at the same time without external locking. Reads never block; updates to different parts of the table proceed in parallel; and every single method, including compound ones like `merge`, is atomic for the key it touches. It is the default choice for any map shared between threads.

### Structure (Java 8 and later)

Like `HashMap` ([[c1-hashmap-internals]]), it stores entries in an array of **bins**, choosing a bin from the key's spread hash code. Each bin holds nothing, a linked list of nodes, or — when a bin grows past 8 entries and the table has at least 64 bins — a balanced red-black tree, so a bin with many colliding keys still gives O(log n) lookups.

What makes it concurrent is how each operation touches that array:

- **Reading** (`get`, `containsKey`) takes no lock. The table array and each node's `value` and `next` are read with volatile semantics, so a reader always sees fully constructed nodes and either the old or the new value, never a torn state.
- **Inserting into an empty bin** uses a single **compare-and-set** to install the first node. If another thread installed one first, the CAS fails and the thread retries with the bin's new contents.
- **Updating a non-empty bin** — adding to its list, replacing a value, removing — locks *only that bin*, using `synchronized` on the bin's first node. Threads working on other bins are unaffected.
- **Resizing** is cooperative. When the table needs to grow, the bins are split into ranges and every thread that tries to update during the resize helps move a range to the new, doubled table. Moved bins are replaced by a **forwarding node**, which tells readers to look in the new table, so `get` keeps working throughout.
- **Counting** uses a `LongAdder`-style base plus counter cells ([[c3-longadder]]), so updating the size is not a contention point.

```mermaid title="ConcurrentHashMap put: what locks, and when"
flowchart TD
    P["put(key, value)"] --> H["hash key, pick bin"]
    H --> E{"Bin empty?"}
    E -->|Yes| C["CAS new node into bin"]
    C -->|"CAS failed"| H
    E -->|"Forwarding node"| R["Help resize, then retry in new table"]
    E -->|"Has nodes"| S["synchronized on first node"]
    S --> U["Update list or tree in this bin only"]
```

Before Java 8 the map was divided into 16 **segments** by default, each a small hash table with its own `ReentrantLock`, so at most 16 writers could proceed at once. The per-bin design replaced that, scales with table size, and uses less memory; you may still see the old `concurrencyLevel` constructor argument, which now only influences the initial size.

### A shared counter per key

```java title="WordCount.java"
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;

public class WordCount {
    public static void main(String[] args) throws InterruptedException {
        List<String> lines = List.of("to be or not", "to be", "be quick", "or not");
        ConcurrentHashMap<String, Integer> counts = new ConcurrentHashMap<>();

        Thread[] ts = new Thread[lines.size()];
        for (int i = 0; i < ts.length; i++) {
            String line = lines.get(i);
            ts[i] = new Thread(() -> {
                for (String w : line.split(" ")) {
                    counts.merge(w, 1, Integer::sum);   // atomic per key
                }
            });
            ts[i].start();
        }
        for (Thread t : ts) t.join();

        System.out.println(new TreeMap<>(counts));   // sorted for stable output
        System.out.println("total words = " + counts.reduceValues(1, Integer::sum));
        try {
            counts.put("x", null);
        } catch (NullPointerException e) {
            System.out.println("null value rejected");
        }
    }
}
```

```output
{be=3, not=2, or=2, quick=1, to=2}
total words = 10
null value rejected
```

Four threads count words concurrently. `merge(w, 1, Integer::sum)` atomically inserts 1 if `w` is absent, or adds 1 to the existing count — the next section explains why that matters. The map's own iteration order is unspecified, so the result is copied into a `TreeMap` for a stable printout. `reduceValues(1, Integer::sum)` is one of the bulk operations added in Java 8 (`forEach`, `search`, `reduce` and variants); the first argument is a **parallelism threshold** — if the map has at least that many elements, the work is split across the common `ForkJoinPool`.

### No nulls, and why

`ConcurrentHashMap` throws `NullPointerException` for a `null` key or value. In a single-threaded `HashMap`, `get(k) == null` is ambiguous — the key may be absent or mapped to `null` — and you resolve it with `containsKey(k)`. In a concurrent map that second call is useless: another thread can change the map between the two calls. Banning nulls makes `null` from `get` mean exactly "absent", and lets methods like `putIfAbsent` and `compute` use `null` as their "no mapping" signal. If you need to represent "known to be missing", store an explicit sentinel or an `Optional`.

### size() and other aggregate views

`size()`, `isEmpty()` and `mappingCount()` (which returns a `long`, preferred for maps that may exceed `Integer.MAX_VALUE` entries) give an estimate that is exact only when no updates are in progress. They sum the counter cells without stopping writers. Use them for monitoring, not for decisions like "if size < limit then put" — that is a check-then-act race no matter how accurate `size()` is.

`ConcurrentHashMap.newKeySet()` returns a concurrent `Set<K>` backed by a map, the standard way to get a thread-safe hash set. ([[c1-concurrenthashmap]] covers the API from the collections side.)

## compute, merge & putIfAbsent {#c3-chm-atomic-operations}

The **atomic map operations** of `ConcurrentMap` — `putIfAbsent`, `computeIfAbsent`, `computeIfPresent`, `compute`, `merge`, and the conditional `remove(key, value)` and `replace(key, old, new)` — perform a read-decide-write on a single key as one indivisible step. They exist because a thread-safe map does not make *sequences* of calls thread-safe.

### Why separate calls are not enough

Consider a cache that loads a user only if it is not already there:

```java title="Racy"
if (!cache.containsKey(key)) {          // check
    cache.put(key, expensiveLoad(key)); // act
}
```

Each call is individually thread-safe, but between `containsKey` and `put` another thread can do the same check. This program starts eight threads at the same instant with a latch ([[c3-countdownlatch]]) and counts the loads:

```java title="LoadOnce.java"
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicInteger;

public class LoadOnce {
    static final AtomicInteger loads = new AtomicInteger();

    static String expensiveLoad(String key) {
        loads.incrementAndGet();
        try { Thread.sleep(50); } catch (InterruptedException e) { throw new RuntimeException(e); }
        return key.toUpperCase();
    }

    static int run(boolean atomic) throws InterruptedException {
        loads.set(0);
        Map<String, String> cache = new ConcurrentHashMap<>();
        CountDownLatch go = new CountDownLatch(1);
        Thread[] ts = new Thread[8];
        for (int i = 0; i < ts.length; i++) {
            ts[i] = new Thread(() -> {
                try { go.await(); } catch (InterruptedException e) { return; }
                if (atomic) {
                    cache.computeIfAbsent("user:42", LoadOnce::expensiveLoad);
                } else if (!cache.containsKey("user:42")) {       // check ...
                    cache.put("user:42", expensiveLoad("user:42")); // ... then act
                }
            });
            ts[i].start();
        }
        go.countDown();
        for (Thread t : ts) t.join();
        return loads.get();
    }

    public static void main(String[] args) throws InterruptedException {
        System.out.println("check-then-act loads: " + run(false));
        System.out.println("computeIfAbsent loads: " + run(true));
    }
}
```

```output
check-then-act loads: 8
computeIfAbsent loads: 1
```

The first number depends on scheduling: here all eight threads passed the check before any finished the 50 ms load, so the "expensive" database call ran eight times. It could be anywhere from 1 to 8. The second number is always 1. `computeIfAbsent` locks the key's bin, checks, runs the loader and stores the result as one operation; the other seven threads block briefly on that bin and then see the value.

### The operations

| Method | Atomic meaning | Returns |
|---|---|---|
| `putIfAbsent(k, v)` | If absent, put `v` | Previous value, or `null` if it inserted |
| `computeIfAbsent(k, f)` | If absent, compute `f(k)` and put it (unless `null`) | Current (existing or new) value |
| `computeIfPresent(k, f)` | If present, replace with `f(k, old)`; `null` removes | New value or `null` |
| `compute(k, f)` | Replace with `f(k, oldOrNull)`; `null` removes | New value or `null` |
| `merge(k, v, f)` | If absent put `v`, else replace with `f(old, v)`; `null` removes | New value or `null` |
| `remove(k, v)` | Remove only if currently mapped to `v` | `boolean` |
| `replace(k, old, new)` | Replace only if currently `old` | `boolean` |

Choosing between them:

- **`putIfAbsent`** when the value is cheap and already built. The value is constructed even if not used, so do not write `putIfAbsent(k, expensiveLoad(k))`.
- **`computeIfAbsent`** for lazy creation: caches, and per-key containers like `map.computeIfAbsent(userId, id -> new CopyOnWriteArrayList<>()).add(session)`.
- **`merge`** for accumulation: counts (`merge(k, 1, Integer::sum)`), sums, or combining lists.
- **`compute`** when the new value depends on the old one in a way that is not a simple merge, or may decide to remove the entry.
- **`replace(k, old, new)`** for optimistic updates done outside the map — the map-level equivalent of a CAS loop ([[c3-cas]]).

### Rules for the function you pass

In `ConcurrentHashMap`, the function runs **while the bin is locked**, and it runs **at most once** per call for `computeIfAbsent`. That guarantee has costs:

- **Keep it short.** Other threads updating any key in the same bin wait for it. A loader that makes a 2-second network call blocks those threads for 2 seconds. For slow loads, store a future instead: `map.computeIfAbsent(k, key -> CompletableFuture.supplyAsync(() -> load(key)))` returns immediately and lets callers wait on the future, outside the lock. Libraries such as Caffeine do this for you.
- **Never modify the same map inside the function.** A `computeIfAbsent` whose function calls `computeIfAbsent` or `put` on the same map can deadlock or corrupt state; since Java 9 `ConcurrentHashMap` detects some cases and throws `IllegalStateException("Recursive update")`. The classic offender is a recursive memoised Fibonacci written with `computeIfAbsent`.
- **Returning `null` means "no mapping".** `computeIfAbsent` then stores nothing; `compute`, `computeIfPresent` and `merge` remove the entry.

Note also that the generic `Map` interface's default implementations of these methods (used by `HashMap` or a synchronized wrapper) are *not* atomic across threads; only implementations that document it — `ConcurrentHashMap`, `ConcurrentSkipListMap` — give the guarantee. `ConcurrentSkipListMap` may call the function more than once under contention, so keep it side-effect free there.

### One key at a time

Atomicity covers a single key. "Move 10 units from key A to key B" is two operations, and another thread can observe the state in between. If an invariant spans keys, use a lock around both updates, or store both values in one immutable object under one key.

## CopyOnWriteArrayList {#c3-copyonwritearraylist}

**`CopyOnWriteArrayList<E>`** is a thread-safe `List` in which every modification — `add`, `set`, `remove` — creates a fresh copy of the underlying array with the change applied, then publishes the new array through a volatile reference. Reads and iteration use whichever array was current when they started and never lock. **`CopyOnWriteArraySet`** is a `Set` built on the same list.

### How it works

The class holds a `volatile Object[] array`. A read such as `get(i)` loads the reference and indexes into it. A write takes an internal lock (so writers do not lose each other's changes), copies the array with the modification, and sets the reference to the copy. Because an array, once published, is never modified, a reader holding the old reference sees a complete, consistent list forever.

This gives **snapshot iteration**: an iterator walks the array that existed when `iterator()` was called. It never throws `ConcurrentModificationException`, never sees later changes, and does not support `iterator.remove()` or `set`.

```java title="CowDemo.java"
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

public class CowDemo {
    public static void main(String[] args) {
        List<String> listeners = new CopyOnWriteArrayList<>(List.of("audit", "metrics"));
        for (String l : listeners) {
            System.out.println("notify " + l);
            listeners.add("late-" + l);          // allowed: the loop sees a snapshot
        }
        System.out.println("now " + listeners);

        var it = listeners.iterator();
        try {
            it.next();
            it.remove();
        } catch (UnsupportedOperationException e) {
            System.out.println("iterator.remove unsupported");
        }
        System.out.println("addIfAbsent(audit) = "
                + ((CopyOnWriteArrayList<String>) listeners).addIfAbsent("audit"));
    }
}
```

```output
notify audit
notify metrics
now [audit, metrics, late-audit, late-metrics]
iterator.remove unsupported
addIfAbsent(audit) = false
```

The loop adds to the list it is iterating — an instant `ConcurrentModificationException` with `ArrayList` — but it only ever sees the two original elements, because it is walking the original array. `addIfAbsent` is an atomic check-then-add for this class (it is what `CopyOnWriteArraySet.add` uses).

### When to use it

The cost model is extreme in both directions. Reads and iteration are as fast as a plain array with no locking. Every write copies the whole array: O(n) time and O(n) garbage. Adding 10,000 elements one at a time copies 1 + 2 + … + 10,000 ≈ 50 million references. So it suits lists that are **read very often and changed rarely**: event listener lists (the textbook use, and what many UI and event-bus frameworks use), registered plugins or interceptors, and small configuration lists. For a list that changes frequently, use a concurrent queue, a `ConcurrentHashMap`-based set, or a lock around an `ArrayList`. Use `addAll` for bulk changes, since it copies once.

Snapshot iteration also means a reader may act on stale data: a listener removed a moment ago may still be notified by an iteration that started earlier. That is usually acceptable for listeners, but it is a semantic choice, not an accident.

## ConcurrentLinkedQueue / Deque {#c3-concurrent-queues}

**`ConcurrentLinkedQueue<E>`** is an unbounded, thread-safe FIFO queue built from linked nodes and updated with compare-and-set instead of locks. **`ConcurrentLinkedDeque<E>`** (Java 7) is the double-ended version, allowing insertion and removal at both ends. Neither ever blocks: `offer` always succeeds, and `poll` returns `null` immediately when the queue is empty.

### How it works

`ConcurrentLinkedQueue` implements the **Michael–Scott queue** (Maged Michael and Michael Scott, 1996), a classic lock-free algorithm ([[c3-lock-free-progress]]). The queue keeps `head` and `tail` references. To enqueue, a thread CASes the last node's `next` from `null` to its new node, then tries to CAS `tail` forward; if it finds `tail` lagging behind, it helps move it along before retrying. To dequeue, a thread CASes the head node's item to `null` and advances `head`. A thread stalled halfway never blocks others, because any thread can finish the stalled step. The JDK version also lets `head` and `tail` lag by a node or two to save CAS operations.

```java title="QueueSkip.java"
import java.util.concurrent.ConcurrentLinkedDeque;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.ConcurrentSkipListMap;

public class QueueSkip {
    public static void main(String[] args) throws InterruptedException {
        ConcurrentLinkedQueue<Integer> queue = new ConcurrentLinkedQueue<>();
        Thread[] producers = new Thread[4];
        for (int p = 0; p < 4; p++) {
            producers[p] = new Thread(() -> {
                for (int i = 0; i < 1000; i++) queue.offer(i);   // never blocks
            });
            producers[p].start();
        }
        for (Thread t : producers) t.join();
        int drained = 0;
        while (queue.poll() != null) drained++;               // null when empty
        System.out.println("drained " + drained + ", poll on empty = " + queue.poll());

        ConcurrentLinkedDeque<String> deque = new ConcurrentLinkedDeque<>();
        deque.offerFirst("b"); deque.offerFirst("a"); deque.offerLast("c");
        System.out.println(deque.pollFirst() + " " + deque.pollLast() + " " + deque);

        ConcurrentSkipListMap<Integer, String> prices = new ConcurrentSkipListMap<>();
        prices.put(105, "ask-3"); prices.put(101, "ask-1"); prices.put(103, "ask-2");
        System.out.println("best ask   = " + prices.firstEntry());
        System.out.println("ceiling 102 = " + prices.ceilingKey(102));
        System.out.println("headMap(104) = " + prices.headMap(104));
        System.out.println("descending = " + prices.descendingMap().keySet());
    }
}
```

```output
drained 4000, poll on empty = null
a c [b]
best ask   = 101=ask-1
ceiling 102 = 103
headMap(104) = {101=ask-1, 103=ask-2}
descending = [105, 103, 101]
```

Four producers add 4,000 items with no lock and none is lost. The deque section builds `a, b, c` from both ends and removes from both ends. (The skip-list lines belong to the next section.)

### Their limits

- **`size()` is O(n)** — it walks the whole list — and is only an estimate while other threads modify the queue. Use `isEmpty()` or `poll() != null` instead.
- **No nulls**, because `null` is what `poll` and `peek` return for "empty".
- **Unbounded.** If producers outrun consumers, the queue grows until the heap runs out. There is no backpressure.
- **No waiting.** A consumer that wants to sleep until work arrives must poll in a loop (wasting CPU) or sleep (adding latency).

The last two points are why most producer–consumer pipelines use a `BlockingQueue` instead: a bounded `ArrayBlockingQueue` or `LinkedBlockingQueue` makes producers wait when the queue is full and consumers wait when it is empty ([[c3-bounded-backpressure]], [[c3-array-vs-linked-blocking]]). Choose `ConcurrentLinkedQueue` when threads must never block — for example, a queue drained by a thread that is already looping for other reasons, or internal hand-off inside a framework that does its own signalling. `ConcurrentLinkedDeque` suits work-stealing-style designs where an owner works at one end and others take from the other, and concurrent stacks (push and pop at one end).

## ConcurrentSkipListMap / Set {#c3-concurrent-skip-list}

**`ConcurrentSkipListMap<K, V>`** is a thread-safe sorted map — the concurrent counterpart of `TreeMap` — and **`ConcurrentSkipListSet<E>`** is the matching sorted set. Both keep keys in order (natural ordering or a `Comparator`), offer the full `NavigableMap`/`NavigableSet` API (`firstKey`, `ceilingKey`, `headMap`, `subMap`, `descendingMap`, `pollFirstEntry`), and are updated lock-free with CAS. Expected time for `get`, `put` and `remove` is O(log n).

### Why a skip list and not a tree

A red-black tree, as in `TreeMap` ([[c1-treemap]]), rebalances by rotating nodes, and one insertion can rearrange nodes far from the insertion point. Making rotations safe for concurrent readers and writers without a big lock is very hard. A **skip list** gets O(log n) search a different way: the bottom level is an ordinary sorted linked list containing every entry, and above it are sparser "express lane" lists, where each node is promoted to the next level with probability about one half (the JDK uses one quarter). A search starts in the top lane, runs forward while the next key is smaller, then drops down a level, and so on.

```mermaid title="A skip list: search for 70 follows the express lanes down"
flowchart LR
    subgraph L2["Level 2"]
      A2["head"] --> B2["30"] --> C2["90"]
    end
    subgraph L1["Level 1"]
      A1["head"] --> B1["30"] --> D1["60"] --> C1["90"]
    end
    subgraph L0["Level 0 (all entries)"]
      A0["head"] --> E0["10"] --> B0["30"] --> F0["50"] --> D0["60"] --> G0["70"] --> C0["90"]
    end
```

Every change is local: inserting a key links one new node into each level it belongs to, each with a CAS on a single `next` pointer, and nothing is ever rebalanced. Deletion first marks a node as deleted, then unlinks it, and other threads that encounter a marked node help unlink it. That locality is what makes a lock-free implementation practical (Doug Lea's JDK version is based on work by Fraser, Harris and others).

### Using it

The `prices` part of the program above shows a typical case — an order book's ask side, where you want the best (lowest) price and ranges around a price, while many threads add and remove orders. `firstEntry()` gives the best ask, `ceilingKey(102)` the first price at or above 102, and `headMap(104)` a live view of all prices below 104. Other common uses are time-ordered event indexes (key = timestamp), leaderboards, and scheduling structures that repeatedly take the smallest key with `pollFirstEntry()`.

### Trade-offs

Compared with `ConcurrentHashMap`, a skip list is slower for plain lookups (O(log n) with pointer chasing versus O(1)) and uses more memory per entry (the index nodes). Use it only when you need ordering. Like the other concurrent collections it rejects `null` keys and values, its `size()` is O(n) and approximate under concurrent updates, and its iterators and range views are weakly consistent. Bulk operations such as `putAll` or `clear` are not atomic: another thread can see them half-done.

## Weakly Consistent Iterators {#c3-weakly-consistent}

A **weakly consistent iterator** is one that can safely be used while other threads modify the collection, never throws `ConcurrentModificationException`, and guarantees only this: it returns each element at most once, it reflects every element that existed when the iterator was created and was not removed before being reached, and it **may or may not** reflect changes made after it was created. The iterators of `ConcurrentHashMap`, `ConcurrentSkipListMap`, `ConcurrentLinkedQueue`/`Deque` and most `BlockingQueue`s are weakly consistent.

### Three iteration contracts

Java collections use three different contracts, and mixing them up causes real bugs.

| Contract | Collections | Concurrent modification | What you see |
|---|---|---|---|
| **Fail-fast** | `ArrayList`, `HashMap`, `TreeMap` | Throws `ConcurrentModificationException` (best effort) | Nothing reliable — the iteration is abandoned |
| **Weakly consistent** | `ConcurrentHashMap`, skip lists, concurrent queues | Allowed | The state at creation, plus some unpredictable subset of later changes |
| **Snapshot** | `CopyOnWriteArrayList`/`ArraySet` | Allowed | Exactly the state at creation, no later changes |

A **fail-fast** iterator ([[c1-fail-fast]]) keeps a modification count and throws when it sees the collection changed underneath it. That is a bug detector, not a concurrency mechanism: it can miss modifications from other threads entirely, because the count itself is not read with any visibility guarantee.

This program removes an element while iterating, from the same thread, so the outcome is deterministic:

```java title="WeakIter.java"
import java.util.ConcurrentModificationException;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class WeakIter {
    static void tryRemoveWhileIterating(Map<String, Integer> map) {
        map.put("a", 1); map.put("b", 2); map.put("c", 3);
        try {
            for (String k : map.keySet()) {
                if (k.equals("a")) map.remove("b");
            }
            System.out.println(map.getClass().getSimpleName() + " ok: " + map.keySet());
        } catch (ConcurrentModificationException e) {
            System.out.println(map.getClass().getSimpleName() + " threw CME");
        }
    }

    public static void main(String[] args) {
        tryRemoveWhileIterating(new HashMap<>());
        tryRemoveWhileIterating(new ConcurrentHashMap<>());
    }
}
```

```output
HashMap threw CME
ConcurrentHashMap ok: [a, c]
```

`HashMap`'s iterator detects the structural change on the next step and throws. `ConcurrentHashMap`'s iterator continues; whether it would have visited `b` depends on whether it had already passed `b`'s bin when the removal happened.

### What "weakly" costs you

Because the iterator does not freeze the collection, an iteration over a busy map is **not a snapshot**. If thread A moves a value from key `x` to key `y` (remove `x`, put `y`) while thread B iterates, B may see the value under both keys, under neither, or under one. Sums computed by iterating — total stock across warehouses, total balance across accounts — can be values the map never held at any instant. The same applies to `size()`, `toString()`, `equals()` and bulk operations like `forEach` and `reduce`.

That is usually acceptable for monitoring, cache eviction scans and periodic cleanup. When it is not, you need real isolation: stop writers with a lock (a `ReadWriteLock`, [[c3-readwritelock]], lets readers proceed together), copy-on-write the whole structure, or keep the data in an immutable map swapped through an `AtomicReference` so readers grab one consistent version.

Weakly consistent iterators also give memory guarantees: the iterator sees each element it returns in a state at least as recent as when it was inserted, because the collection's internal links are read with volatile semantics. An iterator is meant to be used by one thread at a time; share the collection, not the iterator.

## Synchronized Wrappers vs Concurrent Types {#c3-synchronized-wrappers}

The **synchronized wrappers** — `Collections.synchronizedMap`, `synchronizedList`, `synchronizedSet`, `synchronizedSortedMap` and friends — take any ordinary collection and return a view whose every method is `synchronized` on a single mutex (the wrapper object by default). They make each individual call thread-safe, and nothing more. `Hashtable` and `Vector`, the original Java 1.0 collections, behave the same way with their methods declared `synchronized` ([[c1-vector-vs-arraylist]]).

### What the wrapper does and does not protect

Each call — `get`, `put`, `add`, `size` — runs under the lock, so the underlying collection is never seen half-updated. But two problems remain.

**Compound actions are still racy.** `if (!list.contains(x)) list.add(x)` takes the lock twice, with a gap between. To make it atomic you must hold the wrapper's lock yourself across both calls — which works, because the wrapper locks on itself and Java's intrinsic locks are reentrant ([[c3-monitor-reentrancy]]).

**Iteration is not protected.** The iterator's `hasNext`/`next` calls are not synchronized as a whole, so another thread can modify the collection mid-loop and the fail-fast iterator throws `ConcurrentModificationException` — or misbehaves silently. The `Collections` documentation says you *must* synchronize on the wrapper while iterating. The same applies to the `for-each` loop, streams, `toString()` of a view such as `keySet()`, and anything else that iterates.

```java title="SyncWrap.java"
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class SyncWrap {
    public static void main(String[] args) throws InterruptedException {
        List<Integer> list = Collections.synchronizedList(new ArrayList<>());

        Runnable addIfMissing = () -> {
            for (int i = 0; i < 1000; i++) {
                synchronized (list) {              // lock the wrapper for the compound action
                    if (!list.contains(i)) list.add(i);
                }
            }
        };
        Thread t1 = new Thread(addIfMissing), t2 = new Thread(addIfMissing);
        t1.start(); t2.start(); t1.join(); t2.join();
        System.out.println("size = " + list.size());

        long sum = 0;
        synchronized (list) {                      // required for iteration
            for (int x : list) sum += x;
        }
        System.out.println("sum = " + sum);
    }
}
```

```output
size = 1000
sum = 499500
```

Both threads try to add 0–999; holding the wrapper's lock across `contains` and `add` guarantees each number is added once. Without the `synchronized (list)` block the size could exceed 1000. The iteration is also inside a block, as required. Note that the lock must be the *wrapper*, not the underlying `ArrayList` — locking the inner list protects nothing, because the wrapper's methods lock the wrapper.

### Comparing the two approaches

| | Synchronized wrapper / `Hashtable` | Concurrent collection |
|---|---|---|
| Locking | One lock for everything | Fine-grained, CAS, or copy-on-write |
| Reads | Block each other and writers | Usually lock-free |
| Compound actions | Hold the wrapper lock yourself | Built-in atomic methods (`merge`, `addIfAbsent`…) |
| Iteration | Must lock the whole collection; fail-fast | Weakly consistent or snapshot; no lock |
| Nulls | Allowed if the underlying collection allows them (not in `Hashtable`) | Generally rejected |
| Scalability | Poor under contention | Good |

The advantage of the wrapper is that you can lock the *whole* collection: when you need several operations to be atomic together — iterate and clear, check two keys and update both — one lock gives you that, whereas a concurrent collection cannot. The wrapper also works with any collection type, including ones with no concurrent equivalent, such as a `LinkedHashMap` with access ordering.

Use a wrapper when contention is low, when you genuinely need whole-collection atomicity, or for a quick fix in legacy code. Otherwise, prefer the concurrent type: `ConcurrentHashMap` over `synchronizedMap` or `Hashtable`, `CopyOnWriteArrayList` or a concurrent queue over `synchronizedList` depending on the read/write mix. And if the collection is never modified after construction, use `List.of`/`Map.copyOf` immutable collections instead, which need no synchronization at all once safely published ([[c3-immutable-state]]).

## How it works internally: putting the pieces together

Every concurrent collection combines the same few mechanisms, in different proportions:

| Mechanism | Where it is used |
|---|---|
| Volatile reads of internal fields | All of them; makes lock-free reads see fully built nodes |
| CAS on a single reference | CHM empty-bin insert, linked queues, skip lists, size counters |
| Fine-grained locking | CHM per-bin `synchronized`; one lock for copy-on-write writers |
| Immutability of published data | Copy-on-write arrays; CHM node keys and hashes are final |
| Helping | CHM cooperative resizing; Michael–Scott queue tail; skip-list unlinking |

**Helping** — a thread finishing another thread's half-done step — is what keeps lock-free structures progressing when a thread stalls, and is a recurring idea worth recognising when you read JDK source.

## In real systems

**Caches.** A `ConcurrentHashMap` with `computeIfAbsent` is the simplest correct in-process cache. Production caches add eviction and expiry; Caffeine builds on a `ConcurrentHashMap` and adds those with concurrent buffers. Spring's `ConcurrentMapCacheManager` uses a `ConcurrentHashMap` per cache.

**Registries.** Frameworks keep routing tables, bean metadata and per-class reflection caches in `ConcurrentHashMap`s that are written at start-up and read on every request.

**Per-key metrics.** `ConcurrentHashMap<String, LongAdder>` with `computeIfAbsent(k, x -> new LongAdder()).increment()` counts events per endpoint or per customer with almost no contention.

**Listener lists.** Event buses and observable objects store subscribers in `CopyOnWriteArrayList` so that dispatching an event never locks and listeners can unsubscribe during dispatch.

**Session indexes and order books.** `ConcurrentSkipListMap` keyed by timestamp or price supports "everything older than T" scans and "best price" lookups while other threads insert.

**Work hand-off.** Inside frameworks, `ConcurrentLinkedQueue` passes tasks to an event-loop thread that is already looping. Application-level pipelines use bounded blocking queues for backpressure ([[c3-work-queues]]).

## Trade-offs and alternatives

Concurrent collections cost more memory and more CPU per operation than their single-threaded counterparts, so do not use them for data owned by one thread — a `HashMap` local to a method needs no protection at all ([[c3-thread-confinement]]). Each also has a characteristic weakness: `ConcurrentHashMap` and skip lists give only per-key atomicity and approximate aggregates; copy-on-write lists make writes O(n); linked queues are unbounded with O(n) `size()`. For cross-process sharing none of them help — use an external store such as Redis or a database. And for data that is built once and read forever, an immutable collection beats all of them.

## Common mistakes

**Check-then-act on a concurrent map.** `if (!map.containsKey(k)) map.put(k, v)` and `if (map.get(k) == null) ...` are races even on `ConcurrentHashMap`. Use `putIfAbsent`, `computeIfAbsent` or `merge`.

**`get`, modify, `put` for counters.** `map.put(k, map.get(k) + 1)` loses updates. Use `merge(k, 1, Integer::sum)` or a `LongAdder` value.

**Slow work inside `computeIfAbsent`.** The bin stays locked for the whole call, blocking other keys in that bin. Store a `CompletableFuture`, or load outside and use `putIfAbsent`.

**Recursive updates.** Calling `put` or `computeIfAbsent` on the same map from inside a mapping function can throw `IllegalStateException` or hang. Restructure so the function only computes.

**Putting nulls in.** `ConcurrentHashMap`, skip lists and concurrent queues throw `NullPointerException`. Use a sentinel or `Optional`.

**Using `size()` for decisions.** It is approximate under concurrent updates, and O(n) for linked queues and skip lists. Enforce limits with a semaphore or an atomic counter.

**Write-heavy `CopyOnWriteArrayList`.** Every `add` copies the array; a list growing by thousands of elements per second burns CPU and memory. Pick a structure whose writes are cheap.

**Iterating a synchronized wrapper without locking it.** Synchronize on the wrapper for the entire loop, stream or `toString()`.

**Expecting an iteration to be a snapshot.** A weakly consistent iteration over a busy map can give totals the map never held. Use a lock or an immutable snapshot when consistency across keys matters.

## Interview perspective

**"How is `ConcurrentHashMap` thread-safe without locking the whole map?"** Lock-free volatile reads; CAS to install the first node of an empty bin; `synchronized` on a bin's first node for other updates; cooperative resizing with forwarding nodes; counter cells for size. Mention that Java 7 used 16 segments and Java 8 replaced them with per-bin locking, and that bins over 8 entries become trees.

**"Why does it not allow nulls?"** Because `get` returning `null` must unambiguously mean "absent" — a follow-up `containsKey` would be a race.

**"How do you load a cache entry exactly once?"** `computeIfAbsent`, with the caveat that the loader runs under the bin lock, so slow loaders should return a future. Strong candidates also mention Caffeine.

**"When would you choose `CopyOnWriteArrayList`?"** Many reads, rare writes, and a need to iterate without locking — listener lists. Explain the O(n) write and snapshot iteration.

**"Fail-fast vs weakly consistent iterators?"** Fail-fast throws on detected modification and is a bug detector; weakly consistent tolerates modification and may or may not show changes; snapshot shows exactly the creation-time state.

**"Is `Collections.synchronizedMap` enough?"** For low contention and single calls, yes; it still requires manual locking for compound actions and iteration and serialises everything. Under real concurrency, `ConcurrentHashMap` scales better and provides atomic compound methods.

## Practice

1. Write a thread-safe `Memoizer<K, V>` that wraps a slow `Function<K, V>` and guarantees each key is computed once, without holding a map lock during the computation. (Hint: `ConcurrentHashMap<K, CompletableFuture<V>>`.) Handle the case where a computation throws, so the next caller retries.
2. Implement a per-endpoint request counter with `ConcurrentHashMap<String, LongAdder>` and a method that returns the top 3 endpoints. Explain why the top-3 result is approximate while traffic is flowing.
3. Replace a `synchronizedList` of event listeners with a `CopyOnWriteArrayList` and write a test in which a listener unsubscribes itself during dispatch. Show that the old code throws or needs locking and the new code does not.
4. Use `ConcurrentSkipListMap<Long, String>` keyed by expiry time to build a session store with a background thread that removes expired sessions using `headMap(now).clear()`. What happens to a session inserted concurrently with an expiry timestamp in the past?
5. Write a program that transfers amounts between keys of a `ConcurrentHashMap<String, Integer>` from several threads while another thread repeatedly sums all values. Show that the observed total varies, then fix it two different ways.

```quiz
Q: Two threads run `if (!map.containsKey(k)) map.put(k, load(k));` on the same key of a ConcurrentHashMap. What can happen?
- [ ] Nothing bad: ConcurrentHashMap makes both calls atomic together
- [x] Both threads can pass the check and call load(k), so the value is loaded twice
- [ ] The second thread gets a ConcurrentModificationException
- [ ] The map deadlocks because both threads lock the same bin
> Each call is atomic on its own, but the gap between containsKey and put lets both threads see the key as
> absent. ConcurrentHashMap does not throw ConcurrentModificationException, and no lock is held between the
> calls, so there is nothing to deadlock on. computeIfAbsent performs the check and insert as one operation.
```

```quiz
Q: Why does ConcurrentHashMap reject null values?
- [ ] Hashing null would crash the CAS instruction
- [ ] Nulls would make resizing impossible
- [x] So that get returning null unambiguously means the key is absent, since a follow-up containsKey call could race
- [ ] For compatibility with HashMap, which also rejects nulls
> In a concurrent map you cannot reliably ask a second question after get, because the map may change in
> between. Banning nulls makes null a safe "no mapping" signal for get, putIfAbsent and compute. HashMap
> actually allows nulls, which is the ambiguity being avoided.
```

```quiz
Q: A thread iterates a CopyOnWriteArrayList while another thread adds an element. What does the iterating thread see?
- [ ] It throws ConcurrentModificationException
- [ ] It sees the new element if it has not yet reached the end
- [x] Exactly the elements present when the iterator was created; the new element is not visited
- [ ] It blocks until the add completes and then restarts
> The iterator holds a reference to the array that existed when it was created. Writers build a new array
> and swap the reference, so the old array never changes. That is snapshot iteration, stronger than the
> weakly consistent iteration of ConcurrentHashMap, which may or may not see the new element.
```

```quiz
Q: Which is required when iterating a list returned by Collections.synchronizedList?
- [ ] Nothing; the wrapper synchronizes the iterator automatically
- [ ] Synchronize on the underlying ArrayList passed to the wrapper
- [x] Synchronize on the wrapper object for the whole loop
- [ ] Call list.lock() before the loop
> The wrapper synchronizes each method call on itself, but an iteration is many calls. Holding the wrapper's
> monitor for the whole loop excludes all its other methods. Locking the inner ArrayList protects nothing,
> because the wrapper's methods do not use that lock, and there is no lock() method.
```

## Quick revision {#quick-revision}

- **ConcurrentHashMap**: lock-free volatile reads; CAS for empty bin; `synchronized` on bin head for updates; bins treeify above 8 entries (table ≥ 64); cooperative resize with forwarding nodes; `LongAdder`-style size. Java 7 used 16 segments. No null keys or values. `size()` approximate; `mappingCount()` for `long`. `newKeySet()` for a concurrent set.
- **Atomic ops**: `putIfAbsent` (value built eagerly), `computeIfAbsent` (lazy, at most once in CHM), `compute`, `computeIfPresent`, `merge` (counters), `remove(k, v)`, `replace(k, old, new)`. Function runs under the bin lock: keep it short, no same-map updates, `null` result = no mapping/remove. Atomic per key only.
- **CopyOnWriteArrayList / ArraySet**: volatile array, writes copy it (O(n)), reads lock-free, snapshot iterators (no CME, no `iterator.remove`). Read-mostly lists like listeners. `addIfAbsent`.
- **ConcurrentLinkedQueue / Deque**: lock-free (Michael–Scott), unbounded, never blocks, `poll` returns `null`, `size()` O(n), no nulls, no backpressure — use `BlockingQueue` for producer–consumer.
- **ConcurrentSkipListMap / Set**: lock-free sorted, O(log n), `NavigableMap` API, local CAS changes instead of tree rotations; only when ordering is needed.
- **Iterators**: fail-fast (throws CME, bug detector) vs weakly consistent (tolerates changes, may or may not see them, not a snapshot) vs snapshot (COW).
- **Synchronized wrappers**: one lock per call; lock the wrapper yourself for compound actions and iteration; can give whole-collection atomicity; scale poorly. Prefer concurrent types under contention, immutable collections for read-only data.

## Key takeaways {#key-takeaways}

- A thread-safe collection makes each call safe, not each sequence of calls; compound logic needs the built-in atomic methods or your own lock.
- `ConcurrentHashMap` is the default shared map: reads without locks, updates lock only one bin, and `computeIfAbsent` and `merge` replace racy check-then-act code.
- Choose by access pattern: copy-on-write for read-mostly lists, skip lists when you need ordering, linked queues for non-blocking hand-off, blocking queues when you need backpressure.
- Concurrent iterators never throw `ConcurrentModificationException`, but weakly consistent ones do not give a snapshot, so totals across keys taken during updates can be values that never existed.
- Synchronized wrappers are correct but coarse: lock the wrapper for iteration and compound actions, and switch to a concurrent type when contention matters.
- `size()`, `isEmpty()` and other aggregates on concurrent collections are estimates during updates; never enforce limits with them.
