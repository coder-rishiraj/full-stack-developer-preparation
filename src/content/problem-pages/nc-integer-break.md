---
problemId: nc-integer-break
title: Integer Break
source: neetcode
sourceUrl: https://leetcode.com/problems/integer-break/
difficulty: medium
patterns: [1d-dp, dynamic-programming, math, greedy]
relatedLessons: [a11-1d-dp, a11-memoization, a11-tabulation, a1-recursion, a10-local-vs-global, a14-deriving-optimization]
companies: []
timeToSolve: 25
---

## 1. Problem restatement

You are given an integer n. Write it as a sum of positive integers, using at least two of them. Multiply these numbers. Return the largest product you can get.

**Example 1** (a LeetCode example)

- Input: `n = 10`
- Output: `36`
- Why: 10 = 3 + 3 + 4, and 3 · 3 · 4 = 36. No other way to break 10 gives more.

**Example 2** (a LeetCode example)

- Input: `n = 2`
- Output: `1`
- Why: the only way to break 2 is 1 + 1, and 1 · 1 = 1. The number 2 itself is not allowed, because it is only one part.

**What the problem statement guarantees**

- 2 ≤ n ≤ 58.
- At least two parts, and each part is a positive integer.

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. The numbers are small, so you can check a lot by hand. One small word in the statement causes most of the wrong answers.

**How to practise**

1. Set a timer for 25 minutes and talk out loud.
2. Find the best product for n = 2, 3, 4, 5 and 6 by hand. Write down all ways to break 4.
3. Compare your result for n = 3 with the number 3. What do you notice?
4. Write a solution that is fast for n = 58.
5. Look at the best parts for n = 7, 8, 9 and 10. Which numbers appear, and which never do?

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Cut off one part first. What remains is a smaller number. What are you allowed to do with this remaining number? There are two options.

> [!HINT] Hint 2: the kind of tool you need
> The best product for a number depends on the best products for smaller numbers. Work out each of them once and store it. For the remaining number, compare "leave it whole" with "break it further".

> [!HINT] Hint 3: almost the whole plan
> Fill an array from 2 to n. For each total, try every first part from 1 to total − 1. The candidate is the part times the larger of two numbers: the rest itself, and the stored best for the rest. Then look at which parts the best solutions use. Parts of 5 or more can always be improved, and so can a 1. This leads to a formula without any array.

**Check yourself before revealing the walkthrough**

- [ ] n = 2 gives 1 and n = 3 gives 2
- [ ] n = 4 gives 4, not 3
- [ ] n = 10 gives 36
- [ ] n = 58 gives 1549681956
- [ ] I can say when a number may stay whole and when it may not

## 3. Interview script: understand the problem (≈3 min)

**Me:** I break n into positive integers and want the largest product. Must I really break it? For n = 3, the number 3 itself would be larger than any product.

**Interviewer:** At least two parts.

**Me:** Then 3 gives 2 · 1 = 2, which is less than 3. So for small numbers, breaking is a loss. I have to remember that.

**Interviewer:** Is it always a loss?

**Me:** Let me list all ways for 4 and 5. The order of the parts doesn't change the product, so I write each way once.

```text
4 = 3+1        3          5 = 4+1          4
  = 2+2        4  best      = 3+2          6  best
  = 2+1+1      2            = 3+1+1        3
  = 1+1+1+1    1            = 2+2+1        4
                            = 2+1+1+1      2
                            = 1+1+1+1+1    1
```

**Me:** For 4 the best product is 4, the same as the number. For 5 it's 6, which is more than 5. So from 5 on, breaking pays off.

**Interviewer:** Is the number of parts limited?

**Me:** I see no limit in the statement, so between 2 and n parts. And the parts may be equal, as in Example 1. How large is n?

**Interviewer:** At most 58.

**Me:** That's a strange limit. I guess it's chosen so that the result fits in an `int`. I'll check that at the end.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 2 ≤ n ≤ 58 | n is small, so even two nested loops cost almost nothing. But there are 2^57 ordered ways to break 58, which is far too many to try. |
| At least two parts | n itself is not a candidate. A part of n may stay whole, though. This difference is the trap of the problem. |
| The parts are positive integers | No zeros and no fractions. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Breaking is required even when it makes the result smaller | n = 2 gives 1, and n = 3 gives 2. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| Equal parts are allowed | Example 1 uses 3 twice. |
| Only the product is wanted, not the parts | A single number per total is enough. |

### Edge cases I will keep in mind

- The smallest input: `n = 2`, answer 1.
- `n = 3`, answer 2: the result is smaller than n.
- `n = 4`, answer 4: the first case where 2 + 2 wins.
- One n for each remainder after division by 3: `n = 6`, `n = 7`, `n = 8`.
- The largest input: `n = 58`, answer 1549681956.

## 4. Think out loud: from first idea to best solution

> "I cut off a first part. The rest may stay whole, or I break it further. That's a recursion. It asks the same questions again and again, so I store the answers, or fill a table. For n up to 58 that's already enough. Then I look at the parts of the best solutions. They're nearly always threes, and there's a short proof for that."

The technique of the middle two approaches is **dynamic programming**: each smaller question is solved once and stored. [[cses-dice-combinations|Dice Combinations]] introduces it slowly, with all its terms. The new point on this page is the difference between "whole" and "broken".

### Approach 1: Try every first part (too slow)

#### What I say out loud

> "Let split(total) be the best product if I must break the total. I choose the first part, from 1 to total − 1. The rest has two options: it stays whole and counts as one part, or I break it further, which is split(rest). I take the larger one and multiply it by the first part."

#### Intuition

Why are there two options for the rest? The rule "at least two parts" is about the number n. As soon as I have cut off a first part, the rest is the second part, and the rule is satisfied. So the rest is free: it may stay whole or be broken.

Here are all calls for n = 4. An arrow shows the first part.

```mermaid title="All calls for n = 4"
flowchart TD
    A["split(4) = 4"] -->|1| B["split(3) = 2"]
    A -->|2| C["split(2) = 1, again"]
    A -->|3| D["split(1) = 0"]
    B -->|1| E["split(2) = 1"]
    B -->|2| F["split(1) = 0"]
    C -->|1| G["split(1) = 0"]
    E -->|1| H["split(1) = 0"]
```

Notice the arrow with the 2. The rest is 2, and `split(2)` is only 1. But the rest may stay whole, so it counts as 2, and 2 · 2 = 4 is the best product. Without the option "whole", this solution would be lost.

#### Algorithm

1. `split(total)`: set `best = 0`.
2. For each first part from 1 to total − 1: `rest = total - part`. The candidate is `part` times the larger of `rest` and `split(rest)`.
3. Return the largest candidate.
4. For total 1 the loop does nothing, and the result is 0. This means: 1 can't be broken.

#### Why it is correct

- **Every candidate is allowed:** it has a first part and at least one more part.
- **Nothing is missing:** take any way to break the total. It has a first part p, and the other parts add up to the rest. If there is only one other part, its product is `rest`. If there are more, their product is at most `split(rest)`. So the candidate for p is at least as large.
- **Why `split(1) = 0` is harmless:** for the rest 1, the larger of 1 and 0 is 1. So the rest stays whole, which is right.
- **It ends:** the rest is always smaller than the total.

#### Dry run

n = 6. The table shows the loop of the first call.

| First part | Rest whole | `split(rest)` | Larger | Candidate | `best` | Calls made for it |
|---|---|---|---|---|---|---|
| 1 | 5 | 6 | 6 | 1 · 6 = 6 | 6 | 16 |
| 2 | 4 | 4 | 4 | 2 · 4 = 8 | 8 | 8 |
| 3 | 3 | 2 | 3 | 3 · 3 = 9 | 9 | 4 |
| 4 | 2 | 1 | 2 | 4 · 2 = 8 | 9 | 2 |
| 5 | 1 | 0 | 1 | 5 · 1 = 5 | 9 | 1 |

It returns 9. With the first call, that is 32 calls. In the first row it pays to break the rest, in the third row it does not.

#### Java code

```java title="Approach 1: try every first part (only for small n)"
class Solution {
    public int integerBreak(int n) {
        return split(n);
    }

    /** The best product if total must be broken into at least two parts; 0 if that is impossible. */
    private static int split(int total) {
        int best = 0;
        for (int part = 1; part < total; part++) {
            int rest = total - part;
            best = Math.max(best, part * Math.max(rest, split(rest)));  // rest: whole or broken
        }
        return best;
    }
}
```

#### Time complexity

**O(2^n).** A call for `total` makes one call for each smaller number from 1 to total − 1. This gives exactly 2^(n − 1) calls: 32 for n = 6, 512 for n = 10, and 16,777,216 for n = 25. I counted these.

For n = 58 it would be 2^57, about 1.4 · 10^17 calls. At a rough 10^8 simple steps per second, that is more than 40 years.

#### Space complexity

**O(n)** for the call stack. The deepest branch always cuts off a 1.

#### The bridge to the next approach

> "The calls repeat. In the picture for 4, `split(2)` appears twice. For n = 58 there are only 58 different totals. The result for a total doesn't depend on the parts that were cut off before. So I store it."

### Approach 2: Remember each total

#### What I say out loud

> "I add an array with one place for each total. If the place holds something other than 0, I return it. Every total from 2 on has a product of at least 1, so 0 can mean 'not known yet'."

#### Intuition

This is **[[a11-memoization|memoization]]**: the recursion stays, and each result is stored at its first calculation. The recursion goes down to the small totals first, and then every larger total finds its answers ready.

The usual worry about memoization is the depth of the calls. For [[cses-dice-combinations|Dice Combinations]] with n = 10^6 it was fatal. Here the depth is at most 58, so this version is a complete answer.

#### Algorithm

1. Make an array `memo` with n + 1 zeros.
2. `remember(total)`: if `memo[total]` is not 0, return it.
3. Otherwise run the loop of Approach 1, with `remember(rest)` in place of `split(rest)`. Store the result and return it.

#### Why it is correct

It does the same calculation as Approach 1. A stored value is read only after its loop has finished. The sign 0 is safe, because each total from 2 on can be broken into ones, with the product 1. For total 1 the result is 0 and looks unknown, but its loop is empty, so asking again costs nothing.

#### Dry run

n = 6. The first choice is always part 1, so the calls go down 6, 5, 4, 3, 2, 1 before anything is stored.

| Moment | Candidates | `memo[2..6]` |
|---|---|---|
| finish total 2 | 1 · 1 | `1 0 0 0 0` |
| finish total 3 | 1 · 2, 2 · 1 | `1 2 0 0 0` |
| finish total 4 | 1 · 3, 2 · 2, 3 · 1 | `1 2 4 0 0` |
| finish total 5 | 1 · 4, 2 · 3, 3 · 2, 4 · 1 | `1 2 4 6 0` |
| finish total 6 | 1 · 6, 2 · 4, 3 · 3, 4 · 2, 5 · 1 | `1 2 4 6 9` |

There are 16 calls instead of 32. It returns 9.

#### Java code

```java title="Approach 2: remember each total"
class Solution {
    public int integerBreak(int n) {
        return remember(n, new int[n + 1]);
    }

    /** The best product if total must be broken. memo[total] = 0 means "not known yet". */
    private static int remember(int total, int[] memo) {
        if (memo[total] != 0) return memo[total];
        int best = 0;
        for (int part = 1; part < total; part++) {
            int rest = total - part;
            best = Math.max(best, part * Math.max(rest, remember(rest, memo)));
        }
        memo[total] = best;
        return best;
    }
}
```

#### Time complexity

**O(n²).** The loop runs once for each total from 2 to n, with total − 1 rounds. Together that is n(n − 1) / 2 rounds, and each makes one call. With the first call, I counted 1,654 calls for n = 58.

#### Space complexity

**O(n)** for the array and O(n) for the call stack, with a depth of at most 58.

#### The bridge to the next approach

> "The array gets filled in the order 2, 3, 4, and so on. I know this order beforehand, so a loop can do it without calls. That's shorter, and I can print the whole table and look at it."

### Approach 3: A table over growing totals

#### What I say out loud

> "`best[total]` is the largest product if the total must be broken into at least two parts. For each total I try all first parts. The rest is either whole, or broken with `best[rest]`. The answer is `best[n]`."

#### Intuition

The table is the same as `memo`, filled by loops (**[[a11-tabulation|tabulation]]**). It helps to write a second row under it: the value a number has when it is used as a part. A part may stay whole, so its value is the larger of the number and `best`.

```text
number           1    2    3    4    5    6    7    8    9   10
must be broken   -    1    2    4    6    9   12   18   27   36
used as a part   1    2    3    4    6    9   12   18   27   36
better to break? no   no   no   =    yes  yes  yes  yes  yes  yes
```

Notice where the two rows differ: only at 1, 2 and 3. These are the numbers that lose by breaking. At 4 both are equal, and from 5 on breaking wins.

#### Algorithm

1. Make an array `best` with n + 1 zeros. `best[1]` stays 0: 1 can't be broken.
2. For `total` from 2 to n, and for `part` from 1 to `total - 1`: the candidate is `part * max(rest, best[rest])`. Keep the largest in `best[total]`.
3. Return `best[n]`.

#### Why it is correct

**Invariant:** when the outer loop starts with `total`, the entries for 2 to total − 1 are correct. The rest is always smaller than the total, so its entry is final. The candidates are the same as in Approach 1, and they cover every way to break the total.

The products fit in an `int`: each candidate is the product of a real way to break the total, so it is at most `best[total]`, and `best[58]` is below 2^31 − 1.

#### Dry run

n = 10. The last column shows a first part that gives the best product, and what happens to the rest.

| Total | `best[total]` | How |
|---|---|---|
| 2 | 1 | 1 · 1, rest whole |
| 3 | 2 | 1 · 2, rest whole |
| 4 | 4 | 2 · 2, rest whole |
| 5 | 6 | 2 · 3, rest whole |
| 6 | 9 | 3 · 3, rest whole |
| 7 | 12 | 2 · 6, rest 5 broken into 2 + 3 |
| 8 | 18 | 2 · 9, rest 6 broken into 3 + 3 |
| 9 | 27 | 3 · 9, rest 6 broken into 3 + 3 |
| 10 | 36 | 2 · 18, rest 8 broken into 2 + 3 + 3 |

It returns 36. The parts for 10 are 2, 2, 3 and 3. The product of the two twos is the 4 from the example.

#### Java code

```java title="Approach 3: a table over growing totals"
class Solution {
    public int integerBreak(int n) {
        int[] best = new int[n + 1];                        // best[t] = t broken into 2+ parts
        for (int total = 2; total <= n; total++) {
            for (int part = 1; part < total; part++) {
                int rest = total - part;
                int restValue = Math.max(rest, best[rest]); // the rest may stay whole
                best[total] = Math.max(best[total], part * restValue);
            }
        }
        return best[n];
    }
}
```

#### Time complexity

**O(n²)**: 1 + 2 + … + (n − 1) = n(n − 1) / 2 rounds of the inner loop. For n = 58 that is 1,653.

#### Space complexity

**O(n)** for the array.

#### The bridge to the next approach

> "For this limit I could stop. But the table shows something. From 5 on, breaking always wins, so a best solution contains no large parts. In my list the parts are only 2 and 3. If I can prove that, no search is left: I only need to know how many twos and how many threes."

### Approach 4: Threes, with a small remainder (recommended)

#### What I say out loud

> "Parts of 5 or more can be improved by cutting off a 3. A 4 is as good as 2 · 2. A 1 is a waste. And three twos are worse than two threes. So a best solution has only threes, and at most two twos. I cut off threes as long as more than 4 is left. Only n = 2 and n = 3 are special, because they must be broken although it's a loss."

#### Intuition

Compare a part p with 3 · (p − 3), which is what I get after I cut off a 3:

```text
p               4    5    6    7    8    9
3 * (p - 3)     3    6    9   12   15   18
better than p?  no   yes  yes  yes  yes  yes
```

Notice the border. At p = 4 cutting off a 3 leaves a 1, and the product gets smaller. So I must stop at 4. This is why the loop condition is `n > 4` and not `n >= 3`.

Why 3 and not 2? Take the total 6. Three twos give 8, two threes give 9. With the same total, threes produce more.

#### Algorithm

1. If n is 2 or 3, return n − 1.
2. `product = 1`. While n is greater than 4: multiply `product` by 3 and lower n by 3.
3. Now n is 2, 3 or 4. Return `product * n`.

#### Why it is correct

Let n be at least 4. Take a best way to break n. I improve it step by step without making the product smaller.

1. **No part of 5 or more.** Replace p by 3 and p − 3. The sum stays the same. The product changes from p to 3p − 9, which is larger than p as soon as 2p > 9. That holds for p ≥ 5. So a best solution has no such part.
2. **No 4 needed.** Replace each 4 by 2 + 2. The product stays the same.
3. **No 1.** Suppose there is a 1, and let q be another part.
   - If there are at least three parts, replace 1 and q by q + 1. The product grows, since q + 1 > 1 · q, and at least two parts remain.
   - If 1 and q are the only two parts, then q = n − 1 ≥ 3 and the product is q. The two parts 2 and q − 1 have the product 2q − 2. This is larger than q, because q > 2.
4. **At most two twos.** Replace 2 + 2 + 2 by 3 + 3: the sum stays 6, and the product grows from 8 to 9. At least two parts remain.

So some best solution consists of threes and at most two twos. The number of twos is then fixed by the remainder of n after division by 3:

| n divided by 3 leaves | Parts | Example |
|---|---|---|
| 0 | only threes | 6 = 3 + 3, product 9 |
| 1 | two twos, the rest threes | 7 = 3 + 2 + 2, product 12 |
| 2 | one two, the rest threes | 8 = 3 + 3 + 2, product 18 |

The loop does exactly this. It ends with 3, 4 or 2 in these three cases, and 4 stands for the two twos.

For n = 4 the loop doesn't run, and the result 4 is right because 4 = 2 + 2 has two parts. For n = 2 and n = 3, only 1 + 1 and 1 + 2 (or three ones) are possible. So the best products are 1 and 2, which is n − 1.

**The 20-second version to say to the interviewer:**

> "A part of 5 or more gets better if I cut off a 3, because 3 times (p − 3) is larger than p. A 4 equals two twos, a 1 should be joined to another part, and three twos lose against two threes. So I use threes and at most two twos. I subtract threes while more than 4 is left, and multiply by what remains. 2 and 3 are special, since they must be broken."

#### Dry run

n = 10.

| Moment | n | n > 4? | `product` |
|---|---|---|---|
| start | 10 | yes, cut off a 3 | 1 |
| after round 1 | 7 | yes, cut off a 3 | 3 |
| after round 2 | 4 | no | 9 |

It returns 9 · 4 = 36.

#### Java code

```java title="Approach 4: threes, with a small remainder (recommended)"
class Solution {
    public int integerBreak(int n) {
        if (n <= 3) return n - 1;                           // must be broken: 1 + 1 or 1 + 2
        int product = 1;
        while (n > 4) {                                     // cutting a 3 off a 4 would leave a 1
            product *= 3;
            n -= 3;
        }
        return product * n;                                 // 2, 3 or 4 is left
    }
}
```

#### Time complexity

**O(n)**: the loop runs about n / 3 times, 18 times for n = 58. The power of 3 could also be found by repeated squaring in O(log n), as in [[nc-pow-x-n|Pow(x, n)]]. For 18 multiplications that is not worth it.

#### Space complexity

**O(1)**: two numbers.

## 5. Comparison table

n = the number to break. No approach depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Try every first part | O(2^n) | O(2^n) | O(n) call stack |
| 2. Remember each total | O(n²) | O(n²) | O(n) array and call stack |
| 3. Table | O(n²) | O(n²) | O(n) |
| 4. Threes | O(n) | O(n) | O(1) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Try every first part | Shows the two options for the rest | Too slow from about n = 30 | To explain the idea, and for small tests |
| 2. Remember each total | A small change to Approach 1 | Array and call stack | If you have already written the recursion |
| 3. Table | Right without number theory; easy to adapt to other rules | More work than needed | If the proof doesn't come to you, or if the rules change |
| 4. Threes | Very short, constant memory | Needs a proof and two special cases | The answer, together with the proof |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** begin with the table (Approach 3), because it follows from the statement. Then offer Approach 4 with its proof. If you know the rule with the threes already, still explain why it holds. A formula from memory convinces nobody.

**Is it optimal?** O(1) space, and at most 18 rounds. With repeated squaring it is O(log n) multiplications. Nobody would notice the difference for n ≤ 58.

**When another one is better in practice:** the table, as soon as the rules change. Examples are "no part may be larger than 10" or "a part 3 is forbidden". The proof for the threes breaks then, and the table needs one changed line.

**Where to stop:** after the four steps of the proof. The time is better spent on n = 2, 3 and 4 than on a faster power.

## 7. Interview script: code it and test it

### What I say while coding

> "First the special cases. 2 and 3 must be broken, and the best is n − 1."

> "The loop condition is n greater than 4. If I took a 3 off a 4, I'd leave a 1, and 3 · 1 is less than 4."

> "After the loop, 2, 3 or 4 is left. I multiply by it."

> "The result fits in an `int`. The largest one is 3^18 · 4 = 1,549,681,956, and an `int` goes up to 2,147,483,647. For n = 59 it would be 3^19 · 2 = 2,324,522,934, which is too large. So that's where the limit 58 comes from, I suppose."

### Testing out loud

**A normal case, n = 10:** 10, 7, 4 with the products 1, 3, 9. It returns 9 · 4 = 36. Correct.

**The smallest input, n = 2:** the first line returns 1. Correct.

**n = 3:** the first line returns 2, from 1 + 2. Correct. The number 3 itself is not allowed.

**n = 4:** the loop doesn't run. It returns 1 · 4 = 4, for 2 + 2. Correct.

**n = 6, remainder 0:** 6 → 3 with product 3. It returns 3 · 3 = 9. Correct.

**n = 7, remainder 1:** 7 → 4 with product 3. It returns 3 · 4 = 12. Correct.

**n = 8, remainder 2:** 8 → 5 → 2 with product 9. It returns 9 · 2 = 18. Correct.

**The largest input, n = 58:** 18 rounds, and 4 is left. It returns `1549681956`. Correct: the table gives the same number.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | At least two parts, n = 2 and n = 3 |
| By hand | 4 min | All ways for 4 and 5 |
| Recursion | 6 min | First part, rest whole or broken |
| Table | 6 min | Meaning of `best[total]`, order |
| Threes and proof | 9 min | Parts 5 and more, 4, 1, three twos |
| Code | 4 min | Special cases and one loop |
| Test | 4 min | 2, 3, 4, and one n for each remainder |
| Challenges and follow-ups | 7 min | Why 3, exactly k parts, overflow |
| Reserve | 2 min | |

**Where the time should go:** into the sentence "the total must be broken, but the rest may stay whole". Most wrong solutions fail there.

**If you get stuck:**

1. List all ways for 4. If your rule gives 3 for it, you have forgotten that a rest may stay whole.
2. If you can't find a formula, print the parts for 5 to 12 and look at them.
3. If the proof gets lost, code the table. It passes every test.

## 9. Interviewer challenges

### About the rule "at least two parts"

#### Why do you take the larger of `rest` and `best[rest]`? Isn't `best[rest]` already the best for the rest?

**What they are testing:** whether you know exactly what your array means.

**How to reason:** what is `best[3]`, and what is a 3 worth inside a larger sum?

**What I say:** "`best[3]` is 2, because it's the answer to the original question, where 3 must be broken. But inside 6 = 3 + 3, the second 3 is one whole part, worth 3. The rule about two parts is already satisfied by the first cut. If I use only `best[rest]`, with `best[1] = 1`, I get 3 for n = 4 and 4 for n = 5. The right answers are 4 and 6."

**Nuance:** another way is to store the "used as a part" value in the table, with 1, 2, 3 for the first numbers, and to answer n = 2 and n = 3 separately. Both are right. Mixing the two meanings in one array is not.

### About the threes

#### Why threes? Is there a deeper reason?

**What they are testing:** whether you can explain a formula.

**How to reason:** compare what equal parts of size x produce for the same total.

**What I say:** "If n is cut into parts of size x, there are n / x of them, and the product is x to the power n / x. With real numbers, this is largest at x = e, about 2.718. The integers next to it are 2 and 3. A total of 6 decides between them: 2 · 2 · 2 = 8 and 3 · 3 = 9. So 3 is better."

**Nuance:** this is a motivation, not a proof for integers, because n is usually not divisible by 3. The proof is the exchange in four steps.

#### What does your loop do if you write `n >= 3` instead of `n > 4`?

**What they are testing:** the border between "cut" and "stop".

**How to reason:** follow n = 4 and n = 7 through the loop.

**What I say:** "Then 4 becomes 3 and 1, and the 1 is wasted. For n = 4 I'd get 3, for n = 7 I'd get 9 instead of 12, and for n = 10 I'd get 27 instead of 36. The error shows up whenever n leaves the remainder 1. For the other remainders the result is right."

**Nuance:** with `n >= 4` as the condition, 4 is cut as well, so the same inputs go wrong.

#### Could you replace the loop by `Math.pow`?

**What they are testing:** care with floating-point numbers.

**How to reason:** `Math.pow` returns a `double`. Which integers does a `double` hold exactly?

**What I say:** "A `double` holds all integers up to 2^53 exactly, and 3^18 is far below that. But the Java documentation allows `Math.pow` a small error, so I'd have to round. The loop has at most 18 integer multiplications and no such question. I prefer it."

**Nuance:** for a much larger n the result would need `BigInteger`, which has its own `pow` for whole exponents.

## 10. Follow-up questions the interviewer might ask

**"Break n into exactly k parts."**
Make the parts as equal as possible. If two parts differ by 2 or more, moving 1 from the larger to the smaller one makes the product larger. So with q = n / k and r = n mod k, take r parts of q + 1 and k − r parts of q. O(k) multiplications, O(1) space.

**"Which parts give the best product?"**
In Approach 4, write down each 3 and the 2, 3 or 4 at the end (for n ≤ 3, write 1 and n − 1). O(n) time. In the table, store for each total the best first part, and whether the rest was broken.

**"All parts must be different."**
The threes are not allowed any more. Now a part must not be used twice, so go through the possible parts one by one, and for each part go through the totals from large to small, as in a knapsack. O(n²) time, O(n) space. There is also a greedy rule: start with 2 + 3 + 4 + …, and spread what is left over the largest parts. It needs its own proof.

**"n is up to 10^18, and the answer is wanted modulo 10^9 + 7."**
The table is impossible, but the rule with the threes still holds. Compute the power of 3 by repeated squaring, with the modulus after each multiplication. O(log n) time, O(1) space. Don't compare reduced numbers with each other: after the modulus, a larger product can look smaller. So the table would not work with a modulus either.

**"Each cut costs something, or each length has a price."**
That is the rod-cutting problem. The value of a piece is given by a list, so no formula exists. Use the table: `best[total]` is the largest `price[part] + best[total - part]`. O(n²) time, O(n) space.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Not letting the rest stay whole.** With `part * best[rest]` and `best[1] = 1`, n = 4 gives `3` instead of `4`, and n = 10 gives `27` instead of `36` (verified).
- **Forgetting that n must be broken.** Then n = 2 gives 2, and n = 3 gives 3.
- **Halving.** Two equal parts look fair, but 5 · 5 = 25 is far below 36 for n = 10.
- **Only threes, for every n.** The remainder 1 needs two twos.

### Implementation mistakes

> [!MISTAKE] Leaving out the special cases in the version with threes
> Without the first line, n = 2 gives `2` and n = 3 gives `3` (verified). All other inputs are right, so a test with n = 10 does not show the mistake.

- **`while (n >= 3)`.** n = 7 gives `9` instead of `12` (verified).
- **Reading the result for n = 3 from the wrong row.** `best[3]` is 2. The value 3 belongs to a 3 that is used as a part.
- **`int` for larger limits.** For n = 59 the version with threes would return `-1970444362` (verified). The constraint n ≤ 58 prevents this.

## 12. Pattern recognition

**The pattern:** cut off a first part, and solve the rest with a stored answer. One entry per total, and each entry tries all smaller totals. See [[a11-1d-dp|1D Dynamic Programming]].

**Signals in the problem statement:**

- A number, a rope or a string is cut into pieces, and the value of all pieces is combined.
- "At least two parts", or another rule that applies only to the whole and not to the pieces.
- A small limit such as 58, which allows two or three nested loops.
- The best solutions for small inputs show a regular pattern, so there may be a formula.

**Related problems in this list:**

- [[nc-perfect-squares|Perfect Squares]]: also splits a number, into as few squares as possible.
- [[cses-dice-combinations|Dice Combinations]]: counts the ways to split a number.
- [[cses-removing-digits|Removing Digits]]: also a table that leads to a proved shortcut.
- [[nc-maximum-product-subarray|Maximum Product Subarray]]: another largest product, where the signs matter.

**Takeaway:** write down what your entry means: "must be broken" or "may stay whole". Then the formula follows, and so do the special cases.

## 13. 60-second revision card

**Key insight:** the total must be broken, but the rest after the first cut may stay whole. The best parts are threes and at most two twos.

**Invariant:** `product` times the best value of the n that is left, used as a part, is always the answer.

**Complexity:** O(n) time and O(1) space with threes. O(n²) time and O(n) space with the table.

**Code skeleton:**

```java fragment="public int integerBreak(int n)" title="Integer Break"
if (n <= 3) return n - 1;
int product = 1;
while (n > 4) {
    product *= 3;
    n -= 3;
}
return product * n;
```

**Main traps:**

- n = 2 gives 1 and n = 3 gives 2.
- In the table, use `max(rest, best[rest])`.
- Stop cutting at 4, not at 3.
- The largest result fits in an `int`, but only up to n = 58.

**What to say in one breath:** "I cut off a first part, and the rest is either whole or broken further, so a table over the totals gives the answer in O(n²). The best parts turn out to be threes: a part of 5 or more improves if I cut off a 3, a 4 is two twos, and three twos lose against two threes. So I take threes while more than 4 is left, and multiply by the remainder. 2 and 3 are special cases."
