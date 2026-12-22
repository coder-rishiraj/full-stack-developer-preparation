---
problemId: nc-combination-sum-ii
title: Combination Sum II
source: neetcode
sourceUrl: https://leetcode.com/problems/combination-sum-ii/
difficulty: medium
patterns: [backtracking, recursion, sorting]
relatedLessons: [a9-combination-sum, a9-combinations, a9-subsets, a9-pruning]
companies: []
timeToSolve: 25
---

## 1. Problem restatement

You get a list of positive numbers and a target. The list may contain the same value several times. Pick numbers from the list so that their sum is exactly the target. Each number in the list may be used at most once. So if the list has two 1s, you may use the value 1 up to two times.

Return all different combinations. Two combinations are the same if they contain the same values equally often. It does not matter which of the two 1s was used.

**Example 1**

- Input: `candidates = [10, 1, 2, 7, 6, 1, 5]`, `target = 8`
- Output: `[[1, 1, 6], [1, 2, 5], [1, 7], [2, 6]]`
- Why: `[1, 1, 6]` uses both 1s. `[1, 7]` can be made with the first 1 or with the second one, but it is listed once.

**Example 2**

- Input: `candidates = [2, 5, 2, 1, 2]`, `target = 5`
- Output: `[[1, 2, 2], [5]]`
- Why: three different pairs of 2s lead to `[1, 2, 2]`. It still counts once.

**What the problem statement guarantees**

- There are between 1 and 100 numbers, each between 1 and 50.
- The target is between 1 and 30.
- The result must not contain the same combination twice.

## 2. Practice first

If you have not solved this problem yet, stop here and try it. Everything below this section stays hidden until you ask for it.

**How to practise**

1. Set a timer for 25 minutes and talk out loud.
2. Solve `[2, 1, 2, 1]` with target 4 by hand. There are two combinations.
3. Write down every way in which you could have found one of them twice.
4. Code it, and run both examples. Look for repeats, and look for missing combinations.
5. Then test 30 equal numbers. Does your program still finish at once?

> [!HINT] Hint 1: a small nudge
> Two equal numbers in the list are not different for the result. When does it make a difference which of them you take, and when does it not?

> [!HINT] Hint 2: the kind of tool you need
> Bring equal numbers next to each other by sorting. Then use a method that adds one number, calls itself for the numbers behind it, and removes the number again.

> [!HINT] Hint 3: almost the whole plan
> In the loop that chooses the next number, do not try the same value twice. If the current number equals the one before it, and it is not the first number that this loop looks at, skip it. Stop the loop when a number is larger than the missing amount. The next call starts one position further.

**Check yourself before revealing the walkthrough**

- [ ] Example 1 gives four combinations, and `[1, 1, 6]` is one of them
- [ ] Example 2 gives `[1, 2, 2]` once
- [ ] 100 numbers with the value 1 and target 30 finish at once
- [ ] I can say why the first number of a loop is never skipped

## 3. Interview script: understand the problem (≈3 min)

**Me:** I choose numbers from the list with a given sum. Each entry can be used once. And the list can contain equal values?

**Interviewer:** Yes. That's the interesting part.

**Me:** So with two 1s in the list, a combination may contain two 1s, but not three.

**Interviewer:** Right.

**Me:** And if I can build `[1, 7]` with either of the 1s, I return it once. What counts is the values, not the positions.

**Interviewer:** Exactly. No combination twice.

**Me:** Is the order inside a combination important, or the order of the list?

**Interviewer:** Neither.

**Me:** How long can the list be?

**Interviewer:** Up to 100 numbers. The target is at most 30.

**Me:** 100 numbers have 2^100 subsets, so I can't try all of them. But the target is small. Since all numbers are at least 1, a combination has at most 30 numbers. And numbers above 30 can never be used, although the list may contain values up to 50.

Let me do `[2, 1, 2, 1]` with target 4. Sorted, that's 1, 1, 2, 2. With both 1s, I need another 2: `[1, 1, 2]`. There are two 2s to choose from, but that's the same combination. With one 1, 3 is missing: a 2 leaves 1, and the next 2 is too large. Without any 1: `[2, 2]`. So two combinations.

**Interviewer:** How would you avoid finding `[1, 1, 2]` twice?

**Me:** A set would work, but it hides the repeated work. I'd rather have a rule by which the second 2 isn't even tried when the first 2 has already been tried at the same place. The rule must still allow `[2, 2]`. That's what I have to be careful about.

### Given constraints

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ number of candidates ≤ 100 | Trying all 2^n subsets is impossible for large inputs. |
| 1 ≤ candidates[i] ≤ 50 | All numbers are positive, so a sum that is too large stays too large. Values above the target are useless. |
| 1 ≤ target ≤ 30 | A combination has at most 30 numbers. The search never gets deeper than that. |
| Each number at most once | After using a position, I move on to a later one. |
| No combination twice | Equal values need a rule, or a set. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Combinations are compared by values, not by positions | With many equal values, one combination can be made in a huge number of ways. I must not walk through all of them. |
| Any order, inside and outside | I may sort the numbers. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The caller's array should not be changed | I sort a copy. |

### Edge cases I will keep in mind

- All numbers equal: `[1, 1, 1, 1, 1, 1]` with 3. There is one combination.
- No sum fits: `[2, 2, 2]` with 5.
- All numbers together are too small: `[1, 2]` with 4.
- Every number is larger than the target: `[50, 40]` with 30.
- One number that is the target: `[5]` with 5.
- 100 equal numbers: a careless search never finishes.

## 4. Think out loud: from first idea to best solution

> "The definition says: subsets with a given sum. So the first version tries all subsets and removes repeats with a set. That dies at about 25 numbers. Next, I sort, build the combinations from small to large, and stop when the sum gets too large. That's far better, but many equal values still give the same combination again and again. So the last step is a rule that never tries the same value twice at the same place. Then no set is needed."

### Approach 1: Try all subsets (too slow)

#### What I say out loud

> "For each number I decide: take it or leave it. After the last number, I check whether the missing amount is 0. If so, I put a sorted copy into a set, so that equal combinations count once. That's 2^n subsets. With 100 numbers it's hopeless, but it's correct for small inputs."

#### Intuition

There is one decision per position in the list. Taking a number, going on, and then taking it back to try the other option is called **backtracking**.

The order in the list decides how a combination looks: `[2, 1, 1]` and `[1, 2, 1]` are the same combination, found at different positions. Sorting each finding makes them equal, and the set drops the second one.

```text
position:    0   1   2   3
value:       2   1   2   1        target 4

take 0, 1, 3:      2, 1, 1        sorted 1, 1, 2      new
take 0, 2:         2, 2           sorted 2, 2         new
take 1, 2, 3:      1, 2, 1        sorted 1, 1, 2      already there
```

These are the only three of the 16 subsets with the sum 4.

#### Algorithm

1. `allSubsets(i, remain, chosen)` decides about position i and all later ones.
2. If i is behind the last position: when `remain` is 0, add a sorted copy of `chosen` to the set. Return.
3. Add `candidates[i]`, call the method for i + 1 with the smaller amount, remove it.
4. Call the method for i + 1 without the number.

#### Why it is correct

Every subset of positions is one path of yes and no, so all are tried. A combination is saved exactly when its sum is the target. Sorted lists of equal combinations are equal, so the set keeps one of each.

#### Dry run

`candidates = [2, 1, 2, 1]`, `target = 4`. The first subsets, in the order in which they are completed:

| Subset | remain | What happens |
|---|---|---|
| `[2, 1, 2, 1]` | −2 | not 0; undo the last 1 and leave it out |
| `[2, 1, 2]` | −1 | not 0; undo the second 2 and leave it out |
| `[2, 1, 1]` | 0 | sorted `[1, 1, 2]`: **new in the set** |
| `[2, 1]` | 1 | not 0; undo the first 1 and leave it out |
| `[2, 2, 1]` | −1 | not 0 |
| `[2, 2]` | 0 | **new in the set** |
| `[2, 1]` | 1 | not 0. This time with the 1 from position 3 |
| `[2]` | 2 | not 0; undo the first 2 and leave it out |

Of the other 8 subsets, only one has the right sum: `[1, 2, 1]`. Sorted, it is `[1, 1, 2]`, which is already in the set. In total there are 16 subsets and 31 calls for 2 combinations.

#### Java code

```java title="Approach 1: try all subsets (only for small n)"
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

class Solution {
    public List<List<Integer>> combinationSum2(int[] candidates, int target) {
        Set<List<Integer>> found = new LinkedHashSet<>();
        allSubsets(candidates, 0, target, new ArrayList<>(), found);
        return new ArrayList<>(found);
    }

    /** Decides about candidates[i] and all later ones: leave out or take. */
    private static void allSubsets(int[] candidates, int i, int remain, List<Integer> chosen, Set<List<Integer>> found) {
        if (i == candidates.length) {
            if (remain == 0) {
                List<Integer> sorted = new ArrayList<>(chosen);
                Collections.sort(sorted);                // equal combinations now look equal
                found.add(sorted);
            }
            return;
        }
        chosen.add(candidates[i]);
        allSubsets(candidates, i + 1, remain - candidates[i], chosen, found);   // take it
        chosen.remove(chosen.size() - 1);                // undo
        allSubsets(candidates, i + 1, remain, chosen, found);                   // leave it out
    }
}
```

#### Time complexity

Let n be the number of candidates. There are 2^n subsets and 2^(n+1) − 1 calls. Sorting a finding takes at most n log n steps. So the time is **O(2^n · n log n)** in expectation, assuming that the hash codes in the set spread well. In most cases only a few subsets have the right sum, and 2^n is the part that counts.

n = 20 needs about 2 million calls. n = 100 would need more than 10^30.

#### Space complexity

**O(n) auxiliary space**: n + 1 waiting calls and the list `chosen`. The set holds the different combinations, which are the output.

#### The bridge to the next approach

> "The search goes on even when the sum is already too large, or when it's reached. All numbers are positive, so a sum that is too large can't be repaired. If the numbers are sorted, I can stop as soon as the next one doesn't fit. That limits the depth to the target, 30, and not to n."

### Approach 2: Sort and stop early, with a set (too slow for many equal values)

#### What I say out loud

> "I sort a copy. Then I build each combination from small to large: my method gets a start position and tries each later number as the next one. The next call starts one position further, so each number is used once. If a number is larger than the missing amount, I leave the loop. Equal combinations are still found several times, so I keep the set."

#### Intuition

A loop that chooses the next number, with a start position for the next call: this is the technique of [[a9-combinations|Combinations]]. Cutting off what cannot succeed is called **pruning**. (See [[a9-pruning|Pruning]].)

Here is the whole search for the sorted list. I call the two 1s `1a` and `1b`, and the two 2s `2a` and `2b`. The program does not know these names; for it they are equal.

```text
[]                       4 missing
  [1a]                   3 missing
    [1a, 1b]             2 missing
      [1a, 1b, 2a]       found
      [1a, 1b, 2b]       found again
    [1a, 2a]             1 missing, 2b is too large
    [1a, 2b]             1 missing, same as the line above
  [1b]                   3 missing, same start as [1a]
    [1b, 2a]             1 missing, 2b is too large
    [1b, 2b]             1 missing, same as the line above
  [2a]                   2 missing
    [2a, 2b]             found
  [2b]                   2 missing, same start as [2a]
```

Notice where the repeats come from. Below the same parent, there are two children with the same value: `[1a, 1b, 2a]` and `[1a, 1b, 2b]`, or `[1a]` and `[1b]`.

#### Algorithm

1. Sort a copy of the candidates.
2. `searchWithRepeats(start, remain, chosen)`: if `remain` is 0, add a copy of `chosen` to the set and return.
3. For each i from `start`: if `sorted[i] > remain`, leave the loop. Otherwise add the number, call the method with `i + 1` and the smaller amount, and remove it.

#### Why it is correct

- **Only valid combinations:** the sum is exact, and each position is used at most once, because the positions only go up.
- **None is missing:** the positions of any valid combination, in increasing order, form a path of the search. Its sums never exceed the target, so the `break` never cuts it.
- **No repeats in the result:** the list is sorted, so `chosen` is always in non-decreasing order. Equal combinations are equal lists, and the set keeps one.

#### Dry run

`candidates = [2, 1, 2, 1]`, sorted `[1, 1, 2, 2]`, `target = 4`. All 13 calls:

| Call | `chosen` | remain | What happens |
|---|---|---|---|
| 1 | `[]` | 4 | the loop goes over all four numbers |
| 2 | `[1]` | 3 | start 1 |
| 3 | `[1, 1]` | 2 | start 2 |
| 4 | `[1, 1, 2]` | 0 | **new in the set**; undo |
| 5 | `[1, 1, 2]` | 0 | with the other 2: already in the set; undo back to `[1]` |
| 6 | `[1, 2]` | 1 | 2 > 1: stop; undo |
| 7 | `[1, 2]` | 1 | with the other 2: nothing left to try; undo back to `[]` |
| 8 | `[1]` | 3 | the other 1, start 2 |
| 9, 10 | `[1, 2]` twice | 1 | nothing found; undo |
| 11 | `[2]` | 2 | start 3 |
| 12 | `[2, 2]` | 0 | **new in the set**; undo back to `[]` |
| 13 | `[2]` | 2 | the other 2: nothing left to try; undo |

#### Java code

```java title="Approach 2: sort and stop early, with a set (only for small numbers of equal values)"
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

class Solution {
    public List<List<Integer>> combinationSum2(int[] candidates, int target) {
        int[] sorted = candidates.clone();               // leave the caller's array alone
        Arrays.sort(sorted);
        Set<List<Integer>> found = new LinkedHashSet<>();
        searchWithRepeats(sorted, 0, target, new ArrayList<>(), found);
        return new ArrayList<>(found);
    }

    /** Only sorted[start] and later ones may be added. remain is what is still missing. */
    private static void searchWithRepeats(int[] sorted, int start, int remain, List<Integer> chosen, Set<List<Integer>> found) {
        if (remain == 0) {
            found.add(new ArrayList<>(chosen));          // the set drops repeats
            return;
        }
        for (int i = start; i < sorted.length; i++) {
            if (sorted[i] > remain) break;               // all later values are at least as large
            chosen.add(sorted[i]);
            searchWithRepeats(sorted, i + 1, remain - sorted[i], chosen, found);
            chosen.remove(chosen.size() - 1);            // undo
        }
    }
}
```

#### Time complexity

The number of calls is the number of subsets of positions with a sum of at most T, where T is the target. Let S be this number. Together with sorting, copying and hashing the findings, which costs at most min(n, T) steps each, the time is **O(n log n + min(n, T) · S)** in expectation, assuming that the hash codes spread well. S can be as large as 2^n.

With only different values, S is small. With equal values it explodes. I counted the calls for lists that contain only 1s:

| Numbers | Target | Calls | Different combinations |
|---|---|---|---|
| 10 | 5 | 638 | 1 |
| 20 | 10 | 616,666 | 1 |
| 22 | 11 | 2,449,868 | 1 |

For 100 ones and target 30, the one combination could be found in "100 choose 30" ways, more than 10^25.

#### Space complexity

**O(n) auxiliary space** for the sorted copy, plus min(n, T) + 1 waiting calls and `chosen`. The set holds the output.

#### The bridge to the next approach

> "The repeats all come from one place. In one loop, I try a value, and then I try the same value again from the next position. The second attempt can't find anything new: behind the second 1 there are fewer numbers than behind the first 1. Everything it can build, the first one could build too. So in one loop, I should try each value only once. The array is sorted, so equal values are neighbours, and I can see a repeat by looking one position to the left."

### Approach 3: Skip equal values within one loop (recommended)

#### What I say out loud

> "The same search, with one more line. If the number equals the one before it, and it's not the first number of this loop, I skip it. The condition is `i > start`. The first number of a loop is never skipped, even if it equals the number that the caller took. That's how a combination like 1, 1, 6 is still possible."

#### Intuition

There are two situations in which `sorted[i]` equals `sorted[i − 1]`. They look the same in the array, but they mean different things.

```text
sorted:      1a  1b  2a  2b

Side by side: one loop, two attempts for the same place.
    []  ->  [1a]      first attempt
    []  ->  [1b]      i > start: the loop has already tried a 1. Skip

Below each other: two different calls, two different places.
    [1a]  ->  [1a, 1b]    i == start: the first attempt of this loop. Keep
```

In the second case, `1a` is not a competitor of `1b`. It is already in the combination.

So the question is not "does this value equal its left neighbour?", but "has **this loop** already tried this value?". The loop started at `start`. If `i > start`, the left neighbour belongs to this loop, so it was tried or skipped for the same reason. If `i == start`, the left neighbour belongs to an earlier call.

```mermaid title="Sorted 1, 1, 2, 2 with target 4: seven calls. A box with X is skipped"
flowchart TD
    R["4 missing"] --> A["1: 3 missing"]
    R --> X1["X: second 1"]
    R --> B["2: 2 missing"]
    R --> X2["X: second 2"]
    A --> C["1, 1: 2 missing"]
    A --> D["1, 2: 1 missing"]
    A --> X3["X: second 2"]
    C --> E["1, 1, 2: found"]
    C --> X4["X: second 2"]
    B --> F["2, 2: found"]
```

Notice that both `1, 1` and `2, 2` exist. Equal values may stand below each other, but never side by side under the same parent.

#### Algorithm

1. Sort a copy of the candidates.
2. `search(start, remain, chosen)`: if `remain` is 0, save a copy and return.
3. For each i from `start`:
   - if `sorted[i] > remain`, leave the loop;
   - if `i > start` and `sorted[i] == sorted[i − 1]`, go on with the next i;
   - otherwise add the number, call `search(i + 1, remain − sorted[i], chosen)`, remove it.

#### Why it is correct

**No combination appears twice.** The children of one call have different values. So two different paths have a first place at which their values differ. Since the lists are in sorted order, they are different combinations.

**No combination is missing.** Take a valid combination, for example 1, 1, 2. Among several copies of a value, always use the leftmost ones that are free. Is this path allowed? Look at one of its picks, at position i. Suppose that the left neighbour has the same value. Because we use the leftmost copies, the left neighbour was picked right before, by the caller. So this loop starts at i, and `i == start`. The pick is not skipped.

**Every sum is exact, and each position is used once,** as in Approach 2.

**The 20-second version to say to the interviewer:**

> "Within one loop, I try each value only once. A second equal value has fewer numbers behind it, so it can only repeat what the first one found. I recognise it because the array is sorted and i is greater than start. If i equals start, the equal neighbour was picked by the caller, so I must not skip. That way, different paths always give different combinations, and I don't need a set."

#### Dry run

`candidates = [2, 1, 2, 1]`, sorted `[1, 1, 2, 2]`, `target = 4`.

| Call | `chosen` | start | remain | What the loop does |
|---|---|---|---|---|
| 1 | `[]` | 0 | 4 | i = 0: take 1 |
| 2 | `[1]` | 1 | 3 | i = 1 is the start: take the second 1, although it equals its neighbour |
| 3 | `[1, 1]` | 2 | 2 | i = 2: take 2 |
| 4 | `[1, 1, 2]` | 3 | 0 | **save**; undo: `[1, 1]` |
| | `[1, 1]` | 2 | 2 | i = 3: equal and i > 2, skip. Undo: `[1]` |
| | `[1]` | 1 | 3 | i = 2: take 2 |
| 5 | `[1, 2]` | 3 | 1 | i = 3: 2 > 1, stop. Undo: `[1]` |
| | `[1]` | 1 | 3 | i = 3: equal and i > 1, skip. Undo: `[]` |
| | `[]` | 0 | 4 | i = 1: equal and i > 0, skip. i = 2: take 2 |
| 6 | `[2]` | 3 | 2 | i = 3 is the start: take the second 2 |
| 7 | `[2, 2]` | 4 | 0 | **save**; undo: `[2]`, then `[]` |
| | `[]` | 0 | 4 | i = 3: equal and i > 0, skip |

7 calls instead of 13, 4 skips, and no set.

#### Java code

```java title="Approach 3: skip equal values within one loop (recommended)"
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

class Solution {
    public List<List<Integer>> combinationSum2(int[] candidates, int target) {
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
            if (sorted[i] > remain) break;               // all later values are at least as large
            if (i > start && sorted[i] == sorted[i - 1]) continue;   // this loop already tried the value
            chosen.add(sorted[i]);
            search(sorted, i + 1, remain - sorted[i], chosen, answers);   // i + 1: each position once
            chosen.remove(chosen.size() - 1);            // undo
        }
    }
}
```

#### Time complexity

Let T be the target. Let M be the number of **different** combinations (including the empty one) with a sum of at most T. There is exactly one call for each of them. The loop of one call takes at most n steps, since skipped positions count too. A is the number of answers, and each has at most min(n, T) numbers.

**O(n log n + n · M + min(n, T) · A)**

**How large is M?** It is at most 2^n, but also limited by the target. The ways to write a number as a sum of positive whole numbers are called its **partitions**. Each combination with the sum s is a partition of s. Adding up the numbers of partitions for s = 0, 1, …, 30 gives 28,629. So there are at most 28,629 calls for every legal input, and at most 100 steps in each loop: under 3 million steps. By the rough guide of 10^8 simple steps per second, that is fast.

I ran the code on a list of 100 numbers with as many useful copies of the values 1 to 30 as fit: 28,490 calls and 5562 combinations. For 100 ones and target 30, there are 31 calls.

#### Space complexity

**O(n) auxiliary space** for the sorted copy. In addition, at most min(n, T) + 1 calls wait at the same time, 31 at most, and `chosen` has at most 30 numbers. The output is not counted.

#### The bridge to the alternative

> "The loop still walks over the skipped copies: with 100 ones, that's up to 99 skips in one call. And the skip rule takes some thought. Both disappear if I don't keep the copies at all. I count them: 'there are two 1s and two 2s'. Then the problem becomes the first Combination Sum, but with a limited supply of each number."

### Alternative: Count the copies of each value

#### What I say out loud

> "I count how often each value occurs. Values above the target are left out. Then I search over the values, not over the positions. Taking a value lowers its supply by one, and the next call may use the same value again while there is some left. After the call, I give it back. Each value is tried once per loop, because it exists only once in my table."

#### Intuition

```text
candidates 2, 1, 2, 1     ->     value:    1   2   3   4
                                 supply:   2   2   0   0

[]        supply 2 2      take a 1
[1]       supply 1 2      take a 1
[1, 1]    supply 0 2      no 1 left, take a 2
[1, 1, 2] supply 0 1      found; give the 2 back: supply 0 2
```

There are no equal neighbours any more, so there is nothing to skip.

#### Algorithm

1. Count the values up to the target in an array `supply`.
2. `search(smallest, remain, chosen)`: if `remain` is 0, save a copy and return.
3. For each value from `smallest` to `remain` with a supply above 0: lower the supply, add the value, call `search(value, remain − value, chosen)`, remove the value, raise the supply.

#### Why it is correct

The values along a path never go down, so each combination has one path. The supply makes sure that no value is used more often than it occurs. And every valid combination, written from small to large, respects both rules, so it is found.

#### Dry run

`candidates = [2, 1, 2, 1]`, `target = 4`.

| Call | `chosen` | remain | Supply of 1 and 2 | What happens |
|---|---|---|---|---|
| 1 | `[]` | 4 | 2, 2 | take 1 |
| 2 | `[1]` | 3 | 1, 2 | take 1 |
| 3 | `[1, 1]` | 2 | 0, 2 | no 1 left; take 2 |
| 4 | `[1, 1, 2]` | 0 | 0, 1 | **save**; undo back to `[1]`, supply 1, 2; take 2 |
| 5 | `[1, 2]` | 1 | 1, 1 | the loop from 2 to 1 is empty; undo back to `[]`, supply 2, 2; take 2 |
| 6 | `[2]` | 2 | 2, 1 | take 2 |
| 7 | `[2, 2]` | 0 | 2, 0 | **save**; undo back to `[]`, supply 2, 2 |

The supply is 2, 2 again at the end, as at the start.

#### Java code

```java title="Alternative: count the copies of each value"
import java.util.ArrayList;
import java.util.List;

class Solution {
    public List<List<Integer>> combinationSum2(int[] candidates, int target) {
        int[] supply = new int[target + 1];              // supply[v]: how many copies of v there are
        for (int value : candidates) {
            if (value <= target) supply[value]++;        // larger values can never help
        }
        List<List<Integer>> answers = new ArrayList<>();
        search(supply, 1, target, new ArrayList<>(), answers);
        return answers;
    }

    /** Only values from smallest upwards may be added. remain is what is still missing. */
    private static void search(int[] supply, int smallest, int remain, List<Integer> chosen, List<List<Integer>> answers) {
        if (remain == 0) {
            answers.add(new ArrayList<>(chosen));        // a copy: chosen keeps changing
            return;
        }
        for (int value = smallest; value <= remain; value++) {
            if (supply[value] == 0) continue;            // none, or none left
            supply[value]--;
            chosen.add(value);
            search(supply, value, remain - value, chosen, answers);
            chosen.remove(chosen.size() - 1);            // undo both changes
            supply[value]++;
        }
    }
}
```

#### Time complexity

**O(n + T · M + min(n, T) · A)**: counting takes n steps. There is one call for each different combination with a sum of at most T, as in Approach 3. Each loop goes over at most T values. No sorting is needed, because the array index gives the order.

#### Space complexity

**O(T) auxiliary space** for the supply, the waiting calls and `chosen`. This does not depend on n.

## 5. Comparison table

n = number of candidates, at most 100. T = target, at most 30. L = min(n, T), the largest size of a combination. S = number of subsets of positions with a sum of at most T. M = number of different combinations with a sum of at most T, at most 28,629 here. A = number of answers.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Try all subsets | O(2^n · n log n), hash codes spread well | O(2^n · n · (log n + A)), all hash codes equal | O(n) |
| 2. Sort and stop early, with a set | O(n log n + L · S), hash codes spread well | O(n log n + L · S · A), all hash codes equal | O(n) |
| 3. Skip equal values within one loop | O(n log n + n · M + L · A) | O(n log n + n · M + L · A) | O(n) |
| Alternative: count the copies of each value | O(n + T · M + L · A) | O(n + T · M + L · A) | O(T) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Try all subsets | Follows the definition | Impossible for more than about 25 numbers | As a test for the others |
| 2. Sort and stop early, with a set | No thinking about equal values | 22 equal numbers already take 2.4 million calls | If the values are known to be different; then even the set is unnecessary |
| 3. Skip equal values within one loop | Each combination once, no set | The condition `i > start` must be understood | The answer |
| Alternative: count the copies of each value | No skip rule; not affected by many copies | Two things to undo; needs small whole numbers, or a sorted map | If the skip rule feels unsafe, or if the input comes as "value and count" |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. It is the first Combination Sum with two changes: `i + 1` instead of `i`, and the skip line. Interviewers usually expect it, because the skip rule returns in several other problems.

**Is it optimal?** It makes one call for each different combination that does not exceed the target. Some of these lead nowhere, so the time is not strictly in proportion to the output. For at most 28,629 calls, a better cut is not worth it.

**When the alternative is better:** with very many copies, or if you want to avoid the discussion about `i > start`. It is equally good as an answer.

**When to stop:** after you have explained the skip rule with a small example and traced a combination that uses the same value twice.

## 7. Interview script: code it and test it

### What I say while coding

> "I sort a copy. Sorting has two jobs here: it allows the early stop, and it brings equal values together."

> "The helper gets the start position, the missing amount and the current list. If nothing is missing, I save a copy."

> "First line in the loop: if the number is larger than the missing amount, stop."

> "Second line: if i is greater than start and the number equals its left neighbour, skip it. I write `i > start`, because only then has this loop already tried the value."

> "Then add, call with `i + 1`, remove. `i + 1`, because each position is used once."

### Testing out loud

**Normal case, Example 1:** sorted `[1, 1, 2, 5, 6, 7, 10]`, target 8. From 1, 1: the 6 fits exactly. From 1, 2: the 5. From 1: the 7. The second 1 at the top is skipped. From 2: the 6. Four combinations. Correct.

**All equal, `[1, 1, 1, 1, 1, 1]` with 3:** in each call, the first 1 is taken and the others are skipped. One combination, `[1, 1, 1]`, with 4 calls. Correct.

**No sum fits, `[2, 2, 2]` with 5:** 2, 2 leaves 1, and the next 2 is too large. Everything else is skipped. Empty list. Correct.

**Too small in total, `[1, 2]` with 4:** 1, 2 leaves 1, and no number is left. 2 leaves 2, and nothing is left. Empty list. Correct.

**All larger than the target, `[50, 40]` with 30:** the first loop stops at 40. Empty list. Correct.

**One number, `[5]` with 5:** taken, nothing missing. `[[5]]`. Correct.

**100 ones with 30:** one combination with thirty 1s, 31 calls. Correct.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | Each position once, compared by values, n up to 100 |
| Example | 3 min | `[2, 1, 2, 1]` with 4, including the repeat |
| First version in words | 2 min | All subsets with a set |
| Improve | 7 min | Sort, start position, early stop; then the skip rule with a drawing |
| Code | 7 min | Helper with the two checks |
| Trace | 6 min | A combination with a repeated value, and a skipped one |
| Challenges and follow-ups | the rest, about 17 min | `i > start`, running time, other variants |

**Where the time should go:** into the skip rule. Draw the two situations, side by side and below each other. A candidate who writes `i > start` without being able to explain it often fails at the next question.

**If you get stuck:**

1. Forget the repeats for a moment. Write the search with `i + 1` and look at its output for Example 2: `[1, 2, 2]` comes three times.
2. Ask for each repeat: at which call did the two paths part? It is always a loop that tried the same value twice.
3. If the skip rule does not come to you, count the copies, as in the alternative.
4. If a combination like `[1, 1, 6]` is missing, your rule skips too much. Compare i with the start of the loop.

## 9. Interviewer challenges

### About the skip rule

#### Why `i > start` and not `i > 0`?

**What they are testing:** the one detail that most candidates learn by heart.

**How to reason:** find a call in which the first number of the loop equals its left neighbour. Who has used that neighbour?

**What I say:** "The rule should stop this loop from trying the same value twice. When i equals start, the loop hasn't tried anything yet. The equal neighbour to the left was picked by the caller, and it's part of the combination. If I skip here, I forbid using two equal numbers together. With `i > 0`, my example `[2, 1, 2, 1]` with target 4 returns an empty list, because both answers contain a repeated value."

**Nuance:** I ran this mistake on the official examples too. Example 1 loses `[1, 1, 6]` and still returns the other three. Example 2 returns only `[5]`. The index 0 needs no special care: `start` is never negative, so `i > start` also protects `sorted[i − 1]` from a negative index.

#### Doesn't the skip lose combinations that need the second copy?

**What they are testing:** whether you can argue completeness, not only the absence of repeats.

**How to reason:** compare what the first and the second copy can build from here.

**What I say:** "The first copy has all numbers behind it, including the second copy. The second copy has fewer numbers behind it. So every combination that starts with the second copy at this place can also be built with the first copy. And a combination that needs both takes the first one here and the second one in the next call."

**Nuance:** this is why the first copy is taken and the later ones are skipped. A version that skips a number if it equals its **right** neighbour uses the last copy, and nothing is behind it for a second one. It loses `[1, 1, 6]`.

### About complexity

#### What is the running time?

**What they are testing:** whether you can see past the simple bound 2^n.

**How to reason:** say 2^n first, and then use the small target.

**What I say:** "The simple bound is 2^n selections. With n = 100 that says nothing. But there's exactly one call for each different combination with a sum of at most the target. For a target of 30, there are at most 28,629 of them, because each is a way to write a number up to 30 as a sum. Each call loops over at most n positions. So it's under 3 million steps."

**Nuance:** if the target could grow with n, the search would be exponential again. For example, with n different values and a target of half their sum, very many selections stay below the target.

#### Why not keep the set? It's one line.

**What they are testing:** whether you know the difference between hiding repeats and avoiding them.

**How to reason:** count how often a repeated combination would be found.

**What I say:** "The set makes the output right, but the search still walks through every way to build each combination. With 20 ones and a target of 10, that's 616,666 calls for a single result. With the skip rule it's 11 calls."

**Nuance:** for inputs without equal values, both versions make the same calls. So a test with different values does not show the problem.

## 10. Follow-up questions the interviewer might ask

**"Each number may be used as often as you like."**
Then copies do not matter. Remove repeated values once, and pass `i` instead of `i + 1`. That is [[nc-combination-sum|Combination Sum]].

**"Is there any combination with this sum? Yes or no."**
Keep an array that says which sums can be reached, and bring in one number after the other, with the sums going downwards. O(n · T) time, O(T) memory. [[nc-partition-equal-subset-sum|Partition Equal Subset Sum]] uses this.

**"How many different combinations are there?"**
Go through the different values. For each value and each sum, add the ways for using it 0, 1, 2, … times, up to its supply. Over all values, that is at most O(n · T) steps, since the supplies add up to n. O(T) memory.

**"Two combinations are different if they use different positions."**
Then the skip line has to go. Every selection of positions with the right sum is an answer, and the output itself can be huge. The time is that of Approach 2 without the set, O(n) auxiliary space.

**"The numbers can be negative."**
Then the early stop is wrong, because a later number could bring the sum down again. The skip rule still works. Without the stop, up to 2^n selections must be visited, with O(n) auxiliary space.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Removing repeated values from the input.** Then the value 1 can be used only once. Example 1 loses `[1, 1, 6]`, and Example 2 returns only `[5]`.
- **Believing that a set makes the search fast.** It cleans the output. The number of calls stays the same.
- **Mixing up "each value once" and "each position once".** Two 1s in the list allow two 1s in a combination.

### Implementation mistakes

Every result below comes from running the mistake.

> [!MISTAKE] Skipping with `i > 0`
> Example 1 returns `[1, 2, 5]`, `[1, 7]` and `[2, 6]`. `[1, 1, 6]` is missing. `[2, 1, 2, 1]` with target 4 returns nothing.

> [!MISTAKE] No skip rule and no set
> Example 1 returns six lists: `[1, 2, 5]` and `[1, 7]` appear twice. In Example 2, `[1, 2, 2]` appears three times.

- **Forgetting to sort:** Example 1 returns an empty list, because the first number, 10, is already larger than 8 and ends the loop.
- **Passing `i` instead of `i + 1`:** a position is used several times. Example 2 returns `[1, 1, 1, 1, 1]` and `[1, 1, 1, 2]` in addition.
- **Passing `start + 1`:** Example 1 returns nine lists, among them `[1, 5, 2]` and `[6, 2]`.
- **Approach 1 without sorting the finding:** the set does not recognise equal combinations. Example 1 then returns six lists, for example both `[1, 7]` and `[7, 1]`.
- **Not giving the supply back in the alternative:** Example 1 returns only `[1, 1, 6]` and `[1, 7]`.

## 12. Pattern recognition

**The pattern:** choose from a list with equal values, without repeats in the result. Sort, and let each loop try each value only once.

**Signals in the problem statement:**

- "The input may contain duplicates" together with "the result must not contain duplicates".
- Every element may be used once.
- A sum or a size as the goal.

**Related problems in this list:**

- [[nc-combination-sum|Combination Sum]]: different values, each used as often as you like.
- [[nc-subsets-ii|Subsets II]]: the same skip rule without a sum.
- [[nc-permutations-ii|Permutations II]]: equal values when the order matters, with a different skip condition.
- [[nc-3sum|3Sum]]: skipping equal neighbours in a sorted array, with two pointers instead of recursion.

**Takeaway:** repeats arise when one loop tries the same value twice for the same place. Forbid that, and only that. The same value one level deeper is allowed.

## 13. 60-second revision card

**Key insight:** in a sorted array, a second equal value in the same loop can only repeat what the first one found. Skip it if `i > start`. If `i == start`, the equal neighbour was picked by the caller, and the number is needed.

**Invariant:** `chosen` is sorted, uses only positions before `start`, and different paths hold different combinations.

**Complexity:** one call for each different combination with a sum of at most the target, at most 28,629 here, with a loop of at most n steps each. O(n) auxiliary space.

**Code skeleton:**

```java title="Combination sum II: early stop and skip rule"
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

class Solution {
    public List<List<Integer>> combinationSum2(int[] candidates, int target) {
        int[] c = candidates.clone();
        Arrays.sort(c);
        List<List<Integer>> out = new ArrayList<>();
        go(c, 0, target, new ArrayList<>(), out);
        return out;
    }

    static void go(int[] c, int start, int remain, List<Integer> cur, List<List<Integer>> out) {
        if (remain == 0) { out.add(new ArrayList<>(cur)); return; }
        for (int i = start; i < c.length && c[i] <= remain; i++) {
            if (i > start && c[i] == c[i - 1]) continue;
            cur.add(c[i]);
            go(c, i + 1, remain - c[i], cur, out);
            cur.remove(cur.size() - 1);
        }
    }
}
```

**Main traps:**

- `i > start`, not `i > 0`.
- `i + 1`, because each position is used once.
- Sort first: both the stop and the skip depend on it.
- Test a combination with a repeated value, such as `[1, 1, 6]`.

**What to say in one breath:** "I sort, then build each combination from left to right. The next call starts one position further, so each number is used once. If a number is larger than the missing amount, I stop. If it equals the number before it and this loop has already tried that value, I skip it. So every combination is found exactly once, without a set."
