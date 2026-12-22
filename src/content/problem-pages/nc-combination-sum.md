---
problemId: nc-combination-sum
title: Combination Sum
source: neetcode
sourceUrl: https://leetcode.com/problems/combination-sum/
difficulty: medium
patterns: [backtracking, recursion, sorting, dynamic-programming]
relatedLessons: [a9-combination-sum, a9-combinations, a9-pruning, a11-knapsack]
companies: []
timeToSolve: 25
---

## 1. Problem restatement

You get a list of different positive numbers, the **candidates**, and a number called the **target**. Pick candidates so that their sum is exactly the target. You may use the same candidate as often as you like.

Return all ways to do this. Two ways are the same if they use the same numbers equally often. The order does not matter: 2 + 2 + 3 and 3 + 2 + 2 are one way.

**Example 1**

- Input: `candidates = [2, 3, 6, 7]`, `target = 7`
- Output: `[[2, 2, 3], [7]]`
- Why: 2 + 2 + 3 = 7, with the 2 used twice. And 7 alone is enough. The 6 cannot be used, because 1 would be missing and no candidate is that small.

**Example 2**

- Input: `candidates = [2, 3, 5]`, `target = 8`
- Output: `[[2, 2, 2, 2], [2, 3, 3], [3, 5]]`

**Example 3**

- Input: `candidates = [2]`, `target = 1`
- Output: `[]`
- Why: the smallest candidate is already too large.

**What the problem statement guarantees**

- There are between 1 and 30 candidates, all different, each between 2 and 40.
- The target is between 1 and 40.
- The inputs are chosen so that there are fewer than 150 combinations.

## 2. Practice first

If you have not solved this problem yet, stop here and try it. Everything below this section stays hidden until you ask for it.

**How to practise**

1. Set a timer for 25 minutes and talk out loud.
2. Solve Example 2 by hand. Write down the sums you tried, also those that failed.
3. Check whether you tried the same numbers in two different orders.
4. Code it. Print the result for Example 1, and look for repeats.
5. Then test an unsorted input, such as `[6, 2, 3]` with target 5.

> [!HINT] Hint 1: a small nudge
> Imagine paying an amount with coins. After you put down one coin, the rest of the problem looks like the first one. What has changed, and what has stayed the same?

> [!HINT] Hint 2: the kind of tool you need
> Use a method that gets the missing amount and calls itself with a smaller amount. To avoid the same coins in a different order, always put them down in one fixed order. The method needs to know which candidates are still allowed.

> [!HINT] Hint 3: almost the whole plan
> Sort the candidates. Loop from an index `start` over the candidates. If a candidate is larger than the missing amount, leave the loop. Otherwise add it, call the method with the smaller amount and the same index, so that it may be used again, and remove it. If nothing is missing any more, save a copy.

**Check yourself before revealing the walkthrough**

- [ ] Example 1 gives two combinations, not four
- [ ] `[2]` with target 1 gives an empty list
- [ ] `[6, 2, 3]` with target 5 gives `[2, 3]`
- [ ] I can say why my recursion ends

## 3. Interview script: understand the problem (≈3 min)

**Me:** I pick numbers from the list, each as often as I want, until the sum is the target. And I return all different selections. Are 2, 2, 3 and 3, 2, 2 different?

**Interviewer:** No, that's one combination.

**Me:** So what counts is how often each number is used. Can the candidates contain the same number twice?

**Interviewer:** No, they're all different.

**Me:** Are all of them positive? With a zero, I could add it forever.

**Interviewer:** They're at least 2.

**Me:** Good, then every number I add makes the missing amount smaller, and I must come to an end. With a target of at most 40, a combination has at most 20 numbers. Are the candidates sorted?

**Interviewer:** Don't rely on it.

**Me:** Let me do `[3, 2, 7]` with target 7. I take 3, and 4 is missing. Another 3, and 1 is missing: too small for any candidate. Back: 3 and 2, and 2 is missing, so another 2: 3 + 2 + 2 works. Then without any 3: 2 + 2 + 2 leaves 1, no. And 7 alone. So there are two answers.

**Interviewer:** You didn't try 2 + 3 + 2. Why not?

**Me:** Because I had finished with everything that contains a 3. After that I used only the numbers behind it. That's the rule I want in the code.

**Interviewer:** How many results could there be?

**Me:** In general that grows very fast with the target. But the statement promises fewer than 150. So the output is small, and the question is how much useless searching I do.

### Given constraints

| Constraint | How it shapes the solution |
|---|---|
| 2 ≤ candidates[i] ≤ 40 | Each pick lowers the missing amount by at least 2. So the search ends, and it is at most 20 picks deep. |
| 1 ≤ target ≤ 40 | The missing amount is a small number, so it could even be used as an array index. |
| All candidates are different | Equal combinations can arise only from a different order, not from equal inputs. |
| 1 ≤ number of candidates ≤ 30 | There can be up to 30 branches at each step. |
| Fewer than 150 combinations | The output is tiny. The search for it may still be large if it is done badly. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| The order inside a combination does not matter | I need one fixed order, so that each combination is built once. |
| The candidates may be unsorted | If I want to use sorted order, I have to sort them myself. |
| The result list may have any order | I can return the combinations as I find them. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The caller's array should not be changed | I sort a copy. It costs almost nothing. |

### Edge cases I will keep in mind

- The target is smaller than every candidate: `[2, 5, 7]` with 1.
- No combination fits, although the candidates are small enough: `[2, 4, 6]` with 5.
- One candidate is the target itself: `[40]` with 40.
- The longest combination: `[2]` with 40 needs twenty 2s.
- Unsorted candidates: `[8, 3, 5]` with 8.

## 4. Think out loud: from first idea to best solution

> "Put down one number, and the same problem is left with a smaller amount. That's a recursion. If I allow every candidate at every step, I find each combination in all its orders, and I need a set to remove the repeats. If I only go forward through the candidates, each combination comes up once. And if they're sorted, I can stop at the first candidate that is too large."

### Approach 1: Try every candidate at every step (too slow)

#### What I say out loud

> "At each step I try every candidate and subtract it from the missing amount. If the amount becomes 0, I've found something. If it drops below 0, I go back. This finds 2, 2, 3 and also 2, 3, 2 and 3, 2, 2. So I sort each finding and put it into a set. It's correct, but it does the same work for every order."

#### Intuition

Think of the missing amount as the state. From 7, taking a 3 leads to the same question for 4.

Trying a choice, going deeper, and then taking the choice back is called **backtracking**. All calls share the list `chosen`. So each call has to remove the number that it added.

This is the search for `candidates = [3, 2, 7]`, `target = 7`. Each box shows the chosen numbers and the amount that is still missing. The picture leaves out the 13 calls in which the amount dropped below 0.

```mermaid title="Every order is tried: the same three numbers are found three times"
flowchart TD
    R["7 missing"] --> A["3: 4 missing"]
    R --> B["2: 5 missing"]
    R --> C["7: found"]
    A --> D["3, 3: 1 missing"]
    A --> E["3, 2: 2 missing"]
    B --> F["2, 3: 2 missing"]
    B --> G["2, 2: 3 missing"]
    E --> H["3, 2, 2: found"]
    F --> I["2, 3, 2: found again"]
    G --> J["2, 2, 3: found again"]
    G --> K["2, 2, 2: 1 missing"]
```

Notice that the boxes `3, 2` and `2, 3` hold the same numbers. Everything below them is searched twice.

#### Algorithm

1. `tryEveryOrder(remain, chosen)`: if `remain < 0`, return.
2. If `remain` is 0, add a sorted copy of `chosen` to the set, and return.
3. For each candidate: add it, call the method with `remain − value`, remove it.

#### Why it is correct

- **Only valid combinations:** a combination is saved only when the numbers add up to the target.
- **None is missing:** every sequence of candidates is tried until the sum reaches the target or passes it. All numbers are positive, so a sequence that has passed the target can never come back to it.
- **No repeats:** after sorting, all orders of one combination are equal lists, and a set keeps only one.
- **It ends:** each step lowers `remain` by at least 2.

#### Dry run

`candidates = [3, 2, 7]`, `target = 7`. The first 11 of 25 calls:

| Call | `chosen` | remain | What happens |
|---|---|---|---|
| 1 | `[]` | 7 | try 3 |
| 2 | `[3]` | 4 | try 3 |
| 3 | `[3, 3]` | 1 | try 3, 2 and 7 |
| 4, 5, 6 | `[3, 3, 3]`, `[3, 3, 2]`, `[3, 3, 7]` | −2, −1, −6 | too much each time; undo back to `[3, 3]` |
| | `[3]` | 4 | undo; now try 2 |
| 7 | `[3, 2]` | 2 | try 3 |
| 8 | `[3, 2, 3]` | −1 | too much; undo |
| 9 | `[3, 2, 2]` | 0 | sorted `[2, 2, 3]`: **new in the set**; undo |
| 10 | `[3, 2, 7]` | −5 | too much; undo |
| 11 | `[3, 7]` | −3 | too much; undo back to `[]` |

The other findings:

| Call | `chosen` | Sorted | In the set |
|---|---|---|---|
| 15 | `[2, 3, 2]` | `[2, 2, 3]` | already there |
| 18 | `[2, 2, 3]` | `[2, 2, 3]` | already there |
| 25 | `[7]` | `[7]` | **new** |

#### Java code

```java title="Approach 1: try every candidate at every step (only for small targets)"
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

class Solution {
    public List<List<Integer>> combinationSum(int[] candidates, int target) {
        Set<List<Integer>> found = new LinkedHashSet<>();
        tryEveryOrder(candidates, target, new ArrayList<>(), found);
        return new ArrayList<>(found);
    }

    /** remain is the amount that is still missing. */
    private static void tryEveryOrder(int[] candidates, int remain, List<Integer> chosen, Set<List<Integer>> found) {
        if (remain < 0) return;                          // too much
        if (remain == 0) {
            List<Integer> sorted = new ArrayList<>(chosen);
            Collections.sort(sorted);                    // all orders of one answer look the same
            found.add(sorted);
            return;
        }
        for (int value : candidates) {
            chosen.add(value);
            tryEveryOrder(candidates, remain - value, chosen, found);
            chosen.remove(chosen.size() - 1);            // undo
        }
    }
}
```

#### Time complexity

Let n be the number of candidates, T the target and m the smallest candidate. Let D = T / m, rounded up. No path is longer than D, so at most 20. Each call has up to n branches. That gives at most about **n^D calls**, plus the sorting of each finding, D log D steps.

This bound is far too high for real inputs, but the approach is slow in practice too. The legal input `[2, 3, 4, 5, 34, 38, 39]` with target 40 has 149 combinations. I counted 119,238,596 calls for it. By the rough guide of 10^8 simple steps per second, that is more than a second, for 149 results.

The set adds expected constant time per lookup, apart from the time to hash the list, assuming that the hash codes spread well.

#### Space complexity

**O(D) auxiliary space** for the waiting calls and `chosen`. The set holds only the different combinations, which are the output.

#### The bridge to the next approach

> "The set repairs the output, not the work. All the orders were already searched when it throws them away. I want to build only one order of each combination. By hand, I did this: first everything with a 3, and afterwards never a 3 again. So the picks follow the order of the candidate list. I may stay at the same candidate or move on, but I may not go back."

### Approach 2: Never go back to an earlier candidate

#### What I say out loud

> "My method gets an index `start`. It may use only the candidates from there on. When I pick the candidate at index i, the next call starts at i again, not at i + 1, because I may use the same number once more. So the numbers in each combination follow the order of the list, and each combination has only one such order."

#### Intuition

Compare the three rules for the next call:

```text
next call starts at 0       all orders:  2 2 3,  2 3 2,  3 2 2
next call starts at i       one order, a number may be repeated:  3 2 2
next call starts at i + 1   one order, each number at most once
```

The middle one is what this problem asks for.

Here is the whole search for `[3, 2, 7]`, target 7, as an indented tree. The number behind each list is the missing amount.

```text
[]                7
  [3]             4    may use 3, 2, 7.   7 is too much
    [3, 3]        1    may use 3, 2, 7.   all are too much
    [3, 2]        2    may use 2, 7.      7 is too much
      [3, 2, 2]   0    found
  [2]             5    may use 2, 7.      7 is too much
    [2, 2]        3    may use 2, 7.      7 is too much
      [2, 2, 2]   1    may use 2, 7.      both are too much
  [7]             0    found
```

Notice that nothing below `[2]` contains a 3. The orders `2, 3, 2` and `2, 2, 3` are never built.

This is the technique of [[a9-combinations|Combinations]], with one change: the same index is allowed again.

#### Algorithm

1. `search(start, remain, chosen)`: if `remain < 0`, return. If it is 0, save a copy of `chosen` and return.
2. For each index i from `start` to the end: add the candidate, call `search(i, remain − candidate, chosen)`, remove it.

#### Why it is correct

- **Only valid combinations:** as before, only exact sums are saved.
- **None is missing:** take any valid combination and arrange its numbers in the order of the candidate list, equal ones side by side. Each number then has the same index as the one before or a larger one. So the loop of each call contains it.
- **None appears twice:** the indices along a path never go down. A combination has only one arrangement with that property, because the candidates are all different.

#### Dry run

The same input. All 18 calls:

| Call | `chosen` | start | remain | What happens |
|---|---|---|---|---|
| 1 | `[]` | 0 | 7 | try 3 |
| 2 | `[3]` | 0 | 4 | try 3 |
| 3 | `[3, 3]` | 0 | 1 | try 3, 2 and 7 |
| 4, 5, 6 | with 3, 2, 7 | | −2, −1, −6 | too much each time; undo back to `[3, 3]` |
| 7 | `[3, 2]` | 1 | 2 | undo the second 3, try 2. From now on, start is 1 |
| 8 | `[3, 2, 2]` | 1 | 0 | **save** `[3, 2, 2]`; undo |
| 9 | `[3, 2, 7]` | 2 | −5 | too much; undo |
| 10 | `[3, 7]` | 2 | −3 | too much; undo back to `[]` |
| 11 | `[2]` | 1 | 5 | try 2 |
| 12 | `[2, 2]` | 1 | 3 | try 2 |
| 13 | `[2, 2, 2]` | 1 | 1 | try 2 and 7 |
| 14, 15 | with 2, 7 | | −1, −6 | too much; undo |
| 16 | `[2, 2, 7]` | 2 | −4 | too much; undo |
| 17 | `[2, 7]` | 2 | −2 | too much; undo |
| 18 | `[7]` | 2 | 0 | **save** `[7]`; undo |

10 of the 18 calls end with "too much".

#### Java code

```java title="Approach 2: never go back to an earlier candidate"
import java.util.ArrayList;
import java.util.List;

class Solution {
    public List<List<Integer>> combinationSum(int[] candidates, int target) {
        List<List<Integer>> answers = new ArrayList<>();
        search(candidates, 0, target, new ArrayList<>(), answers);
        return answers;
    }

    /** Only candidates[start] and later ones may be added. remain is what is still missing. */
    private static void search(int[] candidates, int start, int remain, List<Integer> chosen, List<List<Integer>> answers) {
        if (remain < 0) return;                          // too much
        if (remain == 0) {
            answers.add(new ArrayList<>(chosen));        // a copy: chosen keeps changing
            return;
        }
        for (int i = start; i < candidates.length; i++) {
            chosen.add(candidates[i]);
            search(candidates, i, remain - candidates[i], chosen, answers);   // i again: reuse is allowed
            chosen.remove(chosen.size() - 1);            // undo
        }
    }
}
```

#### Time complexity

Let M be the number of different selections (including the empty one) whose sum is at most T. Each of them is reached by exactly one call. Each such call may start up to n calls that go below 0 and return at once. So there are at most (n + 1) · M calls: **O(n · M + D · A)**, where A is the number of answers and D the largest number of picks, for the copies.

For `[2, 3, 4, 5, 34, 38, 39]` with target 40, I counted 7188 calls instead of 119,238,596.

#### Space complexity

**O(D) auxiliary space**, where D is at most 20: the waiting calls and `chosen`.

#### The bridge to the next approach

> "Most of the calls now end with 'too much'. In my example it's 10 of 18. After 3 + 3 with 1 missing, I tried 3, 2 and 7, one after the other, although all of them are too large. If the candidates were sorted, the first one that is too large would tell me that all later ones are too large as well."

### Approach 3: Sort, and stop at the first candidate that is too large (recommended)

#### What I say out loud

> "I sort a copy of the candidates. In the loop, I first look whether the candidate is larger than the missing amount. If so, I leave the loop, because everything behind it is at least as large. So I never make a call with a negative amount, and the check for that disappears."

#### Intuition

```text
sorted:   2    3    7         missing: 4

          2 fits
               3 fits
                    7 > 4     stop. Anything behind it would be larger still
```

Without sorting, a candidate that is too large says nothing about the next one. In `[7, 2, 3]`, the 7 may be too large while the 2 fits.

Leaving out branches that cannot succeed is called **pruning**. (See [[a9-pruning|Pruning]].)

```mermaid title="[2, 3, 7], target 7: nine calls. A box with X is where the loop stops"
flowchart TD
    R["7 missing"] --> A["2: 5 missing"]
    R --> B["3: 4 missing"]
    R --> C["7: found"]
    A --> D["2, 2: 3 missing"]
    A --> E["2, 3: 2 missing, 3 is too large"]
    A --> X1["X: 7 is too large"]
    D --> F["2, 2, 2: 1 missing, 2 is too large"]
    D --> G["2, 2, 3: found"]
    D --> X2["X: 7 is too large"]
    B --> H["3, 3: 1 missing, 3 is too large"]
    B --> X3["X: 7 is too large"]
```

Notice that there are still dead ends, such as `2, 2, 2`. Whether an amount of 1 can be reached is not known in advance. Only the overshooting calls are gone.

#### Algorithm

1. Sort a copy of the candidates.
2. `search(start, remain, chosen)`: if `remain` is 0, save a copy and return.
3. For each index i from `start`: if `sorted[i] > remain`, leave the loop. Otherwise add the number, call `search(i, remain − sorted[i], chosen)`, remove it.

#### Why it is correct

Compared with Approach 2, only calls with a negative amount are left out, and those never save anything. The `break` is safe, because in a sorted array all later candidates are larger than the one that did not fit. The order of the candidates does not matter for the argument "each combination has one arrangement", so sorting them changes nothing there.

**The 20-second version to say to the interviewer:**

> "I build every combination in non-decreasing order. The next call starts at the same index, so a number may repeat, but I never go back, so each combination is built once. The array is sorted, so when a candidate is larger than the missing amount, all later ones are too, and I stop the loop. Each pick lowers the amount by at least 2, so the recursion is at most 20 picks deep."

#### Dry run

`candidates = [3, 2, 7]`, sorted `[2, 3, 7]`, `target = 7`. All 9 calls:

| Call | `chosen` | start | remain | What happens |
|---|---|---|---|---|
| 1 | `[]` | 0 | 7 | try 2 |
| 2 | `[2]` | 0 | 5 | try 2 |
| 3 | `[2, 2]` | 0 | 3 | try 2 |
| 4 | `[2, 2, 2]` | 0 | 1 | 2 > 1: stop. Undo: `[2, 2]` |
| 5 | `[2, 2, 3]` | 1 | 0 | **save**. Undo: `[2, 2]`; 7 > 3: stop. Undo: `[2]` |
| 6 | `[2, 3]` | 1 | 2 | 3 > 2: stop. Undo: `[2]`; 7 > 5: stop. Undo: `[]` |
| 7 | `[3]` | 1 | 4 | try 3 |
| 8 | `[3, 3]` | 1 | 1 | 3 > 1: stop. Undo: `[3]`; 7 > 4: stop. Undo: `[]` |
| 9 | `[7]` | 2 | 0 | **save**. Undo: `[]` |

The result is `[[2, 2, 3], [7]]`.

#### Java code

```java title="Approach 3: sort, and stop at the first candidate that is too large (recommended)"
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

class Solution {
    public List<List<Integer>> combinationSum(int[] candidates, int target) {
        int[] sorted = candidates.clone();               // leave the caller's array alone
        Arrays.sort(sorted);
        List<List<Integer>> answers = new ArrayList<>();
        search(sorted, 0, target, new ArrayList<>(), answers);
        return answers;
    }

    /** Only sorted[start] and later ones may be added. remain is what is still missing. */
    private static void search(int[] sorted, int start, int remain, List<Integer> chosen, List<List<Integer>> answers) {
        if (remain == 0) {
            answers.add(new ArrayList<>(chosen));        // a copy: chosen keeps changing
            return;
        }
        for (int i = start; i < sorted.length; i++) {
            if (sorted[i] > remain) break;               // all later values are larger still
            chosen.add(sorted[i]);
            search(sorted, i, remain - sorted[i], chosen, answers);   // i again: reuse is allowed
            chosen.remove(chosen.size() - 1);            // undo
        }
    }
}
```

`remain` is a parameter, so each call has its own value, and there is nothing to undo for it. Only `chosen` is shared.

#### Time complexity

**O(n log n + M + D · A)**. The parts:

- Sorting: n log n.
- The calls: exactly M, one for every selection with a sum of at most T. In each call, the loop makes one step per further call, plus at most one step for the `break`. So all loops together take O(M) steps.
- The copies: A answers with at most D numbers.

**How large is M?** You often hear the bound n^(T/m), with m as the smallest candidate: at most n branches, at most T/m picks deep. It is correct, but for n = 30, T = 40 and m = 2 it says 30^20, which is useless.

A better bound comes from the limits. Take any selection of numbers from 2 to 40 with a sum of at most 40. Fill it up with ones until the sum is exactly 40. This gives one way to write 40 as a sum of positive whole numbers, and each way comes from one selection. The number of these ways is known: 40 has 37,338 **partitions**. So M ≤ 37,338 for every legal input. I checked it by running the code with all numbers from 2 to 40: 37,338 calls.

With the promise of fewer than 150 combinations, the inputs are smaller still. For `[2, 3, 4, 5, 34, 38, 39]` with target 40, I counted 1760 calls. The largest number that I found with a search over legal inputs was 2700.

If the target and the number of candidates may both grow, M can grow faster than any polynomial in T, and so can the output.

#### Space complexity

**O(n + D) auxiliary space**: the sorted copy, at most D + 1 = 21 waiting calls, and `chosen` with at most 20 numbers. The output is not counted.

#### The bridge to the alternative

> "For one target, this is what I'd give. But if somebody asks for all targets from 1 to 40 with the same candidates, I'd search again and again. The missing amounts repeat, too: 2 + 2 + 2 and 3 + 3 both leave 1. So I could store the combinations for every amount and build the larger amounts from the smaller ones."

### Alternative: Store the combinations for every sum

#### What I say out loud

> "I keep a list of combinations for each sum from 0 to the target. I bring in one candidate after the other. For each sum, I take the combinations for `sum − value` and add the value to them. At the end, I have the answers for all targets at once. It costs memory, because I keep them all."

#### Intuition

If the last number is `value`, the numbers before it add up to `sum − value`. Solving each smaller sum once and reusing the results is called **dynamic programming**. (See [[a11-knapsack|Knapsack]].)

The order of the loops matters. The candidates are in the outer loop. So all 3s are placed before the first 2 comes in, and each combination is built in one order only.

```text
candidate 7 comes in, target 7:

sum 0:  []             -> append 7 ->      sum 7:  [3, 2, 2]  (was there)
                                                   [7]        (new)
```

#### Algorithm

1. Make a list for each sum from 0 to T. The list for 0 holds the empty combination.
2. For each candidate, and for each sum from `value` up to T: copy each combination for `sum − value`, append `value`, and add it to the list for `sum`.
3. Return the list for T.

The sums go upwards, so the list for `sum − value` may already contain combinations with `value`. That is how a candidate is used more than once.

#### Why it is correct

The invariant: after some candidates are handled, the list for each sum holds all combinations of these candidates with that sum, each once. A new candidate splits the combinations into two kinds. Those without it are already in the list. Those with it end with it, and without this last number they are combinations for `sum − value`.

#### Dry run

`candidates = [3, 2, 7]`, `target = 7`. The lists after each candidate:

| Sum | after 3 | after 2 | after 7 |
|---|---|---|---|
| 0 | `[]` | `[]` | `[]` |
| 1 | none | none | none |
| 2 | none | `[2]` | `[2]` |
| 3 | `[3]` | `[3]` | `[3]` |
| 4 | none | `[2, 2]` | `[2, 2]` |
| 5 | none | `[3, 2]` | `[3, 2]` |
| 6 | `[3, 3]` | `[3, 3]`, `[2, 2, 2]` | `[3, 3]`, `[2, 2, 2]` |
| 7 | none | `[3, 2, 2]` | `[3, 2, 2]`, `[7]` |

#### Java code

```java title="Alternative: store the combinations for every sum"
import java.util.ArrayList;
import java.util.List;

class Solution {
    public List<List<Integer>> combinationSum(int[] candidates, int target) {
        List<List<List<Integer>>> bySum = new ArrayList<>();   // bySum.get(s): the combinations with sum s
        for (int sum = 0; sum <= target; sum++) bySum.add(new ArrayList<>());
        bySum.get(0).add(new ArrayList<>());             // sum 0: choose nothing
        for (int value : candidates) {                   // one candidate after the other
            for (int sum = value; sum <= target; sum++) {
                for (List<Integer> smaller : bySum.get(sum - value)) {
                    List<Integer> longer = new ArrayList<>(smaller);
                    longer.add(value);
                    bySum.get(sum).add(longer);
                }
            }
        }
        return bySum.get(target);
    }
}
```

#### Time complexity

**O(n · T + D · M)**: the two outer loops, and one copy of at most D numbers for each of the M stored combinations. For a single target, that is more copying than in Approach 3, which copies only the answers.

#### Space complexity

**O(T + D · M) auxiliary space**: the combinations for all smaller sums are kept, although only those for T are wanted.

## 5. Comparison table

n = number of candidates. T = target. m = smallest candidate. D = T / m rounded up, the largest number of picks, at most 20. M = number of selections with a sum of at most T, at most 37,338 here. A = number of answers, fewer than 150.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Try every candidate at every step | O(n^D · D log D), hash codes spread well | O(n^D · D · (log D + A)), all hash codes equal | O(D) |
| 2. Never go back to an earlier candidate | O(n · M + D · A) | O(n · M + D · A) | O(D) |
| 3. Sort, and stop at the first one that is too large | O(n log n + M + D · A) | O(n log n + M + D · A) | O(n + D) |
| Alternative: store the combinations for every sum | O(n · T + D · M) | O(n · T + D · M) | O(T + D · M) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Try every candidate at every step | The most direct idea | Searches every order; 119 million calls for a legal input | Only as a first thought, and as a test for small targets |
| 2. Never go back to an earlier candidate | Each combination once; no sorting | Many calls that overshoot | If the order of the input must be kept in the output |
| 3. Sort, and stop at the first one that is too large | No overshooting call; short | You must sort, or the `break` is wrong | The answer |
| Alternative: store the combinations for every sum | Answers all targets up to T at once | Keeps everything in memory | Many targets, or as a step towards counting |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. The index rule gives the correct result, and the sorting makes the search shorter with two extra lines.

**Is it optimal?** It is not in proportion to the output, because dead ends such as 2 + 2 + 2 remain. With a table that says which amounts can be reached from which index, these could be avoided too. For at most a few thousand calls, that is not worth it. Listing all combinations takes at least the time to write them down, and their number can grow very fast with T.

**When another one is better:** if only the number of combinations is wanted, use dynamic programming with numbers instead of lists. See the follow-ups.

**When to stop:** when you have explained the index `i` and the `break`. These two points are what the problem is about.

## 7. Interview script: code it and test it

### What I say while coding

> "I sort a copy, so the caller's array stays as it is."

> "The helper gets the sorted array, the start index, the missing amount, the numbers chosen so far, and the result list."

> "If nothing is missing, I save a copy of `chosen` and return."

> "In the loop, the `break` comes first. After it, I know that the number fits, so the amount never gets negative."

> "Now the important argument: I pass `i`, not `i + 1`. The same candidate may be used again. And I don't pass 0, because then I'd get every order."

> "After the call, I remove the last number."

### Testing out loud

**Normal case, Example 1:** `[2, 3, 6, 7]`, target 7. 2, 2, 2 leaves 1: stop. 2, 2, 3 leaves 0: save. 2, 3 leaves 2, and 3 is too large. 3, 3 leaves 1. 6 leaves 1. 7: save. Two combinations, 10 calls. Correct.

**Target smaller than all, `[2, 5, 7]` with 1:** the first loop stops at once, because 2 > 1. Empty list, 1 call. Correct.

**No combination, `[2, 4, 6]` with 5:** 2 leaves 3, 2 + 2 leaves 1, 4 leaves 1, and 6 is too large. Empty list, 4 calls. Correct.

**The candidate is the target, `[40]` with 40:** 40 is not larger than 40, so it is taken, and nothing is missing. `[[40]]`. Correct.

**The longest combination, `[2]` with 40:** twenty 2s, 21 calls inside each other. One combination. Correct.

**Unsorted, `[8, 3, 5]` with 8:** sorted `[3, 5, 8]`. 3 + 3 leaves 2: stop. 3 + 5: save. 5 leaves 3: stop. 8: save. `[[3, 5], [8]]`. Correct.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | Order does not matter, reuse allowed, all positive |
| Example | 3 min | A small case by hand, including a dead end |
| First version in words | 3 min | Every candidate at every step, repeats through order |
| Improve | 5 min | The start index, then sorting and the `break` |
| Code | 7–8 min | Sort, helper, undo |
| Trace | 5 min | Example 1 until the first 3 is chosen at the top |
| Challenges and follow-ups | the rest, about 15 min | Running time, each number once, counting |

**Where the time should go:** into the sentence why the next call starts at `i`. Say what would happen with 0 and with `i + 1`. It takes half a minute and shows that you know the whole family of problems.

**If you get stuck:**

1. Write Approach 1 and print the findings without the set. The repeats show you what has to be forbidden.
2. If you do not see how to forbid them, ask: "After I have tried everything with a 3, do I need the 3 again?"
3. If the recursion does not end, look at the amount. It must be passed on as a smaller number, and there must be a stop for "too much".
4. For the running time, start with the depth: T divided by the smallest candidate.

## 9. Interviewer challenges

### About correctness

#### Why do you pass `i` and not `i + 1`?

**What they are testing:** whether the central decision was made on purpose.

**How to reason:** say what each possible value would mean.

**What I say:** "`i` means that the next pick may be the same candidate or a later one. That's the rule 'use a number as often as you like', combined with one fixed order. With `i + 1`, each number could be used once at most, and Example 1 would return only `[7]`. With 0, I could go back, and I'd get 2, 2, 3 in three orders."

**Nuance:** `i + 1` is right for [[nc-combination-sum-ii|Combination Sum II]], where every element may be used once. There, equal values in the input need an extra rule.

#### Why is `break` allowed here? Couldn't a later candidate still fit?

**What they are testing:** whether you know which condition your shortcut depends on.

**How to reason:** ask what is known about the later candidates.

**What I say:** "The array is sorted, so every later candidate is larger. If this one doesn't fit into the missing amount, none of them does. Without sorting that would be wrong: for `[6, 2, 3]` with target 5, the loop would stop at the 6 and return nothing, although 2 + 3 fits."

**Nuance:** Examples 1 and 2 are already sorted. So forgetting to sort is not discovered by the examples.

### About complexity

#### What is the running time?

**What they are testing:** whether you can say something honest about an exponential search.

**How to reason:** begin with depth and branches. Then say how good that bound is.

**What I say:** "A simple upper bound is n to the power of T divided by the smallest candidate. It's far too high, because the picks can't go back and may not overshoot. More precisely, there's one call for each selection with a sum of at most T. With values from 2 on and a target of at most 40, that's at most 37,338 calls. In general the number grows very fast with the target."

**Nuance:** the promise "fewer than 150 combinations" limits the output, not the search. For an odd target with only even candidates, the output is empty, but the search still visits all selections below the target.

#### What if a candidate could be 0, or negative?

**What they are testing:** whether you know why your recursion ends.

**How to reason:** find the argument for termination, and check whether it still holds.

**What I say:** "My recursion ends because each pick makes the missing amount smaller. With a 0, the amount stays the same and the calls would go on forever. The problem itself breaks as well: 7 and 7 + 0 and 7 + 0 + 0 would all be valid, so there would be infinitely many combinations. With negative numbers it's similar, for example +3 and −3."

**Nuance:** if each number could be used only once, zeros and negative numbers would be possible. But then the `break` would no longer be correct, because a sum that is too large could come down again.

## 10. Follow-up questions the interviewer might ask

**"I only need the number of combinations."**
Keep a number per sum instead of a list, with the candidates in the outer loop: `ways[sum] += ways[sum − value]`. O(n · T) time, O(T) memory. That is [[nc-coin-change-ii|Coin Change II]].

**"Count the sequences, where the order matters."**
Exchange the two loops: for each sum, go through all candidates as the last number. O(n · T) time, O(T) memory. That is [[nc-combination-sum-iv|Combination Sum IV]].

**"Find the combination with the fewest numbers."**
Store the smallest count for each sum, and which number was used last. O(n · T) time, O(T) memory. That is [[nc-coin-change|Coin Change]].

**"Each candidate may be used only once, and the input may contain equal values."**
Pass `i + 1`, and skip equal values within one loop. Worked out in [[nc-combination-sum-ii|Combination Sum II]]. At most 2^n selections, O(n) extra space.

**"Exactly k numbers."**
Pass the number of picks that are left. Save only if both the amount and the picks are 0, and stop as soon as one of them is used up. The recursion is at most k deep, so O(k) extra space besides the sorted copy. The number of calls can only become smaller.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Relying on a set to remove repeats.** The result is right, but the time is spent before the set sees anything: for `[2, 3, 4, 5, 34, 38, 39]` with target 40, that is 119 million calls instead of 1760.
- **Taking the largest candidate first and being content with one solution.** The problem asks for all combinations, so every choice has to be tried.
- **Giving 2^n as the running time.** That would fit if each candidate were taken or not taken. Here a candidate can be taken many times, so the target matters more than n.

### Implementation mistakes

Every result below comes from running the mistake.

> [!MISTAKE] Passing `i + 1`
> Example 1 gives `[[7]]`, and Example 2 gives `[[3, 5]]`. All combinations with a repeated number are missing.

> [!MISTAKE] Using `break` without sorting
> `[6, 2, 3]` with target 5 gives an empty list instead of `[[2, 3]]`. Examples 1, 2 and 3 are sorted and still come out right.

- **Passing 0 or `start`:** Example 1 gives `[2, 2, 3]`, `[2, 3, 2]`, `[3, 2, 2]` and `[7]`.
- **`sorted[i] >= remain` in the `break`:** the number that would make the sum exact is refused. All results are empty.
- **Saving `chosen` without a copy:** Example 1 gives two empty lists.
- **No check for a negative amount in Approach 2:** the calls never end, and Java throws a `StackOverflowError`.
- **Exchanged loops in the alternative:** then the order counts, and `[3, 2, 7]` with target 7 gives four lists instead of two.

## 12. Pattern recognition

**The pattern:** choose numbers with a running sum. A start index fixes the order, and the missing amount says when to stop. Whether the next call gets `i` or `i + 1` decides if a number may be repeated.

**Signals in the problem statement:**

- "All combinations that sum to …".
- "Unlimited number of times" or "at most once".
- Positive numbers and a small target.
- A promise that the output is small.

**Related problems in this list:**

- [[nc-combinations|Combinations]]: a fixed size instead of a fixed sum.
- [[nc-combination-sum-ii|Combination Sum II]]: every element once, with equal values in the input.
- [[nc-coin-change-ii|Coin Change II]]: the same selections, but only counted.
- [[nc-subsets|Subsets]]: the same search without any sum.

**Takeaway:** repeats that come from different orders are avoided by never going back, not by removing them afterwards. And if the numbers are positive, sorted order turns "too large" into "finished".

## 13. 60-second revision card

**Key insight:** never go back to an earlier candidate, so each combination is built in one order. Stay at index `i` to allow reuse. In a sorted array, the first number that is too large ends the loop.

**Invariant:** `chosen` is in non-decreasing order, and its sum plus `remain` is the target.

**Complexity:** one call for each selection with a sum of at most T, at most 37,338 under the given limits. It grows very fast with larger targets. O(n + T / m) auxiliary space, with m as the smallest candidate.

**Code skeleton:**

```java title="Combination sum: start index and sorted stop"
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

class Solution {
    public List<List<Integer>> combinationSum(int[] candidates, int target) {
        int[] c = candidates.clone();
        Arrays.sort(c);
        List<List<Integer>> out = new ArrayList<>();
        go(c, 0, target, new ArrayList<>(), out);
        return out;
    }

    static void go(int[] c, int start, int remain, List<Integer> cur, List<List<Integer>> out) {
        if (remain == 0) { out.add(new ArrayList<>(cur)); return; }
        for (int i = start; i < c.length && c[i] <= remain; i++) {
            cur.add(c[i]);
            go(c, i, remain - c[i], cur, out);
            cur.remove(cur.size() - 1);
        }
    }
}
```

**Main traps:**

- Pass `i`: not 0, not `i + 1`.
- Sort before you use the stop condition.
- `>` and not `>=` for "too large".
- Save a copy, and remove the last number after the call.

**What to say in one breath:** "I sort the numbers and build each combination in non-decreasing order. The next call starts at the same index, so numbers can repeat but no combination comes twice. If a number is larger than the missing amount, I stop the loop, because all later ones are too. Each pick lowers the amount by at least 2, so the recursion is at most 20 picks deep."
