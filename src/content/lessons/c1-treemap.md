---
summary: TreeMap is Java's sorted map — a self-balancing red-black tree that keeps keys in order and answers "nearest key" and range questions in O(log n). You will learn how the tree stays balanced, why its idea of equal keys comes from the comparator, and how to use its navigation API in real code.
difficulty: intermediate
minutes: 40
objectives:
  - Explain how TreeMap stores entries in a red-black tree and why every operation is O(log n)
  - Use `floorEntry`, `ceilingKey`, `headMap`, `subMap` and `pollFirstEntry` to answer ordered queries
  - Explain why key equality in TreeMap comes from `compareTo`/`Comparator`, and fix a comparator that loses entries
  - Predict TreeMap's behaviour with `null` keys, incomparable keys and live sub-map views
  - Choose between TreeMap, HashMap, LinkedHashMap and ConcurrentSkipListMap
---

## Introduction

A HashMap answers exactly one kind of question quickly: "what is the value for this exact key?". Many real questions are about order instead. Which discount tier applies to an order of 730 rupees, given tiers starting at 0, 100, 500 and 1000? What is the next scheduled job after 14:05? Which log entries fall between 09:00 and 10:00? What are the three highest scores? A hash table cannot answer these without scanning every key, because hashing deliberately scatters neighbouring keys.

`java.util.TreeMap` keeps its keys **sorted**. Iterating it visits keys in ascending order, and it can find the nearest key below or above any value, the smallest and largest keys, and every key in a range — each in O(log n). It implements `NavigableMap`, the interface that defines these operations. The cost is that plain `get` and `put` are O(log n) rather than HashMap's average O(1), and each entry uses more memory.

This lesson explains the structure behind TreeMap, the rules that follow from it, and the API that makes it worth choosing.

## Before you start

- [[a6-bst]] — binary search trees: smaller keys to the left, larger to the right.
- [[c1-comparable-comparator]] — how Java objects define an order.
- [[c1-hashmap-internals]] — useful for comparison; TreeMap solves a different problem.
- [[a1-treemap]] — TreeMap from the problem-solving side.

## The intuition

Think of a phone book. Names are in alphabetical order, so finding "Sharma" means opening near the middle, deciding whether to go earlier or later, and halving the remaining pages each time — the same idea as [[a3-binary-search]]. And because the book is ordered, it answers questions a pile of index cards cannot: "who is listed just after Sharma?" or "list everyone from Rao to Singh" are easy.

A sorted array would give the same lookups, but inserting a new name means shifting everything after it: O(n). A **binary search tree** keeps the ordering while allowing O(log n) inserts — as long as it stays balanced. TreeMap is a binary search tree that rebalances itself.

## How it works internally

### Entries and the search-tree rule

Each mapping is an `Entry` object with six fields: `key`, `value`, `left`, `right`, `parent` and a `color` bit. The map keeps a reference to the `root`, a `size` count, and the `comparator` (or `null` for natural ordering).

The **binary search tree property** holds at every node: all keys in the left subtree compare less than the node's key, and all keys in the right subtree compare greater. To find a key, start at the root and compare: if smaller go left, if greater go right, if equal you have found it. The number of steps equals the depth of the node.

```mermaid title="TreeMap holding the keys 0, 100, 250, 500, 1000"
flowchart TD
  R["100 (black)"] --> L["0 (black)"]
  R --> RR["500 (black)"]
  RR --> RL["250 (red)"]
  RR --> RRR["1000 (red)"]
```

### Why balancing is needed

A plain binary search tree is only fast if it is bushy. Insert the keys 1, 2, 3, …, n in order and each new key becomes the right child of the previous one: the "tree" is a linked list of depth n, and every operation is O(n). Real data often arrives sorted (timestamps, auto-increment ids), so this is not a theoretical risk.

### Red-black rules

TreeMap uses a **red-black tree**, the same structure as C++'s `std::map` and the Linux scheduler. Every node is coloured red or black, and the tree maintains these rules:

1. The root is black.
2. A red node never has a red child.
3. Every path from a node down to a missing child (`null`) passes through the same number of black nodes.

Rules 2 and 3 together mean the longest root-to-leaf path (alternating red and black) is at most twice the shortest (all black). So the height is at most about 2 log₂(n + 1). For a million keys that is at most about 40 comparisons per lookup, and typically closer to 20.

After an insert, the new node is coloured red and attached as a leaf in the usual search-tree position. If its parent is also red, rule 2 is broken, and a **fix-up** walks upward recolouring nodes and performing at most two **rotations** — local pointer rearrangements that change the shape without breaking the ordering. Deletion has a similar fix-up with at most three rotations. You never see this from the API, but it is what turns "binary search tree" into "guaranteed O(log n)".

### Complexity

| Operation | Cost |
|---|---|
| `get`, `put`, `remove`, `containsKey` | O(log n) |
| `firstKey`, `lastKey`, `floorKey`, `ceilingKey`, `higherKey`, `lowerKey` | O(log n) |
| `pollFirstEntry`, `pollLastEntry` | O(log n) |
| Creating a `headMap` / `tailMap` / `subMap` view | O(1) |
| Full iteration | O(n) |
| `containsValue` | O(n) — values are not ordered |

Each entry is a separate object with three references to other entries, so a TreeMap uses noticeably more memory per mapping than a HashMap, and walking the tree touches scattered memory, which is slower in practice than its O(log n) suggests compared with HashMap's O(1) average.

## Ordering and key equality

TreeMap orders keys by **natural ordering** (`Comparable.compareTo`) if constructed with `new TreeMap<>()`, or by the `Comparator` passed to the constructor. It never calls `equals` or `hashCode` on keys. Two keys are the **same key when `compare(a, b) == 0`**. That single fact explains most TreeMap surprises:

```java title="Pitfalls.java"
import java.util.*;

public class Pitfalls {
    record Player(String name, int score) {}

    public static void main(String[] args) {
        Map<Player, String> byScore =
            new TreeMap<>(Comparator.comparingInt(Player::score));
        byScore.put(new Player("ana", 90), "gold");
        byScore.put(new Player("ben", 90), "silver");   // compare == 0: same key
        System.out.println(byScore);

        Map<Player, String> fixed = new TreeMap<>(
            Comparator.comparingInt(Player::score).reversed()
                      .thenComparing(Player::name));
        fixed.put(new Player("ana", 90), "gold");
        fixed.put(new Player("ben", 90), "silver");
        fixed.put(new Player("cy", 95), "platinum");
        System.out.println(fixed.keySet());

        TreeMap<String, Integer> m = new TreeMap<>();
        m.put("a", null);                     // null values are fine
        System.out.println(m);
        try {
            m.put(null, 1);
        } catch (NullPointerException e) {
            System.out.println("null key: NullPointerException");
        }
    }
}
```

```output
{Player[name=ana, score=90]=silver}
[Player[name=cy, score=95], Player[name=ana, score=90], Player[name=ben, score=90]]
{a=null}
null key: NullPointerException
```

The first map orders players by score only, so `ben` (score 90) compares equal to `ana`. `put` treats that as an update of an existing key: it **keeps the original key object** (`ana`) and replaces the value with `"silver"`. Ben has disappeared without any error. The fixed comparator sorts by score descending, then by name, so it only returns 0 for genuinely identical players. A comparator whose zero means the same thing as `equals` is called **consistent with equals**; TreeMap works with inconsistent ones, but then it no longer behaves like the general `Map` contract (which is written in terms of `equals`) — see [[c1-comparable-equals]].

Three more rules follow from ordering by comparison:

- **No `null` keys with natural ordering.** `compareTo` cannot be called on `null`, so `put(null, …)` throws `NullPointerException`. A comparator like `Comparator.nullsFirst(Comparator.naturalOrder())` permits a `null` key. `null` values are always allowed.
- **Keys must be mutually comparable.** Without a comparator, a key class that does not implement `Comparable` throws `ClassCastException` on the first `put`. Mixing types, such as `Integer` and `String` keys in a raw map, fails the same way.
- **Do not mutate a key's ordering fields.** Changing a field that the comparator reads moves the key's "correct" position without moving its node, so searches go down the wrong branch and miss it.

## Navigating a sorted map

The navigation methods are the reason to pick TreeMap. This example models discount tiers, where each key is the minimum order total for a tier:

```java title="Navigate.java"
import java.util.*;

public class Navigate {
    public static void main(String[] args) {
        // Price tiers: minimum order total -> discount percent
        TreeMap<Integer, Integer> tiers = new TreeMap<>();
        tiers.put(0, 0);
        tiers.put(100, 5);
        tiers.put(500, 10);
        tiers.put(1000, 15);

        for (int total : new int[]{40, 100, 730, 5000}) {
            Map.Entry<Integer, Integer> tier = tiers.floorEntry(total);
            System.out.println(total + " -> " + tier.getValue() + "%");
        }
        System.out.println(tiers.ceilingKey(101) + " " + tiers.higherKey(1000));
        System.out.println(tiers.firstEntry() + " " + tiers.lastKey());
        System.out.println(tiers.headMap(500) + " " + tiers.tailMap(500, false));
        System.out.println(tiers.subMap(100, true, 1000, true));
        System.out.println(tiers.descendingMap());

        SortedMap<Integer, Integer> view = tiers.headMap(500);
        tiers.put(250, 7);                    // visible through the view
        System.out.println(view);
        try {
            view.put(800, 12);                // outside the view's range
        } catch (IllegalArgumentException e) {
            System.out.println("rejected: " + e.getMessage());
        }
        System.out.println(tiers.pollFirstEntry() + " " + tiers);
    }
}
```

```output
40 -> 0%
100 -> 5%
730 -> 10%
5000 -> 15%
500 null
0=0 1000
{0=0, 100=5} {1000=15}
{100=5, 500=10, 1000=15}
{1000=15, 500=10, 100=5, 0=0}
{0=0, 100=5, 250=7}
rejected: key out of range
0=0 {100=5, 250=7, 500=10, 1000=15}
```

Walk through it:

- `floorEntry(total)` returns the entry with the **greatest key ≤ total**. An order of 730 falls in the tier starting at 500. This one call replaces a chain of `if` statements, and new tiers need only a new `put`.
- `ceilingKey(101)` is the **least key ≥ 101** (500). `higherKey` and `lowerKey` are the strict versions; `higherKey(1000)` is `null` because nothing is greater. All of these return `null` rather than throwing when no key qualifies, so check before unboxing. `firstKey()` and `lastKey()`, by contrast, throw `NoSuchElementException` on an empty map, while `firstEntry()` and `lastEntry()` return `null`.
- `headMap(500)` has keys strictly less than 500; `tailMap(500, false)` keys strictly greater. The one-argument forms follow the half-open convention (head exclusive, tail inclusive); the overloads with `boolean` flags choose inclusiveness explicitly, as `subMap(100, true, 1000, true)` does.
- `descendingMap()` presents the same entries in reverse order.

### Views are live

`headMap`, `tailMap`, `subMap`, `descendingMap`, `keySet`, `values` and `entrySet` return **views** backed by the original tree — not copies. Creating one is O(1). Adding key 250 to `tiers` makes it appear in `view`, and putting 800 through a view whose range ends below 500 throws `IllegalArgumentException`. If you need an independent snapshot, copy it: `new TreeMap<>(tiers.headMap(500))`.

Views and iterators share the map's fail-fast behaviour. If you iterate over a view (or the map) while the map is structurally modified by anything other than that iterator's `remove`, the next iterator step throws `ConcurrentModificationException` ([[c1-fail-fast]]).

`pollFirstEntry()` removes and returns the smallest entry — useful for processing items in key order, such as jobs keyed by due time.

## In real systems

- **Range lookup tables**: tax brackets, shipping zones, rate-limit tiers, IP range to region mapping — all `floorEntry` lookups.
- **Time-indexed data**: keys are `Instant` or `LocalDateTime`; `subMap(from, to)` returns events in a window, `ceilingKey(now)` the next scheduled one.
- **Order books and leaderboards**: price levels or scores as keys, with `descendingMap()` for highest first.
- **Consistent hashing**: servers placed on a ring of hash values in a `TreeMap<Integer, Server>`; a request goes to `ceilingEntry(hash(key))`, wrapping to `firstEntry()` when that is `null`.
- **Deterministic output**: sorted JSON keys or reports.
- **Concurrency**: TreeMap is not thread-safe. `ConcurrentSkipListMap` ([[c3-concurrent-skip-list]]) provides the same `NavigableMap` API with lock-free concurrent access, based on a skip list rather than a tree.

## Trade-offs and alternatives

| Need | Choose |
|---|---|
| Exact-key lookup only, speed matters | `HashMap` (O(1) average) |
| Predictable order of insertion | `LinkedHashMap` |
| Sorted keys, nearest-key or range queries | `TreeMap` |
| Sorted keys shared across threads | `ConcurrentSkipListMap` |
| Static sorted data, read-only | Sorted array plus `Arrays.binarySearch` (compact, cache-friendly) |

An advantage that is easy to overlook: TreeMap never calls `hashCode`, so it works well for keys with poor or expensive hash functions, and it has no resize pauses. Its worst case is also its average case — O(log n) — which makes latency predictable.

## Common mistakes

- **Comparator that compares too few fields.** Distinct keys collapse into one and values are overwritten. Add tie-breakers.
- **Assuming TreeMap uses `equals`/`hashCode`.** It uses only the comparator.
- **Inserting `null` keys with natural ordering.** `NullPointerException`.
- **Keys that are not `Comparable` and no comparator.** `ClassCastException` at runtime, not a compile error, because the constructor cannot check it.
- **Mutating key fields used in comparison.** Lookups miss the entry.
- **Treating a view as a snapshot.** It changes with the map and rejects out-of-range keys.
- **Unboxing `floorKey` results without a `null` check.** `int k = map.floorKey(x)` throws `NullPointerException` when no key qualifies.
- **Comparators written as subtraction** (`(a, b) -> a.score - b.score`). They overflow for large values; use `Integer.compare` or `Comparator.comparingInt`.

## Interview perspective

"TreeMap vs HashMap" is a classic: sorted versus unordered, O(log n) guaranteed versus O(1) average, comparator versus `hashCode`/`equals`, no `null` keys (natural order) versus one `null` key. Expect "what is TreeMap's internal structure?" — a red-black tree; be ready to state its rules and why they bound the height at about 2 log n. "What does `ceilingKey` do?" — least key ≥ the argument, or `null`. "What if `compareTo` is inconsistent with `equals`?" — entries the comparator treats as equal collapse into one, and the map violates the general `Map` contract. "TreeMap vs ConcurrentSkipListMap?" — same API, the latter is thread-safe and lock-free, using a probabilistic skip list. A strong candidate also mentions that sub-maps are live views.

## Practice

1. Build a `TreeMap<LocalTime, String>` of train departures and write `nextDeparture(LocalTime now)` that wraps around to the first train of the day.
2. Given a list of `[start, end)` bookings, use `floorEntry` and `ceilingEntry` to decide whether a new booking overlaps any existing one in O(log n).
3. Count word frequencies, then print the words in descending order of frequency using a second TreeMap with a suitable comparator. What tie-breaker do you need, and why?
4. Explain what is printed if `Navigate` used `headMap(500, true)` instead of `headMap(500)`.

```quiz
Q: A `TreeMap<Integer, String>` holds keys 10, 20 and 30. What does `floorKey(25)` return?
- [ ] 30
- [x] 20
- [ ] 25
- [ ] null
> `floorKey` returns the greatest key less than or equal to the argument. 20 is the largest key
> not above 25; 30 is what `ceilingKey(25)` would return.
```

```quiz
Q: A TreeMap uses `Comparator.comparing(Person::city)`. You put Alice (Pune) then Bob (Pune). What does the map contain?
- [ ] Both people, since `Alice.equals(Bob)` is false
- [x] One entry, keyed by Alice, holding Bob's value
- [ ] One entry keyed by Bob
- [ ] It throws `IllegalArgumentException` for a duplicate
> TreeMap treats keys with `compare == 0` as the same key. `put` keeps the existing key object
> and replaces its value. It never consults `equals`.
```

```quiz
Q: Why is a red-black tree's height bounded by about 2 log₂(n + 1)?
- [ ] Every node has exactly two children
- [ ] Rotations keep all leaves on the same level
- [x] All root-to-null paths have the same number of black nodes, and red nodes cannot be adjacent
- [ ] The tree is rebuilt whenever it becomes unbalanced
> Equal black counts make the all-black paths equal, and no red-red pairs means a path can at
> most double that length by interleaving reds. Leaves need not be on the same level.
```

## Quick revision {#quick-revision}

- TreeMap = red-black tree of `Entry(key, value, left, right, parent, color)`; implements `NavigableMap`.
- Red-black rules: black root, no red-red, equal black height; height ≤ ~2 log₂ n; insert fix-up ≤ 2 rotations.
- `get`/`put`/`remove`/navigation O(log n); `containsValue` O(n); views O(1) to create.
- Order: natural (`Comparable`) or a `Comparator`; key equality is `compare == 0`; `equals`/`hashCode` never used.
- No `null` keys with natural ordering; `null` values allowed; incomparable keys → `ClassCastException`.
- `floor`/`ceiling` (inclusive), `lower`/`higher` (strict) return `null` if none; `firstKey` on empty throws.
- `headMap` exclusive, `tailMap` inclusive by default; views are live and range-checked.
- Not thread-safe; fail-fast iterators; concurrent alternative `ConcurrentSkipListMap`.

## Key takeaways {#key-takeaways}

- Choose TreeMap when the questions are about order — nearest key, ranges, min/max — not just exact lookup.
- Its red-black tree guarantees O(log n) for every operation, even on sorted input.
- The comparator is the whole definition of key identity; make it distinguish every key you consider different.
- Navigation methods return `null` for "no such key"; views reflect the live map.
- For concurrency, switch to `ConcurrentSkipListMap` rather than wrapping a TreeMap in a lock.
