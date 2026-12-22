---
problemId: nc-permutations-ii
title: Permutations II
source: neetcode
sourceUrl: https://leetcode.com/problems/permutations-ii/
difficulty: medium
patterns: [backtracking, recursion, hashing, sorting]
relatedLessons: [a9-permutations, a9-subsets, a1-recursion, a2-frequency-counting]
companies: []
timeToSolve: 30
---

## 1. Problem restatement

You get a list of integers in which values may occur several times. Return every different way to put all of them in a row. Two rows count as the same if they show the same value in every place. It does not matter which of two equal numbers stands where.

**Example 1**

- Input: `nums = [1, 1, 2]`
- Output: `[[1, 1, 2], [1, 2, 1], [2, 1, 1]]`
- Why: the 2 can stand in three places, and the two 1s fill the rest. Exchanging the 1s changes nothing that you can see.

**Example 2**

- Input: `nums = [1, 2, 3]`
- Output: `[[1, 2, 3], [1, 3, 2], [2, 1, 3], [2, 3, 1], [3, 1, 2], [3, 2, 1]]`
- Why: nothing repeats here, so all 3 · 2 · 1 = 6 rows are different.

**What the problem statement guarantees**

- There are between 1 and 8 numbers.
- Every number lies between −10 and 10.
- Values may repeat.
- The rows may be returned in any order, but each only once.

## 2. Practice first: try it before reading on

If you have not solved this problem yet, stop here and try it. If you know the version without repeated values, start from there. Everything below this section stays hidden until you ask for it.

**How to practise**

1. Set a timer for 30 minutes and talk out loud.
2. Write all rows for `[1, 1, 2, 2]` by hand. There are 6.
3. Watch yourself: how do you avoid writing a row twice?
4. Write the code. Test it with `[1, 1, 2]`, and also with `[1, 2, 1]`.
5. Then ask: what does my code do for eight equal numbers? There is only one row to find.

> [!HINT] Hint 1: a small nudge
> Mark the two 1s in `[1, 1, 2]` with different colours and write all six rows. Which pairs look the same without the colours? At which place did you make the choice that led to the repeat?

> [!HINT] Hint 2: the kind of tool you need
> Fill the row place by place, and take each choice back before the next one. The new rule: at one place, a value may be tried only once, no matter how many copies of it are free.

> [!HINT] Hint 3: almost the whole plan
> Write down the different values and how many copies of each you have. For each place, go through the different values. If a copy is left, use it, fill the rest, and give it back. Equal numbers are never told apart, so a row cannot come twice.

**Check yourself before revealing the walkthrough**

- [ ] `[1, 1, 2]` gives 3 rows, and so does `[1, 2, 1]`
- [ ] `[2, 2, 2]` gives one row
- [ ] I can explain why no row comes twice, without pointing at a set
- [ ] I can compute the number of rows without listing them

## 3. Interview script: understand the problem (≈3 min)

**Me:** I return all orders of the numbers, and equal rows only once. By "equal" you mean the values, not the positions they came from?

**Interviewer:** The values.

**Me:** So for `[1, 1, 2]` there are 3 rows and not 6. Is the input sorted? In your example the equal numbers stand side by side.

**Interviewer:** Don't rely on that.

**Me:** Good to know. `[1, 2, 1]` must give the same three rows. How many numbers can there be?

**Interviewer:** Up to 8.

**Me:** Then there are at most 8! = 40,320 rows, if all are different. Does the order of the rows matter?

**Interviewer:** No.

**Me:** May I change the input, for example sort it?

**Interviewer:** Better not.

**Me:** I'll sort a copy if I need to. Let me do `[1, 1, 2]` by hand. In front: a 1 or a 2. I don't say "the first 1 or the second 1", because that would be the same row later. After the 1, a 1 and a 2 are left: 1 1 2 and 1 2 1. After the 2, two 1s are left, and there is one way: 2 1 1.

**Interviewer:** That is what your code has to do as well.

**Me:** Yes. The first question is how the code can know that two choices are the same.

### Given constraints

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ n ≤ 8 | At most 8! = 40,320 rows with 322,560 numbers. Even building all orders and dropping repeats is possible. |
| Values may repeat | The plain search returns rows several times. This is the whole difficulty. |
| −10 ≤ value ≤ 10 | At most 21 different values. An array of 21 counters would work, but no approach here needs that. |
| Each row once, rows in any order | Repeats must go. Sorting the rows is not required. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Rows are compared by value | Two copies of a number are not different things. |
| The input may be unsorted | Any rule that looks at neighbours needs a sort first. |
| The input should not be changed | I sort or swap in a copy. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The returned lists are independent | Changing one must not change another, so each finished row is copied. |

### Edge cases I will keep in mind

- One number: one row.
- All numbers equal, such as `[2, 2, 2]`: one row, and little work should be done for it.
- All numbers different, such as `[1, 2, 3]`: nothing may be lost.
- Equal numbers that are not side by side, such as `[1, 2, 1]`.
- Negative values, such as `[-1, 1, -1]`.

## 4. Think out loud: from first idea to best solution

> "I know how to list all orders of different numbers. The quick fix is to do the same here and collect the rows in a set. But then I build all n! orders, also for eight equal numbers. So I want to stop repeats before they are built. With sorted numbers I can skip a number if its equal neighbour is still free. That needs a careful argument. If I count the copies of each value instead, there is nothing to skip: equal numbers are one choice from the start."

### Approach 1: All orders into a set

#### What I say out loud

> "I ignore the repeats at first. I fill the places one by one, with a flag for each used position, and undo each choice afterwards. Every finished row goes into a `HashSet`. An equal row that is already inside is not added again. That's correct, and with n ≤ 8 it's also fast enough."

#### Intuition

This is the search from [[nc-permutations|Permutations]], called **backtracking**: choose a free number, fill the rest, take the number back. (See the lesson [[a9-permutations|Permutations]].) It works on positions. So it treats the two 1s of `[1, 1, 2]` as different.

```text
positions     row         the set

0 1 2         1 1 2       new
0 2 1         1 2 1       new
1 0 2         1 1 2       known: thrown away
1 2 0         1 2 1       known: thrown away
2 0 1         2 1 1       new
2 1 0         2 1 1       known: thrown away
```

Compare the first two lines with the next two. They are the same rows, built a second time, because the search put the other 1 in front.

#### Algorithm

1. `fill`: if the row has n numbers, add a copy to the set.
2. Otherwise, for every position that is not used: mark it, append its number, call `fill`, remove the number, clear the mark.
3. Return the contents of the set as a list.

#### Why it is correct

- **Only valid rows:** each position is used once, so each row has exactly the given numbers.
- **None is missing:** the search builds every order of the positions, and each row comes from at least one of them.
- **No repeats:** two lists with the same numbers in the same order are equal in Java, and a set keeps only one of two equal elements.

#### Dry run

`nums = [1, 1, 2]`.

| Positions | Row | Added? | Size of the set |
|---|---|---|---|
| 0, 1, 2 | [1, 1, 2] | yes | 1 |
| 0, 2, 1 | [1, 2, 1] | yes | 2 |
| 1, 0, 2 | [1, 1, 2] | no | 2 |
| 1, 2, 0 | [1, 2, 1] | no | 2 |
| 2, 0, 1 | [2, 1, 1] | yes | 3 |
| 2, 1, 0 | [2, 1, 1] | no | 3 |

Between two rows, choices are undone. After the first row, positions 2 and 1 are set free, and then 2 is placed second. The set returns its rows in an order of its own. In my run it was 1 1 2, 2 1 1, 1 2 1.

#### Java code

```java title="Approach 1: all orders into a set"
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

class Solution {
    public List<List<Integer>> permuteUnique(int[] nums) {
        Set<List<Integer>> found = new HashSet<>();
        fill(nums, new boolean[nums.length], new ArrayList<>(), found);
        return new ArrayList<>(found);
    }

    /** Builds every order of the n positions; the set drops orders that look the same. */
    private static void fill(int[] nums, boolean[] used, List<Integer> path,
                             Set<List<Integer>> found) {
        if (path.size() == nums.length) {
            found.add(new ArrayList<>(path));    // no effect if an equal list is inside
            return;
        }
        for (int i = 0; i < nums.length; i++) {
            if (used[i]) {
                continue;
            }
            used[i] = true;
            path.add(nums[i]);
            fill(nums, used, path, found);
            path.remove(path.size() - 1);
            used[i] = false;
        }
    }
}
```

#### Time complexity

Let n be the length of the input.

**O(n · n!) expected**, if the hash codes of the rows spread well. There are fewer than 2.72 · n! calls with up to n steps each, and n! rows are hashed and compared, which takes n steps for a row. For n = 8 there are 109,601 calls and 40,320 finished rows, whatever the values are.

#### Space complexity

**O(n) auxiliary space** besides the rows that are returned: one row, the flags, and n + 1 nested calls. The set holds the answer rows, plus a constant amount for each.

#### The bridge to the next approach

> "For eight equal numbers, 40,320 rows are built and 40,319 are thrown away. In general, if a value occurs c times, each row is built c! times for it. The first repeated work happens early: the loop puts the first 1 in front and searches everything below. Then it puts the second 1 in front and searches the same again. I want to notice at that moment that the second 1 brings nothing new. If I sort, equal numbers stand side by side, and I can look at the left neighbour."

### Approach 2: Sort and skip a twin

#### What I say out loud

> "I sort a copy. Equal numbers are now neighbours. In the loop I skip a number if the equal number to its left is still free. In other words, copies of a value may only be used from left to right. Each row can be built in exactly one way under that rule, so I don't need the set."

#### Intuition

Give the copies of a value an order: the left one goes first. Then the row `1 1 2` has one permitted way to be built, the left 1 and then the right 1. The other way is forbidden.

How does the code see a forbidden choice? It is about to take number i. Its **twin**, the equal number directly to its left, is not used. Then the right one would go before the left one. So the code skips it.

```mermaid title="The search for [1, 1, 2]. The copies are called 1a and 1b"
flowchart TD
    R["[ ]"] -->|"1a"| A["1a"]
    R -->|"1b"| X["skip: 1a is free"]
    R -->|"2"| B["2"]
    A -->|"1b"| C["1a 1b, then 2: save 1 1 2"]
    A -->|"2"| D["1a 2, then 1b: save 1 2 1"]
    B -->|"1a"| E["2 1a, then 1b: save 2 1 1"]
    B -->|"1b"| Y["skip: 1a is free"]
```

Notice where 1b is allowed: only below a box that already contains 1a. In the box "1a", the twin is used, so 1b may follow. That is why the rule needs both parts: the values are equal **and** the left one is free.

#### Algorithm

1. Sort a copy of the input.
2. Search as in Approach 1, with a list as the result instead of a set.
3. In the loop, skip position i if it is used. Also skip it if `sorted[i] == sorted[i - 1]` and `used[i - 1]` is false.

#### Why it is correct

First, a fact about the used copies. **At any moment, the used copies of a value are the leftmost ones.** It is true at the start, when none is used. A copy is only taken if its twin to the left is used, so the next one taken is always the first free one. Undo takes the last taken one back, so the fact stays true.

From this follows what the loop does at one place. Among the copies of a value, some leftmost ones are used. The first free one passes the check. Every free one after it has a free twin and is skipped. So **each different value that is still available is tried exactly once at each place**.

- **None is missing:** in any valid row, the next value is available, so the loop tries it.
- **None comes twice:** two different paths separate at some place, and there they took different values. So the rows differ.
- **Only valid rows:** each position is used at most once.

#### Dry run

`nums = [1, 1, 2]`, already sorted. The positions of the numbers are 0, 1, 2.

| Row so far | i | Twin | Decision |
|---|---|---|---|
| [ ] | 0 | none | take 1 |
| [1] | 1 | position 0 is used | take 1 |
| [1, 1] | 2 | 1 is not equal to 2 | take 2: save [1, 1, 2] |
| [1] | 2 | not equal | after two undos: take 2 |
| [1, 2] | 1 | position 0 is used | take 1: save [1, 2, 1] |
| [ ] | 1 | position 0 is free again | **skip** |
| [ ] | 2 | not equal | take 2 |
| [2] | 0 | none | take 1 |
| [2, 1] | 1 | position 0 is used | take 1: save [2, 1, 1] |
| [2] | 1 | position 0 is free again | **skip** |

Used positions are left out. The first skip saves the whole second copy of the search below "1".

What happens if you forget the part about the twin being free, and skip whenever the left neighbour has the same value? Then position 1 can never be taken. The run of this version on `[1, 1, 2]` went: take 1, skip, take 2, skip, dead end. No row is ever full, and it returned `[]`.

#### Java code

```java title="Approach 2: sort and skip a twin"
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

class Solution {
    public List<List<Integer>> permuteUnique(int[] nums) {
        int[] sorted = nums.clone();
        Arrays.sort(sorted);                     // equal values stand next to each other
        List<List<Integer>> result = new ArrayList<>();
        fill(sorted, new boolean[sorted.length], new ArrayList<>(), result);
        return result;
    }

    private static void fill(int[] sorted, boolean[] used, List<Integer> path,
                             List<List<Integer>> result) {
        if (path.size() == sorted.length) {
            result.add(new ArrayList<>(path));
            return;
        }
        for (int i = 0; i < sorted.length; i++) {
            if (used[i]) {
                continue;
            }
            if (i > 0 && sorted[i] == sorted[i - 1] && !used[i - 1]) {
                continue;                        // its twin to the left is free: take that one first
            }
            used[i] = true;
            path.add(sorted[i]);
            fill(sorted, used, path, result);
            path.remove(path.size() - 1);
            used[i] = false;
        }
    }
}
```

#### Time complexity

Let k be the number of rows in the answer.

**O(n · n!) in the worst case**, when all numbers are different and nothing can be skipped. With repeats it is much less. Every call leads to at least one saved row, so there are at most n · k + 1 calls, with up to n steps each. Sorting costs O(n log n), which is small in comparison.

| Input | Rows | Calls, Approach 1 | Calls, Approach 2 |
|---|---|---|---|
| eight times 1 | 1 | 109,601 | 9 |
| four 1s and four 2s | 70 | 109,601 | 251 |
| 1, 1, 2, 2, 3, 3, 4, 4 | 2520 | 109,601 | 7365 |
| 1 to 8 | 40,320 | 109,601 | 109,601 |

I counted the calls with a counter in the code.

#### Space complexity

**O(n) auxiliary space**: the sorted copy, the flags, the row, and n + 1 nested calls, 9 for n = 8. The returned rows are not counted.

#### The bridge to the next approach

> "No repeated work is left. But the rule is delicate: it needs the sort, it needs the flag of the neighbour, and it needs a proof. And the loop still walks over all copies in order to skip them. My proof said that each different value is tried once per place. Then I can write exactly that: a loop over the different values, with a counter for each. There are no copies to tell apart, so there's nothing to skip."

### Approach 3: Count the copies of each value (recommended)

#### What I say out loud

> "I write down the different values, and for each how many copies I have. For the next place I try each value that has a copy left. I lower its counter, append the value, fill the rest, and then remove the value and raise the counter again. Equal numbers are one choice, so no row can appear twice."

#### Intuition

Put the numbers into boxes, one box per value. The box knows only how many are inside. You reach into a box and take "a 1". Nobody asks which one.

```text
nums = [1, 1, 2]         value    1   2
                         left     2   1

row [ ]                  2   1    two choices: 1 or 2
row [1]                  1   1    two choices: 1 or 2
row [1, 2]               1   0    one choice: 1
row [1, 2, 1]            0   0    full: save a copy
undo: row [1, 2]         1   0
undo: row [1]            1   1
undo: row [ ]            2   1    the next choice at place 0 is 2
```

Notice that the numbers in `left` and the length of the row always add up to 3. An undo restores the exact line from before.

The search tree is the one of Approach 2 without its skipped boxes: 9 calls for this input.

```mermaid title="The 9 calls for [1, 1, 2]. Boxes show the row, arrows the chosen value"
flowchart TD
    R["[ ]"] -->|"1"| A["[1]"]
    R -->|"2"| B["[2]"]
    A -->|"1"| C["[1, 1]"]
    A -->|"2"| D["[1, 2]"]
    B -->|"1"| E["[2, 1]"]
    C -->|"2"| F["[1, 1, 2] save"]
    D -->|"1"| G["[1, 2, 1] save"]
    E -->|"1"| H["[2, 1, 1] save"]
```

**How many rows are there?** If all copies were marked, there would be n! orders. The c copies of one value can trade places in c! ways without a visible change. So the number of rows is n! divided by c! for each value: 3! / 2! = 3 for `[1, 1, 2]`, and 4! / (2! · 2!) = 6 for `[1, 1, 2, 2]`.

#### Algorithm

1. Sort a copy of the input. Walk through it and collect the different values in `values` and the number of copies in `left`.
2. `fill`: if the row has n numbers, store a copy of it.
3. Otherwise, for each value with `left > 0`: lower the counter, append the value, call `fill`, remove the value, raise the counter.

Sorting is only a short way to find the different values. The search does not depend on it.

#### Why it is correct

- **Only valid rows:** a value is used only while its counter is positive, and a full row has n numbers. So all counters are 0, and each value was used as often as it occurs.
- **None is missing:** take any valid row. The value at its next place still has a copy left, because the row contains no more copies than there are. So the loop tries it.
- **None comes twice:** in one call, the loop visits each value once. Two different paths separate at a place where they chose different values, so the rows differ there.

**The invariant:** the row so far and the counters together always contain exactly the given numbers. When a call returns, both are as they were at its start.

**The 20-second version to say to the interviewer:**

> "At each place I try each different value once, if a copy is left. Every valid row can be reached that way, because its next value still has a copy. And two different choices at the same place give different rows. So I get each row exactly once and don't need a set."

#### Dry run

`nums = [1, 1, 2]`: `values` is 1, 2 and `left` is 2, 1.

| Step | Row before | What happens | Row after | `left` for 1, 2 |
|---|---|---|---|---|
| 1 | [ ] | take 1 | [1] | 1, 1 |
| 2 | [1] | take 1 | [1, 1] | 0, 1 |
| 3 | [1, 1] | no 1 left, take 2: save | [1, 1, 2] | 0, 0 |
| 4 | [1, 1, 2] | undo 2, loop ends | [1, 1] | 0, 1 |
| 5 | [1, 1] | undo 1 | [1] | 1, 1 |
| 6 | [1] | take 2 | [1, 2] | 1, 0 |
| 7 | [1, 2] | take 1: save | [1, 2, 1] | 0, 0 |
| 8 | [1, 2, 1] | undo 1; no 2 left, loop ends | [1, 2] | 1, 0 |
| 9 | [1, 2] | undo 2, loop ends | [1] | 1, 1 |
| 10 | [1] | undo 1 | [ ] | 2, 1 |
| 11 | [ ] | take 2 | [2] | 2, 0 |
| 12 | [2] | take 1 | [2, 1] | 1, 0 |
| 13 | [2, 1] | take 1: save | [2, 1, 1] | 0, 0 |

After step 10, the loop at place 0 goes on to the value 2. It does not try the 1 again: there is only one entry for it.

#### Java code

```java title="Approach 3: count the copies of each value (recommended)"
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

class Solution {
    public List<List<Integer>> permuteUnique(int[] nums) {
        int[] sorted = nums.clone();
        Arrays.sort(sorted);
        int[] values = new int[sorted.length];   // the different values
        int[] left = new int[sorted.length];     // left[v]: copies of values[v] not placed yet
        int kinds = 0;
        for (int x : sorted) {
            if (kinds == 0 || values[kinds - 1] != x) {
                values[kinds++] = x;             // a value we have not seen before
            }
            left[kinds - 1]++;
        }
        List<List<Integer>> result = new ArrayList<>();
        fill(values, left, kinds, nums.length, new ArrayList<>(), result);
        return result;
    }

    /** path holds the first places; left[v] copies of values[v] are still free. */
    private static void fill(int[] values, int[] left, int kinds, int n, List<Integer> path,
                             List<List<Integer>> result) {
        if (path.size() == n) {
            result.add(new ArrayList<>(path));   // a copy: path keeps changing
            return;
        }
        for (int v = 0; v < kinds; v++) {        // each different value once per place
            if (left[v] == 0) {
                continue;
            }
            left[v]--;                           // choose
            path.add(values[v]);
            fill(values, left, kinds, n, path, result);
            path.remove(path.size() - 1);        // undo
            left[v]++;
        }
    }
}
```

#### Time complexity

Let d be the number of different values.

**O(n · n!) in the worst case**, when all numbers are different: fewer than 2.72 · n! calls with n steps each, and n! copies of n numbers. For k rows and d values there are at most n · k + 1 calls with d steps each.

For n = 8 different numbers: 109,601 calls and 554,248 loop steps. That is far below a second by the rough guide of 10^8 simple operations per second. For four 1s and four 2s, the same 251 calls as in Approach 2 need 362 loop steps instead of 1448, because the loop has two values and not eight positions.

#### Space complexity

**O(n) auxiliary space**: the values, the counters, the row, and n + 1 nested calls, 9 for n = 8. The k returned rows with n numbers each are the output and are not counted.

### Alternative: Swap in place, with a set per place

Use this if you already have the swapping version of Permutations and need to adapt it with few changes.

#### What I say out loud

> "The array has two parts: the placed numbers in front, the free ones behind. For place `start` I swap each free number to it. If a value already had its turn at this place, I skip it. A small set for each call remembers those values. After the call I swap back."

#### Intuition

The rule is again "each value once per place". Here it is written down literally, as a set.

```text
start = 0, array [1, 1, 2]           tried = { }

i = 0: value 1   new, go on          tried = {1}
i = 1: value 1   had its turn: skip
i = 2: value 2   new, swap           tried = {1, 2}     array [2, 1, 1]
```

Notice that sorting would not help here. The swaps mix up the free part, so equal numbers do not stay side by side.

#### Algorithm

1. Copy the input. `fillFrom(start)`: if `start` is n, store the row.
2. Make an empty set `tried`.
3. For each i from `start` on: if `a[i]` is in `tried`, skip it. Otherwise add it, swap `a[start]` and `a[i]`, call `fillFrom(start + 1)`, and swap back.

#### Why it is correct

The free part contains exactly the numbers that are not placed yet. The loop looks at all of them, and the set lets each value through once. So at each place, each available value is tried once. That is the same rule as in Approach 3, and the same argument applies. Each call needs its own set, because a value that was tried at one place may be used again at the next.

#### Dry run

| start | i | Value | Decision | Array after |
|---|---|---|---|---|
| 0 | 0 | 1 | swap 0 and 0 | [1, 1, 2] |
| 1 | 1 | 1 | swap 1 and 1, then save 1 1 2 | [1, 1, 2] |
| 1 | 2 | 2 | swap 1 and 2, then save 1 2 1 | [1, 2, 1] |
| 1 | 2 | | swap back: undo | [1, 1, 2] |
| 0 | 1 | 1 | already tried: skip | [1, 1, 2] |
| 0 | 2 | 2 | swap 0 and 2 | [2, 1, 1] |
| 1 | 1 | 1 | swap 1 and 1, then save 2 1 1 | [2, 1, 1] |
| 1 | 2 | 1 | already tried: skip | [2, 1, 1] |
| 0 | 2 | | swap back | [1, 1, 2] |

At `start = 2` only one number is free. Those steps swap place 2 with itself and are left out. So are the swaps back that change nothing.

#### Java code

```java title="Alternative: swap in place, with a set per place"
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

class Solution {
    public List<List<Integer>> permuteUnique(int[] nums) {
        List<List<Integer>> result = new ArrayList<>();
        fillFrom(nums.clone(), 0, result);       // work on a copy, leave the input alone
        return result;
    }

    /** a[0 .. start - 1] is decided; a[start ..] holds the numbers that are still free. */
    private static void fillFrom(int[] a, int start, List<List<Integer>> result) {
        if (start == a.length) {
            List<Integer> row = new ArrayList<>();
            for (int x : a) {
                row.add(x);
            }
            result.add(row);
            return;
        }
        Set<Integer> tried = new HashSet<>();    // values that already stood at place start
        for (int i = start; i < a.length; i++) {
            if (!tried.add(a[i])) {
                continue;                        // this value had its turn at this place
            }
            swap(a, start, i);
            fillFrom(a, start + 1, result);
            swap(a, start, i);                   // undo: the same swap again
        }
    }

    private static void swap(int[] a, int i, int j) {
        int t = a[i];
        a[i] = a[j];
        a[j] = t;
    }
}
```

#### Time complexity

**O(n · n!) expected** in the worst case, assuming that hash codes spread well, which small integers do. The calls are the same as in Approaches 2 and 3. The loop sees only the free numbers.

#### Space complexity

**O(n²) auxiliary space**: at each of up to n levels, one set is alive, with up to n values. For n = 8 that is little, but Approach 3 needs only O(n).

## 5. Comparison table

n is the length of the input. "Worst case" means the worst input, one with n different numbers. With repeats, all approaches except the first do much less.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. All orders into a set | O(n · n!) for every input | higher if many hash codes collide | O(n) besides the returned rows |
| 2. Sort and skip a twin | O(n · n!) | O(n · n!) | O(n) |
| 3. Count the copies of each value | O(n · n!) | O(n · n!) | O(n) |
| Alternative: swap, with a set per place | O(n · n!) | higher if many hash codes collide | O(n²) |

For k rows and d different values, Approach 2 makes at most n · k + 1 calls with n steps each. Approach 3 makes the same calls with d steps each.

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. All orders into a set | One small change to a known solution | 40,320 rows are built even if one is left | As a first answer, and to test the others |
| 2. Sort and skip a twin | Two extra lines; the same trick works for subsets and combinations | The rule must be explained and is easy to get wrong | If you know the rule and its proof well |
| 3. Count the copies of each value | No rule for skipping; short proof; the loop has no waste | A few lines to collect the values | The answer |
| Alternative: swap, with a set per place | Fits the swapping solution; needs no sort | Many small sets | If your solution already swaps |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. Its correctness follows from the way the loop is written. You can defend it in two sentences.

**If you prefer Approach 2,** that is a good answer too, and many interviewers expect it. Be ready for the question why the check says `!used[i - 1]`.

**Is it optimal?** Yes, up to a constant factor, when all numbers are different: the output then has n · n! numbers. With repeats, the search still makes no call that does not lead to a row.

**When to stop:** after `[1, 1, 2]` is traced. Say how many calls eight equal numbers need: 9 instead of 109,601. That shows that the repeats are really gone.

## 7. Interview script: code it and test it

### What I say while coding

> "First I collect the values. I sort a copy, and when a number differs from the last value I start a new entry. In every case I count it: `left[kinds - 1]++`."

> "Both arrays have length n, which is the largest possible number of different values. `kinds` says how many entries are in use."

> "`fill` checks first whether the row is full. Then it stores a copy, because there's only one row object and I'll go on changing it."

> "The loop runs over the values, not over the positions. If no copy is left, it goes on. Otherwise: lower, append, call, remove, raise."

> "I compare `int`s here, not `Integer` objects. With `==` on `Integer` objects, equality of values is only guaranteed for small numbers, because Java shares objects from −128 to 127."

### Testing out loud

**Normal case, `[1, 1, 2]`:** values 1 and 2, counters 2 and 1. The rows are 1 1 2, 1 2 1, 2 1 1, as in the dry run. Correct.

**One number, `[5]`:** one value with counter 1. Take 5, the row is full, save `[5]`, undo. Correct.

**All equal, `[2, 2, 2]`:** one value with counter 3. The counter goes 2, 1, 0, and the row is full. On the way back up, the loops have no other value. One row, 4 calls. Correct.

**All different, `[1, 2, 3]`:** three values with counter 1. At place 0 there are three choices, then two, then one. Six rows. Correct.

**Equal numbers apart, `[1, 2, 1]`:** the sorted copy is 1, 1, 2. The counters are the same as for the normal case, and so are the rows. Correct.

**Negative values, `[-1, 1, -1]`:** sorted −1, −1, 1. The rows are −1 −1 1, −1 1 −1, 1 −1 −1. Values are only compared and copied, never used as an index. Correct.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 2–3 min | Equal by value? Sorted? Input may be changed? |
| Example | 2 min | `[1, 1, 2]` by hand; point at the repeat |
| First version in words | 2 min | Search with flags and a set; what it wastes |
| Better idea | 5 min | "Each value once per place", and why that is enough |
| Code | 7–8 min | Collect values, then the search |
| Trace | 4 min | `[1, 1, 2]`, then all equal |
| Challenges and follow-ups | the rest, about 20 min | The skip rule, number of rows, next row |

**Where the time should go:** the sentence "each different value once per place". Every good solution is a way to write it down.

**If you get stuck:**

1. Write the solution for different numbers and put the rows into a set. That is correct, and you can improve it later.
2. If you remember that there is a rule with `used[i - 1]` but not which way round it goes, use counters. They need no such rule.
3. If rows are missing, print the counters when the program ends. They must have their first values again.
4. Test `[1, 2, 1]`, not only `[1, 1, 2]`. It shows whether you forgot to sort.

## 9. Interviewer challenges

### About correctness

#### You use no set. How can you be sure that no row appears twice?

**What they are testing:** whether you can prove something about the search itself.

**How to reason:** assume that two saved rows are equal, and look at the first place where their paths were different.

**What I say:** "Each saved row belongs to one path through the choices. Take two different paths and look at the place where they separate. In that call the loop took two different entries of `values`, and the entries are all different. So the rows differ at that place."

**Nuance:** with positions instead of values, this argument breaks: two different positions can hold the same value. That is exactly why Approach 1 needs the set.

#### In the skip rule, why `!used[i - 1]`? Some people write `used[i - 1]`.

**What they are testing:** whether you understand the rule or have learned it by heart.

**How to reason:** both versions allow one order among the copies of a value. Ask which order that is, and when the search finds out that it went wrong.

**What I say:** "With `!used[i - 1]`, copies are used from left to right, and a wrong choice is refused at once. With `used[i - 1]`, a copy is refused if its left twin is already in the row. So the copies must go from right to left. That also leaves one way per row, so the result is right. But the search may take the left copy first and notice only later that the others can't follow."

**Nuance:** the difference is in the number of calls. I counted them:

| Input | Rows | Calls with `!used[i - 1]` | Calls with `used[i - 1]` |
|---|---|---|---|
| 1, 1, 2 | 3 | 9 | 12 |
| 1, 1, 1, 2, 2 | 10 | 34 | 99 |
| four 1s and four 2s | 70 | 251 | 4695 |
| eight times 1 | 1 | 9 | 2781 |

#### Would it be enough to compare a number with the one tried before it at the same place, in the version that swaps?

**What they are testing:** whether you check that a rule still fits when the data structure changes.

**How to reason:** the rule about neighbours needs equal numbers side by side. Do swaps keep them there?

**What I say:** "No. I tried the short form that skips a number if it equals the one that stands at `start`. For `[1, 2, 2]` it returned five rows instead of three. With 1 at `start`, both 2s are different from it, so both are swapped in. A set of tried values handles all cases."

**Nuance:** the short form gives the right three rows for `[1, 1, 2]`. A test with only that example does not find the bug.

### About complexity

#### How many rows are there, and how much work is it?

**What they are testing:** whether you can count without listing.

**How to reason:** count the orders of marked copies, and divide by the ways to mark them.

**What I say:** "n! divided by the factorial of each value's count. For four 1s and four 2s that's 40,320 / (24 · 24) = 70. Each call of my search leads to at least one row, so there are at most n calls per row, plus the first one."

**Nuance:** in practice there are fewer calls, because rows share their beginnings. In this example it was 251 and not 561.

## 10. Follow-up questions the interviewer might ask

**"Return the rows in sorted order."**
Approaches 2 and 3 already do, because the values are sorted and the loop goes from small to large. The set and the swaps do not. Same complexity.

**"Give me the rows one at a time."**
Start with the sorted array and always step to the next larger row: find the last place with a larger number directly behind it, swap in the smallest larger number, reverse the rest. Comparing with "≥" steps over equal numbers, so repeats never appear. O(n) per step in the worst case, O(1) extra memory. The page [[nc-permutations|Permutations]] shows this step in detail.

**"Only the number of rows, for a large n."**
n! divided by the factorials of the counts, usually modulo a prime. O(n) time once the counts are known. [[cses-creating-strings-ii|Creating Strings II]] is this question.

**"Rows with only r of the n numbers."**
Stop when the row has r numbers. The counters stay as they are. A value may now be left over, and the argument against repeats does not change. O(r) numbers for each row of the output.

**"No two equal numbers side by side."**
Skip a value if it equals the last one in the row. Now some branches end without a full row. For example, `[1, 1, 2]` has only the row 1 2 1, and the search that starts with 2 1 finds nothing more. The worst case stays O(n · n!).

**"The values are strings or other objects."**
Count them in a `HashMap`, and give each different object an entry in the list of values. They need a correct `equals` and `hashCode`, but no order. The same time, plus the cost of comparing objects.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Removing the repeats from the input first.** `[1, 1, 2]` is not `[1, 2]`. All copies must appear in every row.
- **Thinking that a value may be used only once in a row.** The rule is once per place, for each call of the method. Further down, the next copy may be used.
- **Trusting the input order.** The examples show sorted inputs, but the statement does not promise that.

### Implementation mistakes

Every result below comes from running the mistake.

> [!MISTAKE] Skipping by the value alone
> `if (i > 0 && sorted[i] == sorted[i - 1]) continue;` without the flag returns `[]` for `[1, 1, 2]`. The second 1 can never be placed. For `[1, 2, 3]` everything still looks right.

> [!MISTAKE] The skip rule without sorting
> `[1, 2, 1]` returns 6 rows, each one twice, because the two 1s are not neighbours. `[2, 1, 1]` is right by luck.

- **Storing the row without a copy:** Approach 3 returns `[[], [], []]` for `[1, 1, 2]`.
- **Not raising the counter again:** `[1, 1, 2]` returns only `[[1, 1, 2]]`.
- **Not removing the value from the row:** the same result, `[[1, 1, 2]]`.
- **One set for all places** in the swapping version: `[1, 1, 2]` returns `[]`. The 1 was tried at place 0, so it is refused at place 1.
- **Leaving out `i > 0`:** the program ends with "Index -1 out of bounds for length 3".

## 12. Pattern recognition

**The pattern:** backtracking over things that can repeat. Decide between different values, not between copies. You can write that as counters, as a skip rule on sorted data, or as a set per call.

**Signals in the problem statement:**

- "May contain duplicates" together with "all unique" results.
- A very small n.
- An answer in which exchanging two equal items changes nothing.

**Related problems in this list:**

- [[nc-permutations|Permutations]]: the same search when all numbers are different.
- [[cses-creating-strings|Creating Strings]]: the same with letters, sorted, and with the count in front.
- [[nc-subsets-ii|Subsets II]]: repeats among subsets. There the skip rule needs no flags, because the loop only moves forward.
- [[nc-combination-sum-ii|Combination Sum II]]: "each value once per level", with a target sum.
- [[nc-group-anagrams|Group Anagrams]]: counts per letter decide whether two words use the same letters.

**Takeaway:** repeated results come from choices that look different to the program and equal to the reader. Find that place, and offer one choice instead of several.

## 13. 60-second revision card

**Key insight:** at each place, try each different value once. With a counter per value, that happens by itself.

**Invariant:** the row and the counters together always hold exactly the input numbers, and every call leaves both unchanged.

**Complexity:** O(n · n!) time in the worst case, O(n) auxiliary space. The number of rows is n! divided by the factorial of each count. Eight equal numbers need 9 calls.

**Code skeleton:** (with a `TreeMap` from value to number of copies)

```java title="Permutations II with counters"
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

class Solution {
    public List<List<Integer>> permuteUnique(int[] nums) {
        Map<Integer, Integer> left = new TreeMap<>();
        for (int x : nums) left.merge(x, 1, Integer::sum);
        List<List<Integer>> result = new ArrayList<>();
        fill(left, nums.length, new ArrayList<>(), result);
        return result;
    }

    static void fill(Map<Integer, Integer> left, int n, List<Integer> path, List<List<Integer>> result) {
        if (path.size() == n) {
            result.add(new ArrayList<>(path));
            return;
        }
        for (Map.Entry<Integer, Integer> e : left.entrySet()) {
            if (e.getValue() == 0) continue;
            e.setValue(e.getValue() - 1);
            path.add(e.getKey());
            fill(left, n, path, result);
            path.remove(path.size() - 1);
            e.setValue(e.getValue() + 1);
        }
    }
}
```

**Main traps:**

- Loop over values, not over positions.
- Undo the row and the counter.
- Store a copy of the row.
- With the skip rule: sort first, and check `!used[i - 1]`.

**What to say in one breath:** "I count the copies of each value. For each place I try each value that has a copy left: lower the counter, append, fill the rest, undo both. Every valid row is reached, because its next value always has a copy left. No row comes twice, because two choices at the same place are different values. The number of rows is n! divided by the factorial of each count, and the search has no dead ends."
