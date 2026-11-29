---
summary: Java's three main Set implementations all guarantee uniqueness but differ in how they decide equality and in what order they iterate. You will learn how HashSet is built on HashMap, how TreeSet uses a comparator and a red-black tree, how LinkedHashSet remembers insertion order, and how to choose between them.
difficulty: intermediate
minutes: 40
objectives:
  - Explain how HashSet stores elements as HashMap keys and how `add` detects duplicates
  - Debug uniqueness failures caused by missing `hashCode` or mutable elements
  - Use TreeSet's navigation methods (`ceiling`, `floor`, `headSet`, `tailSet`) and explain why its equality comes from the comparator
  - Compare HashSet, LinkedHashSet, TreeSet and EnumSet on ordering, cost and null handling
---

## Introduction

Many problems need a collection that holds each value at most once and answers "have I seen this?" quickly: the set of visited nodes in a graph search, the unique IP addresses in a log, the permissions granted to a user, the email addresses already invited. A `List` can do this, but `contains` on a list scans every element — O(n) per check, O(n²) to deduplicate n items.

A **set** is a collection with no duplicates. Java's `Set` interface has several implementations, and the differences between them are not cosmetic. They decide what "duplicate" means, how fast membership checks are, and in what order you see elements when you iterate:

- `HashSet` — no defined order, average O(1) operations, duplicates decided by `hashCode` and `equals`.
- `LinkedHashSet` — the same, plus iteration in insertion order.
- `TreeSet` — sorted order, O(log n) operations, duplicates decided by `compareTo` or a `Comparator`.

This lesson explains how each works internally, because the internals explain every rule you need to follow.

## Before you start

- [[c1-hashmap-internals]] — HashSet is a thin wrapper over HashMap; buckets, hashing and resizing carry over unchanged.
- [[c1-hashcode]] and [[c1-equals]] — the contract that decides equality in hash-based sets.
- [[c1-comparable-comparator]] — the ordering that TreeSet relies on.
- [[a1-hashset]] — set operations from the problem-solving side.

## HashSet: a HashMap with no values

`HashSet` does not implement its own hash table. Its only significant field is a `HashMap`:

```java
// from OpenJDK's HashSet (simplified)
private transient HashMap<E, Object> map;
private static final Object PRESENT = new Object();

public boolean add(E e)          { return map.put(e, PRESENT) == null; }
public boolean contains(Object o){ return map.containsKey(o); }
public boolean remove(Object o)  { return map.remove(o) == PRESENT; }
```

Each element is stored as a **key** of the internal map, and every key maps to the same shared dummy object, `PRESENT`. The trick in `add` is the return value of `HashMap.put`: it returns the previous value for the key, or `null` if the key was new. So `add` returns `true` when the element was not there before and `false` for a duplicate. Using a real object rather than `null` as the dummy value is what makes `remove` able to report success: `map.remove` returns `PRESENT` only if the key existed.

Everything you know about HashMap therefore applies: default capacity 16, load factor 0.75, resizing by doubling, tree bins for heavily colliding buckets, one `null` element allowed, no defined iteration order, fail-fast iterators (the set's iterator is the map's key-set iterator), and no thread safety. `add`, `remove` and `contains` are average O(1).

### How uniqueness is decided

When you call `add(e)`, the map computes `e.hashCode()`, picks a bucket, and compares `e` with each key there — first by cached hash, then by `equals`. A **duplicate** is an element that is `equals` to one already in the bucket. Both methods take part: `hashCode` decides where to look, `equals` decides whether it matches. A common misconception is that HashSet uses only `equals`; if it did, it would have to compare against every element, which is exactly the O(n) scan it exists to avoid.

```java title="SetBasics.java"
import java.util.*;

public class SetBasics {
    static final class Tag {                 // equals without hashCode: broken
        final String name;
        Tag(String name) { this.name = name; }
        @Override public boolean equals(Object o) {
            return o instanceof Tag t && t.name.equals(name);
        }
    }
    record GoodTag(String name) {}

    public static void main(String[] args) {
        Set<String> words = new HashSet<>();
        System.out.println(words.add("java"));
        System.out.println(words.add("java"));   // duplicate rejected
        System.out.println(words.add(null));
        System.out.println(words.size() + " " + words.contains(null));

        Set<Tag> bad = new HashSet<>(List.of(new Tag("x"), new Tag("x")));
        Set<GoodTag> good = new HashSet<>(List.of(new GoodTag("x"), new GoodTag("x")));
        System.out.println(bad.size() + " " + good.size());
    }
}
```

```output
true
false
true
2 true
2 1
```

The second `add("java")` returns `false` and changes nothing. `null` is accepted once. The interesting line is the last. `Tag` overrides `equals` but not `hashCode`, so each instance keeps `Object`'s identity-based hash. The two "equal" tags almost certainly land in different buckets, `equals` is never even called between them, and the set keeps both. (In the rare case where two identity hashes happen to share a bucket, the set would see them as duplicates — the behaviour is not even consistent.) `GoodTag` is a `record`, whose generated `equals` and `hashCode` agree, so the set correctly keeps one.

If you write a class without overriding either method, uniqueness is by identity: two distinct objects with identical fields are both kept. That is sometimes what you want, but usually it is a bug.

### Mutable elements

Because an element is a HashMap key, mutating a field that `hashCode` depends on after adding it leaves the element in the wrong bucket. `contains` then returns `false` for the very object that is in the set, `remove` cannot find it, and adding an equal object creates a second "distinct" element. The fix is the same as for map keys: put only immutable values in hash sets, or remove the element, change it, and add it back.

### Sizing and EnumSet

To avoid resizes when you know the element count, Java 19+ offers `HashSet.newHashSet(n)`; on older versions pass a capacity of about `n / 0.75 + 1`. For `enum` elements, use `EnumSet` instead: it is a bit vector indexed by each constant's ordinal (a single `long` for enums with up to 64 constants), so `contains` is one bit test, memory is tiny, and iteration follows declaration order.

## TreeSet {#c1-treeset}

A **TreeSet** is a set that keeps its elements in sorted order. Iterating it yields elements from smallest to largest, and it can answer ordering questions a hash set cannot: what is the smallest element, what is the first element greater than or equal to 50, which elements fall between `"c"` and `"m"`. It pays for that with O(log n) operations instead of HashSet's average O(1).

### How it is built

`TreeSet` wraps a `TreeMap` in exactly the way HashSet wraps a HashMap: elements are keys, and the value is a shared dummy `PRESENT`. A TreeMap is a **red-black tree**, a binary search tree that keeps itself balanced so its height stays O(log n); see [[c1-treemap]] for how the tree works. Every `add`, `remove` and `contains` walks one root-to-leaf path, comparing the element with each node to decide whether to go left or right.

The comparison comes from one of two places:

- **Natural ordering**: the elements implement `Comparable` (`String`, `Integer`, `LocalDate`, records you make comparable) and the tree calls `a.compareTo(b)`.
- **A `Comparator`** passed to the constructor: `new TreeSet<>(Comparator.comparing(User::age))`.

If neither applies, the very first `add` throws `ClassCastException` (since Java 7, TreeMap compares even the first key with itself as a type check), because the element cannot be cast to `Comparable`. Natural ordering rejects `null` with a `NullPointerException`, since `compareTo` cannot be called on `null`; a comparator such as `Comparator.nullsFirst(...)` can permit it.

### Equality comes from the comparator

This is the rule that surprises people. TreeSet never calls `equals` or `hashCode`. Two elements are **duplicates when `compare(a, b) == 0`**. If your comparator considers two objects equal, the set keeps only the first.

That is useful when intended. A case-insensitive TreeSet treats `"Java"` and `"JAVA"` as the same word. It is a bug when unintended: a TreeSet of employees ordered only by salary silently drops every employee whose salary matches one already present. The `Set` interface is defined in terms of `equals`, so a TreeSet whose ordering is **inconsistent with equals** still works, but it breaks the general contract — for example, `treeSet.equals(hashSet)` can be `true` in one direction and `false` in the other. The fix is to make the comparator total over the fields that define identity, adding tie-breakers: `Comparator.comparing(Employee::salary).thenComparing(Employee::id)`. See [[c1-comparable-equals]].

Elements must also not change in any way that affects their ordering while they are in the set; the tree would no longer be a valid search tree, and lookups would take the wrong branch.

### Navigation

TreeSet implements `NavigableSet`, which adds the methods that justify choosing it:

```java title="Orders.java"
import java.util.*;

public class Orders {
    public static void main(String[] args) {
        List<String> input = List.of("pear", "apple", "fig", "apple", "kiwi", "banana");
        System.out.println(new LinkedHashSet<>(input));
        TreeSet<String> sorted = new TreeSet<>(input);
        System.out.println(sorted);
        System.out.println(sorted.first() + " " + sorted.last());
        System.out.println(sorted.ceiling("c") + " " + sorted.floor("c"));
        System.out.println(sorted.headSet("fig") + " " + sorted.tailSet("fig"));
        System.out.println(sorted.descendingSet());

        TreeSet<String> ci = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        ci.addAll(List.of("Java", "java", "JAVA", "Kotlin"));
        System.out.println(ci + " " + ci.contains("jAvA"));
        System.out.println(new HashSet<>(List.of("Java", "java")).size());

        LinkedHashSet<String> lhs = new LinkedHashSet<>(List.of("b", "a", "c"));
        lhs.add("b");                         // re-adding keeps original position
        System.out.println(lhs);
        lhs.remove("b"); lhs.add("b");        // remove + add moves it to the end
        System.out.println(lhs);
    }
}
```

```output
[pear, apple, fig, kiwi, banana]
[apple, banana, fig, kiwi, pear]
apple pear
fig banana
[apple, banana] [fig, kiwi, pear]
[pear, kiwi, fig, banana, apple]
[Java, Kotlin] true
2
[b, a, c]
[a, c, b]
```

Reading the TreeSet lines: the duplicate `"apple"` is dropped and the rest are sorted. `ceiling("c")` is the smallest element `>= "c"` (`"fig"`), and `floor("c")` the largest `<= "c"` (`"banana"`); `higher` and `lower` are the strict versions, and all four return `null` when no such element exists. `headSet("fig")` contains elements strictly less than `"fig"` and `tailSet("fig")` those greater than or equal — the usual half-open convention, with overloads taking `boolean inclusive` flags. `pollFirst()` and `pollLast()` remove and return the ends.

`headSet`, `tailSet`, `subSet` and `descendingSet` return **views**, not copies. Changes to the original show through the view and vice versa, and adding an element outside a view's range through the view throws `IllegalArgumentException`.

The case-insensitive set keeps only `"Java"` (the first of the three spellings) and finds `"jAvA"`, while a HashSet sees `"Java"` and `"java"` as two elements, because `String.equals` is case-sensitive.

### When to use it

Choose TreeSet when you need sorted iteration, the minimum or maximum, or nearest-neighbour and range queries on a changing set: leaderboards, time-ordered events, finding the next free slot, interval problems in [[a1-treeset]]. Do not choose it just to get deterministic output once at the end; collecting into a HashSet and sorting a list once is usually faster. For a concurrent sorted set, use `ConcurrentSkipListSet` ([[c3-concurrent-skip-list]]).

## LinkedHashSet {#c1-linkedhashset}

A **LinkedHashSet** is a HashSet that remembers the order in which elements were first inserted. It has the same average O(1) `add`, `remove` and `contains` as HashSet, but iterating it returns elements in insertion order rather than in an order determined by hash codes.

### How it is built

`LinkedHashSet` extends `HashSet`, and its constructors call a package-private HashSet constructor that creates a `LinkedHashMap` instead of a plain `HashMap` as the backing map. A `LinkedHashMap` entry is a HashMap node with two extra references, `before` and `after`, which thread every entry into a **doubly linked list** in insertion order, alongside the normal bucket chains. Lookups still use the buckets; iteration follows the linked list from head to tail.

That design has three consequences:

- **Insertion order, defined precisely.** Order is the order in which elements were *first* added. Re-adding an element that is already present is a no-op and does not move it. Removing an element and adding it again puts it at the end. The last two lines of `Orders` show both.
- **Iteration cost proportional to size.** HashSet iteration visits every bucket, including empty ones, so it costs O(capacity + size); a HashSet that once held a million elements and now holds ten still walks a million-slot table. LinkedHashSet iteration follows the list, so it costs O(size).
- **More memory.** Two extra references per element, plus head and tail pointers.

The order is stable and does not change on resize, which makes LinkedHashSet the standard way to **deduplicate while preserving order**: `new LinkedHashSet<>(list)` removes duplicates and keeps the first occurrence of each value where it was, as the first line of `Orders` shows. It also gives deterministic output in logs, API responses and tests without the O(log n) cost of sorting.

Unlike `LinkedHashMap`, LinkedHashSet has no access-order mode, so it cannot be used directly as an LRU structure. Java 21 added the `SequencedSet` interface, which LinkedHashSet implements: `getFirst()`, `getLast()`, `removeFirst()`, `addFirst(e)`, `addLast(e)` and `reversed()`. On Java 21, `addFirst` and `addLast` *do* move an existing element to the requested end.

## Comparing the implementations

| | HashSet | LinkedHashSet | TreeSet | EnumSet |
|---|---|---|---|---|
| Backing structure | HashMap | LinkedHashMap | TreeMap (red-black tree) | Bit vector |
| Iteration order | Undefined | Insertion | Sorted | Declaration order |
| add / remove / contains | O(1) average | O(1) average | O(log n) | O(1) |
| Duplicate test | `hashCode` + `equals` | `hashCode` + `equals` | `compare(...) == 0` | Ordinal |
| `null` allowed | Once | Once | No (natural order) | No |
| Navigation (`ceiling`, ranges) | No | No | Yes | Partial (`range`) |

None of these is thread-safe. For concurrent use, `ConcurrentHashMap.newKeySet()` gives a concurrent hash set and `ConcurrentSkipListSet` a concurrent sorted set; `Collections.synchronizedSet` wraps any set with a single lock. Immutable sets from `Set.of(...)` reject `null` and duplicates in their arguments, and their iteration order is deliberately unspecified (it varies between JVM runs).

## In real systems

- **Visited sets** in breadth-first and depth-first search are HashSets of node ids.
- **Permission and role checks** use `Set<String>` or `EnumSet<Permission>` for constant-time membership.
- **Order-preserving deduplication** of user input, tags or query parameters uses LinkedHashSet.
- **Scheduling and ranking** use TreeSet (or TreeMap) to find the next deadline or the top score.
- **Bulk operations**: `retainAll` is intersection, `addAll` union, `removeAll` difference. With HashSets, each costs time proportional to the argument's size; `removeAll` can be surprisingly slow when the argument is a large `List`, because it may call `list.contains` per element.

## Common mistakes

- **Overriding `equals` without `hashCode`.** Duplicates survive. Override both or use a record.
- **Mutating an element after adding it.** It becomes unreachable in a HashSet and misplaced in a TreeSet.
- **A TreeSet comparator that ignores identity fields.** Distinct elements vanish. Add tie-breakers with `thenComparing`.
- **Expecting HashSet output in a particular order.** Use LinkedHashSet or TreeSet, or sort for display.
- **Putting incomparable elements in a TreeSet.** `ClassCastException`. Supply a comparator.
- **Using `List.contains` in a loop for deduplication.** O(n²); a HashSet makes it O(n).

## Interview perspective

"How is HashSet implemented?" expects: it is backed by a HashMap whose keys are the elements and whose values are one shared `PRESENT` object; `add` returns `map.put(e, PRESENT) == null`. Follow-ups usually probe the contract: *how does it ensure uniqueness?* (hash to a bucket, then `equals`), *can it hold `null`?* (yes, once), *what if an element's hashCode changes?* (it is lost). "HashSet vs TreeSet" expects O(1) average versus O(log n), hashing versus comparison, undefined versus sorted order, and the point that TreeSet's equality comes from the comparator. "EnumSet vs HashSet" expects the bit-vector answer. A good extra point is that LinkedHashSet iteration is O(size) while HashSet's is O(capacity + size).

## Practice

1. Deduplicate `["b", "a", "b", "c", "a"]` three ways and predict each output order.
2. Create `record Employee(String name, int salary)` and a TreeSet ordered by salary only. Add two employees with equal salaries and print the size. Fix the comparator.
3. Given a TreeSet of meeting start times, use `floor` and `ceiling` to find the meetings immediately before and after a new time.
4. Measure (roughly) iteration time of a HashSet after adding and then removing a million elements, compared with a fresh one. Explain the difference.

```quiz
Q: What does `HashSet.add(e)` return when `e` is already present, and why?
- [ ] `true`, because the value is replaced
- [x] `false`, because `map.put(e, PRESENT)` returns the previous value, which is not `null`
- [ ] It throws `IllegalStateException`
- [ ] `true` if `e` was mutated since it was added
> HashSet delegates to its HashMap. `put` returns the old value (`PRESENT`) for an existing key,
> so `add` reports `false`. The set is unchanged; duplicates are never an error.
```

```quiz
Q: A `TreeSet<String>` is built with `String.CASE_INSENSITIVE_ORDER`. You add "Go", then "GO". What is the size?
- [x] 1, because the comparator returns 0 for the two strings
- [ ] 2, because `"Go".equals("GO")` is false
- [ ] 2, because TreeSet uses hashCode
- [ ] It throws, because the comparator is inconsistent with equals
> TreeSet decides duplicates only with its comparator and never calls `equals`. An inconsistency
> with equals is allowed; it only means the set does not follow the general `Set` contract.
```

```quiz
Q: Which set makes iteration cost proportional to the number of elements rather than the table capacity?
- [ ] HashSet
- [x] LinkedHashSet
- [ ] Both, since they share HashMap's buckets
- [ ] Neither
> LinkedHashSet iterates its doubly linked list of entries. HashSet walks every bucket of the
> table, including empty ones, so a large, mostly empty table makes iteration slow.
```

## Quick revision {#quick-revision}

- HashSet = HashMap with elements as keys and a shared `PRESENT` value; `add` returns `put(...) == null`.
- Uniqueness in hash sets: `hashCode` picks the bucket, `equals` confirms. Override both; keep elements immutable.
- HashSet: one `null`, undefined order, O(1) average, fail-fast, not thread-safe. `HashSet.newHashSet(n)` on Java 19+.
- TreeSet = TreeMap (red-black tree); O(log n); sorted; duplicates when `compare == 0`; no `null` with natural order; `ClassCastException` if not comparable.
- TreeSet navigation: `first`, `last`, `floor`, `ceiling`, `lower`, `higher`, `pollFirst`, `headSet` (exclusive), `tailSet` (inclusive), `subSet`, `descendingSet` — views are live.
- LinkedHashSet = LinkedHashMap; insertion order of first add; re-add does not move; O(size) iteration; Java 21 `SequencedSet`.
- EnumSet for enums; `ConcurrentHashMap.newKeySet()` and `ConcurrentSkipListSet` for concurrency.

## Key takeaways {#key-takeaways}

- All three sets enforce uniqueness, but HashSet and LinkedHashSet use `hashCode`/`equals` while TreeSet uses the comparator.
- HashSet is a HashMap in disguise, so every HashMap rule — contract, immutability, sizing, thread safety — applies.
- TreeSet is the choice when you need order-based questions answered on a changing set, at O(log n) per operation.
- LinkedHashSet is the cheap way to get a predictable order and to deduplicate while keeping first occurrences.
- Picking the wrong set rarely fails loudly; it shows up as missing elements, surprising order or slow code.
