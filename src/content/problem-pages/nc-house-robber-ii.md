---
problemId: nc-house-robber-ii
title: House Robber II
source: neetcode
sourceUrl: https://leetcode.com/problems/house-robber-ii/
difficulty: medium
patterns: [1d-dp, dynamic-programming, array]
relatedLessons: [a11-1d-dp, a11-memoization, a11-state-machine-dp, a14-edge-cases, a1-recursion]
companies: []
timeToSolve: 25
---

## 1. Problem restatement

A number of houses stand in a **circle**. The array `nums` tells how much money is in each house. The robber may take the money from any set of houses, but never from two neighbours, because that sets off the alarm. In a circle, the last house in the array is also a neighbour of the first one. Return the largest total amount the robber can get.

**Example 1** (a LeetCode example)

- Input: `nums = [2, 3, 2]`
- Output: `3`
- Why: the first and the last house are neighbours, so 2 + 2 is not allowed. One single house is the most, and the best one has 3.

**Example 2** (an extra example)

- Input: `nums = [6, 1, 5, 1, 4]`
- Output: `11`
- Why: take 6 and 5. On a straight street, 6 + 5 + 4 = 15 would be possible, but here the 4 stands next to the 6.

**What the problem statement guarantees**

- 1 ≤ `nums.length` ≤ 100.
- 0 ≤ `nums[i]` ≤ 1000.

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. It helps a lot if you have solved the version with a straight street before. If not, do that one first.

**How to practise**

1. Set a timer for 25 minutes and talk out loud.
2. Draw the circle for `[6, 1, 5, 1, 4]` and solve it by hand.
3. Say precisely what is different from the straight street. How many pairs of neighbours are new?
4. Take your solution for the straight street. Find an input where it gives a wrong result here, and say why.
5. Write the code. Test it with one house and with two houses.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Only one pair of neighbours is new: the first and the last house. What can you say about these two houses in every allowed choice?

> [!HINT] Hint 2: the kind of tool you need
> At least one of the two is not robbed. If you know which one, you can remove it from the circle. What shape is left? Can you solve that already?

> [!HINT] Hint 3: almost the whole plan
> Solve the straight street twice: once without the last house, once without the first house. Return the larger result. If there is only one house, both streets would be empty, so answer this case first.

**Check yourself before revealing the walkthrough**

- [ ] `[2, 3, 2]` gives 3, not 4
- [ ] `[6, 1, 5, 1, 4]` gives 11, not 15
- [ ] `[1, 2, 3]` gives 3
- [ ] `[5]` gives 5, not 0
- [ ] I can explain why it is no problem that both streets share most of their houses

## 3. Interview script: understand the problem (≈3 min)

**Me:** This is like the straight street: choose houses, no two neighbours, largest sum. The new thing is the circle. So the first and the last house can't both be robbed?

**Interviewer:** Exactly.

**Me:** That's one additional forbidden pair. Everything else stays. Let me draw an example and see what the old solution would do.

```mermaid title="nums = [6, 1, 5, 1, 4] in a circle"
flowchart LR
    A["house 0: 6"] --- B["house 1: 1"]
    B --- C["house 2: 5"]
    C --- D["house 3: 1"]
    D --- E["house 4: 4"]
    E ---|"the new pair"| A
```

**Me:** On a straight street, I'd take 6, 5 and 4, that's 15. In the circle, 6 and 4 are neighbours. So I must give up at least one of them. Without the 4 I get 6 + 5 = 11. Without the 6 I get 5 + 4 = 9. So 11.

**Interviewer:** Is giving up the smaller of the two always right?

**Me:** I doubt it. When I give one up, other houses may become better. In `[2, 3, 2]` the straight street gives 2 + 2 = 4. If I only subtracted a 2, I'd get 2. But 3 is possible. So I have to solve the rest again, not repair the old result.

**Interviewer:** Good. Anything about small inputs?

**Me:** One house. Is it its own neighbour then? I'd say no, and the robber can take it.

**Interviewer:** Yes, take it.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ `nums.length` ≤ 100 | One house is legal and needs attention. Trying all sets of 100 houses is impossible. |
| 0 ≤ `nums[i]` ≤ 1000 | At most 50 houses can be taken, so the total is at most 50,000. `int` is enough. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| The first and the last house are neighbours | At most one of them is robbed. The whole solution comes from this sentence. |
| A single house may be robbed | For n = 1 the answer is `nums[0]`. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| Two houses are neighbours, and nothing special happens because they touch on both sides | For n = 2 the answer is the larger amount, as on a street. |
| The numbering starts anywhere on the circle | Turning the array round must not change the answer. That is a good test. |

### Edge cases I will keep in mind

- One house: `[5]`.
- Two houses: `[4, 9]`, and the other way round, `[9, 4]`.
- Three houses, where all are neighbours of each other: `[2, 3, 2]` and `[1, 2, 3]`.
- The straight street has its best choice without a conflict: `[1, 2, 3, 1]`.
- All houses are empty: `[0, 0, 0, 0]`.
- The richest circle: 100 houses with 1000 each.

## 4. Think out loud: from first idea to best solution

> "The straight street is solved by walking along and deciding 'take or skip'. In the circle, the decision about the last house depends on the very first one. I can carry this information with me as a flag. That works, first slowly, then with stored results. But then I see that the flag has only two values, and each value describes a straight street. So I need no new method at all, only the old one, twice."

The straight version is [[nc-house-robber|House Robber]]. In short: `best` for the first k houses is the larger of "skip house k", which is the best for k − 1 houses, and "take house k", which is its money plus the best for k − 2 houses. Two variables are enough for it.

### Approach 1: Take or skip, and remember what happened to house 0 (too slow)

#### What I say out loud

> "I walk from house 0 to the end. At each house I skip it, or I take it and jump over the next one. At the last house I need to know if house 0 was robbed. So I pass this along as a yes-or-no value, `tookFirst`. If it's yes, the last house may only be skipped."

#### Intuition

On a straight street, the position is all I have to know. Here it is not. Suppose I stand in front of the last house. In one story I robbed house 0, in another one I didn't. The position is the same, but the possibilities are different. So the **state** has to grow by exactly this one piece of information.

```mermaid title="All calls for nums = [2, 3, 2]; yes or no: was house 0 robbed?"
flowchart TD
    A["house 0, no: 3"] -->|skip| B["house 1, no: 3"]
    A -->|take 2| C["house 2, yes: 0"]
    B -->|skip| D["house 2, no: 2"]
    B -->|take 3| E["past the end: 0"]
    D -->|skip| F["past the end: 0"]
    D -->|take 2| G["past the end: 0"]
    C -->|skip| H["past the end: 0"]
    C -.->|take| X["not allowed"]
```

Notice the two boxes for house 2. With "no", the last house brings 2. With "yes", it brings 0, because it stands next to house 0. This is the only place where the flag changes something.

#### Algorithm

`decide(i, tookFirst)` is the most money from house i to the last one:

1. If i is past the last house, return 0.
2. `skip` = `decide(i + 1, tookFirst)`.
3. If i is the last house and `tookFirst` is true, return `skip`.
4. `take` = `nums[i]` + `decide(i + 2, …)`. The flag becomes true if i is 0.
5. Return the larger one. The answer is `decide(0, false)`.

#### Why it is correct

- **Pairs next to each other in the array:** after "take", the next house is jumped over. So such a pair is never robbed.
- **The pair of last and first house:** step 3 forbids it, and the flag is right, because it is set only when house 0 is taken, and it is never changed later.
- **Nothing is lost:** every allowed choice is a series of take-or-skip decisions which the method can make.
- **One house:** i = 0 is the first and the last house at the same time. The flag is still false when the decision is made, so the house can be taken.

#### Dry run

`nums = [2, 3, 2]`, in the order in which the calls finish. The calls past the end return 0.

| Call | Skip | Take | Returns |
|---|---|---|---|
| house 2, no | 0 | 2 + 0 = 2 | 2 |
| house 1, no | 2 | 3 + 0 = 3 | 3 |
| house 2, yes | 0 | not allowed | 0 |
| house 0, no | 3 | 2 + 0 = 2 | 3 |

It returns 3, after 8 calls.

#### Java code

```java title="Approach 1: take or skip, and remember house 0 (only for small circles)"
class Solution {
    public int rob(int[] nums) {
        return decide(nums, 0, false);
    }

    /** The most money from house i to the last house. tookFirst: was house 0 robbed? */
    private static int decide(int[] nums, int i, boolean tookFirst) {
        int n = nums.length;
        if (i >= n) return 0;
        int skip = decide(nums, i + 1, tookFirst);
        if (i == n - 1 && tookFirst) return skip;           // the last house is a neighbour of house 0
        int take = nums[i] + decide(nums, i + 2, tookFirst || i == 0);
        return Math.max(skip, take);
    }
}
```

#### Time complexity

**O(1.62^n)**, exponential, as for the straight street. I counted 266 calls for 10 houses, 32,837 for 20, and 4,038,806 for 30. Ten more houses mean about 123 times as many calls. 100 houses are out of reach.

#### Space complexity

**O(n)** for the call stack.

#### The bridge to the next approach

> "How many different calls are there? 100 positions, and two values of the flag. So at most 200 questions, asked an astronomical number of times. I'll store the answers. But I must store them by both values, position and flag."

### Approach 2: Store the answers for position and flag

#### What I say out loud

> "I use an array with two rows. Row 0 is for 'house 0 was not robbed', row 1 for 'house 0 was robbed'. Each row has a place for every position. Before I compute, I look there. −1 means unknown, since 0 is a possible answer."

#### Intuition

This is **[[a11-memoization|memoization]]** with a state of two parts. The key must contain everything on which the answer depends. If I stored by position only, the answer for the last house from the story "house 0 not robbed" would be used in the story "house 0 robbed". I tried that. For `[2, 3, 2]` it gives 4, which is the answer for the straight street.

```text
nums              6     1     5     1     4
house             0     1     2     3     4
row 0 (no)       11     9     9     4     4
row 1 (yes)       .     .     5     1     0
```

Notice the last column: 4 in the upper row, 0 in the lower one. The two rows differ because of that, all the way to the left. And there are two empty places. If house 0 is robbed, the walk continues at house 2.

#### Algorithm

1. Fill both rows with −1.
2. `remember(i, first)`: return 0 past the end. Return the stored value if there is one.
3. Otherwise compute skip, and take if it is allowed, as in Approach 1. Store and return the larger one.
4. The answer is `remember(0, 0)`.

#### Why it is correct

The result of `decide` depends on i, on the flag, and on `nums`, which does not change. So two calls with the same i and the same flag have the same result. Everything else is as in Approach 1.

#### Dry run

`nums = [6, 1, 5, 1, 4]`, in the order in which the places are filled.

| House, flag | Skip | Take | Stored |
|---|---|---|---|
| 4, no | 0 | 4 + 0 = 4 | 4 |
| 3, no | 4 | 1 + 0 = 1 | 4 |
| 2, no | 4 | 5 + 4 = 9 (the 4 is read) | 9 |
| 1, no | 9 | 1 + 4 = 5 (the 4 is read) | 9 |
| 4, yes | 0 | not allowed | 0 |
| 3, yes | 0 | 1 + 0 = 1 | 1 |
| 2, yes | 1 | 5 + 0 = 5 (the 0 is read) | 5 |
| 0, no | 9 | 6 + 5 = 11 | 11 |

It returns 11, after 16 calls. Without the array there are 23.

#### Java code

```java title="Approach 2: store the answers for position and flag"
import java.util.Arrays;

class Solution {
    private static final int UNKNOWN = -1;

    public int rob(int[] nums) {
        int[][] memo = new int[2][nums.length];             // row 0: house 0 not robbed, row 1: robbed
        for (int[] row : memo) Arrays.fill(row, UNKNOWN);
        return remember(nums, 0, 0, memo);
    }

    /** The most money from house i to the last house. first = 1 if house 0 was robbed, else 0. */
    private static int remember(int[] nums, int i, int first, int[][] memo) {
        int n = nums.length;
        if (i >= n) return 0;
        if (memo[first][i] != UNKNOWN) return memo[first][i];
        int most = remember(nums, i + 1, first, memo);      // skip house i
        if (i < n - 1 || first == 0) {                      // the last house needs house 0 untouched
            int take = nums[i] + remember(nums, i + 2, i == 0 ? 1 : first, memo);
            most = Math.max(most, take);
        }
        memo[first][i] = most;
        return most;
    }
}
```

#### Time complexity

**O(n).** There are at most 2n places, and each one is computed once with at most two calls. For 100 houses I counted 396 calls.

#### Space complexity

**O(n)**: 2n numbers in the array, and up to n + 1 open calls.

#### The bridge to the next approach

> "Let me look at the two rows separately. After the decision about house 0, the flag never changes again. So the program never switches between the rows. Row 0 is a walk over the houses 1 to n − 1, all of them allowed. That's a straight street! In row 1, house 0 is taken, and the last house is forbidden. So it's a straight street without the last house.
>
> So the circle is only two straight streets. I know how to solve these with two variables."

### Approach 3: Two straight streets (recommended)

#### What I say out loud

> "The first and the last house are never robbed together. So in every allowed choice, at least one of them is left out. If the last one is left out, I'm on the street from house 0 to n − 2. If the first one is left out, I'm on the street from 1 to n − 1. I solve both with the method for the straight street and return the larger result. For one house, I return its amount directly."

#### Intuition

Removing one house cuts the circle open. What remains is a line, and its ends are not neighbours any more, since the house between them is gone.

```text
circle:           6   1   5   1   4        6 and 4 are neighbours

without last:    [6   1   5   1]  x        best line: 6 + 5 = 11
without first:    x  [1   5   1   4]       best line: 5 + 4 =  9
                                           larger one:         11
```

Notice that the house marked with x is not robbed in this street, but nothing says that the other end **must** be robbed. In the first street, house 0 may be taken or not. The method for the straight street decides that.

#### Algorithm

1. If n is 1, return `nums[0]`.
2. `withoutLast` = the best for the straight street of the houses 0 to n − 2.
3. `withoutFirst` = the best for the straight street of the houses 1 to n − 1.
4. Return the larger one.

#### Why it is correct

Two things have to be shown.

- **Each result is allowed in the circle.** In the first street, house n − 1 is not robbed. So the pair of last and first house can't be a problem, and all other pairs are checked by the straight method. The same holds for the second street, where house 0 is not robbed.
- **No allowed choice is missed.** Take the best choice in the circle. It doesn't contain both house 0 and house n − 1, since they are neighbours. If house n − 1 is missing, the choice lies completely in the first street. If house 0 is missing, it lies in the second one. If both are missing, it lies in both. In each case one of the two results is at least as large.

**Is it a problem that the streets overlap?** No. A choice without both ends is looked at twice. For a maximum that does no harm: the larger of two numbers doesn't change if a candidate appears twice. For counting it would be wrong, because such a choice would be counted twice.

**The invariant inside `robLine`** is that of House Robber: `last` is the best for the houses from `from` up to the previous one, and `beforeLast` the best without that previous house.

**The 20-second version to say to the interviewer:**

> "In a circle, the first and the last house are neighbours, so at least one of them is not robbed. If I remove that one, the circle becomes a straight street. I don't know which one to remove, so I try both: houses 0 to n − 2 and houses 1 to n − 1. Each is the normal House Robber with two variables. The larger result is the answer. One house is a special case. O(n) time, O(1) space."

#### Dry run

`nums = [6, 1, 5, 1, 4]`.

First street, houses 0 to 3:

| House | Money | `beforeLast` | `last` | Skip | Take | `now` |
|---|---|---|---|---|---|---|
| 0 | 6 | 0 | 0 | 0 | 6 | 6 |
| 1 | 1 | 0 | 6 | 6 | 1 | 6 |
| 2 | 5 | 6 | 6 | 6 | 11 | 11 |
| 3 | 1 | 6 | 11 | 11 | 7 | 11 |

Second street, houses 1 to 4:

| House | Money | `beforeLast` | `last` | Skip | Take | `now` |
|---|---|---|---|---|---|---|
| 1 | 1 | 0 | 0 | 0 | 1 | 1 |
| 2 | 5 | 0 | 1 | 1 | 5 | 5 |
| 3 | 1 | 1 | 5 | 5 | 2 | 5 |
| 4 | 4 | 5 | 5 | 5 | 9 | 9 |

max(11, 9) = 11. It returns 11. Note that the values of the second street start from 0 again. Nothing is taken over from the first one.

#### Java code

```java title="Approach 3: two straight streets (recommended)"
class Solution {
    public int rob(int[] nums) {
        int n = nums.length;
        if (n == 1) return nums[0];                         // both lines below would be empty
        int withoutLast = robLine(nums, 0, n - 2);
        int withoutFirst = robLine(nums, 1, n - 1);
        return Math.max(withoutLast, withoutFirst);
    }

    /** House Robber on the straight line of houses from..to (both included). */
    private static int robLine(int[] nums, int from, int to) {
        int beforeLast = 0, last = 0;
        for (int i = from; i <= to; i++) {
            int now = Math.max(last, beforeLast + nums[i]); // skip house i, or take it
            beforeLast = last;
            last = now;
        }
        return last;
    }
}
```

#### Time complexity

**O(n)**: two walks over n − 1 houses each. For n = 100 that is 198 rounds. In the worst case a correct algorithm has to look at essentially every house, so it can't be better than Ω(n).

#### Space complexity

**O(1)**: a few numbers. `robLine` gets the limits `from` and `to`, so no part of the array is copied.

## 5. Comparison table

n = the number of houses. No approach depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Take or skip, and remember house 0 | O(1.62^n) | O(1.62^n) | O(n) call stack |
| 2. Store the answers for position and flag | O(n) | O(n) | O(n) array and call stack |
| 3. Two straight streets | O(n) | O(n) | O(1) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Remember house 0 | Follows the walk around the circle directly | Hopeless for 100 houses | To find the missing piece of information, and for tests |
| 2. Position and flag | Works also when the first decision has a more complicated effect on the end | Two-part key is easy to get wrong | If the circle can't be cut into independent lines |
| 3. Two straight streets | Uses a known method unchanged; constant memory | Needs the argument for the two cases, and a line for n = 1 | The answer |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. Say the sentence "first and last are never both robbed" at the beginning. The interviewer then knows that you have seen the point.

**Is it optimal?** Yes, up to constant factors, in time and in memory.

**When another one is better in practice:** hardly ever for this problem. The idea of Approach 2, carrying the first decision along, is useful when the two cases share more than a removed house.

**Where to stop:** the two walks can be put into one loop with four variables. That does the same work and is harder to read. I would not do it.

## 7. Interview script: code it and test it

### What I say while coding

> "First the special case. For one house, both streets would be empty, and the result would be 0. So I return `nums[0]`."

> "I write a helper for a straight street with the limits `from` and `to`, both included. Then I don't have to copy parts of the array."

> "The two calls are 0 to n − 2 and 1 to n − 1. Each leaves out exactly one house, one end of the array."

> "Inside the helper it's the normal rule: skip this house and keep `last`, or take it and add it to `beforeLast`. Both start with 0 in each call."

### Testing out loud

**A normal case, `[6, 1, 5, 1, 4]`:** the streets give 11 and 9. It returns 11. Correct.

**One house, `[5]`:** the first line returns 5. Correct.

**Two houses, `[4, 9]`:** the streets are house 0 alone, 4, and house 1 alone, 9. It returns 9. For `[9, 4]` they give 9 and 4, and it returns 9. Correct.

**Three houses, `[2, 3, 2]`:** `[2, 3]` gives 3, and `[3, 2]` gives 3. It returns 3. Correct.

**Three houses, `[1, 2, 3]`:** `[1, 2]` gives 2, and `[2, 3]` gives 3. It returns 3. Here the second street is the better one, so both calls are needed. Correct.

**No conflict, `[1, 2, 3, 1]`:** `[1, 2, 3]` gives 1 + 3 = 4, and `[2, 3, 1]` gives 3. It returns 4, the same as on a straight street. Correct.

**All empty, `[0, 0, 0, 0]`:** both give 0. It returns 0. Correct.

**100 houses with 1000 each:** each street has 99 houses, and 50 of them can be taken. The program returns 50000. In a circle of 100, every second house is allowed, that's 50 houses. Correct.

**99 houses with 1000 each:** here the circle costs something. Each street has 98 houses, so 49 can be taken, and the result is 49000. A straight street with 99 houses would allow 50. Correct.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | The new pair of neighbours, one house |
| Recall the straight street | 6 min | Rule, two variables. Allow more if it is new to you |
| What breaks | 4 min | `[2, 3, 2]` with the old method |
| Two cases | 6 min | The argument, and why the overlap is harmless |
| Code | 7 min | Helper with limits, special case |
| Test | 6 min | n = 1, 2, 3 |
| Challenges and follow-ups | 10 min | Subtracting, counting, longer distances |
| Reserve | 3 min | |

**Where the time should go:** into the argument that the two streets cover everything. The code is mostly the one from the straight street.

**If you get stuck:**

1. Ask which single fact is missing at the last house. It is "was house 0 robbed?".
2. Try both answers to this question separately. Each one gives a problem without a circle.
3. If you don't remember the straight version, solve that first and say so. It is most of the work.

## 9. Interviewer challenges

### About the two cases

#### In your first street you leave out the last house. But what if house 0 isn't robbed there either?

**What they are testing:** whether you know that the cases are "at least one is missing", and not "exactly one is missing".

**How to reason:** what does the call for 0 to n − 2 really demand?

**What I say:** "That's allowed. The first call only says that the last house is not robbed. About house 0 it says nothing. If the best choice leaves out both ends, both calls can find it. I return a maximum, so it doesn't matter that it is found twice."

**Nuance:** there is also a split without overlap: "house 0 is robbed" means `nums[0]` plus the street from 2 to n − 2, and "house 0 is not robbed" means the street from 1 to n − 1. My tests use this split as a second opinion. For counting problems it is the right one.

#### Could you solve the straight street once, and subtract the smaller end if both ends were taken?

**What they are testing:** whether you check a shortcut before you trust it.

**How to reason:** if one end is given up, is the rest of the choice still the best one?

**What I say:** "No. In `[2, 3, 2]` the straight street gives 2 + 2 = 4. Minus 2 leaves 2, but the best is 3. When an end is given up, a completely different choice can become the best. The shortcut keeps the old choice for the middle."

**Nuance:** for `[6, 1, 5, 1, 4]` the shortcut gives 15 − 4 = 11, which is right by luck. One example is not a proof.

### About the edges

#### Why do you need the special case for one house? And why not for two?

**What they are testing:** whether you go through small sizes instead of adding checks out of fear.

**How to reason:** write down both ranges for n = 1, 2 and 3.

**What I say:** "For n = 1 the ranges are 0 to −1 and 1 to 0. Both are empty, so both results are 0, and the answer should be `nums[0]`. For n = 2 the ranges are 0 to 0 and 1 to 1. Each contains one house, and the maximum of the two is right. For n = 3 each street has two neighbouring houses, and the helper picks the richer one. So only n = 1 needs a line."

**Nuance:** the reason is in the argument, too. "The first and the last house are not both robbed" is only true if they are two different houses.

#### Does the answer depend on where you cut the circle?

**What they are testing:** whether you see the symmetry of a circle.

**How to reason:** the argument uses one pair of neighbours. Which properties of this pair did I use?

**What I say:** "No. I used only that the two houses are neighbours. Any other pair next to each other would work as well. The first and the last one are convenient, because both streets are then connected parts of the array."

**Nuance:** this gives a good random test. Turn the array round by some places, and the result has to stay the same.

## 10. Follow-up questions the interviewer might ask

**"Which houses are robbed?"**
Keep a full table for each of the two streets. Take the street with the larger result and walk back through its table, as in House Robber. O(n) time and space.

**"How many allowed choices are there, including robbing nothing?"**
Now the overlap matters. Use the split without overlap: choices without house 0 (any allowed choice on the street 1 to n − 1), plus choices with house 0 (any allowed choice on the street 2 to n − 2). On a street, the number for k houses is the number for k − 1 plus the number for k − 2. O(n) time, O(1) space. The numbers grow exponentially, so ask for a modulus.

**"Between two robbed houses there must be at least two others, also around the circle."**
Then a robbed house forbids two houses on each side, and removing one end is not enough. Distinguish what happens at the start: house 0 is robbed, or house 1 is robbed, or neither. In each case the last houses that are blocked are known, and the rest is a line. That is three lines instead of two, still O(n) time.

**"The houses form a tree."**
There is no circle to cut. Return two numbers for each subtree, with and without its top house: [[nc-house-robber-iii|House Robber III]]. O(n) time, O(h) space for the height h.

**"What is the largest sum of a connected part of a circular array?"**
It is a different problem with the same first question: does the best part cross the end of the array or not? Both cases are reduced to a line. See [[nc-maximum-sum-circular-subarray|Maximum Sum Circular Subarray]]. O(n) time, O(1) space.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Using the straight solution unchanged.** `[2, 3, 2]` gives `4` instead of `3`, and `[6, 1, 5, 1, 4]` gives `15` instead of `11` (verified).
- **Trying only one of the two streets.** Without the first house, `[4, 1, 2, 7, 3]` gives `8` instead of `11` (verified). Without the last house, `[1, 2, 3]` gives `2` instead of `3` (verified).
- **Repairing the straight result by subtraction.** `[2, 3, 2]` gives `2` instead of `3` (verified).
- **Believing that one end must be robbed.** In `[1, 9, 1, 9, 1]` the best is 9 + 9 = 18, and neither end is robbed.

### Implementation mistakes

> [!MISTAKE] Forgetting the case n = 1
> Both streets are empty then, and the program returns `0` for `[5]` (verified). All larger inputs are right, so the mistake is easy to overlook.

- **Storing the answers by position only.** In Approach 2, one row instead of two gives `4` for `[2, 3, 2]` and `15` for `[6, 1, 5, 1, 4]` (verified). For `[1, 2, 3, 1]` the result is right.
- **A wrong upper limit.** If `to` is included in the loop and the first call uses n − 1, the last house is back in the street, and `[2, 3, 2]` gives `4` (verified).
- **Keeping the two variables between the calls.** They have to start at 0 for each street. Local variables in a helper do that without extra care.

## 12. Pattern recognition

**The pattern:** break a circle by a case distinction. Choose one place where the circle closes, list the possible decisions there, and solve a line for each of them. The lesson [[a11-1d-dp|1D Dynamic Programming]] has a section about it.

**Signals in the problem statement:**

- "Arranged in a circle", "the first is next to the last", "circular array".
- You know how to solve the straight version.
- The first decision has an effect on the last one.

**Related problems in this list:**

- [[nc-house-robber|House Robber]]: the straight street, which is used twice here.
- [[nc-house-robber-iii|House Robber III]]: the same rule in a tree.
- [[nc-maximum-sum-circular-subarray|Maximum Sum Circular Subarray]]: another circle that is turned into lines.
- [[nc-min-cost-climbing-stairs|Min Cost Climbing Stairs]]: a line with two possible starts.

**Takeaway:** don't invent a method for the circle. Find a fact about one place that is true in every solution, and use it to cut the circle open.

## 13. 60-second revision card

**Key insight:** the first and the last house are neighbours, so at least one of them is not robbed. Remove it, and a straight street is left.

**Invariant (in the helper):** `last` is the best for this street up to the previous house, `beforeLast` the best up to the one before that.

**Complexity:** O(n) time, O(1) space.

**Code skeleton:**

```java title="House Robber II: the compact version"
class Solution {
    public int rob(int[] nums) {
        int n = nums.length;
        if (n == 1) return nums[0];
        return Math.max(line(nums, 0, n - 2), line(nums, 1, n - 1));
    }

    private static int line(int[] nums, int from, int to) {
        int beforeLast = 0, last = 0;
        for (int i = from; i <= to; i++) {
            int now = Math.max(last, beforeLast + nums[i]);
            beforeLast = last;
            last = now;
        }
        return last;
    }
}
```

**Main traps:**

- n = 1 needs its own line.
- Both streets are needed.
- The overlap is harmless for a maximum, not for counting.
- Don't subtract an end from the straight result.

**What to say in one breath:** "In every allowed choice, the first or the last house is missing. So I solve the straight street without the last house and the straight street without the first house, each with two variables, and return the larger result. One house is a special case. O(n) time, O(1) space."
