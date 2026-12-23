---
problemId: nc-coin-change-ii
title: Coin Change II
source: neetcode
sourceUrl: https://leetcode.com/problems/coin-change-ii/
difficulty: medium
patterns: [2d-dp, dynamic-programming, knapsack, unbounded-knapsack, counting]
relatedLessons: [a11-2d-dp, a11-knapsack, a11-memoization, a9-combination-sum, a1-recursion]
companies: []
timeToSolve: 30
---

## 1. Problem restatement

You get an amount of money and a list of coin values. There are as many coins of each value as you need. Return the number of different combinations of coins that add up to the amount. A combination is defined by how many coins of each value it has. The order does not count. If there is no combination, return 0.

**Example 1** (a LeetCode example)

- Input: `amount = 5`, `coins = [1, 2, 5]`
- Output: `4`
- Why: 5, 2 + 2 + 1, 2 + 1 + 1 + 1 and 1 + 1 + 1 + 1 + 1.

**Example 2** (a LeetCode example)

- Input: `amount = 3`, `coins = [2]`
- Output: `0`
- Why: twos only make even amounts.

**What the problem statement guarantees**

- 1 ≤ coins.length ≤ 300, and 1 ≤ coins[i] ≤ 5000.
- All values in `coins` are different.
- 0 ≤ amount ≤ 5000.
- The final answer fits into a signed 32-bit integer.

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. Many people know the short solution by heart and can't say why it works. Try to reach it from a solution you can explain.

**How to practise**

1. Set a timer for 30 minutes and talk out loud.
2. Write down the four combinations for 5 with 1, 2, 5. In which order did you write the coins of each one? Did you follow a rule?
3. Write a method that finds all combinations and counts them. No speed needed.
4. Print the arguments of its calls for a slightly larger amount. Which calls appear more than once?
5. Improve it. Then decide what your code returns for the amount 0.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Write each combination with its coins in the order of the list. Then every combination has exactly one written form. How do you make sure that your method only produces this form?

> [!HINT] Hint 2: the kind of tool you need
> After some choices, only two things matter: which coin values are still allowed, and how much money is left. Keep one result for each pair.

> [!HINT] Hint 3: almost the whole plan
> Make a table with one row for each set of allowed values and one column for each amount. An entry is the sum of two others: the same amount without the newest value, and the amount that is smaller by this value, in the same row. Then check which rows you really need to keep.

**Check yourself before revealing the walkthrough**

- [ ] `amount = 5`, `coins = [1, 2, 5]` gives 4, not 9
- [ ] `amount = 3`, `coins = [2]` gives 0
- [ ] `amount = 0`, `coins = [7]` gives 1, and I can defend this
- [ ] I can name the two parts of a smaller question
- [ ] I have thought about the size of the numbers inside the table, not only of the answer

## 3. Interview script: understand the problem (≈3 min)

**Me:** I count the combinations for an amount. Is 2 + 2 + 1 the same as 1 + 2 + 2?

**Interviewer:** Yes. It's one combination.

**Me:** The amount can be 0. What should I return then? The examples don't show it.

**Interviewer:** What do you think?

**Me:** A combination is a choice of how many coins of each value I take. For the amount 0, I can take zero of each. That's one choice, and it has the right sum. There is no other. So I would return 1. A payment that isn't possible gives 0, and this payment is possible: I give nothing.

**Interviewer:** I agree, return 1.

**Me:** Good. Now an example by hand: the amount 5 with 1, 2, 5. To be sure that I don't list a combination twice, I always write the coins in the order of the list.

```text
1 1 1 1 1
1 1 1 2
1 2 2
5
```

**Me:** After a 2, I never write a 1 again. 2 + 1 + 2 is not a new combination, it's the third line in another order.

**Interviewer:** And how large can the answer be?

**Me:** You guarantee that it fits into an `int`. I'll keep in mind that this is a promise about the *answer*. It says nothing about numbers in the middle of my calculation.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| amount ≤ 5000, at most 300 values | There are at most 300 · 5001, about 1.5 million pairs of "allowed values" and "amount left". That's few enough to store all of them. |
| amount can be 0 | The base case can be the answer itself. |
| coins[i] ≥ 1 | Each coin makes the rest smaller, so a recursion ends. |
| coins[i] ≤ 5000 | A coin can be larger than the amount. Then it is never used. |
| All values are different | No value counts as two kinds. |
| The answer fits into 32 bits | I return an `int`. Other entries of a table may be larger. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| The order does not count | I fix an order myself: the order of the list. |
| The amount 0 has one combination | No special case is needed if the base case is 1. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The list may be unsorted | I use only the positions in the list, not the size of the values. |
| Only the number is wanted | Listing the combinations could mean two billion lines. |

### Edge cases I will keep in mind

- The amount is 0: `amount = 0`, `coins = [7]`, answer 1.
- No combination exists: `amount = 3`, `coins = [2]`, answer 0.
- Every coin is too large: `amount = 4`, `coins = [5, 9]`, answer 0.
- The list is unsorted: `amount = 5`, `coins = [5, 1, 2]`, answer 4.
- The answer is small, but other entries are huge: 299 even values and 4999, with the amount 4999, answer 1.
- The largest table: 300 values and the amount 5000.

## 4. Think out loud: from first idea to best solution

> "I start with a method that builds every combination in the order of the list. Then I look at its arguments. There are two: the first value that's still allowed, and the rest of the money. So a smaller question is a *pair*. That's the main difference to problems with one number, and it leads to a table with two dimensions. At the end I'll see that one row of this table is enough."

A method that stores the answers of smaller questions is called **dynamic programming**. The minimum you need to know about it is in [[cses-dice-combinations|Dice Combinations]]. The twin of this problem, [[cses-coin-combinations-ii|Coin Combinations II]], has much larger sums and is mostly about speed. Here the limits are small, so I can take the time to walk from the search to the table.

### Approach 1: Build every combination (too slow)

#### What I say out loud

> "I build the combinations coin by coin. To avoid duplicates, I pass on the index of the first value that is still allowed. If I take the value at index i, the next coin may have index i again or a later one, but never an earlier one. When the rest is 0, I've found one combination."

#### Intuition

This is the search from [[nc-combination-sum|Combination Sum]], except that I count instead of collecting lists. Here are all calls for the amount 5. A box shows which values are allowed and how much is left.

```mermaid title="All calls for amount 5 with the coins 1, 2, 5"
flowchart TD
    A["1 2 5 allowed, rest 5: 4"] -->|1| B["1 2 5, rest 4: 3"]
    A -->|2| C["2 5, rest 3: 0"]
    A -->|5| D["5, rest 0: found"]
    B -->|1| E["1 2 5, rest 3: 2"]
    B -->|2| F["2 5, rest 2: 1"]
    E -->|1| G["1 2 5, rest 2: 2"]
    E -->|2| H["2 5, rest 1: 0"]
    G -->|1| I["1 2 5, rest 1: 1"]
    G -->|2| J["2 5, rest 0: found"]
    I -->|1| K["1 2 5, rest 0: found"]
    F -->|2| L["2 5, rest 0: found"]
    C -->|2| M["2 5, rest 1: 0, again"]
```

Notice what an arrow with a 2 does to the box below it: the 1 disappears from the allowed values. So 2 + 1 + 2 can't be built. Notice also the box "2 5, rest 1". It appears twice, reached by 1 + 1 + 2 and by 2 + 2.

#### Algorithm

1. `search(first, rest)`: if `rest` is 0, return 1.
2. For each index i from `first` to the end: if `coins[i]` fits, add `search(i, rest - coins[i])`.
3. Return the sum. The answer is `search(0, amount)`.

#### Why it is correct

- **Every combination is found:** write its coins in the order of the list. The search can take them in this order, because the index never has to go back.
- **None is found twice:** two different branches differ in some choice. From this point on, one of them has taken the value at i, and the other one starts from a later index and can never take i again. So their numbers of coins of this value are different.
- **It ends:** the rest shrinks with every coin.

#### Dry run

`amount = 5`, `coins = [1, 2, 5]`. This is the loop of the first call.

| i | Coin | Call | Returns | Calls made for it | `found` after |
|---|---|---|---|---|---|
| 0 | 1 | `search(0, 4)` | 3 | 9 | 3 |
| 1 | 2 | `search(1, 3)` | 0 | 2 | 3 |
| 2 | 5 | `search(2, 0)` | 1 | 1 | 4 |

With the first call there are 13 calls. It returns 4. The second row is a search without a result: after a 2, the rest 3 can't be paid with 2 and 5.

#### Java code

```java title="Approach 1: build every combination (only for small amounts)"
class Solution {
    public int change(int amount, int[] coins) {
        return search(0, amount, coins);
    }

    /** Combinations with the sum rest that use only the kinds from index first on. */
    private static int search(int first, int rest, int[] coins) {
        if (rest == 0) return 1;                            // one combination is complete
        int found = 0;
        for (int i = first; i < coins.length; i++) {
            if (coins[i] <= rest) {
                found += search(i, rest - coins[i], coins); // i again, but never an earlier kind
            }
        }
        return found;
    }
}
```

#### Time complexity

**At least as many calls as combinations.** Each combination ends in its own call with the rest 0. For the coins 1, 5, 10, 25, 50 and 100, I counted 7,748 calls for the amount 100, 9,501,036 for 500 and 379,875,221 for 1000. An answer may be as large as two billion, so counting one by one is no plan.

#### Space complexity

**O(amount)** for the call stack in the worst case, with a coin of value 1.

#### The bridge to the next approach

> "The search came to 'values 2 and 5, rest 1' twice. How it came there makes no difference for what follows. So the result depends only on the pair (first allowed index, rest). There are at most 300 times 5001 pairs. I'll store one result per pair."

### Approach 2: Remember each pair

#### What I say out loud

> "I add a table `memo[i][rest]`. Before that, I change the method a little. In the loop, one call has up to 300 branches. With a stored result per pair, I can do with two: either I'm finished with the value i and go to i + 1, or I take one more coin of the value i. Both are pairs again."

#### Intuition

Storing the results of a recursion is **[[a11-memoization|memoization]]**. The question to ask first is: what must be in the key? If I left out the index and stored one result per rest, I would mix up two different questions:

```text
question                         combinations                 result
rest 2, allowed 1 2 5            1 + 1, 2                     2
rest 2, allowed 2 5              2                            1
rest 2, allowed 5                                             0
```

Notice that the rest is the same three times, and the results are different. So the index belongs to the key. The picture of the two choices:

```mermaid title="The two choices for the pair (i, rest)"
flowchart LR
    P["pair i, rest"] -->|"finished with coins[i]"| Q["pair i + 1, rest"]
    P -->|"one more coins[i], if it fits"| R["pair i, rest - coins[i]"]
```

Every arrow makes the index larger or the rest smaller. So no pair can depend on itself.

#### Algorithm

1. Make a table `memo` with one row per index and one column per amount, filled with −1.
2. `remember(i, rest)`: if `rest` is 0, return 1. If no value is left, return 0.
3. If the result is stored, return it.
4. Otherwise add `remember(i + 1, rest)`, and `remember(i, rest - coins[i])` if the coin fits. Store and return the sum.

#### Why it is correct

The combinations for (i, rest) fall into two groups. Those without the value i are the combinations for (i + 1, rest). Those with at least one coin of the value i become, after one such coin is removed, exactly the combinations for (i, rest − coins[i]). The groups don't overlap and cover everything.

**The stored numbers can't overflow.** This is a nice property of this approach. Suppose the recursion asks for the pair (i, rest). Then it has already made some choices that use up amount − rest. Each combination for the pair completes these choices to a different combination for the whole amount. So no stored number is larger than the final answer, and that fits into an `int`.

#### Dry run

`amount = 5`, `coins = [1, 2, 5]`. This is the order in which the 15 pairs are finished.

| Pairs (i, rest) finished | Results | What happens |
|---|---|---|
| (2, 5), (2, 3), (2, 1) | 1, 0, 0 | only the 5 is allowed |
| (1, 1), (1, 3), (1, 5) | 0, 0, 1 | 2 and 5: `(1, 5)` = `(2, 5)` + `(1, 3)` = 1 + 0 |
| (2, 4), (2, 2) | 0, 0 | only the 5, even rests |
| (1, 2), (1, 4) | 1, 1 | 2, and 2 + 2 |
| (0, 1) | 1 | `(1, 1)` is read: 0, plus 1 for the rest 0 |
| (0, 2) | 2 | `(1, 2)` is read: 1, plus `(0, 1)` = 1 |
| (0, 3) | 2 | `(1, 3)` is read: 0, plus `(0, 2)` = 2 |
| (0, 4) | 3 | 1 + 2 |
| (0, 5) | 4 | 1 + 3 |

It returns 4, after 26 calls. For this tiny case that is more than the 13 calls of Approach 1. For the six coins above and the amount 1000, it is 11,816 calls instead of 379,875,221.

#### Java code

```java title="Approach 2: remember each pair (only for small amounts in the browser)"
import java.util.Arrays;

class Solution {
    private static final int UNKNOWN = -1;

    public int change(int amount, int[] coins) {
        int[][] memo = new int[coins.length][amount + 1];
        for (int[] row : memo) Arrays.fill(row, UNKNOWN);
        return remember(0, amount, coins, memo);
    }

    /** Combinations with the sum rest that use only the kinds from index i on. */
    private static int remember(int i, int rest, int[] coins, int[][] memo) {
        if (rest == 0) return 1;                            // one combination is complete
        if (i == coins.length) return 0;                    // something is left, but no kind
        if (memo[i][rest] != UNKNOWN) return memo[i][rest];
        int found = remember(i + 1, rest, coins, memo);     // finished with kind i
        if (coins[i] <= rest) {
            found += remember(i, rest - coins[i], coins, memo);     // one more coin of kind i
        }
        memo[i][rest] = found;
        return found;
    }
}
```

#### Time complexity

**O(n · amount)**, where n is the number of values. Each pair is worked out once with two calls. For the largest input that means at most 1.5 million pairs and about 3 million calls.

#### Space complexity

**O(n · amount)** for the table: 300 · 5001 `int` values are about 6 MB. The call stack is up to **amount + n** calls deep: up to 5,300 for the largest input. I tried this depth with JDK 17 and default settings on my laptop, and it worked in all of 12 runs. The available stack depends on the JVM and its settings, and in a browser it is smaller.

#### The bridge to the next approach

> "Each pair reads a pair with a larger index, or the same index and a smaller rest. So I know an order in which everything is ready: indexes from the last to the first, and in each row the amounts from 0 upwards. Then I need no recursion and no mark for unknown."

### Approach 3: A table with two dimensions

#### What I say out loud

> "`ways[i][s]` is the number of combinations for the amount s with the values from index i on. The row n stands for 'no value left': 1 for the amount 0, and 0 for all others. Then I fill the rows from the bottom to the top. Each entry is the one below it, plus the one that's coins[i] places to the left in the same row."

#### Intuition

The complete table for the amount 5. Every entry has at most two sources.

```text
                     s =  0   1   2   3   4   5
row 0   1 2 5 allowed     1   1   2   2   3   4   <- answer
row 1     2 5 allowed     1   0   1   0   1   1
row 2       5 allowed     1   0   0   0   0   1
row 3    none allowed     1   0   0   0   0   0

ways[0][5] = ways[1][5] + ways[0][4] = 1 + 3 = 4
             below        1 to the left
```

Notice the first column: it is 1 in every row. Whatever values are allowed, the amount 0 has one combination, the empty one. Read a row as a complete answer sheet: row 1 answers all amounts for the values 2 and 5.

The three lines with the rest 2 from Approach 2 are the column s = 2, from top to bottom: 2, 1, 0.

#### Algorithm

1. Make a table with n + 1 rows and amount + 1 columns. Set `ways[n][0] = 1`.
2. For i from n − 1 down to 0, and for s from 0 to amount: set `ways[i][s] = ways[i + 1][s]`. If `coins[i] <= s`, add `ways[i][s - coins[i]]`.
3. Return `ways[0][amount]`.

#### Why it is correct

It is the rule from Approach 2, in an order in which both sources are final. The row below was filled before, and in the same row the smaller amounts come first. The loop fills the column 0 by the same rule: no coin fits, so the 1 is copied from the row below.

One thing is different from Approach 2. The table contains *all* pairs, also those that the recursion never asks for. For those, the argument about the size of the numbers doesn't hold. More about this in the next approach.

#### Dry run

`amount = 5`, `coins = [1, 2, 5]`. Below + left = result. A dash means that the coin doesn't fit.

| i | Coin | s = 0 | s = 1 | s = 2 | s = 3 | s = 4 | s = 5 |
|---|---|---|---|---|---|---|---|
| 2 | 5 | 1 + – = 1 | 0 + – = 0 | 0 + – = 0 | 0 + – = 0 | 0 + – = 0 | 0 + 1 = 1 |
| 1 | 2 | 1 + – = 1 | 0 + – = 0 | 0 + 1 = 1 | 0 + 0 = 0 | 0 + 1 = 1 | 1 + 0 = 1 |
| 0 | 1 | 1 + – = 1 | 0 + 1 = 1 | 1 + 1 = 2 | 0 + 2 = 2 | 1 + 2 = 3 | 1 + 3 = 4 |

It returns 4.

#### Java code

```java title="Approach 3: a table with two dimensions"
class Solution {
    public int change(int amount, int[] coins) {
        int n = coins.length;
        int[][] ways = new int[n + 1][amount + 1];          // row i: kinds i to n - 1 are allowed
        ways[n][0] = 1;                                     // no kind: only the amount 0 works
        for (int i = n - 1; i >= 0; i--) {
            for (int s = 0; s <= amount; s++) {
                ways[i][s] = ways[i + 1][s];                // no coin of kind i
                if (coins[i] <= s) {
                    ways[i][s] += ways[i][s - coins[i]];    // at least one coin of kind i
                }
            }
        }
        return ways[0][amount];
    }
}
```

#### Time complexity

**O(n · amount)**: 300 · 5001 is about 1.5 million entries, with constant work each.

#### Space complexity

**O(n · amount)**: 301 · 5001 `int` values, about 6 MB. There is no recursion.

#### The bridge to the next approach

> "Which rows do I read? Only the row below and the present one. And from the row below I read only the place straight below. So I can keep one row and write over it. Before I write, the place holds the value from the row below. That's `ways[i + 1][s]`, exactly what I want to add to."

### Approach 4: One row (recommended)

#### What I say out loud

> "One array `ways` for all amounts. For each coin value c, I go from s = c to the amount and add `ways[s - c]` to `ways[s]`. The old content of `ways[s]` is the entry from the row below. `ways[s - c]` was already updated for this coin, so it's the entry from the present row."

#### Intuition

The rows of the table appear one after the other in the same array. This time I go through the list from the front. The order of the values changes the rows in between, but not the last one, because the last one allows all values.

```text
s                  0   1   2   3   4   5
start              1   0   0   0   0   0
after coin 1       1   1   1   1   1   1
after coin 2       1   1   2   2   3   3
after coin 5       1   1   2   2   3   4
```

Notice that entries only change from s = c on. The coin 5 touches a single place.

**What about large numbers?** The promise "fits into 32 bits" is only about `ways[amount]`. Take the 299 even values 2, 4, …, 598 and the value 4999, with the amount 4999. The only combination is the single coin 4999: the evens can't make an odd amount, and nothing fits next to the 4999. So the answer is 1. But the table also works out the even amounts. The entry for 4998 is a number with 52 digits.

So the `int` additions overflow. Is the answer wrong then? No. In Java, `int` addition wraps around in a defined way: it gives the right result apart from a multiple of 2^32. Adding such results keeps this property. So in the end, `ways[amount]` differs from the true answer by a multiple of 2^32. Both lie in the range of an `int`, so they are equal. The program returns 1. [[nc-combination-sum-iv|Combination Sum IV]] looks at this argument more closely.

#### Algorithm

1. Make `ways` with the places 0 to amount, and set `ways[0] = 1`.
2. For each coin value c, and for s from c up to amount: add `ways[s - c]` to `ways[s]`.
3. Return `ways[amount]`.

#### Why it is correct

**Invariant:** after some coin values have been handled, `ways[s]` is the number of combinations for s that use only these values (up to a multiple of 2^32).

- At the start no value is allowed, and only the amount 0 has a combination.
- In the step for c, a combination for s either has no c, and is counted in the old `ways[s]`. Or it has at least one. Without this coin, it is a combination for s − c in which c is still allowed, and it is counted in `ways[s - c]`, which was updated a moment before.
- After the last value, all values are allowed.

**The 20-second version to say to the interviewer:**

> "I allow the coin values one after the other. For a new value c, the combinations for s are those without c, which I already have, plus those with at least one c. Take one c away, and they are the combinations for s minus c. The array holds both numbers at the right moment, if I go upwards. A value never comes back after its turn, so the order is fixed and nothing is counted twice."

#### Dry run

`amount = 5`, `coins = [1, 2, 5]`.

| Coin c | s | `ways[s]` before | `ways[s - c]` | `ways[s]` after |
|---|---|---|---|---|
| 1 | 1, 2, 3, 4, 5 | 0 | 1 | 1 |
| 2 | 2 | 1 | `ways[0]` = 1 | 2 |
| 2 | 3 | 1 | `ways[1]` = 1 | 2 |
| 2 | 4 | 1 | `ways[2]` = 2 | 3 |
| 2 | 5 | 1 | `ways[3]` = 2 | 3 |
| 5 | 5 | 3 | `ways[0]` = 1 | 4 |

It returns 4.

#### Java code

```java title="Approach 4: one row (recommended)"
class Solution {
    public int change(int amount, int[] coins) {
        int[] ways = new int[amount + 1];                   // with the kinds handled so far
        ways[0] = 1;                                        // the empty combination
        for (int c : coins) {                               // kinds outside: no order
            for (int s = c; s <= amount; s++) {             // upwards: c may be used again
                ways[s] += ways[s - c];                     // may wrap around; see the text
            }
        }
        return ways[amount];
    }
}
```

#### Time complexity

**O(n · amount)**, more exactly the sum of amount − c + 1 over all values c ≤ amount. For the values 1 to 300 and the amount 5000 that is 1,455,150 additions. At a rough 10^8 simple steps per second, this is a few hundredths of a second.

#### Space complexity

**O(amount)**: 5,001 `int` values, about 20 KB.

## 5. Comparison table

n = the number of coin values. No approach depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Build every combination | at least the number of combinations | at least the number of combinations | O(amount) call stack |
| 2. Remember each pair | O(n · amount) | O(n · amount) | O(n · amount) table, calls up to amount + n deep |
| 3. Table with two dimensions | O(n · amount) | O(n · amount) | O(n · amount) |
| 4. One row | O(n · amount) | O(n · amount) | O(amount) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Build every combination | Easy to believe; can print the combinations | Too slow for large answers | If the combinations themselves are wanted |
| 2. Remember each pair | Only the needed pairs; its numbers never exceed the answer | Deep recursion, 6 MB | If you find recursion easier to derive |
| 3. Table with two dimensions | Every number has a clear meaning and can be checked | Stores rows that are never read again | To explain Approach 4, or to walk back through the choices |
| 4. One row | Four lines, 20 KB | The two meanings of `ways[s]` are hidden | The answer in an interview |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 4. If you are not sure of it, write Approach 3 first. It has the same time complexity, and the step to one row takes two minutes.

**Is it optimal?** 1.5 million additions are far below any limit. I don't claim that it is the best possible in theory, but there is no reason to look for more here.

**When another one is better in practice:** Approach 2, in a language where overflow is an error or undefined, such as signed integers in C++. Its numbers stay below the answer. Approach 3, if you have to show how a particular combination comes about.

**Where to stop:** after Approach 4 and the remark about the size of the entries.

## 7. Interview script: code it and test it

### What I say while coding

> "`ways[s]` is the number of combinations for s with the values handled so far."

> "`ways[0] = 1` is the empty combination. For the amount 0 this is also the answer."

> "The coin values are the outer loop. The other way round, I would count 1 + 2 and 2 + 1 separately."

> "The inner loop starts at c. If c is larger than the amount, it doesn't run at all."

> "This addition can overflow for entries that don't matter for the answer. In Java that's harmless, because `int` wraps around, and the final answer is promised to fit. I'd write a comment about it."

### Testing out loud

**A normal case, `amount = 5`, `coins = [1, 2, 5]`:** after the coin 1 all entries are 1. The 2 makes 1 1 2 2 3 3. The 5 adds one to the last place. It returns 4. Correct.

**The amount 0, `coins = [7]`:** the array has one place with a 1. The loop from 7 to 0 doesn't run. It returns 1. Correct.

**No combination, `amount = 3`, `coins = [2]`:** `ways[2]` becomes 1. `ways[3]` adds `ways[1]` = 0. It returns 0. Correct.

**Every coin too large, `amount = 4`, `coins = [5, 9]`:** no loop runs. It returns 0. Correct.

**Unsorted, `amount = 5`, `coins = [5, 1, 2]`:** after the 5 the row is 1 0 0 0 0 1, after the 1 it is 1 1 1 1 1 2, after the 2 it is 1 1 2 2 3 4. It returns 4. Correct.

**Huge entries, 299 even values and 4999, `amount = 4999`:** `ways[4998]` ends as 991761557, which is not the true number. But an odd amount never reads an even one here, except `ways[0]` for the coin 4999. It returns 1. Correct.

**The largest table, 300 values and the amount 5000:** with the value 1 and the values from 4701 to 4999, each large value can appear at most once, and the rest is filled with ones. That's 299 combinations, plus one with only ones. It returns 300. Correct.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | Order, the amount 0, what is promised about the size |
| Search | 6 min | Fixed order of the coins, first allowed index |
| The pair | 6 min | Why the rest alone is not enough |
| Table | 8 min | Draw the rows for 1, 2, 5 |
| One row and code | 7 min | What is overwritten, and when |
| Test | 5 min | 0, no combination, unsorted |
| Challenges and follow-ups | 8 min | Overflow, amount 0, limited coins |
| Reserve | 2 min | |

**Where the time should go:** into the pair. If you can say why one number is not enough as a key, the table follows.

**If you get stuck:**

1. Write the search that lists all combinations. It is short, and it shows the two arguments.
2. If your table gives 9 instead of 4 for the first example, you count sequences.
3. If you can't see how one row works, fill the big table and cross out each row as soon as it isn't read any more.

## 9. Interviewer challenges

### About the smaller questions

#### Why does your state need two numbers? In Coin Change, one is enough.

**What they are testing:** whether you can choose a state, and not only copy one.

**How to reason:** look for two situations with the same rest but different answers.

**What I say:** "In [[nc-coin-change|Coin Change]], I want the fewest coins. For a given rest, that number is the same, whatever I took before. Here I have made a rule for myself: never go back to an earlier value. So what I may still do depends on where I am in the list. With the rest 2, I have two combinations if 1 is still allowed, and one if it isn't. The index has to be in the state."

**Nuance:** the solution with one row still has both numbers. The amount is the index of the array, and the position in the list is the *time*: how far the outer loop has come.

#### Why does the amount 0 give 1 and not 0?

**What they are testing:** whether the base case has a reason.

**How to reason:** go back to the definition of a combination. Then check what would happen in the table.

**What I say:** "A combination says how many coins of each value I take. Zero of each is a valid choice with the sum 0. The table also needs it: the single coin 5 for the amount 5 is counted by reading `ways[0]`. If it were 0, every entry would stay 0."

**Nuance:** the statement's examples don't contain this case, only the constraint 0 ≤ amount does. So it's worth asking. For the fewest coins, the amount 0 gives 0, since the empty combination has no coins.

### About the numbers

#### Would a `long` solve the overflow in your table?

**What they are testing:** whether you estimate sizes instead of guessing.

**How to reason:** how large do the entries really get?

**What I say:** "No. In my example with the even values, one entry has 52 digits. A `long` has room for 18 to 19. It overflows as well, only later: in this example, the first entry that doesn't fit is at the amount 812, instead of 244 for an `int`. What saves me is not the size of the type but the arithmetic: wrapping around keeps the value right up to a multiple of 2^32, and the answer itself is promised to be in range."

**Nuance:** with `Math.addExact`, this input throws an `ArithmeticException`, although the final answer is 1. Such a check is usually good practice, but here it would reject valid input.

#### Is the recursion with memory worse, because it's recursive?

**What they are testing:** a fair comparison.

**How to reason:** compare time, memory, depth, and the set of pairs that are worked out.

**What I say:** "It has the same time complexity. It needs 6 MB instead of 20 KB, and a call stack of up to 5,300 calls. On the other hand, it only works out pairs that can really come up. With the 299 even values and the amount 4999, it stores 750,000 of 1.5 million pairs, and none of its numbers can overflow."

**Nuance:** the order of the list matters for this version. With 300 values from 1 to 4999 and the amount 5000, I counted 1,500,000 stored pairs with the 1 at the front, and 50,149 with the 1 at the end.

## 10. Follow-up questions the interviewer might ask

**"Now the order counts: 1 + 2 and 2 + 1 are different."**
Then the rule "never go back" disappears, and the amount alone is the state. Loop over the amounts outside and the values inside. O(n · amount) time, O(amount) space: [[nc-combination-sum-iv|Combination Sum IV]].

**"How many combinations are there for all amounts up to the limit together?"**
The table already contains one entry per amount. Add up the row at the end, with a type that is large enough. O(n · amount) time, O(amount) space.

**"There are only a few coins of each value."**
With at most m coins of one value, use the table with two rows. Take the entry below, add the entry to the left in the same row, and subtract the combinations that would now have m + 1 coins: `below[s - (m + 1) * c]`. O(n · amount) time, O(amount) space.

**"Return the k-th combination in the order of the search."**
Fill the table of Approach 3 with exact numbers. Start at (0, amount). Compare k with the number of combinations that take one more coin of this value. If k is within it, take the coin, otherwise subtract the number and go to the next value. The walk has at most amount + n steps. O(n · amount) time and space.

**"The amount is up to 10^9, but the values are at most 10."**
A table over all amounts is too large. The counts follow a fixed rule that depends on a limited number of earlier entries, at most the sum of all values, which is 55 here. So the entry can be found with fast powers of a 55 × 55 matrix in O(d³ · log amount) time and O(d²) space, with d = 55. The result is then usually wanted modulo some number.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Using the rest alone as the key** in a search that has a first allowed index. The stored number then belongs to a different question. The rest 2 has 2, 1 or 0 combinations, depending on the index.
- **Starting every call at index 0.** The search then counts sequences: 9 instead of 4 for the first example (verified). The version with one row makes the same mistake if the loops are swapped.
- **Returning 0 for the amount 0.** An early `if (amount == 0) return 0` looks careful, but gives the wrong result.
- **Reading the promise about 32 bits as a promise about the whole table.**

### Implementation mistakes

> [!MISTAKE] Passing `i + 1` after taking a coin
> `search(i + 1, rest - coins[i])` allows every value only once. For `amount = 5`, `coins = [1, 2, 5]` the result is `1` instead of `4` (verified): only the single 5 is left. In the table, the same mistake is to read `ways[i + 1][s - coins[i]]`, one row too low, which also gives `1` (verified).

- **An array with `amount` places.** The amounts 0 to `amount` are one more. For the amount 0 the array would be empty.
- **Starting the inner loop at 0.** The index `s - c` gets negative.
- **Using 0 as the mark for "unknown".** Pairs without a combination are then worked out again and again.
- **`Math.addExact` in the table.** It throws an exception for valid input (verified with the 299 even values).

## 12. Pattern recognition

**The pattern:** dynamic programming over a pair "position in a list, rest of a budget". It is the counting version of the unbounded knapsack. The lessons [[a11-2d-dp|2D Dynamic Programming]] and [[a11-knapsack|Knapsack]] show the table and how it shrinks to one row.

**Signals in the problem statement:**

- "Number of combinations", and the order does not count.
- Unlimited copies of each value.
- The list and the budget are both small: their product is in the millions.

**Related problems in this list:**

- [[nc-combination-sum|Combination Sum]]: list the combinations. It is Approach 1 with a list.
- [[nc-combination-sum-iv|Combination Sum IV]]: the order counts, in spite of the name.
- [[nc-coin-change|Coin Change]]: the fewest coins, one number as the state.
- [[cses-coin-combinations-ii|Coin Combinations II]]: the same counting with sums up to a million.
- [[nc-target-sum|Target Sum]]: a pair as the state again, but every number is used exactly once.

**Takeaway:** write the search first and look at its arguments. They are the state. Then ask which entries are read, and how long they must be kept.

## 13. 60-second revision card

**Key insight:** the combinations for (values from i on, amount s) are those without `coins[i]`, plus those with one `coins[i]` removed.

**Invariant:** after some values, `ways[s]` counts the combinations for s that use only these values.

**Complexity:** O(n · amount) time, about 1.5 million steps. O(amount) space.

**Code skeleton:**

```java title="Coin Change II with one row" fragment="public int change(int amount, int[] coins)"
int[] ways = new int[amount + 1];
ways[0] = 1;
for (int c : coins) {
    for (int s = c; s <= amount; s++) ways[s] += ways[s - c];
}
return ways[amount];
```

**Main traps:**

- Values outside, amounts inside and upwards.
- `ways[0] = 1`, and the amount 0 returns 1.
- Entries can overflow although the answer fits. In Java, wrapping around is harmless here.

**What to say in one breath:** "I allow the coin values one by one. A combination for s has no coin c, or I take one c away and look at s minus c in the same row. Upwards, because c can be used again. The empty combination makes amount 0 equal to 1. That's n times amount steps with one array."
