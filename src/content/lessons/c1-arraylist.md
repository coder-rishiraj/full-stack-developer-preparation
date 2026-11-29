---
summary: ArrayList is Java's default List — a growable array that gives constant-time indexed access and cheap appends. You will learn how it stores and grows its data, why it usually beats LinkedList, why Vector is a legacy class, and how to sort lists correctly with Comparator.
difficulty: intermediate
minutes: 55
objectives:
  - Explain how ArrayList stores elements in a backing array and grows it by about 1.5x
  - Derive the cost of get, add, insert and remove, including why append is amortized O(1)
  - Compare ArrayList with LinkedList and choose between them for a given workload
  - Explain why Vector is legacy and pick a modern thread-safe alternative
  - Sort lists with natural ordering and chained Comparators, and predict the result of a stable sort
  - Debug ConcurrentModificationException, the remove(int) versus remove(Object) trap and subList pitfalls
---

## Introduction

A Java array has a fixed length. `new String[3]` gives you exactly three slots, forever. Real programs rarely know their sizes in advance: a web request returns some number of rows, a user adds items to a cart one at a time, a parser collects tokens until the input ends. You need a sequence that **grows as you add to it** but still lets you jump straight to element number 500.

`java.util.ArrayList` is that sequence. It is a class that implements the `List` interface by keeping its elements in an ordinary array behind the scenes and replacing that array with a bigger one whenever it fills up. From the outside it feels like an unlimited array; on the inside it is an array plus a counter.

It is the list you will use most often in Java. Spring controllers return `List<Dto>` built from it, JPA repositories hand you query results in one, and most collection code you read assumes it. Knowing how it works tells you which operations are cheap, which are quietly expensive, and why the textbook advice "use LinkedList when you insert a lot" is usually wrong.

This lesson covers `ArrayList` itself, then its relatives: [[c1-linkedlist|LinkedList]], the legacy [[c1-vector-vs-arraylist|Vector]], and [[c1-list-sorting|how to sort any List]].

## Before you start

- **Arrays** — indexing, fixed length, `Arrays` utilities. See [[c1-arrays]] and [[c1-arrays-vs-arraylist]].
- **The collection interfaces** — what `List`, `Set` and `Map` promise. See [[c1-list-set-map]].
- **Generics** — reading `List<String>` and why you cannot write `List<int>`. See [[c1-generics]] and [[c1-autoboxing]].
- **Big-O notation** — O(1), O(n), and amortized cost. See [[a1-time-complexity]].

If you have used `ArrayList` in coding problems, [[a1-arraylist]] covers the interview-speed API; this lesson goes underneath it.

## The intuition

Picture a row of numbered lockers, of which only the first few are in use, and a whiteboard that says "in use: 4". Reading locker 2 is instant: walk to it. Adding a new item is instant too: put it in locker 4 and change the board to 5.

When every locker is full, you rent a new, longer row, carry every item across in order, and give back the old row. That move is slow, but it happens rarely, and each move gives you plenty of empty lockers before the next one.

Inserting at the front is the awkward case. To put something in locker 0, every item must shift one locker to the right first. With a thousand items, that is a thousand moves.

That picture — fast index access, fast append, rare expensive growth, slow shifting — is the whole performance story of `ArrayList`.

## Using ArrayList

```java title="Basics.java"
import java.util.*;

public class Basics {
    public static void main(String[] args) {
        List<String> names = new ArrayList<>();
        names.add("Asha");
        names.add("Ben");
        names.add("Chen");
        names.add(1, "Dev");          // shifts Ben and Chen right
        System.out.println(names);
        System.out.println(names.get(2));
        names.set(0, "Ava");
        names.remove("Chen");
        System.out.println(names + " size=" + names.size());

        List<Integer> nums = new ArrayList<>(List.of(10, 20, 30, 1));
        nums.remove(1);                       // index 1
        System.out.println(nums);
        nums.remove(Integer.valueOf(1));      // value 1
        System.out.println(nums);

        List<Integer> list = new ArrayList<>(List.of(1, 2, 3, 4, 5));
        List<Integer> view = list.subList(1, 4);
        System.out.println(view);
        view.clear();
        System.out.println(list);
        System.out.println(list.getFirst() + " " + list.getLast());
    }
}
```

```output
[Asha, Dev, Ben, Chen]
Ben
[Ava, Dev, Ben] size=3
[10, 30, 1]
[10, 30]
[2, 3, 4]
[1, 5]
1 5
```

A few things deserve attention. The variable is declared as `List<String>` and the object is an `ArrayList`. That is the normal style: code depends on the interface, so you could swap the implementation later without touching callers.

`add(1, "Dev")` inserts *before* the current element at index 1, pushing the rest right. `set` replaces in place and does not change the size. `remove("Chen")` removes the first element that is `equals` to the argument.

The two `remove` calls on `nums` show the most famous `ArrayList` trap. `List` has two overloads: `remove(int index)` and `remove(Object o)`. When you pass the literal `1`, Java picks the exact match, `remove(int)`, so it removes the element *at index* 1 (which was `20`). To remove the *value* 1 you must pass an `Integer` object, as `Integer.valueOf(1)` does.

**`subList(from, to)` returns a view, not a copy.** It covers indices `from` inclusive to `to` exclusive and writes through to the original list, so `view.clear()` deleted 2, 3 and 4 from `list`. That is useful for range operations (`list.subList(0, 10).clear()` removes the first ten elements in one shift), but if the parent list is structurally changed by anything other than the view, the view becomes invalid and later use throws `ConcurrentModificationException`. Copy it with `new ArrayList<>(list.subList(a, b))` if you want to keep it.

`getFirst()` and `getLast()` come from the `SequencedCollection` interface added in **Java 21**. On older versions write `list.get(0)` and `list.get(list.size() - 1)`.

## How it works internally

Open the JDK source of `ArrayList` and you find two fields that matter: `Object[] elementData`, the backing array, and `int size`, the number of slots actually in use. Because of [[c1-type-erasure|type erasure]], an `ArrayList<String>` stores plain `Object` references; the compiler inserts casts when you read. Elements are references, so a list of a million `Integer`s is an array of a million pointers to a million separate `Integer` objects — that boxing cost is why primitive-heavy code sometimes uses `int[]` instead.

**Size and capacity are different things.** `size()` is how many elements you added. **Capacity** is `elementData.length`, how many fit before the array must be replaced. Capacity is always at least size, and the gap is spare room.

### Growth

In OpenJDK 8 through 21, `new ArrayList<>()` does not allocate ten slots immediately. It points `elementData` at a shared empty array, and the first `add` allocates an array of the default capacity, 10. When an `add` finds `size == elementData.length`, the list grows: the new capacity is `old + (old >> 1)`, roughly 1.5 times the old one, and `Arrays.copyOf` copies every reference into the new array. The old array becomes garbage.

The sequence of capacities while adding 100 elements is easy to compute:

```java title="Growth.java"
public class Growth {
    public static void main(String[] args) {
        int cap = 10, copies = 0;
        StringBuilder sb = new StringBuilder("10");
        for (int size = 0; size < 100; size++) {
            if (size == cap) {
                copies += size;
                cap = cap + (cap >> 1);
                sb.append(" -> ").append(cap);
            }
        }
        System.out.println(sb);
        System.out.println("elements copied while adding 100: " + copies);
    }
}
```

```output
10 -> 15 -> 22 -> 33 -> 49 -> 73 -> 109
elements copied while adding 100: 202
```

This program simulates the growth rule rather than inspecting a real list (the field is private). Six resizes happened, and in total 202 element copies were made to add 100 elements — about two copies per element. That is the meaning of **amortized O(1)**: an individual `add` that triggers a resize costs O(n), but because each resize multiplies capacity by a constant factor, the total copying over n appends is bounded by a constant times n. Spread across all the appends, each one costs O(1) on average.

The factor matters. If the list grew by a fixed amount, say 10 slots each time, adding n elements would copy 10 + 20 + 30 + … elements, which is O(n²) in total. Geometric growth is what keeps append cheap.

When you know the final size, pass it to the constructor: `new ArrayList<>(10_000)` allocates once and never resizes while you fill it. `ensureCapacity(n)` does the same on an existing list, and `trimToSize()` shrinks the backing array to exactly `size` when a long-lived list will not grow again. Removing elements never shrinks capacity on its own.

### Shifting

`add(i, e)` calls `System.arraycopy` to move elements `i..size-1` one slot right, then writes `e` into slot `i`. `remove(i)` moves `i+1..size-1` one slot left and sets the now-unused last slot to `null` so the removed object can be garbage-collected. The work is proportional to the number of elements after `i`: removing from the end is O(1), removing from the front is O(n).

`System.arraycopy` is a highly optimised memory move, so shifting a few thousand references is fast in absolute terms. It is still linear, and a loop that removes from the front of a 100,000-element list one at a time does about five billion moves.

### Operation costs

| Operation | Cost | Why |
|---|---|---|
| `get(i)`, `set(i, e)` | O(1) | Direct array index |
| `add(e)` at the end | O(1) amortized | Occasional O(n) resize |
| `add(i, e)`, `remove(i)` | O(n - i) | Shift elements after `i` |
| `contains`, `indexOf`, `remove(Object)` | O(n) | Linear scan with `equals` |
| `iterator().next()` | O(1) | Walks the array |

### Fail-fast iteration and modCount

Every structural change (one that changes the size, such as `add` or `remove`, but not `set`) increments a counter called `modCount`, inherited from `AbstractList`. An iterator records `modCount` when it is created and checks it on every `next()`. If the numbers differ, someone changed the list behind the iterator's back, and it throws `ConcurrentModificationException` rather than return garbage. This is **fail-fast** behaviour, explained in depth in [[c1-fail-fast]]. It is a best-effort bug detector, not a thread-safety mechanism: the check is not synchronized, and the specification says you must not rely on it for correctness.

```java title="Cme.java"
import java.util.*;

public class Cme {
    public static void main(String[] args) {
        List<Integer> nums = new ArrayList<>(List.of(1, 2, 3, 4, 5, 6));
        try {
            for (Integer n : nums) {
                if (n % 2 == 0) nums.remove(n);
            }
        } catch (ConcurrentModificationException e) {
            System.out.println("CME: " + nums);
        }
        List<Integer> fresh = new ArrayList<>(List.of(1, 2, 3, 4, 5, 6));
        Iterator<Integer> it = fresh.iterator();
        while (it.hasNext()) {
            if (it.next() % 2 == 0) it.remove();
        }
        System.out.println(fresh);
        List<Integer> again = new ArrayList<>(List.of(1, 2, 3, 4, 5, 6));
        again.removeIf(n -> n % 2 == 0);
        System.out.println(again);
    }
}
```

```output
CME: [1, 3, 4, 5, 6]
[1, 3, 5]
[1, 3, 5]
```

The for-each loop is compiled into an iterator. Removing `2` through the list (here `n` is an `Integer`, so `remove(Object)` is chosen) bumps `modCount`, and the next `next()` call throws, leaving the list half-processed. `Iterator.remove()` is the sanctioned way to delete during a walk because it updates the iterator's expected count. `removeIf` is better still: `ArrayList` overrides it to mark the survivors and compact the array in a single O(n) pass, instead of shifting once per removed element.

## LinkedList {#c1-linkedlist}

`java.util.LinkedList` is the other general-purpose `List` in the JDK. Instead of one array, it stores each element in its own small **node** object holding three references: the element, the previous node and the next node. The list itself keeps a pointer to the first node, a pointer to the last node, and a size. This is a **doubly linked list**: you can walk it in either direction.

The structure changes which operations are cheap. Adding or removing at either end only rewires a couple of pointers, so it is O(1) with no copying and no resizing ever. But there is no way to jump to element 500: `get(500)` must start at one end and follow 500 links. The JDK walks from whichever end is closer, so `get(i)` costs O(min(i, n - i)), which is still O(n).

`LinkedList` implements both `List` and `Deque`, so it has queue-style methods as well as indexed ones:

```java title="Linked.java"
import java.util.*;

public class Linked {
    public static void main(String[] args) {
        LinkedList<String> tasks = new LinkedList<>();
        tasks.addLast("write");
        tasks.addLast("test");
        tasks.addFirst("plan");
        System.out.println(tasks);
        System.out.println(tasks.peekFirst() + " " + tasks.peekLast());
        System.out.println(tasks.pollFirst() + " " + tasks);

        ListIterator<String> it = tasks.listIterator();
        while (it.hasNext()) {
            if (it.next().equals("write")) it.add("review"); // O(1) at cursor
        }
        System.out.println(tasks);

        tasks.add(null);
        System.out.println(tasks + " size=" + tasks.size());
    }
}
```

```output
[plan, write, test]
plan test
plan [write, test]
[write, review, test]
[write, review, test, null] size=4
```

`addFirst`, `peekFirst` and `pollFirst` work on the head; the `Last` versions on the tail. `peek` returns `null` on an empty list while `getFirst` throws, which is the usual `Deque` convention. The `ListIterator` part shows the one place a linked list's O(1) insertion is real: once an iterator is *already positioned* at a node, `it.add` splices a new node in without moving anything. Unlike `ArrayDeque`, `LinkedList` accepts `null` elements.

### Why "LinkedList for inserts" is usually wrong

Textbooks say a linked list inserts in O(1) and an array list in O(n). The comparison hides two costs.

First, **you have to find the position**. `linkedList.add(i, e)` must walk to index `i` before it can splice, which is O(n) — the same order as `ArrayList`'s shift. Only inserts at the ends, or at an iterator you already hold, are O(1).

Second, **the constants are very different**. An `ArrayList` keeps references in one contiguous block, so walking it streams through memory that the CPU cache prefetches efficiently, and shifting is one bulk `arraycopy`. A `LinkedList` allocates a separate node per element — on a typical 64-bit HotSpot JVM with compressed references a node takes about 24 bytes on top of the element itself, versus about 4 bytes per slot in an `ArrayList` — and the nodes are scattered around the heap. Following `next` pointers means a likely cache miss per element, and every node is extra work for the garbage collector. Exact sizes depend on the JVM and its flags, but the ratio holds.

The practical result, confirmed by many benchmarks, is that `ArrayList` is faster for iteration, random access and even middle insertion on lists of realistic size. For a queue or stack, `ArrayDeque` (a circular array) beats `LinkedList` too. `LinkedList` remains reasonable when you need many insertions or removals through a `ListIterator` during one pass, or you need a `Deque` that holds `null` — both rare.

| | ArrayList | LinkedList |
|---|---|---|
| Storage | One `Object[]` | One node per element |
| `get(i)` | O(1) | O(n) |
| Add/remove at end | O(1) amortized | O(1) |
| Add/remove at front | O(n) | O(1) |
| Insert at known iterator position | O(n) shift | O(1) |
| Memory per element | ~4–8 bytes + spare capacity | ~24 bytes node |
| Cache behaviour | Contiguous, prefetch-friendly | Pointer chasing |

> [!MISTAKE] Indexed loops over a LinkedList
> `for (int i = 0; i < list.size(); i++) list.get(i)` is O(n) on an `ArrayList` but O(n²) on a `LinkedList`, because every `get` walks from an end. Use for-each or an iterator, which are O(n) on both. `ArrayList` implements the marker interface `RandomAccess` to tell generic algorithms that indexed access is cheap; `LinkedList` does not.

## Vector vs ArrayList {#c1-vector-vs-arraylist}

`java.util.Vector` is a growable array list that existed before the Collections Framework. It shipped in Java 1.0; `ArrayList` arrived with the framework in Java 1.2, and `Vector` was retrofitted to implement `List`. Internally the two are almost the same — an `Object[]` plus a count — with two differences.

**Every public `Vector` method is `synchronized`.** Only one thread at a time can be inside any method of a given `Vector`. That makes individual calls safe to make from several threads, at the price of acquiring a lock on every call, even in single-threaded code. (Modern JVMs make uncontended locking cheap, but it still prevents some optimisations and serialises concurrent readers.)

**Growth is doubling by default.** A `Vector` grows to twice its capacity, or by a fixed `capacityIncrement` if you pass one to the constructor. `ArrayList` grows by about 1.5x.

The program below has four threads each add 10,000 numbers to three lists at once:

```java title="Vec.java"
import java.util.*;

public class Vec {
    public static void main(String[] args) throws InterruptedException {
        List<Integer> plain = new ArrayList<>();
        List<Integer> vector = new Vector<>();
        List<Integer> wrapped = Collections.synchronizedList(new ArrayList<>());
        for (List<Integer> target : List.of(plain, vector, wrapped)) {
            Thread[] ts = new Thread[4];
            for (int t = 0; t < 4; t++) {
                ts[t] = new Thread(() -> {
                    for (int i = 0; i < 10_000; i++) {
                        try { target.add(i); } catch (RuntimeException e) { }
                    }
                });
                ts[t].start();
            }
            for (Thread t : ts) t.join();
            System.out.println(target.getClass().getSimpleName() + " size=" + target.size());
        }
    }
}
```

```output
ArrayList size=11842
Vector size=40000
SynchronizedRandomAccessList size=40000
```

The `ArrayList` number changes from run to run and depends on scheduling; on some runs threads also hit `ArrayIndexOutOfBoundsException` (swallowed here). Two threads can both read `size == 7`, both write slot 7, and both set size to 8 — one element is lost. That interleaving is a classic race:

| Step | Thread A | Thread B | size |
|---|---|---|---|
| 1 | reads size = 7 | | 7 |
| 2 | | reads size = 7 | 7 |
| 3 | writes slot 7 | | 7 |
| 4 | | writes slot 7 (overwrites) | 7 |
| 5 | size = 8 | | 8 |
| 6 | | size = 8 | 8 |

`Vector` and `Collections.synchronizedList` both lock each call, so all 40,000 adds land.

### Why per-method locking is not enough

Locking each method does not make *sequences* of calls atomic. This check-then-act code is broken even on a `Vector`:

```java
if (!vector.contains(x)) {
    vector.add(x);          // another thread may add x between the two calls
}
```

Iterating is also a sequence of calls: another thread can modify the `Vector` mid-loop and the iterator throws `ConcurrentModificationException`. In both cases you must hold the list's lock yourself — `synchronized (vector) { ... }` — around the whole sequence. Since you need external locking for real compound work anyway, the built-in per-call lock mostly adds cost.

### What to use instead

| Need | Use |
|---|---|
| Single-threaded or confined to one thread | `ArrayList` |
| Occasional shared access, simple calls | `Collections.synchronizedList(new ArrayList<>())`, and `synchronized (list)` around iteration |
| Many readers, rare writers (listeners, config) | `CopyOnWriteArrayList` — every write copies the array; iteration never throws |
| Producer/consumer queue | A `BlockingQueue` such as `ArrayBlockingQueue` or `LinkedBlockingQueue` |
| Legacy API that demands `Vector` | `Vector`, kept at the boundary |

`Vector` is not deprecated, but it is considered legacy, and so is its subclass `Stack`; the Javadoc for `Stack` itself recommends `ArrayDeque`. You still meet `Vector` in old Swing code and in interview questions, where the expected answer is "both are resizable arrays; `Vector` synchronizes every method and doubles, `ArrayList` does not synchronize and grows by half; prefer `ArrayList` plus an explicit concurrency strategy".

## List Sorting {#c1-list-sorting}

Sorting a list means rearranging its elements into an order defined by a comparison. Java gives you two ways to say what the order is. A class can have a **natural ordering** by implementing `Comparable<T>` and its `compareTo` method — `String`, `Integer` and `LocalDate` all do. Or you can pass a separate **`Comparator<T>`**, an object whose `compare(a, b)` returns a negative number if `a` should come first, zero if they tie, and a positive number if `b` should come first. Both are covered in [[c1-comparable-comparator]].

The main entry point is `List.sort(Comparator)`, added in Java 8. Passing `null` means "use natural ordering". `Collections.sort(list)` is the older static form and now simply calls `list.sort(null)`.

```java title="Sorting.java"
import java.util.*;

public class Sorting {
    record Employee(String name, String dept, int salary) {}

    public static void main(String[] args) {
        List<String> words = new ArrayList<>(List.of("pear", "Apple", "fig", "banana"));
        Collections.sort(words);
        System.out.println(words);
        words.sort(String.CASE_INSENSITIVE_ORDER);
        System.out.println(words);
        words.sort(Comparator.comparingInt(String::length).thenComparing(Comparator.naturalOrder()));
        System.out.println(words);

        List<Employee> staff = new ArrayList<>(List.of(
            new Employee("Ravi", "Eng", 120),
            new Employee("Mia", "Ops", 90),
            new Employee("Zoe", "Eng", 150),
            new Employee("Liam", "Ops", 90)));
        staff.sort(Comparator.comparing(Employee::dept)
                .thenComparing(Employee::salary, Comparator.reverseOrder()));
        staff.forEach(e -> System.out.println(e.dept() + " " + e.name() + " " + e.salary()));

        // stable: Mia stays before Liam (equal salary)
        staff.sort(Comparator.comparingInt(Employee::salary));
        System.out.println(staff.stream().map(Employee::name).toList());

        List<Integer> withNull = new ArrayList<>(Arrays.asList(3, null, 1));
        withNull.sort(Comparator.nullsFirst(Comparator.naturalOrder()));
        System.out.println(withNull);
        try {
            List.of(3, 1, 2).sort(null);
        } catch (UnsupportedOperationException e) {
            System.out.println("List.of is immutable");
        }
        List<Integer> src = List.of(3, 1, 2);
        System.out.println(src.stream().sorted().toList() + " " + src);
    }
}
```

```output
[Apple, banana, fig, pear]
[Apple, banana, fig, pear]
[fig, pear, Apple, banana]
Eng Zoe 150
Eng Ravi 120
Ops Mia 90
Ops Liam 90
[Mia, Liam, Ravi, Zoe]
[null, 1, 3]
List.of is immutable
[1, 2, 3] [3, 1, 2]
```

Walk through it in order.

`Collections.sort(words)` uses `String`'s natural order, which compares UTF-16 code units. Uppercase letters have smaller codes than lowercase, so `"Apple"` would sort before `"apple"` and before every lowercase word. Here it happens to look alphabetical; with `"apple"` and `"Banana"` it would not. `String.CASE_INSENSITIVE_ORDER` ignores case. For text shown to users in a particular language, use `java.text.Collator`, which knows locale rules such as accents.

`Comparator.comparingInt(String::length)` builds a comparator from a key-extracting function, and `thenComparing` adds a tie-breaker used only when the first comparison returns zero. The lengths are `fig` 3, `pear` 4, `Apple` 5 and `banana` 6, so the length key alone decides this order and the tie-breaker is never consulted. Add `"kiwi"` and it would tie with `pear` on length; natural order would then put `kiwi` first. Writing the key values out by hand like this is the fastest way to debug a comparator.

The employee sort chains two keys: department ascending, then salary descending. `thenComparing(keyExtractor, Comparator.reverseOrder())` reverses only the second key. Writing `.reversed()` at the end instead would reverse the *entire* chain, departments included — a frequent mistake.

### Stability

The next sort orders by salary alone, and Mia stays ahead of Liam even though both earn 90. That is because `List.sort` is guaranteed **stable**: elements that compare equal keep their existing relative order. Stability is what makes multi-pass sorting work — sort by a secondary key, then by the primary key, and ties in the primary key stay ordered by the secondary one — and it is why sorting a table by one column does not scramble rows the user had already ordered.

### How List.sort works internally

The default `List.sort` copies the list into an array with `toArray()`, sorts the array with `Arrays.sort(T[], Comparator)`, then writes the elements back through a `ListIterator`. `ArrayList` overrides it to sort its own backing array in place, skipping the copy. Either way the algorithm for objects is **TimSort**, a merge sort hybrid that detects already-sorted runs. It is O(n log n) in the worst case, close to O(n) on nearly sorted input, and needs up to n/2 extra references of temporary space. (Primitive arrays, `Arrays.sort(int[])`, use a dual-pivot quicksort instead, which is not stable — stability is meaningless for indistinguishable primitives.) `ArrayList.sort` also increments `modCount`, so an iterator open across a sort will fail fast.

### Nulls, immutability and broken comparators

Natural ordering throws `NullPointerException` on a `null` element. `Comparator.nullsFirst(...)` and `nullsLast(...)` wrap another comparator and decide where `null`s go.

Lists from `List.of`, `stream().toList()` and `Collections.unmodifiableList` cannot be sorted in place; `sort` throws `UnsupportedOperationException`. Either copy into a new `ArrayList` first or use `stream().sorted()`, which returns a new list and leaves the source unchanged, as the last line shows. `Arrays.asList` is a special case: it is fixed-size but allows `set`, so sorting it works.

A comparator must be consistent: if `a < b` and `b < c` then `a < c`, and `compare(a, b)` must have the opposite sign of `compare(b, a)`. TimSort can detect some violations and throws `IllegalArgumentException: Comparison method violates its general contract`. The classic source is `(a, b) -> a - b` on `int` values, which overflows for large differences; `Integer.compare(a, b)` or `Comparator.comparingInt` never overflow.

## In real systems

In a Spring Boot service, `ArrayList` is what you get back from a JPA repository's `findAll()` (Hibernate builds the result list as an `ArrayList`), what Jackson creates when it deserialises a JSON array into a `List` field, and what `Collectors.toList()` happens to return today (the specification does not promise the type). Engineers pre-size lists when mapping one collection to another, `new ArrayList<>(entities.size())`, to avoid resizes in hot paths.

Returning a mutable `ArrayList` from a getter lets callers change your object's state. Domain objects usually return `List.copyOf(items)` or an unmodifiable view; see [[c1-defensive-copies]].

Sorting usually happens in the database (`ORDER BY`) because the database can use an index and paginate. In-memory `list.sort` is for small result sets, for orderings the database cannot express, or after merging data from several sources.

## Trade-offs and alternatives

`ArrayList` is the right default because it is compact, cache-friendly, and fast at the operations most code performs: append, iterate, read by index. Its costs are linear-time inserts and removals away from the end, occasional resize pauses, boxing overhead for primitives, spare capacity that wastes memory until `trimToSize`, and no thread safety.

Choose something else when the workload says so: `ArrayDeque` for a queue or stack, `LinkedList` for heavy splicing through an iterator, `CopyOnWriteArrayList` for read-mostly lists shared between threads, `int[]` or a primitive-collections library for millions of numbers, `List.of` for small constant lists, and a `TreeMap` or sorted structure ([[c1-treemap]]) when you need ordered inserts with fast lookup instead of re-sorting.

## Common mistakes

**Calling `remove(1)` on a `List<Integer>` to remove the value 1.** It removes index 1. Use `remove(Integer.valueOf(1))`.

**Removing inside a for-each loop.** It throws `ConcurrentModificationException`, or worse, silently skips an element when the removal happens on the second-to-last item (the loop's `hasNext` check then returns false). Use `removeIf` or `Iterator.remove`.

**Confusing capacity with size.** `new ArrayList<>(10)` has size 0; `list.get(0)` throws `IndexOutOfBoundsException`. Capacity is only a hint about future growth.

**Keeping a `subList` after changing the parent.** The view is invalidated. Copy it if you need it independently.

**Sharing an `ArrayList` between threads without synchronization.** Elements are lost and indices corrupt, and the fail-fast check may not catch it. Pick a strategy from the Vector section.

**Calling `.reversed()` at the end of a comparator chain** when you meant to reverse one key only.

## Interview perspective

"How does `ArrayList` grow?" A strong answer: backing `Object[]`; default capacity 10 allocated lazily on first add; when full it grows to `old + old/2` and copies with `Arrays.copyOf`; append is amortized O(1) because geometric growth bounds total copying to O(n); pre-size when the count is known.

"`ArrayList` vs `LinkedList`?" Go beyond the Big-O table. Mention that `LinkedList.add(i, e)` needs an O(n) walk, that nodes cost several times more memory and defeat CPU caches, and that `ArrayDeque` is the better queue. Conclude that `ArrayList` wins for almost every workload.

"What is fail-fast?" Explain `modCount`, the iterator's expected count, and that it is best-effort detection, not a concurrency guarantee. A follow-up is often "how do you remove while iterating?" — `Iterator.remove` or `removeIf`.

"`Vector` vs `ArrayList`?" Synchronized methods and doubling versus neither; per-method locks do not make compound actions atomic; prefer `ArrayList` with `Collections.synchronizedList` or `CopyOnWriteArrayList` as needed.

"Is `List.sort` stable, and what algorithm does it use?" Yes, TimSort for objects, O(n log n) worst case.

```quiz
Q: A list holds 1,000,000 elements. Which call is cheapest on an `ArrayList`?
- [ ] `list.add(0, x)`
- [ ] `list.remove(0)`
- [x] `list.get(999_999)`
- [ ] `list.contains(x)`
> `get` indexes the backing array directly, O(1) at any position. Adding or removing at index 0 shifts every other element, and `contains` scans with `equals`, so all three are O(n).
```

```quiz
Q: Why is appending to an `ArrayList` amortized O(1) even though a resize copies every element?
- [ ] The JVM resizes arrays in place without copying
- [x] Capacity grows by a constant factor, so total copying across n appends is O(n)
- [ ] Resizes happen on a background thread
- [ ] The default capacity of 10 is never exceeded in practice
> With 1.5x growth, the sizes copied form a geometric series whose sum is a constant times n. Arrays cannot be resized in place in Java; a new array is allocated and copied on the calling thread.
```

```quiz
Q: For which task is `LinkedList` genuinely better than `ArrayList`?
- [ ] Reading the element at index n/2
- [ ] Inserting at index n/2 by calling `add(n / 2, x)`
- [x] Inserting many elements next to the current position while walking with a `ListIterator`
- [ ] Iterating over all elements as fast as possible
> Once the iterator stands on a node, `it.add` splices in O(1) with no shifting. `add(n / 2, x)` first walks n/2 links, which is O(n) like `ArrayList`'s shift but with worse constants.
```

```quiz
Q: Two threads run `if (!v.contains(x)) v.add(x);` on the same `Vector`. What can happen?
- [ ] Nothing bad: `Vector` methods are synchronized
- [x] `x` can be added twice, because the check and the add are separate locked calls
- [ ] It deadlocks
- [ ] It throws `ConcurrentModificationException`
> Each call is atomic on its own, but another thread can run between them. Wrap the pair in `synchronized (v) { ... }` to make it atomic.
```

```quiz
Q: `people.sort(comparing(Person::city).thenComparing(Person::age).reversed())` — what order results?
- [ ] City ascending, age descending
- [x] City descending, and within a city, age descending
- [ ] City ascending, age ascending
- [ ] City descending, age ascending
> `reversed()` applies to the whole composed comparator. To reverse only age, write `thenComparing(Person::age, Comparator.reverseOrder())`.
```

## Practice

1. Without running it, predict the capacities an `ArrayList` passes through while you add 50 elements, and how many element copies the resizes perform. Then adapt `Growth.java` to check.
2. Write a method that removes every string shorter than three characters from a `List<String>` in one O(n) pass, first with an `Iterator`, then with `removeIf`.
3. Time adding 100,000 integers at index 0 of an `ArrayList` and of a `LinkedList`, then time adding them at index `size() / 2`. Explain both results.
4. Sort a list of orders by status (a custom fixed order: `NEW`, `PAID`, `SHIPPED`), then by creation time newest first, then by id. Keep it stable and null-safe for the creation time.
5. Replace a shared `Vector<String>` of event listeners with a better collection and justify the choice.

## Quick revision {#quick-revision}

- `ArrayList` = `Object[] elementData` + `int size`; size is not capacity.
- Default capacity 10, allocated on first `add`; grows to `old + (old >> 1)` via `Arrays.copyOf`.
- `get`/`set` O(1); append amortized O(1); insert/remove at `i` O(n - i); `contains` O(n).
- Pre-size with `new ArrayList<>(n)` or `ensureCapacity`; `trimToSize` releases slack.
- `remove(int)` vs `remove(Object)`: pass `Integer.valueOf(v)` to remove a value.
- `subList` is a write-through view, invalid after the parent is structurally changed.
- `modCount` makes iterators fail fast; remove with `Iterator.remove` or `removeIf`.
- `LinkedList`: doubly linked nodes; O(1) at ends and at an iterator; O(n) `get(i)`; heavy memory, poor cache use; also a `Deque`; allows `null`.
- Prefer `ArrayDeque` for stacks and queues.
- `Vector`: Java 1.0, every method synchronized, doubles; compound actions still need external locks; legacy.
- Alternatives: `Collections.synchronizedList`, `CopyOnWriteArrayList`, `BlockingQueue`.
- `list.sort(cmp)`; `null` = natural order; `Collections.sort` delegates to it.
- TimSort, stable, O(n log n) worst case; `ArrayList` sorts in place.
- `comparing(...).thenComparing(...)`; `.reversed()` reverses the whole chain.
- `nullsFirst`/`nullsLast`; `List.of` cannot be sorted in place; use `Integer.compare`, never `a - b`.

## Key takeaways {#key-takeaways}

- An `ArrayList` is a backing array plus a size counter; geometric growth makes appends amortized O(1), while inserts and removals away from the end cost a shift.
- Pre-sizing, `removeIf` and bulk operations avoid the hidden linear costs.
- `LinkedList` only wins when you splice at a position you already hold; for almost everything else, including queues, `ArrayList` or `ArrayDeque` is faster and smaller.
- `Vector` synchronizes every call but still cannot make compound actions atomic; choose an explicit concurrency strategy instead.
- `List.sort` is a stable TimSort; build comparators with `comparing` and `thenComparing`, and reverse only the key you mean to.
- Fail-fast iterators detect accidental modification during iteration; they are a debugging aid, not thread safety.
