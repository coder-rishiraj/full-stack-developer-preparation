---
problemId: nc-combinations
title: Combinations
source: neetcode
sourceUrl: https://leetcode.com/problems/combinations/
difficulty: medium
patterns: [backtracking, recursion, combinatorics]
relatedLessons: [a9-combinations, a9-pruning, a1-recursion, a13-bitmasking]
companies: []
timeToSolve: 20
---

## 1. Problem restatement

You get two numbers n and k. Look at the numbers 1, 2, …, n. Find every way to pick k different ones of them. Return all the groups in a list.

A group has no order: 1 and 2 are the same group as 2 and 1, so only one of the two may appear in the result. The groups may come in any order.

**Example 1**

- Input: `n = 4, k = 2`
- Output: `[[1, 2], [1, 3], [1, 4], [2, 3], [2, 4], [3, 4]]`
- Why: these are the six pairs that can be made from 1, 2, 3, 4. `[2, 1]` is missing on purpose, because it is the same pair as `[1, 2]`.

**Example 2**

- Input: `n = 1, k = 1`
- Output: `[[1]]`
- Why: there is one number, and it has to be picked.

**What the problem statement guarantees**

- n is at least 1 and at most 20.
- k is at least 1 and at most n. So there is always at least one group.

## 2. Practice first

If you have not solved this problem yet, stop here and try it. Everything below this section stays hidden until you ask for it.

**How to practise**

1. Set a timer for 20 minutes and talk out loud.
2. Write all groups for n = 4, k = 3 by hand. There are four.
3. Look at the order in which you wrote them. Which rule kept you from writing a group twice?
4. Code it, and test it with k = 1 and with k = n too.
5. Then count how often your method is called for n = 20, k = 18. There are only 190 groups.

> [!HINT] Hint 1: a small nudge
> Every group can be written in many orders, but in only one order from small to large. What does that mean for the next number, when you have already written down some of the group?

> [!HINT] Hint 2: the kind of tool you need
> Use a method that extends an unfinished group by one number and calls itself for the rest. It needs to know the smallest number that may still be used.

> [!HINT] Hint 3: almost the whole plan
> Loop over the next number from `start` to the largest one that makes sense. Add it, call the method with the number plus one as the new `start`, and remove it again. At size k, save a copy. The largest number that makes sense: after picking it, there must be enough larger numbers left to fill the group.

**Check yourself before revealing the walkthrough**

- [ ] n = 4, k = 2 gives 6 groups, and no group appears in two orders
- [ ] n = 4, k = 4 gives one group
- [ ] I save copies, and the result does not consist of empty lists
- [ ] I can say at which number the loop may stop, and why

## 3. Interview script: understand the problem (≈2 min)

**Me:** I choose k different numbers from 1 to n, and I return all such groups. `[1, 2]` and `[2, 1]` count as one?

**Interviewer:** As one. Return either of them.

**Me:** Then I'd always write a group from small to large. That's one fixed form per group. Can a number be used twice in a group?

**Interviewer:** No.

**Me:** How large is n?

**Interviewer:** At most 20. k is between 1 and n.

**Me:** So k is never larger than n, and I never have to return an empty result. How many groups are there? For n = 4 and k = 3, I leave out one number, so there are 4 groups. In general it's "n choose k", written C(n, k). The worst case for n = 20 is k = 10, with 184,756 groups. That's a big list, but it fits into memory.

**Interviewer:** Fine. Let's see how you'd find the four groups for n = 4, k = 3.

**Me:** I start with 1. Then 2, then 3: that's {1, 2, 3}. I swap the 3 for a 4: {1, 2, 4}. Then I swap the 2 for a 3, and only 4 can follow: {1, 3, 4}. Then I start with 2: {2, 3, 4}. Starting with 3 makes no sense, because after it only the 4 is left, and I need three numbers.

**Interviewer:** You noticed that last point by yourself. Would your program?

**Me:** Not in the first version. I'll write it without, and then see how much it saves.

### Given constraints

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ n ≤ 20 | There are 2^20, about a million, ways to pick any set of numbers. Even looking at all of them is possible. |
| 1 ≤ k ≤ n | There is always at least one group. k = n is legal and has exactly one group. |
| Groups have no order | I need one fixed form per group. Increasing order is the natural one. |
| Any order of the list | I can return the groups as I find them. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| No number twice in a group | After picking a number, the next one must be strictly larger. |
| Either order inside a group is accepted | Increasing order is fine. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The whole result fits into memory | The return type is a list of all groups. For n = 20, k = 10 it holds about 1.85 million numbers. |

### Edge cases I will keep in mind

- n = 1, k = 1: the smallest input.
- k = 1: each number is a group of its own.
- k = n: one group with all numbers. Here a wrong loop limit shows up at once.
- n = 20, k = 10: the largest output.
- n = 20, k = 18: few groups, but a careless search does a lot of work.

## 4. Think out loud: from first idea to best solution

> "k nested loops would do it, if k were fixed. But k is part of the input. A set of numbers can also be written as a pattern of bits, so I can go through all patterns and keep those with k ones. That looks at a million patterns, even if there are only 20 groups. Better: build each group from small to large, so that I meet it once. And then stop early when too few numbers are left to fill the group."

### Approach 1: Go through all sets and keep those of size k

#### What I say out loud

> "Each number is either in the group or not. That's a yes or no for each of the n numbers, so there are 2^n sets. I count from 0 to 2^n − 1 and read the bits of the counter as yes and no. If a counter has exactly k ones, I turn it into a list."

#### Intuition

A number in binary is a row of zeros and ones. Give each of the numbers 1 to n one place in this row. A one means "is in the group". An `int` used like this is called a **bit mask**. (See [[a13-bitmasking|Bitmasking]].)

```text
number:       4  3  2  1
bit:          3  2  1  0

counter 7  =  0  1  1  1      three ones   ->  {1, 2, 3}
counter 11 =  1  0  1  1      three ones   ->  {1, 2, 4}
counter 12 =  1  1  0  0      two ones     ->  skipped for k = 3
```

Notice the shift by one: bit 0 stands for the number 1.

#### Algorithm

1. For each `mask` from 0 to 2^n − 1: count its ones.
2. If the count is not k, go on with the next mask.
3. Otherwise go through the n bits. For each one, add the bit's number plus 1 to the group.
4. Save the group.

#### Why it is correct

The masks and the sets of numbers from 1 to n match one to one. So every set of size k is seen exactly once, and no other set is saved. The bits are read from low to high, so each group is in increasing order.

#### Dry run

n = 4, k = 3. All 16 masks:

| Mask | Bits | Ones | Result |
|---|---|---|---|
| 0 | 0000 | 0 | skip |
| 1, 2, 4, 8 | 0001, 0010, 0100, 1000 | 1 | skip |
| 3, 5, 6, 9, 10, 12 | 0011, 0101, 0110, 1001, 1010, 1100 | 2 | skip |
| 7 | 0111 | 3 | **save** `[1, 2, 3]` |
| 11 | 1011 | 3 | **save** `[1, 2, 4]` |
| 13 | 1101 | 3 | **save** `[1, 3, 4]` |
| 14 | 1110 | 3 | **save** `[2, 3, 4]` |
| 15 | 1111 | 4 | skip |

16 masks for 4 groups.

#### Java code

```java title="Approach 1: go through all sets and keep those of size k"
import java.util.ArrayList;
import java.util.List;

class Solution {
    public List<List<Integer>> combine(int n, int k) {
        List<List<Integer>> answers = new ArrayList<>();
        for (int mask = 0; mask < (1 << n); mask++) {
            if (Integer.bitCount(mask) != k) continue;   // wrong size
            List<Integer> group = new ArrayList<>();
            for (int bit = 0; bit < n; bit++) {
                if ((mask >> bit & 1) == 1) group.add(bit + 1);   // bit 0 stands for number 1
            }
            answers.add(group);
        }
        return answers;
    }
}
```

#### Time complexity

**O(2^n + n · C(n, k))**. There are 2^n masks. `Integer.bitCount` takes a constant number of steps for an `int`. Each of the C(n, k) matching masks costs n steps to read.

For n = 20 that is 1,048,576 masks, whatever k is. By the rough guide of 10^8 simple steps per second, this is fast. But for k = 1, a million masks are checked to find 20 groups.

#### Space complexity

**O(1) auxiliary space**. The list of groups is the output and is not counted.

#### The bridge to the next approach

> "The work doesn't depend on k at all. For n = 20 and k = 2, I look at a million masks to find 190 pairs. By hand I'd never do that. I'd write the first number, then a larger one, and then I'd stop, because the pair is complete. So let me build the groups number by number, and only up to size k."

### Approach 2: Build each group from small to large

#### What I say out loud

> "I keep one unfinished group. My method adds the next number, which must be larger than all numbers in the group. So I pass a start value: the smallest number still allowed. When the group has k numbers, I save a copy. After each call I remove the last number and try the next larger one."

#### Intuition

Why from small to large? The group {1, 3, 4} can be written in six orders, but in only one increasing order. If the program writes only increasing groups, it meets each group exactly once. No set is needed to remove repeats.

The rule "larger than the last one" is passed on as a number, the **start index**. After picking `number`, the next call may use `number + 1` and above.

All calls share one list. Choose a number, let the next call do the rest, then take the number back: this is **backtracking**. (See [[a9-combinations|Combinations]] for the technique, and [[a1-recursion|Recursion]] for the calls.)

This is every call for n = 4, k = 3. Deeper calls are indented:

```text
[]
  [1]
    [1, 2]
      [1, 2, 3]    saved
      [1, 2, 4]    saved
    [1, 3]
      [1, 3, 4]    saved
    [1, 4]         nothing larger than 4: dead end
  [2]
    [2, 3]
      [2, 3, 4]    saved
    [2, 4]         dead end
  [3]
    [3, 4]         dead end
  [4]              dead end
```

Notice the dead ends. `[4]` can never grow to three numbers, but the program finds out only when the loop has nothing to do.

#### Algorithm

1. `choose(start, group)`: if the group has k numbers, save a copy and return.
2. For each `number` from `start` to n: add it, call `choose(number + 1, group)`, remove it.
3. Start with `choose(1, [])`.

#### Why it is correct

- **Only valid groups:** a saved group has k numbers between 1 and n. Each is larger than the one before, so they are all different.
- **None is missing:** take any group of k numbers and sort it. Its first number is tried in the first call. Its second number is larger, so it is tried in the next call. And so on up to the last one.
- **None appears twice:** the path to a saved group is the group itself, in increasing order. There is only one such order.

#### Dry run

n = 4, k = 3, all 15 calls.

| Call | `group` | start | What happens |
|---|---|---|---|
| 1 | `[]` | 1 | the loop goes over 1, 2, 3, 4 |
| 2 | `[1]` | 2 | the loop goes over 2, 3, 4 |
| 3 | `[1, 2]` | 3 | the loop goes over 3, 4 |
| 4 | `[1, 2, 3]` | 4 | size 3: **save** |
| | `[1, 2]` | | undo: remove 3 |
| 5 | `[1, 2, 4]` | 5 | size 3: **save** |
| | `[1, 2]`, then `[1]` | | undo: remove 4; call 3 ends; remove 2 |
| 6 | `[1, 3]` | 4 | the loop has only 4 |
| 7 | `[1, 3, 4]` | 5 | size 3: **save**, then undo back to `[1]` |
| 8 | `[1, 4]` | 5 | the loop is empty: nothing found. Undo back to `[]` |
| 9 | `[2]` | 3 | the loop goes over 3, 4 |
| 10 | `[2, 3]` | 4 | the loop has only 4 |
| 11 | `[2, 3, 4]` | 5 | size 3: **save**, then undo back to `[2]` |
| 12 | `[2, 4]` | 5 | the loop is empty. Undo back to `[]` |
| 13 | `[3]` | 4 | the loop has only 4 |
| 14 | `[3, 4]` | 5 | the loop is empty. Undo back to `[]` |
| 15 | `[4]` | 5 | the loop is empty. Undo back to `[]` |

Calls 8, 12, 13, 14 and 15 found nothing.

#### Java code

```java title="Approach 2: build each group from small to large"
import java.util.ArrayList;
import java.util.List;

class Solution {
    public List<List<Integer>> combine(int n, int k) {
        List<List<Integer>> answers = new ArrayList<>();
        choose(n, k, 1, new ArrayList<>(), answers);
        return answers;
    }

    /** Fills group up to k numbers. Every new number is at least start. */
    private static void choose(int n, int k, int start, List<Integer> group, List<List<Integer>> answers) {
        if (group.size() == k) {
            answers.add(new ArrayList<>(group));         // a copy: group keeps changing
            return;
        }
        for (int number = start; number <= n; number++) {
            group.add(number);
            choose(n, k, number + 1, group, answers);    // later numbers must be larger
            group.remove(group.size() - 1);              // undo
        }
    }
}
```

#### Time complexity

Every call belongs to one increasing group with at most k numbers. So the number of calls is C(n, 0) + C(n, 1) + … + C(n, k). Each saved group costs k more steps for the copy. In total: **O(C(n, 0) + … + C(n, k) + k · C(n, k))**, which is at most O(2^n + k · C(n, k)).

For small k, this is a great improvement: for n = 20, k = 2, I counted 211 calls instead of 1,048,576 masks. For large k, it is no improvement at all: for k = 18, I counted 1,048,555 calls for 190 groups.

#### Space complexity

**O(k) auxiliary space**: at most k + 1 calls wait at the same time, and the group has at most k numbers. The output is not counted.

#### The bridge to the next approach

> "For k = 18, over a million calls find 190 groups. Nearly all of them are dead ends: groups that contain too few numbers when they reach 20. But I can see a dead end in advance. In my example, starting with 3 is hopeless, because I need three numbers and only 3 and 4 are left. So before I pick a number, I compare: how many do I still need, and how many are left?"

### Approach 3: Stop when too few numbers are left (recommended)

#### What I say out loud

> "The same search, with a better end for the loop. If the group still needs `need` numbers, including the one I'm picking now, then the pick must have at least `need − 1` larger numbers above it. So the largest useful pick is `n − need + 1`. With this limit, no call is wasted: every unfinished group can be completed."

#### Intuition

Take n = 4 and k = 3. The group is empty, so it needs 3 numbers.

```text
numbers:     1   2   3   4

pick 1:      x   o   o   o     3 larger numbers left, 2 needed: fine
pick 2:          x   o   o     2 larger numbers left, 2 needed: fine
pick 3:              x   o     1 larger number left, 2 needed: too few
pick 4:                  x     0 larger numbers left, 2 needed: too few

last useful pick = n - need + 1 = 4 - 3 + 1 = 2
```

From the last useful pick up to n, there are exactly `need` numbers. That is an easy way to remember the formula: `last, …, n` must contain `need` numbers, so `n − last + 1 = need`.

Cutting off branches that cannot lead to a solution is called **pruning**. (See [[a9-pruning|Pruning]].) The picture shows which calls are gone:

```mermaid title="n = 4, k = 3. A box with X is never entered"
flowchart TD
    R["[ ]"] --> A["[1]"]
    R --> B["[2]"]
    R --> X1["X: [3]"]
    R --> X2["X: [4]"]
    A --> C["[1, 2]"]
    A --> D["[1, 3]"]
    A --> X3["X: [1, 4]"]
    B --> E["[2, 3]"]
    B --> X4["X: [2, 4]"]
    C --> F["[1, 2, 3] saved"]
    C --> G["[1, 2, 4] saved"]
    D --> H["[1, 3, 4] saved"]
    E --> I["[2, 3, 4] saved"]
```

Notice that every box without X has a saved group below it. The call `[3, 4]` does not even appear, because its parent `[3]` was cut.

#### Algorithm

1. `choose(start, group)`: if the group has k numbers, save a copy and return.
2. `need` = k − size of the group. `last` = n − need + 1.
3. For each `number` from `start` to `last`: add it, call `choose(number + 1, group)`, remove it.

#### Why it is correct

**No group is lost.** A pick above `last` leaves fewer than `need − 1` larger numbers. The group could never reach size k. So only branches without results are cut. Everything else is as in Approach 2.

**No call is wasted.** A pick of at most `last` leaves at least `need − 1` larger numbers. So the group can be completed, for example with the largest numbers.

**The 20-second version to say to the interviewer:**

> "I write each group in increasing order, so each group is built exactly once. The next number is larger than the last one, which I pass on as a start value. The loop ends at n minus need plus 1, because after that there aren't enough numbers left. So every call leads to at least one answer, and the time is O(k · C(n, k)), the size of the output."

#### Dry run

n = 4, k = 3, all 10 calls.

| Call | `group` | start | need | last | What happens |
|---|---|---|---|---|---|
| 1 | `[]` | 1 | 3 | 2 | the loop goes over 1, 2 |
| 2 | `[1]` | 2 | 2 | 3 | the loop goes over 2, 3 |
| 3 | `[1, 2]` | 3 | 1 | 4 | the loop goes over 3, 4 |
| 4 | `[1, 2, 3]` | 4 | 0 | | **save**, then undo: `[1, 2]` |
| 5 | `[1, 2, 4]` | 5 | 0 | | **save**, then undo: `[1, 2]`, `[1]` |
| 6 | `[1, 3]` | 4 | 1 | 4 | the loop has only 4 |
| 7 | `[1, 3, 4]` | 5 | 0 | | **save**, then undo: `[1, 3]`, `[1]`, `[]` |
| 8 | `[2]` | 3 | 2 | 3 | the loop has only 3 |
| 9 | `[2, 3]` | 4 | 1 | 4 | the loop has only 4 |
| 10 | `[2, 3, 4]` | 5 | 0 | | **save**, then undo: `[2, 3]`, `[2]`, `[]` |

Five calls fewer than before, and the same four groups.

#### Java code

```java title="Approach 3: stop when too few numbers are left (recommended)"
import java.util.ArrayList;
import java.util.List;

class Solution {
    public List<List<Integer>> combine(int n, int k) {
        List<List<Integer>> answers = new ArrayList<>();
        choose(n, k, 1, new ArrayList<>(), answers);
        return answers;
    }

    /** Fills group up to k numbers. Every new number is at least start. */
    private static void choose(int n, int k, int start, List<Integer> group, List<List<Integer>> answers) {
        if (group.size() == k) {
            answers.add(new ArrayList<>(group));         // a copy: group keeps changing
            return;
        }
        int need = k - group.size();
        int last = n - need + 1;                         // last..n are exactly need numbers
        for (int number = start; number <= last; number++) {
            group.add(number);
            choose(n, k, number + 1, group, answers);    // later numbers must be larger
            group.remove(group.size() - 1);              // undo
        }
    }
}
```

`last` is calculated once per call, not in every round of the loop. It stays the same, because the group has its old size again after each undo.

#### Time complexity

**O(k · C(n, k))**. Every call holds the beginning of at least one saved group. A group has k + 1 beginnings, from the empty one to the group itself. So there are at most (k + 1) · C(n, k) calls. Copying costs k steps per group.

The exact number of calls is even nicer: it is C(n + 1, k). An unfinished group with j numbers needs k − j more, so its largest number is at most n − k + j. That gives C(n − k + j, j) possibilities, and the sum over j = 0, …, k is C(n + 1, k). I also counted the calls:

| n, k | Groups | Calls without the limit | Calls with the limit |
|---|---|---|---|
| 4, 3 | 4 | 15 | 10 |
| 20, 2 | 190 | 211 | 210 |
| 20, 10 | 184,756 | 616,666 | 352,716 |
| 20, 18 | 190 | 1,048,555 | 1330 |
| 20, 20 | 1 | 1,048,576 | 21 |

The limit hardly matters for small k and is decisive for large k.

The output holds k · C(n, k) numbers. So no program that returns all groups can be faster in general.

#### Space complexity

**O(k) auxiliary space**: at most k + 1 waiting calls, 21 for k = 20, and one group of at most k numbers. The output is not counted. For n = 20, k = 10 it holds 1,847,560 numbers.

#### The bridge to the alternative

> "The time is in proportion to the output now. What could still be asked is a version without recursion, or one that gives me the next group when I ask for it. For that, I look at how one group follows from the group before."

### Alternative: Compute the next group from the current one

#### What I say out loud

> "I keep one group in an array, starting with 1 to k. To get the next group, I raise the rightmost number that can still be raised. All numbers behind it get the smallest possible values. If nothing can be raised, I'm done."

#### Intuition

This is how a counter works: raise the last wheel, and if it is at its end, raise the wheel before it and reset the ones behind. Each position has its own largest value. For n = 4 and k = 3, the last group is `[2, 3, 4]`, so position 0 can go up to 2, position 1 up to 3, and position 2 up to 4.

```text
[1, 2, 3]   position 2 can be raised: 3 -> 4
[1, 2, 4]   position 2 is at its limit. Raise position 1: 2 -> 3, then 4
[1, 3, 4]   positions 2 and 1 are at the limit. Raise position 0: 1 -> 2
[2, 3, 4]   all at the limit: finished
```

#### Algorithm

1. Start with `group = [1, 2, …, k]`.
2. Save a copy.
3. From the right, find the first position i with `group[i] < n − k + 1 + i`. If there is none, return.
4. Raise `group[i]` by 1. Set each later position to the one before it plus 1. Go to step 2.

#### Why it is correct

The program goes through the groups in alphabetical order. Everything to the right of position i is at its limit, so no larger group has the same beginning up to and including `group[i]`. The next larger group must therefore raise position i, by as little as possible, and have the smallest legal values behind it. That is what step 4 builds. So no group is skipped, and since each one is larger than the one before, none is repeated.

#### Dry run

n = 4, k = 3. The limits are 2, 3, 4.

| Saved | Rightmost position below its limit | Next group |
|---|---|---|
| `[1, 2, 3]` | 2 | `[1, 2, 4]` |
| `[1, 2, 4]` | 1 | `[1, 3, 4]` |
| `[1, 3, 4]` | 0 | `[2, 3, 4]` |
| `[2, 3, 4]` | none | finished |

#### Java code

```java title="Alternative: compute the next group from the current one"
import java.util.ArrayList;
import java.util.List;

class Solution {
    public List<List<Integer>> combine(int n, int k) {
        List<List<Integer>> answers = new ArrayList<>();
        int[] group = new int[k];
        for (int i = 0; i < k; i++) {
            group[i] = i + 1;                            // the first group: 1, 2, …, k
        }
        while (true) {
            List<Integer> copy = new ArrayList<>();
            for (int number : group) copy.add(number);
            answers.add(copy);
            int i = k - 1;
            while (i >= 0 && group[i] == n - k + 1 + i) i--;   // already at its largest value
            if (i < 0) return answers;                   // all are: this was the last group
            group[i]++;
            for (int j = i + 1; j < k; j++) {
                group[j] = group[j - 1] + 1;             // everything behind it as small as possible
            }
        }
    }
}
```

#### Time complexity

**O(k · C(n, k))**: for each group, copying, searching for position i and refilling take at most k steps each.

#### Space complexity

**O(k) auxiliary space** for the array. There is no recursion.

## 5. Comparison table

C(n, k) = number of groups. The output alone holds k · C(n, k) numbers. Nothing depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Go through all sets and keep those of size k | O(2^n + n · C(n, k)) | O(2^n + n · C(n, k)) | O(1) |
| 2. Build each group from small to large | O(C(n, 0) + … + C(n, k) + k · C(n, k)) | the same | O(k) |
| 3. Stop when too few numbers are left | O(k · C(n, k)) | O(k · C(n, k)) | O(k) |
| Alternative: compute the next group from the current one | O(k · C(n, k)) | O(k · C(n, k)) | O(k) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Go through all sets and keep those of size k | Short; no recursion | Always 2^n steps; useless for n above about 30 | As a check for other versions, or for small n |
| 2. Build each group from small to large | Each group once, without a set | Many dead ends when k is close to n | As the step before Approach 3 |
| 3. Stop when too few numbers are left | No dead ends; one line more than Approach 2 | The loop limit is easy to get wrong by one | The answer |
| Alternative: compute the next group from the current one | One group at a time; no recursion | More index work; harder to extend with extra rules | When groups are wanted one after the other |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. Write Approach 2 first, then change the end of the loop and explain the formula. The interviewer sees both the technique and the improvement.

**Is it optimal?** Yes. The output has k · C(n, k) numbers, and the program takes time in proportion to that.

**When another one is better:** if the groups are processed one at a time and not stored, the alternative keeps only one group in memory and can be paused at any point.

**When to stop:** once you can explain why every call leads to at least one group. Improving the copying or the list type changes only constant factors.

## 7. Interview script: code it and test it

### What I say while coding

> "The helper gets n, k, the start value, the current group and the list of answers."

> "At size k, I save `new ArrayList<>(group)`. The copy is important. `group` is one object that all calls share, and it is empty at the end."

> "Now the limit. I need `k − group.size()` more numbers. The numbers from `last` to n should be exactly that many, so `last = n − need + 1`."

> "In the loop: add, call with `number + 1`, remove the last element. I pass `number + 1`, not `start + 1`. The next number must be larger than the one I have picked now."

> "I remove by position, `group.size() − 1`. `remove(int)` on a list of integers takes an index, not a value."

### Testing out loud

**Normal case, n = 4, k = 2:** at the empty group, `last` is 3. From 1 come `[1, 2]`, `[1, 3]`, `[1, 4]`. From 2 come `[2, 3]`, `[2, 4]`. From 3 comes `[3, 4]`. 6 groups, 10 calls. Correct.

**n = 1, k = 1:** `need` is 1, `last` is 1. Save `[1]`. Correct.

**k = 1, n = 4:** `last` is 4, so all four numbers are tried: `[1]`, `[2]`, `[3]`, `[4]`. Correct.

**k = n = 4:** `need` is 4, so `last` is 1. Then 2, then 3, then 4. In each call, the loop runs once. One group, 5 calls. Correct.

**n = 20, k = 10:** 184,756 groups, 352,716 calls, never more than 11 at a time. Correct.

**n = 20, k = 18:** 190 groups with 1330 calls. Correct.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 2 min | No order, no repeats, limits |
| Example | 2 min | n = 4, k = 3 by hand, from small to large |
| First version in words | 2 min | All bit masks, 2^n |
| Improve | 5 min | Increasing order and the start value |
| Code | 6–7 min | Helper with copy and undo |
| The limit | 3–4 min | Derive `n − need + 1`, test it with k = n |
| Trace | 4 min | n = 4, k = 3 |
| Challenges and follow-ups | the rest, about 18 min | Number of calls, repeated values, sums |

**Where the time should go:** into the derivation of the loop limit. The search itself is standard. The limit is where you show that you can reason about it instead of remembering it.

**If you get stuck:**

1. Write the two nested loops for k = 2. The inner loop starts at `i + 1`. That is the start value.
2. If the limit confuses you, leave it out. Approach 2 is correct, and for n ≤ 20 it makes at most about a million calls.
3. Then test the limit with k = n. There, the first loop may run only once, so `last` must be 1.
4. If the result contains empty lists, you have forgotten to copy.

## 9. Interviewer challenges

### About correctness

#### How do you know that `n − need + 1` is right, and not off by one?

**What they are testing:** whether you can derive a boundary.

**How to reason:** count how many numbers lie between the pick and n, and compare with what is needed.

**What I say:** "If I pick `last` now, the numbers I can use, counting the pick itself, are `last` to n. That's n − last + 1 numbers. I need `need` of them. Setting both equal gives last = n − need + 1. I test it with the extremes: if k equals n, the first pick has to be 1, and n − n + 1 is 1. If one number is missing, any number up to n is fine, and n − 1 + 1 is n."

**Nuance:** a limit that is one too large only costs time. A limit that is one too small loses groups. With `n − need`, the input n = 4, k = 2 returns only 3 of the 6 groups.

#### Why can't a group appear twice?

**What they are testing:** the reason for the start value.

**How to reason:** ask in how many ways the program can build a given group.

**What I say:** "The program only builds increasing lists, because each call starts above the last pick. A set of k different numbers has exactly one increasing order. So there's one path to it."

**Nuance:** if every call started at 1, the program would also build `[2, 1]` and even `[1, 1]`. If I excluded used numbers but kept all orders, I'd get every group k! times.

### About complexity

#### How much does the limit really save?

**What they are testing:** whether you can judge an optimization, and not only name it.

**How to reason:** compare small k and large k. Where do the dead ends come from?

**What I say:** "It depends on k. For n = 20 and k = 2, it saves one call out of 211. For k = 18, it brings a million calls down to 1330. Dead ends are groups that ran out of numbers. With k close to n, almost every group does. In terms of bounds: without the limit I can only promise the sum of C(n, j) for j up to k. With it, I can promise k · C(n, k)."

**Nuance:** an alternative for large k is to choose the n − k numbers that are left out. That needs a second step to turn each answer around. The limit does the same job with less code.

#### Why do you copy the group? That costs k steps each time.

**What they are testing:** whether you understand references.

**How to reason:** follow the one list object through the program.

**What I say:** "There is only one `group` object. If I store it without a copy, the result contains the same object many times, and at the end it's empty. The copy is also not extra work, because each group in the output needs its own k numbers anyway."

**Nuance:** I tried it without the copy: n = 4, k = 2 returns six empty lists.

## 10. Follow-up questions the interviewer might ask

**"I only need the number of groups."**
Calculate C(n, k) as a product: start with 1, and for i = 1, …, k multiply by n − k + i and divide by i. Each division comes out even. O(k) time, O(1) memory. Use `long`, and watch for overflow with large n.

**"Choose k elements from an array instead of from 1 to n."**
Use the same search on the indices 0 to n − 1, and add `a[index]`. The limit becomes `n − need`, because the indices start at 0. Same complexity.

**"The array contains equal values, and equal groups should appear once."**
Sort the array. In the loop, skip a value that equals the one before it, unless it is the first one that this loop looks at. [[nc-combination-sum-ii|Combination Sum II]] explains this rule. O(n log n) for sorting, and at most the time of the search without repeats.

**"Only groups whose sum is s."**
Pass the missing amount along, and stop the loop when a number is larger than it. That is the idea of [[nc-combination-sum|Combination Sum]]. In the worst case it is as slow as before, but usually far fewer calls are made. O(k) auxiliary space.

**"The order matters: [1, 2] and [2, 1] are different."**
Then every call loops over all numbers and skips the used ones, as in [[nc-permutations|Permutations]]. There are n · (n − 1) · … · (n − k + 1) answers, k! times as many.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Building all orders and removing repeats with a set.** It is correct, but each group is built k! times. For k = 10 that is 3,628,800 times.
- **Believing that the start value alone gives O(k · C(n, k)).** Without the limit, n = 20, k = 20 makes 1,048,576 calls for one group.
- **Forgetting that k = n is allowed.** It is the best test for the limit.

### Implementation mistakes

Every result below comes from running the mistake.

> [!MISTAKE] Passing `start + 1` instead of `number + 1`
> For n = 4, k = 2 this gives nine lists: `[1, 2]`, `[1, 3]`, `[1, 4]`, `[2, 2]`, `[2, 3]`, `[2, 4]`, `[3, 2]`, `[3, 3]`, `[3, 4]`. The first three look right, because there `start` and `number` are equal.

> [!MISTAKE] The limit is one too small
> With `last = n − need`, n = 4, k = 2 gives `[1, 2]`, `[1, 3]`, `[2, 3]`. All groups with a 4 are missing. For k = n the result is empty.

- **Using k instead of `need` in the limit:** with `n − k + 1` in every call, n = 4, k = 3 returns nothing at all. The deeper calls stop too early.
- **Saving `group` without a copy:** n = 4, k = 2 gives six empty lists.
- **`group.remove(number)`:** this removes by index. For n = 4, k = 2 it ends in an `IndexOutOfBoundsException`.
- **Approach 1 with `mask < (1 << n) − 1`:** the last mask has all bits set. It is the only one for k = n. So n = 1, k = 1 returns nothing.

## 12. Pattern recognition

**The pattern:** choose a group without order. Build it in one fixed order, with a start value for the next pick. Stop as soon as the rest cannot fill the group.

**Signals in the problem statement:**

- "All possible combinations", and a note that the order does not matter.
- A fixed group size k.
- A small limit such as n ≤ 20.

**Related problems in this list:**

- [[nc-subsets|Subsets]]: the same search, but groups of every size are saved.
- [[nc-combination-sum|Combination Sum]]: the end is a sum instead of a size, and numbers may be used again.
- [[nc-combination-sum-ii|Combination Sum II]]: the input contains equal values.
- [[nc-permutations|Permutations]]: the order matters, so there is no start value.

**Takeaway:** two questions shape such a search. "In which single order do I write each group?" removes the repeats. "Can the rest still fill it?" removes the dead ends.

## 13. 60-second revision card

**Key insight:** write each group in increasing order. The next number is larger than the last one, and it must leave enough larger numbers to fill the group.

**Invariant:** the current group is increasing, all its numbers are below `start`, and it can be completed.

**Complexity:** O(k · C(n, k)) time, which is the size of the output. O(k) auxiliary space.

**Code skeleton:**

```java title="Combinations: start value and loop limit"
import java.util.ArrayList;
import java.util.List;

class Solution {
    public List<List<Integer>> combine(int n, int k) {
        List<List<Integer>> out = new ArrayList<>();
        go(n, k, 1, new ArrayList<>(), out);
        return out;
    }

    static void go(int n, int k, int start, List<Integer> cur, List<List<Integer>> out) {
        if (cur.size() == k) { out.add(new ArrayList<>(cur)); return; }
        int need = k - cur.size();
        for (int x = start; x <= n - need + 1; x++) {
            cur.add(x);
            go(n, k, x + 1, cur, out);
            cur.remove(cur.size() - 1);
        }
    }
}
```

**Main traps:**

- Call with `x + 1`, not with `start + 1`.
- The limit is `n − need + 1`, and `need` changes from level to level.
- Save a copy.
- Test k = n.

**What to say in one breath:** "I build every group from small to large, so each one is built once. A start value says which numbers are still allowed, and the loop stops at n minus need plus 1, because after that there aren't enough numbers left. At size k I save a copy, and after each call I remove the last number. Every call leads to an answer, so the time is k times n choose k."
