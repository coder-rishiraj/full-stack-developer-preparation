---
problemId: nc-subsets
title: Subsets
source: neetcode
sourceUrl: https://leetcode.com/problems/subsets/
difficulty: medium
patterns: [backtracking, recursion, bit-manipulation]
relatedLessons: [a9-subsets, a1-recursion, a9-combinations, a13-bitmasking]
companies: []
timeToSolve: 25
---

## 1. Problem restatement

You get an array `nums` of different integers. Return every group of elements that can be picked from it. A group may have any size: it can be empty, and it can be the whole array. Such a group is called a **subset**, and the list of all of them is called the **power set**.

The order inside a group does not matter, so `[1, 2]` and `[2, 1]` are the same subset. It must appear only once. The order of the groups in your answer does not matter either.

**Example 1**

- Input: `nums = [1, 2, 3]`
- Output: `[[], [1], [2], [1, 2], [3], [1, 3], [2, 3], [1, 2, 3]]`
- Why: one empty group, three groups of one element, three of two, and one of all three. That makes eight.

**Example 2**

- Input: `nums = [0]`
- Output: `[[], [0]]`
- Why: you can leave the 0 out or pick it.

**What the problem statement guarantees**

- `nums` has between 1 and 10 elements.
- Each value is between −10 and 10.
- All values are different.

## 2. Practice first: try it before reading on

If you have not solved this problem yet, stop here and try it. Everything below this section stays hidden until you ask for it.

**How to practise**

1. Set a timer for 25 minutes and talk out loud.
2. Write down all groups for `[1, 2]`, then for `[1, 2, 3]`, by hand. Watch in which order you write them, and how you make sure that none is missing.
3. Turn your own order into a program.
4. Before you run it, say how many groups `[1, 2, 3, 4]` has.

> [!HINT] Hint 1: a small nudge
> Look at your groups for `[1, 2]` and for `[1, 2, 3]`. Four of the eight do not contain the 3. What do the other four look like if you cover the 3 with your thumb?

> [!HINT] Hint 2: the kind of tool you need
> Every element is either in or out. So you make a chain of decisions, and you need every possible chain. A method that makes one decision and then calls itself for the rest can do that. This way of searching, with one shared list that you change and change back, is called backtracking.

> [!HINT] Hint 3: almost the whole plan
> Keep one list `current` and a position `start`. Save a copy of `current` first: it is a subset already. Then, for each position `i` from `start` on, add `nums[i]`, call the method again with `i + 1` as the new start, and remove `nums[i]` again.

**Check yourself before revealing the walkthrough**

- [ ] My answer for `[1, 2, 3]` has eight groups, and the empty one is among them
- [ ] No group appears twice, also not in a different order
- [ ] I can say why the number of groups doubles with each new element
- [ ] Changing one returned list afterwards does not change another one

## 3. Interview script: understand the problem (≈2 min)

**Me:** I return all subsets of the array. Does the empty one count?

**Interviewer:** Yes. The empty one and the full one.

**Me:** And `[1, 2]` and `[2, 1]` are the same subset, so I return only one of them?

**Interviewer:** Right. Which one is up to you.

**Me:** Does the outer list need an order, for example by size?

**Interviewer:** No, any order.

**Me:** All values are different, you said. So two different choices of positions can never look the same. That saves me from comparing groups. How long can the array be?

**Interviewer:** Up to 10.

**Me:** That's small, and I think I see why. Let me count for `[1, 2, 3]`. Without the 3, I have the groups of `[1, 2]`: `[]`, `[1]`, `[2]`, `[1, 2]`. With the 3, I have the same four again, each with a 3 added. So eight. Every element doubles the number, which gives 2^n groups. For n = 10 that is 1024.

**Interviewer:** So what is the best running time you can hope for?

**Me:** I have to write the answer down, at least. Each element is in half of the groups, so the groups contain n · 2^n / 2 numbers together: 5120 for n = 10. No program can be faster than writing that. So I'm not looking for a cleverer running time. I'm looking for a method that makes each group once and wastes little.

### Given constraints

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ n ≤ 10 | At most 2^10 = 1024 subsets with 5120 numbers in total. An exponential method is expected here. |
| −10 ≤ `nums[i]` ≤ 10 | The values are only copied, never added, so their size does not matter. Zero and negative values are ordinary elements. |
| All values are different | Different positions mean different subsets. No duplicate check is needed if each choice of positions is made once. |
| No subset may appear twice | `[1, 2]` and `[2, 1]` count as the same one, so I need a fixed order inside each subset. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| The empty subset belongs to the answer | The method must record something before it adds the first element. |
| Any order of the subsets, any order inside | I pick the order that is easiest to produce. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The returned lists must be independent of each other | The caller may change one of them. So I store copies, never the list I'm still working on. |
| The input array should stay as it is | No approach needs to change it. |

### Edge cases I will keep in mind

- One element, `[7]`: two subsets.
- Zero and negative values, `[0, -1]`.
- Values that are not sorted, `[3, 1, 2]`.
- The largest input, n = 10: 1024 subsets.

## 4. Think out loud: from first idea to best solution

> "My first idea is to pick elements one after another in every possible way and throw away repeats. It works, but the same group comes up again and again in different orders. So I fix an order. Growing the list element by element does that. Counting in binary does it too, without needing the earlier subsets. Then I look at the decisions as a tree, which leads to backtracking. In big-O, the last four are the same, because the output is the bottleneck. They differ in memory, in how many steps are wasted, and in how easily I can adapt them."

### Approach 1: Pick in every order, throw away repeats (too slow)

This rung is correct. But for n = 10 it makes 9,864,101 calls to find 1024 subsets.

#### What I say out loud

> "From the current group, I can add any element that isn't in it yet. I try all of them, one after another, and go on from there. I reach the same group in several orders, so I sort a copy and put it into a set. The set drops the repeats. It's wasteful, but I'm sure that it misses nothing."

#### Intuition

Start with an empty bag. Take any element, then any other, and so on. Whatever is in the bag at any moment is a subset.

The trouble is that a bag has no order, but the picking does. `[1, 2]` is reached as "1, then 2" and as "2, then 1". Here are all calls for `[1, 2, 3]`:

```text
[]
  [1]
    [1, 2]
      [1, 2, 3]
    [1, 3]
      [1, 3, 2]     repeat of [1, 2, 3]
  [2]
    [2, 1]          repeat of [1, 2]
      [2, 1, 3]     repeat of [1, 2, 3]
    [2, 3]
      [2, 3, 1]     repeat of [1, 2, 3]
  [3]
    [3, 1]          repeat of [1, 3]
      [3, 1, 2]     repeat of [1, 2, 3]
    [3, 2]          repeat of [2, 3]
      [3, 2, 1]     repeat of [1, 2, 3]
```

16 calls, 8 repeats. Each line that is indented more is a call made by the line above it. All repeats have one thing in common: somewhere a later element was picked before an earlier one.

#### Algorithm

1. `pickAnyOrder(current)`: sort a copy of `current` and add it to the set `found`.
2. For each element that is not in `current`: add it, call `pickAnyOrder` again, and remove it.
3. Start with an empty list. Return the contents of the set.

#### Why it is correct

- **Only valid subsets:** `current` holds different elements of `nums`, because an element that is already in is skipped.
- **None is missing:** any subset can be picked by taking its elements one after another. The method tries every such sequence.
- **None twice:** sorting makes all orders of one subset equal, and a set keeps equal lists once.

#### Dry run

`nums = [1, 2, 3]`. The first calls, in the order in which they happen:

| Call | `current` on entry | Sorted copy | In the set already? | Set size after |
|---|---|---|---|---|
| 1 | `[]` | `[]` | no | 1 |
| 2 | `[1]` | `[1]` | no | 2 |
| 3 | `[1, 2]` | `[1, 2]` | no | 3 |
| 4 | `[1, 2, 3]` | `[1, 2, 3]` | no | 4 |
| 5 | `[1, 3]` | `[1, 3]` | no | 5 |
| 6 | `[1, 3, 2]` | `[1, 2, 3]` | yes | 5 |
| 7 | `[2]` | `[2]` | no | 6 |
| 8 | `[2, 1]` | `[1, 2]` | yes | 6 |

Between call 4 and call 5, the 3 and then the 2 are removed again, so that `[1]` can go on with the 3. After all 16 calls the set has 8 lists.

#### Java code

```java title="Approach 1: pick in every order, throw away repeats (only for small arrays)"
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

class Solution {
    public List<List<Integer>> subsets(int[] nums) {
        Set<List<Integer>> found = new LinkedHashSet<>();
        pickAnyOrder(nums, new ArrayList<>(), found);
        return new ArrayList<>(found);
    }

    private static void pickAnyOrder(int[] nums, List<Integer> current, Set<List<Integer>> found) {
        List<Integer> sorted = new ArrayList<>(current);
        Collections.sort(sorted);                // [2, 1] and [1, 2] become the same list
        found.add(sorted);                       // the set ignores a list it already has
        for (int x : nums) {
            if (current.contains(x)) {
                continue;                        // already picked
            }
            current.add(x);
            pickAnyOrder(nums, current, found);
            current.remove(current.size() - 1);  // undo the pick
        }
    }
}
```

#### Time complexity

**O(n² · n!) expected**, where n is the length of `nums`. There is one call for each ordered way to pick k elements, for every k. Together that is less than 3 · n! calls: 9,864,101 for n = 10. Each call sorts a copy of at most n elements and asks `contains` for n elements, which costs up to n steps each. So a call costs O(n²).

"Expected" is about the set: a lookup hashes the list in O(n), assuming that hash codes spread well. If all lists fell into one bucket, a lookup could compare with up to 2^n lists, which gives O(n · 2^n · n!) in the worst case.

With about 10^7 calls and dozens of steps in each, this is roughly 10^9 steps, or some ten seconds by the rough guide of 10^8 simple operations per second.

#### Space complexity

**O(n²) auxiliary space**: at most n + 1 calls wait at the same time, and each of them still holds its own sorted copy of up to n numbers. The set holds the output, which is not counted as auxiliary space.

#### The bridge to the next approach

> "All repeats come from the order of picking. I don't care about that order, so I should fix it. What if I go through the elements once, from left to right, and settle each one for good before I look at the next? When I look at the 3, I already have all subsets of 1 and 2. Each of them can stay as it is, or get the 3. That creates every subset exactly once, and I need no set."

### Approach 2: Grow the list, one element at a time

#### What I say out loud

> "I start with a list that contains only the empty subset. For each element, I go through all subsets I have so far, copy each one, and add the element to the copy. So the list doubles in every round. After the last element it holds all subsets."

#### Intuition

This is what I did by hand in the interview. The subsets of `[1, 2, 3]` are the subsets of `[1, 2]`, and the same ones again with a 3.

```text
start      [ ]

add 1      [ ]                    kept
           [1]                    copy + 1

add 2      [ ]   [1]              kept
           [2]   [1,2]            copies + 2

add 3      [ ]   [1]  [2]  [1,2]      kept
           [3]  [1,3] [2,3] [1,2,3]   copies + 3
```

Read each block from top to bottom: the lower row is the upper row with one element added. So the number doubles each time: 1, 2, 4, 8.

#### Algorithm

1. `result` = a list that contains one empty list.
2. For each `x` in `nums`: remember the current `size` of `result`. For each of the first `size` lists, add a copy with `x` to the end.
3. Return `result`.

#### Why it is correct

**Invariant:** after round k, `result` holds every subset of the first k elements exactly once.

- At the start, k = 0, and the empty list is the only subset of nothing.
- A subset of the first k elements either lacks element k, and then it was in the list before. Or it contains element k. Without that element it is a subset from the round before, and its copy was added.
- No list appears twice: the new ones contain element k, the old ones don't. And two new ones differ because the lists they were copied from differ.

#### Dry run

`nums = [1, 2, 3]`

| x | `size` | Copies added | `result` after the round |
|---|---|---|---|
| 1 | 1 | `[1]` | `[], [1]` |
| 2 | 2 | `[2]`, `[1, 2]` | `[], [1], [2], [1, 2]` |
| 3 | 4 | `[3]`, `[1, 3]`, `[2, 3]`, `[1, 2, 3]` | `[], [1], [2], [1, 2], [3], [1, 3], [2, 3], [1, 2, 3]` |

#### Java code

```java title="Approach 2: grow the list, one element at a time"
import java.util.ArrayList;
import java.util.List;

class Solution {
    public List<List<Integer>> subsets(int[] nums) {
        List<List<Integer>> result = new ArrayList<>();
        result.add(new ArrayList<>());           // the only subset of nothing
        for (int x : nums) {
            int size = result.size();            // fixed now, because the list grows below
            for (int i = 0; i < size; i++) {
                List<Integer> bigger = new ArrayList<>(result.get(i));
                bigger.add(x);
                result.add(bigger);
            }
        }
        return result;
    }
}
```

#### Time complexity

**O(n · 2^n)**. The rounds create 1 + 2 + 4 + … + 2^(n−1) = 2^n − 1 copies. A copy costs its length, at most n. Exactly, the copies contain n · 2^(n−1) numbers: 5120 for n = 10. That is far below a millisecond's worth of work by the rough guide.

It is also the best possible order of growth, because the output has 2^n lists with n · 2^(n−1) numbers in total. The output is a **lower bound** for every solution.

#### Space complexity

**O(1) auxiliary space**. Every list that is created belongs to the answer. The answer itself has O(n · 2^n) numbers and is not counted.

#### The bridge to the next approach

> "This is optimal, and it's short. Its one weakness: to build the later subsets, it needs the earlier ones in memory. If someone only wants to look at each subset once, or wants subset number 700, I still have to build all the others first. Can I make one subset without the rest? A subset is n answers to yes-or-no questions. A row of n yes-or-no answers is a binary number with n digits. So I could count."

### Approach 3: Count in binary

#### What I say out loud

> "Each number from 0 to 2^n − 1 has n binary digits. I read digit i as 'is `nums[i]` in?'. So every number describes one subset, and different numbers describe different subsets. I count through all of them and read off the subsets."

#### Intuition

A number used as a row of switches is called a **bitmask**. (See [[a13-bitmasking|Bitmasking]].) Bit 0 is the rightmost digit and belongs to `nums[0]`.

```text
mask      bit 2  bit 1  bit 0
           "3"    "2"    "1"
  5         1      0      1       subset [1, 3]
  6         1      1      0       subset [2, 3]
```

`mask >> i` moves bit i to the right end, and `& 1` cuts off everything else.

#### Algorithm

1. For each `mask` from 0 to 2^n − 1: start an empty `subset`.
2. For each `i` from 0 to n − 1: if bit i of `mask` is 1, add `nums[i]`.
3. Add `subset` to the result.

#### Why it is correct

- **None is missing:** take any subset. Write a 1 for each position in it and a 0 for the others. That is a number between 0 and 2^n − 1, so the loop visits it.
- **None twice:** two different numbers differ in some bit i. So one subset contains `nums[i]` and the other does not. This uses that all values are different.

#### Dry run

`nums = [1, 2, 3]`

| `mask` | Bits 2, 1, 0 | `subset` |
|---|---|---|
| 0 | 000 | `[]` |
| 1 | 001 | `[1]` |
| 2 | 010 | `[2]` |
| 3 | 011 | `[1, 2]` |
| 4 | 100 | `[3]` |
| 5 | 101 | `[1, 3]` |
| 6 | 110 | `[2, 3]` |
| 7 | 111 | `[1, 2, 3]` |

The order is the same as in Approach 2. That makes sense: the masks 4 to 7 are the masks 0 to 3 with bit 2 added.

#### Java code

```java title="Approach 3: count in binary"
import java.util.ArrayList;
import java.util.List;

class Solution {
    public List<List<Integer>> subsets(int[] nums) {
        int n = nums.length;
        List<List<Integer>> result = new ArrayList<>(1 << n);
        for (int mask = 0; mask < (1 << n); mask++) {
            List<Integer> subset = new ArrayList<>();
            for (int i = 0; i < n; i++) {
                if ((mask >> i & 1) == 1) {      // bit i is 1: nums[i] is in
                    subset.add(nums[i]);
                }
            }
            result.add(subset);
        }
        return result;
    }
}
```

#### Time complexity

**O(n · 2^n)**: 2^n masks with n bit checks each. For n = 10 that is 10,240 checks. Half of them find a 0 and add nothing.

`1 << n` fits in an `int` for n ≤ 30. Long before that limit, the output no longer fits in memory.

#### Space complexity

**O(1) auxiliary space** besides the output. If the caller only looks at each subset and lets it go, the whole program needs only O(n) memory. Approach 2 cannot do that.

#### The bridge to the next approach

> "It looks finished, but each subset starts from zero. Masks 6 and 7 both contain 2 and 3, and I collect them again each time. Also, the loop can't stop early. If the question were 'all subsets with sum at most 5', I would still build every one and check it at the end. Both would get better if subsets with the same beginning shared the work for it. So I make the yes-or-no decisions one after another and branch at each one. That's a tree of decisions."

### Approach 4: Take or skip each element (backtracking)

#### What I say out loud

> "I go through the elements. For each one, I first take it and solve the rest, then I skip it and solve the rest. When all elements are decided, my current list is one subset, and I save a copy. I use one shared list, so after the first branch I have to remove the element again."

#### Intuition

This is [[a1-recursion|recursion]] with two calls: one for "take" and one for "skip". The method that adds an element, explores, and then takes the element back is called **backtracking**.

```text
i = 0       i = 1       i = 2       i = 3: save

            take 2      take 3      [1, 2, 3]
take 1      [1, 2]      skip 3      [1, 2]
[1]
            skip 2      take 3      [1, 3]
            [1]         skip 3      [1]

            take 2      take 3      [2, 3]
skip 1      [2]         skip 3      [2]
[]
            skip 2      take 3      [3]
            []          skip 3      []
```

Read it from left to right. Every path makes three decisions and ends in a different subset. The decision "take 1" is made once and shared by the four subsets at the top.

#### Algorithm

1. `decide(i, current)`: if `i` is n, save a copy of `current` and return.
2. Add `nums[i]` to `current` and call `decide(i + 1)`.
3. Remove `nums[i]` and call `decide(i + 1)`.

#### Why it is correct

**Invariant:** when `decide(i)` starts, `current` holds exactly the taken elements among the first i.

- Both branches keep that true. The removal in step 3 restores the list, because every call leaves `current` as it found it.
- Every subset is a chain of n decisions, and the tree contains every chain once. So each subset is saved once.

#### Dry run

`nums = [1, 2, 3]`. The first half of the run, where element 1 is taken:

| Step | What happens | `current` after | Saved |
|---|---|---|---|
| 1 | `i = 0`: take 1 | `[1]` | |
| 2 | `i = 1`: take 2 | `[1, 2]` | |
| 3 | `i = 2`: take 3 | `[1, 2, 3]` | |
| 4 | `i = 3`: all decided | `[1, 2, 3]` | `[1, 2, 3]` |
| 5 | back at `i = 2`: undo 3, skip it | `[1, 2]` | |
| 6 | `i = 3`: all decided | `[1, 2]` | `[1, 2]` |
| 7 | back at `i = 1`: undo 2, skip it | `[1]` | |
| 8 | `i = 2`: take 3 | `[1, 3]` | |
| 9 | `i = 3`: all decided | `[1, 3]` | `[1, 3]` |
| 10 | back at `i = 2`: undo 3, skip it | `[1]` | |
| 11 | `i = 3`: all decided | `[1]` | `[1]` |
| 12 | back at `i = 0`: undo 1, skip it | `[]` | |

The second half repeats this without the 1 and saves `[2, 3]`, `[2]`, `[3]`, `[]`.

#### Java code

```java title="Approach 4: take or skip each element"
import java.util.ArrayList;
import java.util.List;

class Solution {
    public List<List<Integer>> subsets(int[] nums) {
        List<List<Integer>> result = new ArrayList<>();
        decide(nums, 0, new ArrayList<>(), result);
        return result;
    }

    /** nums[0..i-1] are decided, and current holds the ones that are in. */
    private static void decide(int[] nums, int i, List<Integer> current, List<List<Integer>> result) {
        if (i == nums.length) {
            result.add(new ArrayList<>(current));   // a copy: current keeps changing
            return;
        }
        current.add(nums[i]);                    // take nums[i]
        decide(nums, i + 1, current, result);
        current.remove(current.size() - 1);      // undo
        decide(nums, i + 1, current, result);    // skip nums[i]
    }
}
```

#### Time complexity

**O(n · 2^n)**. The tree has 1 + 2 + 4 + … + 2^n = 2^(n+1) − 1 calls: 15 for n = 3, and 2047 for n = 10. Of these, 2^n are the ends, and each copies a list of at most n elements.

#### Space complexity

**O(n) auxiliary space**: `current` holds at most n elements, and at most n + 1 calls wait at the same time, 11 for n = 10. The saved copies are the output.

#### The bridge to the next approach

> "2047 calls for 1024 subsets. The calls in the middle of the tree save nothing. And a 'skip' call changes nothing: it only passes the same list on. The subset `[]` goes through three skips before it is saved. What if I ask a different question? Not 'is this element in?', but 'which element comes next?'. Then every call adds an element, so every call has a new subset in its hands."

### Approach 5: Choose the next element (recommended)

#### What I say out loud

> "Whatever is in `current` is a valid subset, so I save a copy at the start of every call. Then I choose which element to add next. To avoid `[2, 1]` after `[1, 2]`, I only choose elements to the right of the last one. So each call gets a start position, loops from there, adds one element, calls itself with the position after it, and removes the element."

#### Intuition

Go back to the tree of Approach 1. All repeats had a later element picked before an earlier one. Forbid that, and only the first line for each subset is left:

```mermaid title="The calls for [1, 2, 3]: one call per subset"
flowchart TD
    R["[ ] start 0"] --> A["[1] start 1"]
    R --> B["[2] start 2"]
    R --> C["[3] start 3"]
    A --> D["[1, 2] start 2"]
    A --> E["[1, 3] start 3"]
    D --> F["[1, 2, 3] start 3"]
    B --> G["[2, 3] start 3"]
```

Eight boxes, eight subsets. Notice that `[2]` has no arrow to a box with 1. Its start is 2, so the loop never looks back. A call with start 3 has nothing left to choose and returns at once.

#### Algorithm

1. `extend(start, current)`: save a copy of `current`.
2. For each `i` from `start` to n − 1: add `nums[i]`, call `extend(i + 1)`, and remove `nums[i]`.
3. Begin with `extend(0, [])`.

#### Why it is correct

**Invariant:** when `extend(start)` begins, `current` holds elements from positions below `start`, in the order of the array.

- **Only valid subsets:** each position is used at most once, because the next start is behind it.
- **None is missing:** take any subset and list its elements in array order. The first call can choose the first of them, the next call the second one, and so on. Each is to the right of the one before, so the loop reaches it.
- **None twice:** there is only one way to list a subset in array order. So there is only one path to it, and each call saves once.
- **The undo works:** a call removes exactly what it added, so the loop always goes on with the same `current`.

**The 20-second version to say to the interviewer:**

> "I build each subset in array order. Each call saves the current subset, then tries every later element as the next one. Because it never looks back, a subset can be reached in only one way, so there are no duplicates. And every subset has an array order, so none is missing. That's one call per subset, 2^n calls, and each copies up to n numbers: O(n · 2^n), which is the size of the output."

#### Dry run

`nums = [1, 2, 3]`

| Call | `start` | `current`, saved on entry | What happens next |
|---|---|---|---|
| 1 | 0 | `[]` | add 1 |
| 2 | 1 | `[1]` | add 2 |
| 3 | 2 | `[1, 2]` | add 3 |
| 4 | 3 | `[1, 2, 3]` | loop is empty. Return, undo 3, then undo 2: `[1]` |
| 5 | 3 | `[1, 3]` | loop is empty. Return, undo 3, then undo 1: `[]` |
| 6 | 2 | `[2]` | add 3 |
| 7 | 3 | `[2, 3]` | loop is empty. Return, undo 3, then undo 2: `[]` |
| 8 | 3 | `[3]` | loop is empty. Return, undo 3: `[]`, finished |

Result: `[[], [1], [1, 2], [1, 2, 3], [1, 3], [2], [2, 3], [3]]`. At call 5, the element 3 comes right after the 1, because call 2's loop has moved on from the 2.

#### Java code

```java title="Approach 5: choose the next element (recommended)"
import java.util.ArrayList;
import java.util.List;

class Solution {
    public List<List<Integer>> subsets(int[] nums) {
        List<List<Integer>> result = new ArrayList<>();
        extend(nums, 0, new ArrayList<>(), result);
        return result;
    }

    /** Records current, then every way to extend it with elements from nums[start..]. */
    private static void extend(int[] nums, int start, List<Integer> current, List<List<Integer>> result) {
        result.add(new ArrayList<>(current));    // a copy: current keeps changing
        for (int i = start; i < nums.length; i++) {
            current.add(nums[i]);                // choose the next element
            extend(nums, i + 1, current, result);   // only later positions from here on
            current.remove(current.size() - 1);  // undo the choice
        }
    }
}
```

#### Time complexity

**O(n · 2^n)**. There is one call per subset: 2^n calls, 1024 for n = 10. All loops together run 2^n − 1 times, because each round makes one call. The copies cost n · 2^(n−1) = 5120 numbers for n = 10.

So the gain over Approach 4 is half of the calls, not a better order of growth. Nothing could be better in order of growth, since the output itself has that size.

#### Space complexity

**O(n) auxiliary space**: `current`, and at most n + 1 nested calls. For n = 10 the depth is 11. The output of 2^n lists is not counted.

## 5. Comparison table

n = length of `nums`. Only Approach 1 uses hashing, so only there do the two time columns differ. The output of O(n · 2^n) numbers is not part of the last column.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Pick in every order, throw away repeats | O(n² · n!) | O(n · 2^n · n!) | O(n²) |
| 2. Grow the list | O(n · 2^n) | O(n · 2^n) | O(1) |
| 3. Count in binary | O(n · 2^n) | O(n · 2^n) | O(1) |
| 4. Take or skip | O(n · 2^n) | O(n · 2^n) | O(n) |
| 5. Choose the next element | O(n · 2^n) | O(n · 2^n) | O(n) |

What the code really does for n = 10:

| Approach | Counted work |
|---|---|
| 1 | 9,864,101 calls |
| 2 | 1023 copies |
| 3 | 10,240 bit checks |
| 4 | 2047 calls |
| 5 | 1024 calls |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Pick in every order | Needs no idea about avoiding repeats | Factorial number of calls | Only to see where the repeats come from |
| 2. Grow the list | Shortest code, no recursion | Needs all earlier subsets in memory; cannot cut branches | If the task is exactly this one |
| 3. Count in binary | Any single subset from its number; needs no list of the others | Starts each subset from zero; cannot cut branches | To visit subsets one at a time, or if subsets are used as numbers |
| 4. Take or skip | One clear decision per level; easy to argue about | Twice as many calls; saves only at the end of each path | If "in or out" fits the question, such as splitting into two groups |
| 5. Choose the next element | One call per subset; the template for combinations and sums | You must explain `start` | The answer |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 5. It is short, it wastes nothing, and it changes into the solution of most follow-ups with one extra line. Approach 4 is an equally good answer. Choose the one that you can explain without hesitating.

**Is it optimal?** Yes, in order of growth. The answer has 2^n lists with n · 2^(n−1) numbers, and every program must write them.

**When another one is better in practice:** if nobody asks for variations, Approach 2 is the easiest to get right. If the subsets are only looked at and not kept, Approach 3 needs almost no memory.

**When to stop:** right after the first O(n · 2^n) solution. Do not present all of them as improvements of each other. Say once that the output is the lower bound, then use the time for the trace and the follow-ups.

## 7. Interview script: code it and test it

### What I say while coding

> "The public method creates the result list and starts the helper with position 0 and an empty list."

> "First line of the helper: save `current`. It has to be a copy. There is only one `current` in the whole run, and it changes all the time."

> "Then the loop from `start`. Add the element, call the helper, remove the element. The add and the remove stand around the call like brackets."

> "The recursive call gets `i + 1`, not `start + 1`. The next element has to come after the one I chose in this round."

> "There's no explicit base case. When `start` is n, the loop doesn't run and the call returns."

> "For the removal I use the last index. `current.remove(nums[i])` would treat the value as an index."

### Testing out loud

**Normal case:** `[1, 2, 3]`. The path goes `[]`, `[1]`, `[1, 2]`, `[1, 2, 3]`, then back to `[1]` and on to `[1, 3]`, then `[2]`, `[2, 3]`, `[3]`. Eight different subsets. Correct.

**One element:** `[7]`. The first call saves `[]`, adds 7, and calls with start 1. That call saves `[7]` and returns. The result is `[[], [7]]`. Correct.

**Zero and a negative value:** `[0, -1]`. The calls save `[]`, `[0]`, `[0, -1]`, `[-1]`. The values play no role. Correct.

**Not sorted:** `[3, 1, 2]`. The result is `[[], [3], [3, 1], [3, 1, 2], [3, 2], [1], [1, 2], [2]]`. Eight subsets, each in array order. The code compares positions, not values, so it needs no sorting. Correct.

**Largest input:** n = 10. 1024 calls, at most 11 of them nested, and 1024 lists. Correct.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 2–3 min | Empty subset, order, different values |
| Example by hand | 3 min | Eight subsets of `[1, 2, 3]`, and why the number doubles |
| Output size | 1–2 min | n · 2^n as a lower bound |
| Choose a method | 3–4 min | The tree with "which element comes next?" |
| Code | 5 min | About ten lines |
| Trace | 4–5 min | `[1, 2, 3]` with the undo steps |
| Follow-ups | the rest, about 20 min | Duplicates, fixed size, target sum |

**Where the time should go:** the tree. If you draw the eight boxes and say what a call means, the code follows line by line. This problem is often only the start, and the follow-ups build on the same drawing.

**If you get stuck:**

1. Write the groups for `[1, 2]` and `[1, 2, 3]` below each other. Mark the ones that contain the 3.
2. If recursion confuses you, code Approach 2. It is a complete, optimal answer with two loops.
3. If you see repeats in your output, look for a place where your code can pick an earlier element after a later one.
4. If all lists in your output are empty, you saved the working list and not a copy.

## 9. Interviewer challenges

### About correctness

#### Why do you save `new ArrayList<>(current)` and not `current`?

**What they are testing:** whether you know that a Java variable holds a reference, not the list.

**How to reason:** ask how many list objects exist during the run. There is one `current`. Every call changes it.

**What I say:** "There is only one `current` in the whole run. If I add it to the result, I add the same object eight times. At the end of the run everything has been removed from it. So the answer for `[1, 2, 3]` would be eight empty lists. The copy freezes the state of this moment."

**Nuance:** you could also give every call its own new list. Then there is nothing to undo, and the call can save its list directly. Here that costs the same number of copies, one per subset. In a search that saves only a few of its states, copying on every call would be a waste.

#### How do you know that no subset appears twice, without a set?

**What they are testing:** whether you can argue from the structure of the search.

**How to reason:** find the property that every path has. Positions only increase.

**What I say:** "Each path picks positions in increasing order. A subset has only one increasing order, so there's one path to it. Each call saves once. And since the values are all different, two different sets of positions can't look the same."

**Nuance:** the last sentence uses the guarantee from the statement. For `[1, 2, 2]` this code returns `[1, 2]` twice and `[2]` twice. That is the next problem, [[nc-subsets-ii|Subsets II]].

### About complexity

#### Why n · 2^n and not 2^n?

**What they are testing:** whether you count the cost of a copy.

**How to reason:** separate the number of calls from the work per call.

**What I say:** "There are 2^n calls, but each copies its list. Each element is in half of the subsets, so the copies have n · 2^n / 2 numbers in total. For n = 10 that's 5120 numbers in 1024 lists. The recursion itself, without copying, is only 2^n."

**Nuance:** if the task is to count or to test subsets without storing them, the copy disappears, and Approach 5 really runs in O(2^n). Approach 3 would still need n checks per mask.

#### Is the result list part of your space complexity?

**What they are testing:** whether you separate the output from the memory that your method needs.

**How to reason:** name both parts, and say which convention you use.

**What I say:** "The result has n · 2^(n−1) numbers. Any solution needs that, so I don't count it as auxiliary space. Mine is O(n): one working list and a call stack of depth n + 1."

**Nuance:** in a real system the output is what fills the memory. With n = 25 there are more than 33 million lists. Then you would hand out one subset at a time and store none.

### About the design

#### Would you use recursion or a loop in real code?

**What they are testing:** judgment, not loyalty to one style.

**How to reason:** compare what changes easily and what can fail.

**What I say:** "For this exact task I'd take the version that grows the list: two loops, nothing to undo. As soon as there's a condition, such as a sum limit, I'd take the recursion, because it can stop as soon as a partial subset is too large. The stack isn't a risk here. The depth is only n + 1."

**Nuance:** any n for which 2^n subsets can be listed is small, so the recursion depth is never the problem in this family.

## 10. Follow-up questions the interviewer might ask

**"What if the array can contain duplicates?"**
Sort it, and in the loop skip a value that equals the one before it in the same loop. Then no subset is built twice. O(n · 2^n) time in the worst case, O(n) auxiliary space besides the output. See [[nc-subsets-ii|Subsets II]].

**"Return only the subsets with exactly k elements."**
Save only when `current` has k elements, and return there. Also stop the loop when too few elements are left to reach k. That gives O(k · C(n, k)) numbers of output, with O(k) auxiliary space. See [[nc-combinations|Combinations]].

**"Return only the subsets whose sum is a target."**
Pass the remaining sum along and save when it is 0. If all numbers are positive, sort them and leave the loop as soon as the next one is too large. The worst case stays exponential, O(n · 2^n), with O(n) auxiliary space. See [[nc-combination-sum-ii|Combination Sum II]].

**"Give me the subsets one at a time, without storing them."**
Keep a counter as in Approach 3. Each request turns the next number into a subset: O(n) time per subset, O(1) memory for the state. It also lets you start at any number.

**"List them so that neighbours differ in one element."**
Use the numbers `i ^ (i >> 1)` as masks. Neighbours differ in one bit, so you add or remove one element per step. O(1) change per step, plus the cost of writing the subset. See [[cses-gray-code|Gray Code]].

**"Return a random subset."**
Toss a coin for each element. Every subset has the probability 1 / 2^n. O(n) time and memory for the answer, and no listing at all.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Looking for an algorithm that beats 2^n.** The output has 2^n lists. Say so, and stop searching.
- **Forgetting the empty subset.** Counting from mask 1, or saving only inside the loop, gives seven lists for `[1, 2, 3]`.
- **Removing repeats with a set, when they need not arise.** With a set you still pay for making them: 9,864,101 calls and not 1024 for n = 10.
- **Calling Approach 5 "O(2^n)".** The copies cost a factor of n.

### Implementation mistakes

Every result below comes from running the mistake.

> [!MISTAKE] Saving the working list
> With `result.add(current)`, the answer for `[1, 2, 3]` is `[[], [], [], [], [], [], [], []]`. All eight entries are the same list, and it is empty at the end.

> [!MISTAKE] Calling with `start + 1` and not `i + 1`
> For `[1, 2]` the result is `[[], [1], [1, 2], [2], [2, 2]]`: the 2 can be picked after itself. For `[1, 2, 3]` there are 16 lists.

> [!MISTAKE] Forgetting the undo
> Without the removal, `[1, 2]` gives `[[], [1], [1, 2], [1, 2, 2]]`. The 2 of the first branch is still in the list when the loop tries the 2 again.

- **`current.remove(nums[i])`:** for an `int`, `remove` takes an index. `[1, 2, 3]` ends with `Index 3 out of bounds for length 3`. And `[0]` works by luck, because index 0 is the right one.
- **Growing the list with `i < result.size()`:** the bound moves away while you add, and the program runs until the memory is full. A for-each loop over `result` ends with a `ConcurrentModificationException`.
- **In Approach 4, stopping at `i == nums.length - 1`:** `[1, 2, 3]` gives only `[[1, 2], [1], [2], []]`. The last element is never decided.

## 12. Pattern recognition

**The pattern:** backtracking over subsets. Build a candidate step by step in one shared list, and undo each step after exploring it. A start position keeps the picks in order.

**Signals in the problem statement:**

- "All possible subsets", "all groups", "every selection".
- The order inside an answer does not matter.
- n is small, around 10 to 20.
- "The solution set must not contain duplicates."

**Related problems in this list:**

- [[nc-subsets-ii|Subsets II]]: the same loop with a rule for equal values.
- [[nc-combinations|Combinations]]: the same tree, cut at depth k.
- [[nc-combination-sum|Combination Sum]]: the same loop with a remaining sum, where an element may be used again.
- [[nc-permutations|Permutations]]: here the order does matter, so there is no start position.
- [[cses-apple-division|Apple Division]]: take or skip, but only the best result counts and nothing is stored.

**Takeaway:** when order does not matter, force one order on the picks. "Only look to the right" replaces every check for duplicates.

## 13. 60-second revision card

**Key insight:** every state of the working list is a subset. Add only elements to the right of the last one, and each subset is reached exactly once.

**Invariant:** when a call starts, `current` holds elements from positions before `start`, in array order.

**Complexity:** O(n · 2^n) time, which is the size of the output. O(n) auxiliary space.

**Code skeleton:**

```java title="Subsets: save, then choose the next element"
import java.util.ArrayList;
import java.util.List;

class Solution {
    public List<List<Integer>> subsets(int[] nums) {
        List<List<Integer>> result = new ArrayList<>();
        extend(nums, 0, new ArrayList<>(), result);
        return result;
    }

    static void extend(int[] nums, int start, List<Integer> current, List<List<Integer>> result) {
        result.add(new ArrayList<>(current));
        for (int i = start; i < nums.length; i++) {
            current.add(nums[i]);
            extend(nums, i + 1, current, result);
            current.remove(current.size() - 1);
        }
    }
}
```

**Main traps:**

- Save a copy, not `current`.
- Call with `i + 1`, not `start + 1`.
- Undo after the call, with the last index.
- The empty subset belongs to the answer.

**What to say in one breath:** "Each call saves a copy of the current subset and then tries every later element as the next one, with an undo after each try. Since positions only increase, each subset is built once. That's 2^n calls and O(n · 2^n) for the copies, which is the size of the output, so it can't be better."
