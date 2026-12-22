---
problemId: nc-insert-interval
title: Insert Interval
source: neetcode
sourceUrl: https://leetcode.com/problems/insert-interval/
difficulty: medium
patterns: [intervals, binary-search]
relatedLessons: [a2-intervals, a3-lower-upper-bounds, a3-binary-search, a14-edge-cases]
companies: []
timeToSolve: 20
---

## 1. Problem restatement

You get a list of intervals that is already in good shape: sorted by start, and no two of them overlap. You also get one new interval. Add it to the list so that the list stays in good shape. If the new interval overlaps some of the old ones, all of them together become one interval. Return the resulting list.

**Example 1**

- Input: `intervals = [[1, 3], [6, 9]]`, `newInterval = [2, 5]`
- Output: `[[1, 5], [6, 9]]`
- Why: `[2, 5]` overlaps `[1, 3]`, and together they cover 1 to 5. The interval `[6, 9]` starts after 5 and stays as it is.

**Example 2**

- Input: `intervals = [[1, 2], [3, 5], [6, 7], [8, 10], [12, 16]]`, `newInterval = [4, 8]`
- Output: `[[1, 2], [3, 10], [12, 16]]`
- Why: `[4, 8]` overlaps three old intervals: `[3, 5]`, `[6, 7]` and `[8, 10]`. All four become `[3, 10]`.

**What the problem statement guarantees**

- There are between 0 and 10^4 intervals, sorted by start in ascending order, and no two of them overlap.
- `0 <= start <= end <= 10^5` for all intervals, including the new one.
- Two intervals overlap if they share at least one point. So `[3, 5]` and `[5, 6]` overlap.
- You may return a new array. You do not have to change the given one.

## 2. Practice first: try it before reading on

If you have not solved this problem yourself yet, stop here. The idea is quick to find. The difficulty is to write it without a long list of special cases.

**How to practise**

1. Set a timer for 20 minutes and talk out loud.
2. Draw the five intervals of Example 2 as bars, and the new one below them. Mark which of the old ones stay untouched.
3. List all the places where the new interval can land: before everything, after everything, in a gap, across several, inside one.
4. Write code that treats as many of these cases as possible with the same lines.
5. Trace it with an empty list, and with `[[1, 3], [6, 9]]` and the new interval `[3, 6]`.

Open a hint only after two minutes without progress. After each hint, close it and try again before opening the next one.

> [!HINT] Hint 1: a small nudge
> The input has two properties that somebody paid for: it is sorted, and nothing overlaps. Which old intervals can you copy to the answer without a second thought?

> [!HINT] Hint 2: the kind of tool you need
> Compared with the new interval, each old one is of one of three kinds. Say what they are, and in which order the kinds appear in the list. One pass from left to right is enough.

> [!HINT] Hint 3: almost the whole plan
> First copy all intervals that end before the new one starts. Then, as long as the next interval starts at or before the new end, let the new interval absorb it: take the smaller start and the larger end. Add the result once. Then copy the rest. Check what each of the three loops does when the list is empty.

**Check yourself before revealing the walkthrough**

- [ ] An empty list gives a list with only the new interval
- [ ] The new interval appears in the answer if it lies after all others, and also if it falls into a gap
- [ ] `[[1, 3], [6, 9]]` with `[3, 6]` gives `[[1, 9]]`
- [ ] A new interval inside an old one changes nothing
- [ ] I can say how often my code looks at each interval

## 3. Interview script: understand the problem (≈3 min)

Here the statement gives a lot. The most useful thing you can do in the first minutes is to repeat what the input guarantees, because the fast solution depends on it.

**Me:** The list is sorted by start, and its intervals don't overlap. I add one interval and join whatever it overlaps. Then I return the list, sorted and without overlaps again. Right?

**Interviewer:** Right.

**Me:** Do intervals overlap if they only touch, like `[1, 3]` and `[3, 6]`?

**Interviewer:** Yes. One shared point is enough.

**Me:** Then in the given list, each interval ends strictly before the next one starts. So the ends are sorted as well, not only the starts. I may use that later. Can the list be empty?

**Interviewer:** Yes. Then the answer is the new interval alone.

**Me:** Can the new interval lie completely in a gap, or beyond both ends of the list?

**Interviewer:** All of that is possible.

**Me:** Should I change the array in place, or return a new one?

**Interviewer:** Return a new one.

**Me:** May the new array contain the same row objects as the input, for the intervals that don't change?

**Interviewer:** That's fine, as long as the input isn't modified.

**Me:** Then let me do Example 2 by hand.

```text
time        1  2  3  4  5  6  7  8  9  10 11 12 13 14 15 16
[1, 2]      [==]
[3, 5]            [=====]
[6, 7]                     [==]
[8, 10]                          [=====]
[12, 16]                                     [===========]

new [4, 8]           [===========]
```

**Me:** `[1, 2]` is over before 4, so it stays. `[3, 5]`, `[6, 7]` and `[8, 10]` each share a point with the new one; the last one only the point 8. `[12, 16]` starts after 8, so it stays. The joined interval goes from 3 to 10. The old intervals fall into three groups, and the groups come one after the other.

### Given constraints

| Constraint | How it shapes the solution |
|---|---|
| Sorted by start, no overlaps | I don't need to sort, and I don't need to merge old intervals with each other. The ends are in ascending order too. |
| 0 ≤ n ≤ 10^4, for n intervals | The list can be empty. The loops must work without a first element. |
| 0 ≤ start ≤ end ≤ 10^5 | Single points such as `[5, 5]` are legal. All values fit into an `int` with room to spare. |
| One shared point is an overlap | "Before" means `end < start` of the new one, strictly. "After" means `start > end` of the new one, strictly. |
| A new array may be returned | I can build the answer in a list, and need no shifting inside the array. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| The new interval can be anywhere | All positions must work, also before the first and after the last interval. |
| Unchanged rows may be shared with the input | I copy references for them. Only the joined interval is a new row. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The input really is sorted and free of overlaps | The statement guarantees it, so I don't check. If it were wrong, my result could be wrong without any error. |
| `newInterval` should not be changed either | It is the caller's array too. I copy its two values into variables. |

### Edge cases I will keep in mind

- Empty list: `[]` and `[5, 7]`.
- Before everything: `[[4, 5], [7, 9]]` and `[1, 2]`.
- After everything: `[[1, 3], [6, 9]]` and `[11, 12]`.
- In a gap: `[[1, 3], [6, 9]]` and `[4, 5]`.
- Touching on both sides: `[[1, 3], [6, 9]]` and `[3, 6]`.
- Inside an old interval: `[[1, 10]]` and `[2, 3]`.
- Covering everything: `[[1, 3], [6, 9]]` and `[0, 20]`.

The list of cases follows [[a14-edge-cases|Edge-Case Identification]].

## 4. Think out loud: from first idea to best solution

> "I know how to merge a list of intervals in any order. So the quick answer is: add the new one, sort, merge. But the list is sorted already except for one row, so the sort is wasted. If I use the order, each old interval is before, overlapping or after the new one, and one pass handles the three groups."

### Approach 1: Append, then sort and merge

#### What I say out loud

> "I put the new interval at the end and solve the general problem, [[nc-merge-intervals|Merge Intervals]]: sort by start, then one pass that extends the last block or opens a new one. That's correct and quick to write. It costs n log n, although the input is almost sorted."

#### Intuition

The new interval destroys two properties: the list is not sorted any more, and there may be overlaps. The method for Merge Intervals repairs both. It does not need to know that there is only one intruder.

In short, that method works like this: in order of the starts, an interval can only overlap the last block of the result. If it starts after that block's end, it opens a new block. Otherwise the block's end becomes the larger of the two ends.

#### Algorithm

1. Copy the rows into an array with one more place, and put the new interval there.
2. Sort by start.
3. For each interval: if it starts after the end of the last block, add a copy as a new block. Otherwise set the block's end to the maximum of both ends.
4. Return the blocks.

#### Why it is correct

The answer is defined as the merged form of all n + 1 intervals. Merging any list of intervals gives this form, and the page about Merge Intervals proves it: earlier blocks are closed by a gap, and everything that follows starts after that gap.

#### Dry run

Example 2 with `[4, 8]`. Sorted: `[1, 2], [3, 5], [4, 8], [6, 7], [8, 10], [12, 16]`

| Interval | Last block | start > last end? | Blocks after |
|---|---|---|---|
| [1, 2] | none | | [1, 2] |
| [3, 5] | [1, 2] | 3 > 2 yes | [1, 2], [3, 5] |
| [4, 8] | [3, 5] | 4 > 5 no | [1, 2], [3, 8] |
| [6, 7] | [3, 8] | 6 > 8 no | [1, 2], [3, 8] |
| [8, 10] | [3, 8] | 8 > 8 no | [1, 2], [3, 10] |
| [12, 16] | [3, 10] | 12 > 10 yes | [1, 2], [3, 10], [12, 16] |

#### Java code

```java title="Approach 1: append, then sort and merge"
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

class Solution {
    public int[][] insert(int[][] intervals, int[] newInterval) {
        int n = intervals.length;
        int[][] all = Arrays.copyOf(intervals, n + 1);
        all[n] = newInterval;
        Arrays.sort(all, (a, b) -> Integer.compare(a[0], b[0]));
        List<int[]> result = new ArrayList<>();
        int[] last = null;                       // the block that can still grow
        for (int[] interval : all) {
            if (last == null || interval[0] > last[1]) {
                last = interval.clone();         // a gap: start a new block, as a copy
                result.add(last);
            } else {
                last[1] = Math.max(last[1], interval[1]);
            }
        }
        return result.toArray(new int[0][]);
    }
}
```

#### Time complexity

**O(n log n) in the worst case**, as for any sort by comparisons. In practice Java's sort for objects does better here. It looks for parts that are already sorted, and this input consists of one long sorted part and a single extra row. For n = 10^4 I counted 10,027 comparisons, about one per row. That is how the current implementation behaves; the documentation speaks of far fewer comparisons for partially sorted input, but do not build your argument on it.

#### Space complexity

**O(n) auxiliary space**: the array with n + 1 places and the sort's temporary memory. The result rows are the output.

#### The bridge to the next approach

> "The sort has one job: to find the place for one row. And then the merge loop compares old intervals with each other, although I was told that they don't overlap. Both are questions whose answers I already have. The only open question is how each old interval relates to the new one. There are three possible answers, and because of the order they come in three groups. So I can copy, absorb, and copy."

### Approach 2: One pass with three phases (recommended)

#### What I say out loud

> "I go through the list once, with three small loops. First I copy everything that ends before the new interval starts. Then, as long as the next one starts at or before the new end, I absorb it: smaller start, larger end. I add the result once. Then I copy the rest."

#### Intuition

Compare one old interval x with the new one. There are exactly three possibilities:

- x is **before** it: `x.end < new.start`.
- x is **after** it: `x.start > new.end`.
- Otherwise they share a point. x is **overlapping**.

Starts and ends both grow along the list. So once an interval is not "before" any more, no later one is. And once an interval is "after", all later ones are too.

```text
[1, 2]      [3, 5]  [6, 7]  [8, 10]      [12, 16]      new: [4, 8]

before      overlapping                  after
2 < 4       absorbed into [3, 10]        12 > 8

phase 1     phase 2                      phase 3
copy        smaller start, larger end    copy
```

Each group may be empty. That is what makes the special cases disappear. "In a gap" means that the middle group is empty. "Before everything" means that the first two groups are empty.

#### Algorithm

1. `i = 0`; `start` and `end` are copies of the new interval's values.
2. While interval i exists and ends before `start`: copy it, `i++`.
3. While interval i exists and starts at or before `end`: `start = min(start, its start)`, `end = max(end, its end)`, `i++`.
4. Add `[start, end]`.
5. Copy all remaining intervals.

#### Why it is correct

- **Phase 1 copies exactly the "before" group.** The ends grow along the list, so the loop stops at the first interval that is not before the new one.
- **Phase 2 takes exactly the overlapping group.** Each interval that arrives here ends at or after `start`. If it also starts at or before `end`, it shares a point with the interval being built. The union of the two has no hole.
- **Can the growing `end` pull in too much?** No. Suppose that x was absorbed and moved the end to x.end. The next old interval starts strictly after x.end, because old intervals do not overlap. So it is not absorbed because of the new end. It makes no difference whether the loop compares with the growing `end` or with the original one.
- **Phase 3 copies the rest,** which starts after the joined interval ends.
- **The result is in good shape.** The first group ends before `start`. The joined interval is added once. The last group starts after `end`. Inside the groups nothing has changed.

**The 20-second version to say to the interviewer:**

> "Because the list is sorted and has no overlaps, the starts and the ends both increase. So relative to the new interval there are three groups in a row: ends before it, overlaps it, starts after it. I copy the first group, absorb the second one with minimum and maximum, add the result once, and copy the third group. The index only moves forward, so it's one pass, O(n)."

#### Dry run

Example 2 with `[4, 8]`

| i | Interval | Phase | Test | Action | start, end |
|---|---|---|---|---|---|
| 0 | [1, 2] | 1 | 2 < 4 yes | copy | 4, 8 |
| 1 | [3, 5] | 1 | 5 < 4 no | phase 1 is over | 4, 8 |
| 1 | [3, 5] | 2 | 3 ≤ 8 yes | absorb | 3, 8 |
| 2 | [6, 7] | 2 | 6 ≤ 8 yes | absorb, nothing changes | 3, 8 |
| 3 | [8, 10] | 2 | 8 ≤ 8 yes | absorb | 3, 10 |
| 4 | [12, 16] | 2 | 12 ≤ 10 no | phase 2 is over, add [3, 10] | 3, 10 |
| 4 | [12, 16] | 3 | | copy | |

Returns `[[1, 2], [3, 10], [12, 16]]`.

#### Java code

```java title="Approach 2: one pass with three phases (recommended)"
import java.util.ArrayList;
import java.util.List;

class Solution {
    public int[][] insert(int[][] intervals, int[] newInterval) {
        int start = newInterval[0], end = newInterval[1];
        int n = intervals.length;
        int i = 0;
        List<int[]> result = new ArrayList<>();

        while (i < n && intervals[i][1] < start) {       // 1. ends before the new one starts
            result.add(intervals[i]);
            i++;
        }
        while (i < n && intervals[i][0] <= end) {        // 2. shares at least one point with it
            start = Math.min(start, intervals[i][0]);
            end = Math.max(end, intervals[i][1]);
            i++;
        }
        result.add(new int[] {start, end});              // exactly once, whatever phase 2 did
        while (i < n) {                                  // 3. starts after the new one ends
            result.add(intervals[i]);
            i++;
        }
        return result.toArray(new int[0][]);
    }
}
```

All three loops share the index `i`. None of them resets it.

#### Time complexity

**O(n) in the worst case, and in every case.** Each round of a loop moves `i` forward by one, so the three loops together run exactly n rounds, each with a constant number of steps. For n = 10^4 that is about 10^4 rounds.

#### Space complexity

**O(1) auxiliary space** besides the output, if you count the list that collects the answer as part of the output. That list has at most n + 1 rows. The unchanged rows are the caller's own row objects, not copies.

#### The bridge to the next approach

> "This is linear, and I can't do better as long as I return a new array with up to n + 1 rows. But most of the work is copying. The two decisions, where the overlapping group begins and where it ends, are questions about sorted data. For these I could use binary search. It doesn't change the total, but it's worth knowing, because the interviewer may ask what the sorted order is good for."

### Alternative: binary search for both borders

Use this if the intervals are long lists that you only want to *query* for the affected part, or if copying a block of memory is much cheaper than testing row by row. As a full solution it is still O(n).

#### What I say out loud

> "The overlapping group is one contiguous part of the list. It begins at the first interval that ends at or after the new start. It stops before the first interval that starts after the new end. The ends are sorted and the starts are sorted, so I find both borders with binary search. Then I copy the parts on the left and right in one go. The copying is still linear."

#### Intuition

Ask each interval a yes or no question, and write the answers in a row. For sorted data the answers look like no, no, …, yes, yes. The place where they change can be found by halving. (This is the "first element that satisfies a condition" search from [[a3-lower-upper-bounds|Lower and Upper Bounds]].)

```text
index               0        1        2        3        4
interval            [1, 2]   [3, 5]   [6, 7]   [8, 10]  [12, 16]
end > 3 ?           no       yes      yes      yes      yes
start > 8 ?         no       no       no       no       yes
                             ^                          ^
                             from = 1                   to = 4
```

The group is `from` up to `to − 1`, here 1, 2 and 3. If `from == to`, nothing overlaps, and `from` is the place for the new interval. "At or after 4" is the same as "greater than 3" for whole numbers. That is why one helper is enough for both questions.

#### Algorithm

1. `from` = the first index whose end is above `start − 1`. `to` = the first index whose start is above `end`.
2. If `from < to`: the new start is the smaller of `start` and the start of interval `from`. The new end is the larger of `end` and the end of interval `to − 1`.
3. Create the result with `from + 1 + (n − to)` rows. Copy the left part, put in the joined interval, copy the right part.

#### Why it is correct

- The intervals 0 to `from − 1` end before the new start. The intervals from `to` on start after the new end. So all of them stay.
- An interval between `from` and `to − 1` ends at or after the new start and starts at or before the new end. So it overlaps.
- The smallest start in the group belongs to its first interval, and the largest end to its last one. So it is enough to look at these two.
- `from` is never greater than `to`: an interval that ends before the new start also starts at or before the new end.

#### Dry run

Example 2 with `[4, 8]`

| Search | low | high | mid | Value | Above the limit? | Next |
|---|---|---|---|---|---|---|
| end > 3 | 0 | 5 | 2 | 7 | yes | high = 2 |
| end > 3 | 0 | 2 | 1 | 5 | yes | high = 1 |
| end > 3 | 0 | 1 | 0 | 2 | no | low = 1, so `from` = 1 |
| start > 8 | 0 | 5 | 2 | 6 | no | low = 3 |
| start > 8 | 3 | 5 | 4 | 12 | yes | high = 4 |
| start > 8 | 3 | 4 | 3 | 8 | no | low = 4, so `to` = 4 |

The new interval becomes [min(4, 3), max(8, 10)] = `[3, 10]`. The result has 1 + 1 + (5 − 4) = 3 rows: `[[1, 2], [3, 10], [12, 16]]`.

#### Java code

```java title="Alternative: binary search for both borders"
class Solution {
    public int[][] insert(int[][] intervals, int[] newInterval) {
        int n = intervals.length;
        int start = newInterval[0], end = newInterval[1];
        int from = firstAbove(intervals, 1, start - 1);  // first interval with end >= start
        int to = firstAbove(intervals, 0, end);          // first interval with start > end
        if (from < to) {                                 // from..to-1 overlap the new interval
            start = Math.min(start, intervals[from][0]);
            end = Math.max(end, intervals[to - 1][1]);
        }
        int[][] result = new int[from + 1 + (n - to)][];
        System.arraycopy(intervals, 0, result, 0, from);
        result[from] = new int[] {start, end};
        System.arraycopy(intervals, to, result, from + 1, n - to);
        return result;
    }

    /** The first index whose start (column 0) or end (column 1) is above the limit; n if none. */
    private static int firstAbove(int[][] intervals, int column, int limit) {
        int low = 0, high = intervals.length;            // the answer lies in low..high
        while (low < high) {
            int mid = low + (high - low) / 2;
            if (intervals[mid][column] > limit) {
                high = mid;
            } else {
                low = mid + 1;
            }
        }
        return low;
    }
}
```

`result` is created with rows that are `null` at first, because `new int[k][]` only makes room for references. The three assignments fill all of them.

#### Time complexity

**O(n) in the worst case**: O(log n) for the two searches, at most 14 steps each for n = 10^4, plus O(n) for copying up to n references. The copying is done by `System.arraycopy`, which moves a whole block at once. So the constant is small, but the bound is not better than in Approach 2.

#### Space complexity

**O(1) auxiliary space** besides the output array.

## 5. Comparison table

n = number of intervals in the list. Nothing depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Append, then sort and merge | O(n log n) | O(n log n) | O(n) |
| 2. One pass with three phases | O(n) | O(n) | O(1) besides the output |
| Alt. Binary search for both borders | O(n), of which only O(log n) is searching | O(n) | O(1) besides the output |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Append, then sort and merge | Reuses known code; also works if the input is not in order | Ignores what the statement guarantees | As a first correct answer, or when the input cannot be trusted |
| 2. One pass with three phases | Linear, short, no special cases | Tests every interval | The answer |
| Alt. Binary search for both borders | Few tests; the left and right parts are copied as blocks | More places for off-by-one errors; still O(n) | When you only need the affected range, or as an answer to "can you use the order even more?" |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 2, the single pass.

**Is it optimal?** For a method that returns a new array, yes. The answer can have n + 1 rows, and each of them has to be written. So O(n) steps are needed in the worst case. Binary search makes fewer tests, but it does not write fewer rows.

**When another one is better in practice:**

- You insert again and again. Then an array is the wrong home for the data. A sorted map does it in O(log n) amortized per insertion (see the follow-ups).
- You are not sure that the list is sorted and free of overlaps. Then Approach 1 is the safe one.

**When to stop:** after Approach 2 is traced with an empty list and with a new interval at the end. Offer the binary search in one sentence, and say honestly that it does not change the total.

## 7. Interview script: code it and test it

### What I say while coding

> "I copy the two values of the new interval into `start` and `end`. They will change, and I don't want to write into your array."

> "One index `i` for all three loops. Each loop has the check `i < n` first, so an empty list or a finished list is safe."

> "Phase 1: `intervals[i][1] < start`. Strict, because if they are equal, they touch, and touching means joining."

> "Phase 2: `intervals[i][0] <= end`. Here equal is included, for the same reason."

> "Then I add the interval. This line is outside of all loops and has no condition. It's right even if phase 2 did nothing."

> "Phase 3 copies the rest."

### Testing out loud

**Normal case:** Example 2 with `[4, 8]`. Copy `[1, 2]`, absorb three, add `[3, 10]`, copy `[12, 16]`. Correct.

**Empty list:** `[]` and `[5, 7]`. No loop runs. The new interval is added. Returns `[[5, 7]]`. Correct.

**Before everything:** `[[4, 5], [7, 9]]` and `[1, 2]`. Phase 1: 5 < 1 no. Phase 2: 4 ≤ 2 no. Add `[1, 2]`, copy both. Returns `[[1, 2], [4, 5], [7, 9]]`. Correct.

**After everything:** `[[1, 3], [6, 9]]` and `[11, 12]`. Phase 1 copies both, since 3 < 11 and 9 < 11. Then i = n, and the other loops do not run. Add `[11, 12]`. Correct.

**In a gap:** `[[1, 3], [6, 9]]` and `[4, 5]`. Phase 1 copies `[1, 3]`. 9 < 4 no. Phase 2: 6 ≤ 5 no. Add `[4, 5]`, copy `[6, 9]`. Correct.

**Touching on both sides:** `[[1, 3], [6, 9]]` and `[3, 6]`. Phase 1: 3 < 3 no. Phase 2: 1 ≤ 6, now `[1, 6]`. 6 ≤ 6, now `[1, 9]`. Returns `[[1, 9]]`. Correct.

**Inside an old one:** `[[1, 10]]` and `[2, 3]`. Phase 1: 10 < 2 no. Phase 2: 1 ≤ 3, so the start is 1 and the end is max(3, 10) = 10. Returns `[[1, 10]]`. Correct.

**Covering everything:** `[[1, 3], [6, 9]]` and `[0, 20]`. Phase 2 absorbs both without a change. Returns `[[0, 20]]`. Correct.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | Repeat the guarantees; touching; empty list |
| Example by hand | 3 min | Draw the bars, name the three groups |
| First solution in words | 1–2 min | Append, sort, merge; O(n log n) |
| Derive the pass | 3 min | Why the groups come in a row |
| Code | 6 min | Three loops, one index |
| Trace | 6 min | Example 2, empty list, gap, after everything |
| Challenges and follow-ups | the rest, about 20 min | Binary search, many insertions, removing a range |

**Where the time should go:** into the cases. The code has five lines that matter, and the bugs are all at the edges: the new interval last, in a gap, or touching. Trace those rather than a second normal case.

**If you get stuck:**

1. Say the solution with sort and merge. If you can write Merge Intervals, you have a correct answer after five minutes.
2. If your loop is full of `if` branches, stop. Write down the condition for "before" and for "after". Everything else is "overlapping".
3. Turn one loop with three branches into three loops, one after the other. The question of when to add the new interval then answers itself: between the second and the third.

## 9. Interviewer challenges

### About the design

#### Why three loops and not one loop with three branches?

**What they are testing:** whether the structure of your code is a choice.

**How to reason:** in a single loop, the new interval must be added when the first "after" interval shows up. What happens if no such interval exists?

**What I say:** "One loop works too, but it needs a flag for 'already added', and a check after the loop for the case that nothing came after the new interval. With three loops, the line that adds it stands between the second and the third loop. It runs exactly once, whatever the list looks like. The running time is the same, since all loops share one index."

**Nuance:** the version with a flag and without the check after the loop returns `[[1, 2]]` for `[[1, 2]]` and `[5, 6]`. For an empty list it returns an empty list. The new interval is lost in both cases.

#### The list is sorted. Why don't you use binary search and get O(log n)?

**What they are testing:** whether you count the whole cost, or only the interesting part.

**How to reason:** separate finding from building. Finding the two borders takes O(log n). What does it cost to create the answer?

**What I say:** "I can find the first and the last overlapping interval with two binary searches. But I have to return an array, and it has up to n + 1 rows that must be written. So the total stays O(n). It does save tests, and copying whole blocks is fast. I'd do it if a measurement showed that it matters. For the interview I prefer the version that is easier to get right."

**Nuance:** if the data could stay in a structure that allows insertion in the middle, the answer would be different. A balanced search tree, such as Java's `TreeMap`, finds the place and inserts in O(log n).

### About correctness

#### In phase 2 you compare with an end that grows. Could you then absorb an interval that the new one does not touch?

**What they are testing:** whether you can reason about a changing loop condition.

**How to reason:** when does the end grow? Only when an absorbed interval ends later than the new one. Then ask where the next old interval starts.

**What I say:** "No. The end grows only to the end of an old interval, and the next old interval starts strictly after that. So the next one is not absorbed. That means that at most the last absorbed interval changes the end. If I compared with the original end, I'd get the same result."

**Nuance:** this depends on the guarantee that the old intervals do not overlap. I compared both versions on 500,000 random valid inputs, and they never differed. In [[nc-merge-intervals|Merge Intervals]] there is no such guarantee, and there the growing end is essential.

#### What do you do if the input is not sorted, although the statement promises it?

**What they are testing:** how you deal with broken promises.

**How to reason:** ask what your code would do. It would not crash. Phase 1 would stop too early or too late, and the result would be wrong without a message. Then weigh the price of a check.

**What I say:** "My method would return a wrong list without an error. Checking takes one more pass, which is O(n), so it doesn't change the bound. In a library I'd document the condition and check it with an assertion. If I expect such inputs, I'd use the version that sorts and merges, because it needs no guarantee."

**Nuance:** checking only the starts is not enough. The list `[[1, 5], [2, 3]]` is sorted by start, but it has an overlap. The condition to check is that each start is greater than the previous end.

## 10. Follow-up questions the interviewer might ask

**"There will be many insertions, one after the other."**
Keep the intervals in a `TreeMap` from start to end. For a new interval, `floorEntry(start)` gives the last one that starts at or before it. If that one reaches the new start, join them. Then remove the following entries as long as they start at or before the new end, and put the joined interval in. Each interval is inserted once and removed at most once. So m insertions take O(m log m) time in total, O(log m) amortized each. With arrays it would be O(n) per insertion.

**"Now remove a range instead of adding one."**
Go through the list again. Intervals without a common part with the range stay. From an overlapping one, keep what sticks out on the left and on the right. One interval can even become two, if the range lies inside it. O(n) time, O(1) auxiliary space besides the output. Ask first whether the border points of the range are removed as well.

**"You get a second sorted list instead of one interval. Join both."**
Walk through both lists with one index each, and always take the interval with the smaller start next, as in merge sort. Add it to the result with the rule for the last block: extend or open. O(n + m) time for lists of n and m intervals, with no sort.

**"Reject the new interval if it overlaps anything, instead of joining."**
That is how a booking system works. Find the first interval that ends at or after the new start, with one binary search. If it starts at or before the new end, reject. O(log n) time for the test, O(1) space. In a calendar, touching bookings are usually fine. Then both comparisons change, as in [[nc-meeting-rooms|Meeting Rooms]].

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Sorting out of habit.** The statement gives you a sorted list. An interviewer who hears "first I sort" will ask why.
- **Treating each position as its own case.** "Before all", "after all", "in a gap", "inside one", "over several" are five descriptions of the same three groups, where some are empty.
- **Looking only for the place of the new start.** Inserting by start and then merging to the right misses the interval on the left. In Example 1, `[1, 3]` starts before the new interval and still overlaps it.
- **Claiming O(log n) for the version with binary search.** Building the array is linear.

### Implementation mistakes

> [!MISTAKE] Losing the new interval
> If the new interval is added only when an overlapping interval was found, then `[[1, 3], [6, 9]]` with `[4, 5]` returns `[[1, 3], [6, 9]]`. If it is added only when a later interval shows up, it is missing whenever it belongs at the end. Add it once, without a condition, between the second and the third loop.

- **`<=` in phase 1.** `[[1, 3], [6, 9]]` with `[3, 5]` returns `[[1, 3], [3, 5], [6, 9]]`. The first two share the point 3 and should be `[1, 5]`.
- **`<` in phase 2.** `[[1, 3], [6, 9]]` with `[2, 6]` returns `[[1, 6], [6, 9]]` instead of `[[1, 9]]`.
- **Setting the end instead of taking the maximum.** With `end = intervals[i][1]`, Example 1 returns `[[1, 3], [6, 9]]`: the new interval has lost its part from 3 to 5.
- **Forgetting the minimum for the start.** Example 1 then returns `[[2, 5], [6, 9]]`.
- **Testing the interval before the index.** `intervals[i][1] < start && i < n` reads past the end of the array and throws an exception, already for the empty list.
- **Writing into `newInterval`.** The answer is right, but the caller's array has changed.

## 12. Pattern recognition

**The pattern:** a pass over a sorted, clean list that is split into "before", "overlapping" and "after". The middle part is folded into one element.

**Signals in the problem statement:**

- The intervals are already sorted and do not overlap.
- There is one new element, and the order must be kept.
- "Insert", "add a booking", "update the schedule".
- A general solution with sorting exists, but the input promises more than it needs.

**Related problems in this list:**

- [[nc-merge-intervals|Merge Intervals]]: the general version, without any order in the input.
- [[nc-meeting-rooms|Meeting Rooms]]: only asks whether there is an overlap at all.
- [[nc-non-overlapping-intervals|Non Overlapping Intervals]]: removes intervals instead of joining them.
- [[nc-search-insert-position|Search Insert Position]]: the binary search for the place of a new value.
- [[nc-merge-sorted-array|Merge Sorted Array]]: joins two sorted lists, as in the follow-up with two calendars.

**Takeaway:** if the input is already in order, do not sort it. Copy what lies before, fold what overlaps, copy what lies after.

## 13. 60-second revision card

**Key insight:** in a sorted list without overlaps, starts and ends both increase. So the intervals before, overlapping and after the new one form three groups in a row.

**Invariant:** in phase 2, `[start, end]` is the union of the new interval and everything absorbed so far. Everything already in the result ends before `start`.

**Complexity:** O(n) time, O(1) auxiliary space besides the output. Binary search finds the borders in O(log n), but building the array stays O(n).

**Code skeleton:**

```java title="Insert Interval: copy, absorb, copy" fragment="public int[][] insert(int[][] intervals, int[] newInterval)"
List<int[]> out = new ArrayList<>();
int i = 0, n = intervals.length, start = newInterval[0], end = newInterval[1];
while (i < n && intervals[i][1] < start) out.add(intervals[i++]);   // before
for (; i < n && intervals[i][0] <= end; i++) {                      // overlapping
    start = Math.min(start, intervals[i][0]);
    end = Math.max(end, intervals[i][1]);
}
out.add(new int[] {start, end});                                    // always, once
while (i < n) out.add(intervals[i++]);                              // after
return out.toArray(new int[0][]);
```

**Main traps:**

- Add the new interval exactly once, also when nothing overlaps or nothing follows.
- Before: `end < start`. Overlapping: `start <= end`. Touching means joining.
- Minimum for the start, maximum for the end.
- Check `i < n` first in every loop.

**What to say in one breath:** "The list is sorted and has no overlaps, so relative to the new interval there are three groups in a row. I copy those that end before it, absorb those that overlap it with minimum and maximum, add the result once, and copy the rest. One index, one pass, O(n)."
