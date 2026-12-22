---
problemId: nc-minimum-interval-to-include-each-query
title: Minimum Interval to Include Each Query
source: neetcode
sourceUrl: https://leetcode.com/problems/minimum-interval-to-include-each-query/
difficulty: hard
patterns: [intervals, heap, sorting, offline-queries]
relatedLessons: [a7-priority-queues, a2-intervals, a10-heap-greedy, a10-sorting-greedy, a8-union-find, a3-comparator-sorting]
companies: []
timeToSolve: 40
---

## 1. Problem restatement

You are given a list of intervals `[left, right]` and a list of numbers called queries. An interval contains all integers from `left` to `right`, both ends included. Its **size** is the number of these integers, so `right − left + 1`.

For each query, find the smallest interval that contains the queried number, and report its size. If no interval contains the number, report −1. Return the answers in the order of the queries.

**Example 1**

- Input: `intervals = [[1, 4], [2, 4], [3, 6], [4, 4]]`, `queries = [2, 3, 4, 5]`
- Output: `[3, 3, 1, 4]`
- Why: 2 and 3 are in `[2, 4]`, which has size 3. The number 4 is in all four intervals, and `[4, 4]` has size 1. The number 5 is only in `[3, 6]`.

**Example 2**

- Input: `intervals = [[2, 3], [2, 5], [1, 8], [20, 25]]`, `queries = [2, 19, 5, 22]`
- Output: `[2, -1, 4, 6]`
- Why: no interval contains 19.

**What the problem statement guarantees**

- There are between 1 and 10^5 intervals and between 1 and 10^5 queries.
- 1 ≤ left ≤ right ≤ 10^7, and every query is between 1 and 10^7.

## 2. Practice first: try it before reading on

If you have not solved this problem yet, stop here and try it. Everything below this section stays hidden until you ask for it.

**How to practise**

1. Set a timer for 40 minutes and talk out loud.
2. Draw the intervals `[5, 8]`, `[1, 9]`, `[2, 6]`, `[4, 5]`, `[12, 14]` as bars. Mark the queries 7, 5, 10, 2, 5, and answer them by looking.
3. Write the version that you are sure of, and say what it costs at the limits.
4. All queries are known before you have to answer the first one. Think about what that allows.
5. Watch which intervals become useless while you go through the queries, and when.

> [!HINT] Hint 1: a small nudge
> You may answer the queries in any order, as long as you return the answers in the right one. Is there an order in which one query can use the work of the query before it?

> [!HINT] Hint 2: the kind of tool you need
> Go through the queries from the smallest number to the largest. More and more intervals have started, and some have ended. Among those that have started, you want the one with the smallest size that has not ended. A min-heap ordered by size gives you the smallest one.

> [!HINT] Hint 3: almost the whole plan
> Sort the intervals by left end. Sort the query numbers by value, and remember their positions. For each query x: add all intervals with `left ≤ x` to a min-heap as (size, right). Then remove the top as long as its right end is smaller than x. The top's size is the answer, or −1 if the heap is empty. Intervals that have ended but are not on top can stay in the heap.

**Check yourself before revealing the walkthrough**

- [ ] I get `[3, 3, 1, 4]` and `[2, -1, 4, 6]` for the examples
- [ ] I get `[4, 2, -1, 5, 2]` for the bars above
- [ ] The same query several times gets the same answer each time
- [ ] The answers are in the order of the queries, not in sorted order
- [ ] I can say why it is safe to remove an interval for good

## 3. Interview script: understand the problem (≈5 min)

**Me:** For each query I look for the smallest interval that contains it, and I return the size, not the interval itself. If two intervals have the same size, it doesn't matter which one I take?

**Interviewer:** Right, only the size is returned.

**Me:** The size counts integers, so `[4, 4]` has size 1, and `[2, 4]` has size 3. Both ends belong to the interval?

**Interviewer:** Yes.

**Me:** So a query of 4 is inside `[2, 4]` and inside `[4, 4]`. What if nothing contains the query?

**Interviewer:** Then the answer is −1.

**Me:** Can the same query occur more than once? Can intervals be equal?

**Interviewer:** Neither is excluded.

**Me:** Then I have to handle both. Are the intervals or the queries sorted?

**Interviewer:** No. The answers must be in the order of the queries.

**Me:** An important question for me: do I get all queries at once, or must I answer one before I see the next?

**Interviewer:** You get them all as an array.

**Me:** Good, so I'm free to answer them in a different order. Let me do an example by hand: intervals `[5, 8]`, `[1, 9]`, `[2, 6]`, `[4, 5]`, `[12, 14]` and queries `[7, 5, 10, 2, 5]`.

```text
position    1  2  3  4  5  6  7  8  9  10 11 12 13 14
[5, 8]                  [========]
[1, 9]      [=======================]
[2, 6]         [===========]
[4, 5]               [==]
[12, 14]                                     [=====]
queries        2        5     7        10
```

**Me:** Query 7 is in `[5, 8]` and `[1, 9]`. The sizes are 4 and 9, so 4. Query 5 is in four intervals, and the smallest is `[4, 5]` with size 2. Query 10 falls into the gap, so −1. Query 2 is in `[1, 9]` and `[2, 6]`, so 5. The second 5 gives 2 again. The result is `[4, 2, -1, 5, 2]`.

**Interviewer:** Correct. What about the limits?

**Me:** 10^5 intervals and 10^5 queries. Every query against every interval is 10^10 checks. That's too slow, so I need to reuse work between queries.

### Given constraints

Let n be the number of intervals and q the number of queries.

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ n, q ≤ 10^5 | O(n · q) is 10^10 checks, too slow. O((n + q) log n) is a few million steps. |
| 1 ≤ left ≤ right ≤ 10^7 | Sizes go up to 10^7 and fit in an `int`. Writing each interval into an array point by point could cost 10^5 · 10^7 = 10^12 steps. |
| 1 ≤ query ≤ 10^7 | Two queries can be far apart, so I jump from query to query and don't visit the numbers between them. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| All queries are given at once | I can sort them. Answering in a convenient order is called **offline** processing. |
| The answers follow the order of the queries | I sort query *positions*, so each answer finds its place. |
| Queries and intervals may repeat | Answering one query must not use up the interval. |
| −1 if nothing contains the query | An empty candidate set is a normal case. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The input arrays should not be changed | I sort a copy of the outer array. The rows themselves are only read. |

### Edge cases I will keep in mind

- One interval that is a single point: `[[7, 7]]` with query 7.
- Queries exactly at the ends and directly beside them: `[[3, 6]]` with 2, 3, 6, 7.
- The same query several times: `[[1, 5], [3, 9]]` with 4, 4, 4.
- Two intervals of the same size with different ends: `[[1, 5], [3, 7]]` with 6, 4, 2.
- A small interval that ends before the first query: `[[1, 10], [2, 3]]` with 5.
- No query is inside any interval: `[[8, 9], [8, 9]]` with 1, 20.
- The largest size: `[[1, 10000000], [10000000, 10000000]]` with 1, 10000000.

## 4. Think out loud: from first idea to best solution

> "Brute force: every query looks at every interval. If I sort the intervals by size, a query can stop at the first hit, but a query without a hit still looks at everything. I can turn that around: the smallest interval first, and it answers all open queries inside it. With a sorted set of open queries that's fast. Or I go through the queries from left to right and keep the intervals that have started in a heap. That needs only sorting and one heap, so it's what I'd write."

### Approach 1: Check every interval for every query (too slow)

#### What I say out loud

> "For each query I go through all intervals. If the number is inside, I compute the size and keep the minimum. If nothing was inside, the answer stays −1."

#### Intuition

This is the statement as a program. Two loops, one for the queries and one for the intervals.

#### Algorithm

1. For each query x: `best = −1`.
2. For each interval with `left ≤ x ≤ right`: compute `size = right − left + 1`. If `best` is −1 or `size` is smaller, set `best = size`.
3. `best` is the answer for x.

#### Why it is correct

Each query sees all intervals, uses exactly those that contain it, and keeps the smallest size. −1 can't be confused with a size, since every size is at least 1.

#### Dry run

`intervals = [[5, 8], [1, 9], [2, 6], [4, 5], [12, 14]]`, `queries = [7, 5, 10, 2, 5]`

| Query | Sizes of the intervals that contain it, in input order | Answer |
|---|---|---|
| 7 | 4, 9 | 4 |
| 5 | 4, 9, 5, 2 | 2 |
| 10 | none | −1 |
| 2 | 9, 5 | 5 |
| 5 | 4, 9, 5, 2 | 2 |

These are 25 checks. The second 5 repeats all the work of the first one.

#### Java code

```java title="Approach 1: check every interval for every query (only for small inputs)"
class Solution {
    public int[] minInterval(int[][] intervals, int[] queries) {
        int[] answer = new int[queries.length];
        for (int j = 0; j < queries.length; j++) {
            answer[j] = smallestAround(queries[j], intervals);
        }
        return answer;
    }

    /** The size of the smallest interval that contains x, or -1. */
    private static int smallestAround(int x, int[][] intervals) {
        int best = -1;
        for (int[] interval : intervals) {
            if (interval[0] <= x && x <= interval[1]) {
                int size = interval[1] - interval[0] + 1;        // both ends count
                if (best == -1 || size < best) best = size;
            }
        }
        return best;
    }
}
```

#### Time complexity

**O(n · q)**: q queries with n checks each. At the limits that is 10^10 checks. By the rough guide of 10^8 simple operations per second, that takes more than a minute.

#### Space complexity

**O(1)** beyond the answer array.

#### The bridge to the next approach

> "After finding a hit, I keep looking, because a smaller interval could still come. If the intervals were sorted by size, nothing smaller could come after a hit. Then I could stop at the first one."

### Approach 2: Sort the intervals by size, stop at the first hit (too slow)

#### What I say out loud

> "I sort the intervals by size, smallest first. For each query I walk through them, and the first interval that contains the number is the answer. That's often quick. But a query that's in no interval walks through the whole list, and the worst case stays the same."

#### Intuition

The order in which you try things can replace a comparison. In a list sorted by size, "first hit" and "smallest hit" are the same.

#### Algorithm

1. Sort the intervals by `right − left`.
2. For each query, go through this list. Return the size of the first interval that contains the query, or −1 at the end of the list.

#### Why it is correct

All intervals before the first hit don't contain the query. All intervals after it are at least as large. So the first hit has the smallest size of all intervals that contain the query.

#### Dry run

The same input. Sorted by size: `[4, 5]` (2), `[12, 14]` (3), `[5, 8]` (4), `[2, 6]` (5), `[1, 9]` (9).

| Query | Looks at | Answer |
|---|---|---|
| 7 | `[4, 5]`, `[12, 14]`, `[5, 8]`: hit | 4 |
| 5 | `[4, 5]`: hit | 2 |
| 10 | all five, no hit | −1 |
| 2 | `[4, 5]`, `[12, 14]`, `[5, 8]`, `[2, 6]`: hit | 5 |
| 5 | `[4, 5]`: hit | 2 |

That is 14 checks instead of 25. The query 10 still cost all five.

#### Java code

```java title="Approach 2: sort the intervals by size, stop at the first hit (only for small inputs)"
import java.util.Arrays;
import java.util.Comparator;

class Solution {
    public int[] minInterval(int[][] intervals, int[] queries) {
        int[][] bySize = intervals.clone();      // a new outer array: the caller's order stays as it is
        Arrays.sort(bySize, Comparator.comparingInt((int[] interval) -> interval[1] - interval[0]));

        int[] answer = new int[queries.length];
        for (int j = 0; j < queries.length; j++) {
            answer[j] = firstAround(queries[j], bySize);
        }
        return answer;
    }

    /** The size of the first interval in the list that contains x, or -1. */
    private static int firstAround(int x, int[][] bySize) {
        for (int[] interval : bySize) {
            if (interval[0] <= x && x <= interval[1]) {
                return interval[1] - interval[0] + 1;            // no later one is smaller
            }
        }
        return -1;
    }
}
```

#### Time complexity

**O(n log n + n · q)** in the worst case. If all queries lie in a gap, or only in the largest interval, every query walks through all n intervals. That is 10^10 checks again.

#### Space complexity

**O(n)** for the sorted copy of the outer array. The sort can use up to about n/2 more references as a buffer in current JDKs.

#### The bridge to the next approach

> "Each query walks past the same small intervals again. Let me swap the two loops. I take the intervals from the smallest to the largest, and each one asks: which queries are inside me and have no answer yet? They get my size, and nothing later can be better. So they are finished and can be removed. Every query is removed at most once. To find the open queries between left and right quickly, I need them in sorted order, in a structure that supports removing."

### Approach 3: Smallest interval first, it answers all open queries inside

#### What I say out loud

> "I put the different query numbers into a `TreeSet`. Then I go through the intervals, smallest first. Each interval jumps to the first open number that is at least its left end. As long as the numbers are not beyond its right end, it writes its size as their answer and removes them. Each number is removed once, so the total is O((n + q) log) steps."

#### Intuition

Imagine that the intervals arrive in the order of their size, and each one claims everything inside it that is still free. The first one to claim a number is the smallest interval that contains it.

A `TreeSet` keeps its elements sorted. `ceiling(a)` gives the smallest element that is at least a, in O(log q) steps. (See [[c1-treemap|TreeMap]], which `TreeSet` is built on.)

```text
open numbers         2     5     7     10
[4, 5]   size 2            2                  claims 5
[12, 14] size 3                               nothing open from 12 on
[5, 8]   size 4                  4            claims 7, 5 is taken
[2, 6]   size 5      5                        claims 2
[1, 9]   size 9                               2, 5, 7 taken, 10 outside
answers              5     2     4     none
```

Notice that `[1, 9]` contains three of the numbers but doesn't have to look at any of them. They are gone.

#### Algorithm

1. Sort the intervals by size.
2. Put all query numbers into a `TreeSet` called `open`. Equal queries become one element.
3. For each interval: `x = open.ceiling(left)`. While x exists and `x ≤ right`: store `size` for x, remove x, and go to the next larger open number.
4. For each query, look up the stored size. If there is none, the answer is −1.

#### Why it is correct

- **Every stored size is right.** x is only claimed by an interval that contains it. No smaller interval contains x, because that one would have come earlier and x would already have been removed.
- **No answer is missed.** If some interval contains x, then x is claimed at the latest when that interval is processed. A number without any claim is in no interval, so −1 is right.

If two intervals have the same size, it doesn't matter which one claims first.

#### Dry run

The same input. `open` starts as 2, 5, 7, 10.

| Interval | Size | open before | ceiling(left) | Claims | open after |
|---|---|---|---|---|---|
| `[4, 5]` | 2 | 2, 5, 7, 10 | 5 | 5; next is 7, too large | 2, 7, 10 |
| `[12, 14]` | 3 | 2, 7, 10 | none | nothing | 2, 7, 10 |
| `[5, 8]` | 4 | 2, 7, 10 | 7 | 7; next is 10, too large | 2, 10 |
| `[2, 6]` | 5 | 2, 10 | 2 | 2; next is 10, too large | 10 |
| `[1, 9]` | 9 | 10 | 10, too large | nothing | 10 |

Looking up 7, 5, 10, 2, 5 gives `[4, 2, -1, 5, 2]`.

#### Java code

```java title="Approach 3: smallest interval first, it answers all open queries inside"
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Map;
import java.util.TreeSet;

class Solution {
    public int[] minInterval(int[][] intervals, int[] queries) {
        int[][] bySize = intervals.clone();      // a new outer array: the caller's order stays as it is
        Arrays.sort(bySize, Comparator.comparingInt((int[] interval) -> interval[1] - interval[0]));

        TreeSet<Integer> open = new TreeSet<>(); // query points without an answer
        for (int x : queries) {
            open.add(x);
        }
        Map<Integer, Integer> sizeAt = new HashMap<>();
        for (int[] interval : bySize) {
            Integer x = open.ceiling(interval[0]);               // first open point in the interval
            while (x != null && x <= interval[1]) {
                sizeAt.put(x, interval[1] - interval[0] + 1);
                open.remove(x);                  // answered for good
                x = open.higher(x);
            }
        }

        int[] answer = new int[queries.length];
        for (int j = 0; j < queries.length; j++) {
            answer[j] = sizeAt.getOrDefault(queries[j], -1);
        }
        return answer;
    }
}
```

#### Time complexity

**O(n log n + (n + q) log q)**, plus the hash map:

- sorting the intervals: O(n log n);
- building the set: O(q log q);
- one `ceiling` per interval, and one `remove` and one `higher` per claimed number, with O(log q) each. The inner loop runs at most q times in total, because every round removes a number.

The `HashMap` costs O(q) expected, assuming that hash codes spread well. At the limits, all this is a few million steps.

#### Space complexity

**O(n + q)** for the sorted copy, the set and the map.

#### The bridge to the next approach

> "This is fast enough. But it needs a tree and a map, and I have to remove elements from a tree while I walk through it. Is there a version with less machinery? Here the intervals were in charge, and the queries waited. Let me try the opposite: the queries in sorted order, and the intervals wait. When I move from left to right, an interval is relevant from its left end on, and useless forever once I'm past its right end. Among the relevant ones I need the smallest size. New ones come in, the minimum is asked for: that's a heap."

### Approach 4: Sort both, min-heap by size (recommended)

#### What I say out loud

> "I sort the intervals by left end, and the query positions by query value. For each query, I first add all intervals that have started, as pairs of size and right end, to a min-heap ordered by size. Then I remove the top while it has already ended. What's on top now contains the query and is the smallest. I look only at the top. Ended intervals deeper in the heap do no harm."

#### Intuition

Move a vertical line from left to right, and stop at each query. An interval can contain the query x only if two things hold:

- it has **started**: `left ≤ x`. With the intervals sorted by left end, those are the first few in the list. One index is enough to find the new ones.
- it has **not ended**: `right ≥ x`. The next queries are at least as large, so an interval that has ended is out for all of them. It can be removed for good.

A **min-heap** gives the smallest entry immediately, and adds or removes one in O(log n) steps. (See [[a7-priority-queues|Priority Queues]].) It can't remove an ended interval from the middle quickly. But it doesn't have to: only the top is ever read. So an ended interval stays until it comes to the top. This is called **lazy deletion**.

```mermaid title="The life of one interval"
flowchart LR
    A["not started: left > x"] -->|"left <= x: add"| B["in the heap, not ended"]
    B -->|"smallest size: on top"| C["answers the query, stays in the heap"]
    C -->|"next query"| B
    B -->|"right < x, but not on top"| D["ended, buried: harmless"]
    B -->|"right < x and on top"| E["removed for good"]
    D -->|"comes to the top"| E
```

Notice that answering a query does not remove the interval. The next query may need it again.

#### Algorithm

1. Sort a copy of the intervals by left end.
2. Sort the positions 0 … q − 1 by the value of their query.
3. `next = 0`, and the heap is empty. For each query position j in this order, with `x = queries[j]`:
   - while `byLeft[next]` has `left ≤ x`, add its (size, right end) to the heap and increase `next`;
   - while the top has a right end smaller than x, remove it;
   - `answer[j]` = the size on top, or −1 if the heap is empty.

#### Why it is correct

**Invariant:** after both inner loops, the heap contains every interval that contains x.

- Every interval with `left ≤ x` has been added by now, because the list is sorted by left end.
- An interval was only removed when it had ended before the current or an earlier query. Those are at most x, so the removed interval doesn't contain x.

**The top contains x.** Everything in the heap has `left ≤ x`. The second loop has stopped, so the top has `right ≥ x`.

**The top is the smallest.** Its size is the minimum of the whole heap, and the heap contains all intervals that matter. The heap may contain ended ones too, but those are not smaller than the top.

If the heap is empty, no interval contains x, and −1 is right.

**The 20-second version to say to the interviewer:**

> "I answer the queries from left to right. At a query x, the heap contains all intervals that have started, except some that have ended. I remove ended ones only when they are on top. After that, the top contains x, and nothing in the heap is smaller, so it's the answer. Removing is safe because later queries are never further left."

#### Dry run

The same input. Intervals by left end: `[1, 9]`, `[2, 6]`, `[4, 5]`, `[5, 8]`, `[12, 14]`. Queries by value: 2 (position 3), 5 (1), 5 (4), 7 (0), 10 (2). The heap is written as size with right end, smallest size first.

| x, position | Added | Removed from the top | Heap after | answer |
|---|---|---|---|---|
| 2, position 3 | `[1, 9]`, `[2, 6]` | | 5 (ends 6), 9 (ends 9) | 5 |
| 5, position 1 | `[4, 5]`, `[5, 8]` | | 2 (ends 5), 4 (ends 8), 5 (ends 6), 9 (ends 9) | 2 |
| 5, position 4 | | | the same | 2 |
| 7, position 0 | | 2 (ends 5) | 4 (ends 8), 5 (ends 6), 9 (ends 9) | 4 |
| 10, position 2 | | 4 (ends 8), 5 (ends 6), 9 (ends 9) | empty | −1 |

`[12, 14]` is never added. The answer is `[4, 2, -1, 5, 2]`.

Look at x = 7 more closely:

```text
heap at x = 7      4 (ends 8)     on top, 8 >= 7: contains 7, answer 4
                   5 (ends 6)     ended, but not on top: nobody looks at it
                   9 (ends 9)
```

`[2, 6]` has ended at that moment, and it is still in the heap. It leaves at x = 10, when it comes to the top.

#### Java code

```java title="Approach 4: sort both, min-heap by size (recommended)"
import java.util.Arrays;
import java.util.Comparator;
import java.util.PriorityQueue;

class Solution {
    public int[] minInterval(int[][] intervals, int[] queries) {
        int[][] byLeft = intervals.clone();      // a new outer array: the caller's order stays as it is
        Arrays.sort(byLeft, Comparator.comparingInt((int[] interval) -> interval[0]));

        Integer[] order = new Integer[queries.length];           // query numbers, smallest point first
        for (int j = 0; j < order.length; j++) {
            order[j] = j;
        }
        Arrays.sort(order, Comparator.comparingInt((Integer j) -> queries[j]));

        PriorityQueue<int[]> heap = new PriorityQueue<>(         // {size, right end}, smallest size first
                Comparator.comparingInt((int[] entry) -> entry[0]));
        int[] answer = new int[queries.length];
        int next = 0;                            // the first interval that has not started yet
        for (int j : order) {
            int x = queries[j];
            while (next < byLeft.length && byLeft[next][0] <= x) {
                int[] interval = byLeft[next++];
                heap.add(new int[] {interval[1] - interval[0] + 1, interval[1]});
            }
            while (!heap.isEmpty() && heap.peek()[1] < x) {
                heap.poll();                     // it ended before x, so it is of no use from here on
            }
            answer[j] = heap.isEmpty() ? -1 : heap.peek()[0];
        }
        return answer;
    }
}
```

#### Time complexity

**O((n + q) log(n + q))**:

- sorting the intervals takes O(n log n), and sorting the query positions O(q log q);
- each interval is added once and removed at most once, O(log n) each. The two `while` loops run at most 2n rounds in total, not per query;
- reading the top is O(1) per query.

For n = q = 10^5 the logarithms are about 17, so this is a few million steps.

#### Space complexity

**O(n + q)** for the sorted copy, the positions and the heap, which can hold all n intervals. The answer array is the output.

#### The bridge to the alternative

> "Approach 3 had a second idea in it: a claimed query never comes back. A tree can do more than that. If elements only disappear and I only ask for the next one that is left, union-find is enough."

### Alternative: Smallest interval first, with union-find for the open queries

This is Approach 3 without the `TreeSet` and without the map. It uses only arrays after the sort. It is useful when creating many objects is a problem, and interviewers like to ask for it as a second solution.

#### What I say out loud

> "I sort the query values into an array. For each place I keep a pointer to the next open place, at first to itself. When a place gets its answer, its pointer moves one to the right. To find an open place, I follow the pointers, and shorten the path as I go. The intervals come in order of size, as before."

#### Intuition

Closed places next to each other form a group, and the group only needs to know one thing: where the next open place is. When a place is closed, its group joins the group to its right. Joining groups and finding a representative is the job of [[a8-union-find|union-find]].

Shortening the path means that each visited place jumps to the target of its target. This is called **path halving**. The next search passes the same stretch in fewer steps.

```text
place       0    1    2    3    4    5 (wall)
query       2    5    5    7    10
next        0    1    2    3    4    5      all open

after [4, 5] has claimed the places 1 and 2:
next        0    2    3    3    4    5      1 -> 2 -> 3: place 3 is open
```

Notice the extra place 5. It is never closed, so every search ends.

#### Algorithm

1. Sort the intervals by size, and sort a copy of the queries into `points`.
2. `next[p] = p` for all places 0 … q. `size[p] = −1`.
3. For each interval: find the first place whose point is ≥ `left` with binary search, and from there the first open place p. While `p < q` and `points[p] ≤ right`: set `size[p]`, close p with `next[p] = p + 1`, and go to the next open place.
4. For each query, find its place in `points` with binary search and return the size stored there.

Equal queries have several places. They lie next to each other, so an interval that contains one contains all of them. The lookup uses the first one.

#### Why it is correct

The argument is that of Approach 3: the first interval that claims a place is the smallest one that contains the point. What is new is the search. **Invariant:** following `next` from p leads to the first open place at p or to its right. Closing p sets the pointer to p + 1, and all places between the old and the new target are closed. Path halving skips only closed places.

#### Dry run

The same input. `points = [2, 5, 5, 7, 10]`.

| Interval | next before | First place ≥ left | First open place | Claims places | size after |
|---|---|---|---|---|---|
| `[4, 5]` | 0 1 2 3 4 5 | 1 | 1 | 1, 2 | −1 2 2 −1 −1 |
| `[12, 14]` | 0 2 3 3 4 5 | 5 | 5, the wall | none | −1 2 2 −1 −1 |
| `[5, 8]` | 0 2 3 3 4 5 | 1 | 3 | 3 | −1 2 2 4 −1 |
| `[2, 6]` | 0 3 3 4 4 5 | 0 | 0 | 0 | 5 2 2 4 −1 |
| `[1, 9]` | 1 4 3 4 4 5 | 0 | 4, but 10 > 9 | none | 5 2 2 4 −1 |

In the row of `[2, 6]`, `next[1]` has changed from 2 to 3. That is path halving at work, during the search of `[5, 8]`. Looking up 7, 5, 10, 2, 5 gives `[4, 2, -1, 5, 2]`.

#### Java code

```java title="Alternative: smallest interval first, union-find for the open queries"
import java.util.Arrays;
import java.util.Comparator;

class Solution {
    public int[] minInterval(int[][] intervals, int[] queries) {
        int[][] bySize = intervals.clone();      // a new outer array: the caller's order stays as it is
        Arrays.sort(bySize, Comparator.comparingInt((int[] interval) -> interval[1] - interval[0]));

        int[] points = queries.clone();
        Arrays.sort(points);
        int q = points.length;
        int[] size = new int[q];                 // size[p]: the answer for points[p]
        Arrays.fill(size, -1);
        int[] next = new int[q + 1];             // next[p] = p: open; otherwise a step towards an open place
        for (int p = 0; p <= q; p++) {
            next[p] = p;                         // place q is a wall that is never closed
        }
        for (int[] interval : bySize) {
            int p = findOpen(next, firstAtLeast(points, interval[0]));
            while (p < q && points[p] <= interval[1]) {
                size[p] = interval[1] - interval[0] + 1;
                next[p] = p + 1;                 // closed: from now on searches pass it
                p = findOpen(next, p + 1);
            }
        }

        int[] answer = new int[q];
        for (int j = 0; j < q; j++) {
            answer[j] = size[firstAtLeast(points, queries[j])];
        }
        return answer;
    }

    /** The first open place at p or to its right. Halves the path on the way. */
    private static int findOpen(int[] next, int p) {
        while (next[p] != p) {
            next[p] = next[next[p]];
            p = next[p];
        }
        return p;
    }

    /** The first position in the sorted array whose value is at least x. */
    private static int firstAtLeast(int[] sorted, int x) {
        int lo = 0, hi = sorted.length;
        while (lo < hi) {
            int mid = (lo + hi) >>> 1;
            if (sorted[mid] < x) lo = mid + 1;
            else hi = mid;
        }
        return lo;
    }
}
```

#### Time complexity

**O((n + q) log(n + q))**. The two sorts and the binary searches dominate. There are at most n + q searches for an open place. With path halving alone, they cost O(log q) each on average over the whole run (this is an amortized bound). Usually the paths are very short.

#### Space complexity

**O(n + q)** for the sorted copies, the pointers and the sizes.

## 5. Comparison table

n = number of intervals, q = number of queries. "Expected" matters only for the `HashMap` in Approach 3, assuming that hash codes spread well. In current Java versions, a crowded bucket turns into a balanced tree, so the worst case there is about O(log q) per access. That is how the JDK does it, not a promise of the API.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Check every interval for every query | O(n · q) | O(n · q) | O(1) |
| 2. Sort by size, stop at the first hit | O(n log n + n · q), less if queries hit early | O(n log n + n · q) | O(n) |
| 3. Smallest interval first, open queries in a TreeSet | O(n log n + (n + q) log q) | the same, if map accesses are at most O(log q) | O(n + q) |
| 4. Sort both, min-heap by size | O((n + q) log(n + q)) | O((n + q) log(n + q)) | O(n + q) |
| Alternative: union-find for the open queries | O((n + q) log(n + q)) | O((n + q) log(n + q)) | O(n + q) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Check every interval for every query | Nothing to get wrong; no extra space | 10^10 checks at the limits | To test the others |
| 2. Sort by size, stop at the first hit | A short change; works when queries arrive one by one | A miss costs the whole list | Few queries, or almost all are hits in small intervals |
| 3. Smallest interval first, open queries in a TreeSet | Short proof; handles equal queries by itself | A tree and a map; removing while walking | If you think of "smallest first" before you think of a sweep |
| 4. Sort both, min-heap by size | Two sorts and one heap; a well-known pattern | Needs all queries in advance; lazy deletion must be explained | The answer |
| Alternative: union-find for the open queries | Only arrays after sorting | More code; two binary searches and pointer steps | If the interviewer asks for a second way, or objects are expensive |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 4. Mention the brute force in one sentence, then say the key point: the queries may be answered in sorted order.

Approach 3 has practically the same complexity. If it is the one you found yourself, write it. It is a complete answer, too.

**Is it optimal?** For solutions that work by comparing, I don't expect anything better than sorting, and Approach 4 costs as much as sorting. Because the values are at most 10^7, a counting sort could replace the comparison sorts, but the heap's logarithm stays.

**When something else is better in practice:** if many different sets of queries come for the same intervals, sorting each set is a waste. Then prepare the intervals once, see the first follow-up.

**When to stop:** when the lazy deletion is explained and tested with an interval that ends while it is buried. The number of steps is no longer the problem.

## 7. Interview script: code it and test it

### What I say while coding

> "I copy the outer array with `clone()` and sort the copy by left end. The rows are shared, but I only read them."

> "For the queries I sort positions, `Integer[]`, by the query value. So `answer[j]` goes to the right place without any extra work."

> "The heap entries are pairs: size and right end. The size decides the order. The right end tells me whether the interval has ended. The left end is not needed any more, since everything in the heap has started."

> "In the loop, the order matters: first add, then clean the top, then read. If I cleaned first, an interval that starts and ends before x could be added afterwards and end up on top."

> "When I read the answer I use `peek`, not `poll`. The interval stays for the next query."

### Testing out loud

**Normal case:** the five intervals from the table give `[4, 2, -1, 5, 2]`. This includes an equal query, a miss, and an interval that ended while it was buried. Correct.

**A single point:** `[[7, 7]]`, query 7. Added with size 1 and right end 7. 7 < 7 is false, so it stays. The answer is `[1]`. Correct.

**At the ends and beside them:** `[[3, 6]]`, queries 2, 3, 6, 7. At 2 nothing has started: −1. At 3 the interval is added: 4. At 6 it hasn't ended: 4. At 7, 6 < 7, so it is removed: −1. The answer is `[-1, 4, 4, -1]`. Correct.

**The same query several times:** `[[1, 5], [3, 9]]`, queries 4, 4, 4. Both intervals are added at the first 4. The top has size 5 and stays there: `[5, 5, 5]`. Correct.

**The same size:** `[[1, 5], [3, 7]]`, queries 6, 4, 2. In sorted order: at 2 only the first interval is there, 5. At 4 both are there, 5. At 6 the one that ends at 5 is removed, and the other one has size 5 too. The answer is `[5, 5, 5]`. If the heap puts the interval that ends at 7 on top first, the result is the same. Correct.

**A small interval that ended early:** `[[1, 10], [2, 3]]`, query 5. Both are added in the same step. The top is size 2, but it ended at 3, so it is removed. Then size 10: `[10]`. Correct.

**No hits:** `[[8, 9], [8, 9]]`, queries 1, 20. At 1 the heap is empty. At 20 both are added and both are removed. The answer is `[-1, -1]`. Correct.

**The largest size:** `[[1, 10^7], [10^7, 10^7]]`, queries 1, 10^7. At 1 the size is 10^7. At 10^7 the second interval is added, with size 1. The answer is `[10000000, 1]`. Correct.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 4 min | Size counts both ends, equal queries, −1, all queries known in advance |
| Example by hand | 4 min | A drawing with a gap and with one interval inside another |
| Slow version in words | 2 min | 10^10 checks |
| Improve | 9 min | Sort the queries; what starts, what ends, what is asked |
| Code | 10 min | Two sorts, heap entries, add, clean, read |
| Trace | 7 min | An ended interval that is buried, an equal query |
| Challenges and follow-ups | the rest, about 9 min | Lazy deletion, queries one by one |

**Where the time should go:** the step from "each query on its own" to "queries in sorted order". Ask yourself what the next query can reuse, and draw the vertical line.

**If you get stuck:**

1. Solve it for a single query with a heap: put in everything that has started, remove from the top what has ended. Then ask what must change when x grows a little.
2. If you want to remove ended intervals from the middle of the heap, stop and ask who would ever see them.
3. If the sweep doesn't come to you, go through the intervals from the smallest to the largest. That gives Approach 3, which is also fast enough.

## 9. Interviewer challenges

### About correctness

#### The heap still contains intervals that have ended. Why is the answer right?

**What they are testing:** whether you understand lazy deletion or only copied it.

**How to reason:** separate two questions. Is the top valid? Is anything valid smaller than the top?

**What I say:** "I check the top before I use it, so the top has not ended. An ended interval below the top has a size that is not smaller than the top's. So it can't hide a better answer. It's only a waste of space until it reaches the top or the program ends."

**Nuance:** removing only one ended interval is not enough. With `if` in place of the second `while`, Example 2 returns `[2, 8, 4, 6]`. The query 19 removes only the interval of size 4. Then `[1, 8]` is on top, with size 8. It ended long before 19, but it is reported.

#### Why don't you order the heap by right end? Then the ended ones would be on top.

**What they are testing:** whether you can keep the two roles apart: what is asked, and what is cleaned up.

**How to reason:** ask what the program reads from the top.

**What I say:** "Then cleaning would be perfect, but the top would be the interval that ends first, not the smallest one. In Example 1 that gives `[4, 4, 4, 4]` and not `[3, 3, 1, 4]`. The heap must be ordered by what I want to know. The cleaning can wait."

**Nuance:** with a `TreeMap` that counts sizes and a second order by right end, one could remove everything on time. That costs more code and doesn't improve the complexity.

#### What if two intervals have the same size and the one on top ends first?

**What they are testing:** whether the comparator needs a second key.

**How to reason:** play it through with `[1, 5]` and `[3, 7]`.

**What I say:** "While both contain the query, either one gives the right size. When the first one has ended, the cleaning loop removes it as soon as it is on top, and the other one takes over. So the order among equal sizes doesn't matter."

**Nuance:** sorting equal sizes by later right end would save a few removals per query at most. The total number of removals is at most n in any case.

### About complexity

#### There are two `while` loops inside the `for`. Is that quadratic?

**What they are testing:** whether you count over the whole run.

**How to reason:** ask how often a single interval can take part in each loop.

**What I say:** "Each interval is added exactly once at most, because `next` only grows. And it can be removed only once. So both loops together make at most 2n rounds in the whole program, with O(log n) each. A single query can be expensive, but then the others are cheaper."

**Nuance:** counting the total over all rounds, not the worst single round, is called amortized analysis.

## 10. Follow-up questions the interviewer might ask

**"The queries arrive one at a time, and you must answer each one at once."**
Then I can't sort them. But the intervals are known. The answer only changes where an interval starts or right after one ends. So run the sweep once over these at most 2n places, and store the answer for each stretch between them in a sorted array. Each query is then a binary search. O(n log n) preparation, O(log n) per query, O(n) space.

**"Return the interval, not its size."**
Store the index of the interval in the heap entry as a third number. If several have the same size, ask which one is wanted. The complexity stays the same.

**"Return the largest interval that contains the query."**
Reverse the comparator, so that the largest size is on top. The lazy deletion still works, because an ended interval below the top is not larger than the top. O((n + q) log(n + q)) time.

**"How many intervals contain each query?"**
No heap is needed. Sort all left ends and all right ends separately. The count for x is the number of left ends ≤ x minus the number of right ends < x, two binary searches. O((n + q) log n) time, O(n) space.

**"Intervals are added and removed between the queries."**
A segment tree over the numbers, or over the compressed ends, can store each interval in O(log) nodes. Each node keeps a sorted multiset of sizes. A query takes the minimum along one path from the root to a leaf. About O(log² n) per change and O(log n) nodes per query. (See [[a12-segment-trees|Segment Trees]].)

**"Coordinates are small, for example at most 1000."**
Then a table with the best size for each number is enough. Fill it by going through the intervals from the smallest to the largest and writing only into empty cells. After that each query is O(1).

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Treating every query on its own.** Then nothing can be reused, and all methods end at n · q in the worst case.
- **Wanting to delete ended intervals immediately.** Searching for them inside a heap is linear. They don't disturb anyone while they are buried.
- **Removing the interval after it has answered.** It may be the answer for the next query, too.

### Implementation mistakes

Every result below comes from running the mistake.

> [!MISTAKE] Forgetting the + 1 in the size
> Example 1 gives `[2, 2, 0, 3]` instead of `[3, 3, 1, 4]`. An interval like `[4, 4]` would have size 0.

> [!MISTAKE] Not sorting the queries
> For the queries 7, 5, 10, 2, 5 from the dry run, the result is `[4, 4, -1, -1, -1]` instead of `[4, 2, -1, 5, 2]`. The interval `[4, 5]` was removed at 7 and is missing at 5. Example 1 still passes, because its queries are sorted already.

> [!MISTAKE] Taking the answer with `poll()`
> The interval is gone after one query. `[[1, 5], [3, 9]]` with 4, 4, 4 gives `[5, 7, -1]`.

- **Removing with `<=` in place of `<`:** an interval that ends exactly at x is thrown away. Example 1 gives `[3, 3, 4, 4]`.
- **Adding with `<` in place of `<=`:** an interval that starts exactly at x is missing. Example 1 gives `[4, 3, 3, 4]`.
- **Writing the answers in sorted order:** Example 2 gives `[2, 4, -1, 6]` instead of `[2, -1, 4, 6]`.
- **In Approach 3, `sizeAt.get(x)` without a default:** for a number that nobody claimed, `get` returns `null`. Converting it to `int` throws a `NullPointerException` in Example 2.

## 12. Pattern recognition

**The pattern:** offline queries and a sweep. Sort the questions, move from left to right, unlock items by one key, and keep them in a heap ordered by another key.

**Signals in the problem statement:**

- Many queries on data that doesn't change, and all queries are given at once.
- An item is relevant only for a stretch of positions: it starts to count and stops to count.
- At each position, the best of the relevant items is asked for.

**Related problems in this list:**

- [[nc-single-threaded-cpu|Single Threaded CPU]]: unlock by arrival time, choose by length. The same two orders, without expiry.
- [[nc-meeting-rooms-iii|Meeting Rooms III]]: sorted meetings and heaps for the rooms.
- [[nc-sliding-window-maximum|Sliding Window Maximum]]: the heap solution there also leaves expired entries inside until they reach the top.
- [[nc-ipo|IPO]]: unlock by capital, choose by profit.
- [[nc-car-pooling|Car Pooling]]: also a sweep over starts and ends, with a sum in place of a minimum.

The lessons [[a10-heap-greedy|Heap + Greedy]] and [[a2-intervals|Intervals]] cover the two halves of this pattern.

**Takeaway:** if you know all questions in advance, choose the order in which you answer them. Then look for things that become useless and stay useless.

## 13. 60-second revision card

**Key insight:** answer the queries from the smallest to the largest. Then intervals start one after another, and an interval that has ended never comes back.

**Invariant:** after adding and cleaning, the heap contains all intervals that contain x, and its top is one of them.

**Complexity:** O((n + q) log(n + q)) time, O(n + q) space.

**Code skeleton:**

```java title="Minimum interval: sorted queries and a heap by size" fragment="public int[] minInterval(int[][] intervals, int[] queries)"
int[][] byLeft = intervals.clone();
Arrays.sort(byLeft, Comparator.comparingInt((int[] a) -> a[0]));
Integer[] order = new Integer[queries.length];
for (int j = 0; j < order.length; j++) order[j] = j;
Arrays.sort(order, Comparator.comparingInt((Integer j) -> queries[j]));
PriorityQueue<int[]> heap = new PriorityQueue<>(Comparator.comparingInt((int[] e) -> e[0]));
int[] answer = new int[queries.length];
int next = 0;
for (int j : order) {
    int x = queries[j];
    for (; next < byLeft.length && byLeft[next][0] <= x; next++) {
        heap.add(new int[] {byLeft[next][1] - byLeft[next][0] + 1, byLeft[next][1]});
    }
    while (!heap.isEmpty() && heap.peek()[1] < x) heap.poll();
    answer[j] = heap.isEmpty() ? -1 : heap.peek()[0];
}
return answer;
```

**Main traps:**

- The size is `right − left + 1`.
- Sort positions, not values, so that the answers keep their order.
- Add first, then clean the top with `while`, then read with `peek`.
- `left ≤ x` to add, `right < x` to remove.

**What to say in one breath:** "I sort the intervals by left end and answer the queries in increasing order. A min-heap by size holds the intervals that have started. I remove the top while it has ended, and then the top is the smallest interval that contains the query. Every interval enters and leaves the heap at most once, so it's O((n + q) log(n + q))."
