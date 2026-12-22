---
problemId: nc-merge-k-sorted-lists
title: Merge K Sorted Lists
source: neetcode
sourceUrl: https://leetcode.com/problems/merge-k-sorted-lists/
difficulty: hard
patterns: [linked-list, heap, k-way-merge, divide-and-conquer]
relatedLessons: [a4-merge-lists, a7-k-way-merge, a4-singly-linked-lists, a7-min-heap, a7-priority-queues, a3-merge-sort]
companies: []
timeToSolve: 40
---

## 1. Problem restatement

You get an array of `k` linked lists. Each list is sorted in ascending order. Join all of them into one sorted linked list and return its first node.

A list may be empty, which means that its entry in the array is `null`. The array itself may be empty too.

**Example 1:** `lists = [[1, 4, 5], [1, 3, 4], [2, 6]]` gives `[1, 1, 2, 3, 4, 4, 5, 6]`.
Every node of the three lists appears once in the result. The values 1 and 4 occur in two lists, so they occur twice in the answer.

**Example 2:** `lists = []` gives `[]`. There are no lists at all.

**Example 3:** `lists = [[]]` gives `[]`. There is one list, and it is empty.

**What the problem statement guarantees**

- 0 ≤ k ≤ 10^4, where k is the number of lists.
- Each list has between 0 and 500 nodes.
- All lists together have at most 10^4 nodes.
- −10^4 ≤ value ≤ 10^4.
- Each list is sorted in ascending order.

The judge provides the class `ListNode` with the fields `val` and `next`.

## 2. Practice first: try it before reading on

If you have not solved this yourself, stop here. There are several good solutions, and the interview is mostly about comparing them. If you have never joined *two* sorted lists, do that problem first.

**How to practise**

1. Set a timer for 40 minutes and talk out loud.
2. Write the three lists of Example 1 on paper, one below the other. Build the answer by hand and watch where you look.
3. Write any correct version. Count how often it touches one node.
4. Look for a second version with a better count, and compare the extra memory of the two.
5. Test an empty array, an array with an empty list, and a single list.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> The smallest value that is left is always the first node of one of the lists. After you take it, only one of the lists has a new first node. So why look at all the others again?

> [!HINT] Hint 2: the kind of tool you need
> There are two ways. A priority queue can hold the first node of every list and give you the smallest. Or you use the merge of two lists as a building block and think about the order in which to combine the k lists, so that no node is moved too often.

> [!HINT] Hint 3: almost the whole plan
> Put the first node of each non-empty list into a min-heap ordered by value. Repeat: take the smallest node, append it to the result, and if it has a next node, put that one into the heap. A dummy node at the front makes the appending uniform. The result is complete when the heap is empty.

**Check yourself before revealing the walkthrough**

- [ ] My code returns `[1, 1, 2, 3, 4, 4, 5, 6]` for Example 1
- [ ] It handles `[]`, `[[]]` and an empty list between two others
- [ ] It works on the given nodes and does not create a copy of each one
- [ ] The last node of the result points to `null`
- [ ] I can state the time in terms of the number of nodes *and* the number of lists

## 3. Interview script: understand the problem (≈4 min)

**Me:** The input is an array of list heads. Can an entry be `null`?

**Interviewer:** Yes, that's an empty list. The array can be empty too.

**Me:** Then I return `null` in those cases. May I reuse the nodes and change their `next` links, or do you want new nodes?

**Interviewer:** Reuse them. The input lists may be destroyed.

**Me:** And the array? One of my ideas would write intermediate results into it.

**Interviewer:** That's fine.

**Me:** For equal values, does the order matter? Example 1 has the value 1 in two lists.

**Interviewer:** No, only the values have to be sorted.

**Me:** Now the sizes. There are two: the number of lists k and the total number of nodes, which I'll call N. Both can be up to 10^4. So there may be 10^4 lists with one node each, or 20 lists with 500 nodes. I shouldn't assume that k is small.

**Interviewer:** Good point. Many people do.

**Me:** By hand on Example 1: the first nodes are 1, 1 and 2. I take a 1. Its list now starts with 4. First nodes: 4, 1, 2. I take the other 1. First nodes: 4, 3, 2. I take 2. In each step I look at one node per list, and only one of them is new. That's a repeated search for a minimum.

### Given constraints

| Constraint | How it shapes the solution |
|---|---|
| Each list is sorted | The smallest remaining value is always at the front of a list. |
| 0 ≤ k ≤ 10^4 | The empty array is legal. k can be as large as the number of nodes, so a factor of k matters. |
| 0 to 500 nodes per list | Entries may be `null`. |
| At most 10^4 nodes in total | N · log k is tiny. N · k is up to 10^8, which is on the edge. |
| −10^4 ≤ value ≤ 10^4 | A difference of two values fits in an `int`. I still compare without subtracting. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Nodes may be reused, the lists may be destroyed | No copies: the extra memory can be small. |
| The array may be changed | Merging in rounds can store its results in place. |
| The order of equal values is free | I don't need a rule for ties in the comparator. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| No node belongs to two lists | Otherwise changing one list would change another one. |
| The lists have no cycles | They are sorted and finite, so each one ends with `null`. |

### Edge cases I will keep in mind

- The array is empty.
- All lists are empty.
- Empty lists between non-empty ones.
- A single list.
- Equal values within a list and across lists.
- Negative values, and lists that do not overlap at all.
- One list is used up long before the others.
- The smallest and largest values, −10^4 and 10^4.
- Many lists with one node each.

## 4. Think out loud: from first idea to best solution

Throughout, **k** is the number of lists and **N** is the number of nodes in all lists together. The example for all approaches is Example 1:

```text
list 0    1 -> 4 -> 5
list 1    1 -> 3 -> 4
list 2    2 -> 6
```

### Approach 1: Collect all nodes and sort them

#### What I say out loud

> "The shortest correct idea ignores that the lists are sorted. I put all nodes into one array list, sort it by value, and link the nodes in that order. That's O(N log N). For 10^4 nodes it's fast. It's a baseline that works."

#### Intuition

A list of nodes is hard to sort, an array is easy. So I move the references into an array, sort them, and tie the nodes together again.

```text
collect    1  4  5 | 1  3  4 | 2  6
sort       1  1  2  3  4  4  5  6
relink     1->1->2->3->4->4->5->6->null
```

Notice the bars in the first line. Between two bars, the values are in order already. The sort is not told about that.

#### Algorithm

1. Walk through every list and add each node to `nodes`.
2. Sort `nodes` by `val`.
3. Start with a dummy node. Append the nodes one after another, always at the `tail`.
4. Set the `next` of the last node to `null`, and return `dummy.next`.

A **dummy node** is an extra node in front of the result. With it, the first append works like every other one. The [[a4-merge-lists|lesson on merging lists]] explains it in detail.

#### Why it is correct

- Each node is collected once, so the result holds exactly the given nodes.
- After the sort, each value is at most the next one, and the links follow that order.
- The last link is `null`, so the list ends. If all lists are empty, `tail` is still the dummy, and `dummy.next` is `null`.

#### Dry run

| Step | `nodes` (values) |
|---|---|
| after list 0 | 1, 4, 5 |
| after list 1 | 1, 4, 5, 1, 3, 4 |
| after list 2 | 1, 4, 5, 1, 3, 4, 2, 6 |
| after the sort | 1, 1, 2, 3, 4, 4, 5, 6 |
| after relinking | 1 → 1 → 2 → 3 → 4 → 4 → 5 → 6 → null |

#### Java code

```java title="Approach 1: collect all nodes and sort"
import java.util.ArrayList;
import java.util.List;

// ListNode is provided by the judge.
class Solution {
    public ListNode mergeKLists(ListNode[] lists) {
        List<ListNode> nodes = new ArrayList<>();
        for (ListNode head : lists) {
            for (ListNode node = head; node != null; node = node.next) {
                nodes.add(node);
            }
        }
        nodes.sort((a, b) -> Integer.compare(a.val, b.val));

        ListNode dummy = new ListNode();
        ListNode tail = dummy;
        for (ListNode node : nodes) {
            tail.next = node;
            tail = node;
        }
        tail.next = null;                  // an explicit end, whatever this node pointed to before
        return dummy.next;
    }
}
```

#### Time complexity

**O(N log N)** for the sort, plus O(N + k) for collecting and relinking. The k is there because each entry of the array is looked at, even an empty one.

In current Java versions, sorting objects recognises stretches that are in order already, so it benefits from sorted lists. For 20 lists of 500 random values I counted 55,940 comparisons. For 10^4 lists with one random value each there was nothing to benefit from: 120,353. This is how the implementation behaves; the documentation promises less.

#### Space complexity

**O(N)** for the array list. The sort may use another temporary array of up to N / 2 references. The nodes themselves are reused.

#### The bridge to the next approach

> "It works, but it needs memory for all nodes and throws away what I know. In a sorted list, the first node is its smallest. So the smallest of all remaining nodes is one of the k first nodes. I don't have to sort, I only have to compare the fronts. And I can link the winner directly, so no array is needed."

### Approach 2: Compare the first nodes of all lists (too many comparisons for large k)

#### What I say out loud

> "In each step I look at the current first node of each list, take the smallest one, append it, and move that list one node forward. That is how I did it by hand. It needs no extra memory. The cost is one scan over k lists for each of the N nodes."

#### Intuition

Put one finger on the first node of every list. The smallest value under a finger is the next one of the answer. Move only that finger.

```text
          step 1        step 2        step 3
list 0    [1] 4  5       1 [4] 5       1 [4] 5
list 1    [1] 3  4      [1] 3  4       1 [3] 4
list 2    [2] 6         [2] 6         [2] 6
take       1 (list 0)    1 (list 1)    2 (list 2)
```

Notice that from one step to the next only one finger moves. The other k − 1 values are read again, although nothing about them has changed.

#### Algorithm

1. `lists[i]` always points to the first unused node of list `i`.
2. Find the index of the list whose first node is smallest. Skip empty lists.
3. If there is none, return the result.
4. Append that node, and move `lists[i]` to its `next`. Repeat.

#### Why it is correct

**Invariant:** the result so far is sorted, and every unused node is at least as large as the last node of the result.

- Each list is sorted, so its first unused node is its smallest one. The smallest of these first nodes is the smallest unused node of all.
- Appending it keeps the result sorted, and everything left is at least as large.
- Each step uses up one node, so the loop ends after N steps, plus one step that finds nothing.

#### Dry run

| Step | First nodes before (list 0, 1, 2) | Taken | From list |
|---|---|---|---|
| 1 | 1, 1, 2 | 1 | 0 (the first of the two equal values) |
| 2 | 4, 1, 2 | 1 | 1 |
| 3 | 4, 3, 2 | 2 | 2 |
| 4 | 4, 3, 6 | 3 | 1 |
| 5 | 4, 4, 6 | 4 | 0 |
| 6 | 5, 4, 6 | 4 | 1 (now empty) |
| 7 | 5, –, 6 | 5 | 0 (now empty) |
| 8 | –, –, 6 | 6 | 2 (now empty) |
| 9 | –, –, – | none | return the result |

#### Java code

```java title="Approach 2: compare the first nodes of all lists"
// ListNode is provided by the judge.
class Solution {
    public ListNode mergeKLists(ListNode[] lists) {
        ListNode dummy = new ListNode();
        ListNode tail = dummy;
        while (true) {
            int best = smallestHead(lists);
            if (best == -1) {
                return dummy.next;         // every list is used up
            }
            tail.next = lists[best];
            tail = tail.next;
            lists[best] = lists[best].next; // this list now starts one node later
        }
    }

    /** The index of the list whose first node is smallest, or -1 if all lists are empty. */
    private static int smallestHead(ListNode[] lists) {
        int best = -1;
        for (int i = 0; i < lists.length; i++) {
            if (lists[i] != null && (best == -1 || lists[i].val < lists[best].val)) {
                best = i;
            }
        }
        return best;
    }
}
```

#### Time complexity

**O(N · k)**: N + 1 scans over k entries. Empty lists are not removed from the array, so each scan always looks at all k entries.

For 20 lists of 500 nodes that is 200,020 looks. For 10^4 lists with one node each it is 100,010,000. By the rough guide of 10^8 simple steps per second, that is about one second. It might pass, but it is the wrong direction for larger inputs.

#### Space complexity

**O(1)** extra: one dummy node and a few variables. The given array is overwritten.

#### The bridge to the next approach

> "The scan compares the same fronts again and again. Can I avoid it with something I already know? Merging *two* sorted lists needs one comparison per node and no extra memory. So I could reduce the problem to that: merge the first two lists, merge the result with the third, and so on. No scan over k lists any more."

### Approach 3: Merge the lists one after another (each node moves too often)

#### What I say out loud

> "I use the two-list merge as a building block. Start with an empty result and merge each list into it. It's easy to get right. But the result grows, and each merge walks through it again, so I expect up to N times k in the worst case."

#### Intuition

[[nc-merge-two-sorted-lists|Merging two sorted lists]] means: compare the two first nodes, append the smaller one, repeat. When one list is empty, attach the rest of the other one in a single step.

The order of the merges looks like a staircase:

```text
list 0   list 1   list 2   list 3
    \     /          |        |
    result           |        |
          \         /         |
            result            |
                  \          /
                     result
```

Notice that the nodes of list 0 take part in every merge, and those of the last list only in one.

#### Algorithm

1. `merged = null`.
2. For each list: `merged = mergeTwo(merged, list)`.
3. `mergeTwo(a, b)`: with a dummy node, append the smaller first node until one list is empty, then attach the other one.

#### Why it is correct

**Invariant:** after `i` merges, `merged` holds exactly the nodes of the first `i` lists, in sorted order.

- It starts empty, which is right for zero lists.
- `mergeTwo` gets two sorted lists and returns one sorted list with the nodes of both. When one list runs out, the rest of the other one is sorted and at least as large as everything already appended.
- Empty lists need no special case: `mergeTwo(a, null)` skips the loop and returns `a`.

#### Dry run

| Merge | `merged` before | List | `merged` afterwards | Comparisons |
|---|---|---|---|---|
| 1 | empty | 1, 4, 5 | 1, 4, 5 | 0 |
| 2 | 1, 4, 5 | 1, 3, 4 | 1, 1, 3, 4, 4, 5 | 5 |
| 3 | 1, 1, 3, 4, 4, 5 | 2, 6 | 1, 1, 2, 3, 4, 4, 5, 6 | 7 |

The values of list 0 were looked at in all three merges.

#### Java code

```java title="Approach 3: merge one list after another"
// ListNode is provided by the judge.
class Solution {
    public ListNode mergeKLists(ListNode[] lists) {
        ListNode merged = null;
        for (ListNode list : lists) {
            merged = mergeTwo(merged, list);
        }
        return merged;
    }

    private static ListNode mergeTwo(ListNode a, ListNode b) {
        ListNode dummy = new ListNode();
        ListNode tail = dummy;
        while (a != null && b != null) {
            if (a.val <= b.val) {
                tail.next = a;
                a = a.next;
            } else {
                tail.next = b;
                b = b.next;
            }
            tail = tail.next;
        }
        tail.next = a != null ? a : b;     // the rest is sorted already
        return dummy.next;
    }
}
```

#### Time complexity

**O(N · k)** in the worst case. The i-th merge can walk through all nodes of the first i lists. With k lists of equal length N / k, these lengths add up to about N · k / 2.

I counted comparisons for the largest inputs. For 10^4 lists with one node, in ascending order: 49,995,000, because each new value belongs at the very end. In descending order: only 9,999, because each new value belongs at the front. In random order: about 25 million. For 20 lists of 500 random nodes: 104,400.

#### Space complexity

**O(1)** extra: a dummy node per merge, one at a time.

#### The bridge to the next approach

> "So the order of the lists decides, and the bad case is still quadratic. There are two ways to repair this."

> "One goes back to the fingers of Approach 2. Its idea was right: only one front changes per step. What was missing is a structure that keeps the k fronts and gives me the smallest without looking at all of them. That's a min-heap."

> "The other one keeps the two-list merge and changes the *order* of the merges, so that no node takes part in too many. I'll do the heap first."

### Approach 4: Min-heap with the first node of each list (recommended)

#### What I say out loud

> "I put the first node of every non-empty list into a min-heap. Then I take the smallest node, append it, and add its successor. The heap never has more than k nodes, so each step is O(log k), and the total is O(N log k)."

#### Intuition

A **min-heap** keeps a changing set with its smallest element at the top. Reading the top is O(1), adding and removing are O(log s) for s elements. The [[a7-min-heap|heap lesson]] explains how. In Java it is `PriorityQueue`.

The heap takes over the fingers. I store the *nodes* in it, not only the values, because a node also tells me who comes next in its list.

```mermaid title="After 1, 1 and 2 were taken: the heap holds one node per list"
flowchart LR
    R["result: 1, 1, 2"]
    H["min-heap: 3, 4, 6"]
    H -->|"smallest: 3"| R
    A["list 0: 5"] -.->|"after 4"| H
    B["list 1: 4"] -.->|"after 3"| H
```

Notice that list 2 has no more nodes behind its 6. When the 6 is taken, nothing moves up, and the heap gets smaller.

Using one candidate per sorted sequence is called a **k-way merge**. The [[a7-k-way-merge|lesson]] shows it for arrays and files as well.

#### Algorithm

1. Create a min-heap that compares nodes by `val`.
2. Add the first node of each list that is not empty.
3. While the heap is not empty:
   - take the smallest node;
   - if it has a `next`, add that node to the heap;
   - append the taken node to the result.
4. Return `dummy.next`.

#### Why it is correct

**Invariant (before each step):** the heap holds exactly the first unused node of each list that is not used up.

- It is true after the setup.
- When a node is taken, its successor becomes the first unused node of that list, and it goes into the heap. The other lists do not change.
- As in Approach 2, the smallest first node is the smallest unused node of all. So the result is always sorted.

When the heap is empty, no list has an unused node, so all N nodes are in the result. The last node taken had no `next`, because otherwise the heap would not be empty. So the result ends with `null` by itself.

**The 25-second version to say to the interviewer:**

> "The next node of the answer is always the front of some list. The heap holds all fronts, so its top is the smallest unused node. When I take a node, only its own list gets a new front, and I add that one. Each node goes in once and comes out once, the heap has at most k nodes, so it's O(N log k)."

#### Dry run

The heap is written in ascending order. The `PriorityQueue` only promises where the smallest one is.

| Step | Heap before | Taken | Added | Result afterwards |
|---|---|---|---|---|
| 1 | 1, 1, 2 | 1 | 4 | 1 |
| 2 | 1, 2, 4 | 1 | 3 | 1, 1 |
| 3 | 2, 3, 4 | 2 | 6 | 1, 1, 2 |
| 4 | 3, 4, 6 | 3 | 4 | 1, 1, 2, 3 |
| 5 | 4, 4, 6 | 4 | 5 | 1, 1, 2, 3, 4 |
| 6 | 4, 5, 6 | 4 | none | 1, 1, 2, 3, 4, 4 |
| 7 | 5, 6 | 5 | none | 1, 1, 2, 3, 4, 4, 5 |
| 8 | 6 | 6 | none | 1, 1, 2, 3, 4, 4, 5, 6 |

From step 6 on, the lists run out one after the other, and the heap shrinks.

#### Java code

```java title="Approach 4: min-heap of first nodes (recommended)"
import java.util.PriorityQueue;

// ListNode is provided by the judge.
class Solution {
    public ListNode mergeKLists(ListNode[] lists) {
        PriorityQueue<ListNode> heads = new PriorityQueue<>((a, b) -> Integer.compare(a.val, b.val));
        for (ListNode head : lists) {
            if (head != null) {            // a PriorityQueue does not accept null
                heads.add(head);
            }
        }

        ListNode dummy = new ListNode();
        ListNode tail = dummy;
        while (!heads.isEmpty()) {
            ListNode smallest = heads.poll();
            if (smallest.next != null) {
                heads.add(smallest.next);  // the same list's new first node
            }
            tail.next = smallest;
            tail = smallest;
        }
        return dummy.next;
    }
}
```

#### Time complexity

**O(N log k + k)**.

- The setup looks at k entries and adds up to k nodes. As written, one by one, that is O(k log k) in the worst case. There are at most N non-empty lists, so this stays within O(N log k + k).
- The loop runs N times. Each time it removes one node and adds at most one: O(log k).

I counted 325,894 comparisons in the worst of my tests with 10^4 one-node lists, against 100 million looks in Approach 2. For 20 lists of 500 random nodes it was 82,972.

Since k can be as large as N, the bound is never worse than O(N log N), and it is better when there are few long lists.

#### Space complexity

**O(k)** for the heap. The nodes are reused.

#### The bridge to the next approach

> "This is optimal in time. The only thing left is the O(k) memory. For that I return to the second repair idea: only two-list merges, in a better order. In Approach 3, the first list took part in k merges. If I merge in pairs instead, like in a tournament, the number of lists halves in each round. Then every node takes part in only about log k merges."

### Approach 5: Merge in pairs, round by round (same time, constant extra memory)

#### What I say out loud

> "Round one: merge lists 0 and 1, lists 2 and 3, and so on. That leaves half as many lists. I repeat until one is left. Each round walks over all nodes at most once, and there are log k rounds. So it's O(N log k) again, and the results can stay in the given array, so I need no heap and no recursion."

#### Intuition

This is **divide and conquer**: solve small parts, then combine them. [[a3-merge-sort|Merge sort]] works the same way, only that here the smallest parts are the given lists.

With the five lists `[7]`, `[3]`, `[9]`, `[1]`, `[5]`, three rounds are needed:

```text
index        0          1        2        3        4
start        7          3        9        1        5
             \_________/         \_______/         |
step 1       3 7                 1 9               5
             \___________________/                 |
step 2       1 3 7 9                               5
             \_____________________________________/
step 4       1 3 5 7 9
```

Notice list 4. It has no partner in the first two rounds and waits. Nothing is lost, because it stays at its index until a merge reaches it.

#### Algorithm

1. If there are no lists, return `null`.
2. `step = 1`. While `step < k`:
   - for `i = 0, 2 · step, 4 · step, …`, as long as `i + step < k`: replace `lists[i]` by the merge of `lists[i]` and `lists[i + step]`;
   - double `step`.
3. Return `lists[0]`.

#### Why it is correct

**Invariant:** before a round with distance `step`, for each multiple `i` of `step`, `lists[i]` is the sorted merge of the original lists `i` to `i + step − 1`, as far as they exist.

- For `step = 1`, each entry is its own list.
- A round merges two neighbouring blocks of length `step` into a block of length `2 · step`. If the right block does not exist, the left one already covers everything up to the end.
- After the last round, `step ≥ k`, so `lists[0]` covers all lists.

#### Dry run

Example 1 has three lists, so there are two rounds.

| step | i | Merge | Result in `lists[i]` | Comparisons |
|---|---|---|---|---|
| 1 | 0 | [1, 4, 5] and [1, 3, 4] | 1, 1, 3, 4, 4, 5 | 5 |
| 1 | 2 | i + step = 3 is outside: list 2 waits | 2, 6 | 0 |
| 2 | 0 | [1, 1, 3, 4, 4, 5] and [2, 6] | 1, 1, 2, 3, 4, 4, 5, 6 | 7 |

With three lists, this is the same work as in Approach 3. The difference shows with many lists.

#### Java code

```java title="Approach 5: merge in pairs, round by round"
// ListNode is provided by the judge.
class Solution {
    public ListNode mergeKLists(ListNode[] lists) {
        if (lists.length == 0) {
            return null;
        }
        for (int step = 1; step < lists.length; step *= 2) {
            for (int i = 0; i + step < lists.length; i += 2 * step) {
                lists[i] = mergeTwo(lists[i], lists[i + step]);
            }
        }
        return lists[0];
    }

    private static ListNode mergeTwo(ListNode a, ListNode b) {
        ListNode dummy = new ListNode();
        ListNode tail = dummy;
        while (a != null && b != null) {
            if (a.val <= b.val) {
                tail.next = a;
                a = a.next;
            } else {
                tail.next = b;
                b = b.next;
            }
            tail = tail.next;
        }
        tail.next = a != null ? a : b;     // the rest is sorted already
        return dummy.next;
    }
}
```

#### Time complexity

**O(N log k + k)**. In each round, every node takes part in at most one merge, so a round costs at most N comparisons plus one call per pair. There are ⌈log₂ k⌉ rounds, which is 14 for k = 10^4.

The counted comparisons: 123,681 for 10^4 one-node lists in random order, and 45,968 for 20 lists of 500 random nodes. Both are lower than with the heap, which needs up to two comparisons per level when it removes an element.

#### Space complexity

**O(1)** extra: the results are written into the given array. The common recursive version, which merges the left half and the right half, uses O(log k) stack frames, about 14 here.

## 5. Comparison table

N = number of all nodes, k = number of lists. The nodes are reused in all approaches, so the result needs no new memory.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Collect and sort | O(N log N + k) | the same | O(N) |
| 2. Compare all first nodes | O(N · k) | the same | O(1) |
| 3. One after another | O(N · k) for equal lengths | O(N · k) | O(1) |
| 4. Min-heap | O(N log k + k) | the same | O(k) |
| 5. Merge in pairs | O(N log k + k) | the same | O(1), array overwritten |

None of the approaches uses hashing or random choices.

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Collect and sort | Hard to get wrong | Memory for all nodes; ignores the given order | A baseline, or a quick script |
| 2. Compare all first nodes | No extra memory, the idea is visible | One scan of k lists per node | k is at most about 5 |
| 3. One after another | Reuses the two-list merge | Early lists are walked through again and again | k is small, or a very short list joins a result from time to time |
| 4. Min-heap | One loop, one invariant; reads the lists only as far as needed | O(k) memory; a comparator | The interview answer; also for streams and files |
| 5. Merge in pairs | Constant extra memory; fewest comparisons | Two nested loops with index steps; needs all lists at once | Memory counts, or the interviewer asks for O(1) |

## 6. Which solution to give, and when to stop optimizing

Give **Approach 4**. Its loop says what the problem says: take the smallest front, replace it. It has one invariant and few places for mistakes. It also works when the lists are not complete yet, for example when they are read from files. Then mention Approach 5 as the version with constant extra memory. If you know the two-list merge by heart, Approach 5 is an equally good first answer.

**Is it optimal?** In time, yes, for algorithms that compare values. Take k lists of equal length. The number of possible ways to interleave them is so large that telling them apart takes Ω(N log k) comparisons in the worst case. For k = N this is the known bound for sorting.

The values here are small integers, so counting them would take O(N + 20,001) time. But that depends on the value range, and it would copy values instead of merging nodes.

**Where to stop:** after Approach 4 works and you have explained the trade-off with Approach 5 in two sentences. Write the second one only if asked.

## 7. Interview script: code it and test it

### What I say while coding

> "The heap holds nodes and compares them by value. I use `Integer.compare`. A subtraction would be safe for values up to 10^4, but it's a habit that breaks with large numbers."

> "First I add the heads. Some may be `null`, and `PriorityQueue` throws an exception for `null`, so I check."

> "The dummy node saves me the question whether the result is still empty. `tail` is always the last node of the result."

> "In the loop: take the smallest, add its successor if there is one, append. I read `smallest.next` before I link anything new behind it."

> "I don't need to cut off the end. The last node I take has no successor, otherwise the heap wouldn't be empty."

> "The empty array needs no special line either: the heap stays empty, and `dummy.next` is `null`."

### Testing out loud

**Example 1:** heap 1, 1, 2. Take 1, add 4. Take 1, add 3. Take 2, add 6. Take 3, add 4. Take 4, add 5. Take 4, then 5, then 6. The result is `[1, 1, 2, 3, 4, 4, 5, 6]`.

**Empty array:** `[]`. No loop runs. The result is `null`, printed as `[]`.

**All lists empty:** `[[]]` or `[[], [], []]`. Every head is `null` and is skipped. The result is `[]`.

**Empty lists in between:** `[[], [1, 3], [], [2]]`. The heap starts with 1 and 2. Take 1, add 3. Take 2. Take 3. The result is `[1, 2, 3]`.

**A single list:** `[[2, 5, 9]]`. The heap always has one node. The result is `[2, 5, 9]`, with the same nodes in the same order.

**Equal values:** `[[2, 2], [2], [2, 2]]`. The heap starts with 2, 2, 2. Whichever comes first, five nodes come out: `[2, 2, 2, 2, 2]`.

**Negative values, lists that don't overlap:** `[[4, 5], [-3, -1], [0]]`. The heap starts with −3, 0, 4. Take −3, add −1. Take −1. Take 0. Take 4, add 5. Take 5. The result is `[-3, -1, 0, 4, 5]`.

**One list ends early:** `[[1, 2, 3, 4], [9]]`. The 9 stays in the heap while 1, 2, 3 and 4 go through, and comes out last: `[1, 2, 3, 4, 9]`.

**Largest and smallest values:** `[[-10000, 10000], [-10000, 0, 10000]]` gives `[-10000, -10000, 0, 10000, 10000]`.

**Many one-node lists:** 10^4 of them. The heap starts with all 10^4 nodes and only shrinks. The method is then a heap sort, about 3 · 10^5 comparisons.

## 8. Time plan for the interview

For a 45-minute interview with this as the main question:

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 4 min | Empty lists, reuse of nodes, two sizes N and k |
| Baselines | 5 min | Collect and sort; compare all fronts; their costs |
| The improvement | 5 min | Only one front changes, so a heap; invariant |
| Code | 8 min | Approach 4, about 20 lines |
| Test | 5 min | Example 1, `[]`, `[[]]`, an empty list in between |
| Second solution | 8 min | Merging in pairs, why log k rounds, memory |
| Challenges and follow-ups | 8 min | Streams, ties, bounds |
| Buffer | 2 min | |

Put the time into the comparison. Many candidates know one of the two good solutions. Explaining both, and what each one costs, is what makes the difference.

**If you are stuck:** solve it for two lists first, and write that method down. Then ask what the simplest use of it for k lists would be. Approach 3 is a complete, correct solution, and its weakness is easy to describe. From there, "merge in pairs" is one step away.

**If the heap code confuses you:** draw three lists and put a coin on the first node of each. The coins are the content of the heap. One loop step is: pick up the smallest coin, put it on the next node.

**If time is short:** finish Approach 3 and say how pairing would change the loop. A correct slow solution with a clear improvement is better than half a heap.

## 9. Interviewer challenges

### About complexity

#### Why is it log k and not log N?

**What they are testing:** whether you know what is in the heap.

**How to reason:** count the elements that can be in it at the same time.

**What I say:** "The heap holds one node per list, never a whole list. So its size is at most k. Each of the N nodes goes in once and comes out once, and each of these operations takes O(log k)."

**Nuance:** if I put all nodes in at the start, the result is still right, but the heap has N elements. That is O(N log N) time and O(N) memory, a heap sort that ignores the given order.

#### Merging one after another also uses a linear merge. Why is it slower than merging in pairs?

**What they are testing:** whether you can count the work per node.

**How to reason:** follow one node of the first list and count its merges.

**What I say:** "In the sequence, a node of the first list goes through every merge, up to k of them. In pairs, the number of lists halves in each round, so every node goes through at most about log k merges. For 10^4 lists that is 14."

**Nuance:** the sequence is not always slow. With one-node lists in descending order I counted 9,999 comparisons, because each merge ends at once. The bound of N · k is for the worst case, and random input was at about half of it.

### About the design

#### Heap or merging in pairs: which one would you choose in real code?

**What they are testing:** judgement beyond the O-notation.

**How to reason:** same time bound, so compare the memory, the number of comparisons, and how the data arrives.

**What I say:** "If all lists are in memory, I like the pairs: no extra memory and fewer comparisons in my counts. If the lists are long files or come over a network, I take the heap. It needs only the current element of each source and produces the result from the first element on. Merging in pairs gives me the first element of the answer only in the last round."

**Nuance:** merging in pairs can use several threads in the early rounds, because the pairs are independent. The last merge is one long sequential walk, so the gain is limited.

#### Does your solution keep the order of equal values?

**What they are testing:** the term "stable", and what Java's heap promises.

**How to reason:** ask what the heap does with two nodes that compare as equal.

**What I say:** "Not across lists. `PriorityQueue` makes no promise about ties. Within one list the order is kept, because only one node of each list is in the heap at a time. If ties across lists matter, I store the index of the list and use it as the second criterion."

**Nuance:** Approaches 3 and 5 are stable, because `mergeTwo` takes from the left list when the values are equal (`<=`), and the left list always comes from smaller indices.

#### What if a list is not sorted?

**What they are testing:** whether you know which step uses the guarantee.

**How to reason:** find the sentence of the proof that breaks.

**What I say:** "Then the front of a list is not its smallest node, and a small value can hide behind a large one. The heap would output it too late. The statement guarantees sorted lists. Without that, I'd collect and sort."

**Nuance:** checking the guarantee costs only one comparison per node. In production code I might do it while adding the successor.

## 10. Follow-up questions the interviewer might ask

**"The k sorted files don't fit into memory."**
The same algorithm works. The heap holds the current record of each file, and you read the next record of a file when its record is written out. Memory is O(k) plus the read buffers, time is O(N log k). This is the merge step of external sorting. If k is larger than the number of files you can open, merge in several rounds.

**"Return only the k-th smallest element of all lists"** (call the rank r).
Run the heap loop and stop after r nodes: O(k log k + r log k) time and O(k) memory. That is what [[nc-design-twitter|Design Twitter]] does with the ten newest tweets.

**"The lists are arrays."**
A heap entry then needs three things: the value, the index of the array, and the position in it. The output is a new array of length N. The time is still O(N log k), the extra memory O(k) besides the output.

**"New lists arrive all the time, and the merged list must be ready after each one."**
Merging each new list of length m into a result of length N costs O(N + m) every time. To save work, keep several sorted lists whose lengths roughly double, and merge two of them when they reach a similar length. Then each node takes part in O(log N) merges in total. The complete answer is produced only when somebody asks for it.

**"Use several threads."**
Merge the pairs of one round in parallel. The rounds must wait for each other. The last merge alone takes O(N), so with p threads the time is about O(N log k / p + N). Splitting the last merge by value, with a binary search for the border, removes that limit, but it needs arrays and not linked lists.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Calling N the length of one list.** Say what N means. With "n nodes per list", the time is O(k · n · log k). With N as the total, it is O(N log k). Both are right, mixing them is not.
- **Assuming that k is small.** Here k can be 10^4 with one node per list. Then O(N · k) is 10^8.
- **Believing that a repeated two-list merge is linear in total.** Each single merge is linear. The sum is not.
- **Putting all nodes into the heap.** It is correct and gives away the advantage.

### Implementation mistakes

Each result below comes from making that change and running it.

> [!MISTAKE] Adding `null` heads to the heap
> `lists = [[]]` throws a `NullPointerException` in `PriorityQueue.add`. Example 1 does not show the mistake.

> [!MISTAKE] Forgetting to add the successor
> Example 1 gives `[1, 1, 2, 6]`. The values 1, 1 and 2 are the three heads. The 6 is there only because node 2 still points to it.

> [!MISTAKE] Stopping when one node is left in the heap
> With `while (heads.size() > 1)`, Example 1 gives `[1, 1, 2, 3, 4, 4, 5]`. The 6 is lost. If one list is left over, you may attach it in one step, but you have to do it.

> [!MISTAKE] Merging in pairs with a wrong step
> With `i += step` in place of `i += 2 * step`, Approach 5 merges lists that were already used up. On Example 1, my run did not end: a list is merged with a part of itself, and the links form a cycle.

> [!MISTAKE] No check for the empty array in Approach 5
> `return lists[0]` for `lists = []` throws an `ArrayIndexOutOfBoundsException`.

- **Comparing by subtraction.** `a.val - b.val` is right for these values. With −2,000,000,000 and 2,000,000,000 the difference overflows, and the merged list came out as `[2000000000, -2000000000]`.
- **No `null` check in the scan of Approach 2.** As soon as the first list is used up, reading `val` throws a `NullPointerException`.
- **The bound `i < lists.length` in Approach 5.** The partner index `i + step` then leaves the array. Example 1 fails at index 3.

## 12. Pattern recognition

**The pattern:** k-way merge. Several sorted sequences, one candidate per sequence, and a heap that names the best candidate. The [[a7-k-way-merge|lesson]] collects its variations.

**Signals in the problem statement:**

- Several inputs, each sorted by itself, and one sorted output.
- "The smallest of what is left" is asked again and again, and only one candidate changes in between.
- A building block for two inputs exists. Then ask in which order to combine k of them.

**Related problems in this list:**

- [[nc-merge-two-sorted-lists|Merge Two Sorted Lists]]: the building block of Approaches 3 and 5.
- [[nc-design-twitter|Design Twitter]]: the same heap, stopped after ten elements.
- [[nc-merge-sorted-array|Merge Sorted Array]]: two inputs in one array, merged from the back.
- [[nc-median-of-two-sorted-arrays|Median of Two Sorted Arrays]]: two sorted inputs, but only the middle is needed, so no full merge.
- [[nc-kth-largest-element-in-stream|Kth Largest Element in a Stream]]: a heap that is kept small on purpose.

**Takeaway:** compare fronts, not everything. If a set changes by one element per step and you need its minimum each time, use a heap. If you have a good method for two inputs, combine in pairs and not in a row.

## 13. 60-second revision card

**Key insight:** the next node of the answer is the front of some list, and after taking it only that list has a new front.

**Invariant:** the heap holds the first unused node of each list that is not used up.

**Complexity:** O(N log k) time for N nodes in k lists, O(k) space. Merging in pairs: the same time, O(1) extra space.

**Code skeleton:**

```java title="Merge k sorted lists, core" fragment="public ListNode mergeKLists(ListNode[] lists)"
PriorityQueue<ListNode> heads = new PriorityQueue<>((a, b) -> Integer.compare(a.val, b.val));
for (ListNode head : lists) if (head != null) heads.add(head);
ListNode dummy = new ListNode(), tail = dummy;
while (!heads.isEmpty()) {
    tail.next = heads.poll();
    tail = tail.next;
    if (tail.next != null) heads.add(tail.next);
}
return dummy.next;
```

In this compact version the new node is linked first. Its own `next` still leads into its old list, so `tail.next` is the successor to add.

**Main traps:**

- Skip `null` heads and `null` successors.
- Store nodes in the heap, not values.
- The heap has k elements, so it is log k.
- In pairs: `i + step < k`, and `i` grows by `2 * step`.

**What to say in one breath:** "I keep the first node of each list in a min-heap. I take the smallest, append it behind a dummy node, and add its successor. Each of the N nodes goes through a heap of at most k nodes, so it's O(N log k). With constant memory, I would merge the lists in pairs, which needs log k rounds."
