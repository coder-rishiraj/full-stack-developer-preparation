---
problemId: nc-k-closest-points-to-origin
title: K Closest Points to Origin
source: neetcode
sourceUrl: https://leetcode.com/problems/k-closest-points-to-origin/
difficulty: medium
patterns: [heap, sorting, quickselect]
relatedLessons: [a7-top-k, a7-min-heap, a3-quickselect, a3-comparator-sorting, c1-priorityqueue, a14-complexity-in-interview]
companies: []
timeToSolve: 25
---

## 1. Problem restatement

You get a list of points in the plane, `points[i] = [x, y]`, and a number k. Return the k points that are closest to the origin (0, 0). Distance means the ordinary straight-line distance, √(x² + y²).

The k points may be returned in any order.

**Example 1**

- Input: `points = [[1, 3], [-2, 2]]`, `k = 1`
- Output: `[[-2, 2]]`
- Why: (1, 3) is √10 away, and (−2, 2) is √8 away. √8 is smaller.

**Example 2**

- Input: `points = [[3, 3], [5, -1], [-2, 4]]`, `k = 2`
- Output: `[[3, 3], [-2, 4]]`
- Why: the distances are √18, √26 and √20. The two smallest belong to (3, 3) and (−2, 4). `[[-2, 4], [3, 3]]` is accepted too.

**What the problem statement guarantees**

- 1 ≤ k ≤ number of points ≤ 10^4.
- All coordinates are between −10^4 and 10^4.
- The answer is unique, apart from its order.

## 2. Practice first: try it before reading on

If you have not solved this yourself yet, stop here. A correct solution is short. The interview is about the second and third solution, and about which one you would choose. Everything below this section stays hidden until you ask for it.

**How to practise**

1. Set a timer for 25 minutes and talk out loud.
2. Compute the distances in Example 2 by hand. Which part of the formula can you leave out without changing the answer?
3. Write the shortest correct solution, and state its cost in terms of n and k.
4. Look for work that your solution does and that nobody asked for.
5. Check the largest number that your distance formula can produce.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> You need the group of the k closest points, not their ranking. Suppose you have looked at some points and kept the best k of them. When a new point comes, with which one of the k do you have to compare it?

> [!HINT] Hint 2: the kind of tool you need
> The point to compare with is the farthest one of the group. If the new point wins, the farthest one leaves. Which structure shows you the largest value of a changing group?

> [!HINT] Hint 3: almost the whole plan
> Compare by x² + y². Keep a heap of at most k points with the farthest on top. Fill it with the first k points. For every later point, replace the top if the new point is closer. At the end, the heap holds the answer.

**Check yourself before revealing the walkthrough**

- [ ] My solution returns (3, 3) and (−2, 4) for Example 2, in some order
- [ ] It works when k equals the number of points
- [ ] I can explain why the square root is not needed
- [ ] I can say how large x² + y² can get, and whether it fits in an `int`

## 3. Interview script: understand the problem (≈3 min)

**Me:** I return the points themselves, not their indices or distances?

**Interviewer:** The points.

**Me:** In any order? So I don't have to sort them by distance?

**Interviewer:** Any order.

**Me:** That matters, because sorting may then be more than I need. What about ties? If two points are equally far away and only one of them fits, which one do I return?

**Interviewer:** That doesn't happen. The answer is guaranteed to be unique.

**Me:** So a tie can exist inside the group or outside it, but not across the border. Can the same point occur twice in the list?

**Interviewer:** Nothing forbids it.

**Me:** Then two copies count as two points. If the border runs between two copies, it makes no difference which copy I return. How large are the coordinates?

**Interviewer:** Up to 10^4 in absolute value.

**Me:** Then x² + y² is at most 2 · 10^8, which fits in an `int`. And I can compare squared distances instead of distances: of two numbers that aren't negative, the larger one also has the larger square root. So I need no square root and no rounding. For Example 2, that's 18, 26 and 20. The two smallest are 18 and 20.

**Interviewer:** Good. May the list be changed?

**Me:** I'd like to leave it as it is, unless you allow it.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ k ≤ n ≤ 10^4 | k can be 1, and it can be all points. Sorting 10^4 points is quick. Even n · k = 10^8 steps would pass by the rough guide of 10^8 simple steps per second. |
| −10^4 ≤ x, y ≤ 10^4 | x² + y² ≤ 2 · 10^8, which is below 2,147,483,647. An `int` is enough. |
| Any order of the result | I only need the right group. This is what makes methods faster than sorting possible. |
| The answer is unique | I need no rule for ties at the border. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Return points, not distances | I keep the `int[]` of each point and compute the distance when I need it. |
| The same point may occur twice | I work with positions in the list and not with a set of points. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The input list should keep its order | Two of my approaches move points around. They work on a copy of the outer array. |
| Returning the same `int[]` objects is fine | Copying each point would be possible, but nobody asked for it. |

### Edge cases I will keep in mind

- One point, which may be the origin itself: distance 0.
- k = n: every point is in the answer.
- Equal distances inside the group: (0, 1) and (1, 0) with k = 2.
- Several copies of one point, with k smaller than their number.
- The largest coordinates, (10000, 10000) and (−10000, −10000).

## 4. Think out loud: from first idea to best solution

Throughout, **n** is the number of points, and "distance" means the squared distance x² + y². All approaches use the same small example:

`points = [[3, 3], [5, -1], [-2, 4], [1, 2], [0, -6]]`, `k = 2`

```text
squared distance    5         18   20         26              36
point             (1,2)    (3,3) (-2,4)     (5,-1)          (0,-6)
                  [---- k = 2 ---]
```

The answer is (1, 2) and (3, 3). Everything to the right of the bracket only has to be recognised as "not in the group". Its order doesn't matter.

### Approach 1: Pick the closest point, k times

#### What I say out loud

> "The most direct idea: go through all points, take the closest one, mark it as taken, and repeat that k times. It's correct. It costs k passes over n points."

#### Intuition

This is what you would do with a map and a ruler. Finding one closest point is easy, so do it k times.

#### Algorithm

1. `taken` holds a flag for each point.
2. Repeat k times: among the points that are not taken, find the one with the smallest distance. Mark it and add it to the result.

#### Why it is correct

- Round 1 finds the closest point of all. Round 2 finds the closest of the rest, and so on. After k rounds, no point outside the result is closer than a point in it.
- The flag keeps a point from being chosen twice. Two copies of the same point have two flags, so both can be chosen.
- k ≤ n, so there is always a point left to take.

#### Dry run

| Round | Points not taken, with distance | Closest | Result so far |
|---|---|---|---|
| 1 | (3,3) 18, (5,−1) 26, (−2,4) 20, (1,2) 5, (0,−6) 36 | (1,2) | (1,2) |
| 2 | (3,3) 18, (5,−1) 26, (−2,4) 20, (0,−6) 36 | (3,3) | (1,2), (3,3) |

#### Java code

```java title="Approach 1: pick the closest point, k times"
class Solution {
    public int[][] kClosest(int[][] points, int k) {
        boolean[] taken = new boolean[points.length];
        int[][] result = new int[k][];
        for (int round = 0; round < k; round++) {
            int best = -1;
            for (int i = 0; i < points.length; i++) {
                if (!taken[i] && (best == -1 || distance(points[i]) < distance(points[best]))) {
                    best = i;
                }
            }
            taken[best] = true;
            result[round] = points[best];
        }
        return result;
    }

    /** The squared distance to the origin: at most 2 * 10^8, so it fits in an int. */
    private static int distance(int[] point) {
        return point[0] * point[0] + point[1] * point[1];
    }
}
```

#### Time complexity

**O(n · k).** Each of the k rounds looks at all n points. For n = k = 10^4 that is 10^8 looks, of which 50,005,000 are at points that are still free. By the rough guide of 10^8 simple steps per second, this passes. For a small k, such as 3, it is a perfectly good method.

#### Space complexity

**O(n)** for the flags, besides the result.

#### The bridge to the next approach

> "Every round compares the same points with each other again. In round 2, I learn once more that 26 is less than 36. If I bring all points into order once, the k closest are the first k. That's one sort instead of k passes."

### Approach 2: Sort by distance

#### What I say out loud

> "Sort the points by squared distance and return the first k. It's three lines, it's O(n log n), and I'd be happy to have it in production code. I sort a copy, so that the caller's list keeps its order."

#### Intuition

After sorting, the group you want is a prefix. The sort needs to know how to compare two points, which is the job of a [[a3-comparator-sorting|comparator]].

#### Algorithm

1. Copy the outer array. The points themselves are shared and not changed.
2. Sort the copy by squared distance.
3. Return the first k entries.

#### Why it is correct

- The comparator orders points by x² + y². The square root keeps the order of non-negative numbers, so this is also the order by real distance.
- In sorted order, no point after position k is closer than a point before it. So the first k are the k closest. Since the answer is unique, ties cannot cause a wrong choice.

#### Dry run

| Step | Points in order (distance) |
|---|---|
| Copy | (3,3) 18, (5,−1) 26, (−2,4) 20, (1,2) 5, (0,−6) 36 |
| After the sort | (1,2) 5, (3,3) 18, (−2,4) 20, (5,−1) 26, (0,−6) 36 |
| First k = 2 | (1,2), (3,3) |

#### Java code

```java title="Approach 2: sort by distance"
import java.util.Arrays;

class Solution {
    public int[][] kClosest(int[][] points, int k) {
        int[][] sorted = points.clone();            // the caller's order stays as it is
        Arrays.sort(sorted, (a, b) -> Integer.compare(distance(a), distance(b)));
        return Arrays.copyOf(sorted, k);
    }

    private static int distance(int[] point) {
        return point[0] * point[0] + point[1] * point[1];
    }
}
```

#### Time complexity

**O(n log n).** For 10^4 random points, I counted 120,342 comparisons. k plays no role: for k = 1, the sort does the same work.

#### Space complexity

**O(n)**: the copy, and the extra memory that Java's sort for objects needs. If the input may be reordered, the copy goes away, but the sort still needs up to O(n).

#### The bridge to the next approach

> "The sort also puts all the far points into order, and I throw them away. How little do I have to know about a far point? Only that k other points are closer."

> "So I go through the points once and keep the best k so far. A new point has to beat the worst of them, the farthest. If it doesn't, I can forget it at once. If it does, the farthest one leaves. So I need a group that shows me its largest distance and lets me replace it. That's a max-heap."

### Approach 3: Max-heap with the k closest so far (recommended)

#### What I say out loud

> "I keep the k closest points seen so far in a heap with the farthest one on top. The first k points go in. After that, I compare each point with the top. If it's closer, the top leaves and the new point comes in. Otherwise I skip it, and that costs one comparison."

> "It's a max-heap although I look for small distances. The heap doesn't show me the answer; it shows me the one to throw out."

#### Intuition

A **max-heap** is a tree in which each parent is at least as large as its children. So the largest value is on top. Reading it costs O(1), and replacing it costs O(log k), because a value moves along one path of the tree. The lesson [[a7-min-heap|Min Heap and Max Heap]] shows how.

Think of a guest list with k names. The farthest guest on the list is the one at risk. A newcomer needs to be closer than that guest, and nothing else counts.

```mermaid title="What happens to each point"
flowchart TD
    A["next point p"] --> B{"fewer than k points in the heap?"}
    B -- yes --> C["add p"]
    B -- no --> D{"is p closer than the top?"}
    D -- yes --> E["remove the top, add p"]
    D -- no --> F["skip p: k points are at least as close"]
```

Look at the right branch at the bottom. A skipped point never touches the heap. For a small k, most points end there.

#### Algorithm

1. Create a `PriorityQueue` of points, ordered so that the larger distance comes first.
2. For each point: if the heap has fewer than k points, add it. Otherwise, if it is closer than the top, remove the top and add it.
3. Move the k points from the heap into the result.

#### Why it is correct

**Invariant:** after each point, the heap holds the k closest of the points seen so far, or all of them if there are fewer than k.

- **While the heap fills up,** it holds all points seen.
- **A skipped point** is at least as far away as the top, so at least as far as all k points in the heap. It isn't needed for the k closest.
- **A replaced top** is farther away than the k − 1 others and the new point. So k points are closer, and it can't belong to the group. It never has to come back, because the group only gets closer.

After the last point, "seen so far" means all points.

**The 25-second version to say to the interviewer:**

> "The heap always holds the k closest points so far, with the farthest on top. A new point either loses against the top, and then k points are at least as close, so I drop it. Or it wins, and then the old top has k points that are closer. Each point costs at most one replacement in a heap of size k. So it's O(n log k) time and O(k) memory."

#### Dry run

k = 2. The top of the heap is written first.

| Point | Distance | Heap before | Decision | Heap after |
|---|---|---|---|---|
| (3,3) | 18 | empty | Fewer than 2: add | 18 |
| (5,−1) | 26 | 18 | Fewer than 2: add | 26, 18 |
| (−2,4) | 20 | 26, 18 | 20 < 26: (5,−1) leaves | 20, 18 |
| (1,2) | 5 | 20, 18 | 5 < 20: (−2,4) leaves | 18, 5 |
| (0,−6) | 36 | 18, 5 | 36 is not below 18: skip | 18, 5 |

The heap holds (3, 3) and (1, 2). Notice (−2, 4): it was in the group for a while. Being in the heap is only a promise about the points seen so far.

#### Java code

```java title="Approach 3: max-heap of size k (recommended)"
import java.util.PriorityQueue;

class Solution {
    public int[][] kClosest(int[][] points, int k) {
        // The farthest of the kept points is on top.
        PriorityQueue<int[]> heap = new PriorityQueue<>((a, b) -> Integer.compare(distance(b), distance(a)));
        for (int[] point : points) {
            if (heap.size() < k) {
                heap.offer(point);
            } else if (distance(point) < distance(heap.peek())) {
                heap.poll();
                heap.offer(point);
            }
        }
        int[][] result = new int[k][];
        for (int i = 0; i < k; i++) {
            result[i] = heap.poll();
        }
        return result;
    }

    /** The squared distance to the origin: at most 2 * 10^8, so it fits in an int. */
    private static int distance(int[] point) {
        return point[0] * point[0] + point[1] * point[1];
    }
}
```

#### Time complexity

**O(n log k) in the worst case.** Each of the n points causes at most one `poll` and one `offer`, each O(log k). Emptying the heap costs O(k log k), which is not more, since k ≤ n.

How much of that happens depends on the order of the points. Comparisons for n = 10^4, counted without emptying the heap:

| k | Random order | Farthest point first (every point replaces the top) | Sorting (same random order) |
|---|---|---|---|
| 10 | 10,500 | 69,315 | 120,342 |
| 100 | 15,944 | 133,313 | 120,342 |
| 5000 | 97,170 | 128,615 | 120,342 |

So the heap wins by a wide margin for a small k, and for a large k in a bad order it does about as much as a sort.

#### Space complexity

**O(k)** for the heap. The result has k entries too, but it is the output and doesn't count. The input is only read.

#### The bridge to the next approach

> "The heap still pays log k for each replacement, because it keeps some order inside the group. Nobody asked for that order either. The question is only 'in the group or not'. Could I split the points into near and far directly, like the partition step of quicksort? Then I'd go on only with the side in which the border lies."

### Approach 4: Quickselect

#### What I say out loud

> "I pick a random point and take its distance as the pivot. I move closer points to the front and farther ones to the back. Now I look where position k falls. If it's in the front part, the back part is out for good. If it's in the back part, the whole front part is in. I repeat with the part that contains the border, until the first k positions are the answer."

> "On average the part shrinks quickly, so the total is O(n) expected. With bad luck it can be O(n²)."

#### Intuition

Quicksort splits the data and then sorts both sides. Here one side is already decided after each split, so only one side needs more work. That is **quickselect**; the lesson [[a3-quickselect|Quickselect]] introduces it for plain numbers.

To split, two indices walk towards each other. `i` stops at a point that doesn't belong in front, `j` stops at one that doesn't belong at the back, and the two are swapped.

```text
pivot distance 20, k = 2: the border is after index 1

index      0      1      2      3      4
start     18     26     20      5     36     i stops at 26, j stops at 5
swap       18      5     20     26     36     both move on and meet at 20
end       18      5     20     26     36     j = 1, i = 3
          [ <= 20 ]            [ >= 20 ]
```

The part from 0 to j has distances of at most 20, the part from i to the end has at least 20. Position 1 is in the front part. So indices 2, 3 and 4 will not be looked at again.

#### Algorithm

1. Copy the outer array. `lo = 0`, `hi = n - 1`, and `target = k - 1`, the last position of the answer.
2. While `lo < hi`: choose a random index between them and remember that point's distance as `pivot`.
3. Set `i = lo`, `j = hi`. While `i <= j`: move `i` right over distances below the pivot, and `j` left over distances above it. If still `i <= j`, swap the two points and move both by one.
4. If `target <= j`, continue with `hi = j`. If `target >= i`, continue with `lo = i`. Otherwise stop.
5. Return the first k points.

#### Why it is correct

**What a split leaves behind:** positions `lo..j` have distances ≤ pivot, and positions `i..hi` have distances ≥ pivot. If one position lies between j and i, its distance equals the pivot.

**Invariant:** every point left of `lo` is at most as far as every point in `lo..hi`, and every point right of `hi` is at least as far. The target lies in `lo..hi`.

- Moving `hi` to j or `lo` to i keeps this, because of what the split leaves behind.
- The inner loops can't leave the range. In the first pass, the pivot itself stops both. After a swap, the swapped points stop them.
- Each round swaps at least once, so i and j both move. The range gets smaller, and the loop ends.
- At the end, everything left of the target is at most as far as the target point, and everything right of it at least as far. So the first k positions are the k closest.

#### Dry run

The code picks pivots at random. For this table I fixed the choices: index 2 first, then index 0. The points are written as distances.

| Round | lo, hi | Pivot | Before | Swaps | After | j, i | Decision for target 1 |
|---|---|---|---|---|---|---|---|
| 1 | 0, 4 | 20 | 18 26 20 5 36 | 1↔3, then 2↔2 | 18 5 20 26 36 | 1, 3 | 1 ≤ j: `hi = 1` |
| 2 | 0, 1 | 18 | 18 5 | 0↔1 | 5 18 | 0, 1 | 1 ≥ i: `lo = 1` |

Now `lo = hi = 1`, and the loop ends. The first two points have distances 5 and 18: (1, 2) and (3, 3). The swap 2↔2 exchanges the point with itself, which is harmless.

#### Java code

```java title="Approach 4: quickselect with a random pivot"
import java.util.Arrays;
import java.util.Random;

class Solution {
    private static final Random RANDOM = new Random();

    public int[][] kClosest(int[][] points, int k) {
        int[][] a = points.clone();                 // the caller's order stays as it is
        int lo = 0;
        int hi = a.length - 1;
        int target = k - 1;                         // the last position of the answer
        while (lo < hi) {
            int pivot = distance(a[lo + RANDOM.nextInt(hi - lo + 1)]);
            int i = lo;
            int j = hi;
            while (i <= j) {
                while (distance(a[i]) < pivot) {
                    i++;
                }
                while (distance(a[j]) > pivot) {
                    j--;
                }
                if (i <= j) {
                    int[] t = a[i];
                    a[i++] = a[j];
                    a[j--] = t;
                }
            }
            if (target <= j) {
                hi = j;                             // the border is in the near part
            } else if (target >= i) {
                lo = i;                             // the near part is complete
            } else {
                break;                              // the border is at a point equal to the pivot
            }
        }
        return Arrays.copyOf(a, k);
    }

    private static int distance(int[] point) {
        return point[0] * point[0] + point[1] * point[1];
    }
}
```

#### Time complexity

**O(n) expected, O(n²) in the worst case.**

- One split costs as many steps as the range has points.
- Call a pivot good if its rank is in the middle half of the range. A random pivot is good with a chance of about one half. After a good pivot, at most about 3/4 of the range is left.
- So on average two splits are enough to shrink the range to 3/4. The expected total is at most about 2n · (1 + 3/4 + (3/4)² + …) = 8n. In measurements it is less. Over 200 runs on 10^4 random points I counted about 19,700 comparisons with the pivot for k = 10, and about 33,400 for k = 5000.
- The worst case needs a very bad pivot again and again. With random choices this is extremely unlikely for any input. If the code always took the last point, a sorted list with k = 1 would trigger it: I counted 50,014,997 comparisons for 10^4 points.

Many equal distances are no problem for this kind of split, because both indices stop at equal values and the range is cut near the middle. For 10^4 copies of one point it needed 19,998 comparisons.

#### Space complexity

**O(n)** for the copy of the outer array. If I may reorder the input, it is **O(1)**: there is no recursion.

## 5. Comparison table

n = number of points, k = size of the answer. "Expected" is about the random pivot, not about the input. The result array is not counted.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Pick the closest, k times | O(n · k) | O(n · k) | O(n) |
| 2. Sort by distance | O(n log n) | O(n log n) | O(n) |
| 3. Max-heap of size k | O(n log k) | O(n log k) | O(k) |
| 4. Quickselect | O(n) | O(n²), very unlikely | O(n) copy, O(1) in place |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Pick the closest, k times | No library, easy to check | k passes | k is 1, 2 or 3 |
| 2. Sort by distance | Three lines; the result is in order | Orders points that nobody wants | k near n, or the order is wanted |
| 3. Max-heap of size k | Guaranteed bound, little memory, reads each point once | The direction of the heap must be right | The answer; also for streams |
| 4. Quickselect | Fastest on average | Reorders the data, more index details, no guarantee | Large n in memory, one question, reordering allowed |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** the heap of size k. Mention the sort first, as a complete answer in one sentence. After the heap, say that quickselect gives O(n) expected time, and offer to write it.

**Why not recommend quickselect, although its bound is better?** I weigh three things:

- **Risk.** The heap version has one comparison to get right. Quickselect has several comparisons between indices, and a wrong one gives a wrong answer or an endless loop.
- **Properties.** The heap keeps the input as it is, needs only O(k) memory, works on a stream and has a guaranteed bound.
- **Gain.** For k = 10 and random points, the heap made 10,500 comparisons and quickselect 19,700. For k = 5000 it was 97,170 against 33,400. So quickselect pays off when k is large.

**Is it optimal?** In the worst case, every point has to be looked at, since an unread point could be the closest. So O(n) is a lower bound. Quickselect reaches it in expectation. The heap is above it by a factor of log k.

**When another one is better:** if the result must be sorted, or k is close to n, sort. If the interviewer asks for the best average time, write quickselect.

**When to stop:** after the heap is traced and quickselect is explained. Write quickselect only if you are asked and at least ten minutes are left.

## 7. Interview script: code it and test it

### What I say while coding

> "First a helper for the squared distance. The comment says why `int` is enough: 10^4 squared, twice, is 2 · 10^8."

> "The heap holds the points themselves. The comparator is `Integer.compare(distance(b), distance(a))`, with b first, so the larger distance is on top. I don't write a subtraction. It would be safe with these limits, but `Integer.compare` is safe with any."

> "In the loop: as long as there are fewer than k, add. After that, compare with `peek`. Strictly closer replaces the top. On a tie I can skip."

> "At the end I poll k times. n is at least k, so the heap has exactly k points. The result comes out farthest first. Any order is allowed."

### Testing out loud

**Normal case:** the five points with k = 2. 18 and 26 fill the heap. 20 replaces 26. 5 replaces 20. 36 is skipped. The result is (3, 3), (1, 2). Correct.

**One point, the origin:** `[[0, 0]]`, k = 1. The distance is 0. It is added. Return `[[0, 0]]`. Correct.

**k = n:** `[[3, 4], [0, 0], [-1, 0]]`, k = 3. All three are added, and nothing is ever compared with the top. Return all three. Correct.

**Equal distances inside the group:** `[[0, 1], [1, 0], [5, 5]]`, k = 2. Both points with distance 1 are added. 50 is not below 1: skip. Return both. Correct.

**Copies of one point:** `[[1, 1], [1, 1], [1, 1]]`, k = 2. Two are added. The third has distance 2, which is not below 2: skip. Return two copies. Correct.

**Largest coordinates:** `[[10000, 10000], [-10000, -10000], [0, 1]]`, k = 1. The first has distance 200,000,000, no overflow. The second is a tie: skip. The third has distance 1 and replaces the top. Return `[[0, 1]]`. Correct.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | Any order, ties, copies, size of the coordinates |
| Example by hand | 2 min | Squared distances; no square root |
| Sort as the first answer | 2 min | O(n log n), and what it does too much |
| Derive the heap | 4 min | Compare with the farthest; why a max-heap |
| Code | 6 min | Approach 3 |
| Trace | 4 min | The small example, k = n, a tie |
| Quickselect | 5 min to explain, 12 min to code | The split, the side that is dropped, expected time |
| Follow-ups | 5 min | Streams, ordered output, many centres |
| Reserve | the rest | Challenges |

**Where the time should go:** the step from the sort to the heap, and an honest comparison with quickselect at the end. Many candidates know one of the two. Fewer can say when each one is better.

**If you get stuck:**

1. Code the sort. It is correct, and it passes these limits. You then have something to improve.
2. Ask yourself what you know about the point at position 5,000 of the sorted list. It is out, and that is all you use. This leads to keeping only k points.
3. If quickselect goes wrong in the details, write down in words what is true for the positions before i and after j. Then fix the code so that it matches the words.

## 9. Interviewer challenges

### About correctness

#### Why may you leave out the square root?

**What they are testing:** whether you can justify a shortcut, or only heard of it.

**How to reason:** the answer depends only on comparisons between distances. Check that no comparison changes.

**What I say:** "For non-negative numbers, a < b holds exactly when √a < √b. So each comparison gives the same result with or without the root. And without it I stay with whole numbers. There is no rounding, and two different distances can never look equal."

**Nuance:** rounding can do harm. If I cast the root to an `int`, (3, 3) with √18 and (0, 4) with √16 both become 4. For `[[3, 3], [0, 4]]` with k = 1, the second point then looks like a tie, so my heap skips it and returns (3, 3). The right answer is (0, 4).

#### What if the coordinates were up to 50,000?

**What they are testing:** whether you check the range of your numbers.

**How to reason:** compute the largest value, and compare it with 2,147,483,647.

**What I say:** "50,000² · 2 is 5 · 10^9. That overflows an `int`; in Java it becomes 705,032,704, which looks like a normal distance. So I'd compute in `long` and compare with `Long.compare`. The cast has to come before the multiplication: `(long) x * x`."

**Nuance:** the limit is at 32,767. For the point (32767, 32767), the sum is 2,147,352,578 and still fits. For (32768, 32768) it becomes −2,147,483,648, a negative distance, and that point would win.

### About complexity

#### Isn't the heap slower than sorting for large k?

**What they are testing:** whether you believe in the formula alone.

**How to reason:** compare log k with log n, and think of the constant cost of a replacement.

**What I say:** "For k close to n, log k and log n are nearly the same, so there is no gain in the bound. A replacement also costs two heap operations. In my count with n = 10,000 and k = 100, in the worst order, the heap made 133,313 comparisons and the sort 120,342. In random order the heap needed 15,944, because most points lose against the top right away. So for a large k I'd sort or use quickselect."

**Nuance:** the skip with `peek` is responsible for that. The shorter version, which always adds and then removes, made 166,621 comparisons for the same random points, more than the sort.

#### Can someone make your quickselect slow on purpose?

**What they are testing:** the difference between a random input and a random algorithm.

**How to reason:** ask what the attacker must know to build a bad input.

**What I say:** "With a fixed rule such as 'take the last point', yes. A sorted list is enough. With a random pivot, there is no input that is always bad. The expected time is O(n) for every input. The worst case O(n²) remains possible, but it needs bad luck in many rounds."

**Nuance:** if a guarantee is required, the median of medians method chooses a pivot that is always good enough, for O(n) in the worst case. It is slower in practice. The heap also has a guarantee, and it is easier to write.

## 10. Follow-up questions the interviewer might ask

**"The points arrive one by one, and I want the k closest at any time."**
The heap version does this already. Each new point costs O(log k), and the memory is O(k). To answer in between, copy the heap in O(k). Quickselect and sorting need all points first.

**"Return them from closest to farthest."**
Take the points out of the heap and fill the result from the back: O(n log k) in total, O(k) memory. With quickselect, sort the first k afterwards: O(n + k log k) expected time.

**"Many questions with different centres, on the same points."**
The distances change with each centre, so nothing can be sorted in advance. One question with the heap costs O(n log k) time and O(k) memory. For many questions, build a tree that divides the plane into regions, a **k-d tree**. Building it takes O(n log n) time and O(n) memory. For points that are well spread, a question for a small k then looks at a small part of the points, roughly O(log n + k). For unlucky data it can still be O(n).

**"What if the answer is not unique?"**
Then agree on a rule first. If any valid group is fine, the code stays as it is. If ties are decided by position, put the index into the comparison: among equal distances, the later point counts as farther. The time stays O(n log k) and the memory O(k).

**"The points don't fit in the memory of one machine."**
Each machine finds its own k closest points. The k closest overall must be among them. One machine merges p lists of k points with the same heap: O(p · k · log k) time and O(k) memory for the heap.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Choosing a min-heap because the distances should be small.** With a min-heap of size k, the closest point is on top and leaves first.
- **Adding |x| and |y| instead of the squares.** That is another kind of distance. For `[[3, 3], [0, 5]]` with k = 1 it prefers (0, 5), since 5 < 6. The right answer is (3, 3), since 18 < 25.
- **Calling quickselect O(n) without "expected".** The interviewer will ask for the worst case next.
- **Saying that the heap is always faster than the sort.** See the numbers in section 9.

### Implementation mistakes

Every result below comes from running the mistake.

> [!MISTAKE] The comparator in the wrong order
> With `Integer.compare(distance(a), distance(b))` and a heap that adds first and then removes the top, the small example returns (5, −1) and (0, −6). These are the two farthest points.

> [!MISTAKE] Forgetting to square
> Comparing by `x + y` treats negative coordinates as close. For `[[-5, -5], [1, 1]]` with k = 1 it returns (−5, −5) instead of (1, 1).

- **`heap.size() <= k` instead of `< k` when filling.** The heap then holds k + 1 points. For the small example, polling twice returns (−2, 4) and (3, 3), and the closest point stays in the heap.
- **`while (i < j)` instead of `while (i <= j)` in quickselect.** Then both indices can stop on the same point without moving past it, and the range stops shrinking. For two points with distances 2 and 5 and k = 2, such as `[[1, 1], [1, 2]]`, the loop never ends.
- **Sorting `points` itself.** The answer is right, but the caller's list is in a new order. Copy it, or say that you change it.

## 12. Pattern recognition

**The pattern:** choose the k best items by a computed key. Keep them in a heap with the worst one on top, or split around the border.

**Signals in the problem statement:**

- "K closest", "k smallest", "k best", with k separate from n.
- The result may come in any order.
- The key has to be computed: a distance, a difference, a count.

**Related problems in this list:**

- [[nc-kth-largest-element-in-array|Kth Largest Element in an Array]]: the same border, but only the value at the border is wanted.
- [[nc-kth-largest-element-in-stream|Kth Largest Element in a Stream]]: the heap of size k as a class with many calls.
- [[nc-top-k-frequent-elements|Top K Frequent Elements]]: the key is how often a value occurs.
- [[nc-find-k-closest-elements|Find K Closest Elements]]: closest on a sorted line, where binary search is better than a heap.

**Takeaway:** decide which kept item you would throw out next, and put that one on top. For the k closest, it is the farthest.

## 13. 60-second revision card

**Key insight:** a point is out as soon as k points are at least as close. So keep k points and compare with the farthest of them.

**Invariant:** the max-heap holds the k closest of the points seen so far.

**Complexity:** O(n log k) time and O(k) memory. Quickselect: O(n) expected, O(n²) worst case.

**Code skeleton:**

```java title="K closest points, the body of the method" fragment="public int[][] kClosest(int[][] points, int k)"
PriorityQueue<int[]> heap = new PriorityQueue<>((a, b) ->
        Integer.compare(b[0] * b[0] + b[1] * b[1], a[0] * a[0] + a[1] * a[1]));   // farthest on top
for (int[] p : points) {
    heap.offer(p);
    if (heap.size() > k) heap.poll();
}
int[][] result = new int[k][];
for (int i = 0; i < k; i++) result[i] = heap.poll();
return result;
```

This short form always adds first. Compare with `peek` before adding if you want to save work.

**Main traps:**

- Max-heap for the closest, not min-heap.
- No square root, but check that x² + y² fits.
- For larger coordinates, cast to `long` before multiplying.
- Quickselect reorders the array.

**What to say in one breath:** "I compare squared distances. A max-heap keeps the k closest points so far, with the farthest on top. Each new point that is closer replaces the top. That's O(n log k) time and O(k) memory. If you want O(n) expected time, I'd use quickselect with a random pivot."
