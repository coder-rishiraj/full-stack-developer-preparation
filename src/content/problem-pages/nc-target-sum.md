---
problemId: nc-target-sum
title: Target Sum
source: neetcode
sourceUrl: https://leetcode.com/problems/target-sum/
difficulty: medium
patterns: [2d-dp, dynamic-programming, knapsack, subset-sum, counting, meet-in-the-middle]
relatedLessons: [a11-knapsack, a11-2d-dp, a11-memoization, a11-tabulation, a1-recursion, a1-time-complexity]
companies: []
timeToSolve: 30
---

## 1. Problem restatement

You are given an array `nums` and a number `target`. Write a plus or a minus in front of every number, and add everything up. Return how many different choices of signs give exactly `target`.

**Example 1** (a LeetCode example)

- Input: `nums = [1, 1, 1, 1, 1]`, `target = 3`
- Output: `5`
- Why: exactly one of the five ones must get a minus, and there are five places for it.

**Example 2** (an extra example)

- Input: `nums = [1, 2, 1, 1]`, `target = 1`
- Output: `4`
- Why: the four choices are +1 +2 −1 −1, +1 −2 +1 +1, −1 +2 +1 −1 and −1 +2 −1 +1.

**What the problem statement guarantees**

- 1 ≤ nums.length ≤ 20.
- 0 ≤ nums[i] ≤ 1000. A number can be 0.
- The sum of all numbers is between 0 and 1000.
- −1000 ≤ target ≤ 1000.

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. A first solution is short. The interesting part comes after it: how can you count the choices without going through all of them?

**How to practise**

1. Set a timer for 30 minutes and talk out loud.
2. Write down all sign choices for `[1, 2, 1]` and their results. How many choices are there, and how many different results?
3. Write a first solution, and say how its work grows with one more number.
4. Improve it. Test it with a 0 in the array, and with a target that is larger than the sum.
5. Look at the numbers with a plus in Example 2. What is their sum in each of the four choices?

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> After the first few numbers, does it matter which signs you gave them? Or is one number enough to describe where you are?

> [!HINT] Hint 2: the kind of tool you need
> Different sign choices often reach the same running sum. Keep one counter for each running sum, and go through the array number by number.

> [!HINT] Hint 3: almost the whole plan
> Let P be the sum of the numbers with a plus, and S the sum of all numbers. The result of the expression is P − (S − P). So P must be (S + target) / 2. Now count the selections of numbers with the sum P: keep an array `ways`, start with one way for the sum 0, and for each number go through the sums from large to small.

**Check yourself before revealing the walkthrough**

- [ ] `[1, 1, 1, 1, 1]` with target 3 gives 5
- [ ] `[0, 0, 1]` with target 1 gives 4, not 1
- [ ] `[1, 2]` with target 2 gives 0
- [ ] `[1]` with target −1000 gives 0 and does not crash
- [ ] I can say why the sums must be visited from large to small

## 3. Interview script: understand the problem (≈4 min)

**Me:** Every number gets a sign. Can I also leave a number out?

**Interviewer:** No. Every number is used, with a plus or a minus.

**Me:** And the order of the numbers stays as it is. So the only choice is n times plus or minus.

**Interviewer:** Yes.

**Me:** What if two numbers are equal? Take `[1, 1]` and target 0. Is +1 −1 a different answer from −1 +1?

**Interviewer:** Yes. The signs are at different places.

**Me:** Then I think about 0. +0 and −0 have the same value. Do they count as two choices?

**Interviewer:** What does your definition say?

**Me:** I count choices of signs, not values. So they're two. That means each zero doubles the answer. Let me do a small case by hand: `[1, 2, 1]`.

```text
signs     result            sorted by result
+ + +        4              4 : 1 way
+ + -        2              2 : 2 ways
+ - +        0              0 : 2 ways
+ - -       -2             -2 : 2 ways
- + +        2             -4 : 1 way
- + -        0
- - +       -2
- - -       -4
```

**Me:** There are eight choices, but only five different results. If a fourth number comes, the two choices with result 2 behave in the same way from then on. That looks like something I can use.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ nums.length ≤ 20 | There are at most 2^20 = 1,048,576 choices. A program can try them all. So the simple solution is allowed here, but each further number doubles it. |
| 0 ≤ nums[i] ≤ 1000 | No negative numbers. Zeros are possible, and they need care. |
| 0 ≤ sum of nums ≤ 1000 | Every running sum is between −1000 and 1000. That is a small range, and I can use it as an array index. |
| −1000 ≤ target ≤ 1000 | The target can be negative, and it can be out of reach. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Every number is used | There are exactly two cases per number. |
| Equal numbers at different places are different | I must not merge equal numbers, and I count places. |
| Only the number of choices is wanted | I can count groups of choices at once, without building them. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| +0 and −0 are two different choices | It follows from counting signs. LeetCode's judge counts like this too. |
| The answer fits in an `int` | There are at most 2^20 choices, which is about a million. |

### Edge cases I will keep in mind

- Zeros: `[0, 0, 1]` with target 1.
- Nothing but one zero: `[0]` with target 0.
- A target that fails by one: `[1, 2]` with target 2. The sum is odd and the target is even.
- A target that is too far away: `[1]` with target −1000.
- A negative target that can be reached: `[1, 1, 1, 1, 1]` with target −3.
- The largest answer: twenty zeros with target 0.

## 4. Think out loud: from first idea to best solution

> "I start with the recursion that tries both signs. Then I use the fact that many choices reach the same running sum, first with stored results, then with a row of counters. After that I change the question: instead of signs, I ask which numbers get the plus. This turns it into a subset sum, and the code becomes very short."

### Approach 1: Try both signs for every number

#### What I say out loud

> "countFrom(i, sum) is the number of ways to choose the signs from index i on, so that the final result is the target. I already have `sum` from the numbers before i. For number i I try plus and minus and add the two counts. When no number is left, it's one way if the sum is the target, and zero otherwise."

#### Intuition

The picture shows the calls for `[1, 2, 1, 1]` with target 1. A box shows (index, running sum) = number of ways. The last level, where all signs are set, is left out. The box (2, −3) also has two calls below it, which are not drawn. Both return 0.

```mermaid title="Calls (index, running sum) for nums = [1, 2, 1, 1], target = 1"
flowchart TD
    A["(0, 0) = 4"] -->|"+1"| B["(1, 1) = 2"]
    A -->|"-1"| C["(1, -1) = 2"]
    B -->|"+2"| D["(2, 3) = 1"]
    B -->|"-2"| E["(2, -1) = 1"]
    C -->|"+2"| F["(2, 1) = 2"]
    C -->|"-2"| G["(2, -3) = 0"]
    D -->|"+1"| H["(3, 4) = 0"]
    D -->|"-1"| I["(3, 2) = 1"]
    E -->|"+1"| J["(3, 0) = 1"]
    E -->|"-1"| K["(3, -2) = 0"]
    F -->|"+1"| L["(3, 2) = 1, again"]
    F -->|"-1"| M["(3, 0) = 1, again"]
```

Notice the two boxes marked "again". The signs + + − and − + + both lead to (3, 2). From there on, the same question is asked twice.

#### Algorithm

1. If i is n, return 1 if `sum` is the target, otherwise 0.
2. Return `countFrom(i + 1, sum + nums[i]) + countFrom(i + 1, sum - nums[i])`.
3. The answer is `countFrom(0, 0)`.

#### Why it is correct

- **Nothing is missing:** number i has a plus or a minus, and both are tried.
- **Nothing is counted twice:** the two calls differ in the sign of number i. So each list of signs has its own path from the top to one end.
- **Zeros are right without extra care:** for a 0 the two calls have the same arguments, and both are counted.

#### Dry run

`[1, 2, 1, 1]`, target 1. These are the finished calls for the last number, i = 3, in the order in which they finish.

| Signs so far | Call | With plus | With minus | Returns |
|---|---|---|---|---|
| + + + | `countFrom(3, 4)` | 5 | 3 | 0 |
| + + − | `countFrom(3, 2)` | 3 | **1** | 1 |
| + − + | `countFrom(3, 0)` | **1** | −1 | 1 |
| + − − | `countFrom(3, -2)` | −1 | −3 | 0 |
| − + + | `countFrom(3, 2)`, second time | 3 | **1** | 1 |
| − + − | `countFrom(3, 0)`, second time | **1** | −1 | 1 |
| − − + | `countFrom(3, -2)`, second time | −1 | −3 | 0 |
| − − − | `countFrom(3, -4)` | −3 | −5 | 0 |

The sum of the last column is 4. The program returns 4 after 31 calls.

#### Java code

```java title="Approach 1: try both signs for every number"
class Solution {
    public int findTargetSumWays(int[] nums, int target) {
        return countFrom(0, 0, nums, target);
    }

    /** Ways to choose the signs of nums[i..], when the numbers before i gave `sum`. */
    private static int countFrom(int i, int sum, int[] nums, int target) {
        if (i == nums.length) return sum == target ? 1 : 0;
        return countFrom(i + 1, sum + nums[i], nums, target)
             + countFrom(i + 1, sum - nums[i], nums, target);
    }
}
```

#### Time complexity

**O(2^n)**, with n = the number of elements. Level i of the picture has 2^i calls. Together there are 2^(n+1) − 1 calls, whatever the numbers are.

For n = 20 I counted 2,097,151 calls. At a rough 10^8 simple steps per second, this is a few hundredths of a second. So this approach passes the given limits. For n = 40 it would be about 2.2 · 10^12 calls, which is hours.

#### Space complexity

**O(n)** for the call stack. At most 21 calls are open at the same time.

#### The bridge to the next approach

> "This fits the limits, and I'd say so. But the work doubles with each number, and a part of it is repeated. A call depends on two values: the index and the running sum. The index has 20 values, and the sum has at most 2001. That's about 40,000 different questions, against two million calls. So I store the answers."

### Approach 2: Remember each pair of index and running sum

#### What I say out loud

> "I add a table with one row per index and one column per running sum. The running sum can be negative, down to −S, where S is the sum of all numbers. An array index can't be negative, so I add S to it. As the sign for 'not known yet' I take −1. Zero would be wrong, because zero ways is a real answer."

#### Intuition

This is **[[a11-memoization|memoization]]**: store the result of a call, and read it the next time. The page [[cses-dice-combinations|Dice Combinations]] introduces it step by step with one number as the state. Here the state is a pair.

Shifting the index looks like this for S = 5:

```text
running sum   -5  -4  -3  -2  -1   0   1   2   3   4   5
column         0   1   2   3   4   5   6   7   8   9  10     sum + 5
```

Notice that no running sum can leave this range. Its distance from 0 is at most the sum of the numbers used so far.

#### Algorithm

1. Compute S. Make a table with n rows and 2S + 1 columns, filled with −1.
2. As before, but look into `memo[i][sum + S]` first. If it is not −1, return it.
3. Otherwise compute the two calls, store their sum, and return it.

#### Why it is correct

The result of a call depends only on i and `sum`. The array and the target never change during the run. So a stored result is the same as a new one.

#### Dry run

`[1, 2, 1, 1]`, target 1, S = 5. The pairs are written as (index, running sum).

| Step | What happens |
|---|---|
| 1 | the first path goes down; stored: (3, 4) = 0, (3, 2) = 1, then (2, 3) = 0 + 1 = 1 |
| 2 | stored: (3, 0) = 1, (3, −2) = 0, then (2, −1) = 1 + 0 = 1 |
| 3 | stored: (1, 1) = 1 + 1 = 2 |
| 4 | **read:** (3, 2) = 1 and (3, 0) = 1; stored: (2, 1) = 1 + 1 = 2 |
| 5 | **read:** (3, −2) = 0; stored: (3, −4) = 0, then (2, −3) = 0 + 0 = 0 |
| 6 | stored: (1, −1) = 2 + 0 = 2, then (0, 0) = 2 + 2 = 4 |

It returns 4 after 25 calls instead of 31, with 3 values read from the table.

#### Java code

```java title="Approach 2: remember each pair of index and running sum"
import java.util.Arrays;

class Solution {
    private static final int UNKNOWN = -1;

    public int findTargetSumWays(int[] nums, int target) {
        int total = 0;
        for (int x : nums) total += x;
        int[][] memo = new int[nums.length][2 * total + 1];   // column = running sum + total
        for (int[] row : memo) Arrays.fill(row, UNKNOWN);
        return countFrom(0, 0, nums, target, total, memo);
    }

    private static int countFrom(int i, int sum, int[] nums, int target, int total, int[][] memo) {
        if (i == nums.length) return sum == target ? 1 : 0;
        int column = sum + total;                             // never negative
        if (memo[i][column] == UNKNOWN) {
            memo[i][column] = countFrom(i + 1, sum + nums[i], nums, target, total, memo)
                            + countFrom(i + 1, sum - nums[i], nums, target, total, memo);
        }
        return memo[i][column];
    }
}
```

#### Time complexity

**O(n · S)**, with S = the sum of all numbers. There are at most n · (2S + 1) pairs. Each one is computed once and makes two calls. For n = 20 and S = 1000 that is at most about 80,000 calls. The number of pairs is also never larger than in Approach 1.

I counted 10,529 calls for twenty different numbers with the sum 1000, and 421 calls for twenty times the number 50.

#### Space complexity

**O(n · S)** for the table. With 20 rows and 2001 columns of 4 bytes, that is about 160 KB. The call stack adds O(n).

#### The bridge to the next approach

> "A pair with index i + 1 is always finished before the pair with index i needs it. So the table can be filled by loops. I can also turn it round and go forwards: after the first i numbers, how many choices lead to each running sum? Then I need only one row at a time, and no recursion."

### Approach 3: One counter for each running sum

#### What I say out loud

> "ways[c] is the number of sign choices for the numbers seen so far that give the running sum c − S. At the start there's one way: no numbers, sum 0. For each number x, every old sum moves to two new places, x to the right and x to the left. I write the new counts into a fresh row."

#### Intuition

In section 3 I sorted eight choices by their result. This approach never writes the choices down. It keeps only the counts. For `[1, 2, 1, 1]`:

```text
running sum   -5  -4  -3  -2  -1   0   1   2   3   4   5
start          .   .   .   .   .   1   .   .   .   .   .
after 1        .   .   .   .   1   .   1   .   .   .   .
after 2        .   .   1   .   1   .   1   .   1   .   .
after 1        .   1   .   2   .   2   .   2   .   1   .
after 1        1   .   3   .   4   .   4   .   3   .   1
                                       ^
                                    target 1: 4 ways
```

Notice two things. Each row adds up to twice the row before: 1, 2, 4, 8, 16. And in every row, half of the places are empty. After all numbers, only odd sums are possible here. I will use this later.

#### Algorithm

1. Compute S. If the distance of the target from 0 is more than S, return 0.
2. Make a row with 2S + 1 zeros and write 1 at column S, which stands for the sum 0.
3. For each x: make a new row. For each column c with a count that is not 0, add this count to the columns c + x and c − x of the new row.
4. Return the count at column target + S.

#### Why it is correct

**Invariant:** after a round, each column holds the number of sign choices for the numbers seen so far with this running sum.

- It is true at the start: with no numbers, there is one empty choice, with sum 0.
- A choice for one more number is an old choice plus one sign. Its sum is the old sum plus x or minus x. The round adds each old count to both places. So every new choice is counted once.
- For x = 0 both places are the same column, and the count is added twice. That is right: +0 and −0 are two choices.
- c + x and c − x stay inside the row, because a running sum never gets further from 0 than S.

#### Dry run

`[1, 2, 1, 1]`, target 1, S = 5. The table lists the sums with a count that is not 0, written as sum:count.

| x | Row after it | How one entry was made |
|---|---|---|
| start | 0:1 | the empty choice |
| 1 | −1:1, 1:1 | |
| 2 | −3:1, −1:1, 1:1, 3:1 | 1 comes from −1 + 2 |
| 1 | −4:1, −2:2, 0:2, 2:2, 4:1 | 2 comes from 1 + 1 and from 3 − 1 |
| 1 | −5:1, −3:3, −1:4, 1:4, 3:3, 5:1 | 1 comes from 0 + 1 (2 ways) and from 2 − 1 (2 ways) |

It returns the count for the sum 1, which is 4.

#### Java code

```java title="Approach 3: one counter for each running sum"
class Solution {
    public int findTargetSumWays(int[] nums, int target) {
        int total = 0;
        for (int x : nums) total += x;
        if (Math.abs(target) > total) return 0;               // out of reach

        int[] ways = new int[2 * total + 1];                  // ways[c] = choices with running sum c - total
        ways[total] = 1;                                      // no numbers yet: sum 0
        for (int x : nums) {
            int[] next = new int[2 * total + 1];
            for (int c = 0; c <= 2 * total; c++) {
                if (ways[c] == 0) continue;                   // c is not a possible running sum
                next[c + x] += ways[c];
                next[c - x] += ways[c];
            }
            ways = next;
        }
        return ways[target + total];
    }
}
```

#### Time complexity

**O(n · S)**. Each of the n rounds looks at 2S + 1 columns. For the largest input that is 20 · 2001, or about 40,000 columns. This is far below 10^8.

#### Space complexity

**O(S)**: two rows of at most 2001 counters, about 8 KB each. Every round makes a new row, and the old one can be thrown away.

#### The bridge to the next approach

> "Every number moves the sums in two directions, so I need negative sums, a shifted index and a second row. And half of every row is empty. Can I get rid of the minus? Let me look at a finished choice: +1 +2 −1 −1. The numbers with a plus add up to 3, the numbers with a minus to 2, and together that's always 5. So if I know the plus group, I know everything."

### Approach 4: Choose the numbers that get a plus (recommended)

#### What I say out loud

> "Let P be the sum of the numbers with a plus, and M the sum of the numbers with a minus. P + M is the sum S of all numbers, and P − M must be the target. If I add these two equations, I get 2P = S + target. So P is fixed. The question becomes: how many selections of numbers have the sum P? That's a subset sum with counting."

#### Intuition

Here are the four answers of Example 2, with the plus group on the left.

```text
nums = [1, 2, 1, 1]     S = 5, target = 1, P = (5 + 1) / 2 = 3

signs         plus group      minus group
+ + - -       1 + 2   = 3     1 + 1   = 2
+ - + +       1 + 1 + 1 = 3   2       = 2
- + + -       2 + 1   = 3     1 + 1   = 2
- + - +       2 + 1   = 3     1 + 1   = 2
```

Notice that the plus group always has the sum 3 and the minus group always 2. A sign choice and a selection of the plus group are the same thing, written in two ways.

This also explains the empty places in the table of Approach 3. If S + target is odd, there is no whole number P, and the answer is 0.

Now each number is either in the plus group or not. That is the **0/1 knapsack** decision: take it once, or leave it. [[cses-book-shop|Book Shop]] teaches this pattern, and why one row is enough if the sums are visited downwards. The new part here is that I add counts instead of taking a maximum:

```text
ways[s]  =  ways[s]            selections with sum s without x
          + ways[s - x]        selections with sum s that contain x
```

#### Algorithm

1. Compute S. If the distance of the target from 0 is more than S, or if S + target is odd, return 0.
2. P = (S + target) / 2. Make an array `ways` with the places 0 to P, and set `ways[0] = 1`.
3. For each x: for s from P down to x, add `ways[s - x]` to `ways[s]`.
4. Return `ways[P]`.

#### Why it is correct

**The change of the question is safe.** Each sign choice has exactly one plus group, and each selection of places belongs to exactly one sign choice. The result is the target exactly when the plus group has the sum P.

**Invariant of the loop:** after the round for a number, `ways[s]` is the number of selections with the sum s among the numbers seen so far.

- At the start only the empty selection exists. It has the sum 0.
- A selection with the sum s contains x or it does not. Without x, it was counted in the old `ways[s]`. With x, the other numbers have the sum s − x and come from the numbers before x. So their number is the old `ways[s - x]`.
- The loop goes down, so `ways[s - x]` has not been changed in this round when it is read. It is still the old value.
- **For x = 0** the step is `ways[s] += ways[s]`. It doubles every entry, for s = 0 too, because the loop goes down to x = 0 and includes it. That is right.

**The 25-second version to say to the interviewer:**

> "The numbers with a plus have the sum P, the others have the sum S − P. The result is 2P − S, so P must be S plus target, divided by two. If that isn't a whole number, or if the target is out of range, there's no way. Otherwise I count the selections with sum P. One row of counters, one round for each number, and the sums from large to small, so that each number is used at most once."

#### Dry run

`[1, 2, 1, 1]`, target 1. S = 5 and P = 3.

| x | s runs over | `ways[0..3]` after | Selections with sum 3 so far |
|---|---|---|---|
| start | | `1 0 0 0` | none |
| 1 | 3, 2, 1 | `1 1 0 0` | none |
| 2 | 3, 2 | `1 1 1 1` | 1 + 2 |
| 1 | 3, 2, 1 | `1 2 2 2` | one more: 2 + the second 1 |
| 1 | 3, 2, 1 | `1 3 4 4` | two more: 2 + the third 1, and 1 + 1 + 1 |

It returns `ways[3]` = 4 after 11 additions.

#### Java code

```java title="Approach 4: choose the numbers that get a plus (recommended)"
class Solution {
    public int findTargetSumWays(int[] nums, int target) {
        int total = 0;
        for (int x : nums) total += x;
        if (Math.abs(target) > total) return 0;               // out of reach
        if ((total + target) % 2 != 0) return 0;              // no whole number for the plus group

        int plus = (total + target) / 2;                      // the sum of the numbers with a plus
        int[] ways = new int[plus + 1];                       // ways[s] = selections with sum s
        ways[0] = 1;                                          // the empty selection
        for (int x : nums) {
            for (int s = plus; s >= x; s--) {                 // downwards: each number at most once
                ways[s] += ways[s - x];
            }
        }
        return ways[plus];
    }
}
```

#### Time complexity

**O(n · P)**, and P ≤ S. For each number there are at most P + 1 steps. For n = 20 and S = 1000 that is at most about 20,000 additions. For my example with twenty different numbers, sum 1000 and target 0, I counted 9,020.

#### Space complexity

**O(P)**: one array with at most 1001 counters, about 4 KB.

#### The bridge to the next approach

> "For these limits I'm done. One thing would break this solution, though: large numbers. If the values went up to 10^9, I could not make an array with one place for each sum. Then n = 20 or 40 is the only small thing left, and I'd have to use that."

### Alternative: Split the array into two halves

#### What I say out loud

> "I cut the array in the middle. For each half I list all results with their counts, in a hash map. Each half has at most 2^10 choices. Then a result a from the left half needs target − a from the right half. For each a, I look up how often this is possible, and multiply the two counts."

#### Intuition

This is called **meet in the middle**. For `[1, 2]` and `[1, 1]` with target 1:

```text
left half [1, 2]        needs from the right    right half [1, 1]
   3 : 1 way      --->        -2                   -2 : 1 way
   1 : 1 way      --->         0                    0 : 2 ways
  -1 : 1 way      --->         2                    2 : 1 way
  -3 : 1 way      --->         4                    (not there)

1*1 + 1*2 + 1*1 + 1*0 = 4
```

Notice that no array is indexed by a sum. The sums are only keys in a map, so they may be as large as they like.

#### Algorithm

1. For each half, start with the map {0: 1}. For each number x, build a new map: each old sum goes to sum + x and to sum − x with its count.
2. For each entry (a, count) of the left map, look up target − a in the right map. Add the product of the two counts.
3. Return the total.

#### Why it is correct

Each sign choice for the whole array is a pair: one choice for the left half and one for the right half. Its result is the sum of the two results. For a fixed left result a, exactly the right choices with result target − a fit. Any left choice can be combined with any right choice, so the counts are multiplied.

#### Dry run

`[1, 2, 1, 1]`, target 1. The left half has the indices 0 and 1.

| Left result a | Count | target − a | Count on the right | `ways` gets |
|---|---|---|---|---|
| 3 | 1 | −2 | 1 | + 1 |
| 1 | 1 | 0 | 2 | + 2 |
| −1 | 1 | 2 | 1 | + 1 |
| −3 | 1 | 4 | 0 | + 0 |

It returns 4. The program may visit the left results in another order, because a `HashMap` promises none. The sum is the same.

#### Java code

```java title="Alternative: split the array into two halves"
import java.util.HashMap;
import java.util.Map;

class Solution {
    public int findTargetSumWays(int[] nums, int target) {
        int middle = nums.length / 2;
        Map<Integer, Integer> left = results(nums, 0, middle);
        Map<Integer, Integer> right = results(nums, middle, nums.length);
        int ways = 0;
        for (Map.Entry<Integer, Integer> e : left.entrySet()) {
            ways += e.getValue() * right.getOrDefault(target - e.getKey(), 0);
        }
        return ways;
    }

    /** Every result of nums[from..to-1] with some signs, and how many sign choices give it. */
    private static Map<Integer, Integer> results(int[] nums, int from, int to) {
        Map<Integer, Integer> count = new HashMap<>();
        count.put(0, 1);
        for (int i = from; i < to; i++) {
            Map<Integer, Integer> next = new HashMap<>();
            for (Map.Entry<Integer, Integer> e : count.entrySet()) {
                next.merge(e.getKey() + nums[i], e.getValue(), Integer::sum);
                next.merge(e.getKey() - nums[i], e.getValue(), Integer::sum);
            }
            count = next;
        }
        return count;
    }
}
```

#### Time complexity

**O(2^(n/2)) expected**, assuming the hash codes spread well. The larger half has at most n/2 numbers, rounded up. The maps grow by at most a factor of 2 per number, so the work 2 + 4 + 8 + … is at most twice the last term. For n = 20 that is about 4,000 map updates for both halves. For n = 40 it is a few million.

In the worst case, many keys land in the same bucket of the hash map. Today's Java turns such a bucket into a tree, so a lookup would cost about O(log) of the map size. That is how it is implemented, not a promise of `HashMap`.

#### Space complexity

**O(2^(n/2))** for the maps. For n = 20 each has at most 1024 entries.

For values up to 10^9, the sums must be `long`.

## 5. Comparison table

n = the number of elements (at most 20), S = the sum of all elements (at most 1000).

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Try both signs | O(2^n) | O(2^n) | O(n) call stack |
| 2. Remember index and sum | O(n · S) | O(n · S) | O(n · S) |
| 3. One counter per running sum | O(n · S) | O(n · S) | O(S), two rows |
| 4. Choose the plus group | O(n · S) | O(n · S) | O(S), one row |
| Alternative: two halves | O(2^(n/2)) | O(n · 2^(n/2)) with the tree buckets of today's `HashMap` | O(2^(n/2)) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Both signs | Four lines, right for zeros and negative targets without extra care | Doubles with each number | As the start, and as a reference for tests |
| 2. Index and sum | Small change to Approach 1 | Needs the shifted index | If you find the recursion easier than loops |
| 3. Running sums | No algebra needed; also works if numbers may be negative, with S as the sum of distances from 0 | Twice as many places, half of them empty | If you do not see the step to the plus group |
| 4. Plus group | Shortest loop, smallest table | You must find P and check its two conditions | The answer in an interview |
| Two halves | Does not depend on the size of the values | More code, hashing | Large values and n up to about 40 |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 4. Say Approach 1 first, and be honest that it passes for n = 20. Then explain the repeated states, and derive P on the board.

**Is it optimal?** It does at most about 20,000 additions, and nobody needs less here. In theory it is not the last word: the alternative does not depend on S. For numbers with a small sum, the table is better. For few numbers with huge values, the two halves are better.

**When another one is better in practice:** Approach 3, if you are not sure about the algebra. It has the same growth, and a wrong formula is worse than a second row.

**Where to stop:** after Approach 4 with its two checks. Mention the two halves in one sentence, for large values.

## 7. Interview script: code it and test it

### What I say while coding

> "First the total. Then two checks. If the target is further away than the total, no signs can reach it. This check must come first, because otherwise `plus` could be negative."

> "The second check is for parity. I compare with `!= 0`, not with `== 1`. That's a habit: in Java the remainder of a negative number is negative or zero."

> "`ways` has `plus + 1` places, since the sum `plus` itself needs one."

> "`ways[0] = 1` is the empty selection: all signs are minus."

> "The inner loop goes down, and it includes s = x. There, `ways[0]` is read, which is the selection with x alone."

### Testing out loud

**A normal case, `[1, 1, 1, 1, 1]`, target 3:** S = 5 and P = 4. The rows for the sums 0 to 4 are `1 1 0 0 0`, `1 2 1 0 0`, `1 3 3 1 0`, `1 4 6 4 1` and `1 5 10 10 5`. It returns 5. Correct.

**Zeros, `[0, 0, 1]`, target 1:** S = 1 and P = 1. The start is `1 0`. The first zero makes `2 0`, the second `4 0`. Then x = 1 makes `4 4`. It returns 4. Correct: the 1 needs a plus, and each zero has two signs.

**One zero, `[0]`, target 0:** P = 0, so the array has one place. It is doubled to 2. It returns 2, for +0 and −0. Correct.

**Off by one, `[1, 2]`, target 2:** S + target = 5 is odd. It returns 0. Correct, since the four results are 3, 1, −1 and −3.

**Too far away, `[1]`, target −1000:** 1000 is more than 1. It returns 0 before any array is made. Correct.

**A negative target, `[1, 1, 1, 1, 1]`, target −3:** P = (5 − 3) / 2 = 1. The value `ways[1]` grows 1, 2, 3, 4, 5. It returns 5. Correct: one of the five ones gets the plus.

**The largest answer, twenty zeros, target 0:** the single place is doubled 20 times. It returns 1048576. That fits in an `int` easily.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 4 min | All numbers used, zeros, negative target |
| Recursion and its cost | 6 min | Write or describe it, 2^20 is allowed |
| Repeated states | 4 min | (index, running sum), size of the table |
| The plus group | 6 min | 2P = S + target, the two checks |
| Code | 6 min | One row |
| Test | 6 min | Example 1, zeros, odd case, target out of reach |
| Challenges and follow-ups | 11 min | Direction, large values, listing the choices |
| Reserve | 2 min | |

**Where the time should go:** into the step from signs to a subset sum. If you derive it with one example on the board, the code follows in a few lines.

**If you get stuck:**

1. Write the recursion. It passes, and it is a correct answer to start from.
2. If you do not see the plus group, use the running sums of Approach 3. It is a full solution.
3. If the results are too small for arrays with zeros, check the lower end of the inner loop.

## 9. Interviewer challenges

### About the numbers

#### What changes if the array contains zeros?

**What they are testing:** whether you count choices or values, and whether your loop agrees.

**How to reason:** put x = 0 into the inner loop and read the line again.

**What I say:** "The line becomes `ways[s] += ways[s]`, for every s from P down to 0. So every count doubles. That's what I want, because +0 and −0 are two choices. If I skipped zeros as 'useless', `[0, 0, 1]` with target 1 would give 1 instead of 4."

**Nuance:** some people sort the zeros out first and multiply the answer by a power of two at the end. This is also right, but it adds code for a case that the loop handles.

#### Why must you check that the target is not too far away?

**What they are testing:** whether you know what your formula does outside its range.

**How to reason:** try both sides. What is P for a target far above S, and far below −S?

**What I say:** "Far above, P is larger than S. No selection has this sum, so the program would return 0 anyway, only with a larger array. Far below, P is negative. For `[1]` and target −1000, the array size would be −498, and Java throws a `NegativeArraySizeException`. So the check is needed for negative targets. I write it for both sides, because it's one line."

**Nuance:** the answer for −target is always the same as for target: flip all signs. So one could also use the distance of the target from 0 and count the minus group. Its sum is (S − |target|) / 2, which is at most S / 2. Then the array never has more than 501 places.

### About the loop

#### What happens if the inner loop goes upwards?

**What they are testing:** whether the direction is understood or memorized.

**How to reason:** when s is reached, was `ways[s - x]` already changed in this round?

**What I say:** "Upwards, yes. Then it contains selections that use x already, and x is added a second time. For `[1, 1, 1, 1, 1]` and target 3 the program returns 70 instead of 5. Downwards, the entry on the left is still the old one."

**Nuance:** upwards is the right direction when each number may be used any number of times. That is the counting in [[cses-coin-combinations-ii|Coin Combinations II]].

#### You said the recursion passes. Then why improve it?

**What they are testing:** judgement. Do you optimize for a reason?

**How to reason:** compare the work for the given limits, and for limits that are slightly larger.

**What I say:** "For n = 20 it makes about two million calls, and that's fine. I'd accept it in a script. But it doubles with each number. With 30 numbers it's a thousand times more. The table grows only linearly with n and S. It's also not longer than the recursion."

**Nuance:** the other direction is true as well. If the values were around 10^9, the table would be impossible, while the recursion would not even notice.

## 10. Follow-up questions the interviewer might ask

**"What if the values go up to 10^9, with n up to 40?"**
Then no array can be indexed by the sum. Split the array into two halves and match their results: the alternative above, with `long` sums. O(2^(n/2)) expected time and space, so about a million sums for each half.

**"What if the numbers can be negative?"**
A minus in front of −3 is the same as a plus in front of 3. So replacing each number by its distance from 0 does not change the number of ways: the two signs swap their roles. Then run Approach 4. O(n · S) time, with S as the sum of these distances.

**"Return all sign choices, not only their number."**
Use the recursion of Approach 1 and keep the current signs in a list. There can be 2^20 answers with 20 signs each, so the output itself is large. The table can help to cut branches that cannot reach the target. O(2^n · n) time in the worst case.

**"Only say whether at least one choice exists."**
Use `boolean` instead of counters: `possible[s] |= possible[s - x]`. With target 0 that is exactly [[nc-partition-equal-subset-sum|Partition Equal Subset Sum]]. O(n · S) time, O(S) space.

**"Find the choice with the smallest result that is not negative."**
Find all possible plus sums up to S, and take the one that is closest to S / 2 from above. That is [[nc-last-stone-weight-ii|Last Stone Weight II]]. O(n · S) time.

**"Numbers may also be left out."**
Then each number has three cases: plus, minus or nothing. In Approach 3, add a third line `next[c] += ways[c]`. The step to a plus group does not work any more, because P + M is not fixed. O(n · S) time.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Forgetting the parity check.** In Java, (3 + 2) / 2 is 2. So for `[1, 2]` and target 2 the program counts the selections with sum 2 and returns `1` instead of `0` (verified).
- **Storing results by the running sum alone.** The index belongs to the state too. For `[1, 1, 1, 1, 1]` and target 3, a map with only the sum as its key returns `3` instead of `5` (verified).
- **Treating zeros as if they did not matter.** They double the answer.
- **Saying that the recursion is impossible.** With n ≤ 20 it is not. An interviewer will notice that you did not look at the limits.

### Implementation mistakes

> [!MISTAKE] Going through the sums upwards
> With `for (int s = x; s <= plus; s++)`, a number can be used more than once. `[1, 1, 1, 1, 1]` with target 3 gives `70` instead of `5` (verified).

- **Stopping at `s > x`.** Then a number can never be the first one of a selection. Example 1 gives `0` (verified).
- **Changing the row of Approach 3 in place.** The moved counts are moved again in the same round. Without a second row, Example 1 gave `429` in my test.
- **Using 0 as the sign for "not known yet" in Approach 2.** The result is right, but results of 0 are computed again and again. For twenty times the number 2 and target 1 it makes 2,097,151 calls instead of 421 (verified).
- **Checking the parity before the range, with `== 1`.** For `[1]` and target −4 the remainder is −1, the check does not catch it, and without a range check the program stops with an exception (verified).

## 12. Pattern recognition

**The pattern:** 0/1 knapsack with counting. Each element is in a group or not, the group must have a fixed sum, and the sums are small enough for an array index. The lesson [[a11-knapsack|Knapsack]] shows the whole family.

**Signals in the problem statement:**

- Each element gets one of two roles: plus or minus, left or right, first or second group.
- The sum of all elements has a small limit.
- The question is "how many ways", "is it possible" or "how close can you get".

**Related problems in this list:**

- [[nc-partition-equal-subset-sum|Partition Equal Subset Sum]]: the same split with difference 0, and only a yes or no.
- [[nc-last-stone-weight-ii|Last Stone Weight II]]: the smallest possible difference between the two groups.
- [[cses-two-sets-ii|Two Sets II]]: count the splits of 1 to n into two equal halves, with a modulus.
- [[cses-book-shop|Book Shop]]: the page that explains the 0/1 knapsack and the downward loop.
- [[nc-coin-change-ii|Coin Change II]]: counting again, but each coin can be used many times.

**Takeaway:** if every element gets a plus or a minus, look only at the plus group. The total fixes the rest.

## 13. 60-second revision card

**Key insight:** P − M = target and P + M = S. So P = (S + target) / 2. Count the selections with the sum P.

**Invariant:** after each number, `ways[s]` is the number of selections with the sum s among the numbers seen so far.

**Complexity:** O(n · S) time, O(S) space.

**Code skeleton:**

```java fragment="public int findTargetSumWays(int[] nums, int target)" title="Target Sum"
int total = 0;
for (int x : nums) total += x;
if (Math.abs(target) > total || (total + target) % 2 != 0) return 0;
int plus = (total + target) / 2;
int[] ways = new int[plus + 1];
ways[0] = 1;
for (int x : nums) {
    for (int s = plus; s >= x; s--) ways[s] += ways[s - x];
}
return ways[plus];
```

**Main traps:**

- S + target must be even, and the target must be in reach.
- The sums go downwards, and s = x is included.
- Zeros double the answer.

**What to say in one breath:** "The numbers with a plus must have the sum S plus target, divided by two. If that's not a whole number or the target is out of reach, the answer is 0. Otherwise I count the subsets with this sum, with one row of counters and the sums from large to small. That's n times S, about 20,000 steps."
