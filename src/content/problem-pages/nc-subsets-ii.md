---
problemId: nc-subsets-ii
title: Subsets II
source: neetcode
sourceUrl: https://leetcode.com/problems/subsets-ii/
difficulty: medium
patterns: [backtracking, recursion, sorting]
relatedLessons: [a9-subsets, a9-combinations, a1-recursion, a2-sorting-based]
companies: []
timeToSolve: 30
---

## 1. Problem restatement

You get an array `nums` of integers. Some values may occur more than once. Return every different group of values that can be picked from it. Each copy of a value can be used once: if the array holds two 2s, a group may contain no 2, one 2 or two 2s.

Two groups are the same if they contain the same values equally often. It does not matter which copy you picked, or in which order you write the group. Each group must appear once in the answer. The groups may come in any order.

**Example 1**

- Input: `nums = [1, 2, 2]`
- Output: `[[], [1], [1, 2], [1, 2, 2], [2], [2, 2]]`
- Why: the 1 is in or out, and there are zero, one or two 2s. That makes 2 · 3 = 6 groups. `[1, 2]` with the first 2 and `[1, 2]` with the second 2 are the same group.

**Example 2**

- Input: `nums = [0]`
- Output: `[[], [0]]`
- Why: the 0 is out or in.

**What the problem statement guarantees**

- `nums` has between 1 and 10 elements.
- Each value is between −10 and 10.
- Values may repeat.

## 2. Practice first: try it before reading on

If you have not solved this problem yet, stop here and try it. It helps to have solved the version without repeated values before. Everything below this section stays hidden until you ask for it.

**How to practise**

1. Set a timer for 30 minutes and talk out loud.
2. Write down all groups for `[1, 2, 2]` as if the two 2s were different. Then cross out the repeats.
3. Look at the ones you crossed out. Find a rule that would have stopped you from writing them.
4. Test your program with `[2, 1, 2]`, where the equal values do not stand next to each other.

> [!HINT] Hint 1: a small nudge
> Call the two 2s A and B. Which of the groups with exactly one 2 do you want to keep: the ones with A, or the ones with B? Decide it once, and no group is written twice.

> [!HINT] Hint 2: the kind of tool you need
> Sort the array first, so that equal values stand next to each other. Then use the method for all subsets: save the current list, and loop over the elements that can come next. The repeats arise when one loop tries the same value twice.

> [!HINT] Hint 3: almost the whole plan
> In the loop over `i` from `start` on, skip `i` if it is not the first round of this loop and the value equals the one before it. The first round must never be skipped, because that is how a second copy gets behind the first one.

**Check yourself before revealing the walkthrough**

- [ ] My answer for `[1, 2, 2]` has six groups
- [ ] `[2, 1, 2]` gives the same six groups
- [ ] `[2, 2, 2]` gives four groups, and one of them has all three 2s
- [ ] I can say why my rule never throws away a group that I need

## 3. Interview script: understand the problem (≈3 min)

**Me:** I return all subsets again, but now values can repeat. If there are two 2s, is `[2, 2]` a valid subset?

**Interviewer:** Yes. Each copy can be used once.

**Me:** And `[2]` with the first copy and `[2]` with the second one count as the same?

**Interviewer:** As the same. Only the values matter.

**Me:** Is the array sorted?

**Interviewer:** Don't rely on it.

**Me:** May the values inside a subset come in a different order than in the array? If I sort first, `[2, 1, 2]` would give me `[1, 2]` where the array has the 2 in front.

**Interviewer:** That's fine. Any order.

**Me:** Then sorting is allowed, and I expect that it will help. Let me do `[1, 2, 2]` by hand and write a small letter at the 2s. I get `[]`, `[1]`, `[2a]`, `[1, 2a]`, `[2b]`, `[1, 2b]`, `[2a, 2b]`, `[1, 2a, 2b]`. Eight choices of positions. Two pairs look the same: `[2a]` and `[2b]`, and `[1, 2a]` and `[1, 2b]`. So six are left.

**Interviewer:** Can you predict the six without the list?

**Me:** The 1 has two options: zero or one copy. The 2 has three: zero, one or two copies. 2 · 3 = 6. In general I multiply (copies + 1) over the different values. With ten equal values there are only 11 subsets, although there are 1024 choices of positions. So making everything and then removing repeats can be a lot of wasted work.

### Given constraints

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ n ≤ 10 | At most 1024 subsets, reached when all values differ. Exponential methods are expected. |
| −10 ≤ `nums[i]` ≤ 10 | Values are only copied and compared. |
| Values may repeat | Different choices of positions can give the same subset. That is the whole difficulty. |
| No subset may appear twice | I either remove repeats or, better, never make them. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Each copy can be used once, so `[2, 2]` is valid | I may not reduce the array to its different values. |
| The array may be unsorted | A rule that compares neighbours needs a sort first. |
| Any order inside a subset | Sorting does no harm. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The caller's array should not be reordered | I sort a copy. If changing the input is fine, the copy can go. |
| The returned lists must be independent | I store copies, not the list I'm working on. |

### Edge cases I will keep in mind

- One element, `[0]`.
- All values equal, `[2, 2, 2]`: four subsets.
- Equal values that are not neighbours, `[2, 1, 2]`.
- No repeats, `[1, 2, 3]`: the rule must not remove anything.
- Negative values and zero, `[-1, 0, -1]`.
- The largest input: n = 10, all equal and all different.

## 4. Think out loud: from first idea to best solution

> "The safe way: make all 2^n choices of positions, and let a set remove the repeats. Then I ask where the repeats come from. If I grow the list value by value, the second copy of a value repeats the work of the first one, except on the newest lists. If I ask 'how many copies?', repeats can't arise at all. And with the usual backtracking loop, one line is enough: don't try the same value twice in the same loop."

### Approach 1: Make all subsets, let a set remove the repeats

#### What I say out loud

> "I treat all positions as different and make every one of the 2^n choices. Equal subsets should become equal lists, so I sort the array first. Then I put each list into a hash set, and the repeats disappear. With n ≤ 10 that's 1024 lists at most. It's correct, but it makes lists only to throw them away."

#### Intuition

A number with n binary digits describes one choice of positions: digit i says whether position i is in. (See [[a13-bitmasking|Bitmasking]] and [[nc-subsets|Subsets]].) Counting from 0 to 2^n − 1 goes through all choices.

Why sort? Two Java lists are equal only if they hold the same values in the same order. From the unsorted `[2, 1, 2]` you would get `[2, 1]` with the first 2 and `[1, 2]` with the second one. The set would keep both.

#### Algorithm

1. Sort a copy of `nums`.
2. For each `mask` from 0 to 2^n − 1: collect the values at the positions whose bit is 1.
3. Add the list to a set. The set ignores a list that it already holds.
4. Return the contents of the set.

#### Why it is correct

- **None is missing:** every subset comes from some choice of positions, and all choices are tried.
- **None twice:** the values of each list are in sorted order. So the same values equally often give the same list, and the set keeps it once.

#### Dry run

`nums = [2, 1, 2]`, sorted: `[1, 2, 2]`.

| `mask` | Bits 2, 1, 0 | List | Set |
|---|---|---|---|
| 0 | 000 | `[]` | new |
| 1 | 001 | `[1]` | new |
| 2 | 010 | `[2]` | new |
| 3 | 011 | `[1, 2]` | new |
| 4 | 100 | `[2]` | repeat of mask 2 |
| 5 | 101 | `[1, 2]` | repeat of mask 3 |
| 6 | 110 | `[2, 2]` | new |
| 7 | 111 | `[1, 2, 2]` | new |

Six lists are left. Look at the two repeats: both take the second 2 without the first 2.

#### Java code

```java title="Approach 1: make all subsets, let a set remove the repeats"
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

class Solution {
    public List<List<Integer>> subsetsWithDup(int[] nums) {
        int[] sorted = nums.clone();
        Arrays.sort(sorted);                     // equal subsets become equal lists
        int n = sorted.length;
        Set<List<Integer>> distinct = new LinkedHashSet<>();
        for (int mask = 0; mask < (1 << n); mask++) {
            List<Integer> subset = new ArrayList<>();
            for (int i = 0; i < n; i++) {
                if ((mask >> i & 1) == 1) {      // bit i is 1: position i is in
                    subset.add(sorted[i]);
                }
            }
            distinct.add(subset);                // ignored if an equal list is there
        }
        return new ArrayList<>(distinct);
    }
}
```

#### Time complexity

**O(n · 2^n) expected**, where n is the length of `nums`. There are 2^n masks, n checks for each, and one hash set operation per list, which costs O(n) if hash codes spread well. The sort costs O(n log n) and does not matter next to that. For n = 10 that is 10,240 checks.

In the worst case for hashing, all lists share a bucket. With D different subsets in the set, one lookup could then compare with all D lists: O(n · 2^n · D) in total.

The work does not depend on how many repeats there are. For ten equal values, the program makes 1024 lists and keeps 11.

#### Space complexity

**O(n) auxiliary space**: the sorted copy and one list at a time. The set holds the answer.

#### The bridge to the next approach

> "In the table, both repeats use the second 2 but not the first one. So where does the second 2 do useful work? Only on lists that already contain the first 2. I can control that if I grow the answer value by value: when a value comes for the second time, I add it only to the lists that got the first copy. All other lists had their chance already."

### Approach 2: Grow the list, and let a repeat extend only the last batch

#### What I say out loud

> "I start with the empty subset. For a new value, I copy all lists and add the value to each copy. For a value that equals the one before it, I copy only the lists that were added in the previous round. I need to remember one number: where the last batch began."

#### Intuition

Sorted: `[1, 2, 2]`. Watch the last round.

```text
start           [ ]

1 is new        [ ] | [1]                        extends all lists

2 is new        [ ]  [1] | [2]  [1,2]            extends all lists

2 is a repeat   [ ]  [1]  [2]  [1,2] | [2,2]  [1,2,2]
                          ^^^^^^^^^^
                          extends only these two: the last batch
```

The bar `|` marks where a batch begins. If the last 2 also extended `[ ]` and `[1]`, it would make `[2]` and `[1,2]` again. The first 2 has already done that.

#### Algorithm

1. Sort a copy of `nums`. `result` holds one empty list. `lastBatch = 0`.
2. For each position i, let `size` be the current number of lists.
3. If the value equals the one before it, begin at `lastBatch`, otherwise at 0.
4. For each list from there up to `size − 1`: add a copy with the value.
5. Set `lastBatch = size`: that is where the new lists begin.

#### Why it is correct

**Invariant:** after round i, `result` holds every different subset of the first i + 1 values once. The last batch holds exactly those that contain all copies of the current value seen so far.

- **A new value:** no old list contains it. So extending all of them gives the new subsets, each once.
- **The k-th copy of a value:** what is new now? Only the subsets with k copies of it. Removing one copy gives a subset with k − 1 copies, and those are exactly the last batch. So extending that batch gives every new subset once.

#### Dry run

`nums = [2, 1, 2]`, sorted: `[1, 2, 2]`.

| i | Value | Repeat? | Begin at | `size` | Added | `lastBatch` after |
|---|---|---|---|---|---|---|
| 0 | 1 | no | 0 | 1 | `[1]` | 1 |
| 1 | 2 | no | 0 | 2 | `[2]`, `[1, 2]` | 2 |
| 2 | 2 | yes | 2 | 4 | `[2, 2]`, `[1, 2, 2]` | 4 |

Result: `[[], [1], [2], [1, 2], [2, 2], [1, 2, 2]]`.

#### Java code

```java title="Approach 2: a repeat extends only the last batch"
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

class Solution {
    public List<List<Integer>> subsetsWithDup(int[] nums) {
        int[] sorted = nums.clone();
        Arrays.sort(sorted);                     // equal values stand next to each other
        List<List<Integer>> result = new ArrayList<>();
        result.add(new ArrayList<>());
        int lastBatch = 0;                       // where the lists of the previous round begin
        for (int i = 0; i < sorted.length; i++) {
            int size = result.size();
            boolean repeat = i > 0 && sorted[i] == sorted[i - 1];
            int from = repeat ? lastBatch : 0;   // a repeat extends only the previous batch
            for (int j = from; j < size; j++) {
                List<Integer> bigger = new ArrayList<>(result.get(j));
                bigger.add(sorted[i]);
                result.add(bigger);
            }
            lastBatch = size;
        }
        return result;
    }
}
```

#### Time complexity

**O(n log n + n · D)**, where D is the number of different subsets. D is the product of (copies + 1) over the different values. Every copy that is made belongs to the answer, and costs at most n.

- All values different: D = 2^n, so O(n · 2^n). That is the worst case.
- All values equal: D = n + 1. For n = 10 the program makes 10 copies, not 1024.

The output has D lists, so apart from the sort there is no wasted work.

#### Space complexity

**O(n) auxiliary space** for the sorted copy. All lists belong to the answer.

#### The bridge to the next approach

> "This is as fast as the output allows. But the rule is easy to get wrong. I have to remember where a batch began, and set that number at the right moment. Is there a way to look at the problem where repeats can't even happen? I predicted the six subsets by asking 'how many 2s: zero, one or two?'. That question has a different answer for each subset. So I decide per value, not per position."

### Approach 3: Choose how many copies of each value

#### What I say out loud

> "I group equal values. For each group with c copies, I decide how many of them go in: 0, 1, up to c. That's a tree with one level per different value. Two different paths differ in some count, so the subsets differ. I don't need a rule against repeats."

#### Intuition

For `[1, 2, 2]` there are two groups: one 1, and two 2s.

```text
how many 1s?      how many 2s?      subset

0  []             0                 []
                  1                 [2]
                  2                 [2, 2]

1  [1]            0                 [1]
                  1                 [1, 2]
                  2                 [1, 2, 2]
```

Every row has a different pair of numbers. The table has 2 · 3 = 6 rows, which is the product from the interview.

The method that builds such a list step by step, and undoes each step after exploring it, is **backtracking**. (See [[a9-subsets|Subsets]].)

#### Algorithm

1. Sort a copy of `nums`, so that each group stands together.
2. `chooseCount(i)`: if i is n, save a copy of `current`.
3. Otherwise find the end of the group that begins at i.
4. Call `chooseCount(end)` with no copy of the value. Then add one copy at a time, and call `chooseCount(end)` after each.
5. Remove all copies that were added.

#### Why it is correct

- **None is missing:** a subset is fixed by the number of copies of each value. All combinations of these numbers are tried.
- **None twice:** two different paths choose a different number for at least one value. So their subsets differ.
- **The undo:** step 5 shortens `current` to its old length. So the caller finds it as it was.

#### Dry run

`nums = [2, 1, 2]`, sorted: `[1, 2, 2]`. One row per call.

| Call | `i` | `current` | What it does |
|---|---|---|---|
| 1 | 0 | `[]` | group of one 1 |
| 2 | 1 | `[]` | group of two 2s |
| 3 | 3 | `[]` | save |
| 4 | 3 | `[2]` | save |
| 5 | 3 | `[2, 2]` | save. Back in call 2: undo both 2s, `[]` |
| 6 | 1 | `[1]` | group of two 2s |
| 7 | 3 | `[1]` | save |
| 8 | 3 | `[1, 2]` | save |
| 9 | 3 | `[1, 2, 2]` | save. Back in call 6: undo both 2s, `[1]`. Back in call 1: undo the 1, `[]` |

#### Java code

```java title="Approach 3: choose how many copies of each value"
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

class Solution {
    public List<List<Integer>> subsetsWithDup(int[] nums) {
        int[] sorted = nums.clone();
        Arrays.sort(sorted);
        List<List<Integer>> result = new ArrayList<>();
        chooseCount(sorted, 0, new ArrayList<>(), result);
        return result;
    }

    /** Values before position i are decided. Position i starts a group of equal values. */
    private static void chooseCount(int[] sorted, int i, List<Integer> current, List<List<Integer>> result) {
        if (i == sorted.length) {
            result.add(new ArrayList<>(current));
            return;
        }
        int end = i;                             // the group is sorted[i..end-1]
        while (end < sorted.length && sorted[end] == sorted[i]) {
            end++;
        }
        int before = current.size();
        chooseCount(sorted, end, current, result);      // take no copy
        for (int copies = 1; copies <= end - i; copies++) {
            current.add(sorted[i]);              // take one more copy
            chooseCount(sorted, end, current, result);
        }
        while (current.size() > before) {        // undo all copies
            current.remove(current.size() - 1);
        }
    }
}
```

#### Time complexity

**O(n log n + n · D)**, with D different subsets. Each level multiplies the number of paths by at least 2. So all calls above the last level together are fewer than D. Every call does at most n steps to find its group and to undo, and each of the D ends copies up to n values.

Counted: 9 calls for the example. For ten equal values it is 12 calls, for five pairs 364 calls for 243 subsets, and for ten different values 2047 calls for 1024 subsets.

#### Space complexity

**O(n) auxiliary space**: the sorted copy, `current`, and one waiting call per different value, plus the last one.

#### The bridge to the next approach

> "No repeats, and an easy argument. But the code has a loop to find the group, a loop to add, and a loop to undo. And with ten different values, half of the calls save nothing. In the version without repeats, I had a loop with a start position where every call saved a subset. Can I keep that loop and add one check? In that loop, the choice is 'which value comes next?'. If the same loop offers the 2 a second time, everything that can follow has been explored after the first 2. So I skip it."

### Approach 4: Choose the next value, skip equal ones in the same loop (recommended)

#### What I say out loud

> "I sort. Then it's the usual subset backtracking: save `current`, loop over the positions from `start`, add, recurse, remove. One new line: if this is not the first round of the loop, and the value equals the previous one, I skip it. Equal values may follow each other going down the tree, but not side by side in one loop."

#### Intuition

First, the plain loop without the new line. For `[1, 2a, 2b]` the first call can choose 1, 2a or 2b. After 2b nothing is left to add. After 2a you can still add 2b. So whatever is possible after 2b is also possible after 2a. The branch 2b brings nothing new.

```mermaid title="The calls for [1, 2, 2]. The dotted branches are skipped"
flowchart TD
    R["[ ] start 0"] --> A["[1] start 1"]
    R --> B["[2] start 2"]
    R -.-> X["second 2: skip"]
    A --> C["[1, 2] start 2"]
    A -.-> Y["second 2: skip"]
    C --> D["[1, 2, 2] start 3"]
    B --> E["[2, 2] start 3"]
```

Compare the two places where a second 2 appears. Under `[2]` it goes one level deeper: that makes `[2, 2]`, a new subset. Next to `[2]`, under the same parent, it would make `[2]` again.

So the check must tell these two cases apart. In the loop of one call, `i == start` is the first choice of this call. It is never a repeat, even if `sorted[i]` equals the value that was chosen one level above. Only for `i > start` has this loop already tried `sorted[i − 1]`.

#### Algorithm

1. Sort a copy of `nums`.
2. `extend(start, current)`: save a copy of `current`.
3. For each `i` from `start` to n − 1:
   - if `i > start` and `sorted[i] == sorted[i − 1]`, go on with the next `i`;
   - add `sorted[i]`, call `extend(i + 1)`, and remove `sorted[i]`.

#### Why it is correct

**Only valid subsets:** each position is used at most once, since the next start is behind it.

**None twice:** `current` is always in sorted order, so a subset can be written in one way only. Assume two different paths lead to the same list. Look at the first call where they part. There, one loop has chosen two different positions for the same value. But a loop tries each value only once: equal values are neighbours, and all but the first are skipped. So this cannot happen.

**None is missing:** take any subset. For each value, use its first copies in the array: one 2 means the first 2, two 2s mean the first and the second. Is one of these positions ever skipped?

- The first copy of a value differs from the value before it, so the check does not apply to it.
- The second copy, when it is chosen right after the first, is at `i == start`. So the check does not apply either. The same holds for the third, and so on.

**The 20-second version to say to the interviewer:**

> "After sorting, equal values are neighbours. Each loop chooses the next value of the subset. If a loop tried the same value twice, both branches would give the same subsets, so I skip the second one. The condition is `i > start`, because the first round of a loop isn't a repeat: it's how a second copy gets behind the first. So every subset is built once, always from the first copies of each value."

#### Dry run

`nums = [2, 1, 2]`, sorted: `[1, 2, 2]`. One row per step.

| Step | `start` | `i` | `current` | What happens |
|---|---|---|---|---|
| 1 | 0 | | `[]` | save |
| 2 | 0 | 0 | `[1]` | add 1, call with start 1: save |
| 3 | 1 | 1 | `[1, 2]` | first round of this loop: add 2, call with start 2: save |
| 4 | 2 | 2 | `[1, 2, 2]` | first round of this loop: add 2, call with start 3: save |
| 5 | 2 | 2 | `[1, 2]` | undo, the loop ends |
| 6 | 1 | 1 | `[1]` | undo |
| 7 | 1 | 2 | `[1]` | 2 > 1, and the value equals the one before: skip |
| 8 | 0 | 0 | `[]` | undo |
| 9 | 0 | 1 | `[2]` | 2 differs from 1: add 2, call with start 2: save |
| 10 | 2 | 2 | `[2, 2]` | first round of this loop: add 2, call with start 3: save |
| 11 | 2 | 2 | `[2]` | undo, the loop ends |
| 12 | 0 | 1 | `[]` | undo |
| 13 | 0 | 2 | `[]` | 2 > 0, and the value equals the one before: skip |

Compare steps 4 and 7. Both look at position 2, where the value equals its neighbour. In step 4 it is the first round of the loop, so it is allowed.

Result: `[[], [1], [1, 2], [1, 2, 2], [2], [2, 2]]`.

#### Java code

```java title="Approach 4: skip equal values in the same loop (recommended)"
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

class Solution {
    public List<List<Integer>> subsetsWithDup(int[] nums) {
        int[] sorted = nums.clone();
        Arrays.sort(sorted);                     // equal values stand next to each other
        List<List<Integer>> result = new ArrayList<>();
        extend(sorted, 0, new ArrayList<>(), result);
        return result;
    }

    /** Records current, then every different way to extend it with values from sorted[start..]. */
    private static void extend(int[] sorted, int start, List<Integer> current, List<List<Integer>> result) {
        result.add(new ArrayList<>(current));    // a copy: current keeps changing
        for (int i = start; i < sorted.length; i++) {
            if (i > start && sorted[i] == sorted[i - 1]) {
                continue;                        // this loop has already tried this value
            }
            current.add(sorted[i]);
            extend(sorted, i + 1, current, result);
            current.remove(current.size() - 1);  // undo the choice
        }
    }
}
```

#### Time complexity

**O(n log n + n · D)**, with D different subsets. There is exactly one call per subset. Each call copies at most n values, and its loop has at most n rounds, skipped ones included.

The worst case is D = 2^n, when all values differ: O(n · 2^n), 1024 calls for n = 10. For ten equal values there are 11 calls and 45 skipped rounds.

The answer has D lists. In the worst case they hold n · 2^(n−1) numbers together, so no program can have a better order of growth.

#### Space complexity

**O(n) auxiliary space**: the sorted copy, `current`, and at most n + 1 nested calls. The output is not counted.

## 5. Comparison table

n = length of `nums`. D = number of different subsets: the product of (copies + 1) over the different values, at most 2^n. The output is not part of the last column.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. All subsets, a set removes repeats | O(n · 2^n) | O(n · 2^n · D) | O(n) |
| 2. A repeat extends only the last batch | O(n log n + n · D) | O(n log n + n · D) | O(n) |
| 3. Choose how many copies | O(n log n + n · D) | O(n log n + n · D) | O(n) |
| 4. Skip equal values in the same loop | O(n log n + n · D) | O(n log n + n · D) | O(n) |

Lists or calls made by the code for n = 10:

| Input | D | Approach 1 | Approach 2 | Approach 3 | Approach 4 |
|---|---|---|---|---|---|
| ten equal values | 11 | 1024 lists | 10 copies | 12 calls | 11 calls |
| five pairs | 243 | 1024 lists | 242 copies | 364 calls | 243 calls |
| ten different values | 1024 | 1024 lists | 1023 copies | 2047 calls | 1024 calls |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. All subsets, a set removes repeats | Easy to trust; good for testing the others | Always 2^n lists, even if only 11 are needed; relies on hashing | As the first idea, or as a check |
| 2. A repeat extends only the last batch | No recursion; no wasted lists | The batch border must be set at the right moment | If you solved the version without repeats this way |
| 3. Choose how many copies | Repeats cannot arise; also works with a table of counts | More code; calls that save nothing | If the input is already given as counts |
| 4. Skip equal values in the same loop | One line more than plain subsets; works for sums and combinations too | The condition `i > start` needs an explanation | The answer |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 4. It is the template that the interviewer knows, and the one new line is the point of the problem. Be ready to explain that line. That matters more than the code.

**Is it optimal?** Yes, in order of growth for the worst case. One call per subset, and each call does work of the size of one list.

**When another one is better:** if you are unsure about the skip rule, take Approach 3. Its correctness needs one sentence. If values come as a table such as "2: 500 copies", Approach 3 works on the table directly.

**When Approach 1 is good enough:** with n ≤ 10 it always finishes. Name it as the baseline and say why you want to avoid the wasted lists.

**When to stop:** when no repeat is ever built. There is nothing left to gain.

## 7. Interview script: code it and test it

### What I say while coding

> "I clone and sort first. The skip rule compares neighbours, so it depends on that."

> "The helper begins as in the version without repeats: save a copy of `current`, then loop from `start`."

> "Here is the new line. If `i` is greater than `start` and the value equals the one before, continue. I write `i > start` and not `i > 0`, because the first round of this loop is a new level, not a repeat."

> "Then add, recurse with `i + 1`, remove."

> "I use `continue` and not `break`. There may be a larger value after the equal ones."

### Testing out loud

**Normal case:** `[1, 2, 2]`. Saved in this order: `[]`, `[1]`, `[1, 2]`, `[1, 2, 2]`, `[2]`, `[2, 2]`. Two rounds are skipped. Six subsets, 2 · 3. Correct.

**One element:** `[0]`. The first call saves `[]`, adds 0, the second call saves `[0]`. No round has `i > start`. Correct.

**All equal:** `[2, 2, 2]`. The first call goes down with position 0, then 1, then 2, always in the first round of a loop: `[]`, `[2]`, `[2, 2]`, `[2, 2, 2]`. On the way back, three rounds are skipped. Four subsets. Correct.

**Equal values apart:** `[2, 1, 2]`. After sorting it is the normal case. Correct.

**No repeats:** `[1, 2, 3]`. The check compares 2 with 1 and 3 with 2, and never skips. Eight subsets. Correct.

**Negative values and zero:** `[-1, 0, -1]`, sorted `[-1, -1, 0]`. Saved: `[]`, `[-1]`, `[-1, -1]`, `[-1, -1, 0]`, `[-1, 0]`, `[0]`. In the first call, the second −1 is skipped, and the loop goes on to the 0. With `break`, the `[0]` would be lost. Six subsets, 3 · 2. Correct.

**Largest input:** ten equal values give 11 subsets, ten different ones give 1024. The recursion is 11 calls deep in both cases. Correct.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 2–3 min | Copies can be used once each; only values matter |
| Example with letters | 3–4 min | `[1, 2a, 2b]`, find the two repeats, count 2 · 3 |
| Baseline | 1–2 min | All subsets and a set, in words |
| Derive the rule | 5–6 min | Same loop against next level, with a drawing |
| Code | 5 min | Sort, plain subsets, one more line |
| Trace | 5 min | `[1, 2, 2]`, with both the allowed and the skipped second 2 |
| Challenges and follow-ups | the rest, about 18 min | `i > start`, why sort, sums and permutations |

**Where the time should go:** the drawing with 2a and 2b. The rule is short, but many people remember it without knowing why. If you find it from the drawing, you can defend it.

**If you get stuck:**

1. Code the plain subset solution first and put its lists into a set. After sorting, that is a correct answer.
2. Then mark in the tree which branches gave repeats. They always stand next to a branch with the same value.
3. If the index condition confuses you, switch to "how many copies of this value?" and code Approach 3.
4. Test your rule on `[2, 2]`. If `[2, 2]` is missing from the result, your rule is too strict.

## 9. Interviewer challenges

### About the rule

#### Why `i > start` and not `i > 0`?

**What they are testing:** whether you understand the rule or remember it.

**How to reason:** find a case where the two conditions differ. That is `i == start` with an equal value in front of it.

**What I say:** "At `i == start`, the value in front was chosen by the call above me. So I'm not repeating a choice, I'm adding a second copy. With `i > 0` I would forbid that. For `[1, 2, 2]` the result would be `[]`, `[1]`, `[1, 2]`, `[2]`. Both subsets with two 2s would be gone."

**Nuance:** the wrong version still gives the right answer for every input without repeats. So a test with `[1, 2, 3]` does not find it.

#### Why do you have to sort? Could each loop remember the values it has tried?

**What they are testing:** whether you see that sorting does two jobs.

**How to reason:** try `[2, 1, 2]` without sorting, with a small set in every loop.

**What I say:** "A set per loop would stop the same loop from trying 2 twice. But it wouldn't stop `[2, 1]` and `[1, 2]`: one takes the first 2, then the 1, the other takes the 1, then the second 2. They come from different loops. Sorting puts equal values together, and it also gives every subset one fixed order."

**Nuance:** for [[nc-permutations-ii|Permutations II]] the set per loop is enough, because there `[2, 1]` and `[1, 2]` are two different answers.

#### How would the rule look in the take-or-skip version?

**What they are testing:** whether you can carry the idea over to another form.

**How to reason:** find the two paths that give the same subset. Take the first 2 and skip the second, or skip the first and take the second. Forbid one of them.

**What I say:** "If I skip a value, I have to skip all its copies. So after the 'skip' decision I move on to the next different value. Then 'one 2' always means the first 2."

**Nuance:** this is the same decision as in Approach 3: take some number of copies from the front of the group, and leave the rest.

### About complexity

#### What is the complexity if there are many repeats?

**What they are testing:** whether you can describe the running time by the size of the answer.

**How to reason:** count the calls. There is one per different subset.

**What I say:** "One call per subset, and each costs at most n. So it's n times the number of different subsets, plus the sort. That number is the product of copies plus one over the values. For ten equal values it's 11, for ten different ones it's 1024. In the worst case it's O(n · 2^n)."

**Nuance:** the version with a set does not profit from this. It makes 2^n lists for every input. With 25 equal values it would make 33 million lists to return 26.

## 10. Follow-up questions the interviewer might ask

**"I only need the number of different subsets."**
Count the copies of each value and multiply (copies + 1). O(n) expected time with a hash map, and O(d) memory for d different values. The product can be as large as 2^n, so use `long` or `BigInteger` for a large n.

**"Return only the subsets with a given sum. All numbers are positive."**
The same loop with a remaining sum. Save when it is 0. Because the array is sorted, leave the loop as soon as a value is larger than the rest. O(n · 2^n) in the worst case, O(n) auxiliary space. See [[nc-combination-sum-ii|Combination Sum II]].

**"Return all different orderings, not subsets."**
Every loop can choose any unused element. Skip a value that this loop has tried already. There are up to n! answers of length n: O(n · n!) for the output, with O(n) auxiliary space. See [[nc-permutations-ii|Permutations II]].

**"The input comes as value and count, and the counts are huge."**
Use Approach 3 on the table. The number of answers is still the product of (count + 1), so check that number before you list anything. A subset is then better returned as counts too. With d different values that takes O(d · D) time and O(d) auxiliary space.

**"The elements can't be sorted, but they can be compared for equality and hashed."**
Count them in a hash map, and run Approach 3 over the entries of the map. A fixed order of the entries is enough. It does not have to be a sorted one. O(n · D) expected time, O(n) memory.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Reducing the array to its different values.** Then `[2, 2]` can never appear. Each copy may be used.
- **Thinking that the skip rule loses `[1, 2, 2]`.** It forbids equal values side by side in one loop, not one below the other.
- **Trusting the set without sorting.** For `[2, 1, 2]` the set keeps both `[2, 1]` and `[1, 2]`: seven lists and not six. For `[1, 2, 2]` the mistake does not show.

### Implementation mistakes

Every result below comes from running the mistake.

> [!MISTAKE] `i > 0` in the skip condition
> For `[1, 2, 2]` the result is `[[], [1], [1, 2], [2]]`. For `[2, 2]` it is `[[], [2]]`.

> [!MISTAKE] Forgetting to sort
> For `[2, 1, 2]` the recommended code without the sort returns `[[], [2], [2, 1], [2, 1, 2], [2, 2], [1], [1, 2], [2]]`: eight lists, with `[2]` twice. Example 1 is already sorted, so it still passes.

- **`break` and not `continue`:** `[1, 1, 2]` loses `[2]`. The loop stops at the second 1 and never reaches the 2. For `[1, 2, 2]` the result is still right, because nothing larger follows.
- **Calling with `start + 1`:** `[1, 2, 2]` gives an extra `[2, 2, 2]`, although there are only two 2s.
- **In Approach 2, `lastBatch = result.size()` after adding:** the next repeat finds no lists to extend. `[1, 2, 2]` gives only `[[], [1], [2], [1, 2]]`.
- **In Approach 3, removing only one copy at the end:** for `[1, 2, 2]` a 2 stays in the list, and the result contains `[2, 1, 2, 2]`.

## 12. Pattern recognition

**The pattern:** backtracking on input with repeated values. Sort, and let each loop try each value once.

**Signals in the problem statement:**

- "May contain duplicates", together with "the solution set must not contain duplicate …".
- The answer is a list of all groups, combinations or orderings.
- Each element may be used once, but equal elements exist.

**Related problems in this list:**

- [[nc-subsets|Subsets]]: the same loop without the extra rule.
- [[nc-combination-sum-ii|Combination Sum II]]: the same rule with a target sum.
- [[nc-permutations-ii|Permutations II]]: one value per loop again, but for orderings.
- [[nc-3sum|3Sum]]: skipping equal neighbours after sorting, without recursion.

**Takeaway:** to avoid duplicate answers, decide which copies stand for "one 2" and "two 2s", and build only those. Skipping equal values in the same loop does that: it always uses the first copies.

## 13. 60-second revision card

**Key insight:** in one loop, a second equal value leads to subsets that the first one has already produced. One level deeper, it is a new copy.

**Invariant:** `current` is sorted, and for each value it uses the first copies in the array.

**Complexity:** O(n log n + n · D) time for D different subsets, at most O(n · 2^n). O(n) auxiliary space.

**Code skeleton:**

```java title="Subsets II: one more line than Subsets"
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

class Solution {
    public List<List<Integer>> subsetsWithDup(int[] nums) {
        int[] sorted = nums.clone();
        Arrays.sort(sorted);
        List<List<Integer>> result = new ArrayList<>();
        extend(sorted, 0, new ArrayList<>(), result);
        return result;
    }

    static void extend(int[] a, int start, List<Integer> current, List<List<Integer>> result) {
        result.add(new ArrayList<>(current));
        for (int i = start; i < a.length; i++) {
            if (i > start && a[i] == a[i - 1]) continue;
            current.add(a[i]);
            extend(a, i + 1, current, result);
            current.remove(current.size() - 1);
        }
    }
}
```

**Main traps:**

- Sort first.
- `i > start`, not `i > 0`.
- `continue`, not `break`.
- Save a copy of `current`.

**What to say in one breath:** "I sort, so equal values are neighbours. Then I run the usual subset backtracking, and in each loop I skip a value that equals the previous one, unless it's the first round of the loop. That way 'one 2' is always the first 2, so no subset is built twice and none is lost. It's one call per subset, O(n · 2^n) in the worst case."
