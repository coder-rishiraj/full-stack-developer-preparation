---
problemId: cses-missing-coin-sum
title: Missing Coin Sum
source: cses
sourceUrl: https://cses.fi/problemset/task/2183
difficulty: medium
patterns: [sorting-searching, greedy, sorting]
relatedLessons: [a10-sorting-greedy, a10-local-vs-global, a2-sorting-based, a11-knapsack, a2-prefix-suffix]
companies: []
timeToSolve: 25
---

## 1. Problem restatement

You have n coins. Each coin has a positive whole-number value, and you can use each coin at most once. Some amounts can be paid exactly by choosing some of the coins and adding them up. Find the smallest positive amount that cannot be paid.

**Example 1** (the CSES example)

- Input: `5` / `2 9 1 2 7`
- Output: `6`
- Why: 1 = 1, 2 = 2, 3 = 1 + 2, 4 = 2 + 2 and 5 = 1 + 2 + 2. For 6 the coins 7 and 9 are too large, and the other three add up to only 5.

**Example 2** (an extra example)

- Input: `6` / `3 1 20 8 1 2`
- Output: `16`
- Why: every amount from 1 to 15 can be paid, for example 15 = 1 + 1 + 2 + 3 + 8. The coin 20 is too large for 16, and all the others together make only 15.

**What the problem statement guarantees**

- 1 ≤ n ≤ 2 · 10^5.
- 1 ≤ x_i ≤ 10^9 for each coin.
- Input: n on the first line, the n values on the second. Output: one integer.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try it. The final loop has three lines, and the work is in seeing why it is enough. Everything below this section stays hidden until you ask for it.

**How to practise**

1. Set a timer for 25 minutes and talk out loud.
2. Solve Example 2 by hand. Write down all amounts you can pay with the coins 1 and 1, then with 1, 1 and 2, then with 1, 1, 2 and 3.
3. Now add the 8. Which amounts are new? Is there a gap?
4. Try the same with a 9 in place of the 8.
5. Only then write code, and test it with a set that has no coin of value 1.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Suppose you can pay every amount from 0 to 7. You get one more coin. Which amounts can you pay now? For which values of the new coin does a hole appear?

> [!HINT] Hint 2: the kind of tool you need
> One number is enough to describe what you can pay, as long as there is no hole. In which order must the coins come, so that a hole can never be filled by a later coin?

> [!HINT] Hint 3: almost the whole plan
> Sort the coins. Keep `reach`, so that all amounts from 0 to `reach` can be paid. If the next coin is at most `reach + 1`, add it to `reach`. Otherwise stop. The answer is `reach + 1`. Use a 64-bit number.

**Check yourself before revealing the walkthrough**

- [ ] My program prints `6` for Example 1 and `16` for Example 2
- [ ] It prints `1` when no coin has the value 1
- [ ] It prints the total plus 1 when all amounts up to the total can be paid
- [ ] I can explain both directions: why everything below the answer works, and why the answer does not
- [ ] I know how large the answer can become

## 3. Interview script: understand the problem (≈3 min)

**Me:** I choose some of the coins and add them up. Can I use a coin more than once?

**Interviewer:** No, each coin once. But several coins can have the same value.

**Me:** And I look for the smallest positive amount. The amount 0 is the empty selection, so it doesn't count as missing.

**Interviewer:** Right.

**Me:** Let me do the example: 2, 9, 1, 2, 7. I can pay 1 and 2, then 3 with 1 + 2, 4 with 2 + 2, 5 with all three small ones. For 6, the 7 and the 9 are already too big, and the rest gives 5. So 6. Interesting: the large coins didn't matter at all.

**Interviewer:** Why not?

**Me:** Because they are larger than the amount. To pay 6, I can use only coins of value 6 or less. That sounds like the coins should be looked at from small to large.

**Me:** One more thought: 7 can be paid, with one coin. So the payable amounts are not one block. There can be more of them after the first hole. But I need only the first hole.

**Interviewer:** Is there always an answer?

**Me:** Yes. The total of all coins plus 1 can never be paid. So the answer is at most that. It can be large: 200,000 coins of 10^9 add up to 2 · 10^14. That needs a `long`.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ n ≤ 2 · 10^5 | There are 2^n selections, so I cannot list them. O(n log n) fits. |
| 1 ≤ x_i ≤ 10^9 | A table over all amounts can have 2 · 10^14 entries. The answer needs 64 bits. |
| Values are positive | A coin larger than an amount cannot help to pay it. The whole method rests on this. |
| Time limit 1 s, memory limit 512 MB | Read the input with a buffered reader. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Each coin is used at most once | Two coins of value 2 make 4, but one coin does not. |
| Values can repeat | I must not remove duplicates. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The answer is at least 1 | "Smallest sum" must mean a positive one, because 0 is always possible. The example agrees. |
| The order of the coins has no meaning | I may sort them. |

### Edge cases I will keep in mind

- One coin of value 1: the answer is 2.
- No coin of value 1: the answer is 1.
- Many equal coins, such as 1, 1, 1, 1: every amount up to the total works.
- Doubling values, such as 1, 2, 4, 8: each coin is exactly at the limit.
- A hole in the middle, such as 1, 2, 5: 4 is missing, although larger amounts work.
- An answer above 2^31 − 1.

## 4. Think out loud: from first idea to best solution

> "First I list the sums of all selections, which is exponential. Many of them are equal, so I can mark amounts in a table instead. That depends on the total, which is far too large here. Then I look at the table while it fills: from small to large coins, the payable amounts form one block without holes, until a coin is too large. A block needs one number, not a table. At the end I can even avoid the sort."

### Approach 1: List the sums of all selections (too slow)

#### What I say out loud

> "Each coin is in or out, so there are 2^n selections. I build the list of all sums, sort it, and walk through it until a number is missing. That's fine for about 20 coins."

#### Intuition

With no coins there is one sum: 0. Each new coin gives a choice for every selection so far: leave the coin out, or put it in. So the list doubles: the old sums, and the old sums plus the new coin.

#### Algorithm

1. Start with the list `[0]`.
2. For each coin: append a copy of the list in which every sum is larger by the coin.
3. Sort the list.
4. Set `missing` = 1. For each sum: if it equals `missing`, increase `missing`. If it is larger, stop.
5. Print `missing`.

#### Why it is correct

- **The list is complete and contains nothing else:** by the doubling step, it has exactly one entry for each selection.
- **The scan finds the first hole:** the sums come in increasing order. While a sum equals `missing`, that amount works, and I look for the next one. When a sum is larger, `missing` cannot appear later, because the list is sorted.

#### Dry run

Example 1, `2 9 1 2 7`:

| Coin | New sums (old sums + coin) | Length of the list |
|---|---|---|
| start | 0 | 1 |
| 2 | 2 | 2 |
| 9 | 9, 11 | 4 |
| 1 | 1, 3, 10, 12 | 8 |
| 2 | 2, 4, 11, 13, 3, 5, 12, 14 | 16 |
| 7 | 7, 9, 16, 18, 8, 10, 17, 19, 9, 11, 18, 20, 10, 12, 19, 21 | 32 |

Sorted, the list starts with 0, 1, 2, 2, 3, 3, 4, 5, 7. The scan moves `missing` from 1 to 6. Then it sees 7, which is larger. It prints `6`.

#### Java code

```java title="Approach 1: all subset sums, O(n · 2^n) (only for small n)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.Arrays;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        in.nextToken();
        int n = (int) in.nval;
        int[] coins = new int[n];
        for (int i = 0; i < n; i++) {
            in.nextToken();
            coins[i] = (int) in.nval;
        }
        long[] sums = allSubsetSums(coins);
        Arrays.sort(sums);
        long missing = 1;
        for (long sum : sums) {
            if (sum == missing) missing++;               // smaller sums are repeats (or 0)
            else if (sum > missing) break;               // the sums jump over it
        }
        System.out.println(missing);
    }

    /** One entry for each of the 2^n subsets, repeats included. */
    static long[] allSubsetSums(int[] coins) {
        long[] sums = new long[1 << coins.length];       // sums[0] = 0: the empty subset
        int filled = 1;
        for (int coin : coins) {
            for (int s = 0; s < filled; s++) sums[filled + s] = sums[s] + coin;
            filled *= 2;
        }
        return sums;
    }
}
```

#### Time complexity

**O(n · 2^n)**: building the list takes 1 + 2 + 4 + … < 2^n additions, and sorting 2^n numbers takes about 2^n · n comparisons. For n = 20 that is about 2 · 10^7. For n = 40 it is hopeless.

#### Space complexity

**O(2^n)** for the list. At n = 25 it already takes 256 MB.

#### The bridge to the next approach

> "Look at the sorted list: 9, 10, 11 and 12 appear three times each. For the question it is enough to know that an amount works, not how many ways there are. So I keep one yes-or-no value per amount. Then the size depends on the total of the coins, not on 2^n."

### Approach 2: Mark the payable amounts in a table (too slow for large values)

#### What I say out loud

> "I use a boolean table over all amounts up to the total. For each coin, every payable amount s makes s + coin payable too. This is the usual subset-sum table. It takes n times the total. With small coins that's good, with values up to 10^9 it's impossible."

#### Intuition

Solving a problem by storing the answers to all smaller questions is called **dynamic programming**. The question here is "can I pay the amount s with the coins seen so far?". A new coin c changes the answer to yes if s − c could be paid before. The lesson [[a11-knapsack|knapsack]] builds this table step by step.

#### Algorithm

1. Create `reachable[0..total + 1]` with `reachable[0] = true`.
2. For each coin: go through the amounts s from the highest one so far down to 0. If s is reachable, mark s + coin.
3. Walk up from 1 to the first amount that is not reachable, and print it.

#### Why it is correct

After some coins, `reachable[s]` is true exactly if a selection of these coins adds up to s. This holds at the start, when only 0 works. A new coin adds exactly the amounts "old amount + coin".

The direction matters. Going downwards, each s is read before this coin could have changed it. Going upwards, the coin 2 would mark 2, then 4 from 2, then 6 from 4, as if there were many coins of value 2.

The table has one entry more than the total. That entry stays false, so the walk always ends.

#### Dry run

Example 1, `2 9 1 2 7`:

| Coin | Payable amounts afterwards |
|---|---|
| 2 | 0, 2 |
| 9 | 0, 2, 9, 11 |
| 1 | 0–3, 9–12 |
| 2 | 0–5, 9–14 |
| 7 | 0–5, 7–14, 16–21 |

The walk finds 1, 2, 3, 4 and 5 payable, and 6 not. It prints `6`.

#### Java code

```java title="Approach 2: table of payable amounts, O(n · S) (only for small sums)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        in.nextToken();
        int n = (int) in.nval;
        int[] coins = new int[n];
        for (int i = 0; i < n; i++) {
            in.nextToken();
            coins[i] = (int) in.nval;
        }
        boolean[] reachable = reachableSums(coins);
        int missing = 1;
        while (reachable[missing]) missing++;
        System.out.println(missing);
    }

    /** reachable[s] says whether some subset of the coins adds up to s. */
    static boolean[] reachableSums(int[] coins) {
        int total = 0;
        for (int coin : coins) total += coin;
        boolean[] reachable = new boolean[total + 2];    // total + 1 always stays false
        reachable[0] = true;
        int highest = 0;                                 // the largest sum so far
        for (int coin : coins) {
            for (int s = highest; s >= 0; s--) {         // downwards: use this coin only once
                if (reachable[s]) reachable[s + coin] = true;
            }
            highest += coin;
        }
        return reachable;
    }
}
```

#### Time complexity

**O(n · S)**, where S is the total of all coins. Each coin causes one pass over at most S + 1 amounts. For 1,000 coins with values up to 50 that is at most 5 · 10^7 steps. At the limits of the problem, S is 2 · 10^14, and even one pass is impossible.

#### Space complexity

**O(S)** for the table.

#### The bridge to the next approach

> "In the last rows I see long blocks: 0–5, 7–14, 16–21. I store every amount of a block separately, but a block needs only its two ends. And I need only the first block, the one that starts at 0. What can spoil it? The coins came in a random order, so early on there were holes like 0, 2, 9, 11, which later coins filled. If I take the small coins first, does the first block grow without holes?"

> "Suppose I can pay everything from 0 to r. A coin c gives me everything from c to c + r. If c is at most r + 1, the two blocks touch or overlap, and I have 0 to r + c. If c is larger, r + 1 stays a hole, and all later coins are even larger. So the first block is one number, and sorting makes it work."

### Approach 3: Sort and extend the reachable block (recommended)

#### What I say out loud

> "I sort the coins and keep `reach`: all amounts from 0 to `reach` can be paid with the coins so far. If the next coin is at most `reach + 1`, the block grows by the coin. If it is larger, the amount `reach + 1` can never be paid, and that's my answer. After the sort it's one pass."

#### Intuition

Draw the payable amounts as a block on the number line. A new coin makes a shifted copy of the block. For Example 2, the coins so far are 1, 1, 2, 3 and `reach` is 7:

```text
amounts               0 1 2 3 4 5 6 7 8 9 . . . . . 15
without the 8         ###############
with the 8                            ################
                      the copy starts at 8 = reach + 1: no hole

with a 9 instead                        ################
                      the copy starts at 9: nothing covers 8
```

Notice that the size of the new coin decides only where the copy starts. The copy may overlap the block, and it may start directly behind it. One step further, and there is a hole.

#### Algorithm

1. Sort the coins.
2. `reach = 0`: with no coins, only 0 can be paid.
3. For each coin from small to large: if `coin > reach + 1`, stop. Otherwise `reach += coin`.
4. Print `reach + 1`.

These are the decisions for Example 2, sorted `1 1 2 3 8 20`:

```text
reach = 0    coin 1  <= 1    yes    block 0..1
reach = 1    coin 1  <= 2    yes    block 0..2
reach = 2    coin 2  <= 3    yes    block 0..4
reach = 4    coin 3  <= 5    yes    block 0..7
reach = 7    coin 8  <= 8    yes    block 0..15
reach = 15   coin 20 <= 16   no     16 is missing
```

Notice that `reach` is always the total of the coins used so far.

#### Why it is correct

There are two things to show: everything below the answer can be paid, and the answer itself cannot.

**Everything up to `reach` can be paid.** This is true at the start: 0 needs no coins. Now take a coin c ≤ reach + 1.

- The amounts 0 to `reach` still work without c.
- The amounts c to c + `reach` work with c: pay the rest, which is 0 to `reach`, with the earlier coins.
- Since c ≤ reach + 1, the second block starts at the latest directly behind the first one. Together they are 0 to `reach + c`, without a hole.

**`reach + 1` cannot be paid.** The loop ends for one of two reasons.

- A coin was larger than `reach + 1`. Since the coins are sorted, all remaining coins are larger too. None of them can be part of a payment of `reach + 1`. The coins used so far add up to only `reach`. So `reach + 1` is out of reach.
- All coins were used. Their total is `reach`, so `reach + 1` is more than everything I have.

So `reach + 1` is missing, and everything below it works. That makes it the smallest missing amount.

**The 25-second version:** "With the coins so far I can pay everything from 0 to r. A new coin c gives a copy of that block, shifted by c. If c is at most r + 1, there is no hole and I now have everything to r + c. If c is larger, then all later coins are larger too, because they are sorted, and the coins I have add up to only r. So r + 1 can never be paid."

#### Dry run

Example 1, sorted: `1 2 2 7 9`.

| Coin | reach before | coin ≤ reach + 1? | reach after | Block |
|---|---|---|---|---|
| 1 | 0 | 1 ≤ 1, yes | 1 | 0–1 |
| 2 | 1 | 2 ≤ 2, yes | 3 | 0–3 |
| 2 | 3 | 2 ≤ 4, yes | 5 | 0–5 |
| 7 | 5 | 7 ≤ 6, no | 5 | stop |

It prints 5 + 1 = `6`. The 9 is never looked at.

#### Java code

```java title="Approach 3: sort and extend (O(n log n))"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.Arrays;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        in.nextToken();
        int n = (int) in.nval;
        int[] coins = new int[n];
        for (int i = 0; i < n; i++) {
            in.nextToken();
            coins[i] = (int) in.nval;
        }
        Arrays.sort(coins);
        long reach = 0;                                  // every sum from 0 to reach can be made
        for (int coin : coins) {
            if (coin > reach + 1) break;                 // nothing left can make reach + 1
            reach += coin;
        }
        System.out.println(reach + 1);
    }
}
```

`coin > reach + 1` compares an `int` with a `long`. Java converts the `int` first, so there is no overflow.

#### Time complexity

**O(n log n)** for the sort, and O(n) for one pass with constant work per coin. For n = 2 · 10^5 that is about 4 · 10^6 comparisons, a rough few hundredths of a second.

#### Space complexity

**O(1)** besides the input array and the small stack that Java's sort of an `int` array uses in current versions.

#### The bridge to the next approach

> "The sort is the only expensive part. Do I need the exact order? In the proof I used the order once: after a coin that is too large, no smaller one comes. Inside a group of coins of similar size, the order may not matter. When I accept a coin c, the block grows by c, so it reaches at least c − 1 + c = 2c − 1. After that, every coin up to 2c is fine, in any order. So coins between a power of two and the next one can be handled together."

### Approach 4: One group per power of two, without a sort (fastest)

#### What I say out loud

> "I put the coins into groups: 1, then 2 to 3, then 4 to 7, 8 to 15, and so on. For each group I store the smallest coin and the sum. If the smallest coin of a group fits, all the others fit after it. So I decide once per group. There are 30 groups for values up to 10^9."

#### Intuition

Group k holds the values from 2^k to 2^(k+1) − 1. The largest value in a group is less than twice the smallest.

Suppose the smallest coin m of the group is accepted. That means m ≤ reach + 1, so `reach` was at least m − 1. After adding m, it is at least 2m − 1. Since m ≥ 2^k, this is at least 2^(k+1) − 1, which is the upper end of the group. So every other coin in the group is at most `reach`, and it is accepted in any order.

For Example 1:

```text
group   values    coins      smallest   sum
  0     1         1          1          1
  1     2..3      2, 2       2          4
  2     4..7      7          7          7
  3     8..15     9          9          9
```

Notice that the program does not store the coins, only the last two columns.

#### Algorithm

1. For each coin: k is the position of its highest 1 bit. Update the smallest value and the sum of group k.
2. `reach = 0`. For each group from small to large, skipping empty ones: if its smallest coin is larger than `reach + 1`, stop. Otherwise add the sum of the group.
3. Print `reach + 1`.

#### Why it is correct

It accepts and rejects the same coins as Approach 3.

- If the smallest coin of a group is rejected there, then all coins of this group and of all later groups are larger or equal, and Approach 3 stops at the same place.
- If it is accepted, the calculation above shows that all other coins of the group are accepted too. So adding the whole sum is right.

#### Dry run

Example 1:

| Group | Smallest | Sum | reach before | Decision | reach after |
|---|---|---|---|---|---|
| 0 | 1 | 1 | 0 | 1 ≤ 1, add the group | 1 |
| 1 | 2 | 4 | 1 | 2 ≤ 2, add the group | 5 |
| 2 | 7 | 7 | 5 | 7 > 6, stop | 5 |

It prints `6`. For Example 2 the groups 0, 1, 3 and 4 are used. The values of `reach` are 0, 2, 7 and 15, and the smallest coin 20 of group 4 is too large for 16. Group 2 is empty.

#### Java code

```java title="Approach 4: one group per power of two (O(n))"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.Arrays;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        in.nextToken();
        int n = (int) in.nval;
        int[] smallest = new int[30];                    // group k holds the values 2^k to 2^(k+1) - 1
        long[] sum = new long[30];
        Arrays.fill(smallest, Integer.MAX_VALUE);        // marks an empty group
        for (int i = 0; i < n; i++) {
            in.nextToken();
            int coin = (int) in.nval;
            int k = 31 - Integer.numberOfLeadingZeros(coin);    // position of the highest 1 bit
            smallest[k] = Math.min(smallest[k], coin);
            sum[k] += coin;
        }
        long reach = 0;                                  // every sum from 0 to reach can be made
        for (int k = 0; k < 30; k++) {
            if (sum[k] == 0) continue;                   // no coin of this size
            if (smallest[k] > reach + 1) break;
            reach += sum[k];                             // the smallest fits, so the whole group fits
        }
        System.out.println(reach + 1);
    }
}
```

`Integer.numberOfLeadingZeros` counts the zero bits in front of the highest 1 bit. For the value 7 it is 29, and 31 − 29 = 2 is the group.

#### Time complexity

**O(n + log M)**, where M is the largest value: constant work per coin, then one step for each of the 30 groups. In the worst case an algorithm must read essentially all coins, so the order of growth cannot be better than n.

#### Space complexity

**O(log M)**: two arrays with 30 entries. The coins are not stored at all, so this works while they are being read.

## 5. Comparison table

n is the number of coins, S their total, M the largest value.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. All selections | O(n · 2^n) | O(n · 2^n) | O(2^n) |
| 2. Table of amounts | O(n · S) | O(n · S) | O(S) |
| 3. Sort and extend | O(n log n) | O(n log n), if the sort guarantees it | O(1) plus the sort |
| 4. Groups by power of two | O(n + log M) | O(n + log M) | O(log M) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. All selections | Follows the statement | About 20 coins at most | To check another solution |
| 2. Table | Also answers "can I pay s?" for every s | Depends on the total | Small values, or questions about holes after the first |
| 3. Sort and extend | Three lines, easy to prove | Needs all coins in memory | The answer to give |
| 4. Groups | Linear, tiny memory, coins may arrive one by one | Needs a second argument | Very many coins, or a stream |

## 6. Which solution to give, and when to stop optimizing

**The solution I recommend:** Approach 3. The loop is short, and the proof is the loop: each condition in the code is one sentence of the argument.

**Is it optimal?** The answer is exact. The time is not the smallest possible, because Approach 4 is linear and reading the coins takes linear time anyway. For 200,000 coins this makes no difference that matters.

**When another is better in practice:** if the coins come as a stream, or if there are too many to keep in memory, the groups are better. If somebody asks whether one particular large amount can be paid, neither helps: that is the subset-sum problem, and the table of Approach 2 is the usual answer for small totals.

**Where to stop:** at the sort. I mention the groups in two sentences if the interviewer asks for linear time.

## 7. Interview script: code it and test it

### What I say while coding

> "`reach` starts at 0, because the empty selection pays 0."

> "The condition is `coin > reach + 1`. If I wrote `coin > reach`, even the first coin 1 would be rejected."

> "`reach` is a `long`. One coin fits in an `int`, the total does not."

> "I print `reach + 1` after the loop. It's right for both ways of leaving the loop."

### Testing out loud

**Example 1 (normal case):** traced in section 4. It prints `6`.

**Example 2:** the decisions are in section 4 as well. `reach` goes 0, 1, 2, 4, 7, 15, and 20 > 16 stops the loop. It prints `16`.

**One coin of value 1:** `1` / `1`. 1 ≤ 1, `reach` = 1, the loop ends. It prints `2`.

**No coin of value 1:** `1` / `5`. 5 > 1 stops at once. It prints `1`.

**All equal:** `4` / `1 1 1 1`. `reach` goes 1, 2, 3, 4. It prints `5`, the total plus 1.

**Doubling values:** `4` / `1 2 4 8`.

| Coin | reach + 1 | reach after |
|---|---|---|
| 1 | 1 | 1 |
| 2 | 2 | 3 |
| 4 | 4 | 7 |
| 8 | 8 | 15 |

Every coin is equal to the limit. It prints `16`.

**A hole in the middle:** `3` / `1 2 5`. `reach` = 3 after two coins, and 5 > 4. It prints `4`. The amounts 5, 6, 7 and 8 can be paid, but the question is about the first hole.

**An answer above 2^31 − 1:** the 30 powers 1, 2, 4, …, 2^29 and two coins of 10^9. The powers give `reach` = 1,073,741,823. Both large coins fit. It prints `3073741824`.

**Official tests:** the site stores 6 of the 10 official tests. Approaches 3 and 4 pass all of them. Test 7 has 60 coins with a total above 3 · 10^10, so I did not run Approaches 1 and 2 on it. They pass the other five.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | Each coin once, positive amounts, size of the answer |
| First ideas | 6 min | All selections, then the table of amounts |
| Find the block | 7 min | What a new coin does to 0..reach, and why sorting helps |
| Prove both directions | 5 min | Everything below works, `reach + 1` does not |
| Code | 4 min | Sort and one loop |
| Test | 5 min | Both examples, no 1, doubling values, large values |
| Follow-ups | 11 min | Linear time, a stream, adding coins, ranges |
| Reserve | 4 min | |

**When stuck:** take the coins of Example 2 in sorted order and write down all payable amounts after each coin. After three coins the word "block" comes by itself.

**When unsure about the condition:** test the two neighbours. With `reach` = 7, does a coin of 8 work? Does a coin of 9? This settles `reach` against `reach + 1` in a few seconds.

**If the greedy idea does not come:** write the table, and say for which totals it is good. That is a complete solution for small values.

## 9. Interviewer challenges

### About the idea

#### Why do you have to sort?

**What they are testing:** whether you know which step of the proof uses the order.

**How to reason:** look at the moment when the loop stops.

**What I say:** "When a coin is too large, I claim that nothing can pay `reach + 1` any more. That's true only if no smaller coin comes later. Without the sort, Example 1 starts with a 2. My `reach` is 0, 2 is larger than 1, and I would print 1, although a coin of value 1 comes two positions later."

**Nuance:** the full order is more than I need. It is enough that the groups by powers of two come in order.

#### You show that all amounts up to `reach` work. How do you know that `reach + 1` does not?

**What they are testing:** the second half of the proof. Many candidates forget it.

**How to reason:** split the coins into those used and those not used.

**What I say:** "A payment of `reach + 1` can contain only coins that are at most `reach + 1`. All coins that I have not used are larger. So only the used coins remain, and all of them together make `reach`. That's one too little."

**Nuance:** this uses that values are positive. With negative values, a coin larger than the amount could still be useful.

#### Is this a greedy algorithm? What is the choice?

**What they are testing:** whether you can say what is decided at each step.

**How to reason:** compare with the table, which keeps all amounts.

**What I say:** "Yes. At each step I take the smallest coin that is left and use it to extend the block, without looking back. The table keeps every payable amount, including those behind a hole. I drop that information, and the proof says that I never need it: once there is a hole at the front, it stays."

**Nuance:** I don't choose a selection of coins. I only decide which amounts are possible, so there is no plan that could turn out to be bad later.

### About the code

#### Can `reach` overflow, and would you notice?

**What they are testing:** range thinking, and knowing that small tests hide it.

**How to reason:** find the largest sum, and then the smallest input that passes the `int` limit.

**What I say:** "The total can be 2 · 10^14, which fits in a `long`. With an `int`, thirty powers of two and two coins of 10^9 are enough to break it: it prints `-1221225472` instead of `3073741824`. With only one of these large coins the answer is `2073741824`, and that still fits."

**Nuance:** 200,000 coins of 10^9 do not reveal the bug, because without a coin of value 1 the loop stops at once. A good overflow test must also keep the loop running.

#### Can you do it without sorting?

**What they are testing:** how well you understand the condition.

**How to reason:** ask what is certain after one coin has been accepted.

**What I say:** "If a coin c is accepted, `reach` becomes at least 2c − 1. So all coins up to 2c are accepted from then on. I group the coins by their highest bit and store the smallest one and the sum for each group. One decision per group, 30 groups, so linear time."

**Nuance:** the decision needs the real smallest coin, not the lower bound of the group. With the lower bound, the coins 1 and 3 give 5, but the answer is 2.

## 10. Follow-up questions the interviewer might ask

**"Print the coins for one amount below the answer."**
Go through the accepted coins from large to small, and take a coin whenever it is not larger than what is left. This works for every amount up to `reach`: if a coin c is taken, the rest is at most the old block without c. If it is not taken, the rest is smaller than c, so the smaller coins can pay it. O(n) time after the sort, O(1) extra space.

**"Coins arrive one by one, and I want the answer after each."**
Keep the 30 groups. An insertion updates one group in O(1), and the answer needs one pass over the groups: O(log M) per coin, O(log M) space. Removing coins is harder, because the smallest coin of a group must be found again. A sorted multiset per group solves that.

**"How many coins must I add so that every amount up to T works?"**
Run the same loop. When there is a hole at `reach + 1`, add a coin of exactly that value: it is the largest one that leaves no hole, and `reach` becomes 2 · reach + 1. O(n log n + log T) time, O(1) extra space. I compared this rule with a brute force on small inputs.

**"Many questions, each about a part of the array."**
That is [[cses-missing-coin-sum-queries|Missing Coin Sum Queries]]. For a range, repeat: compute the sum of all its coins with value at most `reach + 1`. If the sum does not grow, stop. A structure that answers such sums in O(log n) gives O(log n · log S) per question, because after every two rounds `reach` has at least doubled.

**"Each value can be used as often as you like."**
With a coin of value 1, every amount can be paid, and there is no answer. Without it, 1 is missing. So the check is one pass, O(n) time and O(1) space.

**"How many different amounts can be paid at all?"**
Now the amounts behind the first hole count too, and the block is not enough. This is [[cses-money-sums|Money Sums]]: the table of Approach 2, O(n · S) time and O(S) space.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Looking for the smallest number that is not a coin value.** For Example 1 that is 3, but 3 = 1 + 2 can be paid.
- **Answering the total plus 1.** It is only an upper bound. Without the check for a hole, the program prints `22` for Example 1 (verified).
- **Removing duplicates.** With distinct values only, Example 1 prints `4` and Example 2 prints `7` (verified).
- **Proving only one direction.** "All amounts up to `reach` work" does not yet say that `reach + 1` fails.

### Implementation mistakes

> [!MISTAKE] The wrong limit
> With `coin > reach` in place of `coin > reach + 1`, the first coin 1 is rejected, and the program prints `1` for every input I tried (verified).

- **Forgetting to sort.** Both examples print `1` (verified). The input `1 2 5` is sorted already and does not show the mistake.
- **`int` for the sum.** See the challenge above: `-1221225472` (verified).
- **Printing `reach`.** That is the largest amount of the block, one less than the answer.
- **Filling the table upwards in Approach 2.** Then one coin is used several times. Example 1 prints `22` (verified).
- **Deciding with the lower bound of a group in Approach 4.** The coins 1 and 3 print `5` instead of `2` (verified).

## 12. Pattern recognition

**The pattern:** sort, then extend a range that is known to be complete. One number describes everything that is possible so far, and the next item either extends it or proves that the search is over.

**Signals in the problem statement:**

- "The smallest value that cannot be made" from positive numbers.
- Subsets, but with limits that forbid every subset method.
- Items larger than the target cannot help.
- Partial results form a block without holes.

**Related problems in this list:**

- [[cses-missing-coin-sum-queries|Missing Coin Sum Queries]]: the same idea for many ranges of an array.
- [[cses-money-sums|Money Sums]]: all payable amounts, so the table is needed.
- [[nc-jump-game|Jump Game]]: also one number for "how far can I get without a hole".
- [[cses-stick-lengths|Stick Lengths]]: another problem where a sort and one loop replace a search.

**Takeaway:** when everything from 0 to r is possible, a new positive number c leaves no hole exactly if c ≤ r + 1.

## 13. 60-second revision card

**Key insight:** with sorted coins, the payable amounts at the front form one block 0..reach. A coin up to `reach + 1` extends it. A larger one leaves a hole that no later coin can fill.

**Invariant:** `reach` is the total of the coins used so far, and every amount from 0 to `reach` can be paid with them.

**Complexity:** O(n log n) time, O(1) auxiliary space besides the sort. With groups by powers of two: O(n).

**Code skeleton:**

```java title="Missing Coin Sum: sort and extend"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.Arrays;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        in.nextToken();
        int[] coins = new int[(int) in.nval];
        for (int i = 0; i < coins.length; i++) {
            in.nextToken();
            coins[i] = (int) in.nval;
        }
        Arrays.sort(coins);
        long reach = 0;
        for (int coin : coins) {
            if (coin > reach + 1) break;
            reach += coin;
        }
        System.out.println(reach + 1);
    }
}
```

**Main traps:**

- The limit is `reach + 1`, not `reach`.
- Sort first, and keep duplicates.
- `reach` needs a `long`.
- Print `reach + 1`.

**What to say in one breath:** "I sort the coins and keep r, so that everything from 0 to r can be paid. A coin c ≤ r + 1 shifts the block without a hole, so r grows by c. A larger coin means that r + 1 can never be paid: all remaining coins are too large, and the used ones add up to only r. n log n for the sort, one pass, and a `long`."
