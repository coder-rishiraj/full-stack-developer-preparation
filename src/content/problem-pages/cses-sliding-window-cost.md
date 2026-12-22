---
problemId: cses-sliding-window-cost
title: Sliding Window Cost
source: cses
sourceUrl: https://cses.fi/problemset/task/1077
difficulty: medium
patterns: [sliding-window, ordered-set, prefix-sum, fenwick-tree]
relatedLessons: [a7-two-heap-pattern, a7-running-median, c1-treemap, a2-sliding-window, a12-fenwick]
companies: []
timeToSolve: 40
---

## 1. Problem restatement

You get an array of n integers and a window size k. The window covers k neighbouring elements and moves from the left end to the right end, one position at a time.

For each window, imagine that you want to make all its k elements equal. You choose the common value. Raising or lowering an element by 1 costs 1, so changing an element from 3 to 8 costs 5. Print the smallest possible total cost for each window. The array itself is not changed: every window starts from the original values.

**Example 1** (the CSES example)

- Input: `8 3` on the first line, `2 4 3 5 8 1 2 1` on the second
- Output: `2 2 5 7 7 1`
- Why: in the first window `2 4 3`, make everything 3. The 2 costs 1, the 4 costs 1, the 3 costs nothing: 2 in total. In the fourth window `5 8 1`, make everything 5. That costs 0 + 3 + 4 = 7.

**Example 2** (an extra example with an even k)

- Input: `5 4` / `7 2 10 4 3`
- Output: `11 9`
- Why: for `7 2 10 4`, the common value 4 costs 3 + 2 + 6 + 0 = 11. For `2 10 4 3`, the common value 3 costs 1 + 7 + 1 + 0 = 9.

**What the problem statement guarantees**

- 1 ≤ k ≤ n ≤ 2 · 10^5, so there is always at least one window.
- 1 ≤ x_i ≤ 10^9. Values may repeat.
- Output: n − k + 1 values, from left to right.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yourself yet, stop here. There are two separate questions in this task: which common value is the best for one window, and how to get the next window's cost without starting again. Solve them one after the other. Everything below this section stays hidden until you ask for it.

**How to practise**

1. Set a timer for 40 minutes and talk out loud.
2. Take the window `2 4 7 10`. Write down the cost for each common value from 2 to 10. Where is it smallest? What happens each time you go one step to the right?
3. Write a slow program that you trust.
4. Work out the largest answer that can occur. Does it fit in an `int`?
5. Trace your final idea on Example 1, and check every number you keep, not only the output.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Put the window's elements on a number line and move the common value one step to the right. Each element on one side gets cheaper by 1, and each element on the other side gets more expensive by 1. When does a step stop helping?

> [!HINT] Hint 2: the kind of tool you need
> The best common value is the median. Now write the cost without absolute values: for the elements below the median, and for those above it. Which few numbers about each side do you need? All of them can be updated when one element arrives or leaves.

> [!HINT] Hint 3: almost the whole plan
> Keep the smaller half and the larger half of the window in two ordered sets of positions (compared by value, then by position), and one running sum for each. Whenever an element enters a set, leaves it, or crosses from one to the other, change the sums with it. With `need` = (k + 1) / 2 elements in the lower half and the median m as its largest element, the cost is (m · need − lowSum) + (highSum − m · (k − need)). Use `long`.

**Check yourself before revealing the walkthrough**

- [ ] My program prints `2 2 5 7 7 1` for Example 1 and `11 9` for Example 2
- [ ] I can explain why no other common value is cheaper, without saying "it is known"
- [ ] I can say how many additions my program does for one move of the window
- [ ] It prints `2999999997` for `6 6` / `1 1 1 1000000000 1000000000 1000000000`

## 3. Interview script: understand the problem (≈4 min)

**Me:** For every window I choose one target value, and I pay |x − target| for each element x. I print the smallest total. Is the target free, or must it be one of the elements?

**Interviewer:** Any integer you like.

**Me:** And the windows are independent? If I "change" elements for the first window, the second window still sees the original values?

**Interviewer:** Yes. You only compute costs. Nothing is really changed.

**Me:** Let me do a window by hand: 5, 8, 1. With target 5 I pay 0 + 3 + 4 = 7. With target 4, 1 + 4 + 3 = 8. With target 6, 1 + 2 + 5 = 8. So 5 is best nearby, and that's the middle one. The average is 14/3, about 4.7. For 1, 1, 10 the two differ a lot: the average is 4 and costs 3 + 3 + 6 = 12. Target 1 costs only 9.

**Interviewer:** So what is the best target in general?

**Me:** It looks like the median. I'd like to prove that before I build on it. Then the second part is the speed. How large can the numbers get?

**Interviewer:** Values up to 10^9, and n up to 2 · 10^5.

**Me:** Then one window can cost up to about 10^5 times 10^9. That's 10^14, so I need `long`. And with 10^5 windows of 10^5 elements, I can't add up each window again. I need a cost that I can update.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ k ≤ n ≤ 2 · 10^5 | Adding up every window costs up to about 10^10 steps. I need roughly log k steps per move. |
| 1 ≤ x_i ≤ 10^9 | One difference fits in an `int`. The largest cost is 10^5 · (10^9 − 1) = 99,999,999,900,000, which needs `long`. |
| The cost of a change is the difference between new and old value | Going up and going down cost the same per unit. This is why the middle element matters, and not the average. |
| Output: n − k + 1 values | Collect them in one `StringBuilder` and print once. |
| Time limit 1 s, memory limit 512 MB | Reading must be fast. Memory is not a concern. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| The target can be any integer | I have to show that looking at the window's own values is enough. |
| Windows are independent, nothing is changed | The array stays as it is. Only my summary of the window changes. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The numbers are separated by spaces or line breaks | My reader takes one number at a time. |
| I print only the costs, not the targets | The statement asks for costs. The target would be available as well. |

### Edge cases I will keep in mind

- k = 1: every cost is 0.
- k = n: one window.
- All values equal: every cost is 0.
- Equal values below and above the cut, and one of them leaves: `6 3` / `5 5 1 5 1 1`.
- Sums larger than an `int`: `6 6` / `1 1 1 1000000000 1000000000 1000000000`.
- n = 1.

## 4. Think out loud: from first idea to best solution

> "First I try every element as the target. Then I prove that the median is the best target, and need only one target per window. Then I keep the window sorted, and the cost becomes a difference of two sums. At that point the only expensive thing left is adding up those sums again for each window. But each move changes them by a few known numbers. So I keep them, next to two ordered sets that tell me which numbers those are."

### Approach 1: Try every element as the target (too slow)

This rung needs about n · k² steps. It is only useful to check the others.

#### What I say out loud

> "The target could be any number up to 10^9, but I claim it's enough to try the values that occur in the window. For each of them I add up the differences and keep the smallest total. It's cubic in the worst case, but I trust it."

#### Intuition

Take the window `2 4 7 10` and compute the total cost for each target:

```text
target     1    2    3    4    5    6    7    8    9   10   11
cost      19   15   13   11   11   11   11   13   15   17   21
                *         *              *              *
                2         4              7             10
```

The stars mark the elements of the window. Notice that the cost changes at a constant rate between two neighbouring stars: it falls by 2 per step between 2 and 4, it stays the same between 4 and 7, it rises by 2 per step between 7 and 10. The rate can change only at an element.

So between two neighbouring elements, one of the two ends is at least as good as everything in between. And outside the window's range every step away costs more. So the best target is among the elements.

#### Algorithm

1. For each window, go through its k elements as candidates for the target.
2. For each candidate, add up |x − target| over the window.
3. Output the smallest total.

#### Why it is correct

- **Only valid answers:** every total belongs to a real target.
- **Cannot miss the best:** by the argument above, some element of the window is a best target, and all of them are tried.

#### Dry run

Example 2: `7 2 10 4 3`, k = 4.

| start | Target | Differences | Total | Best so far |
|---|---|---|---|---|
| 0 | 7 | 0 + 5 + 3 + 3 | 11 | 11 |
| 0 | 2 | 5 + 0 + 8 + 2 | 15 | 11 |
| 0 | 10 | 3 + 8 + 0 + 6 | 17 | 11 |
| 0 | 4 | 3 + 2 + 6 + 0 | 11 | 11 |
| 1 | 2 | 0 + 8 + 2 + 1 | 11 | 11 |
| 1 | 10 | 8 + 0 + 6 + 7 | 21 | 11 |
| 1 | 4 | 2 + 6 + 0 + 1 | 9 | 9 |
| 1 | 3 | 1 + 7 + 1 + 0 | 9 | 9 |

Output: `11 9`. In both windows two targets share the best total. They are the two middle elements.

#### Java code

```java title="Approach 1: try every element as the target (only for small n)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = nextInt(in), k = nextInt(in);
        int[] a = new int[n];
        for (int i = 0; i < n; i++) a[i] = nextInt(in);

        StringBuilder out = new StringBuilder();
        for (int start = 0; start + k <= n; start++) {
            long best = Long.MAX_VALUE;
            for (int t = start; t < start + k; t++) {
                best = Math.min(best, costOfTarget(a, start, k, a[t]));
            }
            out.append(best).append(' ');
        }
        System.out.println(out.toString().trim());
    }

    /** What it costs to turn every element of a[start..start+k-1] into target. */
    static long costOfTarget(int[] a, int start, int k, int target) {
        long cost = 0;                               // up to about 10^14: needs long
        for (int i = start; i < start + k; i++) {
            cost += Math.abs(a[i] - target);         // one difference is below 10^9: fits in an int
        }
        return cost;
    }

    static int nextInt(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;                        // a double holds every value up to 10^9 exactly
    }
}
```

#### Time complexity

**O((n − k + 1) · k²).** For each window there are k targets, and each needs k differences. For n = 2 · 10^5 and k = 10^5 that is about 10^15 steps. At a rough 10^8 simple steps per second, that would be months.

#### Space complexity

**O(1)** beyond the input and the output.

#### The bridge to the next approach

> "Most of these targets are far from the best one. In my table the cost went down, then stayed flat, then went up. If I know where the bottom is, I need one target per window instead of k. What decides whether a step to the right pays off? How many elements lie on each side. So the bottom is where both sides are equally full: the median."

### Approach 2: The median as the only target (too slow)

#### What I say out loud

> "I sort a copy of the window, take the middle element as the target, and add up the differences once. Before I use it, I show why the median can't be beaten."

#### Intuition

Move the target one step to the right, from t to t + 1. Every element that is ≤ t gets one step further away: +1 each. Every element that is > t gets one step closer: −1 each. So

change of the cost = (number of elements ≤ t) − (number of elements > t).

Here is that count for the window `2 4 7 10`:

| Step | Elements ≤ t | Elements > t | Change | Cost |
|---|---|---|---|---|
| 2 → 3 | 1 | 3 | −2 | 15 → 13 |
| 3 → 4 | 1 | 3 | −2 | 13 → 11 |
| 4 → 5 | 2 | 2 | 0 | 11 → 11 |
| 5 → 6 | 2 | 2 | 0 | 11 → 11 |
| 6 → 7 | 2 | 2 | 0 | 11 → 11 |
| 7 → 8 | 3 | 1 | +2 | 11 → 13 |

As long as fewer than half of the elements are on the left, a step to the right pays off. Once at least half of them are there, it never pays off again, because the left side can only get fuller. The place where this changes is the **median**, the middle element in sorted order.

With an even number of elements there are two middle ones, here 4 and 7. Between them both sides are equally full, so every target from 4 to 7 costs the same. You may take either.

#### Algorithm

1. For each window, copy it and sort the copy.
2. Take the element with index (k − 1) / 2 as the target. For even k this is the smaller of the two middles.
3. Add up the differences and output the total.

#### Why it is correct

Let m be the element with index (k − 1) / 2 in sorted order.

- **Going right from m never helps:** at least half of the elements are ≤ m. So for every t ≥ m, the change is ≥ 0.
- **Going left from m never helps:** a step from t to t − 1 moves away from all elements ≥ t. For t ≤ m, at least half of the elements are ≥ m, so also ≥ t. Again the change is ≥ 0.
- So no target is cheaper than m.

Equal elements need no special care, since the counts include all copies.

#### Dry run

Example 1: `2 4 3 5 8 1 2 1`, k = 3. The target has index 1.

| start | Sorted copy | Target | Differences | Cost |
|---|---|---|---|---|
| 0 | 2 **3** 4 | 3 | 1 + 0 + 1 | 2 |
| 1 | 3 **4** 5 | 4 | 1 + 0 + 1 | 2 |
| 2 | 3 **5** 8 | 5 | 2 + 0 + 3 | 5 |
| 3 | 1 **5** 8 | 5 | 4 + 0 + 3 | 7 |
| 4 | 1 **2** 8 | 2 | 1 + 0 + 6 | 7 |
| 5 | 1 **1** 2 | 1 | 0 + 0 + 1 | 1 |

Output: `2 2 5 7 7 1`.

#### Java code

```java title="Approach 2: sort every window, target = median (only for small windows)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.Arrays;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = nextInt(in), k = nextInt(in);
        int[] a = new int[n];
        for (int i = 0; i < n; i++) a[i] = nextInt(in);

        StringBuilder out = new StringBuilder();
        for (int start = 0; start + k <= n; start++) {
            out.append(costBySorting(a, start, k)).append(' ');
        }
        System.out.println(out.toString().trim());
    }

    /** Sorts a copy of the window, takes the median as the target, and adds up the distances. */
    static long costBySorting(int[] a, int start, int k) {
        int[] window = Arrays.copyOfRange(a, start, start + k);
        Arrays.sort(window);
        int median = window[(k - 1) / 2];
        long cost = 0;
        for (int x : window) cost += Math.abs(x - median);
        return cost;
    }

    static int nextInt(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;                        // a double holds every value up to 10^9 exactly
    }
}
```

#### Time complexity

**O((n − k + 1) · k log k).** Each window is sorted in about k log k steps, and then k differences are added. For n = 2 · 10^5 and k = 10^5 that is about 1.7 · 10^11 steps, which is roughly half an hour.

#### Space complexity

**O(k)** for the copy.

#### The bridge to the next approach

> "Two neighbouring windows share k − 1 elements. I sort them again, and I add them up again. Let me first get rid of the sorting: keep one sorted array, take one element out and put one in. And while I'm here, I want to get rid of the absolute values. In sorted order I know who is below the median and who is above. So the cost should be a formula with sums."

### Approach 3: Keep the window sorted, add up the two halves (too slow)

#### What I say out loud

> "I repair the sorted array at each move. Then the cost of the window is the sum of its larger half minus the sum of its smaller half. For an odd k the middle element costs nothing and is left out. That's one loop per window without absolute values. It's still linear in k."

#### Intuition

Pair up the elements of the sorted window from the outside to the inside: smallest with largest, second smallest with second largest.

```text
      2       4           7           10
      |       +-----3-----+           |
      |                               |
      +---------------8---------------+

      cost = 8 + 3 = (10 - 2) + (7 - 4) = (7 + 10) - (2 + 4) = 11
```

For a target between the two elements of a pair, the pair costs exactly its distance: one element walks up, the other walks down, and they meet. For a target outside the pair it costs more. The median lies inside every pair, so all pairs are as cheap as possible at the same time. This also proves again that the median is best, and it gives a formula:

cost = (sum of the k/2 largest) − (sum of the k/2 smallest), with k/2 rounded down.

For an odd k, the middle element has no partner. It is the target and costs 0.

#### Algorithm

1. Sort the first k elements and output the difference of the two sums.
2. For i from k to n − 1: find a[i − k] by [[a3-binary-search|binary search]] and close the gap, find the place for a[i], open a gap there and write it in. Then output the difference of the two sums.

#### Why it is correct

- Removing one element from a sorted array and inserting another at its place leaves the array sorted. So it always holds the current window in order.
- If the leaving value occurs several times, the search may find any copy. All copies are equal, so the array looks the same afterwards.
- By the pairs, the difference of the sums is the cost of the median, which is the smallest cost.

#### Dry run

Example 1, k = 3. One element is in the lower part, one in the upper part, and the middle one is skipped.

| i | Leaves | Arrives | Sorted window | Lower sum | Upper sum | Cost |
|---|---|---|---|---|---|---|
| | | first window | 2 3 4 | 2 | 4 | 2 |
| 3 | 2 | 5 | 3 4 5 | 3 | 5 | 2 |
| 4 | 4 | 8 | 3 5 8 | 3 | 8 | 5 |
| 5 | 3 | 1 | 1 5 8 | 1 | 8 | 7 |
| 6 | 5 | 2 | 1 2 8 | 1 | 8 | 7 |
| 7 | 8 | 1 | 1 1 2 | 1 | 2 | 1 |

Output: `2 2 5 7 7 1`. For Example 2 the two windows give 17 − 6 = 11 and 14 − 5 = 9.

#### Java code

```java title="Approach 3: sorted window, difference of two sums (O(n · k))"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.Arrays;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = nextInt(in), k = nextInt(in);
        int[] a = new int[n];
        for (int i = 0; i < n; i++) a[i] = nextInt(in);

        int[] sorted = Arrays.copyOf(a, k);          // the first window, then always the current one
        Arrays.sort(sorted);
        StringBuilder out = new StringBuilder();
        out.append(upperMinusLower(sorted)).append(' ');
        for (int i = k; i < n; i++) {
            replace(sorted, a[i - k], a[i]);
            out.append(upperMinusLower(sorted)).append(' ');
        }
        System.out.println(out.toString().trim());
    }

    /** The sum of the largest k/2 values minus the sum of the smallest k/2; an odd middle is skipped. */
    static long upperMinusLower(int[] sorted) {
        int k = sorted.length;
        long lower = 0, upper = 0;
        for (int j = 0; j < k / 2; j++) lower += sorted[j];
        for (int j = k - k / 2; j < k; j++) upper += sorted[j];
        return upper - lower;
    }

    /** Takes one copy of `leaving` out of the sorted array and puts `entering` in, by shifting. */
    static void replace(int[] sorted, int leaving, int entering) {
        int last = sorted.length - 1;
        int gap = Arrays.binarySearch(sorted, leaving);
        System.arraycopy(sorted, gap + 1, sorted, gap, last - gap);
        int at = Arrays.binarySearch(sorted, 0, last, entering);
        if (at < 0) at = -at - 1;
        System.arraycopy(sorted, at, sorted, at + 1, last - at);
        sorted[at] = entering;
    }

    static int nextInt(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;                        // a double holds every value up to 10^9 exactly
    }
}
```

#### Time complexity

**O(k log k + (n − k) · k).** Each move does two binary searches, shifts up to 2(k − 1) elements, and then adds k numbers. For n = 2 · 10^5 and k = 10^5 the additions alone are 10^10. I measured 7 to 8 s for the whole program at that size (3 runs on each of five inputs, OpenJDK 17, a laptop with other work going on), against a limit of 1 s.

#### Space complexity

**O(k)**: the sorted array.

#### The bridge to the next approach

> "How much do the two sums really change in one move? One element leaves: subtract it from its half. One arrives: add it. And at most one or two elements cross the middle: subtract from one side, add to the other. That's a handful of additions instead of 10^5. So I should keep the sums. I need to know which elements move, though. The one that leaves can be anywhere. The ones that cross are always at the border: the largest of the lower half, or the smallest of the upper half. A structure that deletes any element and finds its first and last one quickly is an ordered set."

### Approach 4: Two ordered sets with running sums (recommended)

#### What I say out loud

> "I keep the lower half and the upper half in two `TreeSet`s, and a `long` sum for each. The rule is: no element moves without its sum. After each move the cost is one line of arithmetic from the two sums, the median and the two sizes."

#### Intuition

First the formula. Let the lower half `low` hold the `need` = (k + 1) / 2 smallest elements, so its largest one is the median m. The upper half `high` holds the other k − need.

- Every element of `low` must be raised to m. Together: m · need − lowSum.
- Every element of `high` must be lowered to m. Together: highSum − m · (k − need).

The median itself is in `low` and contributes m − m = 0. No absolute values are left, and no element is looked at one by one.

Now the sums. Think of them as two accounts. Each time an element enters or leaves a set, its value is booked. This is the move of Example 1 where the window goes from `4 3 5` to `3 5 8`:

```text
                      low      lowSum      high     highSum
before              { 3, 4 }     7        { 5 }        5
4 leaves            { 3 }        3        { 5 }        5
8 enters low        { 3, 8 }    11        { 5 }        5
8 goes up           { 3 }        3        { 5, 8 }    13
5 comes down        { 3, 5 }     8        { 8 }        8

m = 5:   cost = (5 * 2 - 8) + (8 - 5 * 1) = 2 + 3 = 5
```

Check that in each line the sum matches the set. A crossing is always two bookings: minus on one side, plus on the other. The total lowSum + highSum changes only when an element enters or leaves the window.

The sets are Java's [[c1-treemap|TreeSet]]s: balanced trees that keep their entries in order, and that add, delete, and find the first or last entry in O(log size) steps. They hold **positions**, compared by value, and by position if the values are equal. A set ignores an entry that compares as equal to one it already has. With the position as tie-breaker, that never happens, and equal values stay separate entries.

#### Algorithm

For each position i:

1. If i ≥ k, delete position i − k from the set that contains it, and subtract its value from that set's sum.
2. Add i to `low`, and its value to `lowSum`.
3. Move the largest entry of `low` to `high`. Subtract its value from `lowSum` and add it to `highSum`.
4. If `low` has fewer than `need` entries, move the smallest entry of `high` to `low`, and book it in the same way.
5. If i ≥ k − 1, take m from the last entry of `low` and output (m · need − lowSum) + (highSum − m · (k − need)).

#### Why it is correct

**Invariant 1 (the sets):** after step 4, `low` holds the `need` smallest elements of the window and `high` the others. While the first window fills up, `low` holds everything until it has `need` entries.

- Deleting an element does not disturb the order between the sets.
- In step 3 the largest entry goes up, so nothing that stays in `low` is larger than anything in `high`.
- After step 3, `low` can lack at most one entry, since only one left. The smallest entry of `high` is the right one to fill the place.

**Invariant 2 (the sums):** `lowSum` is the sum of the values in `low`, and `highSum` is the sum of the values in `high`. Every line that changes a set is followed by the booking for the same element, so this stays true.

By invariant 1, m is the median, and by the argument of Approach 2 it is a best target. By invariant 2, the formula adds up exactly the differences to m.

**Short spoken version (20–30 seconds):**

> "Moving the target one step costs one for every element behind it and saves one for every element in front of it. So the best target has half of the elements on each side: the median. The cost is then median times count minus sum for the lower half, and sum minus median times count for the upper half. One move of the window changes each sum by at most a few elements, and two ordered sets tell me which ones."

#### Dry run

Example 1, k = 3, `need` = 2. The sums are written behind the sets.

| i | a[i] | Deleted | Goes up | Comes down | low | lowSum | high | highSum | m | Cost |
|---|---|---|---|---|---|---|---|---|---|---|
| 0 | 2 | | 2 | 2 | 2@0 | 2 | | 0 | | |
| 1 | 4 | | 4 | 4 | 2@0, 4@1 | 6 | | 0 | | |
| 2 | 3 | | 4 | | 2@0, 3@2 | 5 | 4@1 | 4 | 3 | (6 − 5) + (4 − 3) = 2 |
| 3 | 5 | 2@0 | 5 | 4 | 3@2, 4@1 | 7 | 5@3 | 5 | 4 | (8 − 7) + (5 − 4) = 2 |
| 4 | 8 | 4@1 | 8 | 5 | 3@2, 5@3 | 8 | 8@4 | 8 | 5 | (10 − 8) + (8 − 5) = 5 |
| 5 | 1 | 3@2 | 5 | 5 | 1@5, 5@3 | 6 | 8@4 | 8 | 5 | (10 − 6) + (8 − 5) = 7 |
| 6 | 2 | 5@3 | 2 | 2 | 1@5, 2@6 | 3 | 8@4 | 8 | 2 | (4 − 3) + (8 − 2) = 7 |
| 7 | 1 | 8@4 | 2 | | 1@5, 1@7 | 2 | 2@6 | 2 | 1 | (2 − 2) + (2 − 1) = 1 |

Output: `2 2 5 7 7 1`. An entry `5@3` means value 5 at position 3. In step 7 the 8 leaves from `high`, so highSum drops from 8 to 0 first, and then the 2 comes up.

#### Java code

```java title="Approach 4: two ordered sets with running sums"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.Comparator;
import java.util.TreeSet;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = nextInt(in), k = nextInt(in);
        int[] a = new int[n];
        for (int i = 0; i < n; i++) a[i] = nextInt(in);

        // Positions, ordered by value and then by position, so equal values stay separate entries.
        Comparator<Integer> order = Comparator.comparingInt((Integer i) -> a[i]).thenComparingInt(i -> i);
        TreeSet<Integer> low = new TreeSet<>(order), high = new TreeSet<>(order);
        long lowSum = 0, highSum = 0;                    // always the sums of what is in the two sets
        int need = (k + 1) / 2;                          // low holds this many, the smallest ones

        StringBuilder out = new StringBuilder();
        for (int i = 0; i < n; i++) {
            if (i >= k) {                                // a[i - k] leaves its set and that set's sum
                if (low.remove(i - k)) lowSum -= a[i - k];
                else {
                    high.remove(i - k);
                    highSum -= a[i - k];
                }
            }
            low.add(i);                                  // a[i] enters through low
            lowSum += a[i];

            int up = low.pollLast();                     // the largest of low crosses to high
            lowSum -= a[up];
            high.add(up);
            highSum += a[up];
            if (low.size() < need) {
                int down = high.pollFirst();             // the smallest of high crosses back
                highSum -= a[down];
                low.add(down);
                lowSum += a[down];
            }
            if (i >= k - 1) {
                long median = a[low.last()];
                long cost = (median * need - lowSum) + (highSum - median * (k - need));
                out.append(cost).append(' ');
            }
        }
        System.out.println(out.toString().trim());
    }

    static int nextInt(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;                        // a double holds every value up to 10^9 exactly
    }
}
```

`median` is a `long` on purpose. `median * need` can reach 10^9 · 10^5 = 10^14.

#### Time complexity

**O(n log k)**, in the worst case too. Each of the n steps does at most seven changes to the sets (two attempts to delete, one entry in, one up, one down), each O(log k). `TreeSet` guarantees this bound for adding and removing in its documentation. The sums cost at most six additions per step, and the formula a fixed number of steps.

So the 10^5 additions per window of Approach 3 have become six. Measured 0.27 s at n = 2 · 10^5, k = 10^5 with random values (median of 7 runs of the whole program, same setup).

#### Space complexity

**O(k)**: one tree node per element of the window, and two `long`s. The input array is not counted.

#### The bridge to the alternative

> "This is my answer. The formula needs only the median, and the count and the sum of the elements below it. Those are prefix questions: 'how many, and how much, up to this value?' If all values are known in advance, a Fenwick tree answers such questions from plain arrays, without tree nodes."

### Alternative: Two Fenwick trees, counts and sums

Useful when speed matters, or when the target follows another rule than the median. It needs all values in advance.

#### What I say out loud

> "I rename the values to ranks 1 to m. One Fenwick tree counts the window's elements per rank, a second one adds up their values. One walk from the largest block to the smallest finds the median, and collects the count and the sum of everything below it on the way."

#### Intuition

A [[a12-fenwick|Fenwick tree]] is an array in which each cell stores the total of one block of neighbouring ranks. To change one rank, you update about log m cells. To find the median, you skip blocks from left to right: a block is skipped if, with it, there are still fewer than `need` elements.

For the window `3 5 8` of Example 1, where the ranks 1 to 6 stand for the values 1, 2, 3, 4, 5, 8:

```text
rank          1    2    3    4  |  5    6
count         0    0    1    0  |  1    1
sum           0    0    3    0  |  5    8
            \________________/     ^
             skipped as one block  the median: rank 5, value 5
             below = 1, belowSum = 3
```

The skipped part is exactly what the formula needs for the lower side. The upper side is the rest: total minus belowSum, for k − below elements. If more elements are equal to the median, they are in the rest, and each contributes 0.

#### Algorithm

1. Sort a copy of all values and drop repetitions. The rank of a value is its place in this list, starting at 1.
2. For each i: add a[i] to both trees and to `total`. If i ≥ k, take a[i − k] out in the same way.
3. If i ≥ k − 1, walk over the block sizes from the largest power of two down to 1. Skip the next block if below + its count is less than (k + 1) / 2. When skipping, add its count to `below` and its sum to `belowSum`.
4. The next rank is the median m. Output (m · below − belowSum) + ((total − belowSum) − m · (k − below)).

#### Why it is correct

- The walk stops in front of the first rank at which the running count reaches (k + 1) / 2. That is the rank of the median.
- Both trees have the same blocks. So `belowSum` is the sum of exactly the elements that `below` counts: those smaller than m.
- All other elements are ≥ m. So both brackets add up real distances, and their total is the cost of the median.

#### Dry run

Example 1, k = 3. A search is successful once 2 elements are reached.

| i | Window | Median m | below | belowSum | total | Lower side | Upper side | Cost |
|---|---|---|---|---|---|---|---|---|
| 2 | 2 4 3 | 3 | 1 | 2 | 9 | 3 − 2 = 1 | 7 − 6 = 1 | 2 |
| 3 | 4 3 5 | 4 | 1 | 3 | 12 | 4 − 3 = 1 | 9 − 8 = 1 | 2 |
| 4 | 3 5 8 | 5 | 1 | 3 | 16 | 5 − 3 = 2 | 13 − 10 = 3 | 5 |
| 5 | 5 8 1 | 5 | 1 | 1 | 14 | 5 − 1 = 4 | 13 − 10 = 3 | 7 |
| 6 | 8 1 2 | 2 | 1 | 1 | 11 | 2 − 1 = 1 | 10 − 4 = 6 | 7 |
| 7 | 1 2 1 | 1 | 0 | 0 | 4 | 0 − 0 = 0 | 4 − 3 = 1 | 1 |

In the last window two elements equal the median. `below` is 0, and both 1s are on the upper side with cost 0.

#### Java code

```java title="Alternative: Fenwick trees for counts and sums"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.Arrays;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = nextInt(in), k = nextInt(in);
        int[] a = new int[n];
        for (int i = 0; i < n; i++) a[i] = nextInt(in);

        // Rename each value to its rank 1..m in sorted order.
        int[] sorted = a.clone();
        Arrays.sort(sorted);
        int m = 0;
        for (int i = 0; i < n; i++) {
            if (i == 0 || sorted[i] != sorted[i - 1]) sorted[m++] = sorted[i];
        }
        int[] rank = new int[n];
        for (int i = 0; i < n; i++) rank[i] = Arrays.binarySearch(sorted, 0, m, a[i]) + 1;

        int[] count = new int[m + 1];                // Fenwick tree: how many elements per rank
        long[] sum = new long[m + 1];                // Fenwick tree: the sum of those elements
        long total = 0;
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < n; i++) {
            change(count, sum, rank[i], +1, a[i]);
            total += a[i];
            if (i >= k) {
                change(count, sum, rank[i - k], -1, -a[i - k]);
                total -= a[i - k];
            }
            if (i < k - 1) continue;

            // Walk down to the median and collect everything smaller than it on the way.
            int r = 0, below = 0;
            long belowSum = 0;
            for (int step = Integer.highestOneBit(m); step > 0; step /= 2) {
                if (r + step <= m && below + count[r + step] < (k + 1) / 2) {
                    r += step;
                    below += count[r];
                    belowSum += sum[r];
                }
            }
            long median = sorted[r];                 // rank r + 1 is entry r of the sorted values
            long cost = (median * below - belowSum) + ((total - belowSum) - median * (k - below));
            out.append(cost).append(' ');
        }
        System.out.println(out.toString().trim());
    }

    static void change(int[] count, long[] sum, int r, int deltaCount, int deltaSum) {
        for (; r < count.length; r += r & -r) {
            count[r] += deltaCount;
            sum[r] += deltaSum;
        }
    }

    static int nextInt(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;                        // a double holds every value up to 10^9 exactly
    }
}
```

#### Time complexity

**O(n log n)** in the worst case: the sort and the renaming, then at most two updates and one walk per step, each about log m steps with m ≤ n. Measured 0.15 s at n = 2 · 10^5, k = 10^5 (same setup as before).

#### Space complexity

**O(n)**: the sorted copy, the ranks, and two arrays for the trees.

## 5. Comparison table

n is the number of elements, k the window size.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Every element as target | O((n − k + 1) · k²) | the same | O(1) |
| 2. Sort, median as target | O((n − k + 1) · k log k) | the same | O(k) |
| 3. Sorted window, two sums | O(k log k + (n − k) · k) | the same; 7 to 8 s measured at k = n/2 | O(k) |
| 4. Two ordered sets, running sums | O(n log k) | O(n log k) | O(k) |
| Alternative: Fenwick trees | O(n log n) | O(n log n) | O(n) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Every element as target | Needs no idea about the best target | Cubic for large k | To test the others |
| 2. Sort, median as target | A few lines; shows the main idea | Repeats all the work for each window | For small k, or a single window |
| 3. Sorted window, two sums | The formula is easy to see | Still adds up k numbers per window | For k up to about a thousand |
| 4. Two sets, running sums | Exact, no values needed in advance, a handful of additions per move | Each crossing needs two bookings | The answer to give |
| Alternative: Fenwick trees | Fastest here; one walk gives count and sum | Needs all values in advance | Fixed data, or other rules for the target |

## 6. Which solution to give, and when to stop optimizing

**The solution I recommend:** Approach 4. It separates the two questions well: the sets find the best target, the sums give its cost.

**Is it optimal?** In the worst case every element must be read, so Ω(n) is a lower bound for any method. Approach 4 is a factor of log k above that. I know of no linear method for general values, and I would say it that way. I would not claim that none exists.

**When another is better in practice:** if all data is there in advance and speed counts, the Fenwick version took about half the time in my measurements. For a single window, sort once, as in Approach 2.

**Where to stop:** at Approach 4. Spend the time you have left on checking the bookings and the overflow, not on a faster structure.

## 7. Interview script: code it and test it

### What I say while coding

> "Sums, median and cost are `long`. The products are too."

> "Each time I touch a set, the next line touches its sum. I write the pairs of lines together, so I can check them together."

> "The leaving element: I ask `low` to delete it. If that returns `false`, it was in `high`, and I correct the other sum."

> "At the end one formula. No absolute value, because I know which side each element is on."

### Testing out loud

**Example 1 (normal case):** traced in section 4. Prints `2 2 5 7 7 1`.

**Example 2, even k:** `5 4` / `7 2 10 4 3`, `need` = 2.

| i | a[i] | Deleted | Goes up | Comes down | low | lowSum | high | highSum | m | Cost |
|---|---|---|---|---|---|---|---|---|---|---|
| 0 | 7 | | 7 | 7 | 7@0 | 7 | | 0 | | |
| 1 | 2 | | 7 | 7 | 2@1, 7@0 | 9 | | 0 | | |
| 2 | 10 | | 10 | | 2@1, 7@0 | 9 | 10@2 | 10 | | |
| 3 | 4 | | 7 | | 2@1, 4@3 | 6 | 7@0, 10@2 | 17 | 4 | (8 − 6) + (17 − 8) = 11 |
| 4 | 3 | 7@0 | 4 | | 2@1, 3@4 | 5 | 4@3, 10@2 | 14 | 3 | (6 − 5) + (14 − 6) = 9 |

Prints `11 9`.

**Equal values on both sides, one leaves:** `6 3` / `5 5 1 5 1 1`, `need` = 2. The table starts with the first complete window.

| i | a[i] | Deleted | low | lowSum | high | highSum | m | Cost |
|---|---|---|---|---|---|---|---|---|
| 2 | 1 | | 1@2, 5@0 | 6 | 5@1 | 5 | 5 | (10 − 6) + 0 = 4 |
| 3 | 5 | 5@0 | 1@2, 5@1 | 6 | 5@3 | 5 | 5 | (10 − 6) + 0 = 4 |
| 4 | 1 | 5@1 | 1@2, 1@4 | 2 | 5@3 | 5 | 1 | 0 + (5 − 1) = 4 |
| 5 | 1 | 1@2 | 1@4, 1@5 | 2 | 5@3 | 5 | 1 | 0 + (5 − 1) = 4 |

Prints `4 4 4 4`.

**Larger than an `int`:** `6 6` / `1 1 1 1000000000 1000000000 1000000000`. At the end lowSum = 3 and highSum = 3,000,000,000, with m = 1. The cost is (3 − 3) + (3,000,000,000 − 3) = `2999999997`.

**k = 1:** `3 1` / `7 3 9`. `need` = 1, and `high` is empty after each step. The only element is the median: (7 − 7) + (0 − 0) = 0. Prints `0 0 0`.

**k = n:** `5 5` / `4 1 1 9 2`. At the end `low` is 1, 1, 2 with sum 4, `high` is 4, 9 with sum 13, m = 2. The cost is (6 − 4) + (13 − 4) = 11. Prints `11`.

**All values equal:** `5 3` / `6 6 6 6 6`. In each window lowSum = 12, highSum = 6 and m = 6. The cost is (12 − 12) + (6 − 6) = 0. Prints `0 0 0`.

**n = 1:** `1 1` / `42`. Prints `0`.

**Official tests:** every program on this page prints the expected output on all 12 official CSES tests stored with this site. They are small, with n ≤ 10 and values ≤ 10. So they would not notice an overflow. The tests for this page add large values and n = 2 · 10^5.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 4 min | Free target, independent windows, size of the sums |
| Best target for one window | 7 min | The one-step argument, a small window as a check |
| The formula with two sums | 5 min | Get rid of the absolute values |
| Updating it | 6 min | What enters, leaves, crosses; which structure finds those elements |
| Code | 10 min | Sets and sums, line by line in pairs |
| Test | 6 min | Example 1 with all sums, an overflow case, k = 1 |
| Follow-ups | 7 min | Different prices, weights, squared cost |

Keep the two questions apart. If you do not find the best target, take a window of four numbers and write down the cost for each target, as in Approach 1. The flat bottom shows it. If you know the target but the update is unclear, write the formula first. Then ask of each number in it how it changes when one element moves.

## 9. Interviewer challenges

### About the best target

#### Why the median and not the average?

**What they are testing:** whether you know what each of the two minimizes, and can show it.

**How to reason:** use the one-step argument. Only the number of elements on each side matters, not how far away they are.

**What I say:** "If I move the target by one, each element adds or saves exactly one, no matter how far away it is. So only the counts on both sides matter, and they balance at the median. The average balances the distances instead. For 1, 1, 10 the average is 4 and costs 12. The median is 1 and costs 9."

**Nuance:** the average is the best real-valued target if the cost is the *squared* difference. In Example 1, a program with the average, rounded down, prints `2 2 5 8 8 1`. Four of six windows are right, so a small test can hide this mistake.

#### For an even k there are two medians. Does it matter which one you take?

**What they are testing:** whether you understand the flat part of the cost.

**How to reason:** count the elements on both sides of a target between the two middles.

**What I say:** "No. Between the two middle elements there are k/2 elements on each side, so a step costs as much as it saves. Every target there gives the same total. For 2, 4, 7, 10 all targets from 4 to 7 cost 11. You can also see it in the formula: with equal sizes, m · need and m · (k − need) cancel, and the cost is highSum − lowSum."

**Nuance:** so for an even k the median does not even appear in the result. That is why Example 2 cannot find a mistake in the median term. An odd k can.

### About the sums

#### Do you really need `long`? The values fit in an `int`.

**What they are testing:** whether you bound sums and products, not only the input.

**How to reason:** build the most expensive window.

**What I say:** "Half of the elements at 1 and half at 10^9 is the worst case. With k = 2 · 10^5 that costs 99,999,999,900,000. An `int` ends at about 2.1 · 10^9. Six elements are enough to break it: three 1s and three times 10^9 cost 2,999,999,997, and with `int`s the program prints −1,294,967,299."

**Nuance:** `int` arithmetic wraps around, and the errors in the two sums cancel as long as the final cost fits in an `int`. So a version with `int` everywhere is right on many tests although its sums have overflowed inside. Mixing is worse. With `long` sums but an `int` median, five elements of 10^9 give −4294967296 instead of 0.

#### How do you make sure that the sums never drift away from the sets?

**What they are testing:** how you protect state that is stored twice.

**How to reason:** name the invariant and a cheap check for it.

**What I say:** "The sums are derived data: they must always equal the total of their set. So I pair each change of a set with its booking. While testing I'd add a check that recomputes both sums from the sets after each step, for small inputs. There's also a cheap one: lowSum + highSum must be the plain sum of the window."

**Nuance:** the cheap check does not see an element booked on the wrong side. With whole numbers there are no rounding errors. With `double` values the sums would slowly drift, and you would recompute them from time to time.

#### Could you use two heaps instead of the sets?

**What they are testing:** whether you see what deletion means for the sums.

**How to reason:** ask when a leaving element must disappear from the sum, and when it can disappear from the heap.

**What I say:** "Yes, with lazy deletion: a leaving element stays in its heap until it reaches the top. But it must leave the *sum* at once. So I'd need to know which half it is counted in, for example with a flag per position. The sets tell me that when I delete."

**Nuance:** the heaps can grow to n entries, because dead entries deep inside stay there. The sets never hold more than the window.

## 10. Follow-up questions the interviewer might ask

**"Raising an element by 1 costs u, lowering it costs d."**
A step to the right now costs u for each element on the left and saves d for each one on the right. The best target is the element with rank k · d / (u + d), rounded up. Change `need` to that, and multiply the two parts of the formula by u and d. Still O(n log k) time and O(k) space.

**"You may only raise elements."**
Then the target is the maximum of the window, and the cost is k · maximum − sum. The maximum comes from a [[nc-sliding-window-maximum|sliding window maximum]]. O(n) time, O(k) space.

**"The cost is the square of the difference."**
Now the average is the best real-valued target, and the cost is (sum of squares) − (sum)² / k. If the target must be an integer, take the integer nearest to the average. Two running sums are enough, no sets. O(n) time, O(1) extra space. Check the size: the sum of squares can reach 2 · 10^23, which does not fit in a `long`.

**"Each element has a weight, and moving it by 1 costs that weight."**
Use the **weighted median**: the first element at which the running weight reaches half of the total. In the Fenwick version, store weights instead of counts, and weight times value as the second sum. O(n log n) time, O(n) space.

**"Only one window: the whole array."**
Sort once and add up the differences to the median: [[cses-stick-lengths|Stick Lengths]]. O(n log n) time.

**"Make the window a run of consecutive numbers, such as 5, 6, 7, in this order."**
Replace a[i] by a[i] − i. The window is a consecutive run exactly if all these new values are equal. So it is the same problem on another array. O(n log k) time, O(k) space.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Taking the average as the target.** It minimizes the squared differences. Example 1 then prints `2 2 5 8 8 1` instead of `2 2 5 7 7 1` (verified).
- **Trying to update the cost with the new element alone.** When the median moves, the distance of *every* element changes. That is why the page keeps sums and counts, not the old cost.
- **Using highSum − lowSum for every k.** That is right if both halves have the same size. With an odd k, `low` has one element more. Example 1 then prints `-1 -2 0 2 5 0` (verified), and Example 2 is still right.

### Implementation mistakes

> [!MISTAKE] Moving an element without its sum
> If the smallest entry of `high` comes down and `highSum` is not reduced, that value is counted on both sides from then on. Example 1 prints `8 12 20 27 29 23` instead of `2 2 5 7 7 1` (verified). The error grows with every such move.

- **Always subtracting the leaving value from `lowSum`.** In Example 1 only the last element leaves from `high`, so the output is `2 2 5 7 7 17`: one wrong number at the very end (verified).
- **`int` for the sums or the cost.** `6 6` / `1 1 1 1000000000 1000000000 1000000000` prints `-1294967299` instead of `2999999997` (verified). Both examples and all stored official tests still pass.
- **A comparator without the tie-breaker.** The set ignores the second of two equal values, but its value is still added to the sum. Example 1 prints `2 2 5 7 7 -2` (verified). A negative cost is a sure sign that sums and sets disagree.
- **Counting the middle element in the upper sum in Approach 3.** The upper part starts at index k − k/2, not at k/2. With k/2, Example 1 prints `5 6 10 12 9 2` (verified). For an even k both are the same.

## 12. Pattern recognition

**The pattern:** a window summary that depends on the sorted order *and* on totals. Find the element where the order is cut, and keep a running sum for each side of the cut. A sum of absolute differences then becomes a formula with counts and sums.

**Signals in the problem statement:**

- "Make all elements equal" with a cost equal to the difference: the target is the median.
- A sum of |x − t| over many x: split it at t, and the absolute values disappear.
- "For each window": update the counts and sums, do not add them up again.

**Related problems in this list:**

- [[cses-stick-lengths|Stick Lengths]]: the same cost for one fixed array, so one sort is enough.
- [[cses-sliding-window-median|Sliding Window Median]]: the same cut in the same window, without the sums.
- [[nc-find-median-from-data-stream|Find Median from Data Stream]]: two halves of data that only grows.
- [[cses-sliding-window-sum|Sliding Window Sum]]: a running sum without any order, the simplest case of a booking.

**Takeaway:** split an absolute value at the point where its sign changes. After that you need only counts and sums, and those are easy to keep up to date.

## 13. 60-second revision card

**Key insight:** a step of the target costs 1 for every element behind it and saves 1 for every element in front of it. So the median is the best target, and the cost follows from the sums of the two halves.

**Invariant:** `low` holds the `need` = (k + 1) / 2 smallest elements of the window, `high` the rest, and `lowSum` and `highSum` are always the sums of exactly these elements.

**Complexity:** O(n log k) time, O(k) extra space.

**Formula:** cost = (m · need − lowSum) + (highSum − m · (k − need)). Written shorter: highSum − lowSum, plus m if k is odd.

**Code skeleton** (it uses the shorter formula):

```java title="Sliding Window Cost, two sets and two sums"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.Comparator;
import java.util.TreeSet;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = nextInt(in), k = nextInt(in);
        int[] a = new int[n];
        for (int i = 0; i < n; i++) a[i] = nextInt(in);
        Comparator<Integer> order = Comparator.comparingInt((Integer i) -> a[i]).thenComparingInt(i -> i);
        TreeSet<Integer> low = new TreeSet<>(order), high = new TreeSet<>(order);
        long lowSum = 0, highSum = 0;
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < n; i++) {
            if (i >= k) {
                if (low.remove(i - k)) lowSum -= a[i - k];
                else if (high.remove(i - k)) highSum -= a[i - k];
            }
            low.add(i);
            int up = low.pollLast();
            high.add(up);
            lowSum += a[i] - a[up];
            highSum += a[up];
            if (low.size() < (k + 1) / 2) {
                int down = high.pollFirst();
                low.add(down);
                lowSum += a[down];
                highSum -= a[down];
            }
            if (i >= k - 1) {
                long median = k % 2 == 1 ? a[low.last()] : 0;    // an even window cancels it out
                out.append(highSum - lowSum + median).append(' ');
            }
        }
        System.out.println(out.toString().trim());
    }

    static int nextInt(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;                        // a double holds every value up to 10^9 exactly
    }
}
```

**Main traps:**

- `long` for the sums, the median in the product, and the cost.
- Every crossing changes both sums.
- The leaving element can be in either half.
- Order by value, then position, so that equal values stay separate.
- An odd k has one element more in `low`: do not forget the median term.

**What to say in one breath:** "The cheapest common value is the median, because a step away from it moves away from at least half of the elements. I keep the smaller and the larger half in two tree sets of positions and a running sum for each. Per move I delete the old element, send the new one through the lower set, let at most two elements cross, and book each change in the sums. The cost is median times count minus sum below, plus sum minus median times count above. O(n log k), with `long`."
