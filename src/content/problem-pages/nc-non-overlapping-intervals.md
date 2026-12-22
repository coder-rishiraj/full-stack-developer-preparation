---
problemId: nc-non-overlapping-intervals
title: Non Overlapping Intervals
source: neetcode
sourceUrl: https://leetcode.com/problems/non-overlapping-intervals/
difficulty: medium
patterns: [intervals, greedy, dynamic-programming]
relatedLessons: [a10-interval-scheduling, a2-intervals, a10-sorting-greedy, a10-local-vs-global, a11-1d-dp, a3-lower-upper-bounds]
companies: []
timeToSolve: 25
---

## 1. Problem restatement

You get a list of intervals `[start, end]`. Some of them overlap. Remove as few as possible, so that no two of the remaining ones overlap. Return how many you removed. You do not have to say which ones.

Intervals that only touch are fine: `[1, 2]` and `[2, 3]` do not overlap.

**Example 1**

- Input: `intervals = [[1, 2], [2, 3], [3, 4], [1, 3]]`
- Output: `1`
- Why: `[1, 3]` overlaps `[1, 2]` and `[2, 3]`. Without it, the other three only touch.

**Example 2**

- Input: `intervals = [[1, 2], [1, 2], [1, 2]]`
- Output: `2`
- Why: all three cover the same range, so only one can stay.

**What the problem statement guarantees**

- There is at least one interval, and there are at most 10^5.
- `-5 * 10^4 <= start < end <= 5 * 10^4`. Numbers can be negative, and every interval has a length of at least 1.
- Touching at one point is not an overlap.

## 2. Practice first: try it before reading on

If you have not solved this problem yourself yet, stop here. The final code is about ten lines. The hard part is to choose the right rule, and to know why it is right. Several wrong rules pass the examples.

**How to practise**

1. Set a timer for 25 minutes and talk out loud.
2. Turn the question around: what do you want to have as many of as possible?
3. Find a slow method that is certainly correct for small inputs. You will need it to test your ideas.
4. Write down two or three fast rules that sound good. For each one, look for a counterexample with three intervals.
5. For the rule that survives, write one sentence that explains why it can never do harm.

Open a hint only after two minutes without progress. After each hint, close it and try again before opening the next one.

> [!HINT] Hint 1: a small nudge
> Removing the fewest is the same as keeping the most. Imagine that you fill a day from left to right with as many meetings as possible. Which property of the first meeting matters for the rest of the day?

> [!HINT] Hint 2: the kind of tool you need
> After you have kept some intervals, the only thing that matters for the future is where the last one ends. A smaller end is never worse. This allows a greedy choice, after sorting by the right number.

> [!HINT] Hint 3: almost the whole plan
> Sort by end. Go through the list, and keep an interval if it starts at or after the end of the last one you kept. Count the kept ones, and return n minus that count. Then explain why the interval with the earliest end can always be part of a best solution.

**Check yourself before revealing the walkthrough**

- [ ] `[[1, 100], [2, 3], [4, 5]]` gives 1, not 2
- [ ] `[[1, 5], [4, 7], [6, 10]]` gives 1, not 2
- [ ] `[[1, 2], [2, 3]]` gives 0, and so does `[[-5, -1]]`
- [ ] I return the number of removed intervals, not of kept ones
- [ ] I can prove my rule in three sentences

## 3. Interview script: understand the problem (≈3 min)

The statement is short, and the examples are small. The danger is to jump to a rule. Use the dialogue to get the definition right, and one example that is large enough to test rules on.

**Me:** I remove intervals until no two of the rest overlap, and I want to remove as few as possible. I return only the number?

**Interviewer:** Yes, only the number.

**Me:** Touching is allowed? `[1, 2]` and `[2, 3]` can both stay?

**Interviewer:** Yes.

**Me:** So an interval may start exactly where another one ends. Can the numbers be negative?

**Interviewer:** Yes, from −50,000 to 50,000.

**Me:** Then I must not start any "last end" variable at 0. Is the start always smaller than the end?

**Interviewer:** Always.

**Me:** Can the same interval occur twice?

**Interviewer:** Yes. Each occurrence counts as its own interval.

**Me:** Is there an order in the input? And how many are there?

**Interviewer:** No order, up to 10^5.

**Me:** So n squared is about 10^10, too slow. I need something like n log n. One example by hand: `[[5, 9], [1, 8], [7, 10], [2, 4], [4, 6]]`.

```text
time        1   2   3   4   5   6   7   8   9   10
[1, 8]      [===========================)
[2, 4]          [=======)
[4, 6]                  [=======)
[5, 9]                      [===============)
[7, 10]                             [===========)
```

**Me:** I can keep `[2, 4]`, `[4, 6]` and `[7, 10]`. Can I keep four? Then I'd remove only one. But `[1, 8]` overlaps all the others, so it has to go if anything else stays. And `[5, 9]` overlaps both `[4, 6]` and `[7, 10]`. So at least one more must go. The answer is 2.

**Me:** And I'd like to say it the other way round: I look for the largest set of intervals without an overlap. The answer is n minus its size.

An interval that contains its start but not its end is called **half-open**. That is how the intervals behave here, and the drawing shows it with `[` and `)`.

### Given constraints

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ n ≤ 10^5, for n intervals | All pairs are about 5 · 10^9 tests, too many. n log n is about 1.7 · 10^6 steps, no problem. |
| −5 · 10^4 ≤ start < end ≤ 5 · 10^4 | Negative numbers: the "nothing kept yet" value must be smaller than every start. No intervals of length zero. |
| Touching is not an overlap | An interval fits after the last kept one if `start >= last end`. |
| Return the minimum number of removals | One number. I do not need to store which intervals I keep. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Equal intervals count separately | n is the length of the array. No set, no removal of duplicates. |
| The input is in no order | I need to sort if my solution depends on an order. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The caller's array should keep its order | The statement does not allow or forbid changing it. I sort a copy, which costs O(n) memory. |
| Every row has exactly two numbers and is not null | The constraints say so. I add no checks. |

### Edge cases I will keep in mind

- One interval: `[[3, 8]]`, nothing to remove.
- Only negative numbers: `[[-5, -1]]`.
- Touching at a negative number: `[[-3, -1], [-1, 2]]`.
- All intervals equal: `[[1, 2], [1, 2], [1, 2]]`.
- One interval inside another: `[[1, 10], [3, 4]]`. The inner one should stay.
- The largest range: `[[-50000, 50000], [-50000, -49999], [49999, 50000]]`.

## 4. Think out loud: from first idea to best solution

> "Each interval is kept or removed. That gives a search over all choices, exponential, but correct. In that search only one thing matters about the past: the last interval that I kept. So dynamic programming does it in n squared, and with a binary search in n log n. Then I look at the table and see that it only ever needs one number. That's the greedy solution: always keep the one that ends first."

### Approach 1: Try both choices for every interval (too slow)

#### What I say out loud

> "I turn it around: I want to keep as many as possible. I sort by start, so that I can decide from left to right. For each interval I try both: remove it, or keep it if it starts at or after the end of the last one I kept. I take the better result. That's up to 2 to the n, so only for small inputs, but it's certainly correct."

#### Intuition

Why sort first? If the kept intervals come in the order of their starts, a new one can only be in conflict with the last one that was kept. All others before it ended even earlier. So the whole past fits into one number, `lastEnd`.

The method `keepMost(i, lastEnd)` makes a promise: it returns the most intervals that can be kept from position i to the end of the list, if the last kept one ends at `lastEnd`. To keep the promise it asks the same question about a shorter list, once or twice. (See [[a1-recursion|Recursion]].)

Here is the full search for a small list, `[[1, 5], [2, 3], [4, 6]]`. "last" is the end of the last kept interval.

```mermaid title="All decisions for [1, 5], [2, 3], [4, 6]"
flowchart TD
    A["[1, 5]? last: none"] -->|keep| B["[2, 3]? last: 5"]
    A -->|remove| C["[2, 3]? last: none"]
    B -->|keep| X1["cut: 2 is before 5"]
    B -->|remove| D["[4, 6]? last: 5"]
    D -->|keep| X2["cut: 4 is before 5"]
    D -->|remove| L1["1 kept"]
    C -->|keep| E["[4, 6]? last: 3"]
    C -->|remove| F["[4, 6]? last: none"]
    E -->|keep| L2["2 kept"]
    E -->|remove| L3["1 kept"]
    F -->|keep| L4["1 kept"]
    F -->|remove| L5["0 kept"]
```

Notice the left side: keeping `[1, 5]` cuts off everything else. The best leaf has 2 kept intervals, so 1 must be removed.

#### Algorithm

1. Sort a copy by start.
2. `keepMost(i, lastEnd)`:
   - if i = n, return 0;
   - result 1: remove i, that is `keepMost(i + 1, lastEnd)`;
   - result 2, only if `start[i] >= lastEnd`: keep i, that is `1 + keepMost(i + 1, end[i])`;
   - return the larger one.
3. Return `n − keepMost(0, smallest int)`.

#### Why it is correct

- **Only valid selections are counted.** An interval is kept only if it starts at or after the last kept end. The kept intervals before the last one ended no later than the last one started. So the new one is compatible with all of them.
- **No valid selection is missed.** Take any valid selection in order of its starts. Each member starts at or after the end of the one before. So the search can follow exactly these decisions.

#### Dry run

`[[1, 5], [2, 3], [4, 6]]`, the list of the diagram. The code tries "remove" first. The rows show the calls in the order in which they return.

| Call: interval, last end | Remove it | Keep it | Returns |
|---|---|---|---|
| [4, 6], none | 0 | 1 + 0 = 1 | 1 |
| [4, 6], 3 | 0 | 1 + 0 = 1 | 1 |
| [2, 3], none | 1 | 1 + 1 = 2 | 2 |
| [4, 6], 5 | 0 | cut, 4 < 5 | 0 |
| [2, 3], 5 | 0 | cut, 2 < 5 | 0 |
| [1, 5], none | 2 | 1 + 0 = 1 | 2 |

3 − 2 = `1`. There were 11 calls, including the 5 at the end of the list. There is nothing to undo between the two choices, because `lastEnd` is a parameter. Each call has its own.

#### Java code

```java title="Approach 1: try both choices for every interval (only for small n)"
import java.util.Arrays;

class Solution {
    public int eraseOverlapIntervals(int[][] intervals) {
        int[][] byStart = intervals.clone();     // the caller's array keeps its order
        Arrays.sort(byStart, (a, b) -> Integer.compare(a[0], b[0]));
        return byStart.length - keepMost(byStart, 0, Integer.MIN_VALUE);
    }

    /** The most intervals I can keep from i..n-1 if the last one kept so far ends at lastEnd. */
    private static int keepMost(int[][] byStart, int i, int lastEnd) {
        if (i == byStart.length) {
            return 0;                            // nothing left to decide
        }
        int best = keepMost(byStart, i + 1, lastEnd);                          // remove i
        if (byStart[i][0] >= lastEnd) {
            best = Math.max(best, 1 + keepMost(byStart, i + 1, byStart[i][1]));   // keep i
        }
        return best;
    }
}
```

#### Time complexity

**O(2ⁿ) in the worst case.** If no intervals overlap, nothing is ever cut, and each call makes two more. I counted 2,047 calls for 10 separate intervals and 2,097,151 for 20. That is 2ⁿ⁺¹ − 1. For n = 40 it would be about 2 · 10^12. The sort does not matter next to this.

#### Space complexity

**O(n) auxiliary space**: the sorted copy, and a call stack with a depth of n + 1. For the largest input that would be 100,001 calls inside each other. When I tried it with Java's default settings, it ended with a `StackOverflowError`. But the running time rules this version out long before that.

#### The bridge to the next approach

> "Look at the tree: the question about `[4, 6]` is asked three times. The answer depends only on the position and on the last kept interval. For larger lists the same pair comes up again and again, on different paths. There are at most n choices for the last kept interval. So let me compute one value for each interval: how many can I keep, if this one is the last? Then I can build the values from left to right."

### Approach 2: Best chain ending at each interval (too slow at n = 10^5)

#### What I say out loud

> "For each interval i I store the most intervals that I can keep if i is the last one. It's 1, or 1 plus the best value of an earlier interval that ends before i starts. I check all earlier ones, so it's n squared. The answer is n minus the largest value."

#### Intuition

A valid selection, written from left to right, is a **chain**: each interval starts at or after the end of the one before. The best chain that ends with i consists of i and the best chain that ends with some earlier j that fits before i.

Storing the answers to smaller questions and building larger ones from them is called [[a11-1d-dp|dynamic programming]]. If you know [[nc-longest-increasing-subsequence|Longest Increasing Subsequence]], this is the same table. Only "is smaller" is replaced by "ends at or before the start".

#### Algorithm

1. Sort a copy by start.
2. For each i: `chain[i] = 1`. For each j < i with `end[j] <= start[i]`: `chain[i] = max(chain[i], chain[j] + 1)`.
3. Return n minus the largest `chain[i]`.

#### Why it is correct

- **`chain[i]` can be reached:** take the best chain that ends with j and append i. Since j ends at or before i starts, i is compatible with j and with everything before j.
- **`chain[i]` is not too small:** in the best chain that ends with i, look at the interval before i. It ends at or before i starts, so it also starts earlier. After sorting it stands before i, and the loop tries it.
- Every selection has a last interval. So the largest value over all i is the size of the best selection.

#### Dry run

`[[5, 9], [1, 8], [7, 10], [2, 4], [4, 6]]`, sorted by start:

| i | Interval | Earlier ones that end at or before its start | chain[i] |
|---|---|---|---|
| 0 | [1, 8] | none | 1 |
| 1 | [2, 4] | none (8 > 2) | 1 |
| 2 | [4, 6] | [2, 4] with 1 | 2 |
| 3 | [5, 9] | [2, 4] with 1 | 2 |
| 4 | [7, 10] | [2, 4] with 1, [4, 6] with 2 | 3 |

The largest value is 3, so 5 − 3 = `2`.

#### Java code

```java title="Approach 2: best chain ending at each interval (O(n²), too slow at n = 10^5)"
import java.util.Arrays;

class Solution {
    public int eraseOverlapIntervals(int[][] intervals) {
        int[][] byStart = intervals.clone();     // the caller's array keeps its order
        Arrays.sort(byStart, (a, b) -> Integer.compare(a[0], b[0]));
        return byStart.length - longestChain(byStart);
    }

    /** The most intervals that can be kept, trying every possible last one. */
    private static int longestChain(int[][] byStart) {
        int[] chain = new int[byStart.length];   // chain[i]: most kept if i is the last one kept
        int best = 0;
        for (int i = 0; i < byStart.length; i++) {
            chain[i] = 1;
            for (int j = 0; j < i; j++) {
                if (byStart[j][1] <= byStart[i][0]) {
                    chain[i] = Math.max(chain[i], chain[j] + 1);
                }
            }
            best = Math.max(best, chain[i]);
        }
        return best;
    }
}
```

#### Time complexity

**O(n²)** in every case: for each i, all i earlier intervals are tested, n(n − 1) / 2 tests together. For n = 10^5 that is 4,999,950,000. At a rough 10⁸ simple steps per second this takes tens of seconds. For n = 5,000 it is only about 1.2 · 10^7.

#### Space complexity

**O(n) auxiliary space**: the sorted copy and the table `chain`. No recursion any more.

#### The bridge to the next approach

> "The inner loop collects all earlier intervals that end in time, and takes the best value among them. If the list were sorted by end, the ones that end in time would be a block at the front. Its border can be found with binary search. And if I store the best value for the first k intervals, instead of 'ending exactly with i', one lookup gives me the best of the whole block."

### Approach 3: Sort by end, DP with binary search

#### What I say out loud

> "I sort by end. `best[k]` is the most I can keep among the first k intervals. For interval k I have two choices. Remove it: then it's `best[k − 1]`. Or keep it: then everything else must end at or before its start. Those are the first few in the list, and I find how many with binary search. It's n log n."

#### Intuition

In the order of the ends, "all intervals that end at or before time t" is always a front part of the list. Its length is found by halving, the [[a3-lower-upper-bounds|upper bound]] search.

```text
sorted by end      [2, 4]   [4, 6]   [1, 8]   [5, 9]   [7, 10]
end <= 7 ?          yes      yes      no       no
                   |--- best[2] ---|
```

For `[7, 10]`, two earlier intervals end at or before 7. So keeping it gives `best[2] + 1`.

#### Algorithm

1. Sort a copy by end. `best[0] = 0`.
2. For k from 1 to n, with `current` the k-th interval:
   - `fits` = the number of earlier intervals that end at or before `current` starts;
   - `best[k] = max(best[k − 1], best[fits] + 1)`.
3. Return `n − best[n]`.

#### Why it is correct

Look at a best selection among the first k intervals. Either it does not contain interval k. Then its size is `best[k − 1]`. Or it contains interval k. All others in it end no later than k does, because of the sorting. They are compatible with k, so they must end at or before k starts. So they are among the first `fits` intervals, and there can be at most `best[fits]` of them. The code takes the larger of the two cases, and both can be reached.

#### Dry run

`[[5, 9], [1, 8], [7, 10], [2, 4], [4, 6]]`, sorted by end:

| k | Interval | fits | Remove: best[k − 1] | Keep: best[fits] + 1 | best[k] |
|---|---|---|---|---|---|
| 1 | [2, 4] | 0 | 0 | 1 | 1 |
| 2 | [4, 6] | 1 | 1 | 2 | 2 |
| 3 | [1, 8] | 0 | 2 | 1 | 2 |
| 4 | [5, 9] | 1 | 2 | 2 | 2 |
| 5 | [7, 10] | 2 | 2 | 3 | 3 |

5 − 3 = `2`.

#### Java code

```java title="Approach 3: sort by end, DP with binary search"
import java.util.Arrays;

class Solution {
    public int eraseOverlapIntervals(int[][] intervals) {
        int[][] byEnd = intervals.clone();       // the caller's array keeps its order
        Arrays.sort(byEnd, (a, b) -> Integer.compare(a[1], b[1]));
        int n = byEnd.length;
        int[] best = new int[n + 1];             // best[k]: most kept among the first k intervals
        for (int k = 1; k <= n; k++) {
            int[] current = byEnd[k - 1];
            int fits = endingBy(byEnd, k - 1, current[0]);
            best[k] = Math.max(best[k - 1], best[fits] + 1);   // remove it, or keep it
        }
        return n - best[n];
    }

    /** How many of the first `count` intervals end at or before `time` (they are sorted by end). */
    private static int endingBy(int[][] byEnd, int count, int time) {
        int low = 0, high = count;               // the answer lies in low..high
        while (low < high) {
            int mid = low + (high - low) / 2;
            if (byEnd[mid][1] <= time) {
                low = mid + 1;
            } else {
                high = mid;
            }
        }
        return low;
    }
}
```

#### Time complexity

**O(n log n) in the worst case**: the sort, and then n binary searches with at most about log₂ n steps each. For n = 10^5 that is 17 steps per search, so about 1.7 · 10^6 steps for all searches together.

#### Space complexity

**O(n) auxiliary space** for the sorted copy and the table `best`.

#### The bridge to the next approach

> "It's fast enough now. But look at the last column: 1, 2, 2, 2, 3. It never goes down, and it grows by at most 1. When does it grow? Exactly when keeping the interval gives more than before, that is, when `best[fits]` is already as large as `best[k − 1]`. So some selection of the current best size must end at or before this interval's start. To test that, I only need the *earliest* end that such a selection can have. One number instead of a table and a search."

### Approach 4: Greedy by earliest end (recommended)

#### What I say out loud

> "Sort by end. Take the first interval: it ends before all others, so it leaves the most room. Then go on, and keep each interval that starts at or after the last kept end. Skip the others. The answer is n minus the number of kept ones. I can prove that the first choice is safe: in any best solution I can replace the first interval by the one that ends earliest."

#### Intuition

You fill a timeline from left to right. Whatever you keep first, everything else must start after it ends. So only the end of the first interval matters. Its start and its length play no role.

```text
time        1   2   3   4   5   6   7   8   9   10
[2, 4]          [=======)                              keep, last end 4
[4, 6]                  [=======)                      keep, last end 6
[1, 8]      [===========================)              skip, 1 < 6
[5, 9]                      [===============)          skip, 5 < 6
[7, 10]                             [===========)      keep, last end 10
```

The bars are sorted by their right ends. Each skipped bar reaches into the last kept one, and it also ends later. So it is worse in both respects.

An algorithm that makes the choice that looks best right now and never takes it back is called **greedy**. Such rules are short and often wrong. Two others sound as good as this one:

| Rule | Input | Right answer | The rule returns | What goes wrong |
|---|---|---|---|---|
| Keep the one that starts first | `[[1, 100], [2, 3], [4, 5]]` | 1 | 2 | it keeps [1, 100], which blocks the other two |
| Keep the shortest | `[[1, 5], [4, 7], [6, 10]]` | 1 | 2 | it keeps [4, 7], which overlaps both others |
| Keep the one that ends first | any | right | right | proof below |

I ran all three rules on these inputs. So a greedy rule needs a proof.

#### Algorithm

1. Sort a copy by end.
2. `kept = 0`, `lastEnd` = the smallest `int`.
3. For each interval: if `start >= lastEnd`, then `kept++` and `lastEnd = end`.
4. Return `n − kept`.

#### Why it is correct

**The first choice is safe.** Let g be the interval that ends first of all. Take any best selection, and let f be its first interval. If f is g, there is nothing to show. If not, replace f by g:

```text
best selection     [==== f ====)  [== second ==)   [== third ==)
earliest end     [=== g ===)
after exchange   [=== g ===)      [== second ==)   [== third ==)
```

g ends no later than f. All the others start at or after the end of f, so they also start at or after the end of g. The new selection has no overlap and the same size. So there is a best selection that contains g. This way of arguing is called an **exchange argument**.

**The next choices are safe for the same reason.** Once g is kept, all intervals that start before g ends are out. What is left is the same problem on fewer intervals. The next one that the loop keeps is the one that ends first among them.

**The loop does exactly this.** It goes through the intervals in order of their ends. So the first one that fits after `lastEnd` is also the one with the earliest end among all that fit. An interval that was skipped can never fit later, because `lastEnd` only grows.

**Comparing with the last kept interval is enough,** since all kept ones before it ended even earlier.

**The 20-second version to say to the interviewer:**

> "Removing the fewest means keeping the most. The interval that ends first is always a safe choice: take any best solution and swap its first interval for this one. It ends no later, so all the others still fit, and the size is the same. Then the same argument works for the intervals that are left. So I sort by end and keep everything that starts at or after the last kept end."

#### Dry run

`[[5, 9], [1, 8], [7, 10], [2, 4], [4, 6]]`, sorted by end:

| Interval | lastEnd before | start >= lastEnd? | Action | kept | lastEnd after |
|---|---|---|---|---|---|
| [2, 4] | none | yes | keep | 1 | 4 |
| [4, 6] | 4 | 4 ≥ 4 yes | keep, they touch | 2 | 6 |
| [1, 8] | 6 | 1 ≥ 6 no | skip | 2 | 6 |
| [5, 9] | 6 | 5 ≥ 6 no | skip | 2 | 6 |
| [7, 10] | 6 | 7 ≥ 6 yes | keep | 3 | 10 |

5 − 3 = `2`. The column "kept" is the same as `best[k]` in Approach 3.

#### Java code

```java title="Approach 4: greedy by earliest end (recommended)"
import java.util.Arrays;

class Solution {
    public int eraseOverlapIntervals(int[][] intervals) {
        int[][] byEnd = intervals.clone();       // the caller's array keeps its order
        Arrays.sort(byEnd, (a, b) -> Integer.compare(a[1], b[1]));
        int kept = 0;
        int lastEnd = Integer.MIN_VALUE;         // nothing kept yet, so everything fits
        for (int[] interval : byEnd) {
            if (interval[0] >= lastEnd) {        // touching the last kept one is allowed
                kept++;
                lastEnd = interval[1];
            }
        }
        return byEnd.length - kept;
    }
}
```

#### Time complexity

**O(n log n) in the worst case**, all of it from the sort. For 10^5 random intervals I counted 1,535,027 comparisons. The loop adds n steps. By the rough guide of 10⁸ simple steps per second, that is a few hundredths of a second.

#### Space complexity

**O(n) auxiliary space** for the copy and the temporary memory of Java's sort for objects. The greedy part itself needs two numbers. If you may reorder the input, you save the copy.

#### The bridge to the next approach

> "That's the answer I'd give. There is one variant that is worth a sentence. Sometimes the intervals come sorted by *start*, for example from a log. Then sorting them again by end is wasted work. Can I decide from left to right in that order? Yes, if I'm allowed to change my mind about the last interval."

### Alternative: sort by start, drop the one that ends later

It has the same cost as Approach 4. It wins when the input is already sorted by start, because then no sort is needed at all.

#### What I say out loud

> "I go through the intervals by start. If the next one overlaps the last one I kept, one of the two has to go. I drop the one that ends later, because it blocks more of what comes. So on an overlap I count one removal, and set the last end to the smaller of the two."

#### Intuition

This is the rule "keep the one that starts first", with a repair. That rule fails because a long early interval blocks everything. Here, a long interval is thrown out as soon as a shorter one shows up inside it.

It does not matter which of the two you remove for the *count*: it is one removal either way. It matters for the *future*: the smaller end leaves more room.

#### Algorithm

1. Sort a copy by start (leave this out if the input is in this order).
2. `removed = 0`, `lastEnd` = the smallest `int`.
3. For each interval: if `start >= lastEnd`, set `lastEnd = end`. Otherwise `removed++` and `lastEnd = min(lastEnd, end)`.
4. Return `removed`.

#### Why it is correct

**Invariant:** after each interval, the number kept so far is the largest possible, and `lastEnd` is the earliest end that a selection of this size can have.

- **It fits (`start >= lastEnd`).** One more can be kept, and more than one more is impossible. Every selection of the new size must contain the new interval. The new one starts last, so it is also the last one in the selection, and `lastEnd` is its end.
- **It does not fit.** Could a selection be larger by using it? The others in it would have to end at or before the new start. That is earlier than `lastEnd`, but `lastEnd` was the earliest possible. So no. The size stays the same, and the new interval may take the place of the last kept one if it ends earlier. The ones kept before that end at or before the old one started, and the new one starts no earlier. So it fits there.

#### Dry run

`[[5, 9], [1, 8], [7, 10], [2, 4], [4, 6]]`, sorted by start:

| Interval | lastEnd before | Overlap? | Action | removed | lastEnd after |
|---|---|---|---|---|---|
| [1, 8] | none | no | keep | 0 | 8 |
| [2, 4] | 8 | 2 < 8 yes | drop [1, 8], which ends later | 1 | 4 |
| [4, 6] | 4 | no, they touch | keep | 1 | 6 |
| [5, 9] | 6 | 5 < 6 yes | drop [5, 9], which ends later | 2 | 6 |
| [7, 10] | 6 | no | keep | 2 | 10 |

Returns `2`. The kept intervals are the same three as before.

#### Java code

```java title="Alternative: sort by start, drop the one that ends later"
import java.util.Arrays;

class Solution {
    public int eraseOverlapIntervals(int[][] intervals) {
        int[][] byStart = intervals.clone();     // the caller's array keeps its order
        Arrays.sort(byStart, (a, b) -> Integer.compare(a[0], b[0]));
        int removed = 0;
        int lastEnd = Integer.MIN_VALUE;         // end of the last interval still kept
        for (int[] interval : byStart) {
            if (interval[0] >= lastEnd) {
                lastEnd = interval[1];           // no overlap: keep it
            } else {
                removed++;                       // one of the two must go: the later end
                lastEnd = Math.min(lastEnd, interval[1]);
            }
        }
        return removed;
    }
}
```

#### Time complexity

**O(n log n)** with the sort, **O(n)** if the input is already sorted by start and you leave the sort out.

#### Space complexity

**O(n) auxiliary space** for the copy and the sort. Without them it is O(1).

## 5. Comparison table

n = number of intervals, at most 10^5. Nothing depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Try both choices for every interval | O(2ⁿ) | O(2ⁿ) | O(n), with a recursion depth of n + 1 |
| 2. Best chain ending at each interval | O(n²) | O(n²) | O(n) |
| 3. Sort by end, DP with binary search | O(n log n) | O(n log n) | O(n) |
| 4. Greedy by earliest end | O(n log n) | O(n log n) | O(n) for the sort; O(1) for the greedy part |
| Alt. Sort by start, drop the later end | O(n log n) | O(n log n); O(n) if already sorted by start | O(n) for the sort; O(1) for the pass |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Try both choices for every interval | Follows the definition; good for testing other ideas | Exponential | As the baseline, or as a brute force for up to about 20 intervals |
| 2. Best chain ending at each interval | A direct step from the search; easy to extend by weights | Quadratic | n up to a few thousand |
| 3. Sort by end, DP with binary search | Fast; still right if each interval has a value | More code; a table that this problem does not need | When the intervals have different values |
| 4. Greedy by earliest end | Shortest code; one number of state | Needs a proof; fails with values | The answer |
| Alt. Sort by start, drop the later end | No sort for input that is sorted by start; works on a stream in this order | The proof is harder to say | Input already sorted by start |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 4, together with the exchange argument. Without the argument, the interviewer cannot know whether you understood the rule or remembered it.

**Is it optimal?** For methods that only compare numbers, n log n is the best possible order. Think of intervals `[x, x + 1]` with whole numbers x. Nothing has to be removed exactly when all x are different, and testing that is known to need on the order of n log n comparisons. Here the numbers lie in a range of only 10^5 values. So an array indexed by the end could replace the sort: for each end, store the latest start, then go through the ends from left to right. That is O(n + T) for a range of size T. It is a nice remark, but it does not change the idea.

**When another one is better in practice:**

- Each interval has a value, and you want the largest total value. Then greedy is wrong, and Approach 3 is the right one, with the value in place of the 1.
- The input is sorted by start already. Then the alternative needs one pass and no sort.

**When to stop:** after Approach 4 with its proof. If you found the greedy rule early, do not present the DP. Say in one sentence that a DP exists and that it would be needed for weights.

## 7. Interview script: code it and test it

### What I say while coding

> "I copy the array and sort the copy by column 1, the end. That's the line that carries the whole idea, so I add a comment."

> "I use `Integer.compare`. With these limits a subtraction would not overflow, but I don't want the code to depend on that."

> "`lastEnd` starts at `Integer.MIN_VALUE`. Not at 0, because starts can be negative."

> "If `interval[0] >= lastEnd`, I keep it: count it and move `lastEnd`. Greater or equal, because touching is allowed."

> "There is no else. A skipped interval changes nothing."

> "I return `length - kept`. The question asks for the removed ones."

### Testing out loud

**Normal case:** `[[5, 9], [1, 8], [7, 10], [2, 4], [4, 6]]`. Sorted by end: 2–4, 4–6, 1–8, 5–9, 7–10. Keep, keep, skip, skip, keep. 5 − 3 = `2`. Correct.

**One interval:** `[[3, 8]]`. It is kept. 1 − 1 = `0`. Correct.

**Negative numbers:** `[[-5, -1]]`. −5 is larger than the smallest `int`, so it is kept. Returns `0`. Correct.

**Touching at a negative number:** `[[-3, -1], [-1, 2]]`. Keep the first, `lastEnd` = −1. −1 ≥ −1, keep the second. Returns `0`. Correct.

**All equal:** `[[1, 2], [1, 2], [1, 2]]`. Keep one, `lastEnd` = 2. 1 ≥ 2 is false twice. 3 − 1 = `2`. Correct.

**One inside another:** `[[1, 10], [3, 4]]`. Sorted by end: 3–4, 1–10. Keep the inner one, skip the outer one. Returns `1`. Correct.

**The largest range:** `[[-50000, 50000], [-50000, -49999], [49999, 50000]]`. The order by end begins with `[-50000, -49999]`. The other two both end at 50000. If the long one comes first, it is skipped (−50000 < −49999), and `[49999, 50000]` is kept. Returns `1`. If the short one came first, it would be kept, and the long one skipped. The result is the same. Correct.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | Touching, negative numbers, only the count |
| Example by hand | 3 min | Five bars, one of them long; turn "remove" into "keep" |
| Correct but slow | 3 min | Keep or remove each one; mention the DP |
| Find the rule | 6 min | Try rules, break them with three intervals, keep the one that survives |
| Prove it | 3 min | Exchange argument with a small drawing |
| Code | 4 min | Sort by end, one loop |
| Trace | 4 min | Normal case, negative, equal intervals |
| Challenges and follow-ups | the rest, about 19 min | Why not by start, weights, arrows |

**Where the time should go:** into rule and proof. The code takes four minutes. An interviewer who asks this problem wants to see how you find out that a rule is wrong.

**If you get stuck:**

1. Turn the question around. "Which ones do I remove?" is hard to think about. "Which one do I keep first?" is easier.
2. Test each idea on `[[1, 100], [2, 3], [4, 5]]` and on `[[1, 5], [4, 7], [6, 10]]`. These two break most wrong rules.
3. Ask what the future needs to know about the past. The answer is one number, the last end. Then ask which value of it is best.
4. If no rule convinces you, write the DP. Approach 3 is a complete solution within the limits, and it needs no greedy proof.

## 9. Interviewer challenges

### About the rule

#### Why do you sort by end and not by start?

**What they are testing:** whether you can defend the key decision, with an example and with a reason.

**How to reason:** look for an interval that starts first and is a bad choice. Then say what an early end gives you that an early start does not.

**What I say:** "The start doesn't tell me how long the interval blocks the line. In `[[1, 100], [2, 3], [4, 5]]`, the one that starts first blocks both others. Keeping it means two removals instead of one. The end is exactly the point from which the line is free again. If I take the earliest end, everything that fits after another first choice also fits after mine."

**Nuance:** sorting by start is possible if you may take a decision back: on an overlap, drop the one that ends later. So the claim is not that sorting by start is always wrong. It is wrong together with "keep whatever comes first".

#### Can you prove that the greedy choice is optimal?

**What they are testing:** whether you know what a proof for a greedy algorithm looks like.

**How to reason:** you do not have to show that every best solution uses the greedy choice. It is enough that one of them does.

**What I say:** "Take any best solution and look at its first interval. Mine ends no later. So I can swap them, and all the others still fit, because they start after the old one ended. The size doesn't change. So there's a best solution that begins with my choice. After that, the rest is the same problem with fewer intervals."

**Nuance:** a second way is to show that greedy "stays ahead": after r choices, the greedy selection ends no later than the first r intervals of any other valid selection. So it can never run out of room earlier. The lesson [[a10-interval-scheduling|Interval Scheduling]] has both proofs.

### About its limits

#### What if two intervals have the same end? Does their order matter?

**What they are testing:** whether your proof covers ties, or whether you hope that it works.

**How to reason:** two intervals with the same end always overlap, since each has a length of at least 1. So at most one of them can be kept. After it, `lastEnd` is the same, whichever it was.

**What I say:** "No. At most one of them can stay, because both cover the last unit before that end. If the first one in the order doesn't fit, the second still gets its chance. If one is kept, `lastEnd` is their common end in either case. So the count and the future are the same."

**Nuance:** this uses `start < end`. If intervals of length zero were allowed, `[2, 2]` and `[1, 2]` would both have the end 2. Processed in the order `[1, 2]`, `[2, 2]`, both are kept. In the other order, `[1, 2]` is skipped. Then the sort needs the start as a second key.

#### Your loop never looks at skipped intervals again. How do you know that they are not needed?

**What they are testing:** whether you see that the state only moves in one direction.

**How to reason:** an interval is skipped because it starts before `lastEnd`. What can `lastEnd` do later?

**What I say:** "`lastEnd` only grows, since the list is sorted by end. An interval that starts too early now will start too early at every later point. And I don't have to regret the interval that blocked it: that one ends no later, so it's at least as good."

**Nuance:** in the version that is sorted by start, this is different. There an interval that was already kept can still be thrown out by a later one with a smaller end.

#### Would this still work if each interval had a value and you wanted to keep the largest total?

**What they are testing:** whether you know the limits of the rule.

**How to reason:** find the step of the proof that breaks. The exchange kept the *size* the same. Does it keep the total value?

**What I say:** "No. The swap keeps the number of intervals, but not their value. With `[1, 3]` worth 1 and `[2, 10]` worth 100, the greedy rule keeps the first one. Then I need the DP: sort by end, and `best[k]` is the maximum of `best[k − 1]` and the value of k plus `best[fits]`. It's still O(n log n)."

**Nuance:** that is Approach 3 with one changed line. It is the reason why it is worth knowing the DP, although this problem does not need it. [[cses-projects|Projects]] is exactly that problem.

## 10. Follow-up questions the interviewer might ask

**"Return the intervals that you keep, not only the number."**
Add each kept interval to a list. The greedy choice is final, so nothing has to be taken out again. O(n log n) time, O(n) space for the output. In the alternative that is sorted by start, you would replace the last element of the list on an overlap when the new one ends earlier.

**"Touching intervals count as overlapping now."**
Change `>=` to `>`. The proof stays the same. The same change turns the problem into another known one: the fewest arrows that hit all balloons `[start, end]`. Each kept balloon needs its own arrow, at its end. O(n log n) time, O(n) space.

**"You have k rooms. How many intervals can you keep now?"**
Sort by end. For each interval, look for a room that is free by its start. If there are several, take the one that became free last, so that the others stay available for intervals with an early start. If there is none, skip the interval. A `TreeMap` of end times finds the room in O(log k). So O(n log n) time in total, O(n + k) space. This is [[cses-movie-festival-ii|Movie Festival II]].

**"How many rooms do you need so that nothing has to be removed?"**
That is [[nc-meeting-rooms-ii|Meeting Rooms II]], the largest number of intervals that are open at the same time. O(n log n) time with a min-heap of end times, O(n) space.

**"Many queries: how many intervals can be kept inside a range [a, b]?"**
Running the greedy again for each query costs O(n). Better: for each time, store the earliest end of an interval that starts at or after it. The greedy is then a sequence of jumps. Store jumps of length 1, 2, 4, … in a table. Each query takes O(log n) after O(T log n) preparation, for T different times. This is [[cses-movie-festival-queries|Movie Festival Queries]].

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Trusting a rule because it passes the examples.** "Keep what starts first" gives 1 for Example 1, which is right. For `[[1, 100], [2, 3], [4, 5]]` it gives 2 instead of 1.
- **Preferring the shortest interval.** It gives the right answer for the main example of this page, and 2 instead of 1 for `[[1, 5], [4, 7], [6, 10]]`. A short interval in the middle can block two neighbours.
- **Counting the pairs that overlap.** `[[1, 10], [2, 3], [4, 5]]` has two overlapping pairs, but one removal repairs both.
- **Merging instead of removing.** [[nc-merge-intervals|Merge Intervals]] joins overlapping intervals. Here each interval stays as it is or goes completely.
- **Presenting greedy without a proof.** Say the exchange argument before you are asked.

### Implementation mistakes

> [!MISTAKE] Starting `lastEnd` at 0
> With `lastEnd = 0`, the input `[[-5, -1]]` returns 1: the only interval starts before 0 and is skipped. `[[-3, -1], [-1, 2]]` returns 2. Start with `Integer.MIN_VALUE`, or keep the first interval without a test.

- **`>` instead of `>=`.** `[[1, 2], [2, 3]]` returns 1. Touching intervals are allowed to stay.
- **Moving `lastEnd` for skipped intervals too.** On `[[5, 9], [1, 8], [7, 10], [2, 4], [4, 6]]` this returns 3 instead of 2. `[7, 10]` is compared with the end of `[5, 9]`, which is not in the selection.
- **Returning `kept`.** The question asks for the number of removed ones.
- **Forgetting the minimum in the version sorted by start.** If the first interval is always kept, the same example returns 4.
- **Sorting by column 0 by mistake.** One wrong index in the comparator turns the right algorithm into the wrong rule, and Example 1 does not notice it.

## 12. Pattern recognition

**The pattern:** interval selection. Sort by end, keep what fits, skip the rest. "Remove the fewest" is "keep the most", counted from the other side.

**Signals in the problem statement:**

- Intervals compete for one line, one room, one person.
- "Maximum number of", "minimum number to remove", "as many as possible".
- Every interval counts the same. (If not, use the DP.)
- You may choose, but not change or join intervals.

**Related problems in this list:**

- [[cses-movie-festival|Movie Festival]] (CSES): the same algorithm, but it prints the number of kept intervals.
- [[cses-movie-festival-ii|Movie Festival II]] (CSES): the same with k people who share the movies.
- [[cses-projects|Projects]] (CSES): each interval has a reward, so greedy fails and the DP is needed.
- [[nc-meeting-rooms|Meeting Rooms]]: only asks whether the answer here would be 0.
- [[nc-merge-intervals|Merge Intervals]]: joins overlapping intervals, with a sort by start.

**Takeaway:** to keep as many intervals as possible, always take the one that ends first. It leaves the most room for the rest.

## 13. 60-second revision card

**Key insight:** removing the fewest means keeping the most. The interval with the earliest end can be swapped into any best solution, so it is a safe first choice. Then repeat on what is left.

**Invariant:** the kept intervals do not overlap, and no selection of the same size from the intervals seen so far ends earlier than `lastEnd`.

**Complexity:** O(n log n) time for the sort, O(n) auxiliary space for the copy. The pass needs O(n) time and two numbers.

**Code skeleton:**

```java title="Non-overlapping Intervals: sort by end, keep what fits" fragment="public int eraseOverlapIntervals(int[][] intervals)"
int[][] s = intervals.clone();
Arrays.sort(s, (a, b) -> Integer.compare(a[1], b[1]));   // by END
int kept = 0, lastEnd = Integer.MIN_VALUE;
for (int[] x : s) {
    if (x[0] >= lastEnd) {                               // ">=": touching is allowed
        kept++;
        lastEnd = x[1];
    }
}
// The question asks for the removed ones, not the kept ones.
return s.length - kept;
```

**Main traps:**

- Sort by end. By start or by length gives wrong answers.
- `>=`, because touching is allowed.
- `lastEnd` must start below every possible start: numbers can be negative.
- Return n minus the kept ones.
- With values on the intervals, greedy is wrong. Use the DP.

**What to say in one breath:** "I want to keep as many as possible. The interval that ends first is always safe, because I can swap it into any best solution without causing an overlap. So I sort by end, keep each interval that starts at or after the last kept end, and return n minus the number kept. n log n for the sort, one pass."
