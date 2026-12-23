---
problemId: nc-house-robber
title: House Robber
source: neetcode
sourceUrl: https://leetcode.com/problems/house-robber/
difficulty: medium
patterns: [1d-dp, dynamic-programming, memoization, array]
relatedLessons: [a11-1d-dp, a11-memoization, a11-tabulation, a11-state-machine-dp, a10-local-vs-global, a1-recursion]
companies: []
timeToSolve: 25
---

## 1. Problem restatement

There is a row of houses along a street. Each house holds some money, given in the array `nums`. A robber may take the money from any set of houses, with one rule: two houses next to each other must not both be robbed on the same night, because that sets off the alarm. Return the largest total amount the robber can get.

**Example 1** (a LeetCode example)

- Input: `nums = [2, 7, 9, 3, 1]`
- Output: `12`
- Why: take the houses with 2, 9 and 1. No two of them are neighbours.

**Example 2** (an extra example)

- Input: `nums = [4, 1, 2, 7]`
- Output: `11`
- Why: take the first and the last house, 4 + 7. Two houses in a row are left out between them, and that is allowed.

**What the problem statement guarantees**

- 1 ≤ `nums.length` ≤ 100.
- 0 ≤ `nums[i]` ≤ 400.

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. There are two tempting shortcuts, and both are wrong. Finding out why is half of the exercise.

**How to practise**

1. Set a timer for 25 minutes and talk out loud.
2. Solve `[2, 7, 9, 3, 1]` and `[4, 1, 2, 7]` by hand.
3. Write down your first rule for choosing houses. Then try to break it with a street of three or four houses.
4. Think about one single house at the end of the street. What are your options there, and what does each option leave for the other houses?
5. Write the code. Test it with one house, with two houses, and with Example 2.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Look at the last house only. Either the robber takes it or not. What does each decision mean for the house before it?

> [!HINT] Hint 2: the kind of tool you need
> Ask the same question for shorter streets: how much is possible with the first k houses? The answer for k houses can be built from the answers for k − 1 and k − 2 houses. Store these answers instead of computing them again.

> [!HINT] Hint 3: almost the whole plan
> The best for 0 houses is 0. For each further house there are two candidates. If it is left out, the best stays what it was for the houses before. If it is taken, its money is added to the best for the houses before its neighbour. Keep the larger one. Two variables are enough for the two older values.

**Check yourself before revealing the walkthrough**

- [ ] `[2, 7, 9, 3, 1]` gives 12
- [ ] `[4, 1, 2, 7]` gives 11, not 8
- [ ] `[5, 9, 5]` gives 10, not 9
- [ ] One single house works
- [ ] I can say what my stored number means, and whether the last house is robbed in it

## 3. Interview script: understand the problem (≈3 min)

**Me:** I choose houses from a row and want the largest sum. No two chosen houses may be next to each other. Does the last house count as a neighbour of the first?

**Interviewer:** No, it's a straight street. The circle is a different question.

**Me:** Must I take every second house? Or may I leave out two or more in a row?

**Interviewer:** You may leave out as many as you like.

**Me:** Good. My first idea would have been to compare all houses with even index and all with odd index. Let me test this with `[4, 1, 2, 7]`.

```text
index         0    1    2    3
money         4    1    2    7

even houses  [4]   1   [2]   7        4 + 2 =  6
odd houses    4   [1]   2   [7]       1 + 7 =  8
best         [4]   1    2   [7]       4 + 7 = 11
```

**Me:** The best choice starts on an even index and changes to an odd one, over a gap of two. So comparing two fixed patterns isn't enough.

**Interviewer:** What about always taking the richest house that is still possible?

**Me:** Let me try `[5, 9, 5]`. I'd take the 9, and then both neighbours are blocked. That gives 9. But 5 + 5 is 10. So this greedy rule fails too. I have to compare decisions properly. Can the amounts be negative?

**Interviewer:** No, between 0 and 400. And up to 100 houses.

**Me:** With 100 houses I can't try all sets.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ `nums.length` ≤ 100 | There is at least one house. The number of allowed sets for 100 houses is about 9 · 10^20, so trying all of them is impossible. |
| 0 ≤ `nums[i]` ≤ 400 | At most 50 houses can be taken, so the total is at most 20,000 and `int` is enough. An amount can be 0, so 0 can't mean "unknown". |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| The street is a straight line | The first and the last house are not neighbours (for more than two houses). |
| Gaps may be longer than one house | A fixed pattern "every second house" is not enough. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| Only the amount is wanted | To name the houses, I'd have to keep a table. |
| Robbing nothing is allowed | It matters only for the empty street in my table. Since no amount is negative, it never beats the other choices. |

### Edge cases I will keep in mind

- One house: `[5]`.
- Two houses, where only the richer one can be taken: `[2, 9]`.
- All houses are empty: `[0, 0, 0]`.
- Both ends are better than the middle: `[5, 9, 5]`.
- A gap of two houses: `[4, 1, 2, 7]`.
- The richest street: 100 houses with 400 each.

## 4. Think out loud: from first idea to best solution

> "Each house is a yes-or-no decision. If I say yes, the next house is out. That's a recursion with two branches, and it's slow. The branches ask the same questions, so I store the answers. Then I turn it into a table over growing streets. At the end only the last two entries are needed."

### Approach 1: Take or skip each house (too slow)

#### What I say out loud

> "I walk along the street. decide(i) is the most money I can get from house i to the end, if house i is still allowed. I have two options. I skip house i and continue with i + 1. Or I take its money and continue with i + 2, because the next house is off limits then. I return the larger result."

#### Intuition

The rule is checked by the way I walk. After taking a house I jump over its neighbour, so two neighbours can never both be taken. I need no list of robbed houses.

```mermaid title="Calls of decide for nums = [4, 1, 2, 7], without the calls after the last house"
flowchart TD
    A["decide(0) = 11"] -->|skip| B["decide(1) = 8"]
    A -->|take 4| C["decide(2) = 7, again"]
    B -->|skip| D["decide(2) = 7"]
    B -->|take 1| E["decide(3) = 7, again"]
    D -->|skip| F["decide(3) = 7"]
    C -->|skip| G["decide(3) = 7, again"]
```

Notice how different routes come to the same box. `decide(2)` is asked after "skip 0, skip 1" and after "take 0". The answer is 7 both times: what the robber did before does not matter any more, once house 2 is allowed.

#### Algorithm

1. If i is past the last house, return 0.
2. `skip = decide(i + 1)`.
3. `take = nums[i] + decide(i + 2)`.
4. Return the larger one. The answer is `decide(0)`.

#### Why it is correct

- **All allowed choices are covered:** from house i on, a choice either contains house i or it doesn't. If it does, house i + 1 is not in it, and the rest is any allowed choice from i + 2 on. If it doesn't, the rest is any allowed choice from i + 1 on.
- **Only allowed choices are made:** after "take", the neighbour is jumped over.
- **The rest should be the best rest:** the money from the later houses is added to a fixed amount. A larger rest gives a larger total. This property has a name, **optimal substructure**.
- **After the last house** there is nothing to get, so 0.

#### Dry run

Example 2, `nums = [4, 1, 2, 7]`. Each different call once, from the end of the street.

| Call | Skip | Take | Returns |
|---|---|---|---|
| `decide(3)` | `decide(4)` = 0 | 7 + `decide(5)` = 7 | 7 |
| `decide(2)` | `decide(3)` = 7 | 2 + `decide(4)` = 2 | 7 |
| `decide(1)` | `decide(2)` = 7 | 1 + `decide(3)` = 8 | 8 |
| `decide(0)` | `decide(1)` = 8 | 4 + `decide(2)` = 11 | 11 |

It returns 11. The program really makes 15 calls: the 7 calls in the picture, and 8 calls past the end of the street.

#### Java code

```java title="Approach 1: take or skip each house (only for small streets)"
class Solution {
    public int rob(int[] nums) {
        return decide(nums, 0);
    }

    /** The most money from house i to the end of the street, if house i is still allowed. */
    private static int decide(int[] nums, int i) {
        if (i >= nums.length) return 0;                     // no houses left
        int skip = decide(nums, i + 1);
        int take = nums[i] + decide(nums, i + 2);           // the next house is off limits
        return Math.max(skip, take);
    }
}
```

#### Time complexity

**O(1.62^n)**, exponential. A call for a street of length m starts one for m − 1 and one for m − 2, like the Fibonacci numbers. I counted 287 calls for 10 houses, 35,421 for 20, and 4,356,617 for 30. For 100 houses the same rule gives about 1.9 · 10^21 calls. At a rough 10^8 simple steps per second, that is hundreds of thousands of years.

#### Space complexity

**O(n)** for the call stack: skipping every house gives a chain of n + 1 calls.

#### The bridge to the next approach

> "For 100 houses there are only 100 different questions, decide(0) to decide(99). The picture shows why the calls repeat: the answer depends only on the position. So I store it by position."

### Approach 2: Store the answer for each house

#### What I say out loud

> "The recursion stays. I add an array with one place for each house. Before I decide about a house, I check if I've done it already. I fill the array with −1 at the start. 0 would be a bad sign for 'unknown', because a row of empty houses really gives 0."

#### Intuition

This technique is **[[a11-memoization|memoization]]**: ask each question once, and look the answer up afterwards. It works because the position i is a complete **state**. It contains everything about the past that matters for the future. Which houses were robbed, or how much money is in the bag, is not needed to decide what is best from here on.

#### Algorithm

1. Fill `memo` with −1.
2. `remember(i)`: return 0 if i is past the end. If `memo[i]` is −1, compute skip and take as before, and store the larger one.
3. Return `memo[i]`. The answer is `remember(0)`.

#### Why it is correct

`decide(i)` returns the same value every time it is called with the same i, since it reads only `nums` and i. So the first result may be used again. It is stored after both branches have finished, so it is complete.

#### Dry run

Example 2. `?` stands for −1.

| Moment | Skip | Take | `memo` after |
|---|---|---|---|
| go down 0 → 1 → 2 → 3 | | | `? ? ? ?` |
| finish house 3 | 0 | 7 + 0 = 7 | `? ? ? 7` |
| finish house 2 | 7 | 2 + 0 = 2 | `? ? 7 7` |
| finish house 1 | 7 | 1 + 7 = 8, the 7 is read | `? 8 7 7` |
| finish house 0 | 8 | 4 + 7 = 11, the 7 is read | `11 8 7 7` |

It returns 11 after 9 calls. Without the array there were 15.

#### Java code

```java title="Approach 2: store the answer for each house"
import java.util.Arrays;

class Solution {
    private static final int UNKNOWN = -1;                  // 0 is a real answer: houses can be empty

    public int rob(int[] nums) {
        int[] memo = new int[nums.length];
        Arrays.fill(memo, UNKNOWN);
        return remember(nums, 0, memo);
    }

    /** The most money from house i to the end of the street, if house i is still allowed. */
    private static int remember(int[] nums, int i, int[] memo) {
        if (i >= nums.length) return 0;
        if (memo[i] == UNKNOWN) {
            int skip = remember(nums, i + 1, memo);
            int take = nums[i] + remember(nums, i + 2, memo);
            memo[i] = Math.max(skip, take);
        }
        return memo[i];
    }
}
```

#### Time complexity

**O(n).** Each house is worked out once and makes two calls: 2n + 1 calls in total. For 30 houses I counted 61 calls instead of 4,356,617. For 100 houses it is 201.

#### Space complexity

**O(n)** for the array and the call stack. At most 101 calls are open at the same time, which is no problem.

#### The bridge to the next approach

> "The array is filled from the last house to the first. I could keep that order in a loop. But I find it easier to let the street grow: first one house, then two, and so on. By symmetry it's the same problem seen from the other end. Then the answer for the whole street is the last entry."

### Approach 3: A table for growing streets

#### What I say out loud

> "`best[k]` is the most money from the first k houses. It does **not** say that house k is robbed. When house k is added, I either leave it out, then it's `best[k - 1]`. Or I take it, then its left neighbour is out, and I add its money to `best[k - 2]`. I start with `best[0] = 0` and `best[1] = nums[0]`."

#### Intuition

Compare this with the two rules that failed. "Even or odd" fixes the pattern in advance. The greedy rule fixes a house and never takes it back. The table does neither. For each length of the street it keeps the best result and leaves open which houses belong to it. A later house can build on `best[k - 2]` whatever that contains.

```text
k                0     1     2     3     4
money of k             4     1     2     7
best[k]          0     4     4     6     ?

skip house 4:   best[3]      =  6
take house 4:   best[2] + 7  = 11      house 3 is out, so go back to k = 2
best[4]         the larger   = 11
```

Notice that `best[2]` is 4, and this 4 comes from house 1. Taking house 4 adds 7 to it. So the gap of two houses appears on its own, without a special rule for it.

#### Algorithm

1. Make an array `best` with n + 1 places. `best[0] = 0`, `best[1] = nums[0]`.
2. For k from 2 to n: `skip = best[k - 1]`, `take = nums[k - 1] + best[k - 2]`, and `best[k]` is the larger one.
3. Return `best[n]`.

The house with the number k has the index k − 1 in `nums`, because the numbers start at 1 and the indices at 0.

#### Why it is correct

**Invariant:** before the round for k, `best[0]` to `best[k - 1]` are the best totals for the first 0 to k − 1 houses.

- **Start:** with no houses there is no money. With one house, taking it is best, since the amount is not negative.
- **Skip:** a choice without house k is a choice from the first k − 1 houses. The best of these is `best[k - 1]`.
- **Take:** a choice with house k can't contain house k − 1. So the rest is a choice from the first k − 2 houses. The best of these is `best[k - 2]`. It may be combined with house k, since no house up to k − 2 is a neighbour of k.
- These two groups contain all allowed choices. The larger of the two bests is the best of all.

#### Dry run

Example 2.

| k | Money | Skip: `best[k-1]` | Take: money + `best[k-2]` | `best[k]` |
|---|---|---|---|---|
| 0 | | | | 0 |
| 1 | 4 | | | 4 |
| 2 | 1 | 4 | 1 + 0 = 1 | 4 (skip) |
| 3 | 2 | 4 | 2 + 4 = 6 | 6 (take) |
| 4 | 7 | 6 | 7 + 4 = 11 | 11 (take) |

It returns 11. In row 3, house 3 was taken for the street of three houses. In row 4 it is not part of the best choice any more. Nothing had to be undone for that, because `best[2]` was still there.

#### Java code

```java title="Approach 3: a table for growing streets"
class Solution {
    public int rob(int[] nums) {
        int n = nums.length;
        int[] best = new int[n + 1];                        // best[k] = most money from the first k houses
        best[1] = nums[0];                                  // best[0] = 0: no houses, no money
        for (int k = 2; k <= n; k++) {
            int skip = best[k - 1];
            int take = nums[k - 1] + best[k - 2];           // house number k has index k - 1
            best[k] = Math.max(skip, take);
        }
        return best[n];
    }
}
```

#### Time complexity

**O(n)**: n − 1 rounds, each with one addition and one comparison.

#### Space complexity

**O(n)** for n + 1 numbers. There is no recursion.

#### The bridge to the next approach

> "Each entry looks back exactly two places. So when I'm at house k, everything before `best[k - 2]` is useless. I keep two numbers. And if both start with 0, I don't even need a special line for the first house."

### Approach 4: Two numbers while walking along the street (recommended)

#### What I say out loud

> "I walk along the houses with two numbers in my head. `last` is the best total up to the house before this one. `beforeLast` is the best total up to the house before that. For the current house, I compare `last` with `beforeLast` plus its money. Then both numbers move on by one house."

#### Intuition

For the first house, both numbers are 0: there are no houses before it. Skip gives 0, take gives 0 + money. So the first house needs no line of its own.

```text
house              4          1          2          7
                before      before     before     before
beforeLast         0          0          4          4
last               0          4          4          6
skip / take      0 / 4      4 / 1      4 / 6      6 / 11
now                4          4          6         11
```

Notice that each column takes over its `beforeLast` from the `last` of the column to the left, and its `last` from the `now` of the column to the left.

#### Algorithm

1. `beforeLast = 0`, `last = 0`.
2. For each amount `money`: `now` is the larger of `last` and `beforeLast + money`. Then `beforeLast = last`, `last = now`.
3. Return `last`.

#### Why it is correct

**Invariant:** when the loop comes to house k, `beforeLast` is `best[k - 2]` and `last` is `best[k - 1]` from Approach 3. For k = 1 there is no `best[-1]`, and the 0 stands for "nothing there". The formula gives `best[1]` = max(0, `nums[0]`) = `nums[0]`, as it should be. Each round computes `best[k]` and shifts the two numbers. After the last house, `last` is `best[n]`.

**The 20-second version to say to the interviewer:**

> "For each house, I keep the best total of the street up to it. A new house is either skipped, then the best stays the same, or taken, then I add its money to the best before its neighbour. Those are all the options. I take the larger one. I only look back two houses, so two variables are enough. O(n) time, O(1) space."

#### Dry run

Example 2.

| `money` | `beforeLast` | `last` | Skip | Take | `now` |
|---|---|---|---|---|---|
| 4 | 0 | 0 | 0 | 0 + 4 = 4 | 4 |
| 1 | 0 | 4 | 4 | 0 + 1 = 1 | 4 |
| 2 | 4 | 4 | 4 | 4 + 2 = 6 | 6 |
| 7 | 4 | 6 | 6 | 4 + 7 = 11 | 11 |

After the shift, `last` is 11. It returns 11.

#### Java code

```java title="Approach 4: two numbers while walking along the street (recommended)"
class Solution {
    public int rob(int[] nums) {
        int beforeLast = 0;                                 // best without the house before this one
        int last = 0;                                       // best up to the house before this one
        for (int money : nums) {
            int now = Math.max(last, beforeLast + money);   // skip this house, or take it
            beforeLast = last;
            last = now;
        }
        return last;
    }
}
```

#### Time complexity

**O(n)**, one round per house. In the worst case a correct algorithm must look at essentially every house, because a single rich house can change the answer. So this is optimal up to a constant factor. For 100 houses it is a few hundred steps.

#### Space complexity

**O(1)**: three numbers. The array is only read.

## 5. Comparison table

n = the number of houses. No approach depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Take or skip each house | O(1.62^n) | O(1.62^n) | O(n) call stack |
| 2. Store the answer for each house | O(n) | O(n) | O(n) array and call stack |
| 3. A table for growing streets | O(n) | O(n) | O(n) |
| 4. Two numbers | O(n) | O(n) | O(1) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Take or skip | Shows both options and why they are complete | Hopeless for 100 houses | As the first idea, and to test the others |
| 2. Store the answers | A small change to the recursion | Array and call stack | If the houses form a more complex shape, such as a tree |
| 3. Table | Every step can be checked; the houses can be found from it | Memory for the whole street | If the robbed houses must be named |
| 4. Two numbers | Short, constant memory, no special cases | Only the amount is known at the end | The answer |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 4, after you have explained the rule with the table of Approach 3. The variables alone look like a trick. With the table behind them they are easy to believe.

**Is it optimal?** Yes: O(n) time with O(1) extra memory, and the amounts must be read anyway.

**When another one is better in practice:** if the plan of the robbery is wanted, and not only its value, use the table.

**Where to stop:** at two variables. Use the remaining time to show the two counterexamples, because interviewers often ask for them.

## 7. Interview script: code it and test it

### What I say while coding

> "I start both variables with 0. That's the best for an empty street."

> "`Math.max(last, beforeLast + money)`: skip this house, or take it. `last` already contains the best without this house. `beforeLast` is the best that ends before its neighbour."

> "I store the result in `now`, because I still need the old `last` for the shift."

> "After the loop, `last` includes the last house as an option, so I return it. No further comparison is needed."

### Testing out loud

**A normal case, `[2, 7, 9, 3, 1]`:** `now` is 2, 7, 11, 11, 12. At the house with 3, skip gives 11 and take gives 10, so it's skipped. At the last one, 11 + 1 = 12 wins. It returns 12. Correct.

**One house, `[5]`:** max(0, 0 + 5) = 5. It returns 5. Correct.

**Two houses, `[2, 9]`:** first 2. Then skip 2, take 0 + 9 = 9. It returns 9. Correct.

**All empty, `[0, 0, 0]`:** every `now` is 0. It returns 0. Correct.

**Both ends, `[5, 9, 5]`:** first 5. Then skip 5, take 9, so 9. Then skip 9, take 5 + 5 = 10. It returns 10. The 9 was the best for two houses and is dropped again. Correct.

**A gap of two, `[4, 1, 2, 7]`:** 4, 4, 6, 11. It returns 11. Correct.

**100 houses with 400 each:** 50 houses can be taken, 50 · 400 = 20,000. The program returns 20000. Correct.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | Straight line, longer gaps, no negative amounts |
| Wrong shortcuts | 3 min | One counterexample each for "even or odd" and greedy |
| Recursion | 6 min | Take or skip, repeated questions |
| Table | 7 min | What `best[k]` means, both candidates, start values |
| Code | 5 min | Two variables |
| Test | 5 min | One house, two houses, gap of two |
| Challenges and follow-ups | 13 min | Naming the houses, circle, tree |
| Reserve | 3 min | |

**Where the time should go:** into the meaning of `best[k]`: the best of the first k houses, no matter if house k is robbed.

**If you get stuck:**

1. Decide about one house only. Say aloud: "If I take it, then … If I don't, then …"
2. If your rule needs to know whether the previous house was robbed, look two entries back instead of one. That makes the question unnecessary.
3. If you doubt the rule, fill the table for `[4, 1, 2, 7]` by hand.

## 9. Interviewer challenges

### About wrong shortcuts

#### Isn't the answer the larger one of "all even houses" and "all odd houses"?

**What they are testing:** whether you can refute a plausible idea quickly.

**How to reason:** look for a street where it pays to leave out two houses in a row.

**What I say:** "No. In `[4, 1, 2, 7]` the even houses give 6 and the odd ones 8. But the first and the last house give 11. The best choice changes from even to odd by a longer gap. A small one is `[2, 1, 1, 2]`: both patterns give 3, and the best is 4."

**Nuance:** for up to three houses the shortcut is right. One house can't show the problem, and with three houses the only choices worth looking at are the two ends or the middle.

#### Why not take the richest house first, then the next possible one, and so on?

**What they are testing:** whether you see the cost of a greedy choice.

**How to reason:** what does a rich house block? Can the blocked houses together be worth more?

**What I say:** "A house in the middle blocks two others. In `[5, 9, 5]` I'd take 9 and lose 5 + 5 = 10. The greedy rule compares single houses. But the real price of taking a house is everything I can't take any more."

**Nuance:** in the first two examples the greedy rule finds the right answer, 12 and 11. That's why it is dangerous: the usual tests don't catch it. The lesson [[a10-local-vs-global|Local versus Global Optima]] has more such cases.

### About the table

#### When you take house k, how do you know that house k − 2 and house k don't cause a problem? Your table doesn't say which houses were robbed.

**What they are testing:** whether you understand what the state has to contain.

**How to reason:** which house is the only one on the left that could conflict with house k?

**What I say:** "Only house k − 1 is a left neighbour of house k. `best[k - 2]` is about houses up to k − 2, so house k − 1 is not in it. Whether house k − 2 itself is robbed doesn't matter, since it's not a neighbour of k. So I never need to know which houses were robbed."

**Nuance:** another solution stores two numbers per house: best with this house robbed, and best with it not robbed. It is right as well, and it is the way to go when the rules get more complicated. The lesson [[a11-state-machine-dp|State Machine DP]] is built on this idea.

#### What if some amounts were negative?

**What they are testing:** which steps depend on the constraint.

**How to reason:** does any step assume that taking a house is never a loss?

**What I say:** "In Approach 4 nothing changes. `max(last, ...)` skips a house that would reduce the total, and with only negative houses the result is 0, for robbing nothing. In Approach 3, I'd have to write `best[1] = Math.max(0, nums[0])`. In Approach 2 the results are still never negative, because skipping everything gives 0. So −1 stays a safe sign."

**Nuance:** if the robber must take at least one house, the start value 0 is wrong, and the task needs a different start.

## 10. Follow-up questions the interviewer might ask

**"Which houses are robbed?"**
Keep the table and walk back from k = n. If `best[k]` equals `best[k - 1]`, house k is not needed: go to k − 1. Otherwise it was taken: note it, and go to k − 2. For `[4, 1, 2, 7]` this gives house 4, then house 2 is passed, then house 1. O(n) time and space.

**"The houses stand in a circle."**
Then the first and the last house are neighbours. Solve the street without the last house and the street without the first house, and take the larger result. O(n) time, O(1) space. That is [[nc-house-robber-ii|House Robber II]].

**"The houses form a binary tree."**
A house and its parent must not both be robbed. Return two numbers for each subtree: best with its top house, and best without it. O(n) time, O(h) space for the height h. That is [[nc-house-robber-iii|House Robber III]].

**"At least g houses must lie between two robbed ones."**
If house k is taken, the rest comes from the first k − 1 − g houses: `best[k] = max(best[k - 1], nums[k - 1] + best[max(0, k - 1 - g)])`. O(n) time. It needs the last g + 1 entries, so O(g) space.

**"The amounts arrive one by one, and I want the best after each house."**
Approach 4 does this already. `last` is the answer for all houses seen so far. O(1) time per house, O(1) space.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Even or odd.** `[4, 1, 2, 7]` gives `8` instead of `11` (verified).
- **Richest house first.** `[5, 9, 5]` gives `9` instead of `10` (verified).
- **Reading `best[k]` as "house k is robbed".** Then the last entry would not be the answer, and "skip" would make no sense. The entry only says how much is possible with the first k houses.

### Implementation mistakes

> [!MISTAKE] Setting `best[2]` to `nums[1]`
> For two houses the best is the **larger** of the two. With `best[2] = nums[1]`, the street `[2, 1, 1, 2]` gives `3` instead of `4` (verified). For `[2, 7, 9, 3, 1]` the result is still right, because the second house is the richer one there.

- **Shifting in the wrong order.** With `last = now; beforeLast = last;` both variables are equal, and every house is added: `[4, 1, 2, 7]` gives `14` (verified).
- **0 as the sign for "unknown".** The results are right, but empty houses are computed again each time. For 30 empty houses it takes 4,356,617 calls, the same as without the array (counted).
- **Mixing house numbers and indices.** The k-th house is `nums[k - 1]`. Writing `nums[k]` in the last round reads past the end of the array.

## 12. Pattern recognition

**The pattern:** take or skip, on a line. For each element there are two options, and one of them blocks a neighbour. See [[a11-1d-dp|1D Dynamic Programming]], which derives this problem as well.

**Signals in the problem statement:**

- Choose elements from a row for the largest sum, where the order is fixed.
- Taking one element forbids others that are close to it.
- Greedy rules sound right and fail on three or four elements.

**Related problems in this list:**

- [[nc-house-robber-ii|House Robber II]]: the same houses in a circle.
- [[nc-house-robber-iii|House Robber III]]: the same rule in a binary tree.
- [[nc-climbing-stairs|Climbing Stairs]]: also looks back two places, but adds the options.
- [[nc-min-cost-climbing-stairs|Min Cost Climbing Stairs]]: two options with prices, and the smaller one wins.
- [[cses-projects|Projects]]: take or skip, where a project blocks all others that overlap with it.

**Takeaway:** when you take an element, jump back over everything it blocks, and add the best that is left there.

## 13. 60-second revision card

**Key insight:** the best for the first k houses is the larger of "skip house k" (best for k − 1) and "take house k" (its money plus the best for k − 2).

**Invariant:** `last` and `beforeLast` are the best totals up to the previous house and up to the one before it.

**Complexity:** O(n) time, O(1) space.

**Code skeleton:**

```java fragment="public int rob(int[] nums)" title="House Robber"
int beforeLast = 0, last = 0;
for (int money : nums) {
    int now = Math.max(last, beforeLast + money);
    beforeLast = last;
    last = now;
}
return last;
```

**Main traps:**

- Gaps can be longer than one house.
- Greedy and "even or odd" are wrong.
- The entry for two houses is a maximum.
- Shift `beforeLast` before `last`.

**What to say in one breath:** "For every house I either skip it and keep the best so far, or take it and add its money to the best before its neighbour. I keep the larger one. That looks back only two houses, so I walk once along the street with two variables. O(n) time, O(1) space."
