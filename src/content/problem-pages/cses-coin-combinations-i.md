---
problemId: cses-coin-combinations-i
title: Coin Combinations I
source: cses
sourceUrl: https://cses.fi/problemset/task/1635
difficulty: medium
patterns: [dp, knapsack, unbounded-knapsack, counting, 1d-dp]
relatedLessons: [a11-1d-dp, a11-knapsack, a11-memoization, a11-tabulation, a1-time-complexity]
companies: []
timeToSolve: 30
---

## 1. Problem restatement

There are n kinds of coins with different positive values, and any number of each kind. You put coins on the table one after the other until their sum is x. Count the different sequences of coins, and print the count modulo 10^9 + 7. The order counts: 2 + 5 and 5 + 2 are two different ways.

**Example 1** (the CSES example)

- Input: `3 9` and then `2 3 5`
- Output: `8`
- Why: the coins 2, 2, 5 can be put down in three orders, the coins 2, 2, 2, 3 in four orders, and 3, 3, 3 in one. 3 + 4 + 1 = 8.

**Example 2** (an extra example)

- Input: `2 9` and then `4 6`
- Output: `0`
- Why: sums of fours and sixes are even, and 9 is odd.

**What the problem statement guarantees**

- 1 ≤ n ≤ 100, and 1 ≤ x ≤ 10^6.
- The coin values are distinct integers from 1 to 10^6.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. Two things decide this problem: counting the right objects, and staying inside one second.

**How to practise**

1. Set a timer for 30 minutes and talk out loud.
2. Write down all sequences for the coins 2, 3, 5 and x = 7. There are five.
3. Sort your list by the last coin. Cover the last coin with your hand. What do you see?
4. Write a solution, and count its steps for 100 coins and x = 1,000,000.
5. Look at the most expensive operation in your inner loop. Do you need it every time?

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> The last coin of a sequence for 7 is a 2, a 3 or a 5. How many sequences end with a 2?

> [!HINT] Hint 2: the kind of tool you need
> The coins before the last one are a sequence for a smaller sum. Keep the number of sequences for each sum in an array, and build it from small sums to large ones.

> [!HINT] Hint 3: almost the whole plan
> The entry for the sum 0 is 1. For each sum s from 1 to x, go through all coins c ≤ s and add up the entries for s − c. The sum loop must be the outer loop. Add in a 64-bit variable, and take the remainder once per sum.

**Check yourself before revealing the walkthrough**

- [ ] `2 3 5` with x = 9 gives 8, not 3
- [ ] `4 6` with x = 9 gives 0
- [ ] x = 1 with the coin 1 gives 1
- [ ] I know the largest value that my variables hold before the remainder is taken
- [ ] I can say what would be counted if the two loops were swapped

## 3. Interview script: understand the problem (≈3 min)

**Me:** I count the ways to make x with coins, any number of each kind. The word "combinations" in the title often means that order is ignored. What about 2 + 2 + 5 and 5 + 2 + 2?

**Interviewer:** What does the example say?

**Me:** It lists 2+2+5, 2+5+2 and 5+2+2 as three ways. So the order counts, and I'm counting sequences.

**Interviewer:** Correct.

**Me:** Can I have an example of the output if there's no way at all? For coins 4 and 6 and the sum 9?

**Interviewer:** Then the number of ways is 0.

**Me:** Good, no special text. And the numbers get huge, so the result is modulo 10^9 + 7. Let me do x = 7 with 2, 3, 5 by hand. I sort by the last coin.

```text
last coin 2      2+3 | 2     3+2 | 2     5 | 2      sum 5 has 3 ways
last coin 3      2+2 | 3                            sum 4 has 1 way
last coin 5      2   | 5                            sum 2 has 1 way
                                                    ---------------
                                                    5 ways
```

**Me:** To the left of the bars there are complete lists for the smaller sums 5, 4 and 2. That's the structure I'll use.

**Interviewer:** How long will it take?

**Me:** For each of a million sums I look at up to 100 coins. That's 10^8 steps in one second. It can work, but I have to think about what a step costs.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ x ≤ 10^6 | One `int` per sum is about 4 MB. Going through the sequences one by one is impossible. |
| 1 ≤ n ≤ 100 | Sums times coins is 10^8. Each step should be cheap, and a remainder is not the cheapest operation. |
| 1 ≤ c ≤ 10^6 | A coin can be larger than the sum, even larger than x. |
| Print the count modulo 10^9 + 7 | The entries stay below 10^9 + 7. One hundred of them add up to about 10^11, which needs a `long`. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| The order counts | Every sum may end with any coin. This fixes the order of my loops. |
| If there is no way, print 0 | No special case: an empty sum is 0. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The coins may come unsorted | The statement promises distinct values, but no order. If I want to stop the inner loop early, I have to sort first. |
| Two coins of the same kind look the same | 3 + 3 + 3 counts once, as in the example. |

### Edge cases I will keep in mind

- No way exists: `4 6` with x = 9, answer 0.
- Every coin is larger than x: the coin 27 with x = 3, answer 0.
- Only the coin 1, x = 1,000,000: answer 1.
- The coins are not sorted: `5 3 2` with x = 9, answer 8.
- The true count is above the modulus: `2 3 5` with x = 61.
- 100 small coins with x = 1,000,000: the largest amount of work.

## 4. Think out loud: from first idea to best solution

> "The last coin splits all sequences into groups, and every group is a smaller sum. So I have a recursion. It repeats itself, so I store the results. Then I turn it into a loop, with the sums outside, because every sum may end with any coin. That's correct, but it does 10^8 remainder operations. In the last step I get rid of almost all of them."

The method is **dynamic programming**: each smaller question is answered once and kept. If this is new to you, read [[cses-dice-combinations|Dice Combinations]] first. A dice is a set of coins with the values 1 to 6. New here are the arbitrary coins, sums that can't be reached at all, and the tight time limit.

### Approach 1: Try every coin as the last one (too slow)

#### What I say out loud

> "count(s) is the number of coin sequences with the sum s. The last coin c is any coin that fits. Before it, there's a sequence for s − c. So count(s) is the sum of count(s − c) over all coins that fit. For s = 0 there's one sequence, the empty one."

#### Intuition

All calls for the sum 5, with the coins 2, 3 and 5:

```mermaid title="All calls of count(5) with the coins 2, 3, 5"
flowchart TD
    A["count(5) = 3"] -->|2| B["count(3) = 1"]
    A -->|3| C["count(2) = 1"]
    A -->|5| D["count(0) = 1"]
    B -->|2| E["count(1) = 0: dead end"]
    B -->|3| F["count(0) = 1"]
    C -->|2| G["count(0) = 1"]
```

Notice that there are two kinds of ends. Each `count(0)` is one finished sequence: 3 + 2, 2 + 3 and 5. The box `count(1)` is a dead end. No coin fits, the loop does nothing, and the sum of nothing is 0. So the impossible case needs no extra code.

#### Algorithm

1. If s is 0, return 1.
2. Add up `count(s - c)` for all coins c ≤ s, modulo 10^9 + 7.
3. Return the result.

#### Why it is correct

- **Nothing is missing:** every sequence with a sum above 0 has a last coin, and the loop goes through all coins that fit.
- **Nothing is counted twice:** a sequence has only one last coin, so it belongs to one group. Within a group, two different beginnings are two different sequences.
- **Sum 0:** the sequence with the single coin 5 has nothing before the 5. This "nothing" must count as one beginning.
- **It ends:** each coin is at least 1, so the sum shrinks.

#### Dry run

Coins 2, 3, 5 and x = 9. This is the loop of the first call.

| Last coin c | Call | Returns | Calls made for it | `ways` after |
|---|---|---|---|---|
| 2 | `count(7)` | 5 | 14 | 5 |
| 3 | `count(6)` | 2 | 9 | 7 |
| 5 | `count(4)` | 1 | 4 | 8 |

With the first call there are 28 calls. The program prints `8`.

#### Java code

```java title="Approach 1: try every coin as the last one (only for small sums)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    static final int MOD = 1_000_000_007;

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer st = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(st.nextToken());
        int x = Integer.parseInt(st.nextToken());
        int[] coins = new int[n];
        st = new StringTokenizer(in.readLine());
        for (int i = 0; i < n; i++) coins[i] = Integer.parseInt(st.nextToken());

        System.out.println(count(x, coins));
    }

    /** The number of ordered ways to pay s, modulo MOD. */
    static int count(int s, int[] coins) {
        if (s == 0) return 1;                               // nothing left to pay: one way
        int ways = 0;
        for (int c : coins) {                               // c = the last coin
            if (c <= s) ways = (ways + count(s - c, coins)) % MOD;
        }
        return ways;
    }
}
```

#### Time complexity

**Exponential in x** for small coins, because every sequence ends in its own call for 0, and the number of sequences grows exponentially.

I counted the calls for the coins 2, 3, 5: 28 for x = 9, 52,517 for x = 30, and 66,304,010 for x = 50. Adding up with a formula gives about 3.8 · 10^15 calls for x = 100. At a rough 10^8 simple steps per second, that is more than a year.

#### Space complexity

**O(x)** for the call stack in the worst case, with a coin of value 1. In general it is x divided by the smallest coin.

#### The bridge to the next approach

> "For x = 50 there are only 51 different sums. The number of sequences for a sum is always the same, whatever comes after it. So I compute it once and store it."

### Approach 2: Remember each sum (only for sums that are not too large)

#### What I say out loud

> "I add an array `memo` with one place per sum. The question is what an empty place looks like. 0 is not a good mark here, because 0 is a possible result: some sums can't be made. So I fill the array with −1."

#### Intuition

Storing the results of a recursion is **[[a11-memoization|memoization]]**. The interesting choice is the mark for "not known yet". It must be a value that can never be a result.

For the coins 2, 4, 6 and an odd x, every sum on the way is odd, so every result is 0. If 0 also means "not known yet", nothing is ever remembered. I counted for x = 41: 266,079 calls with the mark 0, and 58 calls with the mark −1.

In this problem a result can even be 0 for a sum that *can* be made, when the true count is a multiple of 10^9 + 7. One of the official CSES tests has this property: with twelve coins, among them 1 and 2, and x = 74,057, the expected output is 0.

#### Algorithm

1. Fill `memo` with −1.
2. `remember(s)`: return 1 for s = 0. If `memo[s]` is not −1, return it.
3. Otherwise add up the results for all coins that fit, store the result, and return it.

#### Why it is correct

It is the calculation of Approach 1. The number of sequences for s depends only on s and the fixed coins, so a stored value can replace a new calculation. The mark −1 can't be confused with a result, since results are between 0 and 10^9 + 6.

#### Dry run

Coins 2, 3, 5 and x = 9. The table shows the order in which the sums are finished.

| Finished sum | Calculation | Stored | Calls so far |
|---|---|---|---|
| 1 | no coin fits | 0 | 5 |
| 3 | sum 1: 0, sum 0: 1 | 1 | 6 |
| 2 | sum 0: 1 | 1 | 8 |
| 5 | sum 3: 1, sum 2: 1, sum 0: 1 | 3 | 9 |
| 4 | sum 2: **1 read**, sum 1: **0 read** | 1 | 12 |
| 7 | sum 5: 3, sum 4: 1, sum 2: **1 read** | 5 | 13 |
| 6 | sum 4: **1 read**, sum 3: **1 read**, sum 1: **0 read** | 2 | 17 |
| 9 | sum 7: 5, sum 6: 2, sum 4: **1 read** | 8 | 18 |

18 calls instead of 28. Notice that the sum 8 never appears: it can't be reached from 9 by taking coins away. The program prints `8`.

#### Java code

```java title="Approach 2: remember each sum (only for small sums, because of the depth)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.Arrays;
import java.util.StringTokenizer;

public class Main {
    static final int MOD = 1_000_000_007;
    static final int UNKNOWN = -1;                          // no remainder is negative

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer st = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(st.nextToken());
        int x = Integer.parseInt(st.nextToken());
        int[] coins = new int[n];
        st = new StringTokenizer(in.readLine());
        for (int i = 0; i < n; i++) coins[i] = Integer.parseInt(st.nextToken());

        int[] memo = new int[x + 1];
        Arrays.fill(memo, UNKNOWN);
        System.out.println(remember(x, coins, memo));
    }

    /** The number of ordered ways to pay s, modulo MOD. Works out each sum once. */
    static int remember(int s, int[] coins, int[] memo) {
        if (s == 0) return 1;
        if (memo[s] != UNKNOWN) return memo[s];
        int ways = 0;
        for (int c : coins) {
            if (c <= s) ways = (ways + remember(s - c, coins, memo)) % MOD;
        }
        memo[s] = ways;                                     // may be 0, and that is a real result
        return ways;
    }
}
```

#### Time complexity

**O(n · x).** At most x sums are worked out, with n steps each.

#### Space complexity

**O(x)** for the array, plus **the call stack, which can be x calls deep**. With the single coin 1 and JDK 17 on my laptop, x = 15,000 worked and x = 20,000 ended with a `StackOverflowError`. The limit depends on the JVM and its settings. For x = 10^6 with small coins, this program is not usable.

#### The bridge to the next approach

> "Each sum needs only smaller sums. So I can go through the sums from 1 to x in a loop, and every value I need is there already. No recursion, no mark for unknown values."

### Approach 3: Fill a table, sums outside and coins inside

#### What I say out loud

> "`ways[s]` is the number of coin sequences with the sum s. `ways[0]` is 1. For s from 1 to x, I add `ways[s - c]` for every coin c that fits. The sum is the outer loop, so for each sum every coin gets its chance to be the last one."

#### Intuition

Think of the sums as places in a row. A coin c is an arrow from a sum to the sum that is larger by c. A sequence of coins is then a route from 0 to x. Counting sequences means counting routes. This picture shows the part that matters for x = 7:

```mermaid title="Routes from 0 to 7 with the coins 2, 3, 5"
flowchart LR
    S0["sum 0: 1 route"] -->|2| S2["sum 2: 1"]
    S0 -->|3| S3["sum 3: 1"]
    S0 -->|5| S5["sum 5: 3"]
    S2 -->|2| S4["sum 4: 1"]
    S2 -->|3| S5
    S3 -->|2| S5
    S2 -->|5| S7["sum 7: 5"]
    S4 -->|3| S7
    S5 -->|2| S7
```

Notice that the number in each box is the sum of the numbers in the boxes that point to it: 1 + 1 + 3 = 5 for the sum 7. All arrows go from smaller to larger sums, so filling the boxes from left to right works. That is **[[a11-tabulation|tabulation]]**.

Now the loop order. Suppose I swap the loops: first use only the coin 2 for all sums, then allow the coin 3, then the coin 5. This is what both programs hold at the end, for the coins 2, 3, 5:

```text
sum                     0   1   2   3   4   5   6   7   8   9
sums outside            1   0   1   1   1   3   2   5   6   8
coins outside           1   0   1   1   1   2   2   2   3   3
                                            ^
                        2+3, 3+2, 5         |      2+3, 5
```

At the sum 5 the rows differ for the first time. With the coins outside, a 2 can never be added after a 3, because the 2s are finished when the 3s start. So 3 + 2 is missing. That program counts ways without order, which is the next problem in the list, [[cses-coin-combinations-ii|Coin Combinations II]].

#### Algorithm

1. Make `ways` with the places 0 to x, and set `ways[0] = 1`.
2. For s from 1 to x, and for each coin c ≤ s: add `ways[s - c]` to `ways[s]`, modulo 10^9 + 7.
3. Print `ways[x]`.

#### Why it is correct

**Invariant:** when the outer loop starts with s, the entries 0 to s − 1 are right, modulo 10^9 + 7.

- The sequences with the sum s are split by their last coin c. The group for c has as many members as there are sequences with the sum s − c, and this entry is final.
- Every coin is tried for every sum, so no group is left out. Each sequence has one last coin, so no sequence is in two groups.
- Taking remainders in between does not change the remainder of the sum.

#### Dry run

Coins 2, 3, 5 and x = 9. A dash means that the coin does not fit.

| s | c = 2 adds | c = 3 adds | c = 5 adds | `ways[s]` |
|---|---|---|---|---|
| 0 | | | | 1 |
| 1 | – | – | – | 0 |
| 2 | `ways[0]` = 1 | – | – | 1 |
| 3 | `ways[1]` = 0 | `ways[0]` = 1 | – | 1 |
| 4 | `ways[2]` = 1 | `ways[1]` = 0 | – | 1 |
| 5 | `ways[3]` = 1 | `ways[2]` = 1 | `ways[0]` = 1 | 3 |
| 6 | `ways[4]` = 1 | `ways[3]` = 1 | `ways[1]` = 0 | 2 |
| 7 | `ways[5]` = 3 | `ways[4]` = 1 | `ways[2]` = 1 | 5 |
| 8 | `ways[6]` = 2 | `ways[5]` = 3 | `ways[3]` = 1 | 6 |
| 9 | `ways[7]` = 5 | `ways[6]` = 2 | `ways[4]` = 1 | 8 |

The program prints `8`.

#### Java code

```java title="Approach 3: fill a table, sums outside and coins inside"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    static final int MOD = 1_000_000_007;

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer st = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(st.nextToken());
        int x = Integer.parseInt(st.nextToken());
        int[] coins = new int[n];
        st = new StringTokenizer(in.readLine());
        for (int i = 0; i < n; i++) coins[i] = Integer.parseInt(st.nextToken());

        int[] ways = new int[x + 1];                        // ways[s] = ordered ways to pay s
        ways[0] = 1;                                        // the empty payment
        for (int s = 1; s <= x; s++) {                      // sums outside: the order counts
            for (int c : coins) {                           // c = the last coin
                if (c <= s) ways[s] = (ways[s] + ways[s - c]) % MOD;
            }
        }
        System.out.println(ways[x]);
    }
}
```

#### Time complexity

**O(n · x)**: at most 100 · 10^6 = 10^8 rounds. Each round has a comparison, an array read, an addition and a remainder.

The rough guide of 10^8 simple steps per second says: at the limit. I measured the whole program on my laptop (Apple M2 Pro, JDK 17) with 100 coins and x = 10^6. It took between 0.24 and 0.43 seconds, depending on the coins. That fits here, but a slower judge may need two or three times as long.

#### Space complexity

**O(x)**: 10^6 + 1 `int` values, about 4 MB.

#### The bridge to the next approach

> "What do I pay for in the inner loop? A remainder for every single addition. Finding a remainder takes several times as long as an addition. But I only need the remainder to keep the numbers small. One hundred values below 10^9 + 7 add up to about 10^11. A `long` can hold 9 · 10^18. So I can add all of them first, and take one remainder at the end of the row. That's 10^6 remainders instead of 10^8."

### Approach 4: One remainder per sum (recommended)

#### What I say out loud

> "The table and its meaning stay the same. For each sum I collect the values in a `long`, and reduce once. I also sort the coins. Then the inner loop can stop at the first coin that's too large, because all later ones are larger still."

#### Intuition

It is worth checking how large a value can get between two remainders:

```text
largest entry                  1,000,000,006
times at most 100 coins      100,000,000,600       needs a long
largest int                    2,147,483,647
largest long   9,223,372,036,854,775,807
```

Notice the two gaps. An `int` can hold the sum of two entries, but not of three. A `long` has room for more than nine billion entries. So one remainder at the end is safe for any number of coins that this problem allows.

#### Algorithm

1. Sort the coins from small to large.
2. Set `ways[0] = 1`.
3. For s from 1 to x: set a `long` variable `sum` to 0. Go through the coins, and stop at the first coin c > s. Add `ways[s - c]` to `sum`.
4. Store `sum % MOD` in `ways[s]`.
5. Print `ways[x]`.

#### Why it is correct

The remainder of a sum is the same, whether I reduce after each addition or once at the end, as long as nothing overflows. The largest possible value of `sum` is 100 · (10^9 + 6), far below the limit of a `long`. So every entry is the same number as in Approach 3.

Stopping early is right because of the sorted order: if c doesn't fit, no later coin fits.

**The 20-second version to say to the interviewer:**

> "Every sequence with the sum s has one last coin c, and what comes before is a sequence for s minus c. So the number for s is the sum of the numbers for s minus c, over all coins. Sums go in the outer loop, from small to large, so everything I read is final and every coin can be last. I add in a long and take one remainder per sum."

#### Dry run

Coins `5 3 2` in this order, and x = 9. After sorting they are 2, 3, 5.

| s | Values added | Loop ends because | `sum` | `ways[s]` |
|---|---|---|---|---|
| 1 | | 2 > 1 | 0 | 0 |
| 2 | 1 | 3 > 2 | 1 | 1 |
| 3 | 0, 1 | 5 > 3 | 1 | 1 |
| 4 | 1, 0 | 5 > 4 | 1 | 1 |
| 5 | 1, 1, 1 | no coin left | 3 | 3 |
| 6 | 1, 1, 0 | no coin left | 2 | 2 |
| 7 | 3, 1, 1 | no coin left | 5 | 5 |
| 8 | 2, 3, 1 | no coin left | 6 | 6 |
| 9 | 5, 2, 1 | no coin left | 8 | 8 |

The program prints `8`.

#### Java code

```java title="Approach 4: one remainder per sum (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.Arrays;
import java.util.StringTokenizer;

public class Main {
    static final int MOD = 1_000_000_007;

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer st = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(st.nextToken());
        int x = Integer.parseInt(st.nextToken());
        int[] coins = new int[n];
        st = new StringTokenizer(in.readLine());
        for (int i = 0; i < n; i++) coins[i] = Integer.parseInt(st.nextToken());

        Arrays.sort(coins);

        int[] ways = new int[x + 1];                        // ways[s] = ordered ways to pay s
        ways[0] = 1;                                        // the empty payment
        for (int s = 1; s <= x; s++) {
            long sum = 0;                                   // at most 100 * (10^9 + 6)
            for (int c : coins) {
                if (c > s) break;                           // sorted: no later coin fits
                sum += ways[s - c];
            }
            ways[s] = (int) (sum % MOD);                    // one remainder per sum
        }
        System.out.println(ways[x]);
    }
}
```

#### Time complexity

**O(n · x + n log n)**: still up to 10^8 additions, but only 10^6 remainders. The n log n is for sorting 100 coins, which is nothing here.

On the same laptop and the same three inputs, the whole program took between 0.04 and 0.08 seconds, instead of 0.24 to 0.43. To see where the gain comes from, I also tried a version that sorts and stops early but takes a remainder every time: 0.15 to 0.39 seconds. So most of the gain comes from the remainders.

What about memory access? For each sum the inner loop reads up to 100 places, spread over the array. From one sum to the next, all of these places move one step to the right. A processor's cache handles this well, and the array has only 4 MB. Here I can't swap the loops to read in order anyway: that would change what is counted.

#### Space complexity

**O(x)**: the same array of about 4 MB. Sorting an `int` array needs little extra space.

## 5. Comparison table

n = the number of kinds of coins, x = the wanted sum. No approach depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Try every coin as the last one | exponential in x | exponential in x | O(x) call stack |
| 2. Remember each sum | O(n · x) | O(n · x) | O(x) array, calls up to x deep |
| 3. Table with a remainder per step | O(n · x) | O(n · x), 10^8 remainders | O(x) array |
| 4. One remainder per sum | O(n · x) | O(n · x), 10^6 remainders | O(x) array |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Try every coin as the last one | Follows the definition | Hopeless from about x = 55 | To explain the groups |
| 2. Remember each sum | Skips sums that can't come up | Deep recursion; needs a careful mark | If all coins are large, so that the depth is small |
| 3. Table with a remainder per step | Nothing can overflow, no size to think about | Several times slower than Approach 4 | For small limits, or as a first version |
| 4. One remainder per sum | Fast, and still short | I have to show that a `long` is enough | The answer in an interview |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 4. You can write Approach 3 first and then move the remainder out of the inner loop while you explain why this is safe. The interviewer sees that you know which operation is expensive.

**Is it optimal?** In terms of n and x, there are faster methods in theory. The table is the beginning of a power series that can be found with fast multiplication of polynomials, in about O(x log x) steps. That is far beyond what is expected here, and with n ≤ 100 the simple loop is hard to beat in practice.

**When another one is better in practice:** Approach 3, if the modulus is close to the limit of a `long`. Then adding 100 values first would overflow.

**Where to stop:** after the single remainder. Rewriting the loops for the processor would cost clarity and is not needed.

## 7. Interview script: code it and test it

### What I say while coding

> "I read the coins and sort them. The statement doesn't say that they are sorted, and my early stop depends on it."

> "`ways[0] = 1`: one empty sequence. It's what stands before the first coin."

> "The sums are the outer loop. I say this out loud, because the other order compiles as well and gives a different number."

> "`sum` is a `long`. At most 100 values of about 10^9, so about 10^11."

> "`if (c > s) break`: this also protects the index `s - c`."

> "One remainder, then a cast back to `int`. The value is below 10^9 + 7, so the cast loses nothing."

### Testing out loud

**A normal case, `2 3 5` with x = 9:** the three groups have 5, 2 and 1 sequences. It prints `8`. Correct.

**No way exists, `4 6` with x = 9:** the entry for 9 is made of the entries for 5 and 3. Both are 0, since no odd sum can be made. It prints `0`. Correct.

**Every coin is too large, coin 27 with x = 3:** the inner loop stops at once for every sum. It prints `0`. Correct.

**Unsorted coins, `5 3 2` with x = 9:** after sorting, it's the first case. It prints `8`. Correct. Without the sorting, the loop would stop at the 5 too early.

**Only the coin 1, x = 1,000,000:** every entry is a copy of the one before. It prints `1`. Correct.

**A count above the modulus, `2 3 5` with x = 61:** the true count is 1,011,015,164. Minus 1,000,000,007 that is 11,015,157. The program prints `11015157`. Correct.

**The largest amount of work, the coins 1 to 100 with x = 1,000,000:** the program prints `851260131`. I can't check this by hand, but it is the expected output of an official test.

**Official tests:** Approaches 3 and 4 pass all 12 CSES tests stored with this site. Approach 2 passes nine and overflows the call stack on three with small coins and a large x. Approach 1 passes six of the twelve.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | The order counts, 0 if there is no way |
| By hand | 4 min | x = 7, sorted by the last coin |
| Recursion and memory | 6 min | Sum 0, dead ends, the mark −1 |
| Table | 7 min | Meaning of an entry, loop order |
| Code | 6 min | Two loops, one remainder |
| Cost | 5 min | 10^8 steps, what a step costs, size of `sum` |
| Test | 5 min | 9, unsorted coins, no way |
| Challenges and follow-ups | 7 min | Swapped loops, zero results |
| Reserve | 2 min | |

**Where the time should go:** into the loop order. Say what each order counts before you write the loops.

**If you get stuck:**

1. If your result is 3 instead of 8, you count without order. Check which loop is outside.
2. If your result is 0 for everything, look at `ways[0]`.
3. If your program is too slow, count the remainder operations.

## 9. Interviewer challenges

### About the counting

#### Swap the two loops. What does the program compute now?

**What they are testing:** whether the loop order is a decision or an accident.

**How to reason:** take the smallest case with two coins, 2 and 3 with the sum 5. Follow which coin can come after which.

**What I say:** "With the coins outside, all 2s are placed before the first 3 comes into play. So 2 + 3 is counted and 3 + 2 is not. Each set of coins is counted once. For the example, I'd get 3 instead of 8. That's the right answer for a different question."

**Nuance:** for the smallest number of coins, as in [[cses-minimizing-coins|Minimizing Coins]], both orders are right. A minimum doesn't care how often a payment is looked at. A count does.

#### Your program prints 0. Does this mean that the sum can't be made?

**What they are testing:** whether you remember that the result is a remainder.

**How to reason:** which numbers have the remainder 0?

**What I say:** "Not necessarily. It means that the count is a multiple of 10^9 + 7. That includes 0, but also 1,000,000,007 ways. If I need to know whether the sum can be made, I keep a second array of booleans, or the smallest number of coins."

**Nuance:** this is not only theory. An official test has the coins 1 and 2 among others, so every sum can be made, and the expected output is 0. A program that uses 0 as the mark for "not computed" or "impossible" has a wrong idea of its own table.

### About the speed

#### Why is the remainder so much more expensive than an addition?

**What they are testing:** a basic feeling for the cost of operations.

**How to reason:** a remainder needs a division, or something that replaces it.

**What I say:** "A remainder is a division in disguise. If the divisor is a constant, compilers usually replace the division by a multiplication, a shift, another multiplication and a subtraction. That's better than a division, but it's still several operations instead of one. In my measurements, moving it out of the inner loop made the program several times faster."

**Nuance:** the exact factor depends on the processor and the compiler. Another common trick is a subtraction instead of a remainder: `if (sum >= MOD) sum -= MOD`. I tried it too: it took 0.11 to 0.43 seconds on the same inputs, so it was not reliably better than the remainder.

#### Could you go forwards instead: from each sum to the sums it reaches?

**What they are testing:** whether you can see the same table from the other side.

**How to reason:** in the picture with the arrows, either collect from all incoming arrows, or send along all outgoing arrows.

**What I say:** "Yes. For each s, I add `ways[s]` to `ways[s + c]` for all coins. When I come to s, all arrows into it have been used, so the value is final. The result is the same. An advantage is that I can skip sums with 0 ways. A disadvantage is that I need a remainder or a subtraction for each arrow, because each target receives its values one at a time."

**Nuance:** in that version, `s + c` can be as large as 2,000,000 here, so it must be compared with x before it is used as an index.

## 10. Follow-up questions the interviewer might ask

**"What if the order doesn't count?"**
Swap the loops: coins outside, sums inside from small to large. O(n · x) time, O(x) space. That is [[cses-coin-combinations-ii|Coin Combinations II]].

**"Count the sequences with exactly k coins."**
The number of coins now belongs to the state. `ways[j][s]` is the sum of `ways[j - 1][s - c]`. O(k · n · x) time. Two rows are enough, so O(x) space.

**"x is up to 10^18, and the coins are at most 50."**
The next entry depends on the last 50 entries by a fixed rule. This is one multiplication with a 50 × 50 matrix, and repeated squaring needs about log₂ x ≈ 60 squarings. O(C³ · log x) time and O(C²) space for the largest coin C. [[cses-throwing-dice|Throwing Dice]] does this for six values.

**"No two equal coins may follow each other."**
Then I must know the last coin. `ways[s][c]` counts the sequences for s that end with c. It is the total for s − c minus those for s − c that end with c. With one stored total per sum, that is O(n · x) time, but also O(n · x) space, about 400 MB as `int` for the largest input.

**"Print the k-th sequence in alphabetical order."**
Let the table count the ways to *finish*: it is the same table, read from the front. Start with the remaining sum x, and try the coins from small to large. If the number of sequences after this coin is smaller than k, subtract it from k and try the next coin. The counts must be exact, so for large x they need big integers or a cut at some limit above k. The walk takes at most n steps for each printed coin, and the table O(x) entries.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Believing the title.** "Combinations" suggests that the order is ignored. The example counts 2+2+5, 2+5+2 and 5+2+2. With the loops swapped, the program prints `3` instead of `8` (verified).
- **Multiplying the solution without order by a factor.** The factor is different for each set of coins: 3 for 2, 2, 5, but 4 for 2, 2, 2, 3, and 1 for 3, 3, 3.
- **Starting with `ways[0] = 0`.** Then every entry is a sum of zeros, and the program prints `0` (verified).
- **Taking 0 as a sign for "impossible".** The result is a remainder and can be 0 for other reasons.

### Implementation mistakes

> [!MISTAKE] Stopping early without sorting
> With `break` at the first coin that is too large, the coins must be sorted. For `5 3 2` and x = 9 the unsorted version prints `1` instead of `8` (verified). The CSES example is sorted, so it does not show the mistake.

- **Collecting the sum in an `int`.** Two entries fit, three may not. With the coins 1, 2, 3 and one remainder at the end of the row, the first wrong entry is at the sum 42, where the value becomes negative (verified).
- **Using 0 as "not known yet" in the recursion.** The answers are right, but sums with 0 ways are worked out again each time: 266,079 calls instead of 58 for the coins 2, 4, 6 and x = 41.
- **Recursion for x = 10^6.** With small coins the call stack overflows, with or without memory.
- **Forgetting that a coin can be larger than s.** The index `s - c` gets negative.

## 12. Pattern recognition

**The pattern:** counting sequences with one table entry per total. This is the form of the unbounded knapsack in which the order counts. The lesson [[a11-knapsack|Knapsack]] places it next to its relatives.

**Signals in the problem statement:**

- "The number of ways", modulo 10^9 + 7, with pieces that can be reused.
- The example lists the same pieces in several orders. Always look at the example.
- The total is up to about 10^6, and the number of pieces is small.

**Related problems in this list:**

- [[cses-coin-combinations-ii|Coin Combinations II]]: the same input, without order. Solve it right after this one.
- [[cses-dice-combinations|Dice Combinations]]: the coins are 1 to 6.
- [[nc-combination-sum-iv|Combination Sum IV]]: the same question on LeetCode, without a modulus, which raises the question of overflow.
- [[cses-minimizing-coins|Minimizing Coins]]: the smallest number of coins.
- [[nc-climbing-stairs|Climbing Stairs]]: the coins 1 and 2.

**Takeaway:** sums outside, coins inside means that every sum may end with every coin, so all orders are counted. And in a tight inner loop, ask which operation you can move out.

## 13. 60-second revision card

**Key insight:** split the sequences by their last coin. The group for c is as large as the count for s − c.

**Invariant:** when s is worked out, all smaller sums hold their final count, modulo 10^9 + 7.

**Complexity:** O(n · x) time, up to 10^8 additions, but only 10^6 remainders. O(x) space.

**Code skeleton:**

```java title="Coin Combinations I with a table"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    static int[] numbers(BufferedReader in) throws IOException {
        String[] parts = in.readLine().trim().split(" +");
        int[] a = new int[parts.length];
        for (int i = 0; i < a.length; i++) a[i] = Integer.parseInt(parts[i]);
        return a;
    }

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        int x = numbers(in)[1], MOD = 1_000_000_007;
        int[] coins = numbers(in), ways = new int[x + 1];
        ways[0] = 1;
        for (int s = 1; s <= x; s++) {
            long sum = 0;
            for (int c : coins) {
                if (c <= s) sum += ways[s - c];
            }
            ways[s] = (int) (sum % MOD);
        }
        System.out.println(ways[x]);
    }
}
```

**Main traps:**

- Sums outside, coins inside. The other order counts something else.
- `ways[0] = 1`.
- Add in a `long`, and take one remainder per sum.
- Sort before you stop early.

**What to say in one breath:** "The last coin is c, and before it there's any sequence for s minus c. So I add up the counts for s minus c over all coins, for the sums from 1 to x. The sum is the outer loop because the order counts. I add in a long and reduce once per sum, so 10^8 additions fit into the second."
