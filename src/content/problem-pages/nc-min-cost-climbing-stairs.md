---
problemId: nc-min-cost-climbing-stairs
title: Min Cost Climbing Stairs
source: neetcode
sourceUrl: https://leetcode.com/problems/min-cost-climbing-stairs/
difficulty: easy
patterns: [1d-dp, dynamic-programming, memoization, array]
relatedLessons: [a11-1d-dp, a11-memoization, a11-tabulation, a1-recursion, a10-local-vs-global, a14-edge-cases]
companies: []
timeToSolve: 20
---

## 1. Problem restatement

A staircase has n stairs, numbered 0 to n − 1. Stair i has a price, `cost[i]`. When you stand on a stair, you pay its price, and then you may go up one or two stairs. You may begin on stair 0 or on stair 1. The top is the position **after** the last stair, so it has the number n. Return the smallest total price for getting to the top.

**Example 1** (a LeetCode example)

- Input: `cost = [10, 15, 20]`
- Output: `15`
- Why: begin on stair 1, pay 15, and go up two. That is position 3, the top.

**Example 2** (an extra example)

- Input: `cost = [10, 15, 20, 5]`
- Output: `20`
- Why: begin on stair 1 and pay 15. Go up two to stair 3 and pay 5. One more step leads to the top.

**What the problem statement guarantees**

- 2 ≤ `cost.length` ≤ 1000.
- 0 ≤ `cost[i]` ≤ 999.

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. The program is only a few lines long. Most wrong attempts fail at the two ends of the staircase, not in the middle.

**How to practise**

1. Set a timer for 20 minutes and talk out loud.
2. Draw the staircase for `[10, 15, 20, 5]`. Draw the top as a position of its own.
3. Decide when a price is paid: on arrival, or on leaving. Write one sentence about it.
4. Solve Example 2 by hand, one position after the other.
5. Write the code. Test it with two stairs before you test anything else.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> There are only two positions from which you can step onto the top. Which are they, and what do you have to pay when you leave them?

> [!HINT] Hint 2: the kind of tool you need
> Ask the same question for every position: "What is the least I have paid when I stand here?" The answer follows from the answers for the two positions below. Work it out from the bottom to the top and keep the results.

> [!HINT] Hint 3: almost the whole plan
> Let the number for a position be the least total paid so far, without the price of that position. It is 0 for the positions 0 and 1. For each position from 2 to n (including n), take the smaller of two sums: number of the position one below plus its price, or number of the position two below plus its price. The number of position n is the answer.

**Check yourself before revealing the walkthrough**

- [ ] `[10, 15, 20]` gives 15, not 10 and not 25
- [ ] `[10, 15, 20, 5]` gives 20
- [ ] `[1, 2]` gives 1
- [ ] I can say in one sentence what my stored number means, and whether it includes the price of the position
- [ ] I can say why "always go to the cheaper stair" is wrong

## 3. Interview script: understand the problem (≈3 min)

**Me:** I pay when I stand on a stair, and then I climb one or two. Where exactly is the top? Is it the last stair?

**Interviewer:** No. It's the position after the last stair.

**Me:** So with three stairs, 0, 1 and 2, the top is position 3. Then I don't have to touch the last stair. From stair 1, I can jump right over stair 2.

**Interviewer:** Right. That's the first example.

**Me:** And the start: I can stand on stair 0 or on stair 1. Does it cost something to get there?

**Interviewer:** Getting there is free. But if you begin on stair 1, you pay the price of stair 1 before you go on.

**Me:** Good. Let me draw this, because the two ends are where I could be off by one.

```text
position      0      1      2      3      4
             ____   ____   ____   ____
price         10     15     20      5    TOP     (no price)
              ^      ^
              start on one of these for free

best way:            15 ----two----> 5 --one--> TOP      15 + 5 = 20
```

**Me:** Four stairs, but five positions, from 0 to 4. Every way starts on 0 or 1, and pays when it leaves a position. The way in the picture costs 20. Beginning on stair 0 looks cheaper, but it leads to 10 + 20 or 10 + 15 + 5. Both are 30.

**Interviewer:** Can prices be negative?

**Me:** I'd have asked you that. The statement says 0 to 999. So some stairs may be free, but none gives me money.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 2 ≤ `cost.length` ≤ 1000 | Both starting stairs always exist, so there is no special case for one stair. Trying all ways is impossible for 1000 stairs. |
| 0 ≤ `cost[i]` ≤ 999 | The total is at most 999 · 1000, so `int` is enough. A price of 0 is possible, so 0 can't mean "not computed yet". |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| The top is position `cost.length` | My numbers go from 0 to n, that is n + 1 positions. |
| The start on stair 0 or 1 is free | Both have 0 paid so far. |
| The price is paid for the stair I stand on, before I move | A stair that I jump over costs nothing. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| I only return the price, not the way | Then two numbers of memory are enough. |
| The array must not be changed | A popular short solution adds the sums into `cost`. I avoid that. |

### Edge cases I will keep in mind

- Two stairs: `[1, 2]`. Each one leads directly to the top.
- A free stair at the start: `[5, 0]`.
- All stairs are free: `[0, 0, 0, 0]`.
- The last stair is jumped over: `[10, 15, 20]`.
- The last stair must be used: `[10, 15, 20, 5]`.
- The longest and most expensive staircase: 1000 stairs with price 999.

## 4. Think out loud: from first idea to best solution

> "Going to the cheaper of the next two stairs sounds good, but Example 2 already breaks it. So I have to compare both choices to the end. That's a recursion with two branches. It repeats itself, so I store results. Then I turn the question round, from 'what do I still pay' to 'what have I paid', and fill a table from the bottom. At the end two numbers are left."

### Approach 1: Try both steps from every stair (too slow)

#### What I say out loud

> "Let climb(i) be the least I still have to pay when I stand on stair i, and have not paid for it yet. I pay `cost[i]`, and then take the better of climb(i + 1) and climb(i + 2). At the top, or if a jump goes to a place after the last stair, nothing is left to pay. The answer is the smaller of climb(0) and climb(1)."

#### Intuition

From each stair there are two choices, so I try both and keep the cheaper one. This is the part of the calls for Example 2 that begins on stair 1.

```mermaid title="All calls of climb(1) for cost = [10, 15, 20, 5]"
flowchart TD
    A["climb(1) = 15 + 5 = 20"] --> B["climb(2) = 20 + 0 = 20"]
    A --> C["climb(3) = 5 + 0 = 5, again"]
    B --> D["climb(3) = 5 + 0 = 5"]
    B --> E["climb(4) = 0, top"]
    D --> F["climb(4) = 0"]
    D --> G["climb(5) = 0"]
    C --> H["climb(4) = 0"]
    C --> I["climb(5) = 0"]
```

Notice that `climb(3)` is worked out twice. And the program also calls `climb(0)`, which asks for `climb(1)` once more, with everything in this picture.

There is no position 5. The call `climb(5)` comes from "two steps from the last stair". In the real staircase that is the same as one step: I am at the top. So it returns 0 too.

#### Algorithm

1. If i ≥ n, return 0.
2. Otherwise return `cost[i]` + the smaller of `climb(i + 1)` and `climb(i + 2)`.
3. The answer is the smaller of `climb(0)` and `climb(1)`.

#### Why it is correct

- **Every way is considered:** from stair i there are exactly two next moves. The minimum looks at both.
- **The rest can be solved alone:** what I pay from stair i + 1 on does not depend on how I came there. So the best way from i continues with a best way from the next stair. If the rest were not the best one, I could replace it and get a cheaper way.
- **The start:** both allowed stairs are tried.

#### Dry run

Example 2, `cost = [10, 15, 20, 5]`. The results from the end to the start.

| Call | Pays | One step | Two steps | Returns |
|---|---|---|---|---|
| `climb(3)` | 5 | `climb(4)` = 0 | `climb(5)` = 0 | 5 |
| `climb(2)` | 20 | `climb(3)` = 5 | `climb(4)` = 0 | 20 + 0 = 20 |
| `climb(1)` | 15 | `climb(2)` = 20 | `climb(3)` = 5 | 15 + 5 = 20 |
| `climb(0)` | 10 | `climb(1)` = 20 | `climb(2)` = 20 | 10 + 20 = 30 |

The answer is min(30, 20) = 20. The table shows only different calls. In reality there are 24 calls: 15 for `climb(0)` and 9 for `climb(1)`.

#### Java code

```java title="Approach 1: try both steps from every stair (only for small staircases)"
class Solution {
    public int minCostClimbingStairs(int[] cost) {
        return Math.min(climb(cost, 0), climb(cost, 1));    // the free choice of the first stair
    }

    /** The least I still pay when I stand on stair i and have not paid for it yet. */
    private static int climb(int[] cost, int i) {
        if (i >= cost.length) return 0;                     // the top, or a jump that lands on it
        return cost[i] + Math.min(climb(cost, i + 1), climb(cost, i + 2));
    }
}
```

#### Time complexity

**O(1.62^n)**, exponential. A call for i starts one for i + 1 and one for i + 2, so the number of calls grows like the Fibonacci numbers. I counted 464 calls for 10 stairs, 57,312 for 20, and 7,049,154 for 30. Ten more stairs mean about 123 times as many calls. For 1000 stairs it will never finish.

#### Space complexity

**O(n)** for the call stack: always taking one step gives a chain of n + 1 open calls.

#### The bridge to the next approach

> "There are only n stairs, so only n different questions climb(0) to climb(n − 1). The answer for a stair is always the same. So I store it."

### Approach 2: Store the result for each stair

#### What I say out loud

> "The same method with an array `memo`. The first time I compute a stair, I store its result. I have to take care with the start value: a stair can be free, so 0 is a real result. I use −1 for 'unknown'."

#### Intuition

This is **[[a11-memoization|memoization]]**: a stored answer replaces a repeated branch of the tree. The page [[cses-dice-combinations|Dice Combinations]] explains the idea from the beginning. Here we do not add branches, we take the smaller one. The reason why storing is allowed stays the same: the result depends only on the number i.

#### Algorithm

1. Fill `memo` with −1.
2. `remember(i)`: return 0 for i ≥ n. If `memo[i]` is −1, compute it as in Approach 1 and store it. Return `memo[i]`.
3. The answer is the smaller of `remember(0)` and `remember(1)`.

#### Why it is correct

The values are the ones from Approach 1, because `climb(i)` always has the same result for the same i. Reading a stored result can't change anything. A result is stored only after both calls below it have returned.

#### Dry run

Example 2 again. `?` stands for −1.

| Moment | Calculation | `memo` after |
|---|---|---|
| go down 0 → 1 → 2 → 3 | the one-step call always comes first | `? ? ? ?` |
| finish stair 3 | 5 + min(0, 0) | `? ? ? 5` |
| finish stair 2 | 20 + min(5, 0) | `? ? 20 5` |
| finish stair 1 | 15 + min(20, 5), the 5 is read | `? 20 20 5` |
| finish stair 0 | 10 + min(20, 20), the second 20 is read | `30 20 20 5` |
| `remember(1)` for the second start | read | `30 20 20 5` |

The answer is min(30, 20) = 20, after 10 calls instead of 24.

#### Java code

```java title="Approach 2: store the result for each stair"
import java.util.Arrays;

class Solution {
    private static final int UNKNOWN = -1;                  // 0 is a real answer: stairs can be free

    public int minCostClimbingStairs(int[] cost) {
        int[] memo = new int[cost.length];
        Arrays.fill(memo, UNKNOWN);
        return Math.min(remember(cost, 0, memo), remember(cost, 1, memo));
    }

    /** The least I still pay when I stand on stair i and have not paid for it yet. */
    private static int remember(int[] cost, int i, int[] memo) {
        if (i >= cost.length) return 0;
        if (memo[i] == UNKNOWN) {
            memo[i] = cost[i] + Math.min(remember(cost, i + 1, memo), remember(cost, i + 2, memo));
        }
        return memo[i];
    }
}
```

#### Time complexity

**O(n).** Each stair is computed once and starts two calls. With the two calls at the beginning, that is 2n + 2 calls: 62 for 30 stairs, instead of 7 million. For 1000 stairs it is 2,002.

#### Space complexity

**O(n)** for the array, and O(n) for the call stack. The depth is at most 1,001 calls here. My tests run 1000 stairs without a problem on a normal JVM. The size of the call stack is a setting of the JVM, though, and not a promise of the language.

#### The bridge to the next approach

> "The array gets filled from the last stair to the first. I could write a loop in this order. But I'd rather think in the direction in which I climb. So I turn the question round: not 'what do I still have to pay from here', but 'what have I paid when I arrive here'. Then I fill from the bottom, and the last entry is the answer."

### Approach 3: A table with the price for reaching each position

#### What I say out loud

> "`reach[i]` is the least I have paid by the time I stand on position i. The price of i itself is **not** included, because I pay it when I leave. The positions go from 0 to n, and n is the top. I can stand on 0 and 1 for free. I get to position i from i − 1 or i − 2, and there I pay `cost[i - 1]` or `cost[i - 2]`."

#### Intuition

The most frequent mistake in this problem comes from an unclear meaning. There are two good meanings, and they have different ends:

| Meaning of entry i | Start | Rule | Answer |
|---|---|---|---|
| Paid when I **arrive** on i (this page) | 0 and 0 | min(`reach[i-1] + cost[i-1]`, `reach[i-2] + cost[i-2]`) | `reach[n]` |
| Paid when I **leave** i | `cost[0]`, `cost[1]` | `cost[i]` + min(entry i − 1, entry i − 2) | the smaller of the last two entries |

Both are right. Mixing them is wrong. I like the first one, because the top is a position like any other, and the answer is a single entry.

```text
position      0      1      2      3      4 = top
cost         10     15     20      5      -
reach         0      0     10     15     20

reach[2]:   from 1:   0 + 15 = 15      from 0:   0 + 10 = 10  (smaller)
reach[3]:   from 2:  10 + 20 = 30      from 1:   0 + 15 = 15  (smaller)
reach[4]:   from 3:  15 +  5 = 20      from 2:  10 + 20 = 30  (from 3 wins)
```

Notice that `cost` has four entries and `reach` has five. The extra one is the top.

#### Algorithm

1. Make an array `reach` with n + 1 places. `reach[0]` and `reach[1]` are 0.
2. For i from 2 to n, **including n**: `reach[i]` is the smaller of `reach[i - 1] + cost[i - 1]` and `reach[i - 2] + cost[i - 2]`.
3. Return `reach[n]`.

#### Why it is correct

**Invariant:** when the loop comes to i, all entries below i hold the least price for arriving there.

- Positions 0 and 1 are allowed starting places, so 0 has been paid there. Less is not possible, since no price is negative.
- The last move to position i ≥ 2 starts on i − 1 or on i − 2. Before it, I arrived there for at least `reach` of that position, and then I paid its price. The smaller of the two sums is the least possible.
- The entries needed are below i, so they are final.

#### Dry run

Example 2.

| i | From one below | From two below | `reach[i]` |
|---|---|---|---|
| 0, 1 | | | 0, 0 (free start) |
| 2 | 0 + 15 = 15 | 0 + 10 = 10 | 10 |
| 3 | 10 + 20 = 30 | 0 + 15 = 15 | 15 |
| 4 (top) | 15 + 5 = 20 | 10 + 20 = 30 | 20 |

It returns 20.

#### Java code

```java title="Approach 3: a table with the price for reaching each position"
class Solution {
    public int minCostClimbingStairs(int[] cost) {
        int n = cost.length;
        int[] reach = new int[n + 1];                       // positions 0..n, and n is the top
        // reach[0] = reach[1] = 0: I may start on either of them without paying
        for (int i = 2; i <= n; i++) {
            int fromOneBelow = reach[i - 1] + cost[i - 1];
            int fromTwoBelow = reach[i - 2] + cost[i - 2];
            reach[i] = Math.min(fromOneBelow, fromTwoBelow);
        }
        return reach[n];
    }
}
```

#### Time complexity

**O(n).** The loop runs n − 1 times, with two additions and one comparison each. For n = 1000 that is almost nothing.

#### Space complexity

**O(n)**: an array with n + 1 numbers. There is no recursion.

#### The bridge to the next approach

> "In each round I read the two entries before i. Nothing else. So I can keep these two in variables and drop the array."

### Approach 4: Only the two positions below (recommended)

#### What I say out loud

> "Same rule, two variables: `twoBelow` and `oneBelow`. After each round they move up by one position. I first compute the new number, then I shift: `twoBelow` gets the old `oneBelow`, and `oneBelow` gets the new number."

#### Intuition

Think of a window over the table that is two entries wide and slides up the stairs. The new entry comes in on the right, the oldest one falls out on the left.

```text
reach:   0    0   10   15   20
        [two one]                 i = 2: here = 10
             [two one]            i = 3: here = 15
                  [two one]       i = 4: here = 20
                       [two one]  after the loop: oneBelow = 20
```

Notice where the window is at the end: `oneBelow` is the entry of the top itself. So I return `oneBelow`, without another minimum.

#### Algorithm

1. `twoBelow = 0`, `oneBelow = 0`.
2. For i from 2 to n: `here` is the smaller of `oneBelow + cost[i - 1]` and `twoBelow + cost[i - 2]`. Then `twoBelow = oneBelow`, and `oneBelow = here`.
3. Return `oneBelow`.

#### Why it is correct

**Invariant:** at the start of the round for i, `twoBelow` is `reach[i - 2]` and `oneBelow` is `reach[i - 1]` from Approach 3. For i = 2 both are 0, which is right. In the round, `here` becomes `reach[i]`, and the shift makes the invariant true for i + 1. After the round for n, `oneBelow` is `reach[n]`.

**The 20-second version to say to the interviewer:**

> "The top is one past the last stair, so I number the positions 0 to n. For each position I keep the least I've paid when I arrive there. Positions 0 and 1 are free. For every other position the last move came from one or two below, and I paid the price there. I take the smaller sum. Only the last two numbers are needed, so it's O(n) time and O(1) space."

#### Dry run

Example 2.

| i | `twoBelow` | `oneBelow` | One below + price | Two below + price | `here` |
|---|---|---|---|---|---|
| 2 | 0 | 0 | 0 + 15 | 0 + 10 | 10 |
| 3 | 0 | 10 | 10 + 20 | 0 + 15 | 15 |
| 4 | 10 | 15 | 15 + 5 | 10 + 20 | 20 |
| end | 15 | 20 | | | |

It returns `oneBelow` = 20.

#### Java code

```java title="Approach 4: only the two positions below (recommended)"
class Solution {
    public int minCostClimbingStairs(int[] cost) {
        int twoBelow = 0;                                   // cheapest way to stand on position i - 2
        int oneBelow = 0;                                   // cheapest way to stand on position i - 1
        for (int i = 2; i <= cost.length; i++) {            // i = cost.length is the top
            int here = Math.min(oneBelow + cost[i - 1], twoBelow + cost[i - 2]);
            twoBelow = oneBelow;
            oneBelow = here;
        }
        return oneBelow;
    }
}
```

#### Time complexity

**O(n)**, one pass over the array. Up to a constant factor this is the best possible: in the worst case a correct algorithm must look at essentially every price, because one changed price can change the answer.

#### Space complexity

**O(1)**: three numbers and the loop counter. The array is only read.

## 5. Comparison table

n = the number of stairs. No approach depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Try both steps from every stair | O(1.62^n) | O(1.62^n) | O(n) call stack |
| 2. Store the result for each stair | O(n) | O(n) | O(n) array and call stack |
| 3. A table for reaching each position | O(n) | O(n) | O(n) |
| 4. Only the two positions below | O(n) | O(n) | O(1) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Try both steps | Says exactly what the problem says | Too slow from about 45 stairs | As the first idea, and for tests |
| 2. Store the result | A small change to Approach 1 | Recursion depth n | If you found the recursion first |
| 3. Table | Easy to check by hand; the way can be read from it | An array that is not needed for the price alone | If the way itself is asked |
| 4. Two positions | Shortest, constant memory | The way is lost | The answer |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 4. If you are not sure about the ends, write Approach 3 first and test it. Going from 3 to 4 takes a minute.

**Is it optimal?** Yes, up to constant factors: O(n) time and O(1) extra space.

**When another one is better in practice:** if the cheapest way must be printed, keep the table of Approach 3 and walk back from the top.

**Where to stop:** at two variables. What is worth your time after that is a test with two stairs.

## 7. Interview script: code it and test it

### What I say while coding

> "First the meaning: these variables are what I've paid when I **arrive**. The price of the position is not included."

> "Both start at 0, since I may stand on stair 0 or 1 for free."

> "The loop goes up to and including `cost.length`, because that's the top. I never read `cost[i]`, only `cost[i - 1]` and `cost[i - 2]`, so the index stays inside the array."

> "I compute `here` before I shift. And I shift `twoBelow` first. If I wrote `oneBelow = here` first, `twoBelow` would get the new value, and the old one would be lost."

### Testing out loud

**A normal case, `[10, 15, 20, 5]`:** `here` is 10, 15, 20. It returns 20. Correct.

**Two stairs, `[1, 2]`:** one round, i = 2: min(0 + 2, 0 + 1) = 1. It returns 1. I start on stair 0 and jump over stair 1. Correct.

**A free stair at the start, `[5, 0]`:** i = 2: min(0 + 0, 0 + 5) = 0. I begin on stair 1, pay 0, and I'm at the top. Correct.

**All free, `[0, 0, 0, 0]`:** all sums are 0. It returns 0. Correct.

**The last stair is jumped over, `[10, 15, 20]`:** i = 2 gives min(15, 10) = 10. i = 3 gives min(10 + 20, 0 + 15) = 15. It returns 15. Correct.

**1000 stairs with price 999:** the best way jumps two each time and uses 500 stairs. 500 · 999 = 499,500. The program returns 499500, far below the `int` limit. Correct.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 4 min | Where the top is, what the start costs, when I pay |
| By hand | 3 min | A picture with n + 1 positions |
| Recursion | 5 min | Two choices, repeated calls |
| Table | 6 min | The meaning of one entry, both ends |
| Code | 5 min | Two variables |
| Test | 5 min | Two stairs, three stairs, free stairs |
| Challenges and follow-ups | 12 min | Greedy, printing the way, k steps |
| Reserve | 5 min | |

**Where the time should go:** into the sentence "what I have paid when I arrive here, without the price of here". Both ends of the loop follow from it.

**If you get stuck:**

1. Say what the answer is for two stairs, and why. Then add a third stair.
2. If the result is too small, check whether you stopped one position too early.
3. If you mix up arriving and leaving, write the table for Example 1 next to the staircase.

## 9. Interviewer challenges

### About the choice and the ends

#### Why not always go to the cheaper of the next two stairs?

**What they are testing:** whether you can say why a local choice is not enough, and give an example.

**How to reason:** look for a small price that leads into expensive stairs.

**What I say:** "Take `[10, 15, 20, 5]`. Stair 0 is cheaper than stair 1, so greedy begins there and pays 10. Then 15 is cheaper than 20, so it pays 15, then 5. Together 30. But beginning on stair 1 costs 15 + 5 = 20. Greedy doesn't see that a cheap stair can be a useless extra stop. Even with equal prices, `[1, 1, 1]`, it begins on stair 0 and pays 2, although stair 1 alone would be enough."

**Nuance:** the second example depends on the rule for ties, the first one does not. The lesson [[a10-local-vs-global|Local versus Global Optima]] is about this difference.

#### Your loop runs to `cost.length`. Isn't that one too far?

**What they are testing:** the off-by-one, the main point of this problem.

**How to reason:** which positions exist, and which array places are read in the last round?

**What I say:** "The array ends at n − 1, but the staircase has one position more, the top. In the last round i is n, and I read `cost[n - 1]` and `cost[n - 2]`, which both exist. If I stopped at n − 1, I'd return the price for arriving on the last stair. For `[10, 15, 20]` that would be 10 instead of 15."

**Nuance:** with the other meaning, "paid including this stair", the loop does stop at n − 1. Then the answer is the smaller of the last two entries.

#### Can I change it so that it also works for negative prices?

**What they are testing:** which steps of your argument use a constraint.

**How to reason:** where did I use that no price is negative?

**What I say:** "Only at the start: 'I can't have paid less than 0 on stair 1'. With negative prices it could be better to begin on stair 0, collect money there, and then go to stair 1. If that's allowed, `reach[1]` becomes min(0, `cost[0]`). The rule for all other positions stays the same."

**Nuance:** in Approach 2, −1 as the sign for "unknown" would have to change as well, since −1 could then be a real result.

## 10. Follow-up questions the interviewer might ask

**"Return the stairs you step on, not only the price."**
Keep the table of Approach 3. Start at the top and go back: if `reach[i]` equals `reach[i - 1] + cost[i - 1]`, the last stair was i − 1, otherwise i − 2. Stop at 0 or 1, after noting that stair. O(n) time and space.

**"What if you may climb up to k stairs at once?"**
`reach[i]` is the minimum over the k positions below. That is O(n · k) time. The smallest value in a sliding window can be kept in a deque, which gives O(n) time and O(k) space. See [[cses-sliding-window-minimum|Sliding Window Minimum]].

**"What if some stairs are broken?"**
Give a broken stair the price "infinity", and be careful that infinity plus a price does not overflow. If the top gets infinity, there is no way. O(n) time, O(1) space.

**"How many different cheapest ways are there?"**
Keep a second number for each position. If one source is cheaper, copy its number. If both sums are equal, add the two numbers. O(n) time and O(1) space. The number can be huge, so ask for a modulus.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Treating the last stair as the top.** `[10, 15, 20]` then gives `10` instead of `15` (verified).
- **Always beginning on stair 0.** If the entry for stair 1 is `cost[0]` instead of 0, `[10, 15, 20]` gives `25` (verified).
- **Choosing the cheaper next stair.** `[10, 15, 20, 5]` gives `30` instead of `20` (verified).
- **Not saying whether the price of a position is included.** All mistakes above start here.

### Implementation mistakes

> [!MISTAKE] Mixing the two meanings
> With entries that include the price of the stair, the answer is the smaller of the last **two** entries. Returning only the last one gives `30` for `[10, 15, 20]` (verified). It happens to be right for `[10, 15, 20, 5]`, so one test is not enough.

- **Shifting in the wrong order.** With `oneBelow = here; twoBelow = oneBelow;` both variables hold the same number, and `[10, 15, 20]` gives `25` (verified).
- **0 as the sign for "unknown".** The results stay right, but free stairs are computed again and again. For 30 free stairs it takes 7,049,154 calls, as many as without memory (counted).
- **Writing the sums into `cost`.** It saves nothing compared to two variables, and the caller's array is destroyed.

## 12. Pattern recognition

**The pattern:** one-dimensional dynamic programming for a minimum. The value of a position depends on a fixed number of positions before it. The lesson is [[a11-1d-dp|1D Dynamic Programming]].

**Signals in the problem statement:**

- You move forward in small steps, and each place has a price.
- "Minimum total cost to reach the end".
- A cheap step now can force an expensive one later.

**Related problems in this list:**

- [[nc-climbing-stairs|Climbing Stairs]]: the same staircase, but counting the ways. A sum takes the place of the minimum.
- [[nc-house-robber|House Robber]]: also two values back, but you collect money and must leave gaps.
- [[cses-minimizing-coins|Minimizing Coins]]: the smallest number of steps, with any step sizes.
- [[cses-dice-combinations|Dice Combinations]]: the introduction to this kind of table.

**Takeaway:** before you write the rule, write one sentence that says what an entry means, and what is not included in it.

## 13. 60-second revision card

**Key insight:** the top is position n, one past the last stair. The last move to a position came from one or two below, and the price was paid there.

**Invariant:** `oneBelow` and `twoBelow` are the least amounts paid on arrival at the positions i − 1 and i − 2.

**Complexity:** O(n) time, O(1) space.

**Code skeleton:**

```java fragment="public int minCostClimbingStairs(int[] cost)" title="Min Cost Climbing Stairs"
int twoBelow = 0, oneBelow = 0;
for (int i = 2; i <= cost.length; i++) {
    int here = Math.min(oneBelow + cost[i - 1], twoBelow + cost[i - 2]);
    twoBelow = oneBelow;
    oneBelow = here;
}
return oneBelow;
```

**Main traps:**

- The loop includes `cost.length`.
- Both starting stairs are free to stand on.
- Compute first, then shift, `twoBelow` before `oneBelow`.
- Greedy is wrong.

**What to say in one breath:** "I number the positions 0 to n, with n as the top. For each one I keep the least I've paid when I arrive. 0 and 1 are free, and every other position takes the smaller of 'one below plus its price' and 'two below plus its price'. Two variables are enough, so it's O(n) time and O(1) space."
