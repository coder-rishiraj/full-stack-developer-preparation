---
problemId: nc-climbing-stairs
title: Climbing Stairs
source: neetcode
sourceUrl: https://leetcode.com/problems/climbing-stairs/
difficulty: easy
patterns: [1d-dp, dynamic-programming, memoization, counting, math]
relatedLessons: [a11-1d-dp, a11-memoization, a11-tabulation, a1-recursion, a1-time-complexity]
companies: []
timeToSolve: 15
---

## 1. Problem restatement

You go up a staircase with n steps. With each move you go up 1 step or 2 steps. You stop exactly at the top. Return how many different sequences of moves there are.

**Example 1** (a LeetCode example)

- Input: `n = 3`
- Output: `3`
- Why: the sequences are 1 + 1 + 1, 1 + 2 and 2 + 1. The last two use the same moves in a different order, and both count.

**Example 2** (an extra example)

- Input: `n = 5`
- Output: `8`
- Why: one sequence has no 2-step, four sequences have one, and three sequences have two.

**What the problem statement guarantees**

- 1 ≤ n ≤ 45.

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. It is a famous question, and many people know the answer by heart. Try to find the **reason** for the rule, since this is what an interviewer asks for.

**How to practise**

1. Set a timer for 15 minutes and talk out loud.
2. Write down all sequences for n = 1, 2, 3 and 4.
3. Look for a connection between the lists. Can you build the list for 4 from two of the other lists?
4. Say why your rule misses nothing and counts nothing twice.
5. Write the code, and decide whether an `int` is enough for n = 45.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> You are at the top. Your last move was a 1-step or a 2-step. Where were you before it?

> [!HINT] Hint 2: the kind of tool you need
> Split the sequences by their last move. Both groups are answers to the same question for a smaller staircase. Do not solve these smaller questions more than once.

> [!HINT] Hint 3: almost the whole plan
> The number for n is the number for n − 1 plus the number for n − 2. For 0 steps and for 1 step the number is 1. Go upwards from there, and keep the two latest numbers in two variables.

**Check yourself before revealing the walkthrough**

- [ ] n = 1 gives 1, n = 2 gives 2, n = 3 gives 3
- [ ] n = 5 gives 8
- [ ] n = 45 gives 1836311903, and I know how close that is to the largest `int`
- [ ] I can explain the rule without the word "Fibonacci"

## 3. Interview script: understand the problem (≈2 min)

**Me:** I climb n steps with moves of 1 or 2. Is 1 + 2 a different way from 2 + 1?

**Interviewer:** Yes. The order of the moves counts.

**Me:** And I must land exactly on the top. From one step below, I can't make a 2-step?

**Interviewer:** Correct.

**Me:** What's the range of n? And do I need a modulus? Such counts can get large.

**Interviewer:** n is from 1 to 45. No modulus.

**Me:** Then I should check later whether the answer for 45 fits in an `int`. First a small case. I write the sequences for n = 4, sorted by the last move.

```text
last move is a 1-step          last move is a 2-step
(before it: step 3)            (before it: step 2)

1 + 1 + 1 | + 1                1 + 1 | + 2
1 + 2     | + 1                2     | + 2
2 + 1     | + 1

3 ways, all ways to step 3     2 ways, all ways to step 2
```

**Me:** Left of the bars are complete lists that I know already: the three ways for 3 steps, and the two ways for 2 steps. So there are 3 + 2 = 5 ways for 4 steps.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ n ≤ 45 | A loop has at most 44 rounds. But there are up to 1.8 billion sequences, so I can't list them. |
| The return type is `int` | The answer for n = 45 is 1,836,311,903. The largest `int` is 2,147,483,647. It fits. For n = 46 it would not. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| The order of the moves counts | I look at the last move, and don't treat 1 + 2 and 2 + 1 as one way. |
| I must stop exactly at the top | From the step below the top, only a 1-step is possible. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| n = 0 is not asked | I use "0 steps: one way" only as a helper value. |
| Only the number is wanted, not the sequences | Listing them would take as long as there are sequences. |

### Edge cases I will keep in mind

- One step: n = 1.
- The first case with a choice: n = 2.
- The largest input: n = 45, close to the limit of `int`.

## 4. Think out loud: from first idea to best solution

> "The last move gives me a rule with two smaller staircases. As a recursion this is two lines, but slow. If I store the results, it's fast. Then I see that only two results are needed at any time. And there's a completely different way to count, by the number of 2-steps."

### Approach 1: Split by the last move (too slow for the largest n)

#### What I say out loud

> "waysUp(n) is the number of ways to climb n steps. If the last move was a 1-step, there are waysUp(n − 1) ways to get where I was before. If it was a 2-step, there are waysUp(n − 2). I add the two. For one step there's one way. For zero steps there's also one way: don't move."

#### Intuition

The rule comes from the picture in section 3. The picture below shows what a program does with it.

```mermaid title="All calls of waysUp(4)"
flowchart TD
    A["waysUp(4) = 5"] -->|last move 1| B["waysUp(3) = 3"]
    A -->|last move 2| C["waysUp(2) = 2, again"]
    B -->|1| D["waysUp(2) = 2"]
    B -->|2| E["waysUp(1) = 1"]
    D -->|1| F["waysUp(1) = 1"]
    D -->|2| G["waysUp(0) = 1"]
    C -->|1| H["waysUp(1) = 1"]
    C -->|2| I["waysUp(0) = 1"]
```

Notice that all results at the ends are 1, and there are five of them. The program reaches the answer 5 by adding ones. For an answer of 1.8 billion, it has to add 1.8 billion ones.

#### Algorithm

1. If n is 0 or 1, return 1.
2. Otherwise return `waysUp(n - 1) + waysUp(n - 2)`.

#### Why it is correct

- **Nothing is missing:** for n ≥ 2 every sequence has a last move, and it is a 1-step or a 2-step.
- **Nothing is counted twice:** no sequence ends with both. Two different sequences in the same group differ before the last move, so they are counted as different ones there too.
- **Why 0 steps have one way:** the sequence with the single move 2 climbs two steps. Before this move there is nothing, and this empty beginning must count once. Check: waysUp(2) = waysUp(1) + waysUp(0) = 1 + 1 = 2, and there are really two ways.

#### Dry run

n = 5. Each line is one finished call with a sum.

| Finished call | Sum | Result |
|---|---|---|
| `waysUp(2)` | 1 + 1 | 2 |
| `waysUp(3)` | 2 + 1 | 3 |
| `waysUp(2)`, second time | 1 + 1 | 2 |
| `waysUp(4)` | 3 + 2 | 5 |
| `waysUp(2)`, third time | 1 + 1 | 2 |
| `waysUp(3)`, second time | 2 + 1 | 3 |
| `waysUp(5)` | 5 + 3 | 8 |

Together with the 8 calls that return 1 there are 15 calls. It returns 8.

#### Java code

```java title="Approach 1: split by the last move (only for small n)"
class Solution {
    public int climbStairs(int n) {
        return waysUp(n);
    }

    /** In how many ways can I climb a staircase of n steps? */
    private static int waysUp(int n) {
        if (n <= 1) return 1;                               // no step left, or one step: one way
        return waysUp(n - 1) + waysUp(n - 2);               // the last move was 1 step, or 2 steps
    }
}
```

#### Time complexity

**O(1.62^n)**, exponential. A result of W is a sum of W ones. So there are W calls that return 1, and W − 1 calls that add: 2W − 1 calls in total. I counted 177 calls for n = 10, and 2,692,537 for n = 30. For n = 45 the formula gives 3,672,623,805 calls. That is roughly half a minute at 10^8 simple steps per second, for a sum that I can do on paper.

People often say O(2^n) here. As an upper bound this is right, but it is too large. The two branches are not equally big.

#### Space complexity

**O(n)** for the call stack, because always taking the 1-step gives a chain from n down to 1.

#### The bridge to the next approach

> "waysUp(2) was computed three times for n = 5. There are only n different questions. I'll write each answer down."

### Approach 2: Store each result

#### What I say out loud

> "I add an array `memo`. If the result for n is there, I use it. As the sign for 'not there yet' I can use 0, since every staircase has at least one way. That's convenient, because a new Java array is filled with zeros."

#### Intuition

Storing results of a recursion is called **[[a11-memoization|memoization]]**. If it is new to you, [[cses-dice-combinations|Dice Combinations]] introduces it step by step, with six kinds of moves instead of two. The tree of calls gets thin: the left branch goes down once, and every right branch ends at once, because its result was stored a moment before.

#### Algorithm

1. If n is 0 or 1, return 1.
2. If `memo[n]` is 0, compute `remember(n - 1) + remember(n - 2)` and store it there.
3. Return `memo[n]`.

#### Why it is correct

The result of a call depends only on n. So a stored result is as good as a new one. And 0 is a safe sign for "unknown": a staircase of any height can be climbed with 1-steps only, so a real result is never 0.

#### Dry run

n = 5.

| Moment | Calculation | `memo[2..5]` after |
|---|---|---|
| go down 5 → 4 → 3 → 2 | nothing is stored yet | `0 0 0 0` |
| finish 2 | 1 + 1 | `2 0 0 0` |
| finish 3 | 2 + 1 | `2 3 0 0` |
| finish 4 | 3 + 2, the 2 is read | `2 3 5 0` |
| finish 5 | 5 + 3, the 3 is read | `2 3 5 8` |

It returns 8, after 9 calls instead of 15.

#### Java code

```java title="Approach 2: store each result"
class Solution {
    public int climbStairs(int n) {
        return remember(n, new int[n + 1]);
    }

    private static int remember(int n, int[] memo) {
        if (n <= 1) return 1;
        if (memo[n] == 0) {                                 // every real answer is at least 1
            memo[n] = remember(n - 1, memo) + remember(n - 2, memo);
        }
        return memo[n];
    }
}
```

#### Time complexity

**O(n).** Each of the numbers 2 to n is computed once, with two calls. That makes 2n − 1 calls: 89 for n = 45, instead of 3.7 billion.

#### Space complexity

**O(n)** for the array and for the call stack. The depth is at most 45, which is harmless.

#### The bridge to the next approach

> "The array gets filled from 2 to n, in this order. I can do that with a loop. And in the loop, the next number needs only the two latest ones. So I don't even need the array."

### Approach 3: Go up with two numbers (recommended)

#### What I say out loud

> "I walk up the stairs and always know two numbers: the ways to the step I'm on, and the ways to the step before it. For the next step I add them. At the start I'm on step 1, with one way to step 1 and one way to step 0."

#### Intuition

Write the number of ways on each step. Each step gets the sum of the two steps below it.

```text
                                          step 5:  8  = 5 + 3
                                 step 4:  5  = 3 + 2
                        step 3:  3  = 2 + 1
               step 2:  2  = 1 + 1
      step 1:  1
ground:  1
```

Notice the sequence 1, 1, 2, 3, 5, 8. These are the **Fibonacci numbers**. The first Fibonacci number is usually called F(1) = 1, and also F(2) = 1. So the number of ways for n steps is F(n + 1). We did not need to know that. The rule came from the last move, and it happens to be the Fibonacci rule.

#### Algorithm

1. `before = 1` (ways to step 0) and `here = 1` (ways to step 1).
2. For each step from 2 to n: `next = before + here`. Then `before = here` and `here = next`.
3. Return `here`.

#### Why it is correct

**Invariant:** after the round for a step, `here` is the number of ways to this step, and `before` the number of ways to the step below. It is true at the start for step 1. In the next round, the two groups (last move 1 or 2) have `here` and `before` sequences, so their sum is the number for the next step.

For n = 1 the loop does not run, and `here` = 1 is right.

**The 20-second version to say to the interviewer:**

> "My last move onto step n was a 1-step from n − 1, or a 2-step from n − 2. These two groups don't overlap and there is no third one, so I add their counts. I go upwards from one way for step 0 and one way for step 1, and keep only the last two numbers. That's at most 44 additions."

#### Dry run

n = 5.

| step | `next` | `before` | `here` |
|---|---|---|---|
| start (on step 1) | | 1 | 1 |
| 2 | 1 + 1 = 2 | 1 | 2 |
| 3 | 1 + 2 = 3 | 2 | 3 |
| 4 | 2 + 3 = 5 | 3 | 5 |
| 5 | 3 + 5 = 8 | 5 | 8 |

It returns `here` = 8.

#### Java code

```java title="Approach 3: go up with two numbers (recommended)"
class Solution {
    public int climbStairs(int n) {
        int before = 1;                                     // ways to step 0
        int here = 1;                                       // ways to step 1
        for (int step = 2; step <= n; step++) {
            int next = before + here;                       // arrive with a 2-step or a 1-step
            before = here;
            here = next;
        }
        return here;
    }
}
```

#### Time complexity

**O(n)**: n − 1 rounds with one addition each. For n = 45 that is 44 additions.

#### Space complexity

**O(1)**: three numbers and the loop counter.

#### The bridge to the next approach

> "This is the answer I'd give. But there's a second way to look at the question, without any recursion. Instead of 'what was the last move', I ask 'how many 2-steps are there in total'. It's a different kind of counting, and it answers some follow-up questions better."

### Alternative: Count by the number of 2-steps

#### What I say out loud

> "Suppose exactly t of the moves are 2-steps. They cover 2t steps, and the remaining n − 2t steps are 1-steps. So there are n − t moves in total. The only thing left to decide is which of these n − t moves are the 2-steps. That's a binomial coefficient. I add them up for all possible t."

#### Intuition

The number of ways to choose k things out of m is written C(m, k) and called a **binomial coefficient**. For n = 5:

```text
t = 0   5 moves   1 1 1 1 1                         C(5, 0) = 1
t = 1   4 moves   2 1 1 1   1 2 1 1   1 1 2 1   1 1 1 2
                                                    C(4, 1) = 4
t = 2   3 moves   2 2 1     2 1 2     1 2 2         C(3, 2) = 3
                                                    -----------
                                                    total     8
```

Notice that the number of moves shrinks by one for each 2-step, because a 2-step replaces two 1-steps.

#### Algorithm

1. For t = 0, 1, 2, … while 2t ≤ n: add C(n − t, t).
2. C(m, k) is computed by a loop: start with 1, and for i from 1 to k multiply by m − k + i and divide by i.

#### Why it is correct

- Each sequence has one number t of 2-steps, so it belongs to one group.
- Inside a group, a sequence is fixed by the places of the 2-steps among the n − t moves. There are C(n − t, t) such choices.
- **The division has no remainder:** after round i the value is C(m − k + i, i), which is a whole number.

#### Dry run

n = 5.

| `twos` | `moves` | `choose(moves, twos)` | `ways` after |
|---|---|---|---|
| 0 | 5 | 1 | 1 |
| 1 | 4 | 4 / 1 = 4 | 5 |
| 2 | 3 | 1 · 2 / 1 = 2, then 2 · 3 / 2 = 3 | 8 |
| 3 | | | loop ends, 6 > 5 |

It returns 8.

#### Java code

```java title="Alternative: count by the number of 2-steps"
class Solution {
    public int climbStairs(int n) {
        long ways = 0;
        for (int twos = 0; 2 * twos <= n; twos++) {
            int moves = n - twos;                           // each 2-step saves one move
            ways += choose(moves, twos);                    // which of the moves are the 2-steps?
        }
        return (int) ways;
    }

    /** The number of ways to pick k of m places. */
    private static long choose(int m, int k) {
        long result = 1;
        for (int i = 1; i <= k; i++) result = result * (m - k + i) / i;
        return result;
    }
}
```

#### Time complexity

**O(n²)** as written: about n/2 groups, and up to n/2 multiplications for each. For n = 45 that is 253 multiplications in total. It could be made O(n) by computing each binomial coefficient from the one before, but there is no need for that here.

#### Space complexity

**O(1).**

The multiplication needs a `long`. For n = 45 the largest product before a division is 4,515,856,800, which is more than an `int` can hold.

## 5. Comparison table

n = the number of steps. No approach depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Split by the last move | O(1.62^n) | O(1.62^n) | O(n) call stack |
| 2. Store each result | O(n) | O(n) | O(n) |
| 3. Go up with two numbers | O(n) | O(n) | O(1) |
| Alternative: count by 2-steps | O(n²) | O(n²) | O(1) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Split by the last move | Shows the reason for the rule | 3.7 billion calls for n = 45 | To explain the idea |
| 2. Store each result | One more array, no thought about the order | Memory for all steps | If the rule is more complicated than here |
| 3. Two numbers | Five lines, 44 additions | Keeps no old values | The answer |
| Alternative: by 2-steps | Tells how many ways have exactly t 2-steps | More code; needs `long` inside | If the number of 2-steps matters |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. Explain the rule with the last move first. An interviewer who asks this question wants the explanation more than the five lines.

**Is it optimal?** For n ≤ 45 there is nothing to gain. For very large n, powers of a 2 × 2 matrix need only O(log n) multiplications. The idea is on the page [[nc-n-th-tribonacci-number|N-th Tribonacci Number]].

**When another one is better in practice:** if many different n are asked, store all 45 answers once.

**Where to stop:** when the loop is written and n = 1, 2 and 45 are checked.

## 7. Interview script: code it and test it

### What I say while coding

> "I start with two ones. `before` belongs to step 0, `here` to step 1."

> "The loop variable is the step whose number I compute now. So it goes from 2 to n, with n included."

> "I need `next`, because both old values are used in the sum, and one of them must move to `before`."

> "The return type is `int`. For n = 45 the result is about 1.84 billion, the limit is about 2.15 billion. And I never compute the number for step n + 1, which would be too large."

### Testing out loud

**A normal case, n = 5:** `here` goes 1, 2, 3, 5, 8. It returns 8. Correct.

**n = 1:** the loop starts at 2 and does not run. It returns 1. Correct.

**n = 2:** one round, 1 + 1 = 2. The ways are 1 + 1 and 2. Correct.

**n = 45:** 44 rounds. It returns 1836311903. This is positive and below the limit. Correct.

My tests run all 45 legal inputs. Up to n = 18 they compare with a program that goes through every sequence of moves.

## 8. Time plan for the interview

This question is often a first, short one. In 45 minutes there is time for a second problem.

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 2 min | The order counts, range of n |
| By hand | 3 min | n = 4, sorted by the last move |
| Recursion and its cost | 4 min | Rule, start values, repeated calls |
| Loop | 4 min | Two numbers |
| Test | 3 min | n = 1, 2, 5, 45 |
| Questions about it | 10 min | Why add, `int`, other step sizes |
| Second problem | 19 min | Often a harder one of the same family |

**Where the time should go:** into the reason for the addition. "It's Fibonacci" alone is not a reason.

**If you get stuck:**

1. Write the lists for n = 3 and n = 4 under each other, and cover the last move with your finger.
2. If you are not sure about the value for step 0, compute n = 2 by hand and see which value makes it right.
3. If the results are shifted by one, check n = 1 and n = 2 separately.

## 9. Interviewer challenges

### About the rule and the numbers

#### How do you know it's Fibonacci? Maybe it only looks like that for small n.

**What they are testing:** whether you have a proof or a guess.

**How to reason:** don't argue with the numbers 1, 2, 3, 5. Argue with the moves.

**What I say:** "I don't use the pattern. Every way to step n has a last move. If it's a 1-step, the part before is any way to step n − 1. If it's a 2-step, the part before is any way to step n − 2. No way is in both groups. So the count is the sum of the two counts, for every n ≥ 2. Together with the start values 1 and 1 this is the Fibonacci rule."

**Nuance:** guessing from small values can go wrong. In [[cses-dice-combinations|Dice Combinations]], the first six answers look like powers of two, and the seventh doesn't.

#### Does the result always fit in an `int`? What about the numbers on the way?

**What they are testing:** whether you check limits, including intermediate values.

**How to reason:** what is the largest value that is ever stored?

**What I say:** "The largest one is the answer for n = 45, 1,836,311,903. That fits. The numbers only grow, so everything before it fits too. For n = 46, it would be 2,971,215,073, and my program would return −1323752223. So the limit 45 was chosen for `int`."

**Nuance:** some versions of the loop compute one number more than they return. For n = 45 this extra number overflows. In Java this does no harm if it is never used, but it is easier to avoid it than to explain it. With `long`, the numbers fit up to n = 91.

#### Isn't there a formula, so that you don't need a loop?

**What they are testing:** whether you know the limits of `double`.

**How to reason:** the closed formula contains √5. What does a computer do with it?

**What I say:** "Yes: φ^(n+1) / √5, rounded to the nearest whole number, with φ = (1 + √5) / 2. In my test with `double` it gave the right result for all n up to 45. But a `double` has only about 16 digits, so for larger n the rounding fails at some point. The loop has 44 additions and is exact. I'd keep the loop."

**Nuance:** calling it O(1) is only fair if computing a power counts as one step.

## 10. Follow-up questions the interviewer might ask

**"What if you can take 1, 2 or 3 steps?"**
The last move has three possibilities, so add the last three numbers. O(n) time, O(1) space. The sequence is that of [[nc-n-th-tribonacci-number|N-th Tribonacci Number]], shifted by one.

**"What if the allowed step sizes are given in an array?"**
Then `ways[i]` is the sum of `ways[i - s]` over all sizes s ≤ i. O(n · k) time for k sizes, and O(n) space. With coins instead of steps this is [[cses-coin-combinations-i|Coin Combinations I]].

**"Some steps are broken and you must not stand on them."**
Set the number of a broken step to 0, and continue with the same rule. A 2-step can still jump over it. O(n) time, O(1) space.

**"Each step has a price. Find the cheapest way."**
Replace the sum by a minimum, and add prices: [[nc-min-cost-climbing-stairs|Min Cost Climbing Stairs]]. O(n) time, O(1) space.

**"No two 2-steps in a row are allowed."**
Then the last move alone doesn't tell enough. Keep two numbers for each step: ways that end with a 1-step, and ways that end with a 2-step. A 2-step may only follow a 1-step or the start. O(n) time, O(1) space.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Counting without order.** If only the number of 2-steps mattered, n = 3 would give `2`, and n = 5 would give `3` (verified). The answers are 3 and 8.
- **Adding 1 for the last move.** "One more move, so + 1" confuses the number of moves with the number of ways. A longer sequence is still one sequence.
- **Saying "Fibonacci" without a reason.** If the step sizes change, the memorized answer is worthless, but the argument with the last move still works.

### Implementation mistakes

> [!MISTAKE] Starting with 0 and 1
> That is the usual start of the Fibonacci numbers, but here it means "no way to step 0". For n = 5 the loop then returns `5` instead of `8` (verified). It returns 1 for n = 1, so the first test does not show the mistake.

- **Stopping at `step < n`.** n = 5 gives `5`, the number for step 4 (verified).
- **Changing the variables in the wrong order.** With `here = next; before = here;` the value doubles in each round, and n = 5 gives `16` (verified). For n = 2 the result is still right.
- **Using `int` in the formula with binomial coefficients.** The products get larger than the results.

## 12. Pattern recognition

**The pattern:** counting with one-dimensional dynamic programming. Split all solutions by their last move, and add the counts of the parts before it. See [[a11-1d-dp|1D Dynamic Programming]].

**Signals in the problem statement:**

- "In how many distinct ways can you …"
- A few fixed moves bring you closer to a goal.
- Different orders count as different ways.

**Related problems in this list:**

- [[cses-dice-combinations|Dice Combinations]]: the same question with moves of 1 to 6, n up to 10^6 and a modulus. There the main questions are the recursion depth and the remainders. Here it is the reason for the rule.
- [[nc-min-cost-climbing-stairs|Min Cost Climbing Stairs]]: the cheapest way instead of the number of ways.
- [[nc-decode-ways|Decode Ways]]: the last letter uses one or two digits, but not every pair is allowed.
- [[nc-house-robber|House Robber]]: also looks two places back, with a maximum.

**Takeaway:** for "how many ways", ask for the last move. If the groups don't overlap and nothing is missing, add.

## 13. 60-second revision card

**Key insight:** the last move came from step n − 1 or from step n − 2. So the number of ways is the sum of the two.

**Invariant:** `here` is the number of ways to the current step, `before` the number for the step below it.

**Complexity:** O(n) time, O(1) space.

**Code skeleton:**

```java fragment="public int climbStairs(int n)" title="Climbing Stairs"
int before = 1, here = 1;
for (int step = 2; step <= n; step++) {
    int next = before + here;
    before = here;
    here = next;
}
return here;
```

**Main traps:**

- Both start values are 1.
- The loop includes n.
- Order counts.
- n = 45 is the last one that fits in an `int`.

**What to say in one breath:** "The last move was a 1-step or a 2-step, so the ways to step n are the ways to n − 1 plus the ways to n − 2. I start with 1 and 1, go upwards, and keep two numbers. That's 44 additions for n = 45, and the result still fits in an `int`."
