---
summary: ConcurrentHashMap lets many threads read and update one map safely and fast, by locking individual buckets instead of the whole table and letting reads proceed without locks. You will learn how it achieves that in Java 8+, what its atomic methods guarantee, and where its guarantees stop.
difficulty: intermediate
minutes: 45
objectives:
  - Explain why a plain HashMap fails under concurrent updates and why a single global lock limits throughput
  - Describe how Java 8+ ConcurrentHashMap uses CAS for empty bins, per-bin locks for updates and volatile reads for `get`
  - Replace racy check-then-act code with `putIfAbsent`, `computeIfAbsent`, `compute` and `merge`
  - Explain the no-null rule, weakly consistent iterators and the approximate nature of `size()` under concurrency
  - Choose between ConcurrentHashMap, `Collections.synchronizedMap`, Hashtable and immutable maps
---

## Introduction

Web servers handle many requests at once, each on its own thread, and those threads often share data: a cache of user profiles, a count of requests per endpoint, a registry of open WebSocket sessions, a map of rate-limit buckets per client. A [[c1-hashmap-internals|HashMap]] is the natural structure for these, but it is not designed for concurrent use. Two threads that `put` at the same moment can lose one of the updates, and a resize happening while another thread reads can leave that reader seeing a half-built table.

The obvious fix is a lock around every operation, which is what `Hashtable` and `Collections.synchronizedMap` do. That is correct but slow under load: every reader and writer queues for the same lock, so a 32-core server effectively uses one core for map access.

`java.util.concurrent.ConcurrentHashMap` (CHM) is the answer the JDK provides. It is a hash table designed so that reads almost never block, writes to different buckets proceed in parallel, and common compound operations ("insert if absent", "increment") are atomic. It is the default choice for any map shared between threads. This lesson describes the Java 8+ implementation (unchanged in its essentials through Java 21) and contrasts it with the older Java 7 design you may still be asked about.

## Before you start

- [[c1-hashmap-internals]] — CHM reuses HashMap's layout: bucket array, chaining, tree bins, power-of-two resizing.
- [[c3-race-conditions]] and [[c3-check-then-act]] — what goes wrong when threads interleave.
- [[c3-synchronized]] and [[c3-cas]] — the two primitives CHM is built from.
- [[c3-volatile-visibility]] — why one thread's write is not automatically visible to another.

## The problem, concretely

Here is a counter updated by four threads, 100,000 times each. The first version uses a read followed by a write — even on a ConcurrentHashMap:

```java title="Counting.java"
import java.util.*;
import java.util.concurrent.*;

public class Counting {
    static void hammer(Map<String, Integer> map, boolean atomic) throws Exception {
        try (ExecutorService pool = Executors.newFixedThreadPool(4)) {
            for (int t = 0; t < 4; t++) {
                pool.submit(() -> {
                    for (int i = 0; i < 100_000; i++) {
                        if (atomic) {
                            map.merge("hits", 1, Integer::sum);
                        } else {                      // check-then-act: racy
                            Integer old = map.get("hits");
                            map.put("hits", old == null ? 1 : old + 1);
                        }
                    }
                });
            }
        }   // close() waits for all tasks (Java 19+)
    }

    public static void main(String[] args) throws Exception {
        Map<String, Integer> racy = new ConcurrentHashMap<>();
        hammer(racy, false);
        System.out.println("get+put: " + racy.get("hits") + " (expected 400000)");

        Map<String, Integer> safe = new ConcurrentHashMap<>();
        hammer(safe, true);
        System.out.println("merge:   " + safe.get("hits"));
    }
}
```

```output
get+put: 121580 (expected 400000)
merge:   400000
```

The first number depends on thread scheduling and changes on every run (a second run printed 137,413); the second is always 400,000. Each individual `get` and `put` is thread-safe, but the pair is not atomic: two threads read 41, both compute 42, both write 42, and one increment is lost.

| Time | Thread A | Thread B | Map value |
|---|---|---|---|
| t1 | `get` → 41 | | 41 |
| t2 | | `get` → 41 | 41 |
| t3 | `put(42)` | | 42 |
| t4 | | `put(42)` | 42 (one increment lost) |

`merge` performs the read, the function and the write as one atomic step for that key. That is the most important lesson about CHM: **thread-safe individual operations do not make a sequence of operations safe**. You must use the atomic compound methods.

## How it works internally (Java 8+)

### Same table, finer locking

CHM's core is `volatile Node<K,V>[] table`, laid out like HashMap's: a power-of-two array of bins, each holding a linked list or (from 8 entries, when the table has at least 64 bins) a tree bin. Hashes are spread with `(h ^ (h >>> 16)) & HASH_BITS`, which also clears the sign bit, because negative hash values are reserved for special nodes such as forwarding markers during a resize.

What differs is how threads coordinate:

- **Reads take no lock.** `get` reads the bin head with a volatile array read (`Unsafe`/`VarHandle`-style `getAcquire`) and walks the chain. `Node.val` and `Node.next` are `volatile`, so a reader always sees fully constructed nodes published by writers, though it may see the map just before or just after a concurrent update. Reads therefore scale with the number of cores.
- **Inserting into an empty bin uses CAS.** If the target bin is `null`, `putVal` tries a **compare-and-set** to install the new node. If another thread won the race, the CAS fails and the loop retries, now seeing a non-empty bin. No lock is taken at all.
- **Updating a non-empty bin locks only that bin.** The writer enters `synchronized (f)`, where `f` is the first node of the bin, re-checks that `f` is still the head, and then walks and modifies the chain or tree. Writers to different bins never contend. With the default 16 bins and a good hash, contention is rare; as the table grows, there are more bins and therefore more independent locks.
- **Counting avoids a hot spot.** A single `size` field updated by every writer would serialise them all. CHM instead keeps a `baseCount` plus an array of `CounterCell`s (the same idea as [[c3-longadder]]): under contention, threads add to different cells, and `size()` sums them.

```mermaid title="ConcurrentHashMap.put(key, value), Java 8+"
flowchart TD
  A["hash = spread(key.hashCode())"] --> B{"table initialised?"}
  B -- no --> C["initTable via CAS on sizeCtl"] --> B
  B -- yes --> D{"bin empty?"}
  D -- yes --> E["CAS new Node into bin"]
  E -- "CAS failed" --> D
  D -- no --> F{"bin is forwarding node?"}
  F -- yes --> G["help transfer, then retry"] --> D
  F -- no --> H["synchronized on first node: insert or replace"]
  H --> I["addCount: maybe resize"]
  E --> I
```

### Cooperative resizing

A control field called `sizeCtl` coordinates initialisation and resizing: negative values mean "being initialised" or "resizing, with N helper threads"; positive values hold the next resize threshold (0.75 × capacity). When a resize starts, the thread allocates a table twice as large and transfers bins from the old one in chunks (at least 16 bins per chunk). As each old bin is finished, it is replaced with a **ForwardingNode** that points to the new table.

Other threads keep working during this. A `get` that lands on a forwarding node simply follows it to the new table. A writer that lands on one does not wait idly: it calls `helpTransfer` and claims a chunk of bins to move itself. Resizing a large map is therefore spread across the threads that happen to be writing, instead of stalling them all behind one thread. Transfer splits each bin into lo and hi lists exactly as HashMap does ([[c1-hashmap-resize]]).

### The Java 7 design

Before Java 8, CHM divided the table into **segments** — by default 16, set by the `concurrencyLevel` constructor argument — each a small hash table guarded by its own `ReentrantLock`. At most 16 writers could proceed in parallel, and the segment count was fixed at construction. Java 8 replaced segments with per-bin locking, CAS and cooperative resizing, which scales further and uses less memory. The `concurrencyLevel` constructor parameter still exists, but in Java 8+ it is only used as a sizing hint.

## The atomic API

These methods each act atomically on one key:

| Method | Atomic effect |
|---|---|
| `putIfAbsent(k, v)` | Insert only if no mapping; returns existing value or `null` |
| `computeIfAbsent(k, fn)` | If absent, compute and insert; returns current value |
| `computeIfPresent(k, fn)` | If present, recompute (a `null` result removes) |
| `compute(k, fn)` | Recompute from current value or `null` |
| `merge(k, v, fn)` | Insert `v`, or combine with existing value |
| `replace(k, old, new)` | Replace only if currently `old` |
| `remove(k, v)` | Remove only if currently `v` |

```java title="ChmApi.java"
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.LongAdder;

public class ChmApi {
    public static void main(String[] args) {
        ConcurrentHashMap<String, Integer> m = new ConcurrentHashMap<>();
        System.out.println(m.putIfAbsent("a", 1) + " " + m.putIfAbsent("a", 2));
        System.out.println(m.computeIfAbsent("b", k -> k.length() * 10));
        System.out.println(m.replace("a", 1, 5) + " " + m.replace("a", 1, 9));
        System.out.println(m.remove("b", 99) + " " + m);

        try {
            m.put("c", null);
        } catch (NullPointerException e) {
            System.out.println("null value rejected");
        }
        System.out.println(m.get("missing") + " " + m.getOrDefault("missing", 0));

        // Weakly consistent iteration: modifying during iteration does not throw
        for (String key : m.keySet()) {
            m.put(key + "!", 0);
            if (m.size() > 6) break;
        }
        System.out.println("no exception; a, b still present: " + m.containsKey("a") + " " + m.containsKey("b"));

        Set<String> seen = ConcurrentHashMap.newKeySet();
        System.out.println(seen.add("x") + " " + seen.add("x"));

        ConcurrentHashMap<String, LongAdder> counters = new ConcurrentHashMap<>();
        for (String path : List.of("/home", "/cart", "/home")) {
            counters.computeIfAbsent(path, k -> new LongAdder()).increment();
        }
        System.out.println(counters.get("/home").sum() + " " + counters.get("/cart").sum());
    }
}
```

```output
null 1
10
true false
false {a=5, b=10}
null value rejected
null 0
no exception; a, b still present: true true
true false
2 1
```

Line by line: the first `putIfAbsent` inserts and returns `null`; the second finds 1 and leaves it. `computeIfAbsent` runs the function once and returns 10. `replace("a", 1, 5)` succeeds because the current value is 1; the second attempt fails because it is now 5 — a **compare-and-replace** that lets you build optimistic updates. `remove("b", 99)` fails because `b` maps to 10. The final block shows the standard concurrent counter: a map of `LongAdder`s, where `computeIfAbsent` creates each counter exactly once and increments do not even need the map's bin lock.

### computeIfAbsent for lazy caches

`computeIfAbsent` is the right way to build a per-key lazy cache: `cache.computeIfAbsent(userId, id -> loadProfile(id))`. The mapping function runs **at most once per absent key**, even if many threads ask for the same key at once — the others wait for the result. Compare the broken version `if (!cache.containsKey(id)) cache.put(id, load(id))`, which lets several threads load the same profile and overwrite each other.

The price of that guarantee is that the function runs **while holding the bin's lock**. Hence three rules: keep mapping functions short; never do slow I/O in them if other keys may share the bin (threads updating *other* keys in the same bin will block); and never modify the same map from inside the function, which can deadlock or, since Java 9, throw `IllegalStateException("Recursive update")`. For expensive loads, cache a `CompletableFuture` instead (`computeIfAbsent(k, key -> CompletableFuture.supplyAsync(...))`), or use a caching library such as Caffeine.

## Rules and guarantees

### No null keys or values

CHM throws `NullPointerException` for a `null` key or value. The reason is ambiguity under concurrency. In a HashMap, `get(k)` returning `null` can mean "absent" or "mapped to `null`", and you disambiguate with `containsKey(k)`. In a concurrent map, another thread can change the mapping between those two calls, so the check is meaningless. Banning `null` makes `get` returning `null` mean exactly "absent at that moment", which the atomic methods rely on (`putIfAbsent` and `compute` use `null` to signal absence).

### Weakly consistent iterators

CHM's iterators, spliterators and views are **weakly consistent** ([[c3-weakly-consistent]]): they never throw `ConcurrentModificationException`, they traverse each element at most once, and they reflect the state at some point at or after the iterator was created — they may or may not show changes made during iteration. The `ChmApi` loop adds keys while iterating without error. What you do not get is a snapshot: a report built by iterating a busy CHM may include some concurrent updates and miss others. If you need a consistent point-in-time view across many keys, you need external coordination or an immutable copy-on-write design.

### size() is an estimate under contention

`size()` and `mappingCount()` sum the counter cells without stopping writers, so while updates are in flight the result may be momentarily out of date. Prefer `mappingCount()`, which returns a `long` (a CHM can hold more than `Integer.MAX_VALUE` mappings). Do not write logic like `if (map.size() < LIMIT) map.put(...)`; that is check-then-act again.

### What is not atomic

Each method is atomic for **one key**. There is no atomic "move a value from key A to key B" or "update these three keys together". `putAll` and `clear` are not atomic as a whole; concurrent readers can see them half done. Multi-key invariants need a lock around the whole operation, a single key holding an immutable composite value, or a database transaction.

### Bulk parallel operations

Java 8 added `forEach`, `search`, `reduce` and their key/value/entry variants that take a `parallelismThreshold`. For maps larger than the threshold, they split the work across the common `ForkJoinPool` ([[c3-common-pool]]); pass `Long.MAX_VALUE` to run sequentially. Like iteration, they see a weakly consistent view.

## Comparison

| | `HashMap` | `Hashtable` / `synchronizedMap` | `ConcurrentHashMap` |
|---|---|---|---|
| Thread-safe | No | Yes, one lock for everything | Yes, CAS + per-bin locks |
| Reads block | — | Yes | No |
| `null` keys/values | Allowed | Hashtable no; synchronizedMap follows the wrapped map | No |
| Iterators | Fail-fast | Fail-fast; must lock manually to iterate | Weakly consistent |
| Atomic compound ops | No (methods exist but are not atomic across threads) | Yes, under the single lock | Yes, per key |
| Throughput under contention | — | Poor | High |

`Hashtable` is a legacy class from Java 1.0; there is no reason to use it in new code. `Collections.synchronizedMap` is acceptable for low-contention cases or when you need to lock the whole map for multi-key operations anyway (by synchronising on the wrapper). For read-mostly data that changes rarely, an immutable map in a `volatile` field, replaced wholesale on change, gives lock-free reads with true snapshots. For sorted concurrent maps, use `ConcurrentSkipListMap` ([[c3-concurrent-skip-list]]). CHM has more memory and CPU overhead than HashMap, so single-threaded code should still use HashMap. See [[c3-concurrent-collections]] for the wider family.

## In real systems

- **Caches and registries**: session registries, connection pools keyed by host, memoised computations via `computeIfAbsent`.
- **Metrics**: `ConcurrentHashMap<String, LongAdder>` for counters per endpoint, status code or tenant.
- **Deduplication**: `ConcurrentHashMap.newKeySet()` as a concurrent set of processed message ids.
- **Rate limiting**: a bucket object per client created with `computeIfAbsent`, then updated with its own atomic fields.
- **Frameworks**: Spring's bean and annotation metadata caches and many JDK internals use CHM.
- **Production caches** usually add eviction, expiry and statistics; libraries such as Caffeine are built on top of CHM for exactly this reason.

## Common mistakes

- **Check-then-act** (`if (!map.containsKey(k)) map.put(k, v)`, or `get` then `put`). Use `putIfAbsent`, `computeIfAbsent` or `merge`.
- **Storing `null`.** Throws. Use `Optional`, a sentinel object or remove the key.
- **Slow or recursive work inside `compute*`.** Blocks the bin and can deadlock. Keep it short; cache futures for slow loads.
- **Trusting `size()` for decisions.** It is a moment-in-time estimate.
- **Expecting a snapshot from iteration.** Iterators are weakly consistent.
- **Mutable values updated outside the map's atomic methods.** `map.get(k).add(x)` on an `ArrayList` value is a race on the list. Use thread-safe values (`LongAdder`, `ConcurrentLinkedQueue`) or update via `compute` with immutable values.
- **Assuming CHM makes multi-key logic safe.** It only guarantees per-key atomicity.

## Interview perspective

"How does ConcurrentHashMap achieve thread safety?" — Java 8+: CAS to install the first node in an empty bin, `synchronized` on the bin's head node for other updates, volatile reads so `get` is lock-free, counter cells for size, cooperative resizing with forwarding nodes. Contrast with Java 7 segments (`ReentrantLock` per segment, concurrency level 16). "Why no nulls?" — `get` returning `null` must unambiguously mean absent, because `containsKey` cannot be paired with it atomically. "CHM vs synchronizedMap?" — per-bin versus global locking, non-blocking reads, weakly consistent versus fail-fast iterators, no nulls. "Is `get` lock-free?" — yes. "What is a weakly consistent iterator?" — no `ConcurrentModificationException`, may or may not reflect concurrent changes. A strong answer mentions that `computeIfAbsent` runs its function under the bin lock and is atomic per key, and that multi-key operations still need external design.

## Practice

1. Run `Counting` several times and record the racy result. Replace the racy branch with `compute` and confirm it reaches 400,000.
2. Implement a thread-safe `memoize(Function<K, V>)` with `computeIfAbsent`. What happens if `V` can be `null`?
3. Build a word-frequency counter fed by four threads using `ConcurrentHashMap<String, LongAdder>`.
4. Design a "transfer credits from user A to user B" operation on a `ConcurrentHashMap<String, Integer>`. Explain why per-key atomic methods are not enough and propose a fix.

```quiz
Q: Which statement about `ConcurrentHashMap.get` in Java 8+ is correct?
- [ ] It locks the bucket briefly to read a consistent chain
- [x] It takes no lock; volatile reads ensure it sees fully published nodes
- [ ] It locks the whole map while a resize is in progress
- [ ] It may throw `ConcurrentModificationException` during a concurrent put
> Reads use volatile array and field reads, so they never block. During a resize, a reader that
> hits a forwarding node follows it to the new table rather than waiting.
```

```quiz
Q: Why does ConcurrentHashMap reject `null` values?
- [ ] Hashing `null` is impossible
- [ ] It saves memory in each node
- [x] So that `get` returning `null` unambiguously means "absent", since `containsKey` cannot be checked atomically with it
- [ ] Because `synchronized` cannot lock on `null`
> In a concurrent map, the mapping can change between `get` and `containsKey`. Banning `null`
> removes the ambiguity, and the atomic methods use `null` to mean "no mapping".
```

```quiz
Q: Four threads run `if (!map.containsKey(k)) map.put(k, load(k));` on a ConcurrentHashMap. What can happen?
- [ ] Nothing bad; ConcurrentHashMap makes the pair atomic
- [x] Several threads may call `load(k)` and overwrite one another
- [ ] A `ConcurrentModificationException` is thrown
- [ ] The map deadlocks
> Each call is thread-safe on its own, but another thread can insert between the check and the
> put. `computeIfAbsent(k, this::load)` loads at most once per absent key.
```

## Quick revision {#quick-revision}

- Java 8+: `volatile Node[] table`, HashMap-style bins and tree bins; spread hash with sign bit cleared.
- Empty bin: CAS insert. Non-empty bin: `synchronized` on the head node. `get`: lock-free volatile reads.
- Size: `baseCount` + `CounterCell[]` (LongAdder-style); `size()`/`mappingCount()` approximate under contention.
- Resize: `sizeCtl` coordinates; ForwardingNodes; writers help transfer; readers follow forwards.
- Java 7: 16 segments, each a `ReentrantLock`ed table; `concurrencyLevel` is only a sizing hint in Java 8+.
- Atomic per key: `putIfAbsent`, `computeIfAbsent`, `computeIfPresent`, `compute`, `merge`, `replace(k, old, new)`, `remove(k, v)`.
- `compute*` functions run under the bin lock: short, no recursion into the map.
- No `null` keys/values; iterators weakly consistent; multi-key operations not atomic.
- `newKeySet()` for a concurrent set; `LongAdder` values for counters.

## Key takeaways {#key-takeaways}

- ConcurrentHashMap is the default map for data shared between threads: lock-free reads and per-bin locking for writes.
- Individual calls are thread-safe, but correctness comes from using the atomic compound methods instead of check-then-act.
- `computeIfAbsent` gives at-most-once lazy initialisation per key, at the cost of running under a lock.
- No nulls, weakly consistent iteration and approximate sizes are deliberate trade-offs for concurrency.
- Anything spanning several keys still needs its own synchronisation design.
