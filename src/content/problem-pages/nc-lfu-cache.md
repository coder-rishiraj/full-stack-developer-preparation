---
problemId: nc-lfu-cache
title: LFU Cache
source: neetcode
sourceUrl: https://leetcode.com/problems/lfu-cache/
difficulty: hard
patterns: [linked-list, hash-map, design]
relatedLessons: [a4-lru-style, a4-singly-linked-lists, a2-hashing, c1-treemap, a7-priority-queues, a1-custom-classes, a14-deriving-optimization]
companies: []
timeToSolve: 45
---

## 1. Problem restatement

Build a store of key–value pairs that can hold only a limited number of keys. When it is full and a new key arrives, the key that has been used the fewest times is thrown out. This rule is called **least frequently used**, or LFU. If several keys share the lowest number of uses, the one among them that has gone unused for the longest time is thrown out.

Write a class `LFUCache` with three members:

- `LFUCache(capacity)` creates an empty cache that may hold up to `capacity` keys.
- `get(key)` returns the key's value, or `-1` if the key is not in the cache.
- `put(key, value)` replaces the value if the key is there, and inserts the pair otherwise. If the cache is already full, one key is removed *before* the new one is inserted.

Each key has a use counter. It is 1 after the key is inserted, and it goes up by 1 with every successful `get` and every `put` on that key.

**Example** (the LeetCode example, capacity 2)

| Call | Returns | Use counts afterwards | Why |
|---|---|---|---|
| `put(1, 1)` | | 1 used once | |
| `put(2, 2)` | | 1 once, 2 once | The cache is full now |
| `get(1)` | `1` | 1 twice, 2 once | |
| `put(3, 3)` | | 1 twice, 3 once | 2 has the fewest uses: thrown out |
| `get(2)` | `-1` | unchanged | 2 is gone |
| `get(3)` | `3` | 1 twice, 3 twice | |
| `put(4, 4)` | | 3 twice, 4 once | A tie at two uses: 1 was used longer ago than 3 |
| `get(1)` | `-1` | unchanged | 1 is gone |
| `get(3)` | `3` | 3 three times, 4 once | |
| `get(4)` | `4` | 3 three times, 4 twice | |

The two evictions show the two halves of the rule. The first is decided by the counts, the second by the tie-break.

**What the problem statement guarantees**

- 1 ≤ capacity ≤ 10^4.
- 0 ≤ key ≤ 10^5 and 0 ≤ value ≤ 10^9.
- At most 2 · 10^5 calls to `get` and `put`.
- `get` and `put` must each run in O(1) average time.

## 2. Practice first: try it before reading on

If you have not solved this yourself, stop here. A correct slow version takes ten minutes. The problem is to name the victim without searching, although the numbers that decide it keep changing.

**How to practise**

1. Set a timer for 45 minutes and talk out loud.
2. Run the example on paper. After each call, group the keys by their use count.
3. Write a version that is correct and slow, and keep it. You will want to compare against it.
4. Watch the lowest count on paper. After each kind of call, by how much can it change?
5. Find the calls after which the lowest count goes *down*. What do they have in common?

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Put the keys into groups, one group per use count. Which group does the victim come from? Within that group, which key is it? How far does a key move when it is used?

> [!HINT] Hint 2: the kind of tool you need
> Within one group, the rule is "least recently used". So each group can be a small cache of its own that keeps its keys in order of last use and lets any key leave in O(1). A hash map leads from a count to its group, another one from a key to its entry.

> [!HINT] Hint 3: almost the whole plan
> Keep one doubly linked list per count, most recent first, and a variable with the smallest count in use. On a use, move the node from the list of its count to the front of the list for count + 1. If that emptied the list of the smallest count, add 1 to the variable. On an insertion into a full cache, first evict the last node of the smallest count's list. Then insert the new key with count 1 and set the variable to 1.

**Check yourself before revealing the walkthrough**

- [ ] My class returns 1, −1, 3, −1, 3, 4 on the example
- [ ] A `put` on an existing key raises its count and never evicts anything
- [ ] A new key cannot be thrown out by its own insertion
- [ ] With capacity 1, a new key replaces the old one, however often the old one was used
- [ ] I can explain why the smallest count never has to be searched for

## 3. Interview script: understand the problem (≈4 min)

**Me:** A cache that evicts by number of uses. Let me pin down the counter. It starts at 1 when the key is inserted, and both a successful `get` and a `put` on an existing key add 1?

**Interviewer:** Yes.

**Me:** If a key is evicted and later inserted again, does it get its old count back?

**Interviewer:** No. The count belongs to the cached entry. It starts again at 1.

**Me:** For ties, I evict the least recently used among the keys with the lowest count. "Recently used" counts the same events: insertion, `get`, and replacing `put`?

**Interviewer:** Right.

**Me:** Now the order of things in `put`. If I inserted first, the new key would have count 1. All the others may have more, so the new key would be the least frequently used, and I'd throw out the very pair I was asked to store.

**Interviewer:** That's why the statement says to remove a key *before* inserting.

**Me:** Good, so that order is part of the rule. Let me try the tie by hand. Capacity 2: put 1, put 2, get 2, get 1. Both have count 2, and 2 was used longer ago. Put 3 evicts 2. Now 1 has count 2 and 3 has count 1. If I put 4 next, 3 goes, although it is the newest key.

**Interviewer:** Yes. And I expect O(1) on average.

**Me:** Then I'll have to know the victim without a search. I notice the lowest count went from 2 back to 1 when 3 arrived. I'll come back to that. First a version that follows the definition.

### Given constraints

| Constraint | How it shapes the solution |
|---|---|
| `get` and `put` in O(1) average time | No scan and no O(log c) structure in the final answer. Hash maps are fine. |
| 1 ≤ capacity ≤ 10^4 | Never 0, so a key can always be stored. Capacity 1 is allowed. |
| At most 2 · 10^5 calls | A scan of 10^4 entries on every eviction is up to about 2 · 10^9 steps, too slow. No count exceeds 2 · 10^5, so counts fit in an `int`. |
| Evict before inserting | The new key must not take part in the choice of the victim. |
| 0 ≤ key ≤ 10^5, 0 ≤ value ≤ 10^9 | Both fit in an `int`. Values are never negative, so `-1` always means "not found". |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Replacing a value is a use and evicts nothing | `put` looks for the key before it looks at the size. |
| An evicted key loses its count | The count lives in the entry and disappears with it. No history is kept. |
| Ties go to the least recently used key | A count alone is not enough. The order within a count matters. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| Only one thread uses the cache | `get` changes the structure, so sharing it would need a lock around both methods. |
| Hash map operations are O(1) on average | This is what "average" in the statement refers to. |

### Edge cases I will keep in mind

- Capacity 1: the new key replaces the old one, whatever its count.
- A `put` on an existing key while the cache is full: no eviction.
- A `put` on an existing key counts as a use and can save it from the next eviction.
- A tie at a count above 1: the least recently used key goes.
- Count beats recency: a key used twice long ago survives a key used once a moment ago.
- The lowest count is 3, and then a new key brings it back to 1.
- An evicted key comes back and starts at count 1.
- A `get` that misses changes nothing.
- Key 0 and value 0, and a cache that never fills up.

## 4. Think out loud: from first idea to best solution

Throughout, **c** is the capacity, so at most c keys are stored, and **q** is the number of calls (q ≤ 2 · 10^5).

### Approach 1: Count and time in each entry, scan to evict (too slow)

#### What I say out loud

> "Each entry stores its value, its use count and the time of its last use. The time comes from a counter that goes up with every use. To evict, I look at all entries and take the smallest count, and among equal counts the smallest time. It's the definition as code. `get` is O(1) on average, and an eviction is O(c)."

#### Intuition

The rule compares two numbers, first the count, then the time. If both are stored with the entry, a use changes two numbers and nothing has to move. All the difficulty is pushed into the eviction.

```text
put(4, 4) on the full cache: which key goes?

 key   count   last use
  1      2        3        count 2, time 3   <- same count, older: evicted
  3      2        5        count 2, time 5
```

Notice that the counts alone do not decide here. Without the time, the scan would keep whichever key it happened to meet first.

#### Algorithm

1. A use: `count++` and `time = ++clock`.
2. `get(key)`: return −1 if the key is missing. Otherwise use the entry and return its value.
3. `put(key, value)`: if the key is missing and the map is full, scan for the victim and remove it. If the key is missing, add an entry with count 0. Then store the value and use the entry, which makes the count of a new key 1.

#### Why it is correct

- The count and the time are updated at exactly the events the statement names, so they always have the values the rule asks for.
- The scan looks at every entry and compares by count and then by time. Times are all different, so exactly one entry is the smallest.
- The victim is removed before the new key enters the map, so the new key cannot be chosen.

#### Dry run

The example, capacity 2. Each entry is written `key: count, time`.

| Call | clock | Entries afterwards | What happened | Returns |
|---|---|---|---|---|
| `put(1, 1)` | 1 | 1: 1, 1 | new key | |
| `put(2, 2)` | 2 | 1: 1, 1 · 2: 1, 2 | new key | |
| `get(1)` | 3 | 1: 2, 3 · 2: 1, 2 | one more use | 1 |
| `put(3, 3)` | 4 | 1: 2, 3 · 3: 1, 4 | full: counts 2 and 1, so 2 goes | |
| `get(2)` | 4 | unchanged | missing | −1 |
| `get(3)` | 5 | 1: 2, 3 · 3: 2, 5 | one more use | 3 |
| `put(4, 4)` | 6 | 3: 2, 5 · 4: 1, 6 | full: counts are equal, times 3 and 5, so 1 goes | |
| `get(1)` | 6 | unchanged | missing | −1 |
| `get(3)` | 7 | 3: 3, 7 · 4: 1, 6 | one more use | 3 |
| `get(4)` | 8 | 3: 3, 7 · 4: 2, 8 | one more use | 4 |

#### Java code

```java title="Approach 1: count and time per entry, scan to evict (O(c) per eviction)"
import java.util.HashMap;
import java.util.Map;

class LFUCache {
    private static class Entry {
        int value;
        int count;                         // uses since this key was inserted
        int time;                          // when it was last used
    }

    private final int capacity;
    private final Map<Integer, Entry> entries = new HashMap<>();
    private int clock = 0;

    public LFUCache(int capacity) {
        this.capacity = capacity;
    }

    public int get(int key) {
        Entry entry = entries.get(key);
        if (entry == null) {
            return -1;
        }
        entry.count++;
        entry.time = ++clock;
        return entry.value;
    }

    public void put(int key, int value) {
        Entry entry = entries.get(key);
        if (entry == null) {
            if (entries.size() == capacity) {
                entries.remove(scanForVictim()); // before the new key is in the map
            }
            entry = new Entry();
            entries.put(key, entry);
        }
        entry.value = value;
        entry.count++;                     // 0 -> 1 for a new key
        entry.time = ++clock;
    }

    /** The key with the smallest count; among equal counts, the oldest last use. */
    private int scanForVictim() {
        int victimKey = -1;
        Entry victim = null;
        for (Map.Entry<Integer, Entry> e : entries.entrySet()) {
            Entry entry = e.getValue();
            if (victim == null || entry.count < victim.count
                    || (entry.count == victim.count && entry.time < victim.time)) {
                victimKey = e.getKey();
                victim = entry;
            }
        }
        return victimKey;
    }
}
```

#### Time complexity

- `get`: **O(1) expected**, one lookup.
- `put`: **O(1) expected** without an eviction and **O(c)** with one.

If every call inserts a new key, all but the first 10^4 calls evict. That is 1.9 · 10^5 scans of 10^4 entries, about 2 · 10^9 steps, or some 20 seconds by the rough guide of 10^8 simple steps per second.

#### Space complexity

**O(c)**: one entry with three numbers per key.

#### The bridge to the next approach

> "The scan answers 'which entry is smallest by (count, time)?', again and again, and between two scans only a few entries change. A structure that keeps the entries sorted by this pair would have the answer at its front. When an entry is used, its pair changes, so I must be able to take it out and put it back. A balanced tree does both in O(log c)."

### Approach 2: Keep the entries sorted by (count, time) in a tree (O(log c), still not O(1))

#### What I say out loud

> "I add a `TreeSet` of the entries, ordered by count and then by time. The first element is always the next victim. On a use, I take the entry out of the tree, change its numbers, and put it back. The order of these steps matters: a tree finds an element by its numbers, so I may not change them while the element is inside."

#### Intuition

The tree is a queue for eviction, sorted by "who goes first". A use moves an entry to a later place in that queue.

```text
get(3): entries as (count, time), the next victim first

 before     key 3 (1,4)    key 1 (2,3)
 take out                  key 1 (2,3)        now change (1,4) to (2,5)
 put back                  key 1 (2,3)    key 3 (2,5)
            ^ first = next victim: it was 3, now it is 1
```

Notice that key 3 passed key 1 with a single use. With equal counts, the more recent use is the later place.

A [[a7-priority-queues|heap]] is the other natural idea. Java's `PriorityQueue` cannot remove an element from the middle without searching for it. The usual way out is to leave old pairs in the heap and skip them when they reach the top. That also gives O(log) time per use, but the heap grows with the number of uses.

#### Algorithm

1. `entries`: key → entry. `order`: all entries, sorted by (count, time).
2. A use: remove the entry from `order`, do `count++` and `time = ++clock`, and add it again.
3. An eviction: remove the first entry of `order`, and remove its key from `entries`.

#### Why it is correct

- **`order` contains exactly the cached entries.** Insertions and evictions change both structures. A use takes one entry out and puts the same one back.
- **`order` is sorted.** An entry's count and time never change while it is in the tree.
- **No two entries compare as equal,** because all times are different. This matters: a `TreeSet` treats elements that compare as equal as the same element and would drop one.
- So the first entry has the smallest count and, among those, the oldest last use.

#### Dry run

`order` is shown from the first entry on, as `key(count, time)`.

| Call | `order` afterwards | What happened | Returns |
|---|---|---|---|
| `put(1, 1)` | 1(1,1) | | |
| `put(2, 2)` | 1(1,1) 2(1,2) | | |
| `get(1)` | 2(1,2) 1(2,3) | 1 moves behind 2 | 1 |
| `put(3, 3)` | 3(1,4) 1(2,3) | full: the first entry, 2, is evicted | |
| `get(2)` | unchanged | missing | −1 |
| `get(3)` | 1(2,3) 3(2,5) | 3 moves behind 1 | 3 |
| `put(4, 4)` | 4(1,6) 3(2,5) | full: the first entry, 1, is evicted | |
| `get(1)` | unchanged | missing | −1 |
| `get(3)` | 4(1,6) 3(3,7) | 3 stays behind 4 | 3 |
| `get(4)` | 4(2,8) 3(3,7) | 4 stays in front | 4 |

#### Java code

```java title="Approach 2: entries in a tree ordered by (count, time) (O(log c) per call)"
import java.util.HashMap;
import java.util.Map;
import java.util.TreeSet;

class LFUCache {
    private static class Entry {
        final int key;
        int value;
        int count;
        int time;

        Entry(int key) {
            this.key = key;
        }
    }

    private final int capacity;
    private final Map<Integer, Entry> entries = new HashMap<>();
    private final TreeSet<Entry> order = new TreeSet<>((a, b) -> a.count != b.count
            ? Integer.compare(a.count, b.count)
            : Integer.compare(a.time, b.time));  // the next victim is first
    private int clock = 0;

    public LFUCache(int capacity) {
        this.capacity = capacity;
    }

    public int get(int key) {
        Entry entry = entries.get(key);
        if (entry == null) {
            return -1;
        }
        use(entry);
        return entry.value;
    }

    public void put(int key, int value) {
        Entry entry = entries.get(key);
        if (entry == null) {
            if (entries.size() == capacity) {
                entries.remove(order.pollFirst().key);
            }
            entry = new Entry(key);
            entries.put(key, entry);
        }
        entry.value = value;
        use(entry);
    }

    /** Counts one use. The entry leaves the tree while the fields that order it change. */
    private void use(Entry entry) {
        order.remove(entry);               // does nothing for a brand-new entry
        entry.count++;
        entry.time = ++clock;
        order.add(entry);
    }
}
```

#### Time complexity

**O(log c)** per call: an expected O(1) map lookup, and at most three operations on a [[c1-treemap|red-black tree]] with at most c nodes, about 14 levels for c = 10^4. Over 2 · 10^5 calls that is on the order of 10^7 steps. It would run fast at these limits, but the statement asks for O(1).

#### Space complexity

**O(c)**: one entry, one map node and one tree node per key.

#### The bridge to the next approach

> "What does the tree do that I don't need? It can put an entry anywhere. But look at where a used entry really goes: its count rises by exactly 1, and its time is the newest of all. So among the entries with the new count, it's the very last one to go. It always lands at the end of the next group."

> "So I don't need sorting. I need one group per count, and in each group the order of last use. That is precisely an LRU list, where every key enters at the front and can leave from the middle. A hash map from count to list replaces the tree."

> "One question remains: which group is the lowest? If I had to search for it, I'd lose the O(1). Let me see how the smallest count can change."

### Approach 3: One recency list per count, plus the smallest count (recommended)

#### What I say out loud

> "Three fields. A map from key to node, where a node stores key, value and count. A map from count to a doubly linked list of the nodes with that count, most recent first. And `minCount`, the smallest count in the cache."

> "On a use, the node leaves the list of its count and goes to the front of the next count's list. If it was the last node in the lowest list, `minCount` goes up by one. On an eviction, I take the last node of the `minCount` list. And after an insertion `minCount` is 1, because the new key has count 1 and nothing is lower."

#### Intuition

It is several LRU caches stacked by count. A key climbs one level with each use, and the victim is the oldest key on the lowest level that is occupied. If you know [[nc-lru-cache|LRU Cache]], each level is the list from that problem, with dummy nodes (**sentinels**) at both ends.

After `put(4, 4)` in the example, key 4 has been used once and key 3 twice:

```mermaid title="After put(4, 4): two maps over the same nodes"
flowchart LR
    K["nodes: key to node"] -.-> N4
    K -.-> N3
    L["lists: count to list"] --> H1["count 1: head"]
    L --> H2["count 2: head"]
    H1 <--> N4["key 4, count 1"]
    N4 <--> T1["tail"]
    H2 <--> N3["key 3, count 2"]
    N3 <--> T2["tail"]
    M["minCount = 1"] -.-> H1
```

Notice that each node is reached in two ways. `nodes` answers "where is this key?", and `lists` together with `minCount` answers "who goes next?".

**How the smallest count changes.** This is the heart of the problem. There are only three events.

- **A new key is inserted.** Its count is 1. No count is ever below 1, so the smallest count is now 1. It does not matter what it was before: it *resets* to 1.
- **A key is used, and it was the only one with the smallest count m.** All other keys have a count of at least m + 1. The used key now has exactly m + 1. So the smallest count is m + 1. It moves up by *exactly one*, never further, because the key that left level m is standing on level m + 1.
- **Any other use.** Some key with count m remains, so the smallest count stays m.

And an eviction? It can empty the lowest list, and then the new smallest count could be anything. But an eviction happens only inside a `put` that inserts a new key right afterwards, and that sets it to 1. So we never need to know.

```text
get(3) in the example: key 3 is alone in the lowest list

 before        count 1:  3               minCount = 1
               count 2:  1

 3 leaves      count 1:  (empty, list removed)
               count 2:  1               minCount = 2

 3 arrives     count 2:  3, 1            minCount = 2
                            ^ last in the lowest list: the next victim
```

Notice that `minCount` needed no search. The key that emptied level 1 is the proof that level 2 is occupied.

#### Algorithm

Two helpers: `detach(node)` takes a node out of the list of its count, and removes the list from the map if it is empty now. `attach(node)` puts a node at the front of the list of its count, and creates the list if needed.

1. **Use a node:** `detach` it. If its count is `minCount` and that list is gone, `minCount++`. Then `count++` and `attach`.
2. `get(key)`: return −1 if the key is missing. Otherwise use the node and return its value.
3. `put(key, value)`:
   - known key: store the value, use the node, done;
   - full: detach the last node of `lists.get(minCount)` and remove its key from `nodes`;
   - add a node with count 1, `attach` it, and set `minCount = 1`.

This is `put(4, 4)` from the example, step by step:

```text
full           count 2:  H <-> 3 <-> 1 <-> T        minCount = 2
                                     ^ victim: last in list 2

evict 1        count 2:  H <-> 3 <-> T              minCount = 2
               (also removed from the key map)

attach 4       count 1:  H <-> 4 <-> T              minCount = 2, too high
               count 2:  H <-> 3 <-> T              for a moment

minCount = 1   count 1:  H <-> 4 <-> T              minCount = 1
               count 2:  H <-> 3 <-> T
```

Notice that the victim was chosen with the *old* `minCount`, 2. Setting it to 1 before the eviction would look for a list that does not exist.

#### Why it is correct

**Invariant (between calls, when the cache is not empty):**

1. `nodes` holds exactly the cached keys, and each node is in the list of its count.
2. Each list is in order of last use, most recent first, and no list in the map is empty.
3. `minCount` is the smallest count of any cached key.

Each operation keeps it:

- **Part 1:** a use moves one node from list to list together with its count. Insertion and eviction change both the key map and a list.
- **Part 2:** a node enters a list only at the front, at the moment it is used. So it is more recent than all nodes already there. Taking a node out does not change the order of the rest. `detach` removes empty lists.
- **Part 3:** this is the argument above: 1 after an insertion, m + 1 when the only key at level m is used, and unchanged otherwise.

When a victim is needed, part 3 gives the lowest count, and part 2 says that the last node of that list is its least recently used one. The list exists and is not empty, because a full cache has at least one key. It is chosen before the new node exists, as the statement demands.

**The 30-second version to say to the interviewer:**

> "Each count has its own LRU list, so the victim is the last node in the list of the smallest count. A used key goes to the front of the next list, because its count rises by one and it's the most recent. The smallest count never needs a search. After an insertion it's 1. When the last key of the lowest list is used, that key is now one level higher and all others were already at least that high, so the minimum rises by exactly one. Evictions happen only right before an insertion, which resets it."

#### Dry run

Lists are written most recent first.

| Call | What happens | Lists afterwards | minCount | Returns |
|---|---|---|---|---|
| `put(1, 1)` | new key in list 1 | 1: [1] | 1 | |
| `put(2, 2)` | new key in list 1 | 1: [2, 1] | 1 | |
| `get(1)` | 1 goes to list 2; list 1 still has 2 | 1: [2] · 2: [1] | 1 | 1 |
| `put(3, 3)` | full: the last of list 1 is 2, evict; add 3 | 1: [3] · 2: [1] | 1 | |
| `get(2)` | missing | unchanged | 1 | −1 |
| `get(3)` | 3 goes to list 2; list 1 is empty, so `minCount` rises | 2: [3, 1] | 2 | 3 |
| `put(4, 4)` | full: the last of list 2 is 1, evict; add 4 | 1: [4] · 2: [3] | 1 | |
| `get(1)` | missing | unchanged | 1 | −1 |
| `get(3)` | 3 goes to list 3; list 2 is empty, but `minCount` is 1 | 1: [4] · 3: [3] | 1 | 3 |
| `get(4)` | 4 goes to list 2; list 1 is empty, so `minCount` rises | 2: [4] · 3: [3] | 2 | 4 |

Compare the last two rows. Both uses empty a list. Only the second one empties the *lowest* list.

#### Java code

```java title="Approach 3: one recency list per count, plus minCount (recommended)"
import java.util.HashMap;
import java.util.Map;

class LFUCache {
    private static class Node {
        final int key;
        int value;
        int count = 1;
        Node prev;
        Node next;

        Node(int key, int value) {
            this.key = key;
            this.value = value;
        }
    }

    /** The keys that share one count, most recently used first, between two sentinels. */
    private static class RecencyList {
        final Node head = new Node(-1, -1);
        final Node tail = new Node(-1, -1);

        RecencyList() {
            head.next = tail;
            tail.prev = head;
        }

        boolean isEmpty() {
            return head.next == tail;
        }

        Node oldest() {
            return tail.prev;
        }

        void addFirst(Node node) {
            node.prev = head;
            node.next = head.next;
            head.next.prev = node;
            head.next = node;
        }

        void unlink(Node node) {
            node.prev.next = node.next;
            node.next.prev = node.prev;
        }
    }

    private final int capacity;
    private final Map<Integer, Node> nodes = new HashMap<>();         // key -> node
    private final Map<Integer, RecencyList> lists = new HashMap<>();  // count -> non-empty list
    private int minCount = 0;                                         // smallest count in the cache

    public LFUCache(int capacity) {
        this.capacity = capacity;
    }

    public int get(int key) {
        Node node = nodes.get(key);
        if (node == null) {
            return -1;
        }
        use(node);
        return node.value;
    }

    public void put(int key, int value) {
        Node node = nodes.get(key);
        if (node != null) {                // known key: new value, one more use, no eviction
            node.value = value;
            use(node);
            return;
        }
        if (nodes.size() == capacity) {    // evict before the new key exists
            Node victim = lists.get(minCount).oldest();
            detach(victim);
            nodes.remove(victim.key);
        }
        Node fresh = new Node(key, value);
        nodes.put(key, fresh);
        attach(fresh);
        minCount = 1;                      // the new key has count 1, and no count is smaller
    }

    /** Moves node from the list of its count to the front of the next count's list. */
    private void use(Node node) {
        detach(node);
        if (node.count == minCount && !lists.containsKey(minCount)) {
            minCount++;                    // it was the last one there, and it is now at minCount + 1
        }
        node.count++;
        attach(node);
    }

    private void attach(Node node) {
        lists.computeIfAbsent(node.count, c -> new RecencyList()).addFirst(node);
    }

    private void detach(Node node) {
        RecencyList list = lists.get(node.count);
        list.unlink(node);
        if (list.isEmpty()) {
            lists.remove(node.count);      // keep only non-empty lists, so memory stays O(capacity)
        }
    }
}
```

#### Time complexity

**O(1) expected** per call. The code has no loop. A use does one lookup in `nodes`, at most four operations on `lists`, and a fixed number of link assignments. An insertion with an eviction adds a constant number more. The links are O(1) in the worst case. The word "expected" comes from the hash maps, assuming hash codes spread well.

#### Space complexity

**O(c)**: one node and one map entry per key. Each list in the map has at least one node, so there are at most c lists with two sentinels each. If empty lists stayed in the map, a single key used 2 · 10^5 times would leave almost 2 · 10^5 of them behind.

#### The bridge to the next approach

> "This is the answer. Two variations are worth knowing. The list class is a good part of the code, and Java has a ready-made set that keeps insertion order. And `minCount` depends on evictions being followed by an insertion. If the interviewer changes that, I need a structure that always knows its lowest level."

### Alternative: `LinkedHashSet` per count (shorter code)

#### What I say out loud

> "Same design, but each level is a `LinkedHashSet` of keys. It keeps insertion order, removes any key in O(1) on average, and its iterator starts at the oldest one. It saves me the list class. If you want to see the links, I'll write them. If not, this is faster to write and has fewer places for a mistake."

#### Intuition

A `LinkedHashSet` is a hash set whose elements are also chained in the order of insertion. A key enters a level exactly once, when it reaches that count, and that is also its latest use. So insertion order *is* recency order here, with the oldest key first.

```text
get(3)        before   count 1: {3}      count 2: {1}
              after                      count 2: {1, 3}
                                                   ^ iterator().next(): 1
```

Notice that the direction is the reverse of Approach 3: the victim is the first element, not the last.

#### Algorithm

1. `entries`: key → {value, count}. `keys`: count → `LinkedHashSet` of keys. `minCount` as before.
2. A use: remove the key from the set of its count, update `minCount` as in Approach 3, and add the key to the next set.
3. The victim is `keys.get(minCount).iterator().next()`.

#### Why it is correct

The argument is that of Approach 3. The only new point is the order in a set: a key is removed from a level when it is used, and it could come back to the same level only after an eviction. So a set never contains a key at an outdated position, and its first element is the least recently used.

#### Dry run

Sets are written oldest use first.

| Call | Sets afterwards | minCount | Note | Returns |
|---|---|---|---|---|
| `put(1, 1)` | 1: {1} | 1 | | |
| `put(2, 2)` | 1: {1, 2} | 1 | | |
| `get(1)` | 1: {2} · 2: {1} | 1 | | 1 |
| `put(3, 3)` | 1: {3} · 2: {1} | 1 | the first of set 1 is 2: evicted | |
| `get(2)` | unchanged | 1 | missing | −1 |
| `get(3)` | 2: {1, 3} | 2 | set 1 is empty: `minCount` rises | 3 |
| `put(4, 4)` | 1: {4} · 2: {3} | 1 | the first of set 2 is 1: evicted | |
| `get(1)` | unchanged | 1 | missing | −1 |
| `get(3)` | 1: {4} · 3: {3} | 1 | | 3 |
| `get(4)` | 2: {4} · 3: {3} | 2 | set 1 is empty: `minCount` rises | 4 |

#### Java code

```java title="Alternative: LinkedHashSet per count"
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.Map;

class LFUCache {
    private final int capacity;
    private final Map<Integer, int[]> entries = new HashMap<>();               // key -> {value, count}
    private final Map<Integer, LinkedHashSet<Integer>> keys = new HashMap<>(); // count -> keys, oldest use first
    private int minCount = 0;

    public LFUCache(int capacity) {
        this.capacity = capacity;
    }

    public int get(int key) {
        int[] entry = entries.get(key);
        if (entry == null) {
            return -1;
        }
        use(key, entry);
        return entry[0];
    }

    public void put(int key, int value) {
        int[] entry = entries.get(key);
        if (entry != null) {
            entry[0] = value;
            use(key, entry);
            return;
        }
        if (entries.size() == capacity) {
            int victim = keys.get(minCount).iterator().next(); // the first key is the oldest use
            detach(victim, minCount);
            entries.remove(victim);
        }
        entries.put(key, new int[] {value, 1});
        keys.computeIfAbsent(1, c -> new LinkedHashSet<>()).add(key);
        minCount = 1;
    }

    private void use(int key, int[] entry) {
        int count = entry[1]++;            // count is the old one
        detach(key, count);
        if (count == minCount && !keys.containsKey(count)) {
            minCount++;
        }
        keys.computeIfAbsent(count + 1, c -> new LinkedHashSet<>()).add(key); // added at the end
    }

    private void detach(int key, int count) {
        LinkedHashSet<Integer> set = keys.get(count);
        set.remove(key);
        if (set.isEmpty()) {
            keys.remove(count);
        }
    }
}
```

#### Time complexity

**O(1) expected** per call: a constant number of operations on hash maps and linked hash sets.

#### Space complexity

**O(c)**: every key is in one map and in one set. The constant is larger than in Approach 3, since each set has its own hash table.

### Alternative: a linked list of count buckets (no `minCount`)

#### What I say out loud

> "Instead of a map from count to group, I link the groups themselves into a list, sorted by count. A used key moves to the next group, which is a direct neighbour or has to be linked in right there. The lowest group is always the first in the list. I'd use this if keys can leave without a new one arriving, or if counts can also go down."

#### Intuition

In Approach 3, `minCount` is correct because every eviction is followed by an insertion. A sorted list of occupied levels does not depend on that. When the lowest level becomes empty, it is unlinked, and the next one is the lowest.

```text
get(3), second time: from bucket 2 to a new bucket 3

 before   head <-> [1: 4] <-> [2: 3] <-> tail
 link in  head <-> [1: 4] <-> [2: 3] <-> [3: 3] <-> tail
 unlink   head <-> [1: 4] <-> [3: 3] <-> tail
```

Notice that the counts in the list may have gaps, but they always increase from left to right. For a moment, key 3 is in two buckets, until it is removed from the old one.

#### Algorithm

1. A bucket has a count, a `LinkedHashSet` of keys and links to its neighbours. `head` is a sentinel with count 0. Each entry knows its bucket.
2. `moveUp(key)`: look at the bucket after the current one. If its count is not the current count + 1, link in a new bucket there. Add the key to it, and remove it from the old bucket. Unlink the old bucket if it is empty.
3. A new key starts at `head`, with count 0, and one `moveUp` takes it to count 1.
4. The victim is the first key of the bucket `head.next`.

#### Why it is correct

**Invariant:** the buckets between the sentinels are not empty and have strictly increasing counts.

- A new bucket with count k + 1 is placed directly after the one with count k, and only if the next one has a larger count. So the order stays strict.
- Empty buckets are unlinked at once. So `head.next` is the smallest count in use, after any kind of change.
- Within a bucket, the order is the one from the previous alternative.

#### Dry run

Buckets are written `[count: keys]`, oldest use first.

| Call | Buckets afterwards | Note | Returns |
|---|---|---|---|
| `put(1, 1)` | [1: 1] | bucket 1 linked in after `head` | |
| `put(2, 2)` | [1: 1, 2] | bucket 1 exists | |
| `get(1)` | [1: 2] [2: 1] | bucket 2 linked in | 1 |
| `put(3, 3)` | [1: 3] [2: 1] | evicting 2 empties bucket 1; it is unlinked and a new one linked in | |
| `get(2)` | unchanged | missing | −1 |
| `get(3)` | [2: 1, 3] | bucket 1 is empty: unlinked | 3 |
| `put(4, 4)` | [1: 4] [2: 3] | 1 evicted from bucket 2; bucket 1 linked in | |
| `get(1)` | unchanged | missing | −1 |
| `get(3)` | [1: 4] [3: 3] | bucket 3 linked in, bucket 2 unlinked | 3 |
| `get(4)` | [2: 4] [3: 3] | bucket 2 linked in, bucket 1 unlinked | 4 |

#### Java code

```java title="Alternative: a linked list of count buckets"
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.Map;

class LFUCache {
    /** All keys with one count. Buckets form a doubly linked list with increasing counts. */
    private static class Bucket {
        final int count;
        final LinkedHashSet<Integer> keys = new LinkedHashSet<>(); // oldest use first
        Bucket prev;
        Bucket next;

        Bucket(int count) {
            this.count = count;
        }
    }

    private static class Entry {
        int value;
        Bucket bucket;                     // its count is bucket.count
    }

    private final int capacity;
    private final Map<Integer, Entry> entries = new HashMap<>();
    private final Bucket head = new Bucket(0);                 // sentinel: head.next has the smallest count
    private final Bucket tail = new Bucket(Integer.MAX_VALUE); // sentinel

    public LFUCache(int capacity) {
        this.capacity = capacity;
        head.next = tail;
        tail.prev = head;
    }

    public int get(int key) {
        Entry entry = entries.get(key);
        if (entry == null) {
            return -1;
        }
        moveUp(key, entry);
        return entry.value;
    }

    public void put(int key, int value) {
        Entry entry = entries.get(key);
        if (entry == null) {
            if (entries.size() == capacity) {
                evict();
            }
            entry = new Entry();
            entry.bucket = head;           // count 0 for a moment; moveUp makes it 1
            entries.put(key, entry);
        }
        entry.value = value;
        moveUp(key, entry);
    }

    private void evict() {
        Bucket lowest = head.next;
        int victim = lowest.keys.iterator().next();
        entries.remove(victim);
        removeKey(victim, lowest);
    }

    /** Moves key to the bucket for count + 1, which is the next bucket or a new one. */
    private void moveUp(int key, Entry entry) {
        Bucket from = entry.bucket;
        Bucket to = from.next;
        if (to.count != from.count + 1) {  // no such bucket yet: link one in after from
            to = new Bucket(from.count + 1);
            to.prev = from;
            to.next = from.next;
            from.next.prev = to;
            from.next = to;
        }
        to.keys.add(key);
        entry.bucket = to;
        if (from != head) {
            removeKey(key, from);
        }
    }

    private void removeKey(int key, Bucket bucket) {
        bucket.keys.remove(key);
        if (bucket.keys.isEmpty()) {       // unlink an empty bucket
            bucket.prev.next = bucket.next;
            bucket.next.prev = bucket.prev;
        }
    }
}
```

#### Time complexity

**O(1) expected** per call: a constant number of hash operations and link changes. No bucket is ever searched for.

#### Space complexity

**O(c)**: at most one bucket per key, since no bucket is empty.

## 5. Comparison table

c = capacity, the largest number of stored keys.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Scan for (count, time) | `get` O(1); `put` O(c) when it evicts | O(c) | O(c) |
| 2. Tree by (count, time) | O(log c) per call | O(log c) for the tree, plus the map's worst case | O(c) |
| 3. List per count, `minCount` | O(1) per call | links O(1), plus the maps' worst case | O(c) |
| Alt. `LinkedHashSet` per count | O(1) per call | the worst case of the hash structures | O(c) |
| Alt. List of buckets | O(1) per call | links O(1), plus the hash structures' worst case | O(c) |

The worst case of a hash map is a lookup in a crowded bucket, or an insertion that resizes the table. Current Java versions turn a crowded bucket into a balanced tree, which limits a lookup to about O(log c) for `Integer` keys. That is how the class is implemented today, not a promise of `HashMap`.

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Scan | The definition as code | O(c) for each eviction | First version, reference for tests |
| 2. Tree | Short; the order is explicit; easy to change the rule | O(log c); entries must leave the tree before they change | When the eviction rule may change, for example a score that combines count and age |
| 3. List per count | O(1); all links visible | The most code; `minCount` needs an argument | The interview answer when lists are the topic |
| Alt. `LinkedHashSet` | O(1) in about half the code | More memory per level; hides the list | When the interviewer accepts library classes, or time is short |
| Alt. Buckets | Always knows the lowest level | Two levels of structure, more link code | Several evictions in a row, or counts that go down |

## 6. Which solution to give, and when to stop optimizing

Present the design of **Approach 3**: one recency list per count, and `minCount`. Describe the scan in two sentences and the tree in one. Then spend your words on the two facts about `minCount`, because that is where the O(1) comes from.

For the code, ask: "May I use `LinkedHashSet` for the lists, or do you want them by hand?" The design is the same. If you wrote an LRU cache by hand earlier in the interview, the short version is the better use of the time.

It is optimal: O(1) expected time per call, and O(c) memory for c entries. Stop there. The bucket list is not faster. It solves a different problem, so mention it only when a follow-up needs it.

## 7. Interview script: code it and test it

### What I say while coding

> "The node: key, value, count, prev, next. The count starts at 1. The key is there because an eviction starts from the list and has to clean up the key map."

> "A small list class with two sentinels: `addFirst`, `unlink`, `oldest`, `isEmpty`. Most recent at the front."

> "`detach` and `attach` connect the lists with the count map. `detach` also removes an empty list, so 'the list is not in the map' means 'nobody has this count'."

> "`use` is the core. First detach, with the old count. Then check `minCount`. Then raise the count and attach. If I raised the count first, I'd look in the wrong list."

> "In `put`: known key first, no eviction. Then evict with the old `minCount`. Then insert, and `minCount = 1` as the last step."

### Testing out loud

The lists are written most recent first, as `count: [keys]`. The capacity is 2 unless I say otherwise.

**The example:** after `put 1`, `put 2`, `get 1`: 1: [2], 2: [1]. `put 3` evicts 2. `get 2` is −1. `get 3` gives 2: [3, 1] and `minCount` 2. `put 4` evicts 1, the last one in list 2. `get 1` is −1, `get 3` is 3, `get 4` is 4. That matches.

**Capacity 1:** `put(1, 10)`, `get(1)` twice: 3: [1], `minCount` 3. `put(2, 20)`: full, the last of list 3 is key 1, evicted, although it was used three times. 1: [2]. `get(1)` is −1, `get(2)` is 20.

**Replacing a value in a full cache:** `put(1, 1)`, `put(2, 2)`, `put(2, 20)`: 1: [1], 2: [2], nothing evicted. `get(1)` is 1, `get(2)` is 20.

**Replacing counts as a use:** `put(1, 1)`, `put(2, 2)`, `put(1, 10)`: 1: [2], 2: [1]. `put(3, 3)` evicts 2. `get(2)` is −1, `get(1)` is 10, `get(3)` is 3.

**A tie above count 1:** `put(1, 1)`, `put(2, 2)`, `get(2)`, `get(1)`: 2: [1, 2], `minCount` 2. `put(3, 3)` evicts 2, which was used longer ago. `get(2)` is −1, `get(1)` is 1, `get(3)` is 3.

**Count beats recency:** `put(1, 1)`, `get(1)`, `put(2, 2)`: 1: [2], 2: [1]. `put(3, 3)` evicts 2, although 2 is the most recent key. `get(2)` is −1, `get(1)` is 1, `get(3)` is 3.

**The smallest count falls back to 1:** `put(1, 1)`, `get(1)` twice, `put(2, 2)`, `get(2)` twice: 3: [2, 1], `minCount` 3. `put(3, 3)` evicts 1: 1: [3], 3: [2], `minCount` 1. `get(1)` is −1. `put(4, 4)` evicts 3, not 2. `get(3)` is −1, `get(2)` is 2, `get(4)` is 4.

**An evicted key starts again at 1:** `put(1, 1)`, `get(1)`, `put(2, 2)`, `get(2)` twice: 2: [1], 3: [2]. `put(3, 3)` evicts 1. `put(1, 100)` evicts 3, and key 1 has count 1, not its old 2. `get(3)` is −1. `put(4, 4)` evicts 1. `get(1)` is −1, `get(2)` is 2, `get(4)` is 4.

**A miss changes nothing:** `put(1, 1)`, `put(2, 2)`, `get(9)` is −1, still 1: [2, 1]. `put(3, 3)` evicts 1. `get(1)` is −1, `get(2)` is 2.

**Key 0 and value 0 (capacity 1):** `get(0)` on the empty cache is −1. `put(0, 0)`, `get(0)` is 0. `put(5, 5)` evicts key 0, and `get(0)` is −1.

**Never full (capacity 3):** `put(1, 1)`, `put(2, 2)`, `get(1)` is 1, `get(2)` is 2, `get(3)` is −1. No eviction runs.

## 8. Time plan for the interview

For a 45-minute interview with this as the main question:

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 4 min | When the count changes; ties; evict before inserting |
| Baseline | 3 min | Count and time per entry, scan; mention the tree |
| Design | 9 min | Groups by count, LRU order inside; the two facts about `minCount` |
| Code | 15 min | Node, list, `use`, `get`, `put` |
| Test | 7 min | The example, a tie, capacity 1, the reset to 1 |
| Challenges and follow-ups | 5 min | Memory, removals, old counts |
| Buffer | 2 min | Fix what the tests found |

The design phase is worth its nine minutes. If the argument for `minCount` is clear, the code follows from it.

**If you are stuck:** draw the keys in rows by count, and run the example on the drawing. You will see that a key only ever moves one row up, and that new keys only enter the bottom row. From there, ask which row is the lowest and when that changes.

**If you cannot find the O(1) step:** offer the tree version and code it. It is correct, short, and fast enough for these limits. Say plainly that it is O(log c), and use the remaining time to look for the improvement. A finished tree is better than half a list design.

**If you run out of time on the links:** switch to `LinkedHashSet` and tell the interviewer why.

## 9. Interviewer challenges

### About `minCount`

#### How do you know that `minCount` rises by exactly one? Could the next occupied count be much higher?

**What they are testing:** whether you can prove the step that everything depends on.

**How to reason:** ask where the key is that emptied the lowest list.

**What I say:** "`minCount` rises only when the last key at level m is *used*. That key doesn't disappear. It's now at level m + 1, so that level is occupied. All other keys were above m, so nobody is below m + 1. The next occupied level is always m + 1."

**Nuance:** this is true for a use, not for a removal. If the last key at level m were *deleted*, the next level could be m + 50. In this problem that happens only during an eviction, and the insertion that follows sets `minCount` to 1.

#### Why is it safe to set `minCount` to 1 after an insertion, without looking?

**What they are testing:** whether you treat it as a fact or as a trick.

**How to reason:** find the smallest count that is possible at all, and a key that has it.

**What I say:** "A count starts at 1 and only goes up, so 1 is a lower bound. The new key has count 1, so the bound is reached. The previous `minCount` plays no role."

**Nuance:** the reset must come after the eviction. The eviction needs the old value. In the example, resetting first makes `put(4, 4)` look for list 1, which does not exist, and it fails with a `NullPointerException`.

### About the design

#### Why must you evict before inserting? For LRU the order does not matter.

**What they are testing:** whether you see how the policy interacts with the new key.

**How to reason:** ask whether the new key could be chosen as the victim.

**What I say:** "In an LRU cache the new key is the most recent, so it's never the victim, and both orders work. Here the new key has the lowest possible count. If all others have been used at least twice, inserting first and evicting second throws out the new key. The cache would refuse every newcomer."

**Nuance:** if another key also has count 1, the tie-break saves the new key, because it is the most recent. So the bug shows only when all other keys have higher counts, and a short test can miss it.

#### Your lists hold no times. How do you break ties?

**What they are testing:** whether you can explain an order that is implicit.

**How to reason:** say when a node enters a list and where.

**What I say:** "A node enters a list at the moment of its use, always at the front. So the position is the time. The last node entered first, and it has not been used since, because a use would have moved it to the next list."

**Nuance:** this is also why a `put` on an existing key must go through the same `use` step. If it only replaced the value, the order and the count would both be wrong.

### About complexity

#### How much memory do the lists take? One key could be used 200,000 times.

**What they are testing:** whether you noticed that counts can be much larger than the capacity.

**How to reason:** count the lists that are not empty.

**What I say:** "I delete a list when it becomes empty. Each remaining list has at least one node, so there are at most c lists. If I kept the empty ones, one key used 200,000 times would leave a trail of almost 200,000 empty lists."

**Nuance:** the price is that a list object is created and thrown away when a lone key climbs through the counts. That is constant work per call. Keeping a few empty lists for reuse would save some of it, at the cost of another rule to get right.

## 10. Follow-up questions the interviewer might ask

**"Add `remove(key)`."**
Detach the node and remove it from the key map: O(1) expected. `minCount` may then be too low, but that does no harm. After a removal the cache is not full, so an insertion must come before the next eviction, and it sets `minCount` to 1. Until then, `use` compares with a level that nobody is on, and does nothing.

**"The capacity can shrink, or entries have sizes, so one call may evict several keys."**
Now evictions follow each other without an insertion in between, and `minCount` is unknown after the lowest list becomes empty. The bucket list handles it: `head.next` is always the lowest level, so each eviction is O(1). With Approach 3 you would search the count map for its smallest key. That costs O(d) for d different counts. The counts of the stored keys add up to at most q, so d is at most about √(2q), or 631 for 2 · 10^5 calls.

**"Keys that were popular last week never leave. What can you do?"**
Let the counts age. For example, halve all counts after every N uses and rebuild the lists: O(c log c) with a sort, spread over N uses. Real caches often count only recent uses with a small approximate counter, and combine frequency with recency.

**"Return any key with the highest count and any key with the lowest count, and support decreasing a count."**
Use the bucket list. The first and the last bucket give the two answers in O(1). A decrease moves the key to the previous bucket, or links in a new one before the current one, in the same way as an increase.

**"Make it safe for several threads."**
Put one lock around `get` and `put`. A `get` changes two lists and perhaps `minCount`, so it needs the lock as well. To let more threads in, split the keys by hash into several independent caches. The eviction is then the least frequently used key of one part, not of the whole.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Looking for the next occupied count.** A loop such as "while the list is empty, `minCount++`" is not needed after a use. One step is always enough.
- **Giving an evicted key its old count back.** The count belongs to the cached entry.
- **Using only the count.** Ties are the normal case, because all new keys share count 1.
- **Using one LRU list and a count per node.** The victim is then somewhere in the middle, and finding it is a scan.

### Implementation mistakes

Each wrong result below comes from making that change and running the code. "The example" is the one from section 1.

> [!MISTAKE] Inserting first, evicting second
> Capacity 1: `put(1, 1)`, `get(1)`, `put(2, 2)`. The new key has the lowest count and is evicted at once. `get(2)` returns −1 instead of 2, and `get(1)` returns 1 instead of −1.

> [!MISTAKE] Not setting `minCount` back to 1
> The example still gives the right answers, so it does not reveal this bug. Capacity 2: `put(1, 1)`, `put(2, 2)`, `get(1)`, `get(2)`, `put(3, 3)`, `put(4, 4)`. `minCount` stays 2, so the last call evicts key 2 instead of key 3. `get(3)` returns 3 instead of −1, and `get(2)` returns −1 instead of 2.

> [!MISTAKE] Not raising `minCount` when the lowest list becomes empty
> In the example, `get(3)` empties list 1. `put(4, 4)` then asks for list 1, gets `null`, and throws a `NullPointerException`.

> [!MISTAKE] Raising `minCount` on every use of a key with the smallest count
> In the example, `get(1)` leaves key 2 behind in list 1, but `minCount` becomes 2. `put(3, 3)` evicts key 1 instead of key 2, and `get(2)` returns 2 instead of −1.

> [!MISTAKE] Raising the node's count before taking it out of its list
> `detach` then looks at the wrong list. In the example, the first `get(1)` finds no list 2 and throws a `NullPointerException`.

> [!MISTAKE] Changing an entry while it is in the `TreeSet` (Approach 2)
> If `count` and `time` change before `order.remove(entry)`, the tree looks in the wrong place and may not find it. In the example, key 3 is then in the tree twice after `get(3)`. `put(4, 4)` evicts key 3, and the next `get(1)` returns 1 instead of −1.

> [!MISTAKE] Comparing only the counts
> In a `TreeSet`, two entries with equal counts then count as the same element, and the second one is not added. In the example, `get(2)` returns 2 instead of −1. In the scan of Approach 1, the example passes by luck, because of the order in which the `HashMap` lists its keys. With `put(2, 2)`, `put(1, 1)`, `put(3, 3)`, key 1 is evicted instead of key 2.

- **Evicting the most recent key of the lowest list.** In the example, `put(4, 4)` then evicts key 3, and `get(1)` returns 1 instead of −1.
- **Replacing a value without counting it as a use.** `put(1, 1)`, `put(2, 2)`, `put(1, 10)`, `put(3, 3)`: `get(1)` returns −1 instead of 10.

## 12. Pattern recognition

**The pattern:** group elements by a number that changes in steps of one, and keep the groups themselves in O(1) reach. Because a step leads to a neighbouring group, no sorting is needed, and the lowest group can be followed with one variable. Inside each group is the map-and-list design from the [[a4-lru-style|LRU lesson]].

**Signals in the problem statement:**

- An extreme value ("least", "most") over counts that change by one per operation, with O(1) required.
- A tie-break by time. It suggests that each group should keep its order of arrival.
- A sorted structure works but is asked to be faster. Then ask how far an element really moves.

**Related problems in this list:**

- [[nc-lru-cache|LRU Cache]]: the building block, a single list with a map. Solve it first.
- [[nc-maximum-frequency-stack|Maximum Frequency Stack]]: one stack per count and a variable for the highest count, which goes down by at most one per `pop`. It is the mirror image of `minCount`.
- [[nc-top-k-frequent-elements|Top K Frequent Elements]]: groups by count when all the data is known in advance.
- [[nc-design-hashmap|Design HashMap]]: what the two maps do inside.

**Takeaway:** when a tree gives you O(log n), look at where the elements actually go. If each one only moves to the neighbouring group, a list per group and one variable replace the tree.

## 13. 60-second revision card

**Key insight:** one LRU list per use count. A use moves a key to the front of the next list. The victim is the oldest key in the lowest list, and the lowest count is known without a search.

**Invariant:** each key is in the list of its count; each list is in order of last use; `minCount` is the smallest count in the cache.

**`minCount`:** 1 after an insertion; plus exactly 1 when the last key of the lowest list is used; otherwise unchanged.

**Complexity:** O(1) expected per call, O(c) space.

**Code skeleton** (the short form, with `LinkedHashSet` as the list):

```java title="LFU cache, core"
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.Map;

class LFUCache {
    private final int capacity;
    private final Map<Integer, int[]> entries = new HashMap<>();               // key -> {value, count}
    private final Map<Integer, LinkedHashSet<Integer>> keys = new HashMap<>(); // count -> keys, oldest first
    private int minCount = 0;

    public LFUCache(int capacity) { this.capacity = capacity; }

    public int get(int key) {
        int[] entry = entries.get(key);
        if (entry == null) return -1;
        use(key, entry);
        return entry[0];
    }

    public void put(int key, int value) {
        int[] entry = entries.get(key);
        if (entry != null) {                       // known key: one more use, nothing evicted
            entry[0] = value;
            use(key, entry);
            return;
        }
        if (entries.size() == capacity) {          // evict before inserting
            int victim = keys.get(minCount).iterator().next();
            leave(victim, minCount);
            entries.remove(victim);
        }
        entries.put(key, new int[] {value, 1});
        keys.computeIfAbsent(1, c -> new LinkedHashSet<>()).add(key);
        minCount = 1;                              // a new key always has the smallest count
    }

    private void use(int key, int[] entry) {
        int old = entry[1]++;
        if (leave(key, old) && old == minCount) minCount++;
        keys.computeIfAbsent(old + 1, c -> new LinkedHashSet<>()).add(key);
    }

    private boolean leave(int key, int count) {    // true if that was the last key with this count
        LinkedHashSet<Integer> set = keys.get(count);
        set.remove(key);
        return set.isEmpty() && keys.remove(count) != null;
    }
}
```

**Main traps:**

- Evict before inserting, and with the old `minCount`.
- `minCount = 1` after each insertion.
- Raise `minCount` only if the lowest list became empty.
- Take the node out of its list before changing its count.
- A `put` on a known key is a use and evicts nothing.

**What to say in one breath:** "A map from key to node, and a map from count to an LRU list. A use moves the node to the front of the next count's list. I evict the last node of the smallest count's list, before inserting. The smallest count is 1 after an insertion, and it rises by exactly one when its last key is used, so nothing is ever searched for."
