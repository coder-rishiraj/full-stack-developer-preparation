---
summary: The Java Collections Framework gives you three core shapes for in-memory data — List, Set and Map — with several implementations of each. You will learn what each interface promises, how to choose an implementation by its ordering and complexity, how iteration works and fails, and how to sort with Comparable and Comparator.
difficulty: beginner
minutes: 60
objectives:
  - Choose between List, Set and Map, and between their main implementations, from the problem's requirements
  - Explain the difference between the Collection interface and the Collections utility class
  - Use Iterator and ListIterator to traverse and safely modify a collection
  - Explain fail-fast and fail-safe iteration and avoid ConcurrentModificationException
  - Sort objects with Comparable and Comparator, and keep comparisons consistent with equals
---

## Introduction

Almost every program keeps groups of things in memory: the items in a shopping cart, the set of users online, a lookup from product code to price. Java arrays can hold groups, but they have a fixed size, no built-in search, and no notion of "no duplicates" or "look up by key". Writing a growable array, a hash table or a balanced tree yourself for every project would be slow and error-prone.

The **Java Collections Framework** (in `java.util`, since Java 1.2) solves this once. It defines a small set of **interfaces** that describe *what* a collection does, and several **implementations** that differ in *how* they do it, and therefore in speed and ordering. Three interfaces cover most needs:

- **`List`**: an ordered sequence that allows duplicates, accessed by position. "The songs in a playlist."
- **`Set`**: a group with **no duplicates**. "The tags on a post."
- **`Map`**: a lookup from unique **keys** to **values**. "Username to account."

Because your code depends on the interface (`List<Order>`), you can change the implementation (`ArrayList` to `LinkedList`) without touching the code that uses it. This lesson teaches how to pick the right interface and implementation, how traversal works (and how it breaks), and how sorting is defined. Later lessons go inside individual implementations, such as [[c1-arraylist]] and [[c1-hashmap-internals]].

## Before you start

- **Generics** — every collection is parameterised: `List<String>`, `Map<String, Integer>`. See [[c1-generics]].
- **`equals()` and `hashCode()`** — sets and maps use them to decide whether two elements are "the same". See [[c1-equals]].
- **Interfaces and polymorphism** — collections are programmed against interfaces. See [[c1-interfaces]].
- **Big-O notation** — implementations are compared by complexity. See [[a1-big-o]].

## The intuition

Think of three ways to organise a desk. A **list** is a stack of papers in a tray: order matters, the same form can appear twice, and you can say "give me the third one". A **set** is a ring of keys: each key is there or not, a second copy adds nothing, and you ask "is the garage key on the ring?". A **map** is a labelled filing cabinet: each drawer label is unique and you open a drawer by its label.

Implementations are different *furniture* for the same arrangement. A tray where papers are glued to numbered slots (an array) gives instant access to "the third one" but is slow to insert into the middle. A pile linked by paper clips (a linked list) is quick to splice but slow to count through. Choosing an implementation is choosing which operations should be fast.

## The hierarchy

```mermaid title="Core interfaces and common implementations"
classDiagram
    Iterable <|-- Collection
    Collection <|-- List
    Collection <|-- Set
    Collection <|-- Queue
    Set <|-- SortedSet
    Queue <|-- Deque
    List <|.. ArrayList
    List <|.. LinkedList
    Deque <|.. LinkedList
    Deque <|.. ArrayDeque
    Set <|.. HashSet
    HashSet <|-- LinkedHashSet
    SortedSet <|.. TreeSet
    Map <|.. HashMap
    HashMap <|-- LinkedHashMap
    Map <|.. TreeMap
```

`Iterable` is the root: anything that can produce an iterator, which is what lets it appear in an enhanced `for` loop. `Collection` adds `size`, `add`, `remove`, `contains` and friends. `List`, `Set` and `Queue` refine it. **`Map` is not a `Collection`**: a map holds pairs, not single elements, so methods like `add(E)` make no sense for it. You get collection views of a map with `keySet()`, `values()` and `entrySet()`. (`TreeSet` and `TreeMap` actually implement `NavigableSet`/`NavigableMap`, sub-interfaces of the sorted ones, omitted from the diagram for size.)

Java 21 added `SequencedCollection`, `SequencedSet` and `SequencedMap` interfaces for collections with a defined encounter order, giving `List`, `Deque`, `LinkedHashSet`, `TreeSet`, `LinkedHashMap` and `TreeMap` common methods such as `getFirst()`, `getLast()` and `reversed()`.

## List, Set and Map in practice

```java title="Main.java"
import java.util.*;

public class Main {
    public static void main(String[] args) {
        List<String> playlist = new ArrayList<>();
        playlist.add("Intro");
        playlist.add("Theme");
        playlist.add("Intro");               // duplicates allowed
        playlist.add(1, "Bridge");           // insert by position
        System.out.println(playlist + " size " + playlist.size());
        System.out.println(playlist.get(2) + ", first Intro at " + playlist.indexOf("Intro"));

        Set<String> tags = new HashSet<>();
        System.out.println(tags.add("java") + " " + tags.add("java")); // second add: no-op
        tags.add("jvm");
        System.out.println(tags.contains("jvm") + " size " + tags.size());

        Map<String, Integer> stock = new HashMap<>();
        stock.put("apple", 3);
        stock.put("pear", 0);
        Integer old = stock.put("apple", 5); // replaces, returns old value
        System.out.println("old apple " + old + ", now " + stock.get("apple"));
        System.out.println(stock.get("kiwi") + " " + stock.getOrDefault("kiwi", 0));
        stock.merge("pear", 2, Integer::sum);         // add 2 to existing value
        stock.computeIfAbsent("kiwi", k -> 10);       // insert only if missing
        System.out.println(new TreeMap<>(stock));     // sorted copy for stable printing
    }
}
```

```output
[Intro, Bridge, Theme, Intro] size 4
Theme, first Intro at 0
true false
true size 2
old apple 3, now 5
null 0
{apple=5, kiwi=10, pear=2}
```

Things to notice: `Set.add` returns `false` when the element was already present, which is a cheap way to detect duplicates. `Map.put` returns the previous value (or `null`). `Map.get` returns `null` for a missing key, which is ambiguous if `null` values are stored, so prefer `getOrDefault`, `containsKey`, or the Java 8 methods `merge`, `computeIfAbsent` and `putIfAbsent`. The last line copies into a `TreeMap` only to print in a predictable order, because a `HashMap`'s iteration order is unspecified.

### Choosing an implementation

| Need | Use | Key operations | Order |
|---|---|---|---|
| General list, index access | `ArrayList` | `get(i)` O(1); `add` at end amortised O(1); insert/remove in middle O(n) | Insertion |
| Queue/stack at both ends | `ArrayDeque` | add/remove at either end O(1) | Insertion |
| General set | `HashSet` | `add`/`contains`/`remove` O(1) average | Unspecified |
| Set that remembers insertion order | `LinkedHashSet` | O(1) average | Insertion |
| Sorted set, range queries | `TreeSet` | O(log n); `first`, `floor`, `ceiling`, `headSet` | Sorted |
| General map | `HashMap` | `get`/`put` O(1) average | Unspecified |
| Insertion- or access-ordered map, LRU cache | `LinkedHashMap` | O(1) average | Insertion or access |
| Sorted map, range queries | `TreeMap` | O(log n); `floorKey`, `subMap` | Sorted by key |
| Priority ordering | `PriorityQueue` | `offer`/`poll` O(log n), `peek` O(1) | Heap order |

Hash-based structures are O(1) **on average**, assuming a reasonable `hashCode`; with many collisions a `HashMap` bucket degrades, though since Java 8 large buckets become balanced trees, bounding the worst case at O(log n) for comparable keys. Tree structures are O(log n) always, because they are red-black trees. `LinkedList` is rarely the best choice despite its O(1) insertion at a known node: reaching that node is O(n), and its scattered nodes are slow for the CPU cache. Prefer `ArrayList` for lists and `ArrayDeque` for queues and stacks.

The sensible defaults are **`ArrayList`, `HashSet`, `HashMap`**. Move to another implementation when you need a specific order or operation.

### Immutable and unmodifiable collections

`List.of(...)`, `Set.of(...)` and `Map.of(...)` (Java 9) create **immutable** collections: any `add`, `remove` or `set` throws `UnsupportedOperationException`, and they reject `null` elements. `Set.of` and `Map.of` also throw on duplicate elements or keys. `Arrays.asList(array)` is different again: it is a **fixed-size** list backed by the array, so `set` works (and writes through to the array) but `add` and `remove` throw. `Collections.unmodifiableList(list)` returns a read-only **view** of a list that can still change underneath if someone modifies the original. `List.copyOf(list)` makes a true immutable copy. See [[c1-immutability]].

### Mutable keys

Hash-based sets and maps find an element by its `hashCode`. If you change a field that participates in `hashCode` after inserting the object, it sits in the bucket for its *old* hash, and `contains` looks in the bucket for the *new* one, so the element seems to vanish while still taking up space. Keys and set elements should be immutable, or at least never mutated while in the collection. Records ([[c1-records]]) make good keys.

## Collection vs Collections {#c1-collection-vs-collections}

The names differ by one letter, and they are completely different kinds of thing.

**`Collection`** (singular) is an **interface**, `java.util.Collection<E>`. It is the common supertype of `List`, `Set` and `Queue`, and declares the operations every group of elements supports: `add`, `addAll`, `remove`, `contains`, `size`, `isEmpty`, `iterator`, `stream`, `toArray`, `removeIf`, and others. You use it as a type when a method should accept any group of elements without caring whether it is a list or a set:

```java title="Fragment"
static double average(Collection<? extends Number> values) { ... } // accepts lists and sets
```

**`Collections`** (plural) is a **utility class**, `java.util.Collections`: a `final` class with a private constructor and only `static` methods that operate on or return collections. You never create one. The same naming pattern appears in `Arrays` (static helpers for arrays), `Objects`, and `Files`.

```java title="Main.java"
import java.util.*;

public class Main {
    public static void main(String[] args) {
        Collection<Integer> anyGroup = new ArrayList<>(List.of(5, 1, 4, 1));
        anyGroup.removeIf(n -> n == 1);         // a Collection interface method
        System.out.println(anyGroup);

        List<Integer> nums = new ArrayList<>(List.of(5, 3, 9, 1));
        Collections.sort(nums);                  // static utility methods
        System.out.println(nums + " max " + Collections.max(nums));
        System.out.println("index of 5: " + Collections.binarySearch(nums, 5));
        Collections.reverse(nums);
        System.out.println(nums + " freq of 9: " + Collections.frequency(nums, 9));

        List<Integer> readOnly = Collections.unmodifiableList(nums);
        nums.add(7);                             // the view reflects the change
        System.out.println(readOnly);
        try {
            readOnly.add(8);
        } catch (UnsupportedOperationException e) {
            System.out.println("read-only view");
        }
        System.out.println(Collections.emptyList() + " " + Collections.nCopies(3, "ab"));
    }
}
```

```output
[5, 4]
[1, 3, 5, 9] max 9
index of 5: 2
[9, 5, 3, 1] freq of 9: 1
[9, 5, 3, 1, 7]
read-only view
[] [ab, ab, ab]
```

The `Collections` class groups its methods into a few families:

| Family | Examples |
|---|---|
| Algorithms | `sort`, `binarySearch` (list must be sorted first), `reverse`, `shuffle`, `swap`, `rotate`, `max`, `min`, `frequency`, `disjoint` |
| Wrappers (views) | `unmodifiableList/Set/Map`, `synchronizedList/Map`, `checkedList` |
| Factories | `emptyList`, `singletonList`, `nCopies` |

The **synchronized wrappers** make each individual call thread-safe by locking, but iteration still requires holding the lock manually, and compound actions ("check then put") are not atomic. In concurrent code, prefer `ConcurrentHashMap` or `CopyOnWriteArrayList` ([[c1-concurrenthashmap]]).

Since Java 8, some `Collections` methods have instance-method equivalents: `list.sort(comparator)` instead of `Collections.sort(list, comparator)` (`Collections.sort` now simply calls `list.sort`), and `List.of` / `List.copyOf` for many uses of the unmodifiable wrappers.

> [!INTERVIEW] Collection vs Collections
> One is the root interface of the list, set and queue hierarchy; the other is a final class of static helper methods. A good answer gives one method from each, for example `Collection.contains` and `Collections.sort`, and mentions that `Map` is not a `Collection`.

## Iterator & ListIterator {#c1-iterator}

An **iterator** is an object that walks through a collection one element at a time, without the caller needing to know how the collection stores its elements. An `ArrayList` keeps an array, a `TreeSet` keeps a tree, and a `HashSet` keeps an array of buckets, but all three hand out an `Iterator<E>` with the same three methods:

- `boolean hasNext()` — is there another element?
- `E next()` — return it and advance (throws `NoSuchElementException` if there is none);
- `void remove()` — remove the element most recently returned by `next()` (optional; unmodifiable collections throw `UnsupportedOperationException`).

Any class implementing `Iterable<E>` provides `iterator()`, and the enhanced `for` loop is compiled into exactly this pattern:

```java title="What the compiler generates for: for (String s : list) { ... }"
for (Iterator<String> it = list.iterator(); it.hasNext(); ) {
    String s = it.next();
    ...
}
```

### Removing while iterating

The enhanced `for` loop hides the iterator, so you cannot call its `remove()`. Calling `list.remove(...)` inside the loop instead modifies the list behind the iterator's back, which causes `ConcurrentModificationException` (see the next section). The correct tools are `Iterator.remove()` or, more concisely, `Collection.removeIf` (Java 8).

```java title="Main.java"
import java.util.*;

public class Main {
    public static void main(String[] args) {
        List<Integer> nums = new ArrayList<>(List.of(1, 2, 3, 4, 5, 6));
        Iterator<Integer> it = nums.iterator();
        while (it.hasNext()) {
            int n = it.next();
            if (n % 2 == 0) it.remove();        // safe: the iterator does the removal
        }
        System.out.println(nums);

        List<Integer> more = new ArrayList<>(List.of(10, 15, 20, 25));
        more.removeIf(n -> n > 18);             // same idea, one line
        System.out.println(more);

        List<String> words = new ArrayList<>(List.of("a", "b", "c"));
        ListIterator<String> li = words.listIterator();
        while (li.hasNext()) {
            int i = li.nextIndex();
            String w = li.next();
            if (w.equals("b")) li.set("B");     // replace current element
            if (w.equals("a")) li.add("a2");    // insert after current; not revisited
            System.out.println(i + ":" + w);
        }
        System.out.println(words);
        while (li.hasPrevious()) System.out.print(li.previous() + " ");
        System.out.println();
    }
}
```

```output
[1, 3, 5]
[10, 15]
0:a
2:b
3:c
[a, a2, B, c]
c B a2 a
```

Notice the index jump from 0 to 2: `li.add("a2")` inserted at index 1 and placed the cursor after it, so the next `next()` returns `b`, now at index 2, and the inserted element is not visited.

### ListIterator

**`ListIterator<E>`**, obtained from `list.listIterator()` (or `listIterator(index)` to start in the middle), extends `Iterator` with list-specific powers:

| Method | Purpose |
|---|---|
| `hasPrevious()`, `previous()` | Walk backwards |
| `nextIndex()`, `previousIndex()` | Positions around the cursor |
| `set(e)` | Replace the element last returned by `next`/`previous` |
| `add(e)` | Insert at the cursor position |

A `ListIterator`'s **cursor** sits *between* elements, never on one. With `n` elements there are `n + 1` cursor positions. `next()` returns the element after the cursor and moves right; `previous()` returns the element before it and moves left. `remove()` and `set()` act on the last element returned, and each may be called only once per `next`/`previous`, and not after `add`, or they throw `IllegalStateException`.

`ListIterator` exists only for lists, because only lists have positions. `Set` and `Queue` offer plain iterators. `LinkedList` is the main beneficiary: inserting through a `ListIterator` positioned in the middle of a linked list is O(1), whereas `list.add(index, e)` would first walk to the index.

## Fail-Fast vs Fail-Safe {#c1-fail-fast}

What should happen when a collection changes while something is iterating over it? The iterator might skip elements, visit one twice, or read past the end of an array that just shrank. The Collections Framework offers two strategies.

A **fail-fast** iterator detects such a change and throws `ConcurrentModificationException` (CME) on its next operation, rather than continuing with unpredictable results. The iterators of `ArrayList`, `HashMap`, `HashSet`, `TreeMap`, `LinkedList` and the other non-concurrent `java.util` collections are fail-fast.

A **fail-safe** iterator does not throw; it works on data that cannot be corrupted by concurrent changes. The term is informal (the Javadoc says "weakly consistent" or "snapshot"), and covers two kinds:

- **Snapshot** iterators, as in `CopyOnWriteArrayList`: every write copies the whole underlying array, and an iterator keeps using the array that existed when it was created. It never sees later changes, and its own `remove` is unsupported.
- **Weakly consistent** iterators, as in `ConcurrentHashMap` and `ConcurrentLinkedQueue`: they never throw CME and never return an element twice, and they *may or may not* reflect changes made after they were created.

### How fail-fast works

Each fail-fast collection keeps an `int` field, `modCount`, incremented on every **structural modification** — one that changes the size, such as `add` or `remove`. (Replacing a value with `set` or `put` on an existing key is not structural.) An iterator copies `modCount` into `expectedModCount` when created. Each `next()` compares the two; if they differ, it throws. The iterator's own `remove()` updates both counts, which is why it is safe.

```java title="Main.java"
import java.util.*;
import java.util.concurrent.CopyOnWriteArrayList;

public class Main {
    public static void main(String[] args) {
        List<String> list = new ArrayList<>(List.of("a", "b", "c"));
        try {
            for (String s : list) {
                if (s.equals("a")) list.remove(s); // structural change behind the iterator
            }
        } catch (ConcurrentModificationException e) {
            System.out.println("CME, list is now " + list);
        }

        // Surprise: removing the second-to-last element does NOT throw
        List<String> quiet = new ArrayList<>(List.of("a", "b", "c"));
        for (String s : quiet) {
            if (s.equals("b")) quiet.remove(s);
        }
        System.out.println("no CME, but c was never visited: " + quiet);

        List<String> cow = new CopyOnWriteArrayList<>(List.of("a", "b", "c"));
        for (String s : cow) {
            if (s.equals("a")) cow.add("d");     // iterator keeps its snapshot
            System.out.print(s + " ");
        }
        System.out.println("-> " + cow);
    }
}
```

```output
CME, list is now [b, c]
no CME, but c was never visited: [a, c]
a b c -> [a, b, c, d]
```

The second case shows why fail-fast is described as **best-effort**. After removing `b`, the size is 2 and the iterator's cursor is 2, so `hasNext()` returns `false` and the loop ends before `next()` can perform the check. No exception, and `c` is silently skipped. The `ArrayList` Javadoc says it directly: fail-fast behaviour cannot be guaranteed and should be used only to detect bugs, never relied on for correctness.

Despite the name, **CME is not mainly a multi-threading exception**. The most common cause is a single thread modifying a collection inside its own `for` loop. With multiple threads, unsynchronised access to an `ArrayList` or `HashMap` is a data race, and CME is only one of several possible symptoms; the others include lost updates and corrupted internal state.

### Choosing

| | Fail-fast (`ArrayList`, `HashMap`) | Snapshot (`CopyOnWriteArrayList`) | Weakly consistent (`ConcurrentHashMap`) |
|---|---|---|---|
| Modification during iteration | Throws CME (best-effort) | Allowed, iterator does not see it | Allowed, may or may not be seen |
| Write cost | Normal | Copies whole array, O(n) | Normal, with fine-grained locking |
| Thread-safe | No | Yes | Yes |
| Good for | Single-threaded code | Read-mostly lists, listener registries | Shared maps under concurrent updates |

## Comparable & Comparator {#c1-comparable-comparator}

Sorting needs a rule for deciding which of two objects comes first. Java expresses that rule in one of two ways.

**`Comparable<T>`** gives a class its **natural ordering**. The class implements one method, `int compareTo(T other)`, returning a negative number if `this` comes before `other`, zero if they are equal in ordering, and positive if `this` comes after. `String` (alphabetical by UTF-16 code unit, so uppercase before lowercase), `Integer`, `LocalDate` and `BigDecimal` all implement it. `Collections.sort(list)`, `list.sort(null)`, `TreeSet` and `TreeMap` use it when no comparator is supplied; if the elements are not `Comparable`, they throw `ClassCastException`.

**`Comparator<T>`** is a separate object holding an ordering, with `int compare(T a, T b)` following the same sign convention. Use it to sort a class in a way other than its natural order, to sort a class you cannot modify, or to have several orderings for the same class. It is a functional interface, so lambdas and method references create comparators, and since Java 8 it has factory and combinator methods: `Comparator.comparing(keyExtractor)`, `thenComparing`, `reversed`, `comparingInt`, `naturalOrder`, `reverseOrder`, `nullsFirst` and `nullsLast`.

```java title="Main.java"
import java.util.*;

public class Main {
    record Employee(String name, String dept, int salary) implements Comparable<Employee> {
        @Override
        public int compareTo(Employee other) {
            return name.compareTo(other.name);          // natural order: by name
        }
    }

    public static void main(String[] args) {
        List<Employee> staff = new ArrayList<>(List.of(
                new Employee("Mira", "Eng", 120),
                new Employee("Ana", "Ops", 90),
                new Employee("Zed", "Eng", 150),
                new Employee("Bo", "Ops", 90)));

        Collections.sort(staff);                         // uses compareTo
        System.out.println(names(staff));

        staff.sort(Comparator.comparingInt(Employee::salary).reversed());
        System.out.println(names(staff));

        // dept ascending, then salary descending, then name
        staff.sort(Comparator.comparing(Employee::dept)
                .thenComparing(Employee::salary, Comparator.reverseOrder())
                .thenComparing(Employee::name));
        System.out.println(names(staff));

        TreeSet<Employee> bySalary = new TreeSet<>(Comparator.comparingInt(Employee::salary));
        bySalary.addAll(staff);
        System.out.println(names(new ArrayList<>(bySalary))); // one 90 was dropped
    }

    static List<String> names(List<Employee> list) {
        return list.stream().map(Employee::name).toList();
    }
}
```

```output
[Ana, Bo, Mira, Zed]
[Zed, Mira, Ana, Bo]
[Zed, Mira, Ana, Bo]
[Ana, Mira, Zed]
```

Walk through it. `Collections.sort(staff)` uses the record's `compareTo`, so names come out alphabetically. The salary sort puts Ana before Bo even though both earn 90: `List.sort` is a **stable** sort (a merge sort variant called TimSort), so elements that compare equal keep their previous relative order, and the previous order was alphabetical. The third sort chains three keys; `thenComparing` is consulted only when the earlier comparisons return zero.

The last line is a real bug pattern. A `TreeSet` decides that two elements are duplicates when the comparator returns **zero**, not when `equals` returns true. Ana and Bo both have salary 90, so the set kept only the first one added. This is why the `Comparable` documentation strongly recommends that the natural ordering be **consistent with equals**: `a.compareTo(b) == 0` exactly when `a.equals(b)`. `BigDecimal` is the famous exception: `new BigDecimal("2.0")` and `new BigDecimal("2.00")` are not `equals` but compare as zero, so a `HashSet` keeps both and a `TreeSet` keeps one. See [[c1-comparable-equals]].

### Writing comparisons correctly

A tempting shortcut is `return this.salary - other.salary;`. It fails on overflow: if one value is large and positive and the other large and negative, the subtraction wraps around and returns the wrong sign. Use `Integer.compare(a, b)` or `Comparator.comparingInt`, which never overflow.

A comparison must also be a valid ordering: **antisymmetric** (`sgn(compare(a, b)) == -sgn(compare(b, a))`), **transitive** (if a < b and b < c then a < c) and consistent across calls. A comparator that breaks these rules can make TimSort throw `IllegalArgumentException: Comparison method violates its general contract`, but only on some inputs, which makes the bug hard to reproduce.

| | `Comparable<T>` | `Comparator<T>` |
|---|---|---|
| Package | `java.lang` | `java.util` |
| Method | `compareTo(T other)` | `compare(T a, T b)` |
| Where defined | Inside the class being sorted | Separate object or lambda |
| How many orderings | One natural ordering | Any number |
| Used by | `Collections.sort(list)`, `TreeMap` with no comparator | `list.sort(c)`, `new TreeSet<>(c)`, `stream.sorted(c)` |

## How it works internally

Each implementation is a classic data structure. `ArrayList` wraps an `Object[]` that grows by about 50% when full, which is why appending is amortised O(1). `HashMap` keeps an array of buckets; a key's `hashCode()` is mixed and masked to pick a bucket, and `equals()` distinguishes keys within it; the table doubles when it is 75% full ([[c1-hashmap-resize]]). `HashSet` is a `HashMap` whose values are a shared dummy object. `TreeMap` is a red-black tree that keeps keys sorted using `compareTo` or the comparator, never `hashCode`. `LinkedHashMap` adds a doubly linked list through the entries to remember order, and with `accessOrder = true` plus an overridden `removeEldestEntry` it becomes an LRU (least recently used) cache.

Abstract skeleton classes (`AbstractList`, `AbstractSet`, `AbstractMap`) implement most methods in terms of a few primitives, so a custom collection needs only, say, `get` and `size`. Collections store references, so `List<Integer>` holds boxed `Integer` objects; for millions of numbers, `int[]` uses a fraction of the memory.

## In real systems

- **Request handling**: a service loads `List<OrderDto>` from a repository, groups it into `Map<CustomerId, List<OrderDto>>` with `Collectors.groupingBy` ([[c1-collectors]]), and deduplicates IDs with a `Set`.
- **Caches**: `LinkedHashMap` as a small LRU cache; `ConcurrentHashMap` for shared, thread-safe caches.
- **Sorting for output**: API results sorted with a `Comparator` chain built from query parameters (`sort=dept,-salary`).
- **Defensive returns**: getters return `List.copyOf(items)` or an unmodifiable view so callers cannot change internal state.
- **Leaderboards and schedules**: `TreeMap` for "next event after time t" (`ceilingKey`) and `PriorityQueue` for "earliest deadline first".

## Trade-offs and alternatives

Collections are flexible, generic and well tested, but they box primitives, and the non-concurrent ones are not thread-safe. For fixed-size primitive data, arrays are faster and smaller. For concurrent access, use `java.util.concurrent`. Libraries such as Guava add multimaps and bidirectional maps when the standard shapes do not fit, and primitive-collection libraries avoid boxing.

## Common mistakes

> [!MISTAKE] Removing inside an enhanced for loop
> `for (x : list) if (bad(x)) list.remove(x);` throws `ConcurrentModificationException` or, worse, silently skips elements. Use `list.removeIf(this::bad)` or an explicit `Iterator` with `it.remove()`.

- **Using a raw `List`.** Without type arguments, wrong types slip in and fail later with `ClassCastException`.
- **Mutable objects as keys or set elements.** Changing a field used by `hashCode` after insertion makes the element unreachable.
- **Missing `equals`/`hashCode`.** A `HashSet` of a class without them deduplicates by identity, so two equal-looking objects both stay.
- **Assuming `HashMap` or `HashSet` order.** It is unspecified and can change between JDK versions or after resizing. Use `LinkedHashMap` or `TreeMap` when order matters.
- **Calling `add` on `List.of(...)` or `Arrays.asList(...)`.** Both throw `UnsupportedOperationException`.
- **`list.remove(1)` on a `List<Integer>`.** This calls `remove(int index)`, not `remove(Object)`; use `list.remove(Integer.valueOf(1))` to remove the value 1.
- **Subtraction in `compareTo`.** Overflows; use `Integer.compare`.

## Interview perspective

**"List vs Set vs Map?"** Ordered with duplicates and index access; unique elements; unique keys to values. Name the default implementation of each and its complexity, and mention that `Map` does not extend `Collection`.

**"HashSet vs LinkedHashSet vs TreeSet?"** Unspecified order with O(1); insertion order with O(1) and a little more memory; sorted with O(log n) and navigation methods. `TreeSet` uses the comparator, not `equals`, for duplicates.

**"What is fail-fast?"** Explain `modCount`, the CME, the single-threaded cause, the best-effort caveat, and the concurrent alternatives.

**"Comparable vs Comparator?"** Natural ordering inside the class versus external orderings; give a `thenComparing` chain, and mention consistency with equals.

**"How do you remove elements while iterating?"** `Iterator.remove`, `removeIf`, or iterate over a copy.

## Practice

1. Count word frequencies in a sentence with a `HashMap<String, Integer>` and `merge`, then print the words sorted by count descending, ties alphabetical.
2. Remove all strings shorter than three characters from an `ArrayList` three ways: an explicit iterator, `removeIf`, and a stream that builds a new list. Then try it with an enhanced `for` loop and explain the result.
3. Use `ListIterator` to walk a list backwards and replace every negative number with zero in a single pass.
4. Build an LRU cache of capacity 3 with `LinkedHashMap` (access order and `removeEldestEntry`) and show which key is evicted.
5. Put `new BigDecimal("1.0")` and `new BigDecimal("1.00")` into a `HashSet` and a `TreeSet`, print both sizes, and explain the difference.

```quiz
Q: Which statement about `Collection` and `Collections` is correct?
- [ ] `Collections` is the parent interface of `List` and `Set`
- [x] `Collection` is an interface; `Collections` is a class of static utility methods
- [ ] Both are interfaces, and `Collections` extends `Collection`
- [ ] `Map` implements `Collection`, and `Collections` creates maps
> `Collection<E>` is the root interface for lists, sets and queues. `Collections` is a final
> class with only static methods such as `sort` and `unmodifiableList`. `Map` does not extend
> `Collection` at all, because it stores key-value pairs rather than single elements.
```

```quiz
Q: A `TreeSet<Employee>` uses a comparator that compares only salary. You add two different employees with the same salary. What is the size?
- [ ] 2, because `equals` says they are different
- [x] 1, because the comparator returned zero, so the second is treated as a duplicate
- [ ] It throws `ConcurrentModificationException`
- [ ] It throws `ClassCastException`
> Sorted sets and maps decide equality with the comparator (or `compareTo`), never with
> `equals` or `hashCode`. A comparator that returns zero for different objects makes them
> duplicates. Add a tie-breaker, such as `thenComparing(Employee::name)`.
```

```quiz
Q: Why does removing an element through `Iterator.remove()` not cause `ConcurrentModificationException`?
- [ ] Iterators lock the collection while iterating
- [ ] `Iterator.remove()` only marks the element, and it is deleted later
- [x] The iterator updates its expected modification count along with the collection's
- [ ] Fail-fast checks are disabled after the first call to `next()`
> Fail-fast iterators compare the collection's `modCount` with their own `expectedModCount`.
> Removing through the collection changes only the first, so the next check fails. The
> iterator's own `remove()` updates both, so they stay equal.
```

## Quick revision {#quick-revision}

- `List`: ordered, duplicates, index access. `Set`: no duplicates. `Map`: unique keys to values; `Map` is not a `Collection`.
- Defaults: `ArrayList`, `HashSet`, `HashMap`. Insertion order: `LinkedHashSet`/`LinkedHashMap`. Sorted: `TreeSet`/`TreeMap` (O(log n)). Queues/stacks: `ArrayDeque`.
- Hash structures are O(1) average and need correct, stable `equals`/`hashCode`; tree structures use `compareTo`/comparator.
- `List.of`/`Set.of`/`Map.of`: immutable, no nulls. `Arrays.asList`: fixed size. `Collections.unmodifiableX`: read-only view.
- `Collection` = root interface; `Collections` = static helpers (`sort`, `binarySearch`, `reverse`, `max`, unmodifiable/synchronized wrappers, `emptyList`).
- `Iterator`: `hasNext`, `next`, `remove`. Enhanced `for` compiles to an iterator. Remove with `it.remove()` or `removeIf`.
- `ListIterator`: bidirectional, `set`, `add`, indices; cursor sits between elements.
- Fail-fast (`java.util` collections): `modCount` check throws CME on structural change, best-effort only. Fail-safe: snapshot (`CopyOnWriteArrayList`) or weakly consistent (`ConcurrentHashMap`).
- `Comparable.compareTo` = natural order; `Comparator.compare` = external order; build with `comparing`, `thenComparing`, `reversed`. Never subtract to compare.
- `List.sort` is stable (TimSort). Sorted collections treat compare == 0 as duplicate: keep ordering consistent with equals.

## Key takeaways {#key-takeaways}

- Pick the interface from the shape of the data (sequence, unique group, lookup) and the implementation from the operations and order you need.
- Program against interfaces so implementations can change without touching callers.
- `Collection` is a type; `Collections` is a toolbox.
- Iterate with iterators or `removeIf` when modifying; fail-fast exceptions reveal bugs but are not a guarantee.
- Orderings come from `Comparable` or `Comparator`, and sorted collections trust them completely, including for deciding duplicates.
- Continue with [[c1-arraylist]] to see how the most common list works inside.
