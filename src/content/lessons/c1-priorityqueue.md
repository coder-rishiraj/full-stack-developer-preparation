---
summary: PriorityQueue always hands you the smallest (or highest-priority) element next, in O(log n), by keeping a binary heap inside an array. You will learn how the heap is stored and maintained, why iterating it is not sorted, and how to use it for schedulers, top-K and graph algorithms.
difficulty: intermediate
minutes: 40
objectives:
  - Explain how PriorityQueue stores a binary min-heap in an array and trace `offer` and `poll` with sift-up and sift-down
  - State the cost of each operation, including the O(n) `remove(Object)` and the O(n) heapify constructor
  - Build max-heaps and multi-key priorities with comparators, including stable tie-breaking
  - Implement the size-k heap pattern for top-K problems
  - Explain why iteration and `toString` are not in priority order, and choose an alternative when they need to be
---

## Introduction

Some programs repeatedly need "the most urgent thing next". A job scheduler runs the task with the earliest deadline. A hospital triage system sees the most critical patient first. Dijkstra's shortest-path algorithm always expands the closest unvisited node. A monitoring service keeps the ten slowest requests of the day.

You could keep the items in a sorted list, but inserting into a sorted list costs O(n) because elements must shift. You could keep them unsorted and scan for the minimum, but then every removal costs O(n). A **priority queue** is a collection designed for exactly this access pattern: insert anything, and remove the minimum, both in O(log n), with the minimum itself visible in O(1).

`java.util.PriorityQueue` is Java's implementation. It is a **min-heap** by default — the head is the smallest element according to natural ordering or a `Comparator` — and it is backed by a plain array. Knowing how that array is organised explains the class's one big surprise: the queue is not sorted, and iterating over it does not give you priority order.

## Before you start

- [[a7-min-heap]] and [[a7-max-heap]] — the heap data structure in algorithm terms.
- [[c1-comparable-comparator]] — how elements are ordered.
- [[c1-arraylist]] — PriorityQueue grows its array in a similar way.
- [[a1-big-o]] — logarithmic versus linear cost.

## The intuition

Picture a company org chart in which every manager is more senior than the people who report directly to them. The most senior person is guaranteed to be at the top. But the chart says nothing about how two people in different departments compare, or even about siblings under the same manager. It is a **partial order**: just enough structure to find the top quickly, not enough to list everyone in order.

When the top person leaves, someone must be promoted. You do not reorganise the whole company; you move the more senior of the two direct reports up and repeat down one branch. That touches only one path from top to bottom — about log₂ n people in a balanced chart. A heap works the same way.

## How it works internally

### A tree stored in an array

A **binary heap** is a complete binary tree — every level full except possibly the last, which fills from the left — where every parent is less than or equal to its children (the **heap property**). Because the tree is complete, it can be stored in an array with no pointers at all. PriorityQueue keeps it in `Object[] queue` with a `size` field, and for the element at index `i`:

- its parent is at `(i - 1) / 2`,
- its children are at `2i + 1` and `2i + 2`.

The smallest element is always `queue[0]`, so `peek()` is O(1).

### offer: sift up

`offer(e)` (and its synonym `add`) places the new element at index `size`, the next free slot at the bottom of the tree, and then **sifts it up**: while it is smaller than its parent, swap them. It stops when the parent is smaller or it reaches the root. At most one swap per level, so O(log n). If the array is full, it first grows: roughly doubling while small (under 64 slots) and growing by 50% after that.

Trace inserting 5, 1, 8, 3, 2, 9:

| Offer | Array after placing and sifting up | What happened |
|---|---|---|
| 5 | `[5]` | First element is the root |
| 1 | `[1, 5]` | 1 < parent 5, swap |
| 8 | `[1, 5, 8]` | 8 > parent 1, stays |
| 3 | `[1, 3, 8, 5]` | 3 < parent 5, swap; 3 > 1, stop |
| 2 | `[1, 2, 8, 5, 3]` | 2 < parent 3, swap; 2 > 1, stop |
| 9 | `[1, 2, 8, 5, 3, 9]` | 9 > parent 8, stays |

### poll: sift down

`poll()` removes and returns `queue[0]`. To fill the hole, it takes the **last** element out of the array and **sifts it down** from the root: compare it with its smaller child, and if the child is smaller, swap and continue. It stops when both children are larger or it reaches a leaf. Again one path, O(log n).

Polling once from `[1, 2, 8, 5, 3, 9]`: return 1; move 9 to the root, giving `[9, 2, 8, 5, 3]`. The smaller child of 9 is 2, swap: `[2, 9, 8, 5, 3]`. At index 1, the children are 5 and 3; the smaller is 3, swap: `[2, 3, 8, 5, 9]`. Index 4 is a leaf, so stop. The new head is 2.

```mermaid title="Heap [1, 2, 8, 5, 3, 9] as a tree"
flowchart TD
  A["1 (index 0)"] --> B["2 (index 1)"]
  A --> C["8 (index 2)"]
  B --> D["5 (index 3)"]
  B --> E["3 (index 4)"]
  C --> F["9 (index 5)"]
```

Notice that 8 sits above 3 and 5. That is allowed: the heap only compares parents with their own children. This is why the array is not sorted.

### Costs

| Operation | Cost | Why |
|---|---|---|
| `peek`, `element`, `size` | O(1) | Head is `queue[0]` |
| `offer` / `add` | O(log n) | Sift up one path |
| `poll` / `remove()` | O(log n) | Sift down one path |
| `remove(Object)`, `contains` | O(n) | Linear search of the array, then a sift |
| `new PriorityQueue<>(collection)` | O(n) | Bottom-up heapify |
| `addAll(collection)` | O(n log n) | One `offer` per element |
| Iteration | O(n) | Array order, not priority order |

The constructor taking a `Collection` builds the heap bottom-up: it copies the elements in and sifts down every non-leaf from the last parent to the root. Most nodes are near the bottom and sift only a short distance, so the total is O(n), better than inserting one at a time. (If the collection is a `SortedSet` or another PriorityQueue, it reuses their ordering and comparator.)

## Using PriorityQueue

```java title="HeapOrder.java"
import java.util.*;

public class HeapOrder {
    public static void main(String[] args) {
        PriorityQueue<Integer> pq = new PriorityQueue<>();
        for (int x : new int[]{5, 1, 8, 3, 2, 9}) pq.offer(x);

        System.out.println("toString: " + pq);       // array order, not sorted
        System.out.println("peek:     " + pq.peek());
        StringBuilder out = new StringBuilder();
        while (!pq.isEmpty()) out.append(pq.poll()).append(' ');
        System.out.println("polled:   " + out.toString().trim());
        System.out.println("empty poll/peek: " + pq.poll() + " " + pq.peek());

        PriorityQueue<Integer> max = new PriorityQueue<>(Comparator.reverseOrder());
        max.addAll(List.of(5, 1, 8, 3));
        System.out.println("max head: " + max.peek());

        PriorityQueue<String> byLength = new PriorityQueue<>(
            Comparator.comparingInt(String::length).thenComparing(Comparator.naturalOrder()));
        byLength.addAll(List.of("pear", "fig", "banana", "kiwi"));
        System.out.print("by length:");
        while (!byLength.isEmpty()) System.out.print(" " + byLength.poll());
        System.out.println();
    }
}
```

```output
toString: [1, 2, 8, 5, 3, 9]
peek:     1
polled:   1 2 3 5 8 9
empty poll/peek: null null
max head: 8
by length: fig kiwi pear banana
```

The `toString` line prints the raw heap array — exactly the array from the trace table — not a sorted list. The same is true of a for-each loop, `iterator()`, `stream()` and `toArray()`. Only repeated `poll()` yields priority order, which the `polled` line shows. This is the most common PriorityQueue bug; if you need everything sorted, poll repeatedly or copy to a list and sort it.

On an empty queue, `poll()` and `peek()` return `null`, while `remove()` and `element()` throw `NoSuchElementException` — the usual `Queue` pairing. Because `null` signals "empty", PriorityQueue rejects `null` elements with `NullPointerException`.

**Max-heap**: pass `Comparator.reverseOrder()` (or `Collections.reverseOrder()`, or `myComparator.reversed()`). Avoid `(a, b) -> b - a`: subtraction overflows for large magnitudes and gives wrong orderings.

**Custom priorities**: build comparators with `Comparator.comparingInt(...).thenComparing(...)`. Elements that are not `Comparable` with no comparator fail with `ClassCastException` when added.

### Ties and stability

When two elements compare equal, PriorityQueue makes no promise about which comes out first; heap operations do not preserve insertion order. If equal priorities must be served first-come-first-served, add a monotonically increasing sequence number as a tie-breaker:

```java title="TopK.java"
import java.util.*;

public class TopK {
    // Keep the k largest values seen so far in a min-heap of size k
    static List<Integer> topK(int[] values, int k) {
        PriorityQueue<Integer> heap = new PriorityQueue<>(k);
        for (int v : values) {
            if (heap.size() < k) {
                heap.offer(v);
            } else if (v > heap.peek()) {
                heap.poll();                  // drop the smallest of the current top k
                heap.offer(v);
            }
        }
        List<Integer> result = new ArrayList<>(heap);
        result.sort(Comparator.reverseOrder());
        return result;
    }

    record Task(String name, int priority, long seq) {}

    public static void main(String[] args) {
        int[] latencies = {120, 45, 300, 87, 990, 15, 410, 230};
        System.out.println(topK(latencies, 3));

        // Ties broken by insertion sequence so equal priorities stay FIFO
        PriorityQueue<Task> tasks = new PriorityQueue<>(
            Comparator.comparingInt(Task::priority).thenComparingLong(Task::seq));
        long seq = 0;
        tasks.add(new Task("email", 2, seq++));
        tasks.add(new Task("backup", 1, seq++));
        tasks.add(new Task("report", 2, seq++));
        tasks.add(new Task("alert", 1, seq++));
        while (!tasks.isEmpty()) System.out.print(tasks.poll().name() + " ");
        System.out.println();
    }
}
```

```output
[990, 410, 300]
backup alert email report
```

Priority 1 tasks come first, and within each priority the sequence number restores arrival order.

### The top-K pattern

`topK` shows a pattern that appears constantly in interviews and in production: to keep the **k largest** of n items, use a **min-heap of size k**. The heap's head is the smallest of the current top k — the one to evict when something bigger arrives. Each item costs at most O(log k), so the total is O(n log k) time and O(k) space, which beats sorting everything (O(n log n), O(n)) when k is small, and it works on a stream you cannot hold in memory. Counter-intuitively, the k *smallest* items need a *max*-heap. See [[a7-top-k]], and [[a7-two-heap-pattern]] for the running-median variant that uses one heap of each kind.

### Changing priorities

PriorityQueue has no "decrease key" operation. If you mutate a field the comparator reads while the element is in the queue, the heap property silently breaks and `poll` can return the wrong element. Either remove the element, change it, and re-insert it (`remove(Object)` is O(n)), or use the **lazy deletion** approach common in Dijkstra's algorithm: insert a new entry with the updated priority and, when polling, skip entries that are stale (for example, whose recorded distance is larger than the best known distance).

## In real systems

- **Graph algorithms**: Dijkstra and Prim with a `PriorityQueue<long[]>` or a record of (distance, node) — see [[a10-heap-greedy]].
- **Event-driven simulation**: events keyed by timestamp; the loop polls the earliest.
- **Schedulers**: `ScheduledThreadPoolExecutor` uses its own internal delayed heap to find the next task to run; `DelayQueue` and `PriorityBlockingQueue` in `java.util.concurrent` are heap-based blocking queues ([[c3-blockingqueue]]).
- **Merging sorted streams**: k-way merge of sorted files or partitions keeps one head per source in a heap.
- **Monitoring**: keeping the slowest N requests or the top N error sources with a size-N heap.

## Trade-offs and alternatives

| Need | Choose | Why |
|---|---|---|
| Repeated min/max removal | `PriorityQueue` | O(log n), compact array |
| Sorted iteration, no duplicates, remove arbitrary elements | `TreeSet` | O(log n) remove of any element; drops `compare == 0` duplicates |
| All items sorted once | `List.sort` | O(n log n) once, no ongoing structure |
| First-in-first-out | `ArrayDeque` | O(1), fair ordering |
| Thread-safe, consumers wait for items | `PriorityBlockingQueue` | Heap guarded by a single `ReentrantLock` |

PriorityQueue allows duplicates, which TreeSet does not: two tasks with equal priority both stay in a PriorityQueue, but a TreeSet with the same comparator keeps only one. It is unbounded — it grows until memory runs out — so enforce your own limit when needed. It is not thread-safe, and its iterator is fail-fast.

## Common mistakes

- **Iterating or printing and expecting sorted order.** Use repeated `poll()`.
- **Using `peek()` or `poll()` on an empty queue without a check.** They return `null`; unboxing it throws `NullPointerException`.
- **Writing max-heap comparators with subtraction.** Use `Comparator.reverseOrder()`.
- **Mutating an element's priority fields while it is queued.** Remove and re-insert, or use lazy deletion.
- **Calling `remove(Object)` or `contains` in a hot loop.** Both are O(n).
- **Using a max-heap for "top k largest".** It works but costs O(n log n); a size-k min-heap costs O(n log k).
- **Sharing a PriorityQueue between threads.** Use `PriorityBlockingQueue`.

## Interview perspective

"How is PriorityQueue implemented?" expects: a binary min-heap in an array, parent at `(i-1)/2`, children at `2i+1` and `2i+2`, sift-up on offer, sift-down on poll. "Time complexity of insertion?" — O(log n); peek O(1); `remove(Object)` O(n). "How do you get a max-heap?" — reversed comparator. "Is iteration in priority order?" — no, and explain why: the heap is only partially ordered. "Top K?" — size-k min-heap, O(n log k). "PriorityQueue vs TreeSet?" — duplicates allowed versus not, O(1) peek versus O(log n) `first`, O(n) versus O(log n) arbitrary removal, unsorted versus sorted iteration. A follow-up on building a heap from n items should get the O(n) bottom-up heapify answer.

## Practice

1. Trace by hand the array after polling twice from `[1, 2, 8, 5, 3, 9]`. Check with code.
2. Return the k closest points to the origin from a list of `(x, y)` pairs using a size-k heap. Which comparator, and which heap direction?
3. Merge k sorted `int[]` arrays into one sorted array using a heap of `(value, arrayIndex, elementIndex)`.
4. Rewrite a scheduler loop so that tasks of equal priority run in arrival order.

```quiz
Q: A `PriorityQueue<Integer>` contains 4, 7, 1 and 9. What does `System.out.println(pq)` guarantee?
- [ ] It prints `[1, 4, 7, 9]`
- [x] It prints the internal heap array; only the first element is guaranteed to be the minimum
- [ ] It prints in insertion order
- [ ] It throws, because PriorityQueue does not support `toString`
> `toString` and iteration follow the array, which is only heap-ordered. Index 0 always holds the
> minimum, but the rest is not sorted. Repeated `poll()` is the way to get sorted output.
```

```quiz
Q: To keep the 100 largest values from a stream of a billion numbers, which approach is best?
- [ ] A max-heap of all values, then poll 100 times
- [x] A min-heap capped at 100, evicting the head when a larger value arrives
- [ ] A TreeSet of all values
- [ ] Sort the stream and take the last 100
> The capped min-heap uses O(100) memory and O(log 100) per value. The other options store all
> billion values; a TreeSet would also drop duplicates.
```

```quiz
Q: What is the time complexity of `new PriorityQueue<>(list)` for a list of n elements?
- [x] O(n)
- [ ] O(n log n)
- [ ] O(log n)
- [ ] O(n²)
> The collection constructor heapifies bottom-up, sifting down each parent once; most nodes are
> near the leaves and move only a little, giving O(n) in total. `addAll` costs O(n log n).
```

## Quick revision {#quick-revision}

- Binary min-heap in `Object[] queue`; parent `(i-1)/2`, children `2i+1`, `2i+2`; head at index 0.
- `offer`: append, sift up, O(log n). `poll`: take root, move last to root, sift down, O(log n). `peek` O(1).
- `remove(Object)`, `contains`: O(n). Collection constructor: O(n) heapify; `addAll`: O(n log n).
- Iteration, `toString`, streams: array order, not sorted.
- `poll`/`peek` return `null` when empty; `remove()`/`element()` throw. No `null` elements.
- Max-heap: `Comparator.reverseOrder()`; never subtraction comparators.
- Ties unordered; add a sequence number for FIFO among equals.
- Top-K largest: size-k min-heap, O(n log k). No decrease-key: remove and re-add, or lazy deletion.
- Not thread-safe; use `PriorityBlockingQueue`. Unbounded; allows duplicates.

## Key takeaways {#key-takeaways}

- PriorityQueue is a heap: cheap access to the minimum, not a sorted collection.
- Every offer and poll touches one root-to-leaf path, so both are O(log n).
- Only `poll` gives priority order; iteration and printing show the raw heap array.
- Comparators define priority — reverse them for a max-heap and add tie-breakers when order among equals matters.
- The size-k heap is the standard tool for top-K over large or streaming data.
