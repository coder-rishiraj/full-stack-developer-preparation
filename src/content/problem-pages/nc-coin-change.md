---
problemId: nc-coin-change
title: Coin Change
source: neetcode
sourceUrl: https://leetcode.com/problems/coin-change/
difficulty: medium
patterns: [1d-dp, dynamic-programming, unbounded-knapsack, bfs, memoization]
relatedLessons: [a11-1d-dp, a11-memoization, a11-tabulation, a8-bfs, a9-pruning, a10-local-vs-global]
companies: []
timeToSolve: 30
---

## 1. Problem restatement

You get a list of coin values and an amount of money. Every value is available as often as you like. Return the smallest number of coins with exactly this amount. If no choice of coins gives the amount, return -1.

**Example 1** (a LeetCode example)

- Input: `coins = [1, 2, 5]`, `amount = 11`
- Output: `3`
- Why: 5 + 5 + 1.

**Example 2** (a LeetCode example)

- Input: `coins = [2]`, `amount = 3`
- Output: `-1`
- Why: twos only give even amounts.

**Example 3** (a LeetCode example)

- Input: `coins = [1]`, `amount = 0`
- Output: `0`
- Why: to pay nothing, you need no coin.

**What the problem statement guarantees**

- 1 ≤ coins.length ≤ 12.
- 1 ≤ coins[i] ≤ 2^31 − 1.
- 0 ≤ amount ≤ 10^4.

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. The idea is one thing. The limits of this version contain two traps, and it is worth finding them before you write code.

**How to practise**

1. Set a timer for 30 minutes and talk out loud.
2. Solve `[1, 4, 5]` with the amount 8 by hand. Is your first idea the best payment?
3. Read the constraints again. What is unusual about the range of the coin values, compared with the amount?
4. Write a solution, and estimate its steps for 12 coins and the amount 10,000.
5. Test it with `[1, 2147483647]` and the amount 2, and with the amount 0.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Suppose you put down one coin. What is the question for the money that is left?

> [!HINT] Hint 2: the kind of tool you need
> The money that is left is a number between 0 and the amount. Find the best result for each of these numbers once. For the traps: decide where in your code a coin value is added to something.

> [!HINT] Hint 3: almost the whole plan
> Use an array with one entry per amount from 0 upwards. The entry for 0 is 0. For each larger amount s, try every coin c ≤ s, and take the smallest entry for s − c, plus 1. As a mark for "impossible", use the amount plus 1. Compare and subtract, but never add a coin value to a sum.

**Check yourself before revealing the walkthrough**

- [ ] `[1, 4, 5]` with the amount 8 gives 2, not 4
- [ ] `[2]` with the amount 3 gives -1
- [ ] `[1, 2147483647]` with the amount 2 gives 2, without an exception
- [ ] The amount 0 gives 0 for every list
- [ ] I can say why "amount + 1" is a good mark for impossible, and "amount" is not

## 3. Interview script: understand the problem (≈3 min)

**Me:** I want the fewest coins for an amount, with an unlimited supply of each value. If it's impossible, I return −1. What about the amount 0?

**Interviewer:** The third example has it: 0 coins.

**Me:** Good, so 0 and −1 mean different things: "nothing to pay" and "can't be paid". Can the list contain values larger than the amount?

**Interviewer:** Look at the constraints.

**Me:** The amount is at most 10,000, but a coin can be worth up to 2^31 − 1. That's the largest `int` there is. So two things are dangerous: using a coin value as an array index, and adding anything to it. Even plus 1 would overflow. Such a coin is useless for the payment, but it must not break my code.

**Interviewer:** How would you start?

**Me:** With the everyday way to pay: the largest coin first. Let me check it with a small list.

```text
coins 1 4 5, amount 8
  largest coin first     5 + 1 + 1 + 1      4 coins
  better                 4 + 4              2 coins
```

**Me:** So this rule is wrong in general. Taking the 5 leaves 3, and 3 is expensive. I'll have to compare the choices.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| amount ≤ 10^4 | One entry per amount is a small array: 10,001 `int` values, about 40 KB. |
| At most 12 coins | Amounts times coins is at most 120,000. Speed is no concern. |
| coins[i] ≤ 2^31 − 1 | `s + coin` can overflow, and `array[coin]` can be out of bounds. I compare first, and I subtract. |
| coins[i] ≥ 1 | Every coin makes the rest smaller. |
| amount can be 0 | The answer is then 0, and an array for the amounts has only one place. |

The statement does not promise that the values are different or sorted.

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| The amount 0 needs 0 coins | It is the base case, not an error. |
| The amount must be hit exactly | "Impossible" needs its own mark inside the calculation. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| Equal values may appear twice in the list | They would only repeat a choice. A minimum doesn't mind. |
| I may not change the given list | If I sort, I sort a copy. |

### Edge cases I will keep in mind

- The amount is 0: `[1]`, 0 gives 0.
- Impossible: `[2]`, 3 gives -1.
- A coin with the largest possible value: `[1, 2147483647]`, 2 gives 2.
- All coins are too large: `[2147483647]`, 5 gives -1.
- Largest first is not the best: `[1, 4, 5]`, 8 gives 2.
- Largest first gets stuck: `[186, 419, 83, 408]`, 6249 gives 20.
- The largest answer: `[1]`, 10,000 gives 10000.

## 4. Think out loud: from first idea to best solution

> "I try every coin and solve the rest, first as a recursion. The rests repeat, so I store them, including the impossible ones. Then a loop fills the array without recursion, and that's my answer. After that I know two other ways to look at it: as a search level by level that stops at the first hit, and as 'largest coin first' with a way back. The second one is often very fast and sometimes hopelessly slow, and I want to be able to say when."

The method of storing the results is **dynamic programming**. [[cses-minimizing-coins|Minimizing Coins]] is the same task with sums up to a million, and it explains the choice of an "infinity" in detail. On this page the numbers are small, and the questions are different: huge coins, the amount 0, and what other approaches can and can't do.

### Approach 1: Try every coin (too slow)

#### What I say out loud

> "fewest(rest) is the smallest number of coins for `rest`, or −1 if it's impossible. For 0 it's 0. Otherwise I try each coin that is not larger than the rest, and ask for the rest without it. If that's impossible, this coin leads nowhere, and I skip it. From the others I take the smallest result, plus 1."

#### Intuition

All calls for the amount 5 with the coins 1, 4, 5. An arrow is a coin.

```mermaid title="All calls of fewest(5) with the coins 1, 4, 5"
flowchart TD
    A["fewest(5) = 1"] -->|1| B["fewest(4) = 1"]
    A -->|4| C["fewest(1) = 1, again"]
    A -->|5| D["fewest(0) = 0"]
    B -->|1| E["fewest(3) = 3"]
    B -->|4| F["fewest(0) = 0"]
    E -->|1| G["fewest(2) = 2"]
    G -->|1| H["fewest(1) = 1"]
    H -->|1| I["fewest(0) = 0"]
    C -->|1| J["fewest(0) = 0"]
```

Notice that the best payment is the shortest way from the top to a box `fewest(0)`. Here it is the direct arrow with the 5. The recursion walks all ways to find that out.

#### Algorithm

1. If `rest` is 0, return 0.
2. For each coin c ≤ `rest`, ask `fewest(rest - c)`. Skip it if the result is −1.
3. Return the smallest result plus 1, or −1 if there was none.

#### Why it is correct

- **All cases are tried:** a payment for a positive rest contains some coin c of the list, with c ≤ rest. Take it away, and the others pay rest − c.
- **The rest must be paid in the best way:** otherwise I could replace it by a better payment, and the whole would get better too.
- **−1 never enters the calculation:** it is checked before the comparison. If I compared it directly, −1 would look like a very good result.
- **Huge coins do no harm:** `c > rest` is a comparison. Nothing is added to c.

#### Dry run

`coins = [1, 4, 5]`, `amount = 8`. This is the loop of the first call.

| Coin c | Call | Returns | Calls made for it | `best` after |
|---|---|---|---|---|
| 1 | `fewest(7)` | 3 | 24 | 4 |
| 4 | `fewest(4)` | 1 | 6 | 2 |
| 5 | `fewest(3)` | 3 | 4 | 2 |

With the first call there are 35 calls. It returns 2.

#### Java code

```java title="Approach 1: try every coin (only for small amounts)"
class Solution {
    private static final int IMPOSSIBLE = -1;

    public int coinChange(int[] coins, int amount) {
        return fewest(amount, coins);
    }

    /** The fewest coins for rest, or IMPOSSIBLE. */
    private static int fewest(int rest, int[] coins) {
        if (rest == 0) return 0;
        int best = IMPOSSIBLE;
        for (int c : coins) {
            if (c > rest) continue;                         // also skips coins near 2^31 - 1
            int others = fewest(rest - c, coins);
            if (others == IMPOSSIBLE) continue;             // this coin leads nowhere
            if (best == IMPOSSIBLE || others + 1 < best) best = others + 1;
        }
        return best;
    }
}
```

#### Time complexity

**Exponential in the amount** for small coins. For `[1, 4, 5]`, I counted 4,522 calls for the amount 20, 255,904 for 30, 14,473,707 for 40 and 818,598,723 for 50. Ten more in the amount mean more than 50 times as many calls.

#### Space complexity

**O(amount)** for the call stack, if there is a coin of value 1.

#### The bridge to the next approach

> "For the amount 50 there are 51 possible rests. The result for a rest is always the same. So I store it. I have to store three kinds of information: a number of coins, 'impossible', and 'not worked out yet'."

### Approach 2: Remember each rest

#### What I say out loud

> "I add an array `memo`. −1 already means impossible. For 'not worked out yet' I take 0, because a positive rest needs at least one coin, so 0 is never a result there. That's also what Java puts into a new array."

#### Intuition

This is **[[a11-memoization|memoization]]**. The three meanings must not be mixed up:

```text
memo[rest] =  0      nobody has asked yet
memo[rest] = -1      asked before: impossible
memo[rest] =  3      asked before: three coins
```

A common mistake is to use −1 for both of the first two meanings. The answers stay right, but impossible rests are searched again and again. With the coins 2, 4, 6 and the amount 61, I counted 117,897,840 calls when impossible rests are not remembered, and 88 when they are.

#### Algorithm

1. Make `memo` with the places 0 to `amount`, all 0.
2. `remember(rest)`: return 0 for the rest 0. If `memo[rest]` is not 0, return it.
3. Otherwise try all coins as in Approach 1. Store the result, even if it is −1, and return it.

#### Why it is correct

It is Approach 1 with stored results. The fewest coins for a rest depend only on the rest and on the list, not on the coins taken before. The amount 0 is answered before the array is read, so an array with one place is enough for it.

#### Dry run

`coins = [1, 4, 5]`, `amount = 8`.

| Finished rest | Results for rest − 1, rest − 4, rest − 5 | Stored | Calls so far |
|---|---|---|---|
| 1 | 0 | 1 | 9 |
| 2 | 1 | 2 | 9 |
| 3 | 2 | 3 | 9 |
| 4 | 3, 0 | 1 | 10 |
| 5 | 1, **1 read**, 0 | 1 | 12 |
| 6 | 1, **2 read**, **1 read** | 2 | 14 |
| 7 | 2, **3 read**, **2 read** | 3 | 16 |
| 8 | 3, **1 read**, **3 read** | 2 | 18 |

It returns 2, after 18 calls instead of 35.

#### Java code

```java title="Approach 2: remember each rest (only for small amounts in the browser)"
class Solution {
    private static final int IMPOSSIBLE = -1;               // 0 means "not worked out yet"

    public int coinChange(int[] coins, int amount) {
        return remember(amount, coins, new int[amount + 1]);
    }

    /** The fewest coins for rest, or IMPOSSIBLE. */
    private static int remember(int rest, int[] coins, int[] memo) {
        if (rest == 0) return 0;
        if (memo[rest] != 0) return memo[rest];
        int best = IMPOSSIBLE;
        for (int c : coins) {
            if (c > rest) continue;                         // also skips coins near 2^31 - 1
            int others = remember(rest - c, coins, memo);
            if (others == IMPOSSIBLE) continue;
            if (best == IMPOSSIBLE || others + 1 < best) best = others + 1;
        }
        memo[rest] = best;
        return best;
    }
}
```

#### Time complexity

**O(n · amount)**, where n is the number of coins. Each rest is worked out once, with at most 12 steps. That is at most 120,000 steps.

#### Space complexity

**O(amount)** for the array and for the call stack. With a coin of value 1 and the amount 10,000, the recursion is 10,001 calls deep. I tried it with JDK 17 and default settings on my laptop: 10,000 and 15,000 worked in all six runs, 20,000 failed in all six. So the largest legal input works here, but the distance to the limit is small, and the limit depends on the JVM and its settings.

#### The bridge to the next approach

> "The depth makes me nervous. And I don't need it: the rests are finished in the order 1, 2, 3, up to 8. A loop from small to large amounts does the same without a call stack, and I also get rid of the mark for 'not worked out yet'."

### Approach 3: A table from small to large amounts (recommended)

#### What I say out loud

> "`fewest[s]` is the smallest number of coins for the amount s. For 0 it's 0. For each s, I try every coin c ≤ s and take the smallest `fewest[s - c] + 1`. As the mark for impossible I use `amount + 1`: a real payment has at most `amount` coins, so this number is never a real result, and it loses every comparison against one."

#### Intuition

This is **[[a11-tabulation|tabulation]]**. For the coins 1, 4, 5 and the amount 8, three entries are read:

```text
s            0   1   2   3   4   5   6   7   8
fewest[s]    0   1   2   3   1   1   2   3   ?
                         ^   ^           ^
                         |   8 - 4       8 - 1
                         8 - 5

fewest[8] = 1 + min(3, 1, 3) = 2
```

Notice that greedy would go to the entry for 3, since it is the smallest rest. But the value there is 3. The entry for 4 is a larger rest with a smaller value.

And this is where a coin of value 2^31 − 1 can do damage. There are two ways to write the same rule:

```text
from s back to s - c       c <= s  is a comparison      safe
from s forward to s + c    s + c   can overflow         1 + 2147483647
                                                        = -2147483648
```

The negative number passes the test `s + c <= amount`, and then it is used as an index. So I look back and subtract.

#### Algorithm

1. Set `impossible = amount + 1`. Make `fewest` with the places 0 to `amount`. `fewest[0]` is 0.
2. For s from 1 to `amount`: start with `best = impossible`. For each coin c ≤ s, take the smaller one of `best` and `fewest[s - c] + 1`. Store `best`.
3. Return `fewest[amount]`, or −1 if it is `impossible`.

#### Why it is correct

**Invariant:** when the loop comes to s, every entry below s holds the smallest number of coins for its amount, or `impossible`.

- For a payable s, some coin c is part of a best payment, and the other coins are a best payment for s − c. The loop tries this c. Every candidate below `impossible` belongs to a real payment, so `best` can't be too small.
- For an s that can't be paid, no s − c can be paid either. All candidates are `impossible + 1`, and `best` keeps the value `impossible`.
- `impossible + 1` is at most 10,002, so nothing overflows.
- For the amount 0 the loop does not run, and `fewest[0]` = 0 is returned. It is different from `impossible`, which is 1 then.

**The 20-second version to say to the interviewer:**

> "Some coin c is in the best payment for s, and the rest is a best payment for s minus c, which I already know, because I go from small to large. So I take the best rest plus one. Impossible amounts hold amount plus one, which is more than any real answer. I only compare and subtract coin values, so coins near the largest int are harmless."

#### Dry run

`coins = [1, 4, 5]`, `amount = 8`, so `impossible` is 9.

| s | c = 1 | c = 4 | c = 5 | `fewest[s]` | Best payment |
|---|---|---|---|---|---|
| 0 | | | | 0 | |
| 1 | 0 + 1 | – | – | 1 | 1 |
| 2 | 1 + 1 | – | – | 2 | 1 + 1 |
| 3 | 2 + 1 | – | – | 3 | 1 + 1 + 1 |
| 4 | 3 + 1 | 0 + 1 | – | 1 | 4 |
| 5 | 1 + 1 | 1 + 1 | 0 + 1 | 1 | 5 |
| 6 | 1 + 1 | 2 + 1 | 1 + 1 | 2 | 5 + 1 |
| 7 | 2 + 1 | 3 + 1 | 2 + 1 | 3 | 5 + 1 + 1 |
| 8 | 3 + 1 | 1 + 1 | 3 + 1 | 2 | 4 + 4 |

It returns 2.

#### Java code

```java title="Approach 3: a table from small to large amounts (recommended)"
class Solution {
    public int coinChange(int[] coins, int amount) {
        int impossible = amount + 1;                        // no payment needs that many coins
        int[] fewest = new int[amount + 1];                 // fewest[0] = 0: no coin
        for (int s = 1; s <= amount; s++) {
            int best = impossible;
            for (int c : coins) {
                if (c <= s) best = Math.min(best, fewest[s - c] + 1);   // subtract, never add
            }
            fewest[s] = best;
        }
        return fewest[amount] == impossible ? -1 : fewest[amount];
    }
}
```

#### Time complexity

**O(n · amount)**: at most 12 · 10,000 = 120,000 rounds with constant work. At a rough 10^8 simple steps per second, that is about a millisecond.

#### Space complexity

**O(amount)**: 10,001 `int` values, about 40 KB. There is no recursion.

#### The bridge to the next approach

> "This is my answer. But the table always works out every amount. If the answer is 2 coins, I'd like to notice that earlier. Suppose I start at the amount and look at everything I can reach with one coin, then with two coins, and stop as soon as I see 0. That's a different order for the same work."

### Alternative: Search level by level

#### What I say out loud

> "I think of the rests as places. Each coin is a step from a rest to a smaller one. The fewest coins are the shortest way from the amount to 0, and breadth-first search finds shortest ways. Round 1 has all rests after one coin, round 2 after two coins, and so on."

#### Intuition

**[[a8-bfs|Breadth-first search]]** visits all places at distance 1, then all at distance 2, and so on. The first round that reaches 0 is the answer.

```text
coins 1 4 5
round 0     8
round 1     7   4   3        one coin
round 2     6   2   0        two coins: found, by 8 -> 4 -> 0
```

Notice that the rests in one round can be far apart. The search does not prefer small rests, as greedy does. It prefers few coins.

If no new rest appears any more and 0 was never reached, the amount is impossible. There is no need for a special number that means "impossible".

#### Algorithm

1. If the amount is 0, return 0.
2. Put the amount into a queue. Mark rests as seen when they are added.
3. In each round, take out all rests that are in the queue. For each coin c: if c equals the rest, return the number of the round. If c is smaller and the new rest has not been seen, add it.
4. If the queue is empty, return −1.

#### Why it is correct

In round k, the queue holds the rests that can be reached with k − 1 coins, but not with fewer. So the first round in which a coin finishes the payment uses the smallest number of coins. A rest that was seen before was reached with at most as many coins, so skipping it loses nothing. Every rest enters the queue at most once, so the search ends.

#### Dry run

`coins = [1, 4, 5]`, `amount = 8`.

| `used` | Rest taken out | What the coins do | Queue after |
|---|---|---|---|
| 1 | 8 | 7, 4 and 3 are new | 7, 4, 3 |
| 2 | 7 | 6 and 2 are new, 3 was seen | 4, 3, 6, 2 |
| 2 | 4 | coin 1: 3 was seen. Coin 4 equals the rest | return 2 |

#### Java code

```java title="Alternative: search level by level"
import java.util.ArrayDeque;
import java.util.Queue;

class Solution {
    public int coinChange(int[] coins, int amount) {
        if (amount == 0) return 0;
        boolean[] seen = new boolean[amount + 1];
        Queue<Integer> queue = new ArrayDeque<>();
        queue.add(amount);
        for (int used = 1; !queue.isEmpty(); used++) {      // used = coins after this round
            for (int left = queue.size(); left > 0; left--) {
                int rest = queue.remove();
                for (int c : coins) {
                    if (c == rest) return used;
                    if (c < rest && !seen[rest - c]) {
                        seen[rest - c] = true;
                        queue.add(rest - c);
                    }
                }
            }
        }
        return -1;                                          // no new rest: nothing leads to 0
    }
}
```

#### Time complexity

**O(n · amount)** in the worst case, the same as for the table, because each rest is taken out at most once.

How much is saved depends on the input. I counted how often the program looks at a coin. For `[5000, 9999, 1]` and the amount 10,000, it was 4 times, against 30,000 rounds in the table. For `[186, 419, 83, 408]` and 6,249 it was 16,212 against 24,996. For `[1, 2, 5]` and 10,000 it was 29,982 against 30,000.

#### Space complexity

**O(amount)** for the marks and the queue.

#### The bridge to the next approach

> "Both methods treat all coins alike. But in practice I'd still like to start with the large coins, since good payments often use many of them. Greedy failed because it never went back. What if I go back, but give up a branch as soon as it can't beat the best payment found so far?"

### Alternative: Largest coin first, with a way back

#### What I say out loud

> "I sort a copy of the coins. For the largest coin, I try as many as possible, then one fewer, and so on. For each of these numbers I solve the rest with the smaller coins. As soon as I have some payment, I have a limit. The rest needs at least rest divided by the next coin, rounded up. If the coins used so far plus this number are not below the limit, I stop, because using even fewer large coins only needs more coins in total."

#### Intuition

Cutting off branches that can't improve the best result is called **[[a9-pruning|pruning]]**, or branch and bound. For `[1, 4, 5]` and the amount 8:

```text
5: take 1, rest 3
   4: take 0, rest 3
      1: take 3                      payment with 4 coins, best = 4
5: take 0, rest 8
   4: take 2, rest 0                 payment with 2 coins, best = 2
   4: take 1, rest 4                 needs at least 1 + 4 = 5: stop
```

Notice that the first payment found is the greedy one, 5 + 1 + 1 + 1. It is not the answer, but it gives the first limit.

#### Algorithm

1. Return 0 for the amount 0. Copy the coins that are at most the amount, and sort them. If none is left, return −1.
2. `largestFirst(i, rest, used)` pays the rest with the coins 0 to i. If i is 0, there is no choice: if the rest is divisible by this coin, update the best result.
3. Otherwise try k = rest / c, …, 1, 0 coins of the value c. If `used + k` plus the lower limit for the rest is not below `best`, stop the loop. Otherwise call the method for the next smaller coin.

#### Why it is correct

- **Without the stop, all payments are tried:** every payment has some number k of the largest coin, and the loop goes through all of them.
- **The lower limit is right:** all remaining coins are worth at most `next`, so at least after / next of them are needed, rounded up.
- **Stopping the loop is right:** one coin c less makes the rest larger by c, and c is larger than `next`. The k gets smaller by 1, and the lower limit grows by at least 1. So the total limit never gets smaller again.
- **The filter matters twice:** it removes useless coins, and it keeps `after + next - 1` below 20,000. With `next` = 2^31 − 1, this addition would overflow.

If the list contains a value twice, the lower limit grows by exactly 1, and the argument still holds.

#### Dry run

`coins = [1, 4, 5]`, `amount = 8`, `best` starts with 9.

| Coin c | `rest` | `used` | k | `after` | At least in total | `best` | What happens |
|---|---|---|---|---|---|---|---|
| 5 | 8 | 0 | 1 | 3 | 0 + 1 + 1 = 2 | 9 | go on |
| 4 | 3 | 1 | 0 | 3 | 1 + 0 + 3 = 4 | 9 | go on |
| 1 | 3 | 1 | | | | 4 | 3 is divisible by 1: 1 + 3 = 4 |
| 5 | 8 | 0 | 0 | 8 | 0 + 0 + 2 = 2 | 4 | go on |
| 4 | 8 | 0 | 2 | 0 | 0 + 2 + 0 = 2 | 4 | go on |
| 1 | 0 | 2 | | | | 2 | 0 is divisible by 1: 2 + 0 = 2 |
| 4 | 8 | 0 | 1 | 4 | 0 + 1 + 4 = 5 | 2 | 5 ≥ 2: stop |

It returns 2, after 5 calls.

#### Java code

```java title="Alternative: largest coin first, with a way back (only for small inputs)"
import java.util.Arrays;

class Solution {
    private int[] sorted;                                   // from small to large
    private int best;

    public int coinChange(int[] coins, int amount) {
        if (amount == 0) return 0;
        sorted = new int[coins.length];
        int kept = 0;
        for (int c : coins) if (c <= amount) sorted[kept++] = c;
        if (kept == 0) return -1;
        sorted = Arrays.copyOf(sorted, kept);
        Arrays.sort(sorted);
        best = amount + 1;                                  // nothing found yet
        largestFirst(sorted.length - 1, amount, 0);
        return best > amount ? -1 : best;
    }

    /** Pays rest with the coins 0 to i. The number of coins used before is given. */
    private void largestFirst(int i, int rest, int used) {
        int c = sorted[i];
        if (i == 0) {                                       // only one kind left: no choice
            if (rest % c == 0) best = Math.min(best, used + rest / c);
            return;
        }
        int next = sorted[i - 1];
        for (int k = rest / c; k >= 0; k--) {               // many coins c first, then fewer
            int after = rest - k * c;
            int atLeast = (after + next - 1) / next;        // the smaller coins are worth at most next
            if (used + k + atLeast >= best) break;          // fewer coins c would be no better
            largestFirst(i - 1, after, used + k);
        }
    }
}
```

#### Time complexity

**Exponential in the number of coins in the worst case.** In good cases it is very fast. These are counted calls:

| Coins | Amount | Answer | Calls | Rounds of the table |
|---|---|---|---|---|
| 1, 2, 5 | 10,000 | 2000 | 3 | 30,000 |
| 83, 186, 408, 419 | 6,249 | 20 | 318 | 24,996 |
| 411 to 422 (12 coins) | 9,864 | 24 | 417,225,900 | 118,368 |
| 2, 4, 6, …, 24 | 201 | -1 | 19,923,516 | 2,412 |
| 2, 4, 6, …, 24 | 999 | -1 | stopped after 2 · 10^9 | 11,988 |

The last two rows show the weak point. If there is no payment, there is never a limit, and nothing is cut off. For impossible amounts this method is the worst one.

#### Space complexity

**O(n)**: the sorted copy, and a call stack of at most n = 12 calls. This is the only fast approach here that needs no array over the amounts.

## 5. Comparison table

n = the number of coins. No approach depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Try every coin | exponential in the amount | exponential in the amount | O(amount) call stack |
| 2. Remember each rest | O(n · amount) | O(n · amount) | O(amount) array and call stack |
| 3. Table | O(n · amount) | O(n · amount) | O(amount) |
| Alternative: level by level | O(n · amount), less if the answer is small | O(n · amount) | O(amount) |
| Alternative: largest coin first | depends strongly on the coins | exponential in n | O(n) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Try every coin | Follows the definition | Hopeless from about the amount 50 | To explain the idea |
| 2. Remember each rest | Close to the definition | 10,001 calls deep in the worst case | If most rests never come up |
| 3. Table | Short, reliable, gives all smaller amounts too | Always does the full work | The answer in an interview |
| Alternative: level by level | Stops early; no mark for impossible | More code | If the answer is usually a few coins |
| Alternative: largest coin first | Very fast for friendly coins, almost no memory | Can take practically forever, above all for impossible amounts | If the amount is too large for an array and the coins are known to be friendly |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. Its time is predictable: 120,000 rounds at most, for every input.

**Is it optimal?** For these limits there is nothing to gain. I can't claim that it's the best possible in theory.

**When another one is better in practice:** the search level by level, if answers are small compared with the amount. Largest coin first with pruning wins many speed comparisons on friendly tests. But I would not give a solution whose worst case I can construct with twelve even coins.

**Where to stop:** after Approach 3. Mention the search as a shortest way in one sentence.

## 7. Interview script: code it and test it

### What I say while coding

> "`impossible` is `amount + 1`. The largest real answer is `amount`, with ones only. So the two can't be confused."

> "The array has `amount + 1` places. For the amount 0 that's one place with a 0, and the loop doesn't run."

> "I write `c <= s` and `s - c`. I avoid `s + c`, because a coin can be the largest `int`."

> "At the end, `impossible` becomes −1."

### Testing out loud

**A normal case, `[1, 2, 5]` with the amount 11:** the entries for 10, 9 and 6 are 2, 3 and 2. It returns 3. Correct.

**The amount 0, `[1]`:** `impossible` is 1, `fewest[0]` is 0. It returns 0. Correct.

**Impossible, `[2]` with the amount 3:** `impossible` is 4. The entry for 1 is 4. The entry for 3 compares 4 with 4 + 1 and stays 4. It returns −1. Correct.

**A huge coin, `[1, 2147483647]` with the amount 2:** the test `c <= s` is false for the huge coin every time. It returns 2. Correct.

**Only a huge coin, `[2147483647]` with the amount 5:** every entry stays at 6. It returns −1. Correct.

**Largest first is not the best, `[1, 4, 5]` with the amount 8:** the best entry is the one for 4. It returns 2. Correct.

**Largest first gets stuck, `[186, 419, 83, 408]` with the amount 6,249:** it returns 20. Greedy takes 14 coins of 419 and 2 of 186, and is left with 11.

**The largest answer, `[1]` with the amount 10,000:** it returns 10000, one less than `impossible`. Correct.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | Amount 0, −1, the range of the coins |
| Greedy counterexample | 3 min | 8 with 1, 4, 5 |
| Recursion and memory | 6 min | The rest, three meanings in `memo` |
| Table | 6 min | Meaning of an entry, the mark for impossible |
| Code | 5 min | Two loops |
| Test | 6 min | 0, impossible, the huge coin |
| Other views | 6 min | Shortest way, largest first with pruning |
| Challenges and follow-ups | 8 min | Overflow, naming the coins |
| Reserve | 2 min | |

**Where the time should go:** into the tests. The code is well known, and the interviewer will look at how you treat 0, impossible amounts and the huge coin.

**If you get stuck:**

1. Say the recursion in words: "one coin, plus the best for the rest". The table is this sentence in a loop.
2. If a result is too small, look at how you treat impossible rests in the minimum.
3. If there is an exception, print the index. A negative one comes from an overflow or from a missing `c <= s`.

## 9. Interviewer challenges

### About the limits

#### A coin can be worth 2^31 − 1. Where could this break a solution?

**What they are testing:** whether you read constraints as test cases.

**How to reason:** go through the common ways to write the loops, and look for places where a coin value is added or used as an index.

**What I say:** "In three places. First, in a loop that goes forward from s to s + c: 1 + 2147483647 is −2147483648, which passes the test `<= amount`, and then the index is negative. I tried it with the amount 2 and got an `ArrayIndexOutOfBoundsException`. Second, in code that sets `fewest[c] = 1` for every coin without a check. Third, in the formula for rounding up, `(rest + c - 1) / c`. My table only compares and subtracts."

**Nuance:** another way to be safe is to remove all coins above the amount at the start. Then no value is larger than 10,000. I do that in the version that needs to round up.

#### Why `amount + 1` as the mark for impossible? What about `amount`, −1 or `Integer.MAX_VALUE`?

**What they are testing:** whether you can defend a small decision.

**How to reason:** the mark must be no possible answer, it must lose the minimum, and it must survive a plus 1.

**What I say:** "`amount` is a possible answer: with ones only, the amount 3 needs 3 coins, and the program would return −1. −1 would win every minimum. And `Integer.MAX_VALUE` plus 1 is negative, so it would win as well. `amount + 1` has none of these problems."

**Nuance:** Approaches 1 and 2 do use −1, but they check for it before each comparison. Both ways are fine. Mixing them is not.

### About the alternatives

#### Many fast solutions use depth-first search with pruning. Why don't you?

**What they are testing:** whether you think about the worst case, or only about running times on known tests.

**How to reason:** when does the pruning have nothing to work with?

**What I say:** "Pruning needs a good payment early. If the amount is impossible, there's no payment at all, and everything is tried. With the coins 2, 4, up to 24 and the amount 201, I counted almost 20 million calls, and the table needs 2,412 rounds. The table takes the same small time for every input."

**Nuance:** one could test first whether the amount is divisible by the greatest common divisor of the coins. That catches this example, but not all bad cases: with the coins 411 to 422 the answer exists, and it still took over 400 million calls.

#### Can you tell in advance whether greedy works for a list of coins?

**What they are testing:** knowledge about the limits of [[a10-local-vs-global|greedy choices]].

**How to reason:** what would a proof need? What can I check with the table?

**What I say:** "I can test it with the table: compare greedy and the best result for every amount up to a limit. For `[1, 4, 5]`, greedy is worse for 37 of the first 100 amounts. For the usual currencies it agrees. There is also a known theorem: if greedy ever fails, it fails for some amount below the sum of the two largest coins. So a finite test is enough. I'd have to look up the proof."

**Nuance:** the theorem is about lists that contain the coin 1. Without a 1, some amounts are impossible, and greedy can get stuck even where a payment exists.

## 10. Follow-up questions the interviewer might ask

**"Return the coins, not only their number."**
Store for each amount the coin that gave the best result. Walk back from the amount: note the coin, subtract it, until 0. O(n · amount) time, O(amount) space, and as many steps back as the answer has coins.

**"In how many ways can the amount be paid?"**
Replace the minimum by a sum, and put the coins into the outer loop, so that the order does not count. O(n · amount) time, O(amount) space: [[nc-coin-change-ii|Coin Change II]].

**"There are only a few coins of each value."**
Then the coins used so far matter. Handle one value after the other, with two rows. The direct version tries every allowed number of copies: O(amount · total number of coins) time, O(amount) space. Grouping the copies into powers of two makes it faster, as in [[cses-book-shop-ii|Book Shop II]].

**"I ask for many amounts with the same coins."**
Fill the table once up to the largest amount. Each question is one array read. O(n · amount) for the preparation, O(1) per question.

**"Each coin has a weight. Minimize the total weight instead of the number."**
Replace "+ 1" by "+ weight of c". The table works without another change, as long as the total fits the type. O(n · amount) time, O(amount) space. The search level by level does not work any more, because the steps have different costs. It would need Dijkstra's algorithm.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Largest coin first without a way back.** For `[1, 4, 5]` and the amount 8 it gives `4` instead of `2`. For `[186, 419, 83, 408]` and 6,249 it finds nothing (both verified).
- **Mixing up "unknown" and "impossible"** in the recursion with memory. The result is right, but the time explodes: 117,897,840 calls instead of 88 for the coins 2, 4, 6 and the amount 61.
- **Returning −1 for the amount 0.** Nothing to pay is a valid payment with 0 coins.
- **Judging the pruned search by friendly tests.** Its bad cases are impossible amounts and coins of similar size.

### Implementation mistakes

> [!MISTAKE] Going forward with `s + c`
> For `[1, 2147483647]` and the amount 2, the sum 1 + 2147483647 becomes −2147483648. The test `s + c <= amount` lets it pass, and the program stops with an `ArrayIndexOutOfBoundsException` (verified).

- **`amount` as the mark for impossible.** `[1]` with the amount 3 returns `-1` instead of `3` (verified).
- **`Integer.MAX_VALUE` as the mark, without a check before the plus 1.** It wraps around to the smallest `int` and wins the minimum.
- **An array with `amount` places.** Then `fewest[amount]` doesn't exist, and for the amount 0 not even `fewest[0]`.
- **Sorting the given list** although the caller may still need its order.

## 12. Pattern recognition

**The pattern:** a table over a total, with a minimum over the last piece. It is the unbounded knapsack with "fewest pieces". The lesson [[a11-1d-dp|1D Dynamic Programming]] uses Coin Change as one of its examples.

**Signals in the problem statement:**

- "The fewest" and an exact total.
- Pieces can be used any number of times.
- The total is small, here at most 10,000, while the pieces may be huge. The table goes over the *total*.
- "Return −1 if it is impossible".

**Related problems in this list:**

- [[cses-minimizing-coins|Minimizing Coins]]: the same task with sums up to 10^6 and 100 coins. There the time matters.
- [[nc-perfect-squares|Perfect Squares]]: the coins are the squares, and every amount is possible.
- [[nc-coin-change-ii|Coin Change II]]: count the ways.
- [[nc-combination-sum-iv|Combination Sum IV]]: count the ways with order.
- [[cses-removing-digits|Removing Digits]]: the possible steps depend on the number.

**Takeaway:** the idea needs one sentence: one coin plus the best for the rest. The care goes into the special values: 0, impossible, and a coin that is as large as an `int` can be.

## 13. 60-second revision card

**Key insight:** the best payment for s is one coin c plus the best payment for s − c.

**Invariant:** when s is worked out, all smaller amounts hold their best number of coins, or `amount + 1` for impossible.

**Complexity:** O(n · amount) time, at most 120,000 steps. O(amount) space.

**Code skeleton:**

```java title="Coin Change with a table" fragment="public int coinChange(int[] coins, int amount)"
int impossible = amount + 1;
int[] fewest = new int[amount + 1];
for (int s = 1; s <= amount; s++) {
    int best = impossible;
    for (int c : coins) {
        if (c <= s) best = Math.min(best, fewest[s - c] + 1);
    }
    fewest[s] = best;
}
return fewest[amount] == impossible ? -1 : fewest[amount];
```

**Main traps:**

- Greedy is wrong in general.
- Subtract, don't add: `s + c` can overflow.
- `amount + 1` as the mark, not `amount` and not `Integer.MAX_VALUE`.
- The amount 0 returns 0.

**What to say in one breath:** "I fill an array over the amounts. For each amount I try every coin that fits and take the best rest plus one. Impossible amounts hold amount plus one. I only compare and subtract coin values, so a coin of 2^31 minus 1 is no danger. That's at most 120,000 steps."
