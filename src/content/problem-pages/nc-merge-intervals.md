---
problemId: nc-merge-intervals
title: Merge Intervals
source: neetcode
sourceUrl: https://leetcode.com/problems/merge-intervals/
difficulty: medium
patterns: [intervals, sorting]
relatedLessons: [a2-intervals, a2-sorting-based, a3-comparator-sorting, a2-difference-arrays, a8-connected-components]
companies: []
timeToSolve: 20
---

## 1. Problem restatement

You get a list of intervals `[start, end]`. Some of them overlap. Replace every group of overlapping intervals by one interval that covers exactly the same range. Return the intervals that are left. No two of them may overlap, and together they must cover the same points as the input.

**Example 1**

- Input: `intervals = [[1, 3], [2, 6], [8, 10], [15, 18]]`
- Output: `[[1, 6], [8, 10], [15, 18]]`
- Why: `[1, 3]` and `[2, 6]` share the points from 2 to 3, so they become `[1, 6]`. The other two are on their own.

**Example 2**

- Input: `intervals = [[4, 7], [1, 4]]`
- Output: `[[1, 7]]`
- Why: both contain the point 4. One shared point counts as an overlap here.

**What the problem statement guarantees**

- There is at least one interval, and there are at most 10^4.
- `0 <= start <= end <= 10^4`. So an interval may consist of a single point, such as `[5, 5]`.
- Intervals that only touch, such as `[1, 4]` and `[4, 5]`, are considered overlapping.

The statement does not say that the input is in any order. It also does not say in which order to return the result.

## 2. Practice first: try it before reading on

If you have not solved this problem yourself yet, stop here. The final code has one loop. But it is easy to write a loop that looks the same and is wrong for one kind of input.

**How to practise**

1. Set a timer for 20 minutes and talk out loud.
2. Solve `[[6, 8], [1, 4], [10, 12], [2, 3], [4, 7]]` by hand. Watch in which order you look at the intervals.
3. Say a slow solution that is certainly correct. What does it do again and again?
4. Write down one input in which three intervals become one, although the first and the last do not overlap.
5. Write down one input in which an interval lies completely inside another. Trace your code on both.

Open a hint only after two minutes without progress. After each hint, close it and try again before opening the next one.

> [!HINT] Hint 1: a small nudge
> Draw the intervals as bars and read them from left to right. When do you know for sure that a merged bar is finished, and that nothing later can make it longer?

> [!HINT] Hint 2: the kind of tool you need
> You know that a bar is finished if every interval that is still to come starts after its end. In which order must the intervals come, so that you can see this from the next one alone?

> [!HINT] Hint 3: almost the whole plan
> Sort by start. Keep the block that you are building. If the next interval starts after the block's end, the block is finished and a new one begins. Otherwise the interval belongs to the block. Think carefully about the new end of the block when the interval lies inside it.

**Check yourself before revealing the walkthrough**

- [ ] `[[1, 10], [2, 3]]` gives `[[1, 10]]`, not `[[1, 3]]`
- [ ] `[[1, 4], [4, 5]]` gives `[[1, 5]]`, and `[[0, 0], [1, 1]]` stays as it is
- [ ] My code does not depend on the order of the input
- [ ] I can explain why I never have to change a block that is already finished
- [ ] I know whether my code changes the rows of the input

## 3. Interview script: understand the problem (≈3 min)

The word "overlap" needs a definition, and the output needs one too. Get both before you write anything.

**Me:** I get intervals with a start and an end, and I return the smallest set of intervals that covers the same points. Do two intervals overlap if they only share an end point, like `[1, 4]` and `[4, 5]`?

**Interviewer:** Yes, they count as overlapping. The result is `[1, 5]`.

**Me:** So both ends belong to the interval. What about `[1, 2]` and `[3, 4]`? With whole numbers, there is nothing between them.

**Interviewer:** They share no point. Leave them separate.

**Me:** Good, so I must not merge over a gap of one. Can the start be equal to the end?

**Interviewer:** Yes, an interval can be a single point.

**Me:** Is the input sorted?

**Interviewer:** No.

**Me:** And the output? Does its order matter?

**Interviewer:** The statement says nothing about it. What would you return?

**Me:** I'd return the blocks from left to right. That is the natural order for a reader, and it's also the order in the examples. May I change the input array, or its rows?

**Interviewer:** Better not.

**Me:** Then I return new rows. Let me do an example by hand: `[[6, 8], [1, 4], [10, 12], [2, 3], [4, 7]]`.

```text
time        1   2   3   4   5   6   7   8   9   10  11  12
[1, 4]      [===========]
[2, 3]          [===]
[4, 7]                  [===========]
[6, 8]                          [=======]
[10, 12]                                        [=======]
```

**Me:** `[1, 4]` contains `[2, 3]`. `[4, 7]` touches it at 4, so we are at `[1, 7]`. `[6, 8]` starts inside that, so `[1, 8]`. Then there is a gap, and `[10, 12]` stays alone. The answer is `[[1, 8], [10, 12]]`. Two things to notice: `[1, 4]` and `[6, 8]` share no point, and still they end up in the same block, because `[4, 7]` connects them. And I drew the bars sorted by their start, without thinking about it.

An interval that contains both of its ends, like here, is called **closed**. In the drawing both ends are square brackets.

### Given constraints

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ n ≤ 10^4, for n intervals | There is always at least one block. Comparing all pairs once is about 5 · 10^7 tests, which is possible. Doing that again after every merge is not. |
| 0 ≤ start ≤ end ≤ 10^4 | Points such as `[5, 5]` are legal. No negative numbers. The range is small enough for an array with one entry per point. |
| Touching intervals overlap | An interval belongs to a block if its start is ≤ the block's end. Only a strictly larger start is a gap. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| `[1, 2]` and `[3, 4]` stay separate | I compare the numbers as they are. No "+ 1" anywhere. |
| The input is in no particular order | Any solution that reads from left to right has to create that order first. |
| The input should not be changed | The blocks in the result are new rows, since I will change their ends. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| I return the blocks sorted by start | The statement does not promise that any order is accepted. The examples show this one, so it is the safe choice. |
| Every row has exactly two numbers and is not null | The constraints say so, and I add no checks for it. |

### Edge cases I will keep in mind

- One interval, and one single point: `[[5, 9]]`, `[[5, 5]]`.
- An interval inside another: `[[1, 10], [2, 3], [4, 5]]`.
- Touching: `[[1, 4], [4, 5]]`.
- Neighbours without a common point: `[[3, 4], [1, 2]]` and `[[0, 0], [1, 1]]`.
- The same interval several times: `[[2, 6], [2, 6], [2, 6]]`.
- The same start with different ends: `[[2, 3], [2, 6]]`.

The question list follows [[a14-clarifying-requirements|Clarifying Requirements]].

## 4. Think out loud: from first idea to best solution

> "The definition gives a first solution: as long as two intervals overlap, replace them by their union. That starts over after each merge, up to n times. Better: finish one block completely before I touch the next. That's quadratic. What costs time there is looking for the next interval in the whole list. If the list is sorted by start, the next interval is the next row."

### Approach 1: Merge any overlapping pair, start over (too slow)

#### What I say out loud

> "I keep a list of blocks. I look for two that overlap, replace them by one, and begin again from the front. When a complete search finds nothing, I'm done. It's correct by definition. But each search can cost n squared, and there can be n merges, so it's cubic."

#### Intuition

First the test for one pair. Two closed intervals a and b share **no** point only if one of them is over before the other starts: `a.end < b.start` or `b.end < a.start`. Turned around, they overlap if `a.start <= b.end` and `b.start <= a.end`.

If they overlap, their union has no hole. It is the interval from the smaller start to the larger end. So one row can replace two, and no point is gained or lost.

Why start over? Because the union is larger than its parts. It may now reach a block that was tested before without success.

#### Algorithm

1. Copy the rows into a list.
2. Look for the first pair i < j that overlaps. If there is one, replace row i by the union, remove row j, and repeat step 2 from the beginning.
3. If there is no such pair, sort the list by start and return it.

#### Why it is correct

- **The covered points never change,** since each merge replaces two overlapping intervals by exactly their union.
- **At the end no two blocks overlap,** because the last search tested every pair and found nothing.
- **It ends:** each merge makes the list shorter by one.

#### Dry run

`[[6, 8], [1, 4], [10, 12], [2, 3], [4, 7]]`

| Search | List before | Pairs tested | Merge | List after |
|---|---|---|---|---|
| 1 | [6, 8], [1, 4], [10, 12], [2, 3], [4, 7] | 4 | [6, 8] + [4, 7] → [4, 8] | [4, 8], [1, 4], [10, 12], [2, 3] |
| 2 | [4, 8], [1, 4], [10, 12], [2, 3] | 1 | [4, 8] + [1, 4] → [1, 8] | [1, 8], [10, 12], [2, 3] |
| 3 | [1, 8], [10, 12], [2, 3] | 2 | [1, 8] + [2, 3] → [1, 8] | [1, 8], [10, 12] |
| 4 | [1, 8], [10, 12] | 1 | none | unchanged, finished |

Search 1 shows why starting over is needed. `[6, 8]` was tested against `[1, 4]` without success. After the merge the block is `[4, 8]`, and now it does touch `[1, 4]`.

#### Java code

```java title="Approach 1: merge any overlapping pair, start over (only for small n)"
import java.util.ArrayList;
import java.util.List;

class Solution {
    public int[][] merge(int[][] intervals) {
        List<int[]> blocks = new ArrayList<>();
        for (int[] interval : intervals) {
            blocks.add(interval.clone());        // copies: the input stays as it is
        }
        while (mergeOnePair(blocks)) {
            // look again from the beginning until no two blocks overlap
        }
        blocks.sort((a, b) -> Integer.compare(a[0], b[0]));   // report them from left to right
        return blocks.toArray(new int[0][]);
    }

    /** Finds one overlapping pair and replaces it by its union. False if there is none. */
    private static boolean mergeOnePair(List<int[]> blocks) {
        for (int i = 0; i < blocks.size(); i++) {
            for (int j = i + 1; j < blocks.size(); j++) {
                int[] a = blocks.get(i), b = blocks.get(j);
                if (a[0] <= b[1] && b[0] <= a[1]) {
                    a[0] = Math.min(a[0], b[0]);
                    a[1] = Math.max(a[1], b[1]);
                    blocks.remove(j);
                    return true;
                }
            }
        }
        return false;
    }
}
```

#### Time complexity

**O(n³) in the worst case.** There can be n − 1 merges, and each one can need a search through about n² / 2 pairs. Such inputs exist: put n / 2 separate points at the front and a chain of touching intervals behind them. Each search first tests the points against everything, and then finds one pair in the chain. I counted the tests for this input:

| n | Pair tests |
|---|---|
| 200 | 1,000,099 |
| 400 | 8,000,199 |
| 800 | 64,000,399 |

Twice the size means eight times the work, about n³ / 8. For n = 10^4 that would be about 1.25 · 10^11 tests, far too many. The final sort does not matter next to this.

#### Space complexity

**O(n) auxiliary space** for the copied rows, which later become the result.

#### The bridge to the next approach

> "After each merge I forget everything and test the same pairs again. The points at the front are tested n / 2 times, always without success. What would I have to know to be finished with a block for good? That nothing outside of it can reach it. So let me work on one block only, and let it grow until nothing more fits. If I always begin with the smallest start that is left, there's a bonus: nothing can come in from the left, so I only have to watch the right end."

### Approach 2: Grow one block at a time

#### What I say out loud

> "I take the unused interval with the smallest start. That begins a block. Then I go through all unused intervals. Each one that starts at or before the block's end belongs to it, and may move the end to the right. I repeat this until a whole pass adds nothing. Then the block is finished, and I begin the next one."

#### Intuition

Think of the intervals as nodes, and connect two of them if they overlap. That is an **overlap graph**. Everything that can be reached from a node, directly or over others, ends up in the same block. Such a group is called a [[a8-connected-components|connected component]].

```mermaid title="Overlap graph of the example: two groups, so two blocks"
flowchart LR
    A["[1, 4]"] --- B["[2, 3]"]
    A --- C["[4, 7]"]
    C --- D["[6, 8]"]
    E["[10, 12]"]
```

Notice that `[1, 4]` and `[6, 8]` have no direct line, but there is a path between them. The block of a group goes from the smallest start to the largest end in the group.

The code does not store the lines. There could be about 5 · 10^7 of them. It keeps only the current block, and asks for each unused interval whether it starts at or before the block's end.

#### Algorithm

1. Find the unused interval with the smallest start. If there is none, return the blocks.
2. Mark it as used. It is the new block.
3. Go through all unused intervals. If one starts at or before the block's end, mark it, and set the end to the larger of the two ends.
4. If step 3 added something, repeat it. Otherwise store the block and go to step 1.

#### Why it is correct

- **One test is enough.** The block began with the smallest unused start. So every unused interval starts at or after the block's start, and it overlaps the block exactly if `start <= block end`.
- **Everything that belongs to the block gets in.** The passes go on until no unused interval overlaps the block.
- **Nothing gets in that does not belong.** Each added interval shares a point with the block at that time, so the union has no hole.
- **Blocks do not overlap each other.** When a block is finished, all unused intervals start after its end. So all later blocks lie to the right of it. This also means that the result is already in the right order.

#### Dry run

`[[6, 8], [1, 4], [10, 12], [2, 3], [4, 7]]`

| Block starts with | Pass | Unused intervals, in input order | Block after the pass |
|---|---|---|---|
| [1, 4] | 1 | [6, 8]: 6 ≤ 4 no. [10, 12]: no. [2, 3]: yes, the end stays 4. [4, 7]: 4 ≤ 4 yes, the end becomes 7 | [1, 7] |
| | 2 | [6, 8]: 6 ≤ 7 yes, the end becomes 8. [10, 12]: 10 ≤ 8 no | [1, 8] |
| | 3 | [10, 12]: 10 ≤ 8 no. Nothing added, so the block is finished | [1, 8] |
| [10, 12] | 1 | none left. Finished | [10, 12] |

Returns `[[1, 8], [10, 12]]`. `[6, 8]` needed a second pass, because it came before the interval that connects it to the block.

#### Java code

```java title="Approach 2: grow one block at a time"
import java.util.ArrayList;
import java.util.List;

class Solution {
    public int[][] merge(int[][] intervals) {
        boolean[] used = new boolean[intervals.length];
        List<int[]> blocks = new ArrayList<>();
        for (int i = smallestStart(intervals, used); i != -1; i = smallestStart(intervals, used)) {
            used[i] = true;
            int[] block = intervals[i].clone();
            boolean grew = true;
            while (grew) {                       // scan until a whole pass finds nothing new
                grew = false;
                for (int j = 0; j < intervals.length; j++) {
                    // No unused interval starts before the block, so this one test is enough.
                    if (!used[j] && intervals[j][0] <= block[1]) {
                        used[j] = true;
                        block[1] = Math.max(block[1], intervals[j][1]);
                        grew = true;
                    }
                }
            }
            blocks.add(block);
        }
        return blocks.toArray(new int[0][]);
    }

    /** Index of the unused interval that starts first, or -1 if all are used. */
    private static int smallestStart(int[][] intervals, boolean[] used) {
        int best = -1;
        for (int i = 0; i < intervals.length; i++) {
            if (!used[i] && (best == -1 || intervals[i][0] < intervals[best][0])) {
                best = i;
            }
        }
        return best;
    }
}
```

#### Time complexity

**O(n²) in the worst case.** Each search for a smallest start and each pass takes n steps. How many are there? A pass either adds at least one interval, or it ends a block. So with b blocks there are at most n − b passes that add something and b that do not: n passes. There are b + 1 searches. Together that is at most 2n + 1 rounds of n steps.

For n = 10^4 this is at most about 2 · 10^8 steps. It is reached when no intervals overlap (`[0, 0]`, `[1, 1]`, …): I counted 10,001 searches and 10,000 passes. By the rough guide of 10⁸ simple steps per second that is about two seconds at worst. It may pass, but it is not what the interviewer wants.

#### Space complexity

**O(n) auxiliary space** for the `used` flags. The blocks are the output and are not counted.

#### The bridge to the next approach

> "Every round goes through all n intervals. In the first kind of round I look for the smallest start that is left. Doing that again and again is a slow way of sorting. And the passes repeat for one reason only: an interval can come before the one that connects it to the block, like `[6, 8]` before `[4, 7]`. If the intervals come in order of their start, that can't happen: `[4, 7]` comes first. So I sort once, and both kinds of rounds disappear."

### Approach 3: Sort by start, extend the last block (recommended)

#### What I say out loud

> "I sort by start and go through the list once. I hold the last block. If the next interval starts after the block's end, there's a gap, and everything that follows starts even later. So the block is finished, and a new one begins. Otherwise the interval belongs to the block, and the end becomes the larger of the two ends."

#### Intuition

Read the picture from section 3 from top to bottom. Each bar starts at or to the right of the one above it. So while you read, you only need to remember how far the current block reaches.

```text
interval   [1, 4]   [2, 3]   [4, 7]   [6, 8]   [10, 12]
test                2 > 4    4 > 4    6 > 7    10 > 8
                    no       no       no       yes: gap
reach      4        4        7        8        12
```

Each start is compared with the reach before it. The reach at `[2, 3]` stays 4. The interval lies inside the block, and it must not pull the end back to 3. That is why the code takes the maximum.

Why is it enough to look at the *last* block? The earlier blocks were closed by a gap: some interval started after their end. All intervals after that start at least as late. So nothing can reach an earlier block any more.

#### Algorithm

1. Sort a copy of the outer array by start (see [[a3-comparator-sorting|Comparator-Based Sorting]]).
2. For each interval in this order:
   - if there is no block yet, or `start > last end`: add a copy of the interval as a new block;
   - otherwise: `last end = max(last end, end)`.
3. Return the blocks.

#### Why it is correct

**Invariant:** after each step, the blocks cover exactly the points of the intervals read so far. They are sorted, and between two neighbouring blocks there is a gap. The last block has the largest end.

- **New block:** the interval starts after the last end, which is the largest end so far. So it shares no point with any block, and the gap is real.
- **Extend:** the interval starts at or after the start of the last block, because of the sorting, and at or before its end. So it shares a point with it. The union goes from the block's start to the larger of the two ends.
- **Nothing is missed:** each interval is either a new block or part of the last one. No earlier block can be involved, since all of them end before the last block starts.

At the end the invariant is the task: same points, no overlaps.

**The 20-second version to say to the interviewer:**

> "Sorted by start, an interval can only overlap the last block. All earlier blocks ended before the last one began, and this interval begins even later. So there are two cases. If it starts after the last end, it opens a new block. Otherwise I extend the last block to the maximum of both ends. The maximum matters when the interval lies inside the block. The sort is n log n, and the pass is linear."

#### Dry run

`[[6, 8], [1, 4], [10, 12], [2, 3], [4, 7]]`, sorted: `[[1, 4], [2, 3], [4, 7], [6, 8], [10, 12]]`

| Interval | Last block | start > last end? | Action | Blocks after |
|---|---|---|---|---|
| [1, 4] | none | | new block | [1, 4] |
| [2, 3] | [1, 4] | 2 > 4 no | end = max(4, 3) = 4 | [1, 4] |
| [4, 7] | [1, 4] | 4 > 4 no | end = max(4, 7) = 7 | [1, 7] |
| [6, 8] | [1, 7] | 6 > 7 no | end = max(7, 8) = 8 | [1, 8] |
| [10, 12] | [1, 8] | 10 > 8 yes | new block | [1, 8], [10, 12] |

#### Java code

```java title="Approach 3: sort by start, extend the last block (recommended)"
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

class Solution {
    public int[][] merge(int[][] intervals) {
        int[][] byStart = intervals.clone();     // the caller's array keeps its order
        Arrays.sort(byStart, (a, b) -> Integer.compare(a[0], b[0]));
        List<int[]> blocks = new ArrayList<>();
        int[] last = null;                       // the block that can still grow
        for (int[] interval : byStart) {
            if (last == null || interval[0] > last[1]) {
                last = interval.clone();         // a gap: start a new block, as a copy
                blocks.add(last);
            } else {
                last[1] = Math.max(last[1], interval[1]);
            }
        }
        return blocks.toArray(new int[0][]);
    }
}
```

`last` refers to a row that is already in the list. So changing `last[1]` also changes the block in the result. This is wanted, and it is why the row has to be a copy: without `clone()`, the code would write into the caller's rows.

#### Time complexity

**O(n log n) in the worst case.** The sort needs on the order of n log n comparisons; I counted 120,277 for 10^4 random intervals. The loop does a constant number of steps for each interval. Java sorts object arrays with a variant of merge sort, which keeps the bound in the worst case. If the input is already sorted, that sort notices it, and the whole method needs about n steps.

#### Space complexity

**O(n) auxiliary space** for the copy of the outer array and the temporary memory of Java's sort. The blocks are the output: at most n rows, if nothing overlaps.

#### The bridge to the next approach

> "If I may only compare numbers, sorting is as good as it gets. But the ends here are at most 10^4. I don't need a sort to visit small numbers in order: I can go through all points from 0 to the largest end and count how many intervals are open. That replaces the sort by an array."

### Alternative: count open intervals along a timeline

This is worth knowing for two situations: a small fixed range with very many intervals, and problems that ask *how many* intervals overlap, not only whether they do.

#### What I say out loud

> "For each point I count how many intervals start there and how many end there. Then I walk along the points and keep the number of open intervals. When it goes up from zero, a block begins. When it goes back to zero, the block ends."

#### Intuition

Walk along the number line and count the intervals that you are inside of. You enter one at its start, and leave it at its end. A block is a stretch during which the counter never drops to zero. This idea is called a **sweep**. The two arrays play the role of a [[a2-difference-arrays|difference array]].

The order at one point matters. At point 4 of the example, `[1, 4]` ends and `[4, 7]` starts. They share the point 4, so the counter must not reach 0 there. So first add the starts, then subtract the ends.

```text
point      1   2   3   4   5   6   7   8   9  10  11  12
starts    +1  +1      +1      +1              +1
ends              -1  -1          -1  -1              -1
open       1   2   1   1   1   2   1   0   0   1   1   0
           ^                           ^       ^       ^
           begin                       end     begin   end
```

The last row shows the counter after both steps. At point 4 it goes from 1 to 2 and back to 1.

#### Algorithm

1. Find the largest end. Count the starts and the ends for each point.
2. For each point t from 0 to the largest end:
   - if no interval is open and one starts at t, remember t as the start of a block;
   - add the starts at t to the counter;
   - subtract the ends at t. If there were some and the counter is now 0, store the block from the remembered start to t.

#### Why it is correct

After the starts at t are added, the counter is the number of intervals that contain t. It is positive for exactly the covered points. A block can only end at a point where some interval ends. If intervals remain open after that, the coverage goes on. If the counter is 0, no interval covers anything directly after t, so the block is complete.

This also handles `[0, 0]` and `[1, 1]`. The counter goes up and down at 0, and again at 1. That gives two blocks. An array with one "covered" flag per point could not see this gap, since both points are covered: it would report `[0, 1]`.

#### Dry run

The same input. The points without any start or end (0, 5, 9, 11) change nothing and are left out.

| t | Starts | Open after starts | Ends | Open after ends | What happens |
|---|---|---|---|---|---|
| 1 | 1 | 1 | 0 | 1 | was 0: a block starts at 1 |
| 2 | 1 | 2 | 0 | 2 | |
| 3 | 0 | 2 | 1 | 1 | |
| 4 | 1 | 2 | 1 | 1 | one ends, one starts: still open |
| 6 | 1 | 2 | 0 | 2 | |
| 7 | 0 | 2 | 1 | 1 | |
| 8 | 0 | 1 | 1 | 0 | block [1, 8] |
| 10 | 1 | 1 | 0 | 1 | was 0: a block starts at 10 |
| 12 | 0 | 1 | 1 | 0 | block [10, 12] |

#### Java code

```java title="Alternative: count open intervals along a timeline"
import java.util.ArrayList;
import java.util.List;

class Solution {
    public int[][] merge(int[][] intervals) {
        int maxEnd = 0;
        for (int[] interval : intervals) {
            maxEnd = Math.max(maxEnd, interval[1]);
        }
        int[] opens = new int[maxEnd + 1];       // opens[t]: how many intervals start at t
        int[] closes = new int[maxEnd + 1];      // closes[t]: how many end at t
        for (int[] interval : intervals) {
            opens[interval[0]]++;
            closes[interval[1]]++;
        }
        List<int[]> blocks = new ArrayList<>();
        int open = 0;                            // intervals that contain the current point
        int start = 0;
        for (int t = 0; t <= maxEnd; t++) {
            if (open == 0 && opens[t] > 0) {
                start = t;                       // the first interval of a new block
            }
            open += opens[t];                    // starts before ends: touching counts as overlap
            if (closes[t] > 0) {
                open -= closes[t];
                if (open == 0) {
                    blocks.add(new int[] {start, t});
                }
            }
        }
        return blocks.toArray(new int[0][]);
    }
}
```

#### Time complexity

**O(n + T)**, where T is the largest end. Two passes over the intervals and one over the points. With n and T both up to 10^4, that is about 3 · 10^4 steps. The sort needs about four times as many comparisons. Both are small amounts of work, so the difference only matters for much larger n.

#### Space complexity

**O(T) auxiliary space** for the two counting arrays, no matter how few intervals there are.

## 5. Comparison table

n = number of intervals, T = largest end (both at most 10^4 here). Nothing depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Merge any pair, start over | O(n³) | O(n³) | O(n) |
| 2. Grow one block at a time | O(n²) | O(n²) | O(n) |
| 3. Sort by start, extend the last block | O(n log n) | O(n log n) | O(n) |
| Alt. Count open intervals along a timeline | O(n + T) | O(n + T) | O(T) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Merge any pair, start over | Follows the definition | Repeats every test after each merge | Only as the spoken baseline |
| 2. Grow one block at a time | Shows the groups; no sorting | Quadratic | As a step in the derivation, or when "overlap" is a relation that you cannot sort by |
| 3. Sort by start, extend the last block | Short, one pass, works for any numbers | Needs the sort | The answer |
| Alt. Count open intervals along a timeline | No sorting; also tells how many overlap | Whole numbers in a small range only | Fixed small range, very many intervals |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. It is short, and its proof fits into two sentences.

**Is it optimal?** For methods that only compare numbers, yes. If you give such a method n single points `[x, x]`, the number of blocks tells you how many different values there are. Counting different values needs on the order of n log n comparisons in the worst case. The timeline is not bound by this, because it uses the numbers as array positions.

**When another one is better in practice:**

- The intervals arrive sorted already. Then only the pass is needed: O(n) time and O(1) memory besides the output.
- The range is small and fixed, and there are millions of intervals. Then the timeline wins.

**When to stop:** after Approach 3. Mention the timeline in one sentence, since the small range in the constraints invites the question. Do not code it unless you are asked.

## 7. Interview script: code it and test it

### What I say while coding

> "I clone the outer array and sort it by start. I use `Integer.compare`, so I never have to think about overflow."

> "`last` is the block that can still grow. It's null at the beginning, so the first interval always opens a block."

> "The gap test is `interval[0] > last[1]`. Strictly greater, because a shared end point counts as an overlap."

> "For a new block I clone the row. I'm going to change its end, and I don't want to write into your data."

> "In the other case I set the end to the maximum. If I wrote the interval's end there, a short interval inside a long one would cut the block off."

> "At the end I turn the list into an array with `toArray(new int[0][])`."

### Testing out loud

**Normal case:** `[[6, 8], [1, 4], [10, 12], [2, 3], [4, 7]]`. Sorted: 1–4, 2–3, 4–7, 6–8, 10–12. New block, end stays 4, end 7, end 8, gap. Returns `[[1, 8], [10, 12]]`. Correct.

**One interval:** `[[5, 9]]`. `last` is null, so it opens a block. Returns `[[5, 9]]`. Correct.

**One point:** `[[5, 5]]`. The same path. Returns `[[5, 5]]`. Correct.

**Intervals inside another:** `[[1, 10], [2, 3], [4, 5]]`. 2 > 10 no, end = max(10, 3) = 10. 4 > 10 no, end stays 10. Returns `[[1, 10]]`. Correct.

**Touching:** `[[1, 4], [4, 5]]`. 4 > 4 no, end = 5. Returns `[[1, 5]]`. Correct.

**No common point:** `[[3, 4], [1, 2]]`. Sorted: 1–2, 3–4. 3 > 2 yes, new block. Returns `[[1, 2], [3, 4]]`. In the same way `[[0, 0], [1, 1]]` stays as it is, since 1 > 0. Correct.

**The same interval three times:** `[[2, 6], [2, 6], [2, 6]]`. 2 > 6 no, twice, and the end stays 6. Returns `[[2, 6]]`. Correct.

**The same start:** `[[2, 3], [2, 6]]`. 2 > 3 no, end = max(3, 6) = 6. Returns `[[2, 6]]`. In the other order, the end would start at 6 and stay there. So ties in the sort do not matter. Correct.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | Touching ends, single points, order of input and output |
| Example by hand | 3 min | Draw bars, with one nested interval and one chain |
| Slow solution | 2 min | Merge pairs until nothing changes; say why it repeats work |
| Derive the sort | 4 min | "When is a block finished for good?" |
| Code | 6 min | Sort, one loop, two cases |
| Trace | 5 min | The normal case, nested, touching |
| Challenges and follow-ups | the rest, about 20 min | Proof for the last block, streams, two sorted lists |

**Where the time should go:** into the example. If it contains an interval inside another one, you will discover the need for the maximum yourself. If it does not, your code may pass the first example with the bug in it, because there the ends happen to increase.

**If you get stuck:**

1. Write the test for two intervals first. Then write the union of two intervals. Both are needed in every solution.
2. Draw the bars in input order, then again from left to right. Say what you remember while you read the second drawing. It is one number.
3. If you cannot decide between sorting by start and by end, try both on `[[1, 10], [2, 3], [4, 5]]`.
4. If time runs out, Approach 2 is a correct solution, and it becomes Approach 3 when you sort first.

## 9. Interviewer challenges

### About the algorithm

#### Why is it enough to compare with the last block? Could the interval not overlap an earlier one?

**What they are testing:** whether you can prove the central step.

**How to reason:** ask how an earlier block was closed. There was an interval that started after its end. Where do all later intervals start?

**What I say:** "An earlier block was closed because some interval started after its end. The list is sorted, so every interval after that one starts at least as late. So they all start after the end of that earlier block, and none of them can touch it. Only the last block is still open."

**Nuance:** the argument needs both facts: the sort by start, and the gap between the blocks. Without the sort, the same loop returns `[[4, 7]]` for `[[4, 7], [1, 4]]`, because it never looks at the start of an interval that it adds.

#### Why do you sort by start and not by end?

**What they are testing:** whether the sort key is a decision or a habit.

**How to reason:** find out what goes wrong. In order of the ends, a long interval comes late, although it starts early. It may connect blocks that are already closed.

**What I say:** "Sorted by end, `[[1, 10], [2, 3], [4, 5]]` becomes 2–3, 4–5, 1–10. The first two are separate blocks. Then 1–10 arrives and covers both. The loop only extends the last one, so it returns `[[2, 3], [4, 10]]`, which is wrong. With the start as the key, no later interval can begin before the current block."

**Nuance:** sorting by end works if you go through the list from the back and extend the *start* of the block to the left. That is the mirror image of the same algorithm.

#### Is there a faster solution than n log n?

**What they are testing:** whether you know what the lower bound depends on, and whether you read the constraints.

**How to reason:** ask where the log factor comes from: only from the sort. Then look for information that makes sorting cheaper. Here, all numbers are between 0 and 10^4.

**What I say:** "Not if I may only compare the numbers. But here they are small whole numbers. So I can count the starts and the ends for each point and sweep over the points: O(n + T) time and O(T) memory. For n = 10^4 the difference is not important, so I'd keep the sort, which also works for large numbers."

**Nuance:** with ends up to 10^9 the timeline would need arrays with a billion entries. Then you would sort the start and end events instead, and be back at n log n.

### About the code

#### Does your method change the input?

**What they are testing:** whether you know what `clone()` copies.

**How to reason:** an `int[][]` is an array of references to rows. Copying the outer array gives new references to the same rows. Sorting moves references. Extending a block writes into a row.

**What I say:** "No. The outer array is cloned, so sorting doesn't reorder yours. That copy shares the rows, so I also clone each row that becomes a block, because I change its end. The rows I only read are not copied."

**Nuance:** without the second clone, the input `[[1, 4], [2, 6]]` would be `[[1, 6], [2, 6]]` after the call. The returned answer would still be right, so an ordinary test does not find this. The tests of this page compare the input before and after.

## 10. Follow-up questions the interviewer might ask

**"The list is already sorted and without overlaps. Now add one interval."**
That is [[nc-insert-interval|Insert Interval]]. Copy the intervals that end before the new one starts, join the ones that overlap it, copy the rest. O(n) time without a sort, and O(1) auxiliary space besides the output.

**"The intervals arrive one at a time, and I may ask for the merged blocks at any moment."**
Keep the blocks in a `TreeMap` from start to end. For a new interval, look up the last block that starts at or before it. If it reaches the new interval, join them. Then remove the following blocks as long as they start at or before the new end. Each block is inserted once and removed at most once, so it is O(log n) amortized per interval, that is, on average over all insertions. O(n) space.

**"How many points or how much length is covered in total?"**
Merge first, then add up `end − start` over the blocks. Adding up the input directly would count shared parts twice. O(n log n) time. The sum can be kept while merging, so no list of blocks is needed, only the sorted copy.

**"Return the free gaps between the intervals."**
Between two neighbouring blocks there is one gap, from the end of one to the start of the next. So in the loop, whenever a new block opens, report the gap before it. O(n log n) time, O(n) space for the sort. This is how you find a time when nobody in a team has a meeting: put all their meetings into one list first.

**"What if touching intervals should stay separate?"**
Change the gap test to `start >= last end`. Then `[[1, 4], [4, 5]]` stays as it is. Single points need a new decision then: is `[4, 4]` part of `[1, 4]`? Ask before coding. The complexity is the same.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Going through the input once and joining each interval to the first block that it overlaps.** For `[[1, 2], [5, 6], [2, 5]]` this gives `[[1, 5], [5, 6]]`. The last interval connects two blocks, but the code joins it with only one of them.
- **Believing that only intervals that overlap directly belong together.** In the main example `[1, 4]` and `[6, 8]` share no point, but `[4, 7]` connects them.
- **Sorting by end.** `[[1, 10], [2, 3], [4, 5]]` becomes `[[2, 3], [4, 10]]` (see section 9).
- **Testing only on Example 1.** There, every interval that is joined also ends later than the block. A version without the maximum returns the right answer for it.

### Implementation mistakes

> [!MISTAKE] Taking the end of the interval instead of the maximum
> With `last[1] = interval[1]`, the input `[[1, 10], [2, 3]]` returns `[[1, 3]]`. The points from 3 to 10 are lost. On the main example the same bug returns `[[1, 3], [4, 8], [10, 12]]`: the block is cut off at 3, and `[4, 7]` no longer touches it.

- **`>=` in the gap test.** `[[1, 4], [4, 5]]` stays `[[1, 4], [4, 5]]`, but touching intervals must be merged.
- **Adding the row itself to the result.** Then extending the block changes the input. Use a copy.
- **Processing ends before starts in the sweep.** At a touching point the counter falls to 0 for a moment. `[[1, 4], [4, 5]]` then stays `[[1, 4], [4, 5]]`.
- **`(a, b) -> a[0] - b[0]` as comparator.** Here the numbers are between 0 and 10^4, so it cannot overflow and works. In a problem with values near ±2 · 10^9 it breaks the order. `Integer.compare` costs nothing and is always right.
- **Collecting only the last block after the loop.** Versions that add a block when it is *finished* must add the final one after the loop. Adding it when it *begins*, as here, avoids this.

## 12. Pattern recognition

**The pattern:** sort by start, then sweep from left to right with one "current block". An interval either extends the current block or opens a new one.

**Signals in the problem statement:**

- Intervals in any order, and you should join, clean up or measure what they cover together.
- The words "merge", "overlapping", "covered", "free time", "gaps".
- A chain of overlaps should count as one group.
- Comparing all pairs would work, but the result changes while you compare.

**Related problems in this list:**

- [[nc-meeting-rooms|Meeting Rooms]]: the same sort, but it only asks whether there is any overlap. Touching is allowed there.
- [[nc-insert-interval|Insert Interval]]: the input is sorted and clean, so no sort is needed.
- [[nc-non-overlapping-intervals|Non Overlapping Intervals]]: remove intervals instead of joining them.
- [[nc-partition-labels|Partition Labels]]: each letter spans an interval from its first to its last position, and overlapping spans form one part.
- [[nc-meeting-rooms-ii|Meeting Rooms II]]: the sweep with a counter, where the largest value of the counter is the answer.

**Takeaway:** sort by start, and you only ever need to remember how far the current block reaches.

## 13. 60-second revision card

**Key insight:** in order of the starts, a block is finished as soon as one interval starts after its end. So only the last block can still grow.

**Invariant:** the blocks cover exactly the intervals read so far, they are separated by gaps, and the last one has the largest end.

**Complexity:** O(n log n) time for the sort, O(n) auxiliary space. With ends up to T, a sweep over the points takes O(n + T).

**Code skeleton:**

```java title="Merge Intervals in one pass" fragment="public int[][] merge(int[][] intervals)"
int[][] s = intervals.clone();
Arrays.sort(s, (a, b) -> Integer.compare(a[0], b[0]));   // by start
List<int[]> out = new ArrayList<>();
int[] last = null;
for (int[] x : s) {
    if (last == null || x[0] > last[1]) out.add(last = x.clone());   // gap: new block
    else last[1] = Math.max(last[1], x[1]);                          // overlap: extend
}
return out.toArray(new int[0][]);
```

**Main traps:**

- Take the maximum of the ends: an interval can lie inside the block.
- Touching intervals merge: a gap needs `start > last end`.
- `[1, 2]` and `[3, 4]` share no point and stay separate.
- Clone a row before you change its end.
- Sort by start, not by end.

**What to say in one breath:** "I sort by start and keep the last block. If the next interval starts after its end, that's a gap and a new block. Otherwise I extend the block to the larger of the two ends. Earlier blocks can't be touched any more, because everything still to come starts even later. n log n for the sort, one linear pass."
