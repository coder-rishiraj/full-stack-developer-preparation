---
problemId: nc-lru-cache
title: LRU Cache
source: neetcode
sourceUrl: https://leetcode.com/problems/lru-cache/
difficulty: medium
patterns: [linked-list, hash-map, design]
relatedLessons: [a4-lru-style, a4-singly-linked-lists, a2-hashing, c1-hashmap-internals, c1-treemap, a1-custom-classes, a14-clean-coding]
companies: []
timeToSolve: 35
---

## 1. Problem restatement

Build a small store of key–value pairs that can hold only a limited number of keys. When it is full and a new key arrives, the key that has gone unused for the longest time is thrown out. This rule is called **least recently used**, or LRU.

Write a class `LRUCache` with three members:

- `LRUCache(capacity)` creates an empty cache that may hold up to `capacity` keys.
- `get(key)` returns the key's value, or `-1` if the key is not in the cache.
- `put(key, value)` stores the value under the key. If the key is already there, its value is replaced. If the cache would then hold more than `capacity` keys, the least recently used key is removed.

Both `get` (when it finds the key) and `put` count as a use of that key.

**Example** (the LeetCode example, capacity 2)

| Call | Returns | Keys afterwards, oldest use first | Why |
|---|---|---|---|
| `put(1, 1)` | | 1 | |
| `put(2, 2)` | | 1, 2 | The cache is full now |
| `get(1)` | `1` | 2, 1 | Reading 1 is a use, so 2 is now the oldest |
| `put(3, 3)` | | 1, 3 | No room: 2 is thrown out |
| `get(2)` | `-1` | 1, 3 | 2 is gone |
| `put(4, 4)` | | 3, 4 | No room: 1 is thrown out |
| `get(1)` | `-1` | 3, 4 | 1 is gone |
| `get(3)` | `3` | 4, 3 | |
| `get(4)` | `4` | 3, 4 | |

The important call is `put(3, 3)`. Key 1 was *inserted* first, but it was *used* more recently than key 2, so key 2 goes.

**What the problem statement guarantees**

- 1 ≤ capacity ≤ 3000.
- 0 ≤ key ≤ 10^4 and 0 ≤ value ≤ 10^5.
- At most 2 · 10^5 calls to `get` and `put`.
- `get` and `put` must each run in O(1) average time.

## 2. Practice first: try it before reading on

If you have not solved this yourself, stop here. The rules are easy to follow by hand. The difficulty is following them without ever searching.

**How to practise**

1. Set a timer for 35 minutes and talk out loud.
2. Run the example on paper. After each call, write the keys in order of last use.
3. Write a version that is correct and slow. Say which line does the searching.
4. List the three things you must do quickly: find a key, mark it as used, and name the oldest one.
5. For each data structure you know, ask which of the three it does without searching.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Keep the keys in order of last use. Which position does the victim always have? Which position does a key get when it is used? Now ask what makes moving a key from the middle to the end slow.

> [!HINT] Hint 2: the kind of tool you need
> One structure is not enough. You need one that finds a key without scanning, and one that keeps an order and lets you take an element out of the middle without shifting the rest. Let the first one tell you where the element is in the second one.

> [!HINT] Hint 3: almost the whole plan
> Use a hash map from key to the node of a doubly linked list, ordered from most to least recently used. On every use, unlink the node and put it back at the front. When a new key arrives and the cache is full, unlink the node at the back and delete its key from the map. Two permanent dummy nodes at the ends remove all the null checks.

**Check yourself before revealing the walkthrough**

- [ ] My class returns 1, −1, −1, 3, 4 on the example
- [ ] Replacing the value of a key in a full cache does not throw anything out
- [ ] Replacing a value counts as a use, and a failed `get` does not
- [ ] My cache works with capacity 1
- [ ] No call loops over the entries, and I can say why every line is O(1) on average

## 3. Interview script: understand the problem (≈4 min)

**Me:** A map with a size limit. Before anything else, what exactly counts as a "use"? Reading does, I assume.

**Interviewer:** A successful `get` is a use, and so is a `put`.

**Me:** Including a `put` that only replaces the value of a key that is already there?

**Interviewer:** Yes.

**Me:** And in that case the number of keys doesn't change, so nothing is evicted, even if the cache is full.

**Interviewer:** Right.

**Me:** A `get` for a missing key returns −1. Values can't be negative, so −1 is never a real value. Does such a miss change the order in any way?

**Interviewer:** No. The key isn't there, so there is nothing to mark.

**Me:** Let me run a small case with capacity 2. Put 1, put 2. Order of last use, oldest first: 1, 2. Get 1: now it's 2, 1. Put 3: it's full, so 2 goes, and I have 1, 3. The point is that a read in the middle changed the victim. Insertion order is not enough.

**Interviewer:** Good. And I want O(1) on average for both.

**Me:** So three jobs, each in constant time: find a key, move it to the "newest" position, and find the oldest one. I'll start with something correct and see which of the three hurts.

### Given constraints

| Constraint | How it shapes the solution |
|---|---|
| `get` and `put` in O(1) average time | No scan over the entries and no O(log c) structure in the final answer. "Average" allows a hash map. |
| 1 ≤ capacity ≤ 3000 | The cache is never of size 0, so a key can always be stored. Capacity 1 is allowed, and then every new key replaces the old one. |
| At most 2 · 10^5 calls | A scan of 3000 entries on every call is up to 6 · 10^8 steps: several seconds by a rough guide of 10^8 simple steps per second. |
| 0 ≤ key ≤ 10^4 | Keys fit in an `int`. An array of 10^4 + 1 slots could even replace the hash map here. |
| 0 ≤ value ≤ 10^5 | Values are never negative, so `-1` always means "not found". |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| A successful `get` is a use | Reading changes the structure. `get` is not a read-only method. |
| Replacing a value is a use and evicts nothing | `put` must look for the key before it looks at the size. |
| A failed `get` changes nothing | Return at once. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| Only one thread uses the cache | Since `get` changes the order, two threads would need a lock even for reading. |
| Hash map operations are O(1) on average | The statement asks for average time, so this is the intended reading. |

### Edge cases I will keep in mind

- Capacity 1: each new key evicts the previous one.
- A `put` on an existing key while the cache is full: no eviction.
- A `put` on an existing key makes it the most recent, so a different key is evicted next.
- A `get` that misses: the order stays the same.
- Using the key that is already the most recent.
- A key that was evicted and comes back with a new value.
- Key 0 and value 0, which must not be confused with "missing".
- A cache that never fills up.

## 4. Think out loud: from first idea to best solution

Throughout, **c** is the capacity, so at most c keys are stored, and **q** is the number of calls (q ≤ 2 · 10^5).

### Approach 1: One list in order of use, scanned on every call (breaks the O(1) rule)

#### What I say out loud

> "I'll store exactly what I drew on paper: a list of key–value pairs, oldest use first. To use a key, I search for it, take it out, and append it at the end. To evict, I remove the first element. It follows the definition, and it's O(c) per call."

#### Intuition

If the list is always in order of last use, nobody has to compute the victim. It is the first element. All the work goes into keeping the order.

```text
get(1), capacity 2

 before    [ (1,1) | (2,2) ]
              ^ found by scanning
 take out  [ (2,2) ]            everything behind it moves one place left
 append    [ (2,2) | (1,1) ]
              ^ the next victim is always at index 0
```

Notice that using a key changes the order of the whole list, although only one key was touched.

#### Algorithm

1. `get(key)`: scan for the key. If it is missing, return −1. Otherwise remove the pair, append it, and return its value.
2. `put(key, value)`: scan for the key.
   - If it is there, remove the old pair.
   - Otherwise, if the list has `capacity` pairs, remove the first one.
   - Append the new pair.

#### Why it is correct

**Invariant:** the list holds exactly the cached pairs, ordered by last use, oldest first.

- A use moves one pair to the end. It now has the latest use, and the others keep their relative order.
- An eviction removes index 0, which is the pair with the oldest use.
- A miss changes nothing.

#### Dry run

The example, capacity 2. The list is shown from index 0 on.

| Call | What happens | List afterwards | Returns |
|---|---|---|---|
| `put(1, 1)` | not found, room left: append | (1,1) | |
| `put(2, 2)` | not found, room left: append | (1,1) (2,2) | |
| `get(1)` | found at index 0: move to the end | (2,2) (1,1) | 1 |
| `put(3, 3)` | not found, full: remove index 0, which is key 2 | (1,1) (3,3) | |
| `get(2)` | not found | (1,1) (3,3) | −1 |
| `put(4, 4)` | not found, full: remove index 0, which is key 1 | (3,3) (4,4) | |
| `get(1)` | not found | (3,3) (4,4) | −1 |
| `get(3)` | found at index 0: move to the end | (4,4) (3,3) | 3 |
| `get(4)` | found at index 0: move to the end | (3,3) (4,4) | 4 |

#### Java code

```java title="Approach 1: one list in order of use (O(c) per call)"
import java.util.ArrayList;
import java.util.List;

class LRUCache {
    private final int capacity;
    private final List<int[]> entries = new ArrayList<>(); // {key, value}, least recently used first

    public LRUCache(int capacity) {
        this.capacity = capacity;
    }

    public int get(int key) {
        int i = scanForKey(key);
        if (i == -1) {
            return -1;
        }
        int[] entry = entries.remove(i);   // everything after i shifts one place left
        entries.add(entry);                // the last place means "used most recently"
        return entry[1];
    }

    public void put(int key, int value) {
        int i = scanForKey(key);
        if (i != -1) {
            entries.remove(i);             // the old version of this key goes away
        } else if (entries.size() == capacity) {
            entries.remove(0);             // full and the key is new: drop the oldest use
        }
        entries.add(new int[] {key, value});
    }

    /** The index of key in the list, or -1. */
    private int scanForKey(int key) {
        for (int i = 0; i < entries.size(); i++) {
            if (entries.get(i)[0] == key) {
                return i;
            }
        }
        return -1;
    }
}
```

#### Time complexity

**O(c)** for `get` and for `put`. The scan looks at up to c pairs, and `ArrayList.remove(i)` shifts every pair after index i. Over all calls that is O(q · c): up to 2 · 10^5 · 3000 = 6 · 10^8 pairs looked at. By the rough guide of 10^8 simple steps per second, that is several seconds.

#### Space complexity

**O(c)**: one small array per stored key, and the list.

#### The bridge to the next approach

> "Where does the time go? First, into finding the key, in every single call. Finding something by key without a scan is what a hash map does. But a hash map has no order, so I'd lose 'the first one is the oldest'. Can I write down the age of each key in some other way? Yes: a clock that goes up by one on each use, and each entry remembers the time of its last use."

### Approach 2: Hash map with timestamps, scan on eviction (breaks the O(1) rule)

#### What I say out loud

> "A map from key to value and time of last use. `get` becomes a lookup and one assignment: O(1) on average. The order is no longer stored. It can be recovered from the times, and I need it only when I evict. Then I scan for the smallest time. So `get` is fine, and `put` is O(c) when it evicts."

#### Intuition

Moving an element in a list was expensive because the position *was* the age. If the age is a number inside the entry, then marking a use changes one number, and nothing has to move.

```text
get(1): only one number changes

 key    value  last use            key    value  last use
  1       1       1        ==>      1       1       3
  2       2       2                 2       2       2   <- smallest time:
                                                           the next victim
```

Notice what got worse: the victim used to be at a known place. Now it has to be searched for.

#### Algorithm

1. Keep `clock`, starting at 0. Each use does `++clock` and stores the result in the entry.
2. `get(key)`: look the key up. If it is there, update its time and return its value. Otherwise return −1.
3. `put(key, value)`: if the key is new and the map is full, scan all entries and remove the one with the smallest time. Then store the value with a new time.

#### Why it is correct

- Every use gets a larger time than all uses before it, so all times are different. The entry with the smallest time is the one whose last use is the oldest.
- The scan looks at every entry, so it cannot miss that one.
- The size is checked only for a new key, so replacing a value evicts nothing.

#### Dry run

Each entry is written `key: value @ time`.

| Call | clock | Entries afterwards | What happened | Returns |
|---|---|---|---|---|
| `put(1, 1)` | 1 | 1: 1 @ 1 | new key | |
| `put(2, 2)` | 2 | 1: 1 @ 1, 2: 2 @ 2 | new key | |
| `get(1)` | 3 | 1: 1 @ 3, 2: 2 @ 2 | the time of 1 goes from 1 to 3 | 1 |
| `put(3, 3)` | 4 | 1: 1 @ 3, 3: 3 @ 4 | full: times 3 and 2, the smallest is key 2 | |
| `get(2)` | 4 | unchanged | missing | −1 |
| `put(4, 4)` | 5 | 3: 3 @ 4, 4: 4 @ 5 | full: times 3 and 4, the smallest is key 1 | |
| `get(1)` | 5 | unchanged | missing | −1 |
| `get(3)` | 6 | 3: 3 @ 6, 4: 4 @ 5 | the time of 3 goes from 4 to 6 | 3 |
| `get(4)` | 7 | 3: 3 @ 6, 4: 4 @ 7 | the time of 4 goes from 5 to 7 | 4 |

#### Java code

```java title="Approach 2: hash map with timestamps, scan to evict (O(c) per eviction)"
import java.util.HashMap;
import java.util.Map;

class LRUCache {
    private final int capacity;
    private final Map<Integer, int[]> entries = new HashMap<>(); // key -> {value, time of last use}
    private int clock = 0;

    public LRUCache(int capacity) {
        this.capacity = capacity;
    }

    public int get(int key) {
        int[] entry = entries.get(key);
        if (entry == null) {
            return -1;
        }
        entry[1] = ++clock;                // reading is a use
        return entry[0];
    }

    public void put(int key, int value) {
        if (!entries.containsKey(key) && entries.size() == capacity) {
            entries.remove(scanForOldest());
        }
        entries.put(key, new int[] {value, ++clock});
    }

    /** The key with the smallest time of last use; looks at every entry. */
    private int scanForOldest() {
        int oldestKey = -1;
        int oldestTime = Integer.MAX_VALUE;
        for (Map.Entry<Integer, int[]> e : entries.entrySet()) {
            if (e.getValue()[1] < oldestTime) {
                oldestTime = e.getValue()[1];
                oldestKey = e.getKey();
            }
        }
        return oldestKey;
    }
}
```

`clock` is at most 2 · 10^5 here, so an `int` is enough. A cache that runs for years would use a `long`.

#### Time complexity

- `get`: **O(1) expected**, one lookup, assuming hash codes spread well.
- `put`: **O(1) expected** without an eviction, **O(c)** with one, because the scan visits all c entries.

If every call is a `put` of a new key, the total is again up to about 6 · 10^8 entries visited. This version is good when evictions are rare. The problem asks for O(1) in every `put`.

#### Space complexity

**O(c)**: one entry with two numbers per key.

#### The bridge to the next approach

> "Now one operation is left that searches: 'give me the smallest time'. I ask that question again and again about a set that changes a little each time. A structure that stays sorted answers it without a scan. A balanced tree with the time as its key can do it: smallest entry in O(log c), and I can also delete the old time of a key when it is used. A heap would find the smallest too, but Java's `PriorityQueue` cannot remove an arbitrary element without searching for it."

### Approach 3: Hash map plus a tree ordered by time (O(log c), still not O(1))

#### What I say out loud

> "I keep the map and add a `TreeMap` from time of last use to key. When a key is used, I delete its old time from the tree and insert the new one. The victim is the first entry of the tree. Every call is O(log c). No scan is left, but it isn't O(1) yet."

#### Intuition

The tree is a timeline of last uses with exactly one mark per key. A use moves that key's mark to the right end. The leftmost mark is the victim.

```text
get(1)

 before    time:  1     2                 after   time:        2     3
           key:   1     2                         key:         2     1
                  ^ oldest                                     ^ oldest
```

Notice that the mark at time 1 is gone. If it stayed, key 1 would be listed twice, and the old mark would get it evicted.

#### Algorithm

1. `entries`: key → {value, time}. `keyByTime`: time → key, sorted.
2. Using a key: remove its old time from `keyByTime`, take a new time, store it in both structures.
3. `put` of a new key into a full cache: remove the first entry of `keyByTime`, and remove its key from `entries`.

#### Why it is correct

**Invariant:** `keyByTime` holds exactly one pair (time, key) for each cached key, and the time is that key's last use.

- A use replaces one pair. An insertion adds one, an eviction removes one from both structures.
- Times are all different, so no pair overwrites another.
- So the first pair belongs to the key with the oldest last use.

#### Dry run

| Call | `keyByTime` afterwards | What happened | Returns |
|---|---|---|---|
| `put(1, 1)` | 1→1 | | |
| `put(2, 2)` | 1→1, 2→2 | | |
| `get(1)` | 2→2, 3→1 | time 1 removed, time 3 added for key 1 | 1 |
| `put(3, 3)` | 3→1, 4→3 | full: the first pair 2→2 goes, so key 2 is evicted | |
| `get(2)` | 3→1, 4→3 | missing | −1 |
| `put(4, 4)` | 4→3, 5→4 | full: the first pair 3→1 goes, so key 1 is evicted | |
| `get(1)` | 4→3, 5→4 | missing | −1 |
| `get(3)` | 5→4, 6→3 | time 4 removed, time 6 added for key 3 | 3 |
| `get(4)` | 6→3, 7→4 | time 5 removed, time 7 added for key 4 | 4 |

#### Java code

```java title="Approach 3: hash map plus a tree ordered by time (O(log c) per call)"
import java.util.HashMap;
import java.util.Map;
import java.util.TreeMap;

class LRUCache {
    private final int capacity;
    private final Map<Integer, int[]> entries = new HashMap<>();       // key -> {value, time of last use}
    private final TreeMap<Integer, Integer> keyByTime = new TreeMap<>(); // time of last use -> key
    private int clock = 0;

    public LRUCache(int capacity) {
        this.capacity = capacity;
    }

    public int get(int key) {
        int[] entry = entries.get(key);
        if (entry == null) {
            return -1;
        }
        touch(key, entry);
        return entry[0];
    }

    public void put(int key, int value) {
        int[] entry = entries.get(key);
        if (entry != null) {
            entry[0] = value;
            touch(key, entry);
            return;
        }
        if (entries.size() == capacity) {
            int oldestKey = keyByTime.pollFirstEntry().getValue(); // smallest time
            entries.remove(oldestKey);
        }
        entries.put(key, new int[] {value, ++clock});
        keyByTime.put(clock, key);
    }

    /** Gives an existing entry a new time in both structures. */
    private void touch(int key, int[] entry) {
        keyByTime.remove(entry[1]);        // the old time must go, or key is listed twice
        entry[1] = ++clock;
        keyByTime.put(clock, key);
    }
}
```

#### Time complexity

**O(log c)** per call: at most three expected O(1) map operations, and at most two operations on a [[c1-treemap|red-black tree]] with at most c nodes. For c = 3000 that is about 12 levels. In total that is a few million steps, so it would run fast here. It misses the stated O(1).

#### Space complexity

**O(c)**: one map entry and one tree node per key.

#### The bridge to the next approach

> "Look at how I use the tree. I insert only at the right end, because the new time is always the largest. I read only the left end. And I delete from the middle, where I know exactly which element I want. A sorted tree can insert *anywhere*, and I never need that. The order builds itself, because uses happen in order of time."

> "So a plain sequence is enough, like the list in Approach 1. Its problem was the array: finding the element, and shifting the rest. A linked list doesn't shift. To remove a node I must reach the node before it, so each node should know both neighbours. And to find the node without walking, the hash map can store a reference to it."

### Approach 4: Hash map plus doubly linked list (recommended)

#### What I say out loud

> "Two structures over the same nodes. A doubly linked list keeps the entries in order of use, most recent at the front. A hash map takes me from a key to its node. On a use, I unlink the node and put it back at the front. On an eviction, I take the node at the back, unlink it, and delete its key from the map. For that, the node has to store its key."

> "I add two dummy nodes, head and tail, that are never removed. Then every real node always has two neighbours, and there are no special cases for an empty list or for the ends."

#### Intuition

A **doubly linked list** is a chain in which each node points to the next one and to the previous one. Removing a node means making its two neighbours point at each other. Nothing else moves, so the cost does not depend on the length. The [[a4-singly-linked-lists|linked list lesson]] covers this in detail.

The one thing a linked list is bad at is finding a node. The map does that part. After `put(3, 3)` in the example, the structure looks like this:

```mermaid title="After put(3, 3): the map points at the list's own nodes"
flowchart LR
    M1["map entry 1"] -.-> N1
    M3["map entry 3"] -.-> N3
    H["head (dummy)"] <--> N3["key 3, value 3<br/>most recent"]
    N3 <--> N1["key 1, value 1<br/>least recent"]
    N1 <--> T["tail (dummy)"]
```

Notice that the map does not hold copies. It holds references to the same nodes that form the list, so a lookup lands in the middle of the chain at once.

The dummy nodes are called **sentinels**. `head.next` is the most recently used entry, and `tail.prev` is the least recently used one.

#### Algorithm

Two small helpers do all the pointer work:

- `unlink(node)`: the node's left neighbour points past it to the right, and its right neighbour points past it to the left.
- `addFirst(node)`: place the node between `head` and the current first node.

Then:

1. `get(key)`: look up the node. If there is none, return −1. Otherwise `unlink`, `addFirst`, and return its value.
2. `put(key, value)`:
   - if the key is known: change the value, `unlink`, `addFirst`, done;
   - if the map is full: take `tail.prev`, `unlink` it, remove its key from the map;
   - create a node, put it in the map, `addFirst`.

Here is `get(1)` from the example, link by link. H and T are the sentinels. The two rows show the two directions, because each direction changes on its own.

```text
start             next:  H -> 2 -> 1 -> T
                  prev:  H <- 2 <- 1 <- T

unlink(1)
 node.prev.next = node.next
                  next:  H -> 2 -> T            (1 -> T still set)
                  prev:  H <- 2 <- 1 <- T

 node.next.prev = node.prev
                  next:  H -> 2 -> T
                  prev:  H <- 2 <- T            no list node points at 1
```

Notice that node 1 still remembers its old neighbours, 2 and T. That does no harm, because `addFirst` overwrites both. The map still points at node 1, so it is not lost.

```text
addFirst(1)
 node.prev = head
 node.next = head.next
                  next:  H -> 2 -> T            1 -> 2
                  prev:  H <- 2 <- T            H <- 1

 head.next.prev = node            (head.next is still 2)
                  next:  H -> 2 -> T            1 -> 2
                  prev:  H <- 1 <- 2 <- T

 head.next = node
                  next:  H -> 1 -> 2 -> T
                  prev:  H <- 1 <- 2 <- T       both rows agree again
```

Notice the order of the last two lines. The old first node is reachable only through `head.next`, so `head.next` must change last.

An eviction uses the same `unlink`. This is `put(3, 3)` on the full cache:

```text
full              H <-> 1 <-> 2 <-> T           map keys {1, 2}
                              ^ tail.prev: the victim

unlink(2)         H <-> 1 <-> T                 map keys {1, 2}
map.remove(2)     H <-> 1 <-> T                 map keys {1}
addFirst(3)       H <-> 3 <-> 1 <-> T           map keys {1, 3}
```

Notice the second line: for a moment the map still knows a key that the list has lost. An eviction is done only when both are updated.

#### Why it is correct

**Invariant (between calls):**

1. The map and the list hold the same nodes: one for each cached key.
2. From `head` to `tail`, the nodes are in order of last use, most recent first.
3. For each real node n, `n.prev.next == n` and `n.next.prev == n`.

Each operation keeps it:

- **A use** takes one node out and puts it at the front. It has the latest use, and the others keep their order.
- **An insertion** adds a node at the front and an entry in the map.
- **An eviction** removes the same key from both. It takes `tail.prev`, which by part 2 is the least recently used. The capacity is at least 1, so a full cache has at least one real node, and `tail.prev` is never `head`.
- **A miss** changes nothing.

So `get` returns the value last stored under the key, or −1 if the key was evicted or never stored, and the victim is always the right one.

**The 25-second version to say to the interviewer:**

> "The list is always in order of last use, because each use moves that node to the front and touches nothing else. So the back is the least recently used key. The map gives me the node in O(1) on average, and unlinking needs only the node's two neighbours. An eviction removes the node from the list and its key from the map, so the two never disagree."

#### Dry run

| Call | What happens | List, most recent first | Map keys | Returns |
|---|---|---|---|---|
| `put(1, 1)` | new key, added at the front | 1 | 1 | |
| `put(2, 2)` | new key, added at the front | 2, 1 | 1, 2 | |
| `get(1)` | found: 1 moves to the front | 1, 2 | 1, 2 | 1 |
| `put(3, 3)` | full: `tail.prev` is 2, evict it; add 3 | 3, 1 | 1, 3 | |
| `get(2)` | not in the map | 3, 1 | 1, 3 | −1 |
| `put(4, 4)` | full: `tail.prev` is 1, evict it; add 4 | 4, 3 | 3, 4 | |
| `get(1)` | not in the map | 4, 3 | 3, 4 | −1 |
| `get(3)` | found: 3 moves to the front | 3, 4 | 3, 4 | 3 |
| `get(4)` | found: 4 moves to the front | 4, 3 | 3, 4 | 4 |

#### Java code

```java title="Approach 4: hash map plus doubly linked list (recommended)"
import java.util.HashMap;
import java.util.Map;

class LRUCache {
    private static class Node {
        final int key;                     // needed to clean up the map on eviction
        int value;
        Node prev;
        Node next;

        Node(int key, int value) {
            this.key = key;
            this.value = value;
        }
    }

    private final int capacity;
    private final Map<Integer, Node> map = new HashMap<>();
    private final Node head = new Node(-1, -1); // sentinel: head.next is the most recently used
    private final Node tail = new Node(-1, -1); // sentinel: tail.prev is the least recently used

    public LRUCache(int capacity) {
        this.capacity = capacity;
        head.next = tail;
        tail.prev = head;
    }

    public int get(int key) {
        Node node = map.get(key);
        if (node == null) {
            return -1;
        }
        unlink(node);
        addFirst(node);                    // reading is a use
        return node.value;
    }

    public void put(int key, int value) {
        Node node = map.get(key);
        if (node != null) {                // known key: new value, counts as a use, no eviction
            node.value = value;
            unlink(node);
            addFirst(node);
            return;
        }
        if (map.size() == capacity) {      // new key and full: make room first
            Node oldest = tail.prev;
            unlink(oldest);
            map.remove(oldest.key);
        }
        Node fresh = new Node(key, value);
        map.put(key, fresh);
        addFirst(fresh);
    }

    /** Takes node out of the list; its two neighbours now point at each other. */
    private void unlink(Node node) {
        node.prev.next = node.next;
        node.next.prev = node.prev;
    }

    /** Puts node between head and the node that was first. */
    private void addFirst(Node node) {
        node.prev = head;
        node.next = head.next;
        head.next.prev = node;             // the old first node, reached before head.next changes
        head.next = node;
    }
}
```

#### Time complexity

**O(1) expected** per call. There is no loop in the code. `get` does one map lookup and six link assignments. `put` does at most one lookup, one removal and one insertion in the map, plus at most six link assignments.

The link work is O(1) in the strict worst case. "Expected" comes from the hash map, assuming hash codes spread well. A `put` can also trigger a resize of the map's table, which is spread over the insertions that filled it.

#### Space complexity

**O(c)**: one node and one map entry per key, plus two sentinels. A cache must store its c entries, so this is optimal up to the constant.

#### The bridge to the next approach

> "This meets the requirement, and I'd stop here. One remark: 'a hash map whose entries are also linked in order' already exists in Java. It's `LinkedHashMap`. Let me show what the same cache looks like with it, and when I'd use it."

### Alternative: `LinkedHashMap` in access order

#### What I say out loud

> "In production code I would not write the links myself. `LinkedHashMap` has a constructor flag for access order, and a hook that decides after each insertion whether the oldest entry should go. In an interview I'd mention it and ask: 'May I use it, or do you want to see the list?' Usually the list is the point of the question."

#### Intuition

`LinkedHashMap` is a hash map whose entries also form a doubly linked list. By default the list is in insertion order. With `accessOrder = true`, each `get` or `put` of an existing key moves its entry to the end. So it is Approach 4 seen in a mirror: the oldest entry comes first.

```text
get(1)       before   1 = 2        oldest ... newest
             after    2 = 1        the used entry went to the end

put(3, 3)    insert   2 = 1 = 3    size 3 > capacity 2
             evict    1 = 3        the eldest entry was the first one
```

Notice that it inserts first and evicts second, so it holds c + 1 entries for a moment. For LRU, both orders give the same result, because the new key is the most recent and can never be the victim.

#### Algorithm

1. Create the map with `accessOrder = true`.
2. Override `removeEldestEntry` to return `size() > capacity`.
3. `get` and `put` call the map.

#### Why it is correct

The documentation of `LinkedHashMap` promises both facts we need. In access order, the iteration goes from least to most recently accessed. And `removeEldestEntry` is called after a new entry was inserted, with the eldest entry as its argument. If it returns `true`, that entry is removed. A `get` of a missing key is not an access of any entry.

#### Dry run

| Call | Internal order, oldest first | What happened | Returns |
|---|---|---|---|
| `put(1, 1)` | 1 | size 1 > 2 is false | |
| `put(2, 2)` | 1, 2 | size 2 > 2 is false | |
| `get(1)` | 2, 1 | 1 goes to the end | 1 |
| `put(3, 3)` | 1, 3 | size 3 > 2: the eldest, 2, is removed | |
| `get(2)` | 1, 3 | `null` becomes −1 | −1 |
| `put(4, 4)` | 3, 4 | size 3 > 2: the eldest, 1, is removed | |
| `get(1)` | 3, 4 | `null` becomes −1 | −1 |
| `get(3)` | 4, 3 | 3 goes to the end | 3 |
| `get(4)` | 3, 4 | 4 goes to the end | 4 |

#### Java code

```java title="Alternative: LinkedHashMap in access order"
import java.util.LinkedHashMap;
import java.util.Map;

class LRUCache {
    private final Map<Integer, Integer> map;

    public LRUCache(int capacity) {
        // true = access order: get and put move the entry to the end of the internal list
        map = new LinkedHashMap<>(16, 0.75f, true) {
            private static final long serialVersionUID = 1L;

            @Override
            protected boolean removeEldestEntry(Map.Entry<Integer, Integer> eldest) {
                return size() > capacity;  // asked after each insertion of a new key
            }
        };
    }

    public int get(int key) {
        Integer value = map.get(key);      // moves the entry to the end if it exists
        return value == null ? -1 : value;
    }

    public void put(int key, int value) {
        map.put(key, value);
    }
}
```

#### Time complexity

**O(1) expected** per call: one hash map operation, plus a constant number of link changes inside the class.

#### Space complexity

**O(c)**, with at most one entry more than the capacity during a `put`.

**When an interviewer accepts it.** If the cache is a small part of a larger question, use it. If "design an LRU cache" *is* the question, the interviewer usually wants to see how you connect a map and a list, and this version hides exactly that. Offer it in one sentence, then write Approach 4 unless they say otherwise.

## 5. Comparison table

c = capacity, the largest number of stored keys.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. List in order of use | O(c) per call | O(c) per call | O(c) |
| 2. Map with timestamps | `get` O(1); `put` O(c) when it evicts | O(c) with heavy collisions or an eviction | O(c) |
| 3. Map plus tree by time | O(log c) per call | O(log c) for the tree, plus the map's worst case | O(c) |
| 4. Map plus doubly linked list | O(1) per call | links O(1), plus the map's worst case | O(c) |
| Alt. `LinkedHashMap` | O(1) per call | links O(1), plus the map's worst case | O(c) |

The map's worst case is a lookup in which many keys share a bucket, or an insertion that resizes the table. Current Java versions turn a crowded bucket into a balanced tree, which limits a lookup to about O(log c) for `Integer` keys. That is a detail of the implementation, not a promise of `HashMap`.

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. List in order of use | Mirrors the definition; hard to get wrong | Scans and shifts on every call | As a reference for tests |
| 2. Map with timestamps | Very short; `get` is already O(1) | Each eviction scans everything | Small capacity, or evictions are rare |
| 3. Map plus tree | No scans, no manual links | O(log c); two structures to keep in step | When the order is not "latest use last", for example expiry times |
| 4. Map plus list | O(1); every step is visible | Link code must be right in both directions | The interview answer |
| Alt. `LinkedHashMap` | A few lines, tested library code | Hides the idea being asked about | Production code with one thread, or if the interviewer agrees |

## 6. Which solution to give, and when to stop optimizing

Give **Approach 4**. Mention Approach 1 or 2 in two sentences as the baseline, name what is slow, and go to the map plus list. You do not need to code the tree. Saying "a tree gives O(log c), but the order builds itself, so a list is enough" shows the same insight.

It is optimal: every call must do at least constant work, and this does constant expected work with O(c) memory for c entries.

Stop there. Replacing the `HashMap` with an array indexed by key works for keys up to 10^4 and removes the word "expected". It is a fair remark, not something to build unless asked.

## 7. Interview script: code it and test it

### What I say while coding

> "First the node: key, value, prev, next. The key is there because on eviction I start from the list and need to find the map entry."

> "Two sentinels, linked to each other in the constructor. Convention: most recent after `head`, least recent before `tail`. I'll write that down as a comment so I don't mix up the ends."

> "Then the two helpers, `unlink` and `addFirst`. All pointer changes live here. In `addFirst`, I set the new node's own links first, then the old first node's `prev`, and `head.next` last."

> "`get`: look up, return −1 if missing, otherwise move to the front."

> "`put`: known key first, because then nothing is evicted. After that, evict if the map is full. Then insert."

### Testing out loud

The lists are written most recent first.

**The example (capacity 2):** after `put 1`, `put 2`, `get 1` the list is 1, 2. `put 3` evicts 2: list 3, 1. `get 2` is −1. `put 4` evicts 1: list 4, 3. `get 1` is −1, `get 3` is 3, `get 4` is 4. That matches.

**Capacity 1:** `put(1, 10)`: list 1. `put(2, 20)`: full, `tail.prev` is 1, evicted; list 2. `get(1)` is −1, `get(2)` is 20. In between, the list was empty and `head.next` was `tail`. The sentinels handled that without a special case.

**Replacing a value in a full cache:** `put(1, 1)`, `put(2, 2)`, `put(2, 20)`: key 2 is known, so nothing is evicted; list 2, 1. `get(1)` is 1 and `get(2)` is 20.

**Replacing counts as a use:** `put(1, 1)`, `put(2, 2)`, `put(1, 10)`: list 1, 2. `put(3, 3)` evicts 2, not 1: list 3, 1. `get(2)` is −1, `get(1)` is 10, `get(3)` is 3.

**A miss changes nothing:** `put(1, 1)`, `put(2, 2)`, `get(9)` is −1, and the list is still 2, 1. `put(3, 3)` evicts 1. `get(1)` is −1, `get(2)` is 2.

**Using the most recent key again:** `put(1, 1)`, `put(2, 2)`, `get(2)` twice: it is unlinked and put back in the same place; list 2, 1 each time. `put(3, 3)` evicts 1. `get(1)` is −1, `get(2)` is 2.

**An evicted key comes back:** `put(1, 1)`, `put(2, 2)`, `put(3, 3)` evicts 1: list 3, 2. `put(1, 100)` is a new key again and evicts 2: list 1, 3. `get(2)` is −1, `get(1)` is 100, `get(3)` is 3.

**Key 0 and value 0 (capacity 1):** `get(0)` on the empty cache is −1. `put(0, 0)`, `get(0)` is 0, not −1, because I test the *node* for `null` and not the value. `put(5, 5)` evicts key 0, and `get(0)` is −1.

**Never full (capacity 3):** `put(1, 1)`, `put(2, 2)`, `get(1)` is 1, `get(2)` is 2, `get(3)` is −1. No eviction ever runs.

## 8. Time plan for the interview

For a 45-minute interview with this as the main question:

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 4 min | What counts as a use; replacing a value; a miss |
| Baseline | 3 min | List or timestamps; name the operation that scans |
| Design | 7 min | Map plus list; draw it; sentinels; why the node stores its key |
| Code | 13 min | Node, sentinels, two helpers, `get`, `put` |
| Test | 6 min | The example, capacity 1, replacing a value when full |
| Challenges and follow-ups | 10 min | `LinkedHashMap`, threads, expiry |
| Buffer | 2 min | Fix what the tests found |

Put the time into the drawing. With the picture in front of you, the helpers are four assignments and two assignments.

**If you are stuck on the design:** write the three jobs in a column (find, mark as used, find the oldest) and the structures you know in a row. Fill in the costs. The hash map lacks the last one and the linked list lacks the first one, and the table shows that they complete each other.

**If the pointer code goes wrong:** do not stare at it. Draw three nodes, write `prev` and `next` for each one, and execute your lines one by one. **If time is short,** write `get` and `put` first with calls to `unlink` and `addFirst`, and fill in the helpers after that. The interviewer can already see the design.

## 9. Interviewer challenges

### About the design

#### Why a doubly linked list? Would a singly linked list do?

**What they are testing:** whether you know what `prev` is for.

**How to reason:** ask which link has to change when a node in the middle leaves.

**What I say:** "To take a node out, the node *before* it must point past it. In a singly linked list I can't reach that node from the one I hold, so I'd have to walk from the head, O(c). With `prev` it's one step."

**Nuance:** there is a way with single links: the map stores, for each key, the node *before* its node. Then a removal is O(1), but each move also changes the predecessor of one or two other keys, so their map entries must be updated as well. It saves one reference per node and is much easier to get wrong.

#### Why does the node store the key, when the map already has it?

**What they are testing:** whether you have thought through the eviction.

**How to reason:** follow the direction of each step. `get` goes from key to node. Eviction goes the other way.

**What I say:** "On eviction I start at the back of the list and hold a node. I have to delete its map entry, and for that I need its key. Without the key in the node, I'd have to search the map for the entry that points to this node."

**Nuance:** if the map entry stays, two things break. A `get` finds the evicted node and returns an old value, and `map.size()` keeps growing, so the test for "full" is wrong from then on.

#### Could you use an ordinary queue and skip the linked list?

**What they are testing:** whether you can weigh a simpler idea fairly.

**How to reason:** a queue can only add at one end and remove at the other. What happens to the old position of a key that is used again?

**What I say:** "Yes, with stale entries. Each use appends a pair (key, time) and stores the time in the map. To evict, I pop from the front until I find a pair whose time is still the current one for its key. Each pair is added once and removed at most once, so it's O(1) amortized. The catch is memory: if every call is a hit, nothing is popped, and the queue grows with the number of calls, not with the capacity."

**Nuance:** you can rebuild the queue whenever it exceeds, for example, twice the capacity. That keeps the memory at O(c) and the time amortized O(1), but a single call can then take O(c). The linked list has neither problem.

### About complexity and the library

#### Is it really O(1)?

**What they are testing:** precision.

**How to reason:** separate the list from the map.

**What I say:** "The list operations are a fixed number of assignments, so O(1) in the worst case. The map is O(1) on average, assuming the hash codes spread well. The statement asks for average time, so this fits. An occasional `put` also resizes the table; averaged over the insertions, that is still constant."

**Nuance:** the capacity is known, so I could give the `HashMap` a large enough initial size, and it would never resize. With keys up to 10^4, an array of nodes would avoid hashing altogether.

#### Why not use `LinkedHashMap`?

**What they are testing:** whether you know your library, and whether you can do without it.

**How to reason:** be open about both sides.

**What I say:** "In production I would. It's the same design: access order through the constructor flag, and `removeEldestEntry` for the eviction. Here I wrote it by hand to show how it works. If you prefer the short version, it's a few lines."

**Nuance:** the flag matters. Without `accessOrder = true` the order is insertion order, and the cache evicts the key that was inserted first. On the example, `get(2)` after `put(3, 3)` then returns 2 instead of −1.

## 10. Follow-up questions the interviewer might ask

**"Make it safe for several threads."**
`get` changes the list, so it needs the lock too, and a read–write lock does not help. The simplest correct version puts one lock around both methods: still O(1) work per call, but the calls run one after the other. To reduce waiting, split the cache into several smaller ones by the hash of the key, each with its own lock. The order is then exact only within each part. Libraries such as Caffeine record the accesses in buffers and update the order in batches.

**"Entries should expire after some time."**
Store the expiry time in the node. In `get`, if the entry has expired, unlink it, remove it from the map and return −1: O(1). Expired entries that nobody reads stay until they are evicted. If they must go early, and all entries live equally long, keep a second list in order of writing and clean it from the old end: O(1) amortized. With different lifetimes, use a [[a7-min-heap|min-heap]] by expiry time: O(log c).

**"Entries have different sizes, and the limit is a total size in bytes."**
Keep the sum of the sizes. On a `put`, evict from the back in a *loop* until the new entry fits. One call may evict many entries, but each entry is evicted at most once, so it is O(1) amortized. Decide what happens to an entry larger than the whole cache. Not storing it is the usual choice.

**"Add `remove(key)`."**
Look the node up, unlink it, remove it from the map: O(1) expected. Both helpers exist already. This is another advantage over the queue with stale entries.

**"Evict the least *frequently* used key."**
Then a use changes a count, and the order within equal counts is by recency. Keep one list of this kind per count. That is [[nc-lfu-cache|LFU Cache]], still O(1) expected per call.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Confusing "inserted first" with "used least recently".** That is a FIFO cache. The two differ as soon as an old key is read.
- **Believing that `get` only reads.** It changes the order. This matters for correctness, and again when threads come up.
- **Calling a tree or a heap O(1).** They are O(log c). They would pass here, but the statement asks for more.

### Implementation mistakes

Each wrong result below comes from making that change in Approach 4 and running it. "The example" is the one from section 1.

> [!MISTAKE] Evicting from the list but not from the map
> Without `map.remove(oldest.key)`, `get(2)` after `put(3, 3)` returns 2 instead of −1. The map still leads to the evicted node, and the size test `map.size() == capacity` never holds again, so nothing is evicted from then on.

> [!MISTAKE] Not moving the node in `get`
> The example returns 2 instead of −1 for `get(2)`: key 1 kept its old position and was evicted in place of key 2.

> [!MISTAKE] Not moving the node when `put` replaces a value
> Capacity 2: `put(1, 1)`, `put(2, 2)`, `put(1, 10)`, `put(3, 3)`, `get(1)` returns −1 instead of 10.

> [!MISTAKE] Testing "is it full?" before "is the key known?"
> Capacity 2: `put(1, 1)`, `put(2, 2)`, `put(2, 20)` evicts key 1 although no room was needed. `get(1)` returns −1 instead of 1.

> [!MISTAKE] Setting `head.next` too early in `addFirst`
> If `head.next = node` comes before `node.next = head.next`, the node points to itself. In the example, `tail.prev` is never updated, so `put(3, 3)` tries to evict the head sentinel and throws a `NullPointerException`.

> [!MISTAKE] Fixing only one direction in `unlink`
> Without `node.next.prev = node.prev`, walking forward still looks right. But the eviction reads `tail.prev`, which is out of date: in the example, `put(3, 3)` evicts key 1, and `get(2)` returns 2 instead of −1.

- **Evicting `head.next`** when the most recent entry is at the front. In the example that throws out key 1 right after it was read.
- **Testing the value and not the node for "missing".** A stored value of 0 is a real value.

## 12. Pattern recognition

**The pattern:** two structures over the same nodes. A hash map finds an element, a linked list keeps the order, and the map stores references into the list. Each one covers what the other cannot do. The [[a4-lru-style|LRU lesson]] shows more designs of this kind.

**Signals in the problem statement:**

- Operations by key *and* an order that changes with each operation, all in O(1).
- "Least recently", "most recently", "oldest": the order is the order of events, so new elements always go to one end and no sorting is needed.
- An element has to leave the middle of a sequence, and you already know which one.

**Related problems in this list:**

- [[nc-lfu-cache|LFU Cache]]: the same map and list, with one list per use count.
- [[nc-maximum-frequency-stack|Maximum Frequency Stack]]: also groups elements by count and keeps the order of arrival inside each group.
- [[nc-design-hashmap|Design HashMap]]: the other half of this design, built by hand.
- [[nc-copy-list-with-random-pointer|Copy List with Random Pointer]]: a hash map whose values are references to list nodes.
- [[nc-min-stack|Min Stack]]: another class in which a second structure answers the question that the first one cannot answer quickly.

**Takeaway:** when no single structure does all the jobs in O(1), list the jobs, take one structure for each, and connect them with references.

## 13. 60-second revision card

**Key insight:** uses happen in time order, so the order of last use never needs sorting. Move a used node to the front, and the back is the victim. The map finds the node, `prev` and `next` let it leave in O(1).

**Invariant:** map and list hold the same nodes; from `head` to `tail` they go from most to least recently used.

**Complexity:** O(1) expected per call, O(c) space.

**Code skeleton:**

```java title="LRU cache, core"
import java.util.HashMap;
import java.util.Map;

class LRUCache {
    private static class Node {
        int key, value;
        Node prev, next;
        Node(int key, int value) { this.key = key; this.value = value; }
    }

    private final int capacity;
    private final Map<Integer, Node> map = new HashMap<>();
    private final Node head = new Node(-1, -1), tail = new Node(-1, -1); // newest ... oldest

    public LRUCache(int capacity) {
        this.capacity = capacity;
        head.next = tail;
        tail.prev = head;
    }

    public int get(int key) {
        Node node = map.get(key);
        if (node == null) return -1;
        unlink(node);
        addFirst(node);
        return node.value;
    }

    public void put(int key, int value) {
        Node node = map.get(key);
        if (node != null) {
            unlink(node);                      // known key: replaced below, nothing evicted
        } else if (map.size() == capacity) {
            map.remove(tail.prev.key);         // both halves of the eviction
            unlink(tail.prev);
        }
        Node fresh = new Node(key, value);
        map.put(key, fresh);
        addFirst(fresh);
    }

    private void unlink(Node node) {
        node.prev.next = node.next;
        node.next.prev = node.prev;
    }

    private void addFirst(Node node) {
        node.prev = head;
        node.next = head.next;
        head.next.prev = node;
        head.next = node;
    }
}
```

This compact version replaces the node of a known key by a new one, which saves a branch in `put`.

**Main traps:**

- Evict from both the list and the map. The node needs its key for that.
- `get` and a replacing `put` are uses.
- Look for the key before testing the size.
- In `addFirst`, change `head.next` last.

**What to say in one breath:** "A hash map from key to node, and a doubly linked list in order of use with sentinels at both ends. Every use moves the node to the front. When a new key arrives and the cache is full, I unlink the node before the tail and delete its key from the map. No loops, so O(1) on average."
