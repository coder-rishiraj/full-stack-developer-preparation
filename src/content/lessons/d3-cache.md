---
summary: Designing an in-memory cache is the low-level design question that ties data structures to concurrency. You will build a bounded cache in Java with pluggable LRU, LFU and FIFO eviction in constant time, time-to-live expiry, hit-rate statistics and a loader that fetches each missing key only once, then compare the policies on a real access pattern and reason about memory and failure.
difficulty: intermediate
minutes: 60
objectives:
  - Design a cache's classes so that storage, eviction policy, expiry and loading can each change independently
  - Implement LRU and LFU eviction in O(1) per operation and explain the data structures behind each
  - Compare LRU, LFU and FIFO on an access pattern and choose a policy for a workload
  - Add time-to-live expiry and read-through loading that avoids a stampede of duplicate loads
  - Make the cache safe under concurrent use and estimate the memory it needs
---

## Introduction

Reading from memory takes on the order of a hundred nanoseconds; reading from a database across a network takes on the order of a millisecond — roughly ten thousand times longer. When the same data is read again and again (a product page, a user's profile, a configuration value), keeping a copy close at hand turns slow reads into fast ones. That copy is a **cache**.

A cache cannot keep everything. Memory is limited, so when it is full, something must go — and choosing *what* goes is the cache's most important decision. Copies also go stale when the source changes, so entries may need an expiry time. And when a popular entry is missing, a hundred requests can arrive for it at once, each tempted to load it from the database.

"Design a cache" (or its narrower cousin, "design an LRU cache") is one of the most common low-level design questions, because it combines a classic data-structure puzzle — evict the least recently used entry in constant time — with object-oriented design (make the policy pluggable) and concurrency (many threads, one map). This lesson builds a complete cache in Java using the method from [[d3-parking-lot]]. The data-structure core is the same idea as the LRU linked-list pattern in [[a4-lru-style]]; where caches sit in a larger system — cache-aside, write-through, invalidation, distributed caches — is covered in [[c10-cache-aside]], [[d5-caching]] and [[d10-distributed-cache]].

## Before you start

- **Hash maps** — constant-time lookup by key. See [[c1-hashmap-internals]].
- **Doubly linked lists** — removing a node you already hold in O(1). See [[c1-linkedlist]] and [[a4-lru-style]].
- **Strategy and Decorator** — the eviction policy is a strategy; the loading cache wraps a plain cache. See [[d2-strategy]] and [[d2-decorator]].
- **Locks** — the cache is guarded by a `ReentrantLock`. See [[c3-reentrantlock]].
- **`ConcurrentHashMap` and `CompletableFuture`** — used to make concurrent loads share one result. See [[c3-concurrenthashmap]] and [[c3-completablefuture]].

## The intuition: a desk and a filing cabinet

You work at a small desk with room for five folders. Everything else lives in a filing cabinet down the hall. When you need a folder, you look on the desk first — a **hit** — and only walk to the cabinet on a **miss**. When the desk is full and you fetch a new folder, one must go back.

Which one? You could return the folder you have not touched for the longest time (**least recently used**, LRU), on the theory that what you used recently you will use again. You could return the folder you have opened the fewest times (**least frequently used**, LFU), on the theory that popular folders stay popular. Or you could return the one that has been on the desk longest regardless of use (**first in, first out**, FIFO), which is easy but ignores how you work.

Some folders also carry a sticky note: "re-check after 5 p.m." — their contents may have changed in the cabinet. That is a **time to live** (TTL). And if three colleagues ask you for the same folder at once, you walk to the cabinet once, not three times.

The analogy matches the design closely. Where it falls short is speed: a real cache answers millions of these questions a second, so every one of those decisions must take constant time.

## Step 1: Clarify the requirements

| Question | Assumed answer | Why it matters |
|---|---|---|
| Interface? | `get`, `put`, `put` with TTL, `invalidate`, `size`, statistics | Defines the `Cache` interface |
| Capacity measured how? | Number of entries (weight-based as an extension) | `size == capacity` triggers eviction |
| Eviction policy? | LRU by default, LFU and FIFO selectable | A policy interface with three implementations |
| Expiry? | Optional TTL per entry | An expiry time stored with each value |
| Time complexity? | O(1) average for get, put and eviction | Rules out scanning for the oldest entry |
| Concurrency? | Many threads read and write | A lock, and care around loading |
| Loading on miss? | Yes, through a loader function, with one load per key at a time | A loading wrapper with in-flight tracking |
| Distributed? | No — one process; distributed caching is a separate design | State lives in local memory |

**Functional requirements:** store values by key up to a capacity; evict according to a policy when full; expire entries whose TTL has passed; report hits, misses, evictions and expirations; load missing values through a supplied function.

**Non-functional requirements:** constant-time operations; never exceed capacity; correct under concurrent access; one load per missing key even when many threads miss together; time injectable for testing.

## Step 2: Identify the entities

- **Cache** — the interface callers use.
- **BoundedCache** — the implementation: a map from key to entry, a capacity, a policy, a clock, a lock and counters.
- **Entry** — a value and its expiry time.
- **EvictionPolicy** — the strategy that tracks usage and names a victim. Implementations: **LruPolicy**, **LfuPolicy**, **FifoPolicy**.
- **Stats** — an immutable snapshot of counters, with the hit rate.
- **TimeSource** — where "now" comes from.
- **LoadingCache** — a wrapper that turns misses into loads and makes concurrent misses share one load.

The key design move is splitting **storage** (the map of values, owned by `BoundedCache`) from **ordering** (which key to evict, owned by the policy). The policy never sees values; it sees only keys and events: inserted, accessed, removed. That is why one cache class works with any policy.

## Step 3: Assign responsibilities and draw the classes

| Responsibility | Owner | Reason |
|---|---|---|
| Store and return values | `BoundedCache` | It owns the map |
| Decide if an entry has expired | `BoundedCache.get` | It has the entry's deadline and the clock |
| Track usage order or frequency | `EvictionPolicy` | Different policies need different structures |
| Choose the victim | `EvictionPolicy.victim` | Only the policy knows its order |
| Keep map and policy consistent | `BoundedCache`, under one lock | They must change together |
| Count hits, misses, evictions | `BoundedCache` | It sees every operation |
| Load a missing value once | `LoadingCache` | Loading is optional behaviour layered on top |

```mermaid title="Cache classes"
classDiagram
    class Cache~K,V~ {
        <<interface>>
        +get(K) Optional~V~
        +put(K, V)
        +put(K, V, ttlMillis)
        +invalidate(K)
        +size() int
        +stats() Stats
    }
    class BoundedCache~K,V~ {
        -map: HashMap
        -capacity: int
        -policy: EvictionPolicy
        -lock: ReentrantLock
    }
    class EvictionPolicy~K~ {
        <<interface>>
        +onInsert(K)
        +onAccess(K)
        +onRemove(K)
        +victim() K
    }
    class LruPolicy
    class LfuPolicy
    class FifoPolicy
    class LoadingCache~K,V~ {
        -cache: Cache
        -inFlight: ConcurrentHashMap
        +get(K, loader) V
    }
    class Stats {
        <<record>>
        +hitRate() double
    }
    Cache <|.. BoundedCache
    BoundedCache --> EvictionPolicy
    EvictionPolicy <|.. LruPolicy
    EvictionPolicy <|.. LfuPolicy
    EvictionPolicy <|.. FifoPolicy
    LoadingCache --> Cache
    BoundedCache ..> Stats
```

What to notice: the policy interface is four event methods and one question. Any policy that can answer "who goes next?" in O(1) from those events plugs in — including ones you might add later, such as "evict the entry closest to expiry".

## The data structures behind O(1) eviction

### LRU: a hash map into a doubly linked list

LRU needs two operations to be fast: "move this key to the most-recent end" on every access, and "find the least-recent key" on every eviction. A list ordered by recency gives the second for free (it is at the tail). The first needs to find the key's position in the list without scanning, so a hash map stores, for each key, a pointer to its list node. And because a node is removed from the middle of the list, the list must be **doubly** linked — a node needs its predecessor's address to unlink itself in O(1).

```mermaid title="LRU structure after put a, b, c and get a"
flowchart LR
    subgraph M["HashMap: key to node"]
        KA["a"]
        KB["b"]
        KC["c"]
    end
    H["head sentinel"] <--> NA["node a"] <--> NC["node c"] <--> NB["node b"] <--> T["tail sentinel"]
    KA -.-> NA
    KB -.-> NB
    KC -.-> NC
```

Read the list from head to tail as most to least recently used. `get(a)` unlinked node a and relinked it after the head, so b is now at the tail and will be evicted next. The two **sentinel** nodes (dummy head and tail) mean no node ever has a `null` neighbour, which removes every special case for empty lists and end nodes.

Java's `LinkedHashMap` contains this exact structure: construct it with `accessOrder = true` and override `removeEldestEntry` to cap its size, and you have an LRU cache in a few lines. Interviewers usually ask you to build it by hand first, then accept the `LinkedHashMap` version as "what I'd use in production code".

### LFU: frequency buckets

LFU must find the key with the lowest access count, breaking ties by recency, and update a key's count on every access — all in O(1). A heap would give O(log n). The O(1) trick keeps:

- `freq`: key → its count;
- `buckets`: count → the keys with that count, in insertion order (a `LinkedHashSet`, so the oldest is first);
- `minFreq`: the smallest count that currently has keys.

An access moves a key from bucket `f` to bucket `f + 1`; if bucket `f` becomes empty and was the minimum, the minimum becomes `f + 1`. An insert puts the key in bucket 1 and sets the minimum to 1. The victim is the first key of bucket `minFreq`. Every step is a constant number of hash operations.

## The implementation

All parts sit inside `public class CacheDemo { ... }` with imports of `java.util.*`, `java.util.concurrent.*`, `java.util.concurrent.atomic.*`, `java.util.concurrent.locks.*` and `java.util.function.*`.

### The contract

```java title="CacheDemo.java (part 1: the contract)"
interface Cache<K, V> {
    Optional<V> get(K key);
    void put(K key, V value);
    void put(K key, V value, long ttlMillis);
    void invalidate(K key);
    int size();
    Stats stats();
}

record Stats(long hits, long misses, long evictions, long expirations) {
    double hitRate() { return hits + misses == 0 ? 0 : (double) hits / (hits + misses); }
    @Override public String toString() {
        return String.format("hits=%d misses=%d evictions=%d expirations=%d hitRate=%.0f%%",
                hits, misses, evictions, expirations, 100 * hitRate());
    }
}

interface TimeSource { long millis(); }

/** Decides which key leaves when the cache is full. Not thread-safe on its own. */
interface EvictionPolicy<K> {
    void onInsert(K key);
    void onAccess(K key);
    void onRemove(K key);
    K victim();
}
```

`get` returns `Optional<V>`, which forces callers to handle a miss and lets the cache store values that are legitimately "nothing" in a wrapper of their own if needed. `Stats` is an immutable snapshot, so reading statistics never races with updates. The policy's comment says it is not thread-safe on its own: thread safety is the cache's job, because the map and the policy must change together.

### Three policies

```java title="CacheDemo.java (part 2: three eviction policies)"
/** Least recently used: a hash map into a doubly linked list, most recent at the head. */
static final class LruPolicy<K> implements EvictionPolicy<K> {
    private final class Node { K key; Node prev, next; Node(K k) { key = k; } }
    private final Map<K, Node> nodes = new HashMap<>();
    private final Node head = new Node(null), tail = new Node(null);   // sentinels
    LruPolicy() { head.next = tail; tail.prev = head; }

    private void unlink(Node n) { n.prev.next = n.next; n.next.prev = n.prev; }
    private void addFirst(Node n) {
        n.next = head.next; n.prev = head;
        head.next.prev = n; head.next = n;
    }
    public void onInsert(K key) { Node n = new Node(key); nodes.put(key, n); addFirst(n); }
    public void onAccess(K key) { Node n = nodes.get(key); unlink(n); addFirst(n); }
    public void onRemove(K key) { unlink(nodes.remove(key)); }
    public K victim() { return tail.prev.key; }                         // O(1)
    @Override public String toString() {
        StringBuilder sb = new StringBuilder("[");
        for (Node n = head.next; n != tail; n = n.next) sb.append(n == head.next ? "" : " ").append(n.key);
        return sb.append("]").toString();
    }
}

/** Least frequently used, ties broken by least recent: O(1) with frequency buckets. */
static final class LfuPolicy<K> implements EvictionPolicy<K> {
    private final Map<K, Integer> freq = new HashMap<>();
    private final Map<Integer, LinkedHashSet<K>> buckets = new HashMap<>();
    private int minFreq = 0;

    public void onInsert(K key) {
        freq.put(key, 1);
        buckets.computeIfAbsent(1, f -> new LinkedHashSet<>()).add(key);
        minFreq = 1;
    }
    public void onAccess(K key) {
        int f = freq.get(key);
        LinkedHashSet<K> b = buckets.get(f);
        b.remove(key);
        if (b.isEmpty()) { buckets.remove(f); if (minFreq == f) minFreq = f + 1; }
        freq.put(key, f + 1);
        buckets.computeIfAbsent(f + 1, x -> new LinkedHashSet<>()).add(key);
    }
    public void onRemove(K key) {
        int f = freq.remove(key);
        LinkedHashSet<K> b = buckets.get(f);
        b.remove(key);
        if (b.isEmpty()) {
            buckets.remove(f);
            if (minFreq == f) minFreq = buckets.keySet().stream().min(Integer::compare).orElse(0);
        }
    }
    public K victim() { return buckets.get(minFreq).iterator().next(); }
    @Override public String toString() { return new TreeMap<>(freq).toString(); }
}

/** First in, first out: access does not change the order. */
static final class FifoPolicy<K> implements EvictionPolicy<K> {
    private final LinkedHashSet<K> order = new LinkedHashSet<>();
    public void onInsert(K key) { order.add(key); }
    public void onAccess(K key) { }
    public void onRemove(K key) { order.remove(key); }
    public K victim() { return order.iterator().next(); }
}
```

`LruPolicy` is the structure from the diagram. `onAccess` is unlink-then-add-first; `victim` reads `tail.prev`. `LfuPolicy` is the bucket structure. `onRemove` (used for explicit invalidation and expiry, which can remove any key) may empty the minimum bucket; the code then searches the remaining buckets for the new minimum. That search is over distinct counts, not keys, and happens only on removals; in an eviction the victim's bucket was the minimum and the next insert resets the minimum to 1 anyway. `FifoPolicy` is a `LinkedHashSet` in insertion order whose `onAccess` does nothing — which is the whole difference between FIFO and LRU.

### The cache

```java title="CacheDemo.java (part 3: the bounded cache)"
static final class BoundedCache<K, V> implements Cache<K, V> {
    private record Entry<V>(V value, long expiresAt) {}
    private final int capacity;
    private final EvictionPolicy<K> policy;
    private final TimeSource time;
    private final Map<K, Entry<V>> map = new HashMap<>();
    private final ReentrantLock lock = new ReentrantLock();
    private long hits, misses, evictions, expirations;

    BoundedCache(int capacity, EvictionPolicy<K> policy, TimeSource time) {
        if (capacity <= 0) throw new IllegalArgumentException("capacity must be positive");
        this.capacity = capacity; this.policy = policy; this.time = time;
    }

    public Optional<V> get(K key) {
        lock.lock();
        try {
            Entry<V> e = map.get(key);
            if (e != null && e.expiresAt() <= time.millis()) {    // lazy expiry
                map.remove(key);
                policy.onRemove(key);
                expirations++;
                e = null;
            }
            if (e == null) { misses++; return Optional.empty(); }
            hits++;
            policy.onAccess(key);
            return Optional.of(e.value());
        } finally {
            lock.unlock();
        }
    }

    public void put(K key, V value) { put(key, value, Long.MAX_VALUE); }

    public void put(K key, V value, long ttlMillis) {
        lock.lock();
        try {
            long now = time.millis();
            long expiresAt = ttlMillis == Long.MAX_VALUE ? Long.MAX_VALUE : now + ttlMillis;
            if (map.containsKey(key)) {
                map.put(key, new Entry<>(value, expiresAt));
                policy.onAccess(key);
                return;
            }
            if (map.size() == capacity) {
                K victim = policy.victim();
                map.remove(victim);
                policy.onRemove(victim);
                evictions++;
            }
            map.put(key, new Entry<>(value, expiresAt));
            policy.onInsert(key);
        } finally {
            lock.unlock();
        }
    }

    public void invalidate(K key) {
        lock.lock();
        try {
            if (map.remove(key) != null) policy.onRemove(key);
        } finally {
            lock.unlock();
        }
    }

    public int size() {
        lock.lock();
        try { return map.size(); } finally { lock.unlock(); }
    }

    public Stats stats() {
        lock.lock();
        try { return new Stats(hits, misses, evictions, expirations); }
        finally { lock.unlock(); }
    }

    String order() {
        lock.lock();
        try { return policy.toString(); } finally { lock.unlock(); }
    }
}
```

Every public method takes the one lock, does its work on both the map and the policy, and releases the lock in `finally`. Three details deserve attention:

- **Expiry is lazy.** An expired entry is removed when someone asks for it, not by a background timer. That costs nothing for entries never read again — but they occupy space until evicted. Real caches combine lazy expiry with periodic sweeps; Redis, for example, expires keys lazily on access and also samples keys with expiry in the background.
- **Updating an existing key is an access, not an insert.** It must not evict anything and must not create a second policy entry.
- **Evict before insert.** When the map holds `capacity` entries, the victim is removed first, so the size never exceeds the capacity even momentarily.

### Loading each key once

```java title="CacheDemo.java (part 4: read-through loading)"
static final class LoadingCache<K, V> {
    private final Cache<K, V> cache;
    private final ConcurrentHashMap<K, CompletableFuture<V>> inFlight = new ConcurrentHashMap<>();

    LoadingCache(Cache<K, V> cache) { this.cache = cache; }

    V get(K key, Function<K, V> loader) {
        Optional<V> hit = cache.get(key);
        if (hit.isPresent()) return hit.get();
        CompletableFuture<V> mine = new CompletableFuture<>();
        CompletableFuture<V> other = inFlight.putIfAbsent(key, mine);
        if (other != null) return other.join();          // someone is already loading
        try {
            // A load may have finished between our miss and our claim: look again.
            Optional<V> again = cache.get(key);
            V v = again.isPresent() ? again.get() : loader.apply(key);
            if (again.isEmpty()) cache.put(key, v);
            mine.complete(v);
            return v;
        } catch (RuntimeException e) {
            mine.completeExceptionally(e);
            throw e;
        } finally {
            inFlight.remove(key, mine);
        }
    }
}
```

When a popular key is missing — because it expired, or the cache just started — every concurrent request misses together. If each one calls the database, a single expiry becomes a burst of identical queries: a **cache stampede** (see [[c10-stampede]] and [[d5-cache-stampede]]). `LoadingCache` lets the first thread claim the key in a `ConcurrentHashMap` of futures with the atomic `putIfAbsent`; the others find the claim and wait on the same future. After claiming, the winner checks the cache once more, because a previous load may have finished between its miss and its claim. When the load completes, the claim is removed with `remove(key, mine)`, which removes only this thread's own future.

### Scenarios and tests

```java title="CacheDemo.java (part 5: scenarios and tests)"
static int passed = 0, failed = 0;
static void check(String name, boolean ok) {
    System.out.println((ok ? "PASS " : "FAIL ") + name);
    if (ok) passed++; else failed++;
}

static double replay(EvictionPolicy<String> policy, List<String> trace, int capacity) {
    BoundedCache<String, String> c = new BoundedCache<>(capacity, policy, () -> 0);
    for (String k : trace) if (c.get(k).isEmpty()) c.put(k, "v");
    return c.stats().hitRate();
}

public static void main(String[] args) throws Exception {
    AtomicLong now = new AtomicLong();
    TimeSource clock = now::get;

    BoundedCache<String, Integer> lru = new BoundedCache<>(3, new LruPolicy<>(), clock);
    lru.put("a", 1); lru.put("b", 2); lru.put("c", 3);
    lru.get("a");
    System.out.println("LRU order after get(a), most recent first: " + lru.order());
    lru.put("d", 4);
    System.out.println("LRU after put(d): " + lru.order() + "  b evicted: " + lru.get("b").isEmpty());

    BoundedCache<String, Integer> lfu = new BoundedCache<>(3, new LfuPolicy<>(), clock);
    lfu.put("a", 1); lfu.put("b", 2); lfu.put("c", 3);
    lfu.get("a"); lfu.get("a"); lfu.get("c");
    System.out.println("LFU frequencies: " + lfu.order());
    lfu.put("d", 4);
    System.out.println("LFU after put(d): " + lfu.order());

    // Hot keys, then a one-off scan, then the hot keys again.
    List<String> trace = new ArrayList<>();
    for (int r = 0; r < 5; r++) trace.addAll(List.of("h1", "h2", "h3", "h1", "h2"));
    for (int i = 1; i <= 6; i++) trace.add("scan" + i);
    for (int r = 0; r < 5; r++) trace.addAll(List.of("h1", "h2", "h3"));
    System.out.printf("hit rate on %d requests, capacity 4: LRU %.0f%%, LFU %.0f%%, FIFO %.0f%%%n",
            trace.size(), 100 * replay(new LruPolicy<>(), trace, 4),
            100 * replay(new LfuPolicy<>(), trace, 4), 100 * replay(new FifoPolicy<>(), trace, 4));

    BoundedCache<String, String> ttl = new BoundedCache<>(10, new LruPolicy<>(), clock);
    ttl.put("session:9", "alice", 5_000);
    now.set(4_999);
    System.out.println("TTL at 4999 ms: " + ttl.get("session:9").orElse("(miss)"));
    now.set(5_000);
    System.out.println("TTL at 5000 ms: " + ttl.get("session:9").orElse("(miss)")
            + "  " + ttl.stats());

    // Eight threads miss on the same key at once.
    LoadingCache<String, String> users = new LoadingCache<>(
            new BoundedCache<>(100, new LruPolicy<>(), clock));
    AtomicInteger loads = new AtomicInteger();
    CountDownLatch go = new CountDownLatch(1), loading = new CountDownLatch(1),
            allWaiting = new CountDownLatch(7);
    Function<String, String> slowDb = k -> {
        loads.incrementAndGet();
        loading.countDown();
        try { allWaiting.await(2, TimeUnit.SECONDS); } catch (InterruptedException e) { }
        return "row for " + k;
    };
    ExecutorService pool = Executors.newFixedThreadPool(8);
    List<Future<String>> results = new ArrayList<>();
    results.add(pool.submit(() -> { go.await(); return users.get("user:7", slowDb); }));
    go.countDown();
    loading.await();                                   // the first thread is inside the loader
    for (int i = 0; i < 7; i++) {
        results.add(pool.submit(() -> { allWaiting.countDown(); return users.get("user:7", slowDb); }));
    }
    Set<String> seen = new HashSet<>();
    for (Future<String> f : results) seen.add(f.get());

    // Four threads hammer a small cache with random keys.
    BoundedCache<Integer, Integer> shared = new BoundedCache<>(100, new LfuPolicy<>(), clock);
    List<Future<?>> fs = new ArrayList<>();
    for (int t = 0; t < 4; t++) {
        int seed = t;
        fs.add(pool.submit(() -> {
            Random rnd = new Random(seed);
            for (int i = 0; i < 20_000; i++) {
                int k = rnd.nextInt(500);
                if (shared.get(k).isEmpty()) shared.put(k, k);
            }
            return null;
        }));
    }
    for (Future<?> f : fs) f.get();
    pool.shutdown();
    Stats s = shared.stats();

    System.out.println("Tests:");
    check("LRU evicted the least recently used key", lru.get("b").isEmpty() && lru.size() == 3);
    check("LFU evicted the least frequently used key", lfu.get("b").isEmpty());
    check("entry expires exactly at its deadline", ttl.size() == 0);
    check("8 concurrent misses -> 1 load, same value", loads.get() == 1 && seen.size() == 1);
    check("cache never exceeds capacity under 4 threads", shared.size() == 100);
    check("every request counted once", s.hits() + s.misses() == 80_000);
    System.out.println(passed + " passed, " + failed + " failed");
}
```

```output
LRU order after get(a), most recent first: [a c b]
LRU after put(d): [d a c]  b evicted: true
LFU frequencies: {a=3, b=1, c=2}
LFU after put(d): {a=3, c=2, d=1}
hit rate on 46 requests, capacity 4: LRU 74%, LFU 80%, FIFO 74%
TTL at 4999 ms: alice
TTL at 5000 ms: (miss)  hits=1 misses=1 evictions=0 expirations=1 hitRate=50%
Tests:
PASS LRU evicted the least recently used key
PASS LFU evicted the least frequently used key
PASS entry expires exactly at its deadline
PASS 8 concurrent misses -> 1 load, same value
PASS cache never exceeds capacity under 4 threads
PASS every request counted once
6 passed, 0 failed
```

## Dry run: reading the output

**LRU, capacity 3.** After `put a, b, c` the order is `[c b a]`, most recent first. `get(a)` moves a to the front: `[a c b]`. `put(d)` finds the cache full, evicts the tail `b`, and inserts d at the front: `[d a c]`.

**LFU, capacity 3.** After the puts each key has count 1. `get(a)` twice and `get(c)` once give a = 3, b = 1, c = 2. `put(d)` evicts from the minimum bucket, which holds only b. d enters with count 1.

**Policy comparison.** The trace has 46 requests: 25 to three hot keys, then a one-off **scan** of six keys that are never requested again, then 15 more hot requests. With room for four entries:

| Phase | LRU and FIFO | LFU |
|---|---|---|
| Warm-up | 3 misses, then 22 hits | Same |
| Scan of 6 new keys | 6 misses; each insert pushes out the oldest entry, so all three hot keys are evicted | 6 misses; each scan key enters with count 1 and evicts the previous scan key, so the hot keys (counts 5 to 10) survive |
| Hot keys again | 3 misses to reload them, then 12 hits | 15 hits |
| Total | 12 misses, 34 hits: 74% | 9 misses, 37 hits: 80% |

The scan is the textbook weakness of LRU: a single pass over data that is never reused flushes everything useful. LFU resists it here. LFU has its own weakness — a key that was very popular last week keeps a high count and squats in the cache after it stops being used — which is why production policies age or decay counts.

**TTL.** An entry with a 5,000 ms TTL is returned at 4,999 ms and expired at exactly 5,000 ms (`expiresAt <= now`), counted as an expiration and a miss.

**Concurrency.** Eight threads miss on `user:7` together; the loader runs once and all eight receive the same value. Four threads then perform 80,000 random get-or-put operations on a capacity-100 LFU cache; the size ends at exactly 100 and every request is counted exactly once.

```quiz
Q: In an O(1) LRU cache, why must the linked list be doubly linked?
- [ ] So the list can be traversed in both directions when printing
- [x] So a node located through the hash map can be unlinked without walking the list to find its predecessor
- [ ] So that the most recently used item can be found at either end
- [ ] Because Java's `LinkedList` is doubly linked
> On every access the node must move to the front, which means removing it from the middle of the list. In a singly linked list, removing a node requires its predecessor, and finding that predecessor means walking from the head — O(n). With a `prev` pointer, the node can unlink itself in O(1), and the hash map already located the node in O(1).
```

## Choosing an eviction policy

| Policy | Hit rate on typical workloads | Scan resistance | Bookkeeping cost | Failure mode | Choose this when |
|---|---|---|---|---|---|
| LRU | Good when recent use predicts reuse (sessions, feeds) | Poor — one scan flushes the cache | Two pointers per entry plus a map entry | Large sequential reads evict hot data | General purpose default; recency-driven workloads |
| LFU | Good when popularity is stable (product catalogue, configuration) | Good | Count per entry and buckets | Old favourites never leave without ageing; new popular items struggle to get in | Skewed, stable popularity |
| FIFO | Lower than LRU in most workloads | Poor | Smallest | Evicts hot entries just because they are old | Very simple embedded caches; when access tracking is too costly |
| TTL only | Depends on TTL | n/a | Deadline per entry | Unbounded growth if capacity is not also enforced | Data that must be refreshed on a schedule; always combine with a size limit |
| Random | Surprisingly close to LRU on some workloads | Moderate | None | Unpredictable | Huge caches where bookkeeping cost dominates |
| Adaptive (for example, Window TinyLFU in Caffeine) | Usually best | Good | Small frequency sketch plus LRU segments | More complex to implement | Production Java caches — use the library |

```quiz
Q: A reporting job reads every row of a large table once each night, and the same service serves a small set of very popular product pages all day. With an LRU cache, what happens at night, and what is a good fix?
- [ ] Nothing changes, because LRU keeps the most popular items
- [x] The nightly scan evicts the popular pages, so the morning starts with a burst of misses; use a scan-resistant policy (LFU or an adaptive one) or bypass the cache for the batch job
- [ ] The cache grows beyond its capacity to fit the scan
- [ ] The product pages expire because of their TTL
> LRU only knows recency. Each scanned row becomes the most recent entry, so after enough rows every popular page has been pushed out. A frequency-aware policy keeps the popular pages because the scanned rows are each seen once. Often the simplest fix is not to cache the batch job's reads at all.
```

## Concurrency: one lock, and why loading needs more

The cache uses a single `ReentrantLock` around every operation. Even `get` changes state — it moves the key in the LRU list or bumps its LFU count — so a read-write lock would not help: there are no pure reads. One lock keeps the map and the policy consistent, which is what matters most; a policy whose list disagrees with the map produces a `NullPointerException` or, worse, evicts a key that is not there and lets the cache grow past capacity.

| Approach | Throughput under contention | Complexity | Consistency | Choose this when |
|---|---|---|---|---|
| One lock (this lesson) | Limited by one lock | Lowest | Exact LRU/LFU order | Moderate traffic; interviews |
| Striped locks (N independent caches by key hash) | Scales with stripes | Low | Exact order within a stripe only; capacity split per stripe | High traffic where approximate global order is fine |
| `ConcurrentHashMap` + buffered policy updates (Caffeine's approach) | Very high | High | Policy updates applied in batches, so order is slightly delayed | Production; use the library |
| `ConcurrentHashMap` alone, no eviction | Very high | Lowest | No size bound | Only when the key set is naturally small and fixed |

The lock does not solve loading. If `LoadingCache.get` simply called `cache.get`, then the loader, then `cache.put`, every thread that missed would run the loader — the lock protects each step, not the sequence. And holding the cache's lock *during* the load would block every other key's reads behind one slow database call. Per-key in-flight futures solve both: threads that need the same key share one load, and threads that need other keys are not blocked.

```quiz
Q: A cache entry for a popular product expires, and 500 requests for it arrive within the next 20 ms, before the database query (which takes 50 ms) has returned. With a naive "get, on miss load and put" cache, how many database queries run, and how many with per-key single-flight loading?
- [ ] 1 and 1
- [x] About 500 and 1
- [ ] About 500 and about 500
- [ ] 1 and about 500
> Each naive request sees the miss and starts its own query, because the first query has not finished and filled the cache. With single-flight loading, the first request claims the key and the other 499 wait on its future, so the database sees one query. Production systems add a second defence — refreshing popular entries slightly before they expire, or adding random jitter to TTLs so many keys do not expire at the same instant.
```

## Back-of-the-envelope: how big is the cache?

Suppose you want to cache user profiles for a service with 2 million daily active users, where each serialised profile is about 1 KB, and you want the hot 20% in memory.

- Entries: 2,000,000 × 20% = 400,000.
- Values: 400,000 × 1 KB = 400 MB.
- Overhead per entry in this design: a `HashMap` entry (about 32–48 bytes), the key object (a short string, about 50 bytes), the `Entry` record (about 24 bytes), and the LRU node with two pointers (about 32 bytes) plus the policy's own map entry (about 40 bytes) — roughly 200 bytes. 400,000 × 200 B = 80 MB.
- Total: about 480 MB of heap.

The overhead figures are rough and depend on the JVM, compressed pointers and key types; measure with a heap profiler before committing. The lesson in the arithmetic is that bookkeeping can be 20% of the cache for 1 KB values and more than the values themselves for small values (caching 8-byte numbers this way would be mostly overhead). That is one reason production caches support **weight-based** capacity — limiting total bytes rather than entry count — and why a cache this size often moves out of the application heap into a dedicated cache server.

## Failure walkthroughs

**The source of truth changes.** The cache keeps serving the old value until the entry expires or is invalidated. A TTL bounds how stale data can get; explicit invalidation on writes reduces staleness further but must happen *after* the database write commits, or a concurrent reader can reload the old value into the cache. The patterns and their races are in [[c10-invalidation]] and [[d5-cache-invalidation]].

**The loader throws.** In `LoadingCache`, the exception completes the shared future exceptionally, so every waiting thread receives the same failure, and the claim is removed so the next request tries again. Nothing is cached. Caching failures briefly (a "negative" entry for a few seconds) protects a struggling database from retry storms; caching them for long hides recoveries.

**The loader hangs.** Every thread waiting on that key hangs with it. Production loaders need a timeout, and callers can use `orTimeout` on the future. Serving the last known value while a refresh runs in the background — stale-while-revalidate ([[c10-stale-while-revalidate]]) — keeps reads fast even when the source is slow.

**The process restarts.** An in-process cache starts empty: a **cold start**. Every request misses until the cache warms, and the database sees a traffic spike exactly when the service is least ready. Rolling restarts (one instance at a time), pre-warming popular keys and a shared cache tier all soften it ([[d5-cold-warm-cache]]).

**The cache is wrong.** A bug corrupts the policy list. Because the map and policy change under one lock and are tested together (the 80,000-operation test checks that size and counts stay consistent), this is rare — but every cache should have an operator switch to clear it, because "flush the cache" is the first thing someone will try.

## Extending the design

| Extension | Change |
|---|---|
| Weight-based capacity (bytes) | A `Weigher<K,V>`; evict until `totalWeight + newWeight <= maxWeight` |
| Refresh-ahead | Track the load time; when a read finds an entry past a refresh threshold but before expiry, return it and reload in the background |
| Removal listeners | Callback on evict, expire and invalidate — Observer — for metrics or write-behind |
| Write-through or write-behind | A `CacheWriter` called on `put`, synchronously or queued ([[c10-read-through-write-through]], [[c10-write-behind]]) |
| Negative caching | Store a sentinel for "not found" with a short TTL |
| Soft or weak values | Let the garbage collector reclaim values under memory pressure — unpredictable, rarely the right tool |
| Distributed | Partition keys across nodes with consistent hashing; replicate hot keys ([[d10-cache-partition-replicate]]) |

## In real systems

In Java, production in-process caches are almost always **Caffeine** (or Guava's older cache): a concurrent hash map, a near-optimal adaptive eviction policy called Window TinyLFU, size and weight bounds, expiry after write or access, refresh-ahead, statistics and single-flight loading — the features in this lesson, built for very high concurrency. Spring's caching annotations can use it as a backend.

Shared caches such as Redis and Memcached sit outside the application so that many instances see one copy. Redis offers several eviction policies when memory is full, including approximate LRU and LFU that sample a few keys instead of maintaining exact order, trading a little accuracy for no per-key list overhead ([[c10-memory-eviction]]). Many systems use both tiers: a small in-process cache in front of a shared one ([[d7-multi-layer-cache]], [[c10-local-vs-remote-cache]]).

## Trade-offs and alternatives

| Decision | Choice here | Alternative | When the alternative wins |
|---|---|---|---|
| Policy | Strategy with LRU, LFU, FIFO | Hard-coded LRU | A single-purpose cache with a known workload |
| LRU structure | Hand-written map + doubly linked list | `LinkedHashMap` with access order | Production code where you do not need a pluggable policy |
| Expiry | Lazy, on read | Background sweeper | Many entries written and never read again |
| Thread safety | One lock | Striped caches; Caffeine | High throughput |
| Loading | Per-key single flight | Plain get-load-put | Cheap, idempotent loads where duplicates do not matter |
| Capacity | Entry count | Total weight | Values of very different sizes |
| Location | In process | Shared cache server | Many instances need the same data, or the cache is larger than one heap |

## Common mistakes

**Scanning for the oldest entry on eviction.** O(n) eviction defeats the purpose. Interviewers specifically listen for the hash-map-plus-linked-list structure.

**A singly linked list.** It cannot unlink a node in O(1).

**Forgetting to remove the key from the map when evicting from the list** (or the reverse). The two structures drift apart, and the cache either grows without bound or throws on a missing node.

**Treating `get` as a read-only operation.** In LRU and LFU, `get` mutates the policy, so it needs the same lock as `put`.

**Using a `PriorityQueue` for LRU.** Updating a key's position means removing it from the heap — O(n) to find it — and even with an index it is O(log n), not O(1).

**TTL without a size limit.** A burst of unique keys with long TTLs fills the heap.

**Loading under the cache-wide lock.** One slow load blocks every other key.

> [!MISTAKE] Caching without a plan for staleness
> "We'll cache it" is half a design. Say how long data may be stale, what invalidates it, and what happens when the cache is cold or wrong. Interviewers probe this more than the eviction algorithm.

## Interview perspective

The most common form is "implement an LRU cache with `get` and `put` in O(1)" — often as a coding question with a 20-minute budget. The LLD form adds pluggable policies, TTL, statistics and thread safety.

> [!INTERVIEW] What a strong answer sounds like
> "Values live in a hash map; the eviction order lives in a policy object so LRU, LFU and FIFO are interchangeable. LRU is a hash map into a doubly linked list with sentinels, so access and eviction are O(1); LFU uses frequency buckets and a minimum-frequency pointer. Entries carry an expiry time that I check lazily on reads. Every operation takes one lock because even `get` mutates the policy. Loading goes through per-key futures so a hot key that expires is loaded once, not once per request. In production I'd use Caffeine, and for a shared cache Redis — and I'd decide up front how stale each kind of data is allowed to be."

Questions to expect:

- **Implement LRU in O(1).** Map plus doubly linked list; walk through get, put, evict; mention sentinels; offer `LinkedHashMap`.
- **Make the policy pluggable.** Policy interface with insert, access, remove events and a victim.
- **LRU versus LFU?** Recency versus frequency; scans versus stale favourites.
- **Implement LFU in O(1).** Frequency buckets and `minFreq`.
- **Add TTL.** Deadline per entry; lazy plus periodic expiry; jittered TTLs.
- **Make it thread-safe.** Why one lock; striping; why not a read-write lock.
- **What is a cache stampede and how do you prevent it?** Single flight, early refresh, jitter.
- **How much memory will it use?** Entries × (value + overhead), with stated assumptions.

## Practice

### Exercise 1 (easy): LRU with `LinkedHashMap`

Write `SimpleLru<K,V>` in under fifteen lines using `LinkedHashMap`. Show that after `put a, b, c`, `get a`, `put d` (capacity 3), the key `b` is gone.

> [!HINT] Hint
> The three-argument constructor's last parameter switches from insertion order to access order. `removeEldestEntry` is called after every insert.

> [!HINT] Solution
> ```java
> static final class SimpleLru<K, V> extends LinkedHashMap<K, V> {
>     private final int capacity;
>     SimpleLru(int capacity) {
>         super(16, 0.75f, true);          // true = access order
>         this.capacity = capacity;
>     }
>     @Override protected boolean removeEldestEntry(Map.Entry<K, V> eldest) {
>         return size() > capacity;
>     }
> }
> ```
> After the sequence, `keySet()` iterates `[c, a, d]` (least to most recently used) and `containsKey("b")` is `false`. It is not thread-safe; wrap calls in a lock or use `Collections.synchronizedMap`, remembering that `get` reorders the map and so is a write.

### Exercise 2 (medium): a background sweeper

Lazy expiry leaves expired entries in memory until read. Add `int sweep(int maxToCheck)` that removes up to `maxToCheck` expired entries, and explain how to call it without hurting latency.

> [!HINT] Hint
> Scanning the whole map under the lock blocks every request. Bound the work per call, and remember where you stopped.

> [!HINT] Solution
> Keep a second structure ordered by deadline — a `TreeMap<Long, Set<K>>` from expiry time to keys — updated on put, invalidate, expiry and eviction. `sweep` takes the lock, repeatedly looks at `firstEntry()`; while its time is `<= now` and fewer than `maxToCheck` keys have been removed, removes those keys from the map, the policy and the deadline index, counting expirations. Call it from a scheduled executor every second with a small `maxToCheck` (say 100), so the lock is held briefly. Redis takes a similar bounded, sampled approach in its background expiry. Test with a manual clock: insert 1,000 entries with TTLs of 1 to 1,000 ms, advance to 500 ms, sweep with a limit of 1,000, and assert 500 remain.

### Exercise 3 (hard): striped cache

Build `StripedCache<K,V>` that holds 16 `BoundedCache` instances, routes each key by its hash, and gives each stripe one sixteenth of the capacity. Discuss what is lost compared with one cache, and measure throughput with 8 threads against the single-lock version.

> [!HINT] Hint
> Use `Math.floorMod(key.hashCode(), stripes)` (or spread the hash bits first). The eviction victim is now the least recently used key *within a stripe*, not globally.

> [!HINT] Solution
> The class holds `List<BoundedCache<K,V>>` built with capacity `ceil(total / 16)` each, and every method delegates to `stripes.get(floorMod(spread(key.hashCode()), 16))`, where `spread(h) = h ^ (h >>> 16)` mixes high bits into low ones as `HashMap` does. `size()` and `stats()` sum across stripes. What is lost: global LRU order (a stripe may evict its oldest key while a much older key sits in another stripe) and exact capacity use when keys hash unevenly (one hot stripe evicts while others have room). What is gained: 16 independent locks, so threads touching different keys rarely contend. A fair benchmark warms up the JVM, runs each version for several seconds with 8 threads doing a realistic get/put mix over a key range larger than capacity, and reports operations per second and hit rate; expect higher throughput and a slightly lower hit rate for the striped cache. Use a benchmarking harness such as JMH for numbers you intend to trust.

## Quick revision {#quick-revision}

- Interface: `get` → `Optional`, `put`, `put` with TTL, `invalidate`, `size`, `stats`. Storage (map of entries) separate from ordering (policy).
- Policy interface: `onInsert`, `onAccess`, `onRemove`, `victim`. LRU, LFU, FIFO plug in.
- LRU in O(1): hash map key → node + doubly linked list with head and tail sentinels; access = unlink + add first; victim = `tail.prev`. `LinkedHashMap(…, true)` + `removeEldestEntry` in production.
- LFU in O(1): key → count, count → `LinkedHashSet` of keys, `minFreq`; ties broken by recency. Needs ageing in practice.
- LRU is flushed by scans; LFU resists scans but keeps stale favourites; adaptive policies (Window TinyLFU) combine both.
- TTL: deadline per entry, lazy check on read (`expiresAt <= now`), bounded background sweeps; always keep a size limit; jitter TTLs.
- Thread safety: one lock for map + policy (even `get` mutates); striping or Caffeine for throughput.
- Stampede: per-key in-flight futures (`putIfAbsent`), re-check after claiming, never load under the global lock.
- Memory: entries × (value + ~200 B overhead in a hand-built design); weight-based limits for variable sizes.

## Key takeaways {#key-takeaways}

- A cache is a bounded map plus a policy for what to forget; separating the two makes the policy a swappable strategy.
- O(1) LRU comes from pairing a hash map with a doubly linked list; O(1) LFU from frequency buckets with a minimum pointer.
- No eviction policy wins everywhere: recency, frequency and simplicity each fail on some access pattern, as the scan example shows.
- Every operation that touches the policy is a write, so the map and policy must change together under one lock (or a more elaborate concurrent design).
- Loading is where caches fail in production: single-flight loading, TTL jitter and early refresh keep one expiry from becoming a database stampede.
- Size the cache with explicit assumptions, and decide how stale each kind of data may be before deciding how to cache it.
