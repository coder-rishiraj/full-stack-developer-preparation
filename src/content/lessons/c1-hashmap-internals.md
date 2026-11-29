---
summary: HashMap gives average constant-time lookup by turning a key into an array index. You will learn exactly how Java does that — hash spreading, buckets, collision chains, tree bins and resizing — so you can predict its performance, size it well and avoid the bugs that make entries disappear.
difficulty: intermediate
minutes: 50
objectives:
  - Trace how `put` and `get` turn a key into a bucket index using `hashCode`, hash spreading and a power-of-two table
  - Explain why the `equals`/`hashCode` contract and immutable keys are required, and debug a "lost" entry
  - Describe how collisions are resolved with chains and, since Java 8, red-black tree bins
  - Calculate when a resize happens and explain how entries are split between the old and new index
  - Choose between HashMap, LinkedHashMap, TreeMap and ConcurrentHashMap for a given requirement
---

## Introduction

An array answers "what is at position 7?" in one step, because the address of element 7 is a simple calculation. Most real lookups are not by small integer position, though. You want the user whose email is `ada@example.com`, the price of product `SKU-1182`, or the count of the word `"the"`. A list of pairs would work, but finding one key means scanning every pair: O(n) per lookup.

A **hash table** removes the scan. It converts the key into an integer (a **hash**), uses that integer to choose a slot in an array, and stores the entry there. To find the key again, it recomputes the same hash and goes straight to the same slot. If the hash function spreads keys evenly, each slot holds only a handful of entries, and lookup takes constant time on average.

`java.util.HashMap` is Java's general-purpose hash table and one of the most used classes in the JDK. Caches, request-scoped lookups, frequency counts, deduplication, grouping in streams (`Collectors.groupingBy` builds one by default) and countless framework internals rely on it. Using it well does not require reading its source, but it does require an accurate picture of what happens inside, because that picture explains its rules: why keys must implement `equals` and `hashCode` consistently, why mutating a key loses the entry, why a map with a bad hash function becomes slow, and why sizing it up front saves work. This lesson builds that picture against the OpenJDK implementation (Java 8 through Java 21 share the design described here).

## Before you start

- [[a1-hashmap]] — the `Map` API from the user's side: `put`, `get`, `getOrDefault`, `merge`.
- [[c1-hashcode]] and [[c1-equals]] — what the two methods mean and the contract between them.
- [[a1-big-o]] — the difference between average, worst-case and amortised cost.
- [[a6-bst]] — helpful for the tree-bin section; you only need the idea that a balanced search tree finds a key in O(log n).

## The intuition

Picture a cloakroom with 16 numbered hooks. When you hand over a coat, the attendant looks at your ticket name, runs a quick calculation that always gives the same hook number for the same name, and hangs the coat on that hook. When you come back, the attendant redoes the calculation and walks straight to the hook. Nobody searches the whole room.

Two names can produce the same hook number. Then both coats hang on the same hook, and the attendant has to check the name tag on each coat on that hook. That is a **collision**, and it is normal. It only becomes a problem if many names land on the same hook, because then the "check each tag" step becomes a long search. When the room gets crowded, the attendant moves everything to a room with twice as many hooks, recalculating each coat's hook as it moves. That is a **resize**.

The analogy holds well, with one refinement: the "name tag check" in Java is `equals`, and the "calculation" is `hashCode` followed by a few bit operations. Everything below fills in those two steps.

## The data structure

Inside a `HashMap` there is one field that matters most:

```java
transient Node<K,V>[] table;   // the bucket array (from OpenJDK's HashMap)
```

Each array slot is a **bucket**. A bucket is either empty (`null`), the head of a singly linked list of `Node` objects, or the root of a small red-black tree of `TreeNode` objects. A `Node` holds four fields: the cached `hash` of the key, the `key`, the `value`, and `next` (the following node in the same bucket).

| Field / constant | Default | Meaning |
|---|---|---|
| `table.length` (capacity) | 16 | Always a power of two |
| `loadFactor` | 0.75 | How full the table may get before it grows |
| `threshold` | 12 (16 × 0.75) | Size at which the next `put` triggers a resize |
| `TREEIFY_THRESHOLD` | 8 | Chain length at which a bucket may become a tree |
| `UNTREEIFY_THRESHOLD` | 6 | Tree size at which a split bucket goes back to a list |
| `MIN_TREEIFY_CAPACITY` | 64 | Below this capacity, a long chain triggers a resize instead of a tree |

The table is created lazily: `new HashMap<>()` allocates no array at all. The first `put` allocates the 16-slot table. That is why an empty `HashMap` costs very little memory.

## From key to bucket index

`put(key, value)` and `get(key)` start with the same three steps.

**Step 1: call `hashCode()`.** The key's own `hashCode` returns an `int`. For a `String` it is computed from the characters (`s[0]*31^(n-1) + … + s[n-1]`), for an `Integer` it is the value itself, and for a `record` the compiler generates one from all components.

**Step 2: spread the bits.** HashMap does not use the raw hash. It computes:

```java
static final int hash(Object key) {   // from OpenJDK's HashMap
    int h;
    return (key == null) ? 0 : (h = key.hashCode()) ^ (h >>> 16);
}
```

This XORs the top 16 bits into the bottom 16. The reason is step 3.

**Step 3: mask to an index.** Because capacity `n` is a power of two, `hash % n` equals `hash & (n - 1)`, and the bitwise AND is cheaper than division and never negative. But the AND keeps only the lowest few bits: with 16 buckets, only the bottom 4 bits of the hash choose the bucket. Keys whose hash codes differ only in their high bits (for example, floats or objects with hashes that are multiples of large powers of two) would all collide. Spreading folds the high bits down so they influence the index too. It is a deliberately cheap mix — one shift and one XOR — because it runs on every operation, and since Java 8 bad buckets are protected by tree bins anyway.

```java title="BucketIndex.java"
public class BucketIndex {
    // Same spreading step as java.util.HashMap.hash(Object)
    static int spread(Object key) {
        int h = key.hashCode();
        return h ^ (h >>> 16);
    }

    public static void main(String[] args) {
        String[] keys = {"apple", "banana", "cherry", "Aa", "BB"};
        for (String k : keys) {
            int h = k.hashCode();
            int index = spread(k) & (16 - 1);
            System.out.printf("%-7s hashCode=%11d  index(16)=%2d%n", k, h, index);
        }
    }
}
```

```output
apple   hashCode=   93029210  index(16)= 1
banana  hashCode=-1396355227  index(16)= 0
cherry  hashCode=-1361513063  index(16)= 1
Aa      hashCode=       2112  index(16)= 0
BB      hashCode=       2112  index(16)= 0
```

Two things are visible. Negative hash codes are fine — the mask produces a non-negative index. And `"Aa"` and `"BB"` have the *same* hash code, so they are guaranteed to share a bucket at every capacity. `"apple"` and `"cherry"` have different hash codes but still share bucket 1 in a 16-slot table; with more buckets they may separate.

## What `put` and `get` do

With the index known, `get(key)` does this:

1. Find bucket `table[(n - 1) & hash]`. If it is `null`, return `null`.
2. Walk the bucket. For each node, check `node.hash == hash` first (a cheap `int` compare that rejects most non-matches), then `node.key == key || key.equals(node.key)`.
3. Return the value of the first match, or `null`.

`put(key, value)` does the same search. If a matching node exists, it **replaces the value** and returns the old one; the key object stored in the map is not replaced. If no node matches, it appends a new node to the end of the chain (Java 8+; Java 7 inserted at the head), increments `size`, and if `size` now exceeds `threshold` it resizes.

```mermaid title="HashMap.put(key, value)"
flowchart TD
  A["hash = spread(key.hashCode())"] --> B["i = hash & (n - 1)"]
  B --> C{"table[i] empty?"}
  C -- yes --> D["place new Node in table[i]"]
  C -- no --> E{"node with equal hash and equals?"}
  E -- yes --> F["replace value, return old value"]
  E -- no --> G["append Node (or insert into tree)"]
  G --> H{"chain length >= 8?"}
  H -- yes --> I["treeify bucket, or resize if n < 64"]
  D --> J{"++size > threshold?"}
  G --> J
  J -- yes --> K["resize to 2n"]
```

The `null` key is allowed exactly once: `hash(null)` is 0, so it lives in bucket 0. `null` values are allowed too, which means `get` returning `null` is ambiguous — it may mean "absent" or "mapped to `null`". Use `containsKey` or `getOrDefault` when that distinction matters.

### Why the key contract exists

The search uses `hashCode` to choose *where* to look and `equals` to decide *which* node matches. Two rules follow, and they are the [[c1-hashcode]] contract:

- If `a.equals(b)`, then `a.hashCode() == b.hashCode()`. Break this and two equal keys land in different buckets, so `get` with an equal-but-different object misses, and `put` creates duplicates.
- `hashCode` must not change while the object is a key. The stored node caches the hash from insertion time and sits in the bucket chosen then.

The second rule is the one people break by accident:

```java title="LostKey.java"
import java.util.*;

public class LostKey {
    static final class Point {
        int x, y;
        Point(int x, int y) { this.x = x; this.y = y; }
        @Override public boolean equals(Object o) {
            return o instanceof Point p && p.x == x && p.y == y;
        }
        @Override public int hashCode() { return Objects.hash(x, y); }
    }

    public static void main(String[] args) {
        Map<Point, String> map = new HashMap<>();
        Point p = new Point(1, 2);
        map.put(p, "treasure");
        p.x = 99;                       // mutate a field used by hashCode
        System.out.println(map.get(p));                 // looks in the wrong bucket
        System.out.println(map.get(new Point(1, 2)));   // right bucket, equals fails
        System.out.println(map.size());
        System.out.println(map.containsValue("treasure"));
    }
}
```

```output
null
null
1
true
```

After the mutation, `get(p)` computes the hash of `(99, 2)` and looks in a bucket that (almost certainly) does not contain the node. `get(new Point(1, 2))` finds the right bucket, but the stored key is now `(99, 2)`, so `equals` fails. The entry still exists — `size` is 1 and `containsValue` finds it by scanning everything — but no key can reach it. In a long-running service this is a memory leak. The fix is to use immutable keys: `String`, boxed numbers, `record`s with immutable components, or classes with `final` fields.

A related trap: arrays use identity `equals` and `hashCode`, so `new int[]{1, 2}` as a key never matches another array with the same contents. Wrap them in a `List` or a record, or use `Arrays.hashCode`/`Arrays.equals` in a wrapper class.

## Hash Collisions & Treeify {#c1-hash-collision}

A **hash collision** happens when two different keys end up in the same bucket. There are two ways to get one. Either the keys have the same `hashCode` (like `"Aa"` and `"BB"`, both 2112), or they have different hash codes whose low bits match after spreading (like `"apple"` and `"cherry"` in a 16-slot table). Collisions cannot be avoided: there are about four billion `int` hash values and infinitely many possible strings, and a table of capacity `n` has only `n` buckets. A hash table's job is to handle collisions correctly and keep them rare.

### Separate chaining

HashMap uses **separate chaining**: every bucket holds a linked list of all nodes that map to it. Collisions therefore never lose data; they only make the walk in that bucket longer. With a good hash function and the 0.75 load factor, the expected chain length is tiny. The OpenJDK source comments give the probabilities under random hashes: about 61% of buckets are empty, 30% hold one node, 8% hold two, and a chain of eight occurs with probability below one in ten million. That is why the average cost of `get` is O(1).

The worst case is different. If every key has the same hash code, every key goes into one bucket, and before Java 8 every lookup became a linear walk of a linked list: O(n). That is not only a performance accident. Attackers exploited it (the 2011 "hash flooding" attacks on web frameworks) by sending HTTP parameters whose names were crafted to collide, making servers spend seconds on each request.

### Tree bins (Java 8+)

Java 8 added a defence. When a `put` makes a chain reach **8 nodes** (`TREEIFY_THRESHOLD`), HashMap considers converting that bucket into a **tree bin**: a red-black tree of `TreeNode`s ordered by hash. Lookup in a balanced tree of `k` nodes is O(log k), so even an all-colliding map degrades to O(log n) instead of O(n).

Two conditions shape when this happens:

- **Capacity must be at least 64** (`MIN_TREEIFY_CAPACITY`). In a small table, a long chain more likely means "too many entries for too few buckets" than "bad hash function", so HashMap resizes instead of treeifying. Resizing is the cure for crowding; trees are the cure for genuinely identical hashes.
- **Ordering inside the tree.** Nodes are ordered first by their hash value. When hashes are equal, HashMap uses `compareTo` if the keys are of the same class and implement `Comparable`. If not, it falls back to a tie-breaking order (class name, then identity hash) for *placement* — but then a lookup cannot know which branch to follow and may have to search both subtrees. So tree bins only fully rescue performance when colliding keys are `Comparable`. `String`, the boxed numbers and most JDK value types are.

Tree nodes are roughly twice the size of plain nodes, which is why HashMap only uses them when a bucket is pathological. When a tree bin shrinks to **6 or fewer nodes** during a resize split, it converts back to a plain list (`UNTREEIFY_THRESHOLD`). The gap between 8 and 6 prevents a bucket from flipping between list and tree on every insert and delete near the boundary. (Removal can also untreeify a bin when its tree becomes very small.)

```java title="Collisions.java"
import java.util.*;

public class Collisions {
    // Every instance hashes to the same bucket: legal, but slow
    record BadKey(int id) implements Comparable<BadKey> {
        @Override public int hashCode() { return 42; }
        @Override public int compareTo(BadKey o) { return Integer.compare(id, o.id); }
    }

    public static void main(String[] args) {
        Map<BadKey, Integer> map = new HashMap<>();
        for (int i = 0; i < 1000; i++) map.put(new BadKey(i), i * i);
        System.out.println(map.size());
        System.out.println(map.get(new BadKey(31)));
        System.out.println(map.containsKey(new BadKey(1000)));
        System.out.println("Aa".hashCode() == "BB".hashCode());
    }
}
```

```output
1000
961
false
true
```

The constant `hashCode` is legal — the contract only requires equal objects to have equal hashes — so the map stays **correct**: 1,000 distinct keys, right answers. It just puts every entry in one bucket. Because `BadKey` is `Comparable`, that bucket becomes a balanced tree once the table has grown to 64 buckets, and each lookup costs about log₂ 1000 ≈ 10 comparisons rather than up to 1,000. Remove `implements Comparable` and the program still prints the same output, but lookups can degrade towards a full scan of the tree. The lesson is that treeification is a safety net, not a substitute for a good `hashCode`: write hash functions with `Objects.hash(...)` or let a `record` generate one.

> [!NOTE] Collision handling elsewhere
> Separate chaining is not the only strategy. **Open addressing** (linear or quadratic probing) stores entries directly in the array and probes the next slot on a collision; Java's `IdentityHashMap` and Python's `dict` use it. It is more cache-friendly but needs a lower load factor and makes deletion trickier. See [[a2-hashing]] for the general theory.

## Resize & Transfer {#c1-hashmap-resize}

**Resizing** is how a HashMap keeps its buckets short as it grows: when the number of entries exceeds `capacity × loadFactor`, it allocates a table twice as large and moves every entry into it. Without resizing, a map created with 16 buckets and filled with a million entries would average over 60,000 entries per bucket, and every lookup would be a long walk.

### When it happens

The **load factor** (default 0.75) is the maximum ratio of entries to buckets. The **threshold** is `capacity × loadFactor`. A `put` that adds a new key and makes `size` greater than `threshold` triggers `resize()`.

| Capacity | Threshold (×0.75) | Resize on inserting entry number |
|---|---|---|
| 16 | 12 | 13 |
| 32 | 24 | 25 |
| 64 | 48 | 49 |
| 128 | 96 | 97 |

0.75 is a trade-off. A lower load factor means emptier buckets and faster lookups but more memory and more frequent resizes; a higher one saves memory at the cost of longer chains. You can pass a different load factor to the constructor, but the default is right for almost every program.

### How entries move

A naive resize would recompute `hash & (newCap - 1)` for every node. HashMap uses a neater fact. Doubling capacity from `n` to `2n` adds exactly one bit to the mask. With `n = 16`, the old mask is `0b01111` and the new one is `0b11111`. So a node's new index depends only on one bit of its (cached) hash, the bit worth `n`:

- If `hash & n == 0`, the node stays at the **same index** (the "lo" list).
- Otherwise it moves to **index + n** (the "hi" list).

```java title="ResizeSplit.java"
public class ResizeSplit {
    public static void main(String[] args) {
        int oldCap = 16;
        int[] hashes = {5, 21, 37, 53, 69};   // all land in bucket 5 of 16
        for (int h : hashes) {
            int oldIdx = h & (oldCap - 1);
            int newIdx = h & (2 * oldCap - 1);
            String where = (h & oldCap) == 0 ? "lo (stays)" : "hi (+16)";
            System.out.printf("hash=%2d old=%d new=%2d %s%n", h, oldIdx, newIdx, where);
        }
        // Capacity needed so n entries never trigger a resize
        int n = 1000;
        int cap = (int) Math.ceil(n / 0.75);
        System.out.println("initial capacity for " + n + " entries: " + cap);
    }
}
```

```output
hash= 5 old=5 new= 5 lo (stays)
hash=21 old=5 new=21 hi (+16)
hash=37 old=5 new= 5 lo (stays)
hash=53 old=5 new=21 hi (+16)
hash=69 old=5 new= 5 lo (stays)
initial capacity for 1000 entries: 1334
```

Five nodes shared bucket 5. After the resize, the three whose hash has the 16-bit clear stay in bucket 5 and the two with it set move to bucket 21. Since Java 8, `resize` walks each old chain once, builds the lo and hi lists **preserving the relative order** of nodes, and drops each list into place. No `hashCode` is called again, because nodes cache their hash. Tree bins are split the same way, and a half with 6 or fewer nodes becomes a plain list again.

Preserving order matters historically. Java 7's transfer reversed each chain while moving it. If two threads resized the same unsynchronized HashMap at once, the reversal could create a cycle in a chain, and later `get` calls would loop forever at 100% CPU. Java 8's order-preserving split removed that particular failure, but concurrent unsynchronized use still loses updates and can corrupt the map. HashMap is simply not thread-safe; see [[c1-concurrenthashmap]].

### Cost and pre-sizing

A resize visits every entry, so it costs O(n). It happens only when the size doubles, though, so across `n` inserts the total resize work is at most `n + n/2 + n/4 + … < 2n`: **amortised O(1)** per insert. The amortised bound hides a latency spike — the single `put` that triggers resizing a million-entry map takes noticeably longer than the others — and each resize allocates a new array and leaves the old one for the garbage collector.

If you know roughly how many entries you will store, size the map so it never resizes. The constructor argument is a *capacity*, not an entry count, so divide by the load factor: `new HashMap<>(1334)` for 1,000 entries (HashMap rounds the capacity up to the next power of two, 2048 here). Java 19 added `HashMap.newHashMap(int numMappings)`, which does that arithmetic for you; prefer it on Java 19+. A common mistake is `new HashMap<>(1000)` for 1,000 entries: it rounds up to 1024 buckets with a threshold of 768, so it still resizes once.

HashMap never shrinks its table when entries are removed. A map that once held a million entries keeps its large array until it is discarded; if that matters, copy the survivors into a new map.

## Iteration order

HashMap iterates bucket by bucket, from index 0 upwards, and along each chain. The order therefore depends on hash codes and capacity, and it can change completely after a resize. The `Map` contract makes no promise about it, so code must not depend on it — not even in tests, where an order that happens to look stable can change with a JDK upgrade or a different initial capacity. Use `LinkedHashMap` for insertion (or access) order and `TreeMap` for sorted order ([[c1-treemap]]).

Iterators are **fail-fast**: if the map is structurally modified (an entry added or removed) other than through the iterator's own `remove`, the next iterator call throws `ConcurrentModificationException`. This is a best-effort bug detector, not a concurrency mechanism; see [[c1-fail-fast]].

## In real systems

- **Grouping and counting.** `map.merge(word, 1, Integer::sum)` and `computeIfAbsent(key, k -> new ArrayList<>()).add(item)` are the idiomatic forms; both do one hash lookup instead of a `get` followed by a `put`. Note that HashMap's `compute*` methods are *not* atomic across threads; they are only conveniences.
- **Request-scoped caches.** Spring and Hibernate use HashMaps for per-request or per-session lookups where only one thread touches the map.
- **Enum keys.** `EnumMap` is an array indexed by `ordinal()`: faster and smaller than a HashMap for enum keys.
- **Bounded caches.** A `LinkedHashMap` with `accessOrder = true` and `removeEldestEntry` gives a simple LRU cache ([[a4-lru-style]]); production services usually use a library such as Caffeine for eviction policies and statistics.
- **Profiling.** When a HashMap shows up hot in a profiler, check key `hashCode` quality (many collisions), repeated resizing (missing pre-size) and boxing of primitive keys.

## Trade-offs and alternatives

| Need | Use | Why |
|---|---|---|
| Fast lookup, no order, one thread | `HashMap` | Average O(1) |
| Insertion or access order | `LinkedHashMap` | Extra doubly linked list through entries |
| Sorted keys, range queries | `TreeMap` | O(log n), navigation methods |
| Shared between threads | `ConcurrentHashMap` | Per-bin locking, lock-free reads |
| Enum keys | `EnumMap` | Array indexed by ordinal |
| Fixed small map | `Map.of(...)` | Immutable, compact; rejects `null` |

HashMap's costs are memory (each entry is a separate `Node` object of roughly 32 bytes on a 64-bit JVM with compressed references, plus the boxed key and value), unpredictable iteration order, occasional resize spikes and no thread safety.

## Common mistakes

- **Mutating a key after insertion.** The entry becomes unreachable. Use immutable keys.
- **Overriding `equals` without `hashCode`.** Equal objects get different identity hashes and land in different buckets, so lookups miss and duplicates appear. Override both, or use a `record`.
- **`new HashMap<>(expectedEntries)`.** The argument is capacity; the map still resizes. Use `HashMap.newHashMap(n)` (Java 19+) or `n / 0.75 + 1`.
- **Treating `get(k) == null` as "absent".** The key may be mapped to `null`. Use `containsKey` or `getOrDefault`.
- **Sharing a HashMap between threads.** Updates are lost and the structure can be corrupted. Use `ConcurrentHashMap`, or confine the map to one thread.
- **Relying on iteration order.** It changes with capacity and JDK version.

## Interview perspective

"How does HashMap work internally?" is one of the most common Java interview questions. A strong answer walks the path: `hashCode` → spread (`h ^ h >>> 16`) → `hash & (n - 1)` → bucket → compare cached hash, then `equals` → chain or tree. Mention defaults (16, 0.75, threshold 12), Java 8 treeification at 8 with the capacity-64 condition, and the lo/hi split on resize.

Common follow-ups:

- *Why is capacity a power of two?* So the index can be computed with a bitwise AND, and so a resize splits each bucket into exactly two predictable places.
- *What if two keys have the same hashCode?* They share a bucket; `equals` distinguishes them. Correctness is unaffected, only speed.
- *Why must keys be immutable?* The bucket is chosen from the hash at insertion time.
- *What is the worst-case lookup?* O(log n) since Java 8 for `Comparable` colliding keys, O(n) before Java 8 (and still close to that for non-comparable colliding keys).
- *Is HashMap thread-safe? What happened in Java 7?* No; concurrent resizes could create chain cycles and infinite loops.

## Practice

1. Predict the bucket index of the keys `"a"`, `"b"` and `"c"` in a 16-slot table, then verify with `BucketIndex`.
2. Modify `LostKey` so `Point` is a `record`. Why can the bug no longer happen?
3. Write a class whose `equals` compares a field but which does not override `hashCode`. Put two equal instances in a HashMap and print `size()`.
4. How many resizes happen when inserting 100 entries into `new HashMap<>()`? (Answer: four — on the 13th, 25th, 49th and 97th insert — ending at capacity 256.)

```quiz
Q: Why does HashMap compute `h ^ (h >>> 16)` before choosing a bucket?
- [ ] To make negative hash codes positive
- [x] So the high bits of the hash code affect the index, which is taken from the low bits only
- [ ] To guarantee that no two keys collide
- [ ] Because `hashCode` may change between calls
> The index is `hash & (n - 1)`, which keeps only the low bits. Folding the top half down
> stops keys that differ only in high bits from piling into one bucket. It cannot prevent
> collisions (equal hash codes still collide), and the mask already handles negative values.
```

```quiz
Q: A HashMap with capacity 32 has a bucket containing 9 colliding keys. What happens on the next insert into that bucket?
- [ ] The bucket becomes a red-black tree
- [x] The map resizes instead, because capacity is below 64
- [ ] The new key is rejected
- [ ] The map switches to open addressing
> Treeification requires capacity of at least `MIN_TREEIFY_CAPACITY` (64). In a small table a
> long chain usually means crowding, so HashMap doubles the table, which may spread the keys.
```

```quiz
Q: During a resize from 16 to 32 buckets, a node in bucket 5 has hash 53. Where does it go?
- [ ] Bucket 5
- [x] Bucket 21
- [ ] Bucket 53
- [ ] A random bucket chosen by rehashing
> `53 & 16` is non-zero, so the node goes to the "hi" list at index 5 + 16 = 21. The cached
> hash is reused; `hashCode` is not called again.
```

## Quick revision {#quick-revision}

- Bucket array `Node[] table`, capacity a power of two (default 16), created on first `put`.
- Index: `hash = h ^ (h >>> 16)`, then `hash & (n - 1)`.
- Lookup: compare cached hash, then `==`/`equals`. Equal keys must have equal hash codes; keys must not mutate.
- One `null` key (bucket 0); `null` values allowed.
- Collisions: separate chaining; Java 8 appends at tail.
- Treeify at chain length 8 if capacity ≥ 64, else resize; untreeify at 6. Tree bins give O(log n) for `Comparable` keys.
- Resize when `size > capacity × 0.75`; doubles; each node stays at `i` or moves to `i + oldCap` depending on `hash & oldCap`. Amortised O(1).
- Pre-size: `HashMap.newHashMap(n)` (Java 19+) or capacity `n / 0.75`.
- Not thread-safe; iterators fail-fast; order undefined.

## Key takeaways {#key-takeaways}

- HashMap is an array of buckets; a key's hash picks the bucket and `equals` picks the entry.
- Correctness depends on the `equals`/`hashCode` contract and on keys never changing while stored.
- Collisions are normal and handled by chaining; Java 8 tree bins cap the damage of pathological hashes at O(log n).
- Resizing doubles the table at 75% load and splits each bucket into two predictable places, keeping inserts amortised O(1).
- Pre-size maps whose size you know, and never share a plain HashMap between threads.
