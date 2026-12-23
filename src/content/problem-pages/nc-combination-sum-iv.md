---
problemId: nc-combination-sum-iv
title: Combination Sum IV
source: neetcode
sourceUrl: https://leetcode.com/problems/combination-sum-iv/
difficulty: medium
patterns: [1d-dp, dynamic-programming, counting, memoization, unbounded-knapsack]
relatedLessons: [a11-1d-dp, a11-memoization, a11-tabulation, a11-knapsack, a1-recursion]
companies: []
timeToSolve: 30
---

## 1. Problem restatement

You get a list of different positive integers `nums` and a positive integer `target`. Build sequences from the numbers in the list. Each number may be used as often as you like. Return how many different sequences have the sum `target`. The order counts: (1, 3) and (3, 1) are two sequences, although the problem calls them "combinations".

**Example 1** (a LeetCode example)

- Input: `nums = [1, 2, 3]`, `target = 4`
- Output: `7`
- Why: (1, 1, 1, 1), (1, 1, 2), (1, 2, 1), (2, 1, 1), (2, 2), (1, 3) and (3, 1).

**Example 2** (a LeetCode example)

- Input: `nums = [9]`, `target = 3`
- Output: `0`
- Why: 9 is already too large.

**What the problem statement guarantees**

- 1 ≤ nums.length ≤ 200, and 1 ≤ nums[i] ≤ 1000.
- All numbers in `nums` are different.
- 1 ≤ target ≤ 1000.
- The answer fits into a 32-bit integer.

The statement also asks a follow-up: what changes if negative numbers are allowed, and which extra rule is needed then?

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. The code is short. The interesting parts are around it: the size of the numbers, and the follow-up question.

**How to practise**

1. Set a timer for 30 minutes and talk out loud.
2. Write down all sequences for `[1, 2, 3]` with the targets 1, 2 and 3.
3. Use these lists to write the list for the target 4, without starting from zero.
4. Write the code.
5. Take the even numbers 2, 4, 6, … as `nums`, and an odd target. The answer is 0. How large are the other numbers that your code computes?
6. Think about `nums = [1, -1]` and `target = 1`.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Sort the sequences for 4 by their first number. What do you see after the first number?

> [!HINT] Hint 2: the kind of tool you need
> After the first number, the rest is any sequence for a smaller target. There are at most 1000 smaller targets. Work out each of them once.

> [!HINT] Hint 3: almost the whole plan
> Keep an array with the number of sequences for each sum, with 1 for the sum 0. Go through the sums from 1 to the target. For each sum, add the entries for the sum minus x, for every x in the list that fits. For the follow-up, ask how you could get back to a sum where you have been before.

**Check yourself before revealing the walkthrough**

- [ ] `[1, 2, 3]` with the target 4 gives 7, not 4
- [ ] `[9]` with the target 3 gives 0
- [ ] The even numbers up to 398 together with 999, and the target 999, give 1
- [ ] I can explain why that last result is right although some entries overflow
- [ ] I have an answer to the question about negative numbers

## 3. Interview script: understand the problem (≈3 min)

**Me:** I count the combinations that add up to the target. Usually, (1, 3) and (3, 1) are the same combination. Is that so here?

**Interviewer:** The example lists both.

**Me:** Then it's really about sequences. And a number may be used more than once, as in (1, 1, 1, 1)?

**Interviewer:** Yes.

**Me:** The answer fits into 32 bits. Is that a signed integer? The method returns an `int`.

**Interviewer:** Yes, assume that it fits into the return type.

**Me:** Good. I write the sequences for 4, sorted by the first number.

```text
first 1:   1 | 1 1 1     1 | 1 2     1 | 2 1     1 | 3      rest 3: 4 ways
first 2:   2 | 1 1       2 | 2                              rest 2: 2 ways
first 3:   3 | 1                                            rest 1: 1 way
                                                            --------------
                                                            7 ways
```

**Me:** Behind the bar, I find every sequence for the rest exactly once. So if I know the counts for 3, 2 and 1, the count for 4 is their sum.

**Interviewer:** Could the answer be zero?

**Me:** Yes, for example if all numbers are larger than the target, or if all numbers are even and the target is odd. That second case makes me think: the answer is 0, but there are a lot of sequences for the even sums below the target. I'll come back to that.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| target ≤ 1000, at most 200 numbers | All pairs of a sum and a number are 200,000. That is very little. |
| nums[i] ≥ 1 | Each number makes the rest smaller. A sequence has at most `target` numbers, so the count is finite. |
| All numbers are different | No sequence is counted twice because of equal numbers. |
| target ≥ 1 | The empty sequence is never an answer, only a helper. |
| The answer fits into 32 bits | This is a promise about the answer, not about other sums. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Different orders are different sequences | Every number may be the first one, for every sum. |
| The answer fits into the return type `int` | I don't need a `long` or a modulus for the result. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| `nums` may be unsorted | If I stop a loop early at a large number, I have to sort first. |
| No negative numbers for now | This is the follow-up. The main solution depends on it. |

### Edge cases I will keep in mind

- Every number is too large: `[9]` with the target 3, answer 0.
- The target is itself a number of the list: `[4]` with the target 4, answer 1.
- The list is unsorted: `[3, 1, 2]` with the target 4, answer 7.
- An answer near the limit: `[1, 2, 3]` with the target 36, answer 2,082,876,103.
- A small answer, but huge entries for other sums: the even numbers 2 to 398 and 999, with the target 999, answer 1.
- The largest target with the smallest number: `[1]` with the target 1000, answer 1.

## 4. Think out loud: from first idea to best solution

> "I split the sequences by the first number. That gives a short recursion that repeats a lot of work. I store the results, and later I replace the recursion by a loop. This part is standard. My main question is another one: the table contains sums that have nothing to do with the target, and their counts can be gigantic. I want to know exactly why this does no harm."

If tables of this kind are new to you, [[cses-dice-combinations|Dice Combinations]] builds one from the beginning. The same counting with a modulus, and with sums up to a million, is [[cses-coin-combinations-i|Coin Combinations I]]. There the modulus keeps all numbers small. Here there is no modulus, and this makes a difference.

### Approach 1: Try every first number (too slow)

#### What I say out loud

> "count(rest) is the number of sequences with the sum `rest`. The first number x can be any number that fits. After it, I need a sequence for rest − x. So I add up count(rest − x). For the rest 0 there's one sequence, the empty one: I'm done."

#### Intuition

All calls for the target 3 with `[1, 2, 3]`. An arrow is a chosen number.

```mermaid title="All calls of count(3) with the numbers 1, 2, 3"
flowchart TD
    A["count(3) = 4"] -->|1| B["count(2) = 2"]
    A -->|2| C["count(1) = 1, again"]
    A -->|3| D["count(0) = 1"]
    B -->|1| E["count(1) = 1"]
    B -->|2| F["count(0) = 1"]
    E -->|1| G["count(0) = 1"]
    C -->|1| H["count(0) = 1"]
```

Notice that each way from the top to a `count(0)` spells one sequence: 1 1 1, 1 2, 2 1 and 3. The orders 1 2 and 2 1 are two different ways, as they should be.

#### Algorithm

1. If `rest` is 0, return 1.
2. For each x in `nums` with x ≤ `rest`, add `count(rest - x)`.
3. Return the sum.

#### Why it is correct

- **Complete:** a sequence with a positive sum has a first number x from the list, and x is at most the sum, because all numbers are positive.
- **No duplicates:** sequences with different first numbers are different. Sequences with the same first number differ later, and this difference is counted by the call for the rest.
- **It ends:** x is at least 1, so the rest gets smaller. This is where the solution needs positive numbers.

#### Dry run

`nums = [1, 2, 3]`, `target = 4`. This is the loop of the first call.

| First number x | Call | Returns | Calls made for it | `found` after |
|---|---|---|---|---|
| 1 | `count(3)` | 4 | 8 | 4 |
| 2 | `count(2)` | 2 | 4 | 6 |
| 3 | `count(1)` | 1 | 2 | 7 |

With the first call there are 15 calls. It returns 7.

#### Java code

```java title="Approach 1: try every first number (only for small targets)"
class Solution {
    public int combinationSum4(int[] nums, int target) {
        return count(target, nums);
    }

    /** The number of sequences of values from nums with the sum rest. */
    private static int count(int rest, int[] nums) {
        if (rest == 0) return 1;                            // the sequence is complete
        int found = 0;
        for (int x : nums) {                                // x = the next number
            if (x <= rest) found += count(rest - x, nums);
        }
        return found;
    }
}
```

#### Time complexity

**At least one call for each sequence,** so the time grows with the answer, and usually exponentially with the target. For `[1, 2, 3]`, I counted 600 calls for the target 10, 266,079 for 20, and 117,897,840 for 30. For the target 36 the answer is above two billion, and so is the number of calls.

#### Space complexity

**O(target)** for the call stack, if the list contains 1. In general it is the target divided by the smallest number.

#### The bridge to the next approach

> "For the target 30 there are 31 different rests, and 118 million calls. The count for a rest is always the same. So I store it."

### Approach 2: Remember each rest

#### What I say out loud

> "I add an array `memo`, filled with −1 for 'not known yet'. I can't use 0 for that, because 0 is a real result for some rests. The recursion now works out each rest once."

#### Intuition

This is **[[a11-memoization|memoization]]**. For this problem, it has a property that I find worth looking at. The recursion starts at the target and only goes down by numbers of the list. So it never asks for a sum that has no connection to the target.

```text
nums = [2, 4, 7], target = 9

asked:       9  ->  7, 5, 2  ->  3, 0, 1
never asked: 4, 6, 8         there is no way to complete them to 9
```

Notice that 4, 6 and 8 are sums that can be made, for example 4 = 2 + 2. But nothing in the list leads from 4 to 9: the missing 5 can't be made.

#### Algorithm

1. Fill `memo` with −1.
2. `remember(rest)`: return 1 for 0. If the result is stored, return it.
3. Otherwise add up the results for all numbers that fit, store the sum, and return it.

#### Why it is correct

It is the calculation of Approach 1 with stored results. The count depends only on the rest.

**No stored number is larger than the final answer.** Suppose the recursion asks for some rest. Then it has chosen numbers with the sum target − rest. Put these numbers in front of any sequence for the rest, and you get a sequence for the target. Different sequences for the rest give different sequences for the target. So the count for the rest is at most the answer, and this fits into an `int`. Overflow can't happen, and the mark −1 can't be confused with a result.

#### Dry run

`nums = [1, 2, 3]`, `target = 4`.

| Finished rest | Calculation | Stored | Calls so far |
|---|---|---|---|
| 1 | rest 0: 1 | 1 | 5 |
| 2 | rest 1: 1, rest 0: 1 | 2 | 6 |
| 3 | rest 2: 2, rest 1: **1 read**, rest 0: 1 | 4 | 8 |
| 4 | rest 3: 4, rest 2: **2 read**, rest 1: **1 read** | 7 | 10 |

It returns 7 after 10 calls instead of 15. For the target 30 it is 88 calls instead of 117,897,840.

#### Java code

```java title="Approach 2: remember each rest"
import java.util.Arrays;

class Solution {
    private static final int UNKNOWN = -1;

    public int combinationSum4(int[] nums, int target) {
        int[] memo = new int[target + 1];
        Arrays.fill(memo, UNKNOWN);
        return remember(target, nums, memo);
    }

    /** The number of sequences with the sum rest. Asked only for sums that target can lead to. */
    private static int remember(int rest, int[] nums, int[] memo) {
        if (rest == 0) return 1;
        if (memo[rest] != UNKNOWN) return memo[rest];
        int found = 0;
        for (int x : nums) {
            if (x <= rest) found += remember(rest - x, nums, memo);
        }
        memo[rest] = found;                                 // never larger than the final answer
        return found;
    }
}
```

#### Time complexity

**O(n · target)**, where n is the length of `nums`. Each rest is worked out at most once, with n steps. That is at most 200 · 1000 = 200,000 steps.

#### Space complexity

**O(target)** for the array and for the call stack. With the number 1 in the list and the target 1000, the recursion is 1,001 calls deep. I ran this case with JDK 17 and default settings, and it is no problem there.

#### The bridge to the next approach

> "This is already fast enough. But the rests are finished in the order 1, 2, 3, 4, and I can produce this order with a loop. That is shorter and needs no call stack. It has one price: the loop doesn't know which sums are connected to the target, so it works out all of them. I have to think about what that means for the size of the numbers."

### Approach 3: A table over the sums (recommended)

#### What I say out loud

> "`ways[s]` is the number of sequences with the sum s, and `ways[0]` is 1. For s from 1 to the target, I add `ways[s - x]` for every x that fits. The sums are the outer loop, so for every sum, every number can be the last one. That's what counts the different orders. The answer is `ways[target]`."

#### Intuition

This is **[[a11-tabulation|tabulation]]**: each entry is the sum of entries to its left. For `[1, 2, 3]` these are the three entries before it.

```text
s            0   1   2   3   4
ways[s]      1   1   2   4   ?
                 |_______|
                 1 + 2 + 4 = 7
```

**Now the large numbers.** Take the even numbers 2, 4, …, 398, and also 999. The target is 999. An odd sum needs the 999, so the only sequence is (999), and the answer is 1. This is what the table really contains when I run the code:

```text
s         true count        content of the int
2         1                 1
4         2                 2
62        1,073,741,824     1073741824
64        2,147,483,648     -2147483648     one too many for an int
66        4,294,967,296     0               2^32 wraps around to 0
68        8,589,934,592     0
998       150 digits        0
999       1                 1               the answer
```

Notice that the count doubles from one even sum to the next (this goes on up to the sum 398), and that the `int` breaks at 64. From there on the entries are wrong. And yet the last line is right. This is not luck, and the next section shows why.

#### Algorithm

1. Make `ways` with the places 0 to `target`, and set `ways[0] = 1`.
2. For s from 1 to `target`, and for each x in `nums` with x ≤ s: add `ways[s - x]` to `ways[s]`.
3. Return `ways[target]`.

#### Why it is correct

**Invariant:** when the outer loop comes to s, the entries 0 to s − 1 hold the number of sequences for their sums. Every sequence for s has one last number x, and the part before it is a sequence for s − x. So the sum over all x counts each sequence once.

**Why the overflow does no harm.** Call a sum s *useful* if some numbers of the list can be added to it to reach the target exactly.

- **A useful entry is never too large.** Every sequence for s can be completed to a sequence for the target, always with the same numbers at the end. So there are at most as many of them as the answer says, and the answer fits into an `int`.
- **A useful entry reads only useful entries.** To compute `ways[s]`, I read `ways[s - x]`. From s − x, the number x leads to s, and from s the target can be reached. So s − x is useful too.
- **The target is useful.** So its entry is made of right numbers only, all the way down. The overflowed entries are never on this path.

There is a second argument, which is special to languages like Java. `int` addition is defined to wrap around, so every entry is right up to a multiple of 2^32. If the true answer is in the range of an `int`, the computed one must be equal to it.

**The 20-second version to say to the interviewer:**

> "Every sequence for s has a last number x, and before it stands a sequence for s minus x. So I add up the entries for s minus x, from small sums to large ones. Some entries can overflow, but only for sums from which the target can't be reached. If it could be reached, each of their sequences would give one for the target, and the answer itself would be too large."

#### Dry run

`nums = [1, 2, 3]`, `target = 4`. A dash means that the number does not fit.

| s | x = 1 adds | x = 2 adds | x = 3 adds | `ways[s]` | Sequences |
|---|---|---|---|---|---|
| 0 | | | | 1 | the empty one |
| 1 | `ways[0]` = 1 | – | – | 1 | 1 |
| 2 | `ways[1]` = 1 | `ways[0]` = 1 | – | 2 | 1 1, 2 |
| 3 | `ways[2]` = 2 | `ways[1]` = 1 | `ways[0]` = 1 | 4 | 1 1 1, 2 1, 1 2, 3 |
| 4 | `ways[3]` = 4 | `ways[2]` = 2 | `ways[1]` = 1 | 7 | the list from section 3 |

It returns 7.

#### Java code

```java title="Approach 3: a table over the sums (recommended)"
class Solution {
    public int combinationSum4(int[] nums, int target) {
        int[] ways = new int[target + 1];                   // ways[s] = sequences with the sum s
        ways[0] = 1;                                        // the empty sequence
        for (int s = 1; s <= target; s++) {                 // sums outside: the order counts
            for (int x : nums) {                            // x = the last number
                if (x <= s) ways[s] += ways[s - x];         // may overflow where it does not matter
            }
        }
        return ways[target];
    }
}
```

#### Time complexity

**O(n · target)**: at most 200 · 1000 = 200,000 rounds with constant work. That is a few milliseconds at most.

#### Space complexity

**O(target)**: 1,001 `int` values, about 4 KB. There is no recursion.

#### The bridge to the next approach

> "In Java I would stop here. But suppose the code must run in a language where a signed overflow is an error or undefined behaviour, such as C++. Or suppose the team uses checked arithmetic everywhere. Then I can't let the useless entries overflow, not even if nobody reads them. The proof tells me what to do: find the useful sums first, and compute only those."

### Alternative: Compute only the useful sums

#### What I say out loud

> "I go backwards from the target first. The target is useful. If s is useful and x is in the list, then s − x is useful. That's a table of booleans. Then I run the normal loop and skip every sum that isn't useful. Now no addition can overflow, and I can prove it by using `Math.addExact`, which would throw an exception."

#### Intuition

`nums = [2, 4, 7]`, `target = 9`, with u for useful:

```text
s            0   1   2   3   4   5   6   7   8   9
useful       u   u   u   u   .   u   .   u   .   u
ways[s]      1   0   1   0  skip 0  skip 1  skip 2
```

Notice that useful does not mean reachable. The sums 1, 3 and 5 are useful, because the target could be reached from there. But no sequence has the sum 1, 3 or 5, so their count is 0. And 4, 6, 8 have sequences, but lead nowhere. The recursion of Approach 2 visits exactly the useful sums.

#### Algorithm

1. Mark `target` as useful. Go through s from `target` down to 1. If s is useful, mark s − x for every x ≤ s.
2. Run the loop of Approach 3, but leave out every s that is not useful.
3. Return `ways[target]`.

#### Why it is correct

When the backward loop comes to s, all marks from larger sums have been set, so the mark of s is final. The forward loop computes every useful entry from useful entries only, by the second point of the proof above. The skipped entries stay 0 and are never read by a useful one. The first point says that every useful entry is at most the answer. Since only positive numbers are added, the intermediate sums are at most the answer as well. So `Math.addExact` never throws for valid input.

#### Dry run

`nums = [2, 4, 7]`, `target = 9`. First the marks, going backwards:

| s | Useful? | Marks |
|---|---|---|
| 9 | yes | 7, 5, 2 |
| 8 | no | |
| 7 | yes | 5, 3, 0 |
| 6 | no | |
| 5 | yes | 3, 1 |
| 4 | no | |
| 3 | yes | 1 |
| 2 | yes | 0 |
| 1 | yes | nothing fits |

Then the counts:

| s | Values added | `ways[s]` |
|---|---|---|
| 1 | | 0 |
| 2 | `ways[0]` = 1 | 1 |
| 3 | `ways[1]` = 0 | 0 |
| 5 | `ways[3]` = 0, `ways[1]` = 0 | 0 |
| 7 | `ways[5]` = 0, `ways[3]` = 0, `ways[0]` = 1 | 1 |
| 9 | `ways[7]` = 1, `ways[5]` = 0, `ways[2]` = 1 | 2 |

It returns 2: (2, 7) and (7, 2).

#### Java code

```java title="Alternative: compute only the useful sums"
class Solution {
    public int combinationSum4(int[] nums, int target) {
        boolean[] useful = usefulSums(nums, target);
        int[] ways = new int[target + 1];
        ways[0] = 1;
        for (int s = 1; s <= target; s++) {
            if (!useful[s]) continue;                       // the target cannot be reached from s
            for (int x : nums) {
                if (x <= s) ways[s] = Math.addExact(ways[s], ways[s - x]);
            }
        }
        return ways[target];
    }

    /** useful[s] is true if some numbers can be added to s to get exactly target. */
    private static boolean[] usefulSums(int[] nums, int target) {
        boolean[] useful = new boolean[target + 1];
        useful[target] = true;
        for (int s = target; s > 0; s--) {
            if (!useful[s]) continue;
            for (int x : nums) {
                if (x <= s) useful[s - x] = true;           // from s - x, the number x leads to s
            }
        }
        return useful;
    }
}
```

#### Time complexity

**O(n · target)**: two passes with at most 200,000 rounds each.

#### Space complexity

**O(target)**: two arrays.

## 5. Comparison table

n = the length of `nums`. No approach depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Try every first number | at least the answer, usually exponential | at least the answer, usually exponential | O(target) call stack |
| 2. Remember each rest | O(n · target) | O(n · target) | O(target) array and call stack |
| 3. Table over the sums | O(n · target) | O(n · target) | O(target) |
| Alternative: only useful sums | O(n · target) | O(n · target) | O(target), two arrays |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Try every first number | Follows the definition; can print the sequences | Too slow | To explain the idea |
| 2. Remember each rest | No overflow at all; skips sums without a connection to the target | Call stack | If overflow must not happen, and the depth of 1000 is fine |
| 3. Table over the sums | Shortest code, no recursion | Some entries overflow; needs an explanation | The answer in an interview in Java |
| Alternative: only useful sums | No overflow, no recursion | A second pass | In languages where overflow is an error or undefined |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3, with one sentence about the overflow. Most candidates don't mention it, and many interviewers know this question well enough to ask.

**Is it optimal?** 200,000 steps are nothing. Any faster method would only matter for much larger targets.

**When another one is better in practice:** Approach 2 or the alternative, if the numbers must stay in range by rule. Both do so by the same idea, once from the top and once from the bottom.

**Where to stop:** after Approach 3. Then use the time for the follow-up about negative numbers, since the statement asks it.

## 7. Interview script: code it and test it

### What I say while coding

> "`ways[s]` is the number of sequences with the sum s. `ways[0] = 1` is the empty sequence, which stands before the first number."

> "The outer loop goes over the sums. If I put the numbers outside, I'd count (1, 3) and (3, 1) once."

> "`x <= s` protects the index."

> "I leave the result as `int`. Entries that can't lead to the target may overflow. I write that into a comment, so that nobody 'fixes' it with a check that throws."

### Testing out loud

**A normal case, `[1, 2, 3]` with the target 4:** the entries are 1, 1, 2, 4, 7. It returns 7. Correct.

**Every number too large, `[9]` with the target 3:** nothing is ever added. It returns 0. Correct.

**The target is in the list, `[4]` with the target 4:** the entries 1 to 3 are 0. The last one reads `ways[0]`. It returns 1. Correct.

**Unsorted, `[3, 1, 2]` with the target 4:** I add the same numbers in another order. It returns 7. Correct.

**Near the limit, `[1, 2, 3]` with the target 36:** it returns 2082876103. That is still below 2,147,483,647. For the target 37 the answer would not fit any more, so such an input is not allowed.

**Huge entries, the even numbers 2 to 398 and 999, with the target 999:** all odd sums below 999 are 0, and the 999 reads `ways[0]`. It returns 1. Correct, although the entry for 64 is negative.

**The largest target, `[1]` with the target 1000:** each entry copies the one before. It returns 1. Correct.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | The order counts, in spite of the name |
| By hand | 3 min | The target 4, sorted by the first number |
| Recursion and memory | 6 min | Rest 0, repeated rests |
| Table and code | 7 min | Sums outside |
| Test | 4 min | 4, a number that is too large, unsorted |
| Overflow | 6 min | Even numbers with an odd target |
| Negative numbers | 9 min | Endless loops, the limit on the length |
| Other challenges | 5 min | Swapped loops, a sorted list |
| Reserve | 2 min | |

**Where the time should go:** the code should be done after 20 minutes. The other half belongs to the two questions that make this problem different.

**If you get stuck:**

1. If your answer for the first example is 4, you have counted without order.
2. If the overflow argument confuses you, go back to the recursion. It only asks for sums that belong to the target.
3. For the negative numbers, draw the sums as places and the numbers as arrows. Look for a circle.

## 9. Interviewer challenges

### About the size of the numbers

#### Your table can overflow. Convince me that the result is right.

**What they are testing:** whether you trust a promise blindly or know what it covers.

**How to reason:** separate the entries into those that lead to the target and those that don't.

**What I say:** "If the target can be reached from the sum s, then every sequence for s can be completed to a sequence for the target. So `ways[s]` is at most the answer, and that fits. If the target can't be reached from s, `ways[s]` may be anything, but it's never used: an entry that leads to the target only reads entries that lead to the target as well. So wrong numbers never get into the answer."

**Nuance:** this proof doesn't need wrapping. It would hold even if overflow produced random values. In C++, however, a signed overflow is undefined behaviour, which means that the whole program has no guaranteed result. There you need `unsigned int` or one of the other two approaches.

#### Why not use `long` and be safe?

**What they are testing:** whether you estimate or guess.

**How to reason:** how fast do the entries grow in the bad case?

**What I say:** "In the example with the even numbers, the count doubles with every even sum. An `int` breaks at the sum 64, a `long` at 128. The entry for 998 has 150 digits. So a `long` moves the problem a little and doesn't solve it. What makes the result right is the argument about useful sums, not the size of the type."

**Nuance:** `BigInteger` would be right for every entry, at the price of slower and larger numbers. It would be the choice if the answer itself could be large.

#### May I skip sums with `ways[s] == 0`, since nothing can be built on them?

**What they are testing:** a subtle point: 0 has two meanings after an overflow.

**How to reason:** look at the entry for 66 in the table with the even numbers.

**What I say:** "As a shortcut for the addition it's fine, because adding 0 changes nothing. But I must not read it as 'this sum can't be made'. The entry for 66 is 0 because the true count is 2^32. If I need to know whether a sum can be made, I keep a separate boolean."

**Nuance:** this is the same trap as with a modulus, where a count can be a multiple of 10^9 + 7.

### About the follow-up in the statement

#### What if `nums` contains negative numbers?

**What they are testing:** whether you see which part of the solution depends on positive numbers.

**How to reason:** with positive numbers, the sum only grows. What can happen if it can go down again?

**What I say:** "Then the number of sequences can be infinite. With 1 and −1, I can go from 0 to 1 and back to 0 as often as I like, and every extra round gives a new sequence for the target. My table breaks as well: `ways[0]` would depend on `ways[1]`, and `ways[1]` on `ways[0]`. So the question needs a limit. The usual one is a maximum length for the sequences."

```mermaid title="With 1 and -1 there is a circle"
flowchart LR
    A["sum 0: start"] -->|"+1"| B["sum 1: target"]
    B -->|"-1"| A
```

**Nuance:** I can say exactly when it is infinite. Suppose the list has a positive number a and a negative number −b. Then b copies of a and a copies of −b add up to 0. If there is at least one sequence for the target, I can attach this block any number of times. The number 0 in the list has the same effect. If all numbers have the same sign, there's no circle, and the count is finite.

## 10. Follow-up questions the interviewer might ask

**"Solve the version with negative numbers and at most L numbers per sequence."**
Now the length belongs to the state. `ways[len][s]` is the number of sequences with exactly `len` numbers and the sum s. It is the sum of `ways[len - 1][s - x]` over all x. The sums lie between −M · L and M · L, where M is the largest absolute value, so the index is shifted by M · L. The answer is the sum of `ways[len][target]` for all lengths up to L. O(n · L² · M) time and O(L · M) space with two rows. For `[1, -1]`, the target 1 and L = 1, 3, 5, 7, the counts are 1, 4, 14 and 49. They grow without end, which shows why the limit is needed.

**"Another rule instead of a maximum length?"**
Each number may be used at most once or at most m times. Then the number of sequences is finite too. But the state must say which numbers are used up, which is 2^n sets if each one can be used once. So for a list of 200 numbers, the length limit is the more practical rule.

**"The order doesn't count."**
Put the numbers in the outer loop and the sums in the inner one. O(n · target) time, O(target) space. That is [[nc-coin-change-ii|Coin Change II]].

**"The target is up to 10^9, and the answer is wanted modulo 10^9 + 7."**
If the largest number M is small, the next entry depends on the M entries before it. That is a multiplication with an M × M matrix. O(M³ · log target) time and O(M²) space. See [[cses-throwing-dice|Throwing Dice]]. For M = 1000 this is too slow, and one would work with polynomials instead.

**"Return one random sequence, all with the same chance."**
Fill the table, then walk down from the target. Choose the last number x with the probability `ways[s - x] / ways[s]`, and go on with s − x. All sums on this walk are useful, so their entries are right even in the `int` table. O(n · target) time for the table, and at most n steps for each chosen number.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Trusting the name.** "Combination" suggests that the order is ignored. With the numbers in the outer loop, `[1, 2, 3]` with the target 4 gives `4` instead of `7` (verified).
- **Listing the sequences** as in [[nc-combination-sum|Combination Sum]]. There can be two billion.
- **"The answer fits, so everything fits."** The entry for 64 in the example with the even numbers is −2147483648 (verified).
- **"With negative numbers I only need a larger array."** The size of the array is not the problem. The entries depend on each other in a circle, and the count can be infinite.

### Implementation mistakes

> [!MISTAKE] Protecting the table with an exception
> With `Math.addExact` for every sum, the even numbers 2 to 398 and 999 with the target 999 throw an `ArithmeticException` at the sum 64, although the answer is 1 (verified). Check only the useful sums, as in the alternative, or don't check.

- **Stopping the inner loop at the first number that is too large, without sorting.** For `[3, 1, 2]` and the target 4 this gives `1` instead of `7` (verified).
- **`ways[0] = 0`.** Then every entry is 0.
- **Using 0 as the mark for "unknown".** Rests without a sequence are worked out again and again. The recursion can get slow, for example with even numbers and an odd target.
- **An array with `target` places.** The sums 0 to `target` are one more.

## 12. Pattern recognition

**The pattern:** counting sequences with a given sum, one table entry per sum. The sums are the outer loop, because each number may come at each position. The lesson [[a11-1d-dp|1D Dynamic Programming]] shows this shape among others.

**Signals in the problem statement:**

- The example lists the same numbers in several orders.
- Numbers may be reused.
- Only the number of solutions is wanted, and the target is small.
- "The answer fits into 32 bits": a hint to think about the other numbers.

**Related problems in this list:**

- [[cses-coin-combinations-i|Coin Combinations I]]: the same count with a modulus and much larger sums. There the speed is the question.
- [[nc-coin-change-ii|Coin Change II]]: the order does not count.
- [[nc-climbing-stairs|Climbing Stairs]]: the numbers are 1 and 2.
- [[nc-combination-sum|Combination Sum]]: list the combinations, without order.
- [[nc-decode-ways|Decode Ways]]: the choices at each place depend on the text.

**Takeaway:** a promise about the answer covers exactly those intermediate values that can contribute to it. And before you allow negative numbers, look for circles.

## 13. 60-second revision card

**Key insight:** split the sequences by the last number x. The group has as many members as there are sequences for s − x.

**Invariant:** when s is worked out, the entries for smaller sums are final.

**Complexity:** O(n · target) time, at most 200,000 steps. O(target) space.

**Code skeleton:**

```java title="Combination Sum IV with a table" fragment="public int combinationSum4(int[] nums, int target)"
int[] ways = new int[target + 1];
ways[0] = 1;
for (int s = 1; s <= target; s++) {
    for (int x : nums) {
        if (x <= s) ways[s] += ways[s - x];
    }
}
return ways[target];
```

**Main traps:**

- The order counts: sums outside, numbers inside.
- Entries can overflow, but only where the target can't be reached.
- `long` doesn't prevent the overflow.
- Negative numbers need a limit on the length.

**What to say in one breath:** "The last number is x, and before it stands any sequence for s minus x. So I fill a table over the sums, with 1 for the sum 0. Entries that overflow can't lead to the target, otherwise the answer would be too large itself. With negative numbers the sum can go in circles, so I would ask for a maximum length."
