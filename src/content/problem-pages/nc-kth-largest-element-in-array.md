---
problemId: nc-kth-largest-element-in-array
title: Kth Largest Element In Array
source: neetcode
sourceUrl: https://leetcode.com/problems/kth-largest-element-in-an-array/
difficulty: medium
patterns: [heap, quickselect, sorting]
relatedLessons: [a3-quickselect, a3-quick-sort, a7-top-k, c1-priorityqueue, a3-counting-sort, a14-complexity-in-interview]
companies: []
timeToSolve: 30
---

## 1. Problem restatement

You get an array of integers `nums` and a number k. Return the k-th largest value: the value at position k when all numbers are written from high to low.

Equal numbers take one position each. So this is not the k-th *different* value.

**Example 1**

- Input: `nums = [3, 2, 1, 5, 6, 4]`, `k = 2`
- Output: `5`
- Why: from high to low, the numbers are 6, **5**, 4, 3, 2, 1.

**Example 2**

- Input: `nums = [3, 2, 3, 1, 2, 4, 5, 5, 6]`, `k = 4`
- Output: `4`
- Why: from high to low: 6, 5, 5, **4**, 3, 3, 2, 2, 1. The two 5s take positions 2 and 3.

**What the problem statement guarantees**

- 1 ≤ k ≤ `nums.length` ≤ 10^5.
- Every number is between −10^4 and 10^4.

The statement adds a question: can you solve it without sorting?

## 2. Practice first: try it before reading on

If you have not solved this yourself yet, stop here. There is a solution in two lines, and the interviewer knows it too. The statement asks for something else. Everything below this section stays hidden until you ask for it.

**How to practise**

1. Set a timer for 30 minutes and talk out loud.
2. Write the two-line solution and say what it costs. Note which index you read, and check it with k = 1.
3. Now forbid yourself to sort. Which facts about the other numbers do you need, to be sure that a certain number is the k-th largest?
4. Write a second solution and trace it on Example 1.
5. Try your solution on an array in which all numbers are equal.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> A number is the k-th largest if the right amount of numbers is above it and the rest is not. You don't have to know how the numbers above it are ordered.

> [!HINT] Hint 2: the kind of tool you need
> There are two good ways. Keep a small group of the best numbers while you read the array once. Or choose one number, divide the array into smaller, equal and larger ones, and count each group.

> [!HINT] Hint 3: almost the whole plan
> In sorted order, the answer stands at index n − k. Pick a random number and rearrange the array into three zones: smaller, equal, larger. If index n − k is in the middle zone, you are done. Otherwise go on with the one zone that contains it.

**Check yourself before revealing the walkthrough**

- [ ] My solution returns 5 for Example 1 and 4 for Example 2
- [ ] It is right for k = 1 and for k = n
- [ ] I know what it does with 10^5 equal numbers, and how long that takes
- [ ] I can say which of my bounds are guaranteed and which are only expected

## 3. Interview script: understand the problem (≈3 min)

**Me:** The k-th largest by position, so duplicates count? In `[5, 5, 4]` with k = 2, the answer is 5?

**Interviewer:** Yes.

**Me:** And k is always between 1 and n, so there is always an answer?

**Interviewer:** Yes.

**Me:** The direct way is to sort and read one index. Is that acceptable, or are you looking for something else?

**Interviewer:** It's correct. I'd like to see whether you can do it without sorting.

**Me:** Then let me ask about the setting. Is this one question about one array that is in memory? Or will numbers be added later?

**Interviewer:** One array, one question.

**Me:** May I reorder the array?

**Interviewer:** What would you do if I said no?

**Me:** I'd work on a copy. That costs O(n) memory, but nothing else changes. Last question: how large are the numbers?

**Interviewer:** Between −10^4 and 10^4. Up to 10^5 of them.

**Me:** That tells me something. There are only 20,001 possible values, so with 10^5 numbers, some value must occur several times. My solution must handle many duplicates well, not only correctly but also fast.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ n ≤ 10^5 | O(n²) can reach 10^10 steps, which is too slow. O(n log n) is about 1.7 · 10^6, which is quick. |
| 1 ≤ k ≤ n | The index n − k is always valid. k can be near n, so "k is small" is not a safe assumption. |
| −10^4 ≤ value ≤ 10^4 | Only 20,001 different values. Many duplicates are normal, and counting is possible. |
| Position k, not the k-th different value | No set, and duplicates must stay in. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| A solution without sorting is wanted | Sorting is my baseline and not the end. |
| One array, one question | Methods that need all numbers at once are allowed. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The input array should not change | The interviewer left it open. I copy it; without the copy, the memory goes down to O(1). |

### Edge cases I will keep in mind

- One number.
- k = 1 (the maximum) and k = n (the minimum).
- All numbers equal.
- Only negative numbers.
- The limits −10^4 and 10^4.

## 4. Think out loud: from first idea to best solution

Throughout, **n** is the length of `nums`. In an array sorted from low to high, the largest value is at index n − 1, the second largest at n − 2, and so the k-th largest at **index n − k**.

### Approach 1: Remove the maximum, again and again (too slow)

This is O(n · k). For k near n / 2 and n = 10^5 it needs billions of steps, so I would not submit it.

#### What I say out loud

> "Without sorting, the first thing I can do is find the largest number. I remove it and find the largest of the rest. After k − 1 removals, the largest one left is the answer."

#### Intuition

The k-th largest is the maximum of what remains after the k − 1 larger positions are gone. Finding a maximum takes one pass.

#### Algorithm

1. Copy the array. `count` is the number of values still in play.
2. Repeat k times: find the position of the largest value among the first `count`. In the last repetition, return it.
3. To remove a value, write the last value in play into its place and lower `count`.

#### Why it is correct

- Each removal takes exactly one position from the top of the sorted order. A duplicate stays, because only one position is removed.
- After k − 1 removals, the maximum of the rest is at position k.

#### Dry run

`nums = [3, 2, 1, 5, 6, 4]`, `k = 2`

| Pass | Values in play | Largest | Action |
|---|---|---|---|
| 1 | 3 2 1 5 6 4 | 6 at index 4 | Remove it: the 4 moves to index 4 |
| 2 | 3 2 1 5 4 | 5 at index 3 | Second pass: return 5 |

#### Java code

```java title="Approach 1: remove the maximum k times (only for small n · k)"
class Solution {
    public int findKthLargest(int[] nums, int k) {
        int[] left = nums.clone();
        int count = left.length;
        for (int pass = 1; pass < k; pass++) {
            int best = indexOfLargest(left, count);
            left[best] = left[count - 1];     // the last value fills the gap
            count--;
        }
        return left[indexOfLargest(left, count)];
    }

    private static int indexOfLargest(int[] left, int count) {
        int best = 0;
        for (int i = 1; i < count; i++) {
            if (left[i] > left[best]) {
                best = i;
            }
        }
        return best;
    }
}
```

#### Time complexity

**O(n · k).** Pass p looks at n − p + 1 values. For n = 10^4 and k = 5000, I counted 37,497,500 comparisons. Ten times as many numbers and ten times the k give a hundred times the work: about 3.7 · 10^9 for n = 10^5. By the rough guide of 10^8 simple steps per second, that is more than half a minute.

#### Space complexity

**O(n)** for the copy, O(1) if the array may change.

#### The bridge to the next approach

> "Each pass compares almost the same numbers as the pass before, and keeps only one result. A sort does all comparisons once and keeps the whole order. For a large k, that must be better."

### Approach 2: Sort

#### What I say out loud

> "Sort a copy from low to high and return the element at index n − k. Check with k = 1: index n − 1, the last one, which is the maximum. It's O(n log n)."

#### Intuition

A sorted array answers the question for every k. We ask for one.

#### Algorithm

1. Copy and sort.
2. Return the element at index `n - k`.

#### Why it is correct

After sorting, k − 1 elements stand behind index n − k, and all are at least as large as the element there. So it is at position k from the top. Duplicates have their own indices, which is what the statement asks for.

#### Dry run

| Input | Sorted | n − k | Result |
|---|---|---|---|
| `[3, 2, 1, 5, 6, 4]`, k = 2 | 1 2 3 4 5 6 | 4 | 5 |
| `[3, 2, 3, 1, 2, 4, 5, 5, 6]`, k = 4 | 1 2 2 3 3 4 5 5 6 | 5 | 4 |

#### Java code

```java title="Approach 2: sort and read one index"
import java.util.Arrays;

class Solution {
    public int findKthLargest(int[] nums, int k) {
        int[] sorted = nums.clone();
        Arrays.sort(sorted);
        return sorted[sorted.length - k];
    }
}
```

#### Time complexity

**O(n log n).** For n = 10^5, n · log₂ n is about 1.7 · 10^6. That is a few milliseconds of work by the rough guide. In practice this solution is fast enough for almost everything.

#### Space complexity

**O(n)** for the copy. Java's sort for `int` arrays may use some more memory; how much is up to the implementation.

#### The bridge to the next approach

> "The sort finds the position of all n numbers, and I asked for one position. What can I leave out? Look at the numbers below the answer. As soon as I have seen k numbers that are at least as large as x, x can't change the result any more. So I only have to keep k numbers at any time."

### Approach 3: Min-heap with the k largest so far

#### What I say out loud

> "I read the array once and keep the k largest numbers so far in a min-heap. The smallest of them is on top. A new number has to be larger than that one to get in, and then it takes its place. At the end the top is the smallest of the k largest, and that's the k-th largest."

#### Intuition

A **min-heap** keeps its smallest value on top. Reading the top is O(1); replacing it is O(log k).

Think of a door with a minimum value written on it. The first k numbers go in freely. After that, the value on the door is the smallest number inside. It can only go up.

```text
number        3      2      1      5      6      4
door          -      -      2      2      3      5
             in     in     no     in     in     no
inside after  3     2 3    2 3    3 5    5 6    5 6
                                                ^ the k-th largest
```

Here k = 2. Notice that 3 was inside for a long time and still had to go. Only at the end is the door value the answer. The lesson [[a7-top-k|Top-K Pattern]] uses this for many kinds of rankings.

#### Algorithm

1. Create a `PriorityQueue`, whose default order puts the smallest first.
2. For each number: if the heap has fewer than k numbers, add it. Otherwise, if it is larger than the top, remove the top and add it.
3. Return the top.

#### Why it is correct

**Invariant:** the heap holds the k largest of the numbers read so far, or all of them if there are fewer than k.

- A skipped number is not larger than the top, so k numbers are at least as large. It isn't needed.
- A removed top is not larger than the k − 1 others, and smaller than the new number. So k numbers are at least as large as it.

At the end, the heap holds the k largest numbers of the array, and its top is the smallest of them.

#### Dry run

`nums = [3, 2, 1, 5, 6, 4]`, `k = 2`. The top is written first.

| Number | Heap before | Decision | Heap after |
|---|---|---|---|
| 3 | empty | Fewer than 2: add | 3 |
| 2 | 3 | Fewer than 2: add | 2 3 |
| 1 | 2 3 | 1 is not above 2: skip | 2 3 |
| 5 | 2 3 | 5 > 2: the 2 leaves | 3 5 |
| 6 | 3 5 | 6 > 3: the 3 leaves | 5 6 |
| 4 | 5 6 | 4 is not above 5: skip | 5 6 |

The top is 5.

#### Java code

```java title="Approach 3: min-heap of size k"
import java.util.PriorityQueue;

class Solution {
    public int findKthLargest(int[] nums, int k) {
        PriorityQueue<Integer> heap = new PriorityQueue<>();   // the k largest so far, smallest on top
        for (int x : nums) {
            if (heap.size() < k) {
                heap.offer(x);
            } else if (x > heap.peek()) {
                heap.poll();
                heap.offer(x);
            }
        }
        return heap.peek();
    }
}
```

#### Time complexity

**O(n log k) in the worst case.** Each number causes at most one `poll` and one `offer`.

For 10^5 random numbers, I counted 100,650 comparisons with k = 10 and 188,517 with k = 1000, because most numbers are skipped after one look. With rising numbers, every number gets in: 688,902 and 1,976,467. For comparison, sorting the random numbers as objects took 1,534,713. So a heap is excellent for a small k and no gain for a large one.

#### Space complexity

**O(k).** The array is only read.

#### The bridge to the next approach

> "The heap is good when k is small. For the median, k is n / 2, and log k is nearly log n. The heap still keeps an order inside the group, and I never use it. Let me go back to what makes a number the answer: how many numbers are larger, and how many are equal. If I take one number and split the array around it, I get these counts in one pass. And I learn on which side the answer is."

### Approach 4: Quickselect with three zones (recommended)

#### What I say out loud

> "In sorted order, the answer is at index n − k. I'll call that the target. I pick a random element as the pivot and rearrange the array into three zones: smaller, equal, larger. Now I know which indices the pivot's value takes in sorted order: the middle zone. If the target is in it, the pivot is the answer. If the target is further left, I go on with the smaller zone only; if it's further right, with the larger zone only."

> "It's like quicksort, but I follow one side. I expect the range to shrink by a constant factor every few rounds, so the total is O(n) on average. The equal zone is there because of duplicates: without it, an array of equal numbers would take quadratic time."

#### Intuition

One split of Example 1 with the pivot 3:

```text
before     3  2  1  5  6  4        target: index 6 - 2 = 4
           pivot = 3

after      2  1 | 3 | 6  4  5
index      0  1 | 2 | 3  4  5
           < 3   = 3    > 3
                         ^ target
```

The zones are in the right place, although nothing is sorted inside them. The target is in the right zone. So the answer is one of 6, 4 and 5, and the other half is finished after a single pass.

How do you make three zones in one pass? Three indices divide the current range into four parts:

```text
 lo           lt            i              gt          hi
 v            v             v              v           v
 [ < pivot   ][ = pivot    ][ not seen yet ][ > pivot  ]
```

`lt` is the first equal value, `i` is the next one to look at, and `gt` is the last unseen one.

Look at `a[i]`, where `a` is the working copy. A smaller value goes to the left zone, and the zone of equal values moves by one. A larger value is swapped with the last unseen one. An equal value stays. The unseen part shrinks by one each time. The page [[nc-sort-colors|Sort Colors]] uses the same scheme with the values 0, 1 and 2.

#### Algorithm

1. Copy the array. `lo = 0`, `hi = n - 1`, `target = n - k`.
2. Choose a random index in `lo..hi`; its value is `pivot`.
3. `lt = lo`, `i = lo`, `gt = hi`. While `i <= gt`:
   - `a[i] < pivot`: swap `a[i]` with `a[lt]`, raise both `lt` and `i`.
   - `a[i] > pivot`: swap `a[i]` with `a[gt]`, lower `gt`. Do not move `i`: the value that came in has not been looked at.
   - Equal: raise `i`.
4. If `target < lt`, set `hi = lt - 1`. If `target > gt`, set `lo = gt + 1`. Otherwise return `pivot`.
5. Go back to step 2.

#### Why it is correct

**Inside a split:** at any time, `lo..lt-1` holds values below the pivot, `lt..i-1` values equal to it, and `gt+1..hi` values above it. Each of the three cases keeps this true. When `i` passes `gt`, nothing is unseen, and the three zones are complete.

**Between splits:** the value that belongs at index `target` in sorted order is always in `lo..hi`. All values left of `lo` are smaller than those in the range, and all values right of `hi` are larger. So sorting the range alone would put every one of its values at its final index.

- After a split, the equal values take exactly the indices `lt..gt` in sorted order. If the target is there, the pivot is the answer.
- If it is not there, one zone contains it, and the other values can't be the answer.

**It ends:** the pivot itself is in the equal zone, so each round makes the range smaller by at least one.

**The 30-second version to say to the interviewer:**

> "After a split, the smaller values are left, the equal ones in the middle and the larger ones right. That fixes the final indices of the middle zone. My target index n − k is in one of the three zones. In the middle one I'm done, otherwise I continue in that zone and forget the rest. With a random pivot, each split is good with a chance of about one half, and a good split removes at least a quarter of the range. So the expected work is a geometric series: O(n). The worst case is O(n²), but no particular input causes it."

#### Dry run

`nums = [3, 2, 1, 5, 6, 4]`, `k = 2`, so `target = 4`. The code picks pivots at random. For this table I fixed the choices: index 0 first, then index 5.

| Round | a[i] | Case | Array after the step | lt | i | gt |
|---|---|---|---|---|---|---|
| 1: `lo = 0`, `hi = 5`, pivot 3 | 3 | equal | 3 2 1 5 6 4 | 0 | 1 | 5 |
| | 2 | smaller, swap 0↔1 | 2 3 1 5 6 4 | 1 | 2 | 5 |
| | 1 | smaller, swap 1↔2 | 2 1 3 5 6 4 | 2 | 3 | 5 |
| | 5 | larger, swap 3↔5 | 2 1 3 4 6 5 | 2 | 3 | 4 |
| | 4 | larger, swap 3↔4 | 2 1 3 6 4 5 | 2 | 3 | 3 |
| | 6 | larger, swap 3↔3 | 2 1 3 6 4 5 | 2 | 3 | 2 |
| target 4 > gt 2, so `lo = 3` | | | | | | |
| 2: `lo = 3`, `hi = 5`, pivot 5 | 6 | larger, swap 3↔5 | 2 1 3 5 4 6 | 3 | 3 | 4 |
| | 5 | equal | 2 1 3 5 4 6 | 3 | 4 | 4 |
| | 4 | smaller, swap 3↔4 | 2 1 3 4 5 6 | 4 | 5 | 4 |
| target 4 is in 4..4: return 5 | | | | | | |

In the fourth step, the 4 came from the end into index 3. `i` stayed there, so the 4 was looked at next. That is why `i` must not move after a swap with the right side.

#### Java code

```java title="Approach 4: quickselect with three zones (recommended)"
import java.util.Random;

class Solution {
    private static final Random RANDOM = new Random();

    public int findKthLargest(int[] nums, int k) {
        int[] a = nums.clone();
        int target = a.length - k;                  // index of the answer in sorted order
        int lo = 0;
        int hi = a.length - 1;
        while (true) {
            int pivot = a[lo + RANDOM.nextInt(hi - lo + 1)];
            int lt = lo;                            // a[lo .. lt-1] < pivot
            int i = lo;                             // a[lt .. i-1] == pivot
            int gt = hi;                            // a[gt+1 .. hi] > pivot
            while (i <= gt) {
                if (a[i] < pivot) {
                    swap(a, i++, lt++);
                } else if (a[i] > pivot) {
                    swap(a, i, gt--);               // the value that came in is still unseen
                } else {
                    i++;
                }
            }
            if (target < lt) {
                hi = lt - 1;
            } else if (target > gt) {
                lo = gt + 1;
            } else {
                return pivot;                       // the target is in the equal zone
            }
        }
    }

    private static void swap(int[] a, int i, int j) {
        int t = a[i];
        a[i] = a[j];
        a[j] = t;
    }
}
```

`while (true)` is safe here: the range always contains the target, so it is never empty, and it shrinks in every round.

#### Time complexity

**O(n) expected, O(n²) in the worst case.** Here is where the expected bound comes from.

- A split of a range with r values takes r steps, because each step either raises `i` or lowers `gt`.
- Call a pivot good if at least a quarter of the range is not smaller and at least a quarter is not larger than the pivot. Half of the positions in sorted order are like that, so a random pivot is good with a chance of at least about one half.
- After a good pivot, at most 3/4 of the range is left. On average, two rounds are enough for one good pivot.
- So the expected number of steps is at most about 2n · (1 + 3/4 + (3/4)² + …) = 2n · 4 = **8n**.

This estimate is generous. In 1000 runs on the same 10^5 random numbers, I counted these steps:

| k | Average steps | Highest of 1000 runs |
|---|---|---|
| 1 | 201,700 | 543,287 |
| 1000 | 212,220 | 556,212 |
| 50,000 | 332,296 | 840,307 |
| 100,000 | 205,441 | 523,452 |

"Expected" is about the random choices of the algorithm, not about the input. The bound holds for every input, also for a sorted one. The worst case needs a bad pivot nearly every time, and with random choices this is extremely unlikely.

#### Space complexity

**O(n)** for the copy. If the array may be changed, it is **O(1)**, since the loop needs no recursion.

#### The bridge to the alternative

> "Quickselect works for any values that can be compared. But this statement gives a small range: 20,001 possible values. I can count how often each one occurs, without any comparison between numbers. Then nothing depends on luck."

### Alternative: Count every value

The best choice for these particular limits. It stops working when the values can be arbitrary, so I see it as a side option and not as the general answer.

#### What I say out loud

> "One counter for each value from −10,000 to 10,000. One pass fills the counters. Then I walk from the largest value down and subtract the counts from k. At the first value whose count is at least the remaining k, I stop. That value is the answer."

#### Intuition

The counters describe the sorted array in short form. Walking down from the top is the same as reading the sorted array from the end, but in jumps.

```text
nums = [3, 2, 3, 1, 2, 4, 5, 5, 6], k = 4

value            6    5    4    3    2    1
count            1    2    1    2    2    1
k                4    3    1
k > count?      yes  yes   no  -> stop: the answer is 4
```

The two 5s are taken in one step, and they use up two positions.

#### Algorithm

1. `count[v + 10,000]` counts the value v.
2. Start at the largest value. While `k` is larger than the count there, subtract the count and go one value down.
3. Return the value at which you stop.

#### Why it is correct

- When the loop stands at value v, k has been lowered by the number of all values above v. So the current k is the wanted position among the values up to v.
- If the count of v is at least k, that position belongs to one of the copies of v.
- The loop stops in time, because the counts add up to n and k ≤ n.

#### Dry run

Example 2 is in the drawing. For Example 1, `[3, 2, 1, 5, 6, 4]` with k = 2:

| Value | Count | k before | Decision |
|---|---|---|---|
| 10,000 down to 7 | 0 | 2 | 2 > 0: go on |
| 6 | 1 | 2 | 2 > 1: k = 1, go on |
| 5 | 1 | 1 | 1 is not above 1: return 5 |

#### Java code

```java title="Alternative: count every value"
class Solution {
    private static final int LIMIT = 10_000;      // values are between -LIMIT and LIMIT

    public int findKthLargest(int[] nums, int k) {
        int[] count = new int[2 * LIMIT + 1];
        for (int x : nums) {
            count[x + LIMIT]++;
        }
        int index = 2 * LIMIT;                    // the largest possible value
        while (k > count[index]) {
            k -= count[index];
            index--;
        }
        return index - LIMIT;
    }
}
```

#### Time complexity

**O(n + V)**, where V = 20,001 is the number of possible values. One pass over the numbers and at most one over the counters: at most about 120,000 steps for n = 10^5. This is guaranteed for every input.

#### Space complexity

**O(V)**: 20,001 counters. The input is only read.

## 5. Comparison table

n = length of `nums`, V = number of possible values (20,001). "Expected" is about the random pivot, not about the input.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Remove the maximum k times (too slow) | O(n · k) | O(n · k) | O(n) copy, O(1) in place |
| 2. Sort | O(n log n) | O(n log n) | O(n) |
| 3. Min-heap of size k | O(n log k) | O(n log k) | O(k) |
| 4. Quickselect with three zones | O(n) | O(n²), very unlikely | O(n) copy, O(1) in place |
| Alternative: count every value | O(n + V) | O(n + V) | O(V) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Remove the maximum k times (too slow) | Needs no idea and no library | Up to billions of steps | k is 1, 2 or 3 |
| 2. Sort | Two lines, hard to get wrong, answers every k | Orders everything | Everyday code; several different k |
| 3. Min-heap of size k | Leaves the input alone, works on a stream, guaranteed bound | Little gain when k is large | Small k, or data that arrives over time |
| 4. Quickselect with three zones | O(n) expected for every k and any values | More index work; needs all data in memory | The answer to "without sorting" |
| Alternative: count every value | Linear, guaranteed, short | Only for a small range of whole numbers | Exactly these limits, and very many numbers |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** quickselect with a random pivot and three zones. Go there in steps: the sort in one sentence, the heap as a first solution without sorting, then the split. If you feel unsure about the index work, code the heap and explain quickselect. A correct heap is better than a broken quickselect.

**Is it optimal?** In the worst case, every number has to be read, because an unread number could change the answer. So O(n) is a lower bound, and quickselect reaches it in expectation. A guaranteed O(n) for any values exists too, with the median of medians as the pivot, but its constant is larger, and it is rarely asked for as code.

**When another one is better:**

- In everyday code, sort. It takes milliseconds for 10^5 numbers, and everyone can read it.
- For a stream or a small k, use the heap.
- With the limits of this statement, counting is even simpler than quickselect and has no bad case. Say so. It shows that you read the constraints. Then ask whether the interviewer wants a solution for general values.

**When to stop:** after quickselect is traced on a case with duplicates. Don't start with median of medians.

## 7. Interview script: code it and test it

### What I say while coding

> "`target = n - k`. For k = 1 this is the last index, which is right for the maximum."

> "I store the pivot's value, not its index. The element will move during the split, but its value stays the same."

> "Three indices. I write what each zone means as a comment, because the rest follows from it."

> "The loop runs while `i <= gt`, with the equals sign. The element at `gt` has not been looked at yet."

> "A smaller value: swap with `lt`, and both move on. What comes from `lt` is equal to the pivot, or it's the same element. A larger value: swap with `gt`, and only `gt` moves. What comes in is new."

> "Then I compare the target with the middle zone. Inside, I return the pivot. Otherwise I move one border and split again."

### Testing out loud

In these traces the pivot is always the last element of the range, so that you can follow them on paper.

**Normal case:** `[3, 2, 1, 5, 6, 4]` with k = 2 is the dry run in section 4. It returns 5. Correct.

**One number:** `[7]`, k = 1. The target is 0. The pivot is 7, and the equal zone is 0..0. Return 7. Correct.

**k = 1:** `[2, 1]`. The target is 1. Pivot 1: the 2 is larger and is swapped to the right, giving 1 2. The equal zone is 0..0, the target is to the right of it, so `lo = 1`. Pivot 2, zone 1..1. Return 2. Correct.

**k = n:** `[2, 1]`, k = 2. The target is 0. The same split gives the zone 0..0 with the pivot 1. Return 1. Correct.

**All equal:** `[5, 5, 5, 5]`, k = 3. The target is 1. Every value is equal to the pivot, so `i` runs to the end. The zone is 0..3. Return 5 after one round. Correct.

**Negative numbers:** `[-1, -3, -2]`, k = 2. The target is 1. Pivot −2: −1 is larger and goes right, giving −2 −3 −1. Then −2 is equal, and −3 is smaller and goes left, giving −3 −2 −1. The zone is 1..1. Return −2. Correct.

**The limits:** `[-10000, 10000]`, k = 2. The target is 0. Pivot 10000: −10000 is smaller, 10000 is equal, the zone is 1..1. The target is to the left, so `hi = 0`. Pivot −10000. Return −10000. Correct. I compare values and never subtract them, so nothing can overflow.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | Duplicates, one question or a stream, may the array change |
| Sort | 1 min | One sentence, with the index n − k |
| Heap | 4 min | Why k numbers are enough, O(n log k) |
| Derive quickselect | 5 min | Split, count the zones, keep one side |
| Code | 10 min | Approach 4 |
| Trace | 5 min | Example 1 and an array with equal numbers |
| Complexity | 4 min | Expected O(n) with the good-pivot argument; the worst case |
| Follow-ups | 8 min | Guarantees, streams, top k |
| Reserve | the rest | Challenges |

**Where the time should go:** the split. Say what the three zones mean before you write the loop, and check the loop against that. Then leave enough time for the word "expected".

**If you get stuck:**

1. Code the heap. It takes three minutes, it doesn't sort, and it is a full solution.
2. If the three zones get mixed up, write the split with three separate lists: smaller, equal, larger. That is easy to get right and still O(n) expected time. It only costs O(n) extra memory. Then offer to do it in place.
3. If you don't remember why it is O(n), assume that each split halves the range: n + n/2 + n/4 + … is less than 2n. Then say what is different with a random pivot.

## 9. Interviewer challenges

### About complexity

#### Quicksort is O(n log n) on average. Why is this only O(n)?

**What they are testing:** whether you can explain the bound, or only quote it.

**How to reason:** add up the sizes of the ranges in both algorithms.

**What I say:** "Quicksort works on both sides. All ranges on one level together have about n values, and there are about log n levels. Quickselect follows one side. The ranges get smaller by a constant factor every few rounds, so the sizes form a geometric series. Its sum is a constant times n."

**Nuance:** with a k near the middle, the range shrinks more slowly than for k = 1. In my count it was 3.3 steps per number against 2.0. Both are O(n).

#### What input makes your code slow?

**What they are testing:** whether you separate bad inputs from bad luck.

**How to reason:** ask who decides on the pivot.

**What I say:** "There is no bad input, only bad random choices. If I always took the last element, there would be one. For 20,001 different values in rising order and k = n, each split removes only the largest value. I counted 200,030,001 steps for that. With a random pivot, the expected number of steps is at most about 8n for any order of the numbers."

**Nuance:** the random numbers come from an ordinary generator. Someone who can predict it could still build a bad input. When this matters, limit the number of rounds and sort the remaining range after that. Then the worst case is O(n log n).

### About the design

#### Why three zones? The textbook version has two.

**What they are testing:** whether you thought about duplicates.

**How to reason:** run the two-zone split on an array of equal numbers.

**What I say:** "The common version puts all values up to the pivot on the left. If all numbers are equal, everything goes left, and the range loses one element per round. For 10^4 equal numbers and k = 5000, I counted 37,497,500 comparisons. The random pivot doesn't help, because every choice is the same value. With three zones, the whole array is in the middle zone after one pass of n steps."

**Nuance:** another cure is a split with two indices that both stop at equal values. It divides equal numbers evenly. Three zones have a second advantage here: the search can end early, as soon as the target falls into the middle.

#### When would you use the heap instead?

**What they are testing:** judgement beyond the bound.

**How to reason:** list what quickselect needs: all data in memory, and permission to reorder it or to copy it.

**What I say:** "If the numbers come from a stream or a file that doesn't fit into memory, only the heap works, with O(k) memory. For a small k it's also faster on typical data: for k = 10, about 100,000 comparisons against about 200,000 steps. And its bound is guaranteed."

**Nuance:** the numbers are not fully comparable. A heap operation works on `Integer` objects, a step in quickselect on a plain `int` array. I would measure before I claim a winner.

## 10. Follow-up questions the interviewer might ask

**"Return all k largest numbers, not only the k-th."**
After quickselect, the indices from n − k to n − 1 hold them, in no particular order: O(n) expected time and O(1) memory beyond the array. If they must be sorted, sort that part for another O(k log k).

**"Can you guarantee O(n) for any values?"**
Yes, with the **median of medians**: divide the range into groups of five, take the median of each group, and use the median of those medians as the pivot. At least about 30 percent of the values are then on each side. The time is O(n) in the worst case, and the memory O(log n) for the recursion. The constant is much larger than with a random pivot.

**"Numbers keep arriving, and I ask after each one."**
Keep the min-heap of size k: O(log k) per number and O(k) memory. That is [[nc-kth-largest-element-in-stream|Kth Largest Element in a Stream]].

**"Find the median."**
For an odd n it is this problem with k = (n + 1) / 2. For an even n you need the two middle values. Find one with quickselect; the other is the maximum of the part to its left. O(n) expected time, O(1) memory beyond the array.

**"I will ask for many different k on the same array."**
Sort once in O(n log n) time and O(n) memory, and answer each question in O(1). Quickselect pays off only for a few questions.

**"I want the k-th largest different value."**
Remove duplicates first with a `HashSet`, O(n) expected time and O(n) memory, and run the same algorithm on the rest. Ask what to return if there are fewer than k different values.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Reading "k-th largest" as "k-th different value".** For Example 2, the fourth different value is 3, but the answer is 4.
- **Using a max-heap of size k.** It throws away the largest numbers. For Example 1 it returns 2, for Example 2 it returns 3.
- **Saying "O(n)" without "expected".** Or saying "O(n²), so it's useless". Both miss the point of the random pivot.
- **Not mentioning duplicates.** The result would be right without the equal zone, so no small test shows the problem. It shows up as a timeout.

### Implementation mistakes

Every result below comes from running the mistake.

> [!MISTAKE] Reading index k − 1 of the array sorted from low to high
> That is the k-th smallest. Example 1 returns 2 instead of 5, Example 2 returns 3 instead of 4. The index is n − k.

> [!MISTAKE] Ending the split with `i < gt` instead of `i <= gt`
> The last unseen value is never looked at. With the last element as the pivot, Example 1 returns 4 instead of 5 for k = 2.

- **Raising `i` after a swap with the right side.** The value that came in is skipped. With the last element as the pivot, Example 2 with k = 9 returns 2 instead of 1. For k = 1 to 8 the result is still right, so the examples don't reveal it.
- **Adjusting the target when moving `lo`.** The indices are positions in the whole array and stay valid. If you work with a new array for each side, then you do have to adjust it.
- **Always taking the last or first element as the pivot.** The result is right, but sorted input gets slow.
- **Leaving the caller's array in a new order.** Copy it, or say that you change it.

## 12. Pattern recognition

**The pattern:** find one position of the sorted order without producing the order. Split around a pivot and follow one side, or keep a heap of size k.

**Signals in the problem statement:**

- "K-th largest", "k-th smallest", "median", "the top 10 percent".
- One question about data that is in memory.
- A remark such as "can you do it without sorting?" or "in O(n) on average".

**Related problems in this list:**

- [[nc-kth-largest-element-in-stream|Kth Largest Element in a Stream]]: the same question after every new number, which only the heap can answer.
- [[nc-k-closest-points-to-origin|K Closest Points to Origin]]: the whole group of k is wanted, and the key is a distance.
- [[nc-sort-colors|Sort Colors]]: the split into three zones as a problem of its own.
- [[nc-top-k-frequent-elements|Top K Frequent Elements]]: count first, then select by the count.
- [[nc-kth-smallest-element-in-a-bst|Kth Smallest Element in a BST]]: the order is already stored in the tree.

**Takeaway:** if you need one position and not the order, don't pay for the order. Split, look where the position falls, and forget the rest.

## 13. 60-second revision card

**Key insight:** the answer is at index n − k in sorted order. After a split into smaller, equal and larger, only one zone can contain that index.

**Invariant:** the value for the target index is always in `lo..hi`. During a split: smaller before `lt`, equal from `lt` to `i - 1`, larger after `gt`.

**Complexity:** O(n) expected and O(n²) worst-case time. O(1) memory in place, O(n) with a copy. Heap: O(n log k) time, O(k) memory. Counting: O(n + V).

**Code skeleton:**

```java title="Kth largest, the body of the method" fragment="public int findKthLargest(int[] nums, int k)"
int[] a = nums.clone();
int target = a.length - k, lo = 0, hi = a.length - 1;
Random random = new Random();
while (lo < hi) {
    int pivot = a[lo + random.nextInt(hi - lo + 1)];
    int lt = lo, i = lo, gt = hi;
    while (i <= gt) {
        int x = a[i];
        if (x < pivot) { a[i++] = a[lt]; a[lt++] = x; }
        else if (x > pivot) { a[i] = a[gt]; a[gt--] = x; }   // look at a[i] again
        else i++;
    }
    if (target < lt) hi = lt - 1;
    else if (target > gt) lo = gt + 1;
    else return pivot;
}
return a[lo];
```

**Main traps:**

- The index is n − k, not k − 1.
- `i <= gt`, and `i` stays after a swap with `gt`.
- Without the equal zone, many duplicates make it quadratic.
- The pivot must be random, and the bound is "expected".

**What to say in one breath:** "In sorted order the answer is at index n − k. I split around a random pivot into smaller, equal and larger, and continue only in the zone with that index. The ranges shrink geometrically, so it's O(n) expected time, with O(n²) as an unlikely worst case. For a stream or a small k, I'd use a min-heap of size k."
