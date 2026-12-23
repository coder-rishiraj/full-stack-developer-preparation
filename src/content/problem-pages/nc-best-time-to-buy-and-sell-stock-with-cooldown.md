---
problemId: nc-best-time-to-buy-and-sell-stock-with-cooldown
title: Best Time to Buy and Sell Stock With Cooldown
source: neetcode
sourceUrl: https://leetcode.com/problems/best-time-to-buy-and-sell-stock-with-cooldown/
difficulty: medium
patterns: [2d-dp, state-machine-dp, dynamic-programming, memoization, array]
relatedLessons: [a11-state-machine-dp, a11-1d-dp, a11-memoization, a11-tabulation, a1-recursion]
companies: []
timeToSolve: 30
---

## 1. Problem restatement

The array `prices` holds the price of one stock for each day. You trade with a single share: buy it, sell it later, buy again, and so on, as often as you like. Two rules limit you. You can own at most one share at a time. And on the day after a sale you are not allowed to buy. Return the largest total profit.

**Example 1** (the LeetCode example)

- Input: `prices = [1, 2, 3, 0, 2]`
- Output: `3`
- Why: buy at 1, sell at 2, wait one day, buy at 0, sell at 2. The profit is 1 + 2.

**Example 2** (an extra example)

- Input: `prices = [1, 4, 2, 7]`
- Output: `6`
- Why: buy at 1 and sell at 7. Selling at 4 would earn 3, but it blocks the next day, and that is the day with the price 2.

**What the problem statement guarantees**

- 1 ≤ `prices.length` ≤ 5000.
- 0 ≤ `prices[i]` ≤ 1000.

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. The code is very short in the end. The hard part is to say exactly in which situations you can be at the end of a day.

**How to practise**

1. Set a timer for 30 minutes and talk out loud.
2. Solve both examples by hand. For Example 1, also find the best result when the waiting rule does not exist.
3. Imagine you take over from another trader in the morning. Which questions must you ask before you know what you are allowed to do today?
4. Say a first solution that tries everything, and estimate its work for 40 days.
5. Write a solution for 5000 days. Test it with both examples and with falling prices.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> What you may do tomorrow does not depend on all your earlier trades. It depends on two facts only. Do you own a share now? Did you sell today?

> [!HINT] Hint 2: the kind of tool you need
> There are only three different situations at the end of a day. For each of them, keep one number: the best profit with which you can be in this situation. Then ask how these numbers change with one more day.

> [!HINT] Hint 3: almost the whole plan
> The situations are "I own a share", "I sold today" and "I own nothing and did not sell today". You get into the first by keeping the share or by buying, and buying is only possible from the third. You get into the second by selling. You get into the third by doing nothing, from the third or from the second. Update all three with the values of the day before.

**Check yourself before revealing the walkthrough**

- [ ] `[1, 2, 3, 0, 2]` gives 3, not 4
- [ ] `[1, 4, 2, 7]` gives 6, not 8
- [ ] Falling prices give 0
- [ ] A single day works
- [ ] I can say which of yesterday's numbers each of today's numbers needs

## 3. Interview script: understand the problem (≈4 min)

**Me:** I can trade as often as I want, with one share at a time. After a sale there is a break of one day. If I sell on day 1, when is the first day on which I may buy again?

**Interviewer:** Day 3. Day 2 is blocked.

**Me:** Does the break also stop me from selling?

**Interviewer:** It couldn't matter. You own nothing on that day.

**Me:** Right. And after buying, may I sell on the next day?

**Interviewer:** Yes. Only the purchase after a sale is delayed.

**Me:** Then let me compare with the version without the break. There I'd collect every rise from one day to the next. For `[1, 4, 2, 7]` the rises are 3 and 5, together 8. With the break I have to choose.

```text
day              0    1    2    3
price            1    4    2    7

plan A          buy sell  ---  buy       3, and the last purchase is useless
plan B          buy   .    .  sell       6
plan C           .    .   buy sell       5
```

**Me:** In plan A the sale on day 1 looks good, 3 for one day. But it blocks day 2, the only cheap day before the 7. So I can't judge a sale by its own profit. It also has a price in the future.

**Interviewer:** Good. Must you trade at all?

**Me:** I'd say no. For falling prices the best is to do nothing, profit 0.

**Interviewer:** Agreed.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ `prices.length` ≤ 5000 | Trying all plans is impossible. O(n²) would be 25 million steps and would still work. There can be one single day, on which no profit is possible. |
| 0 ≤ `prices[i]` ≤ 1000 | A complete trade earns at most 1000. A trade and its blocked day take three days, so at most 1667 trades fit into 5000 days. The profit is at most 1,667,000, and `int` is enough. |
| After a sale, no purchase on the next day | "I own nothing" is not enough to describe my situation. I must also know if I sold today. |
| At most one share at a time | On each day I have at most two choices: do nothing, or make the one trade that is possible. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| A sale on day i allows the next purchase on day i + 2 | This is a jump of two days in the recursion, or a detour through an extra situation. |
| Not trading is allowed | The answer is never negative, and I can start with profit 0. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| Only the profit is wanted, not the days | For the days I'd have to store my decisions. |
| At the end, a share I still own is worth nothing | I paid for it and never sold it. So the last situation should be one without a share. |

### Edge cases I will keep in mind

- One day: `[1]`. I can buy, but never sell.
- Two days with a rise: `[1, 5]`. The sale is on the last day.
- Falling prices: `[5, 4, 3]`. Doing nothing is best.
- Equal prices: `[4, 4, 4]`.
- A long rise: `[1, 2, 3, 4, 5]`. One trade is better than many small ones, because each sale costs a day.
- The break costs a good purchase: `[1, 4, 2, 7]`.
- The largest profit: 5000 days with the prices 0, 1000, 0 repeated.

## 4. Think out loud: from first idea to best solution

> "On each day I either do nothing or make the one trade that's possible. That gives a recursion with two branches. Its answer depends only on the day and on whether I own a share, so I can store the results. Then I turn the view around. Instead of asking what the future can bring, I ask in which situation I can be tonight. There are three situations, and each needs one number."

The general ideas, such as what a state is and why stored results help, are explained slowly in [[cses-dice-combinations|Dice Combinations]]. In short: a **state** is everything I must know to answer the rest of the question, and each state is worked out once.

### Approach 1: Try both choices on every day (too slow)

#### What I say out loud

> "plan(day, holding) is the most money I can still get from this day on. If I hold a share, I can wait or sell. If I don't, I can wait or buy. Buying subtracts the price and selling adds it. After a sale I jump over the next day, so the break is built into the jump."

#### Intuition

One number and one yes-or-no value describe my morning: which day it is, and whether I own a share. The break does not need a third value. After a sale I go directly to the day on which I am free again.

Here are the first calls for Example 1. "no" and "yes" say whether I hold a share.

```mermaid title="The first calls of plan for prices = [1, 2, 3, 0, 2]"
flowchart TD
    A["plan(0, no) = 3"] -->|wait| B["plan(1, no) = 2"]
    A -->|"buy, -1"| C["plan(1, yes) = 4"]
    B -->|wait| D["plan(2, no) = 2"]
    B -->|"buy, -2"| E["plan(2, yes) = 3"]
    C -->|wait| F["plan(2, yes) = 3, again"]
    C -->|"sell, +2"| G["plan(3, no) = 2"]
    D -->|wait| H["plan(3, no) = 2, again"]
    D -->|"buy, -3"| I["plan(3, yes) = 2"]
```

Notice two things. The arrow "sell" goes from day 1 to day 3: this is the blocked day. And the same boxes come back on different routes. `plan(2, yes)` appears after "wait, buy" and after "buy, wait". The price paid was different, but it is already subtracted on the arrow, so the rest is the same question.

#### Algorithm

1. If the day is past the end, return 0.
2. `wait` is the result for the next day, with `holding` unchanged.
3. If I hold a share: `act = prices[day] + plan(day + 2, no)`.
4. Otherwise: `act = plan(day + 1, yes) - prices[day]`.
5. Return the larger one. The answer is `plan(0, no)`.

#### Why it is correct

- **All legal plans are covered:** on each day a legal plan either does nothing or makes a trade. Which trade is possible is fixed by whether I hold a share.
- **Only legal plans are made:** I buy only without a share and sell only with one. After a sale the next day is never visited, so I can't buy on it.
- **The best rest is right:** the money of today is a fixed amount. So the total is largest when the rest is largest.
- **At the end** the result is 0, also with a share in hand. The purchase was subtracted before, so keeping a share until the end is counted as a loss. It never beats "wait, wait, wait" from the start.

One more check: is it really harmless to skip the blocked day completely? Yes. Without a share and without permission to buy, nothing can happen on it.

#### Dry run

Example 1, `prices = [1, 2, 3, 0, 2]`. Each different call once, from the last day to the first.

| Call | Wait | Act | Returns |
|---|---|---|---|
| `plan(4, no)` | 0 | buy: 0 − 2 = −2 | 0 |
| `plan(4, yes)` | 0 | sell: 2 + 0 = 2 | 2 |
| `plan(3, no)` | `plan(4, no)` = 0 | buy: `plan(4, yes)` − 0 = 2 | 2 |
| `plan(3, yes)` | `plan(4, yes)` = 2 | sell: 0 + 0 = 0 | 2 |
| `plan(2, no)` | `plan(3, no)` = 2 | buy: `plan(3, yes)` − 3 = −1 | 2 |
| `plan(2, yes)` | `plan(3, yes)` = 2 | sell: 3 + `plan(4, no)` = 3 | 3 |
| `plan(1, no)` | `plan(2, no)` = 2 | buy: `plan(2, yes)` − 2 = 1 | 2 |
| `plan(1, yes)` | `plan(2, yes)` = 3 | sell: 2 + `plan(3, no)` = 4 | 4 |
| `plan(0, no)` | `plan(1, no)` = 2 | buy: `plan(1, yes)` − 1 = 3 | 3 |

It returns 3. The row for `plan(1, yes)` contains the main decision: selling at 2 is better than waiting for the 3, because it leaves day 3 free for a purchase at 0. In total the program makes 41 calls for these five days.

#### Java code

```java title="Approach 1: try both choices on every day (only for small inputs)"
class Solution {
    public int maxProfit(int[] prices) {
        return plan(prices, 0, false);
    }

    /** The most money still to be gained from this day on. A held share is already paid for. */
    private static int plan(int[] prices, int day, boolean holding) {
        if (day >= prices.length) return 0;                 // no days left
        int wait = plan(prices, day + 1, holding);
        int act = holding
                ? prices[day] + plan(prices, day + 2, false)    // sell: tomorrow is blocked
                : plan(prices, day + 1, true) - prices[day];    // buy
        return Math.max(wait, act);
    }
}
```

#### Time complexity

**Exponential, about O(1.76^n)**, where n is the number of days. I counted 701 calls for 10 days, 194,457 for 20 and 53,863,463 for 30. Each further day multiplies the work by about 1.75. For 40 days it is already 1.5 · 10^10 calls. At a rough 10^8 simple steps per second, that's minutes, and 5000 days are out of the question.

#### Space complexity

**O(n)** for the call stack. Waiting on every day opens n + 1 calls.

#### The bridge to the next approach

> "How many different questions are there? The day has n values, and holding has two. So there are at most 2n questions, 80 for the 40 days that took 15 billion calls. The answer doesn't depend on how I got there. So I store it."

### Approach 2: Store the answer for each day and hand

#### What I say out loud

> "I add an array with two rows, one for 'no share' and one for 'one share', and a column for each day. Before I work out a call, I look into the array. I use −1 for 'unknown'. That's safe, because I can always wait until the end, so no real answer is below 0."

#### Intuition

This is **[[a11-memoization|memoization]]**. It needs a state that is complete. I check this by asking: could two different pasts lead to the same call, but to different futures? Say I hold a share on day 2, bought at 1 or at 2. From here on both of me have the same choices and get the same money for the same sale. What I paid is history, and it was subtracted on the way. So the price paid does not belong in the state.

And the break? If I sold yesterday, today's call does not exist, because the recursion jumped over it. So "sold yesterday" is not needed either, in this version.

#### Algorithm

1. Fill the 2 × n array with −1.
2. `remember(day, holding)`: past the end, return 0. If the entry is −1, work it out as before and store it.
3. Return the entry. The answer is `remember(0, 0)`.

#### Why it is correct

The calculation is the same as in Approach 1. A stored value is written after both branches have returned, so it is complete. And the result of a call depends only on `day`, `holding` and the fixed prices, so it may be used again.

#### Dry run

Example 1. `?` stands for −1. The recursion first goes down by waiting, so the last day is finished first.

| Finished | Wait | Act | Row "no share" | Row "one share" |
|---|---|---|---|---|
| day 4, no | 0 | −2 | `? ? ? ? 0` | `? ? ? ? ?` |
| day 4, yes | 0 | 2 | `? ? ? ? 0` | `? ? ? ? 2` |
| day 3, no | 0 | 2, read | `? ? ? 2 0` | `? ? ? ? 2` |
| day 3, yes | 2, read | 0 | `? ? ? 2 0` | `? ? ? 2 2` |
| day 2, no | 2 | −1 | `? ? 2 2 0` | `? ? ? 2 2` |
| day 2, yes | 2, read | 3, read | `? ? 2 2 0` | `? ? 3 2 2` |
| day 1, no | 2 | 1 | `? 2 2 2 0` | `? ? 3 2 2` |
| day 1, yes | 3, read | 4, read | `? 2 2 2 0` | `? 4 3 2 2` |
| day 0, no | 2 | 3 | `3 2 2 2 0` | `? 4 3 2 2` |

It returns 3 after 19 calls instead of 41. One place stays unknown: nobody asks for "day 0 with a share", since I start without one.

#### Java code

```java title="Approach 2: store the answer for each day (only for small inputs in the browser)"
import java.util.Arrays;

class Solution {
    private static final int UNKNOWN = -1;                  // real answers are never negative

    public int maxProfit(int[] prices) {
        int[][] memo = new int[2][prices.length];           // row 0: no share, row 1: holding one
        for (int[] row : memo) Arrays.fill(row, UNKNOWN);
        return remember(prices, 0, 0, memo);
    }

    /** The most money still to be gained from this day on, with holding = 0 or 1 shares. */
    private static int remember(int[] prices, int day, int holding, int[][] memo) {
        if (day >= prices.length) return 0;
        if (memo[holding][day] == UNKNOWN) {
            int wait = remember(prices, day + 1, holding, memo);
            int act = holding == 1
                    ? prices[day] + remember(prices, day + 2, 0, memo)
                    : remember(prices, day + 1, 1, memo) - prices[day];
            memo[holding][day] = Math.max(wait, act);
        }
        return memo[holding][day];
    }
}
```

#### Time complexity

**O(n).** 2n − 1 states are worked out, and each makes two calls. With the first call that is 4n − 1: 119 calls for 30 days instead of 53,863,463, and 19,999 calls for 5000 days.

#### Space complexity

**O(n)**: 2n numbers in the array, and up to n + 1 open calls. For 5000 days that is a depth of 5001. On my computer with JDK 17 and default settings this worked in every run, and 15,000 days ended with a `StackOverflowError`. The limit depends on the machine and its settings, so I would rather not depend on it.

#### The bridge to the next approach

> "The time is fine now. But the stack is deep, and I keep 10,000 numbers. The array is filled from the last day to the first, and each entry looks at most two days ahead. So a loop could do it. I'd like the loop to go forward, day by day, as the prices come in. Then I can't ask 'what will I still get?'. I ask 'what is the best I can have by tonight?'. And tonight I must know if I sold today, because that decides about tomorrow."

### Approach 3: Three situations, three numbers (recommended)

#### What I say out loud

> "At the end of a day I'm in one of three situations. I hold a share. Or I sold today. Or I rest: no share, and no sale today. For each one I keep the best profit so far. A purchase is only possible out of rest. A sale leads into sold. And from sold there's only one way out, a day of rest. When a new price comes, I update all three numbers from yesterday's numbers."

#### Intuition

In the recursion the break was a jump over a day. Going forward, one day at a time, I can't jump. So I give the blocked day its own place. This picture is called a **state machine**: boxes for the situations, and arrows for what one day can do.

```mermaid title="One day moves you along exactly one arrow"
flowchart LR
    R["rest: no share, no sale today"] -->|"buy: minus price"| H["hold: I own a share"]
    H -->|"sell: plus price"| S["sold: I sold today"]
    S -->|"blocked day"| R
    R -->|"do nothing"| R
    H -->|"do nothing"| H
```

Notice the arrow that is missing. No arrow goes from `sold` to `hold`. The rule of the break is exactly this missing arrow. Whoever sells must spend one day on the way to `rest`, and can buy on the day after that.

Now read the picture backwards. Each box can only be entered through the arrows that point to it:

```text
hold today  =  the larger of   hold yesterday            keep the share
                               rest yesterday - price    buy today
sold today  =                  hold yesterday + price    sell today
rest today  =  the larger of   rest yesterday            nothing happened
                               sold yesterday            the blocked day
```

That is the whole algorithm. The lesson [[a11-state-machine-dp|State-machine DP]] uses the same method for the other stock problems.

#### Algorithm

1. Before the first day: `rest = 0`, and `hold` and `sold` are impossible. For "impossible" I use the smallest `int`.
2. For each price: remember the old `sold`. Then set `sold = hold + price`, `hold = max(hold, rest - price)`, and `rest = max(rest, old sold)`.
3. Return the larger of `sold` and `rest`.

#### Why it is correct

**Invariant:** after each day, `hold`, `sold` and `rest` are the largest profits of all legal plans for the days so far that end in this situation.

- **Start:** before the first day the only plan is the empty one. It is in `rest` with profit 0.
- **One more day:** take the best plan that ends today in `hold`. Its last arrow is "keep" or "buy". Without this last day it is a legal plan that ended yesterday in `hold` or `rest`, and its profit is at most the stored number. So today's best is at most what the formula gives. And the formula's value can really be reached, by adding the day to yesterday's best plan. The same argument works for `sold` and `rest`.
- **Only the best per situation is needed:** two plans in the same situation have the same choices from tomorrow on. The one with less profit can never overtake the other.
- **Impossible situations stay unattractive:** a value near the smallest `int` can grow by at most 1000 in `sold`. It loses every comparison with `rest`, which is at least 0.
- **The end:** a plan that ends in `hold` has paid for a share and gets nothing for it. Leaving out this last purchase gives a better or equal plan that ends without a share. So `sold` and `rest` are enough.

**The 20-second version to say to the interviewer:**

> "Tonight I hold a share, or I sold today, or I'm free. These three cases cover everything, and what I may do tomorrow depends only on the case. So I keep the best profit for each. Buying is only possible from free, and a sale leads to free only one day later. That's the cooldown. One pass, three variables."

#### Dry run

Example 1. "−∞" stands for an impossible situation, a number close to the smallest `int`.

| Day | Price | `sold` = old hold + price | `hold` = max(hold, rest − price) | `rest` = max(rest, old sold) | Comment |
|---|---|---|---|---|---|
| start | | −∞ | −∞ | 0 | nothing has happened |
| 0 | 1 | −∞ | max(−∞, 0 − 1) = −1 | max(0, −∞) = 0 | bought at 1 |
| 1 | 2 | −1 + 2 = 1 | max(−1, 0 − 2) = −1 | max(0, −∞) = 0 | could sell for 1 |
| 2 | 3 | −1 + 3 = 2 | max(−1, 0 − 3) = −1 | max(0, 1) = 1 | the sale of day 1 is now "free" |
| 3 | 0 | −1 + 0 = −1 | max(−1, 1 − 0) = 1 | max(1, 2) = 2 | buy with the profit 1 |
| 4 | 2 | 1 + 2 = 3 | max(1, 2 − 2) = 1 | max(2, −1) = 2 | sell for 3 |

It returns max(3, 2) = 3. Look at day 3. The best profit without a share is already 2, but this money came from a sale on day 2, one day ago. So `hold` may only use `rest` of day 2, which is 1.

#### Java code

```java title="Approach 3: three situations, three numbers (recommended)"
class Solution {
    public int maxProfit(int[] prices) {
        int hold = Integer.MIN_VALUE;                       // I own a share: impossible before day 0
        int sold = Integer.MIN_VALUE;                       // I sold on this very day: impossible too
        int rest = 0;                                       // no share, and free to buy tomorrow
        for (int price : prices) {
            int soldBefore = sold;                          // yesterday's value, needed for rest
            sold = hold + price;                            // reads yesterday's hold
            hold = Math.max(hold, rest - price);            // reads yesterday's rest
            rest = Math.max(rest, soldBefore);              // the blocked day is over
        }
        return Math.max(sold, rest);
    }
}
```

#### Time complexity

**O(n).** One pass, with a few additions and comparisons per price. For 5000 days that is some 30,000 simple steps, less than a millisecond by the rough guide of 10^8 simple steps per second. In the worst case a correct algorithm must look at essentially every price, since a single high price can change the answer. So O(n) can't be improved.

#### Space complexity

**O(1)**: three numbers and one helper variable, for any number of days.

## 5. Comparison table

n = the number of days. No approach depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Try both choices on every day | O(1.76^n) | O(1.76^n) | O(n) call stack |
| 2. Store the answer for each day | O(n) | O(n) | O(n) array and call stack |
| 3. Three situations, three numbers | O(n) | O(n) | O(1) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Try both choices on every day | Follows the rules word by word | Useless from about 35 days | To start the discussion and to test other solutions |
| 2. Store the answer for each day | Two more lines; the break is one `+ 2` | Deep recursion, and all prices must be known | If the recursion is already on the board and time is short |
| 3. Three situations | Shortest code, constant memory, works on a stream | Needs a careful definition of the three situations | The answer in an interview |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3, with the picture of the three boxes. Draw the picture first. The code can be read off from it, and it's easy to discuss.

**Is it optimal?** Yes. O(n) time is needed to look at the prices, and the memory is constant.

**When another one is better in practice:** if you must also tell which days to trade on, the two-row table of Approach 2 is a good base, because each decision can be read from it again. If the rules keep changing, a table with one row per situation is easier to print and check than three variables.

**Where to stop:** after the three variables. There is nothing left to save. Use the rest of the time for the tests and for changes of the rules, such as a fee or a longer break.

## 7. Interview script: code it and test it

### What I say while coding

> "Three variables, one for each box in my picture. Their values are for the end of the day."

> "Before the first day I'm free with profit 0. The other two are impossible, so they get the smallest `int`. I add at most 1000 to it and never subtract from it, so it can't overflow."

> "I need yesterday's `sold` for `rest`, but I overwrite it first. So I save it in `soldBefore`."

> "`sold` reads `hold` before `hold` is updated. And `hold` reads `rest` before `rest` is updated. So everything on the right-hand side is a value from yesterday."

> "At the end I ignore `hold`. A share that is never sold was a waste of money."

### Testing out loud

I write the three numbers in the order hold, sold, rest.

**Example 1 (normal case), `[1, 2, 3, 0, 2]`:** see the table above. It ends with 1, 3, 2 and returns 3. Correct.

**The break costs a purchase, `[1, 4, 2, 7]`:** after price 1: −1, −∞, 0. After 4: −1, 3, 0. After 2: `hold` can only use `rest` = 0, so it stays −1, `sold` is 1, and `rest` becomes 3. After 7: −1, 6, 3. It returns 6. Correct.

**One day, `[1]`:** −1, −∞, 0. It returns max(−∞, 0) = 0. Correct.

**Two days with a rise, `[1, 5]`:** −1, −∞, 0, then −1, 4, 0. It returns 4. The profit is in `sold`, so forgetting `sold` in the last line would be a mistake here. Correct.

**Falling prices, `[5, 4, 3]`:** `hold` goes −5, −4, −3. `sold` is −1 on the second and on the third day. `rest` stays 0. It returns 0. Correct.

**Equal prices, `[4, 4, 4]`:** `hold` is −4, `sold` is 0 from the second day on, and `rest` is 0. It returns 0. Correct.

**A long rise, `[1, 2, 3, 4, 5]`:** `hold` stays −1. `sold` goes 1, 2, 3, 4 from the second day on. It returns 4: one trade from 1 to 5. Correct.

**The largest profit, 0, 1000, 0, 0, 1000, 0, … for 5000 days:** buy, sell, blocked day, and again. 1667 trades fit, because the last one doesn't need its blocked day. It returns 1,667,000. Correct.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 4 min | First day for a new purchase, doing nothing is allowed |
| By hand | 4 min | `[1, 4, 2, 7]` with and without the break |
| Recursion | 6 min | Wait or act, the jump of two days, repeated calls |
| The three situations | 8 min | Boxes, arrows, the missing arrow |
| Code | 6 min | One loop, the saved value |
| Trace | 6 min | Example 1, one day, falling prices |
| Challenges and follow-ups | 9 min | Order of the updates, fee, longer break |
| Reserve | 2 min | |

**Where the time should go:** into the picture. If each box has a precise meaning, the loop writes itself in three lines.

**If you get stuck:**

1. Write the recursion with `day + 2` and add the array. This is a complete O(n) solution, and a good base for the rest of the talk.
2. If the result is too large, print the three numbers for each day. Look for a purchase on the day after a sale.
3. If you are not sure about the situations, ask of each one: "What am I allowed to do tomorrow?" If one box allows two different answers, it must be split.

## 9. Interviewer challenges

### About the situations

#### Why are two situations, "share" and "no share", not enough?

**What they are testing:** whether you can explain the state, and not only recite it.

**How to reason:** take two traders who both own nothing this evening. One sold today, the other yesterday or earlier. Compare their choices for tomorrow.

**What I say:** "Both own nothing, but one of them may buy tomorrow and the other may not. So 'no share' hides two different futures. If I put them together, I lose the rule. With only two numbers, Example 1 gives 4: it sells at 3 and buys at 0 on the next day. That's why 'no share' is split into `sold` and `rest`."

**Nuance:** the recursion works with two values, because it jumps over the blocked day. There the call for "no share" always means "and free to buy". The information is not gone, it is in the day number.

#### Is `rest` the best profit without a share?

**What they are testing:** a precise reading of your own variable.

**How to reason:** look at the evening of day 2 in Example 1.

**What I say:** "Not always. On day 2 `rest` is 1, but the best profit without a share is 2, from selling today. This 2 is in `sold`. It reaches `rest` one day later. So the best profit without a share is the larger of the two. That's also why the last line takes both."

**Nuance:** if I return only `rest`, `[1, 5]` gives 0 instead of 4.

### About the code

#### Does the order of the three updates matter?

**What they are testing:** the classic bug of this problem.

**How to reason:** each new value must be made from yesterday's values. Which old value is needed after it was overwritten?

**What I say:** "Yes. If I update `sold` first and then use the new `sold` for `rest`, a sale of today makes me free tonight. Then I can buy tomorrow, and the break is gone. For Example 1 this program returns 4 instead of 3. So I save the old `sold` in a variable. The other two are safe in this order: `sold` reads `hold` before it changes, and `hold` reads `rest` before it changes."

**Nuance:** another order only changes which old value needs the helper variable. One old value must always be kept, because the three arrows form a circle: `rest` → `hold` → `sold` → `rest`.

#### You add a price to `Integer.MIN_VALUE`. Is that safe?

**What they are testing:** whether you notice overflow with "infinite" values.

**How to reason:** which operations touch the impossible value, and in which direction?

**What I say:** "On the first day `hold + price` is the smallest `int` plus something between 0 and 1000. It moves up, away from the border. A subtraction would be dangerous, but I subtract only from `rest`, and `rest` starts at 0 and never gets smaller."

**Nuance:** if the formulas change, this can break. With a fee, `hold + price - fee` on the first day would go below the smallest `int` when the fee is larger than the price, and wrap around to a huge positive number. Then half of `Integer.MIN_VALUE` is the safer start.

## 10. Follow-up questions the interviewer might ask

**"What if there is no break?"**
`sold` and `rest` become one situation, and two numbers are enough. Then it is even simpler to add up all rises from one day to the next. O(n) time, O(1) space. That is [[nc-best-time-to-buy-sell-stock-ii|Best Time to Buy and Sell Stock II]].

**"What if each trade costs a fee?"**
Subtract it once per trade, for example at the sale: `sold = hold + price - fee`. The three situations stay. O(n) time, O(1) space. Mind the start value of `hold`, as explained above.

**"What if the break lasts c days?"**
Then a sale of day i − c gets into `rest` on day i. Keep the last c values of `sold` in a ring buffer, or use an array. O(n) time, O(c) space.

**"What if only k trades are allowed?"**
Now the number of trades used so far matters for the future, so it belongs to the state. Keep the three numbers for each count from 0 to k. O(n · k) time, O(k) space. If k is at least n / 2, the limit has no effect.

**"Return the days of the trades too."**
Store for each day and situation which arrow gave the larger value. Then walk back from the last day along the stored arrows. O(n) time, O(n) space.

**"The prices arrive one by one, and I want the answer after each day."**
Approach 3 does this already. After each price, the larger of `sold` and `rest` is the answer for the days so far. O(1) time per price.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Adding up all rises.** This is right without the break. With it, `[1, 4, 2, 7]` gives 8 instead of 6.
- **Selling at every local peak.** In Example 1 the peak is the 3 on day 2. Selling there blocks day 3 with the price 0. The best plan sells earlier, at 2.
- **Putting the purchase price into the state.** It is not needed if the price is subtracted at the purchase. With it, the table would get up to 1001 times larger.
- **One situation for "no share".** Then the break is lost, and Example 1 gives `4` (verified).

### Implementation mistakes

> [!MISTAKE] Using today's sale for `rest`
> `sold = hold + price;` followed by `rest = Math.max(rest, sold);` uses the new value. The program returns 4 for `[1, 2, 3, 0, 2]` and 8 for `[1, 4, 2, 7]` (verified). Save the old `sold` first.

- **Starting with `hold = 0`.** That means "I got a share for free". `[5, 4, 3]` then returns `5` instead of `0`, and a single day `[1]` returns `1` (verified).
- **Returning only `rest`.** A sale on the last day is lost: `[1, 5]` returns `0`, and Example 1 returns `2` (verified for both).
- **Buying from `sold`.** If `hold` may also use yesterday's `sold`, the missing arrow is back, and Example 1 returns `4` (verified).
- **Using 0 for "unknown" in the array of Approach 2.** For falling prices many real answers are 0. They would be worked out again and again.

## 12. Pattern recognition

**The pattern:** dynamic programming with a small **state machine**. One number for each situation, updated once per step.

**Signals in the problem statement:**

- A sequence of days or steps, with a decision on each.
- What is allowed next depends on a small fact about the past: do I own something, did I do something yesterday.
- "As many times as you like", together with a rule that forbids certain actions one after the other.
- A largest or smallest total is wanted.

**Related problems in this list:**

- [[nc-best-time-to-buy-sell-stock-ii|Best Time to Buy and Sell Stock II]]: the same trades without a break, two situations.
- [[nc-best-time-to-buy-and-sell-stock|Best Time to Buy and Sell Stock]]: one single trade.
- [[nc-house-robber|House Robber]]: "not two neighbours in a row" is also a break of one step.
- [[nc-longest-turbulent-subarray|Longest Turbulent Subarray]]: two situations, up and down, that take turns.
- [[cses-dice-combinations|Dice Combinations]]: the basics of states and tables.

**Takeaway:** ask what tomorrow's choices depend on. Each different answer is one box, and each box needs one number.

## 13. 60-second revision card

**Key insight:** at the end of a day there are three situations: hold, sold today, rest. The break is the missing arrow from sold to hold.

**Invariant:** each variable is the best profit of all legal plans so far that end in its situation.

**Complexity:** O(n) time, O(1) space.

**Code skeleton:**

```java title="Stock with cooldown: three situations" fragment="public int maxProfit(int[] prices)"
int hold = Integer.MIN_VALUE, sold = Integer.MIN_VALUE, rest = 0;
for (int price : prices) {
    int soldBefore = sold;
    sold = hold + price;
    hold = Math.max(hold, rest - price);
    rest = Math.max(rest, soldBefore);
}
return Math.max(sold, rest);
```

**Main traps:**

- Save the old `sold` before it is overwritten.
- `hold` starts as impossible, not as 0.
- The answer is the larger of `sold` and `rest`.
- "No share" is two situations, not one.

**What to say in one breath:** "Tonight I hold a share, or I sold today, or I'm free. I keep the best profit for each. I can buy only when I was free yesterday, and a sale makes me free one day later. So with each price I update three numbers from yesterday's three, and at the end I take the better one of sold and free."
