---
problemId: cses-minimizing-coins
title: Minimizing Coins
source: cses
sourceUrl: https://cses.fi/problemset/task/1634
difficulty: medium
patterns: [dp, knapsack, unbounded-knapsack, 1d-dp, memoization]
relatedLessons: [a11-1d-dp, a11-knapsack, a11-memoization, a11-tabulation, a10-local-vs-global, a1-recursion]
companies: []
timeToSolve: 30
---

## 1. Problem restatement

You have n kinds of coins with different positive values, and as many coins of each kind as you like. You want to pay the sum x exactly. Print the smallest number of coins that does it. If no choice of coins gives exactly x, print -1.

**Example 1** (the CSES example)

- Input: `3 11` and then `1 5 7`
- Output: `3`
- Why: 5 + 5 + 1 = 11. No two coins from this list add up to 11.

**Example 2** (an extra example)

- Input: `2 10` and then `3 6`
- Output: `-1`
- Why: every sum of threes and sixes is divisible by 3, and 10 is not.

**What the problem statement guarantees**

- 1 ≤ n ≤ 100, and 1 ≤ x ≤ 10^6.
- The coin values are distinct integers from 1 to 10^6.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. You pay with coins every day, and the method you use at the till is probably the first idea that comes to mind. Test it before you trust it.

**How to practise**

1. Set a timer for 30 minutes and talk out loud.
2. Solve `1 5 7` with x = 11 by hand, using your everyday method. Compare it with the expected output.
3. Solve `3 5` with x = 9 the same way.
4. Write down the best number of coins for every sum from 0 to 11 with the coins 1, 5 and 7.
5. Write a program, and estimate its number of steps for 100 coins and x = 1,000,000.
6. Decide what your program stores for a sum that cannot be paid.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Look at a best payment for 11 and take away one coin. What do you know about the coins that are left?

> [!HINT] Hint 2: the kind of tool you need
> The coins that are left are a best payment for a smaller sum. There are only x smaller sums. Work out each of them once, and keep the result.

> [!HINT] Hint 3: almost the whole plan
> Keep an array with the fewest coins for each sum. Sum 0 needs 0 coins. Go through the sums from 1 to x. For each sum, try every coin that fits: read the entry for the sum minus this coin, and add 1. Keep the smallest result. If nothing fits, store a very large number that means "impossible".

**Check yourself before revealing the walkthrough**

- [ ] `1 5 7` with x = 11 gives 3, not 5
- [ ] `3 5` with x = 9 gives 3, not -1
- [ ] `3 6` with x = 10 gives -1, and not a strange negative number
- [ ] The single coin 1 with x = 1,000,000 gives 1000000
- [ ] I can say why my "very large number" does not overflow

## 3. Interview script: understand the problem (≈3 min)

**Me:** I have n kinds of coins and pay the sum x with as few coins as possible. May I use the same kind several times?

**Interviewer:** Yes, as often as you like.

**Me:** This is called an **unbounded** choice: taking a coin doesn't use it up. And I must hit x exactly, without change?

**Interviewer:** Exactly x.

**Me:** Then it may be impossible, because there's no guarantee that a coin of value 1 exists. In that case I print -1. My everyday method is to pay with the largest coin that fits, again and again. Let me test it.

```text
coins 1 5 7, x = 11
  largest coin first     7 + 1 + 1 + 1 + 1      5 coins
  better                 5 + 5 + 1              3 coins

coins 3 5, x = 9
  largest coin first     5 + 3, then 1 is left  stuck
  better                 3 + 3 + 3              3 coins
```

**Me:** It fails in both ways: it can give too many coins, and it can miss a payment that exists. A rule that always takes what looks best at the moment is called **greedy**. It works for many real currencies, but not for every set of coins.

**Interviewer:** So what do you do instead?

**Me:** I don't know which coin belongs to the best payment. So I have to try them all, and find a way not to repeat work. How large are the numbers?

**Interviewer:** Up to 100 kinds, x up to a million, one second.

**Me:** 100 times a million is 10^8 small steps. That's about the most I can afford, so the inner step must be short.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ x ≤ 10^6 | One array entry per sum is fine: 10^6 + 1 `int` values are about 4 MB. A recursion could get 10^6 calls deep, which is not fine. |
| 1 ≤ n ≤ 100 | All pairs of sum and coin are 10^8. This fits, but nothing much larger does. |
| 1 ≤ c ≤ 10^6 | A coin can be larger than x. I have to check that before I use it. Every coin is at least 1, so each coin makes the remaining sum smaller. |
| The values are distinct | No kind appears twice. My solution would survive duplicates too. |
| Print -1 if it is impossible | I need a mark for "this sum cannot be paid". |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Each kind may be used any number of times | After taking a 5, I may take a 5 again. So the remaining sum is all I need to know. |
| The sum must be exact | A sum with no payment must never look like a payment with few coins. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The coins are not sorted | The statement does not promise an order, so I don't use one. |
| Only the number of coins is wanted | Naming the coins needs one more array. I offer it as a follow-up. |

### Edge cases I will keep in mind

- The sum is itself a coin: `1 5 7` with x = 5, answer 1.
- No payment exists although small coins do: `3 6` with x = 10, answer -1.
- Every coin is larger than x: the coin 1,000,000 with x = 1, answer -1.
- Largest coin first gets stuck: `3 5` with x = 9, answer 3.
- The smallest input: the coin 1 with x = 1, answer 1.
- The largest possible answer: the coin 1 with x = 1,000,000.

## 4. Think out loud: from first idea to best solution

> "Largest coin first is wrong, so I try every coin as the last one. What's left is the same question with a smaller sum. This recursion is right but repeats itself. There are only x + 1 different sums, so I store the result for each. Then I replace the recursion by a loop from small to large sums. The one new thing here is the sum that can't be paid: it needs a value that behaves well when I add 1 and take a minimum."

Storing the answer for each smaller question once is **dynamic programming**. [[cses-dice-combinations|Dice Combinations]] introduces it step by step: the state, the repeated subproblems, the table. Here I keep that part short and spend the time on what is new: a minimum instead of a count, and impossible sums.

### Approach 1: Try every coin as the last one (too slow)

#### What I say out loud

> "Let fewest(s) be the smallest number of coins with the sum s. For s = 0 it's 0: no coin at all. Otherwise some coin c was put down last, and before it the coins had the sum s − c. So I try every c that fits, ask for fewest(s − c), and add 1. If no coin works, the result is infinity, which means impossible."

#### Intuition

Greedy commits to one coin. The recursion commits to none: it tries all of them and compares. These are all calls for the sum 6 with the coins 1, 5 and 7. An arrow shows the coin that is taken away.

```mermaid title="All calls of fewest(6) with the coins 1, 5, 7"
flowchart TD
    A["fewest(6) = 2"] -->|1| B["fewest(5) = 1"]
    A -->|5| C["fewest(1) = 1, again"]
    B -->|1| D["fewest(4) = 4"]
    B -->|5| E["fewest(0) = 0"]
    D -->|1| F["fewest(3) = 3"]
    F -->|1| G["fewest(2) = 2"]
    G -->|1| H["fewest(1) = 1"]
    H -->|1| I["fewest(0) = 0"]
    C -->|1| J["fewest(0) = 0"]
```

Notice the two arrows into `fewest(0)` that end short branches: 1 + 5 and 5 + 1. They are the same two coins in a different order. For the smallest number the order doesn't matter, so this is harmless here, but it is repeated work.

Now the impossible sums. I want a number INF with two properties. It must lose every comparison against a real answer. And `INF + 1` must still be a normal positive number, because the code adds 1 before it compares. The largest real answer is x coins, at most 1,000,000. So INF = 1,000,000,000 is safely larger, and INF + 1 is far below the largest `int`, which is 2,147,483,647.

#### Algorithm

1. If s is 0, return 0.
2. Set `best` to INF.
3. For each coin c ≤ s: replace `best` by `fewest(s - c) + 1` if that is smaller.
4. Return `best`. The main program prints -1 instead of INF.

#### Why it is correct

- **Nothing is missing:** a payment for s > 0 has at least one coin. I may call any of its coins the last one, say c. Then the others have the sum s − c. The loop tries this c.
- **The others are a best payment too:** if s − c could be paid with fewer coins, I could exchange them and get a better payment for s.
- **Impossible stays impossible:** if no coin fits, `best` stays INF. If a coin fits but the rest is impossible, the candidate is INF + 1, which is not smaller than INF. So the result is exactly INF, never INF + 1 or more. The value cannot creep upwards.
- **It ends:** every coin is at least 1, so s gets smaller with each call.

#### Dry run

Coins 1, 5, 7 and x = 11. This is the loop of the first call.

| Coin c | Call | Returns | Calls made for it | Candidate | `best` after |
|---|---|---|---|---|---|
| 1 | `fewest(10)` | 2 | 43 | 3 | 3 |
| 5 | `fewest(6)` | 2 | 10 | 3 | 3 |
| 7 | `fewest(4)` | 4 | 5 | 5 | 3 |

With the first call there are 59 calls. The program prints `3`. Notice the last row: the candidate 5 is the greedy payment, 7 + 1 + 1 + 1 + 1. It is tried, and it loses.

#### Java code

```java title="Approach 1: try every coin as the last one (only for small sums)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    static final int INF = 1_000_000_000;                   // "impossible"

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer st = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(st.nextToken());
        int x = Integer.parseInt(st.nextToken());
        int[] coins = new int[n];
        st = new StringTokenizer(in.readLine());
        for (int i = 0; i < n; i++) coins[i] = Integer.parseInt(st.nextToken());

        int best = fewest(x, coins);
        System.out.println(best == INF ? -1 : best);
    }

    /** The fewest coins with sum s, or INF if no coins have this sum. */
    static int fewest(int s, int[] coins) {
        if (s == 0) return 0;                               // no coin needed
        int best = INF;
        for (int c : coins) {                               // c = the last coin
            if (c <= s) best = Math.min(best, fewest(s - c, coins) + 1);
        }
        return best;
    }
}
```

#### Time complexity

**Exponential in x** as soon as there are two kinds of coins that are small compared with x. Every ordered way to pay ends in its own call for 0.

I counted the calls for the coins 1, 5, 7: 59 for x = 11, 34,309 for x = 30, and 27,511,258 for x = 50. Adding up the calls with a formula gives about 5 · 10^14 for x = 100. At a rough 10^8 simple steps per second, that is about two months.

#### Space complexity

**O(x / c)** for the call stack, where c is the smallest coin. With a coin of value 1 that is O(x). The coins themselves are the input.

#### The bridge to the next approach

> "For x = 50 there are 51 different sums and 27 million calls. The result for a sum doesn't depend on which coins I took before. So I'll store it. One detail is new: the result can be 'impossible', and I must store that as well. Otherwise I'd search in vain again and again."

### Approach 2: Remember each sum (only for sums that are not too large)

#### What I say out loud

> "I add an array `memo`. Two different things need a mark: 'not worked out yet' and 'worked out, but impossible'. For the first I use 0. That's safe, because every sum above 0 needs at least one coin. For the second I use INF."

#### Intuition

This is **[[a11-memoization|memoization]]**. The two marks are the part to be careful with.

```text
memo[s] = 0        nobody has asked for this sum yet      -> work it out
memo[s] = INF      worked out: this sum can't be paid     -> return INF
memo[s] = 4        worked out: 4 coins                    -> return 4
```

What if I stored only the possible sums? The answers would still be right. But take the coins 2, 4, 6 and an odd sum. Every sum on the way is odd and impossible, so nothing would ever be stored. For x = 41, I counted 266,079 calls without storing INF, and 58 calls with it.

#### Algorithm

1. Make an array `memo` with the places 0 to x, filled with zeros.
2. `remember(s)`: for s = 0 return 0. If `memo[s]` is not 0, return it.
3. Otherwise compute `best` as in Approach 1, store it in `memo[s]`, even if it is INF, and return it.

#### Why it is correct

It is the calculation of Approach 1. A stored value is the finished result of the same question, and the answer to a question depends only on s and on the coins, which don't change. The mark 0 can never be confused with a result, since the code answers s = 0 before it looks into the array.

#### Dry run

Coins 1, 5, 7 and x = 11. The recursion first goes down 11 → 10 → … → 1 → 0, because coin 1 is tried first. Then the sums are finished from small to large.

| Finished sum | Candidates (coin: rest + 1) | Stored | Calls so far |
|---|---|---|---|
| 1 | 1: 0 + 1 | 1 | 12 |
| 2 | 1: 1 + 1 | 2 | 12 |
| 3 | 1: 2 + 1 | 3 | 12 |
| 4 | 1: 3 + 1 | 4 | 12 |
| 5 | 1: 4 + 1, 5: 0 + 1 | 1 | 13 |
| 6 | 1: 1 + 1, 5: **1 read** + 1 | 2 | 14 |
| 7 | 1: 2 + 1, 5: **2 read** + 1, 7: 0 + 1 | 1 | 16 |
| 8 | 1: 1 + 1, 5: **3 read** + 1, 7: **1 read** + 1 | 2 | 18 |
| 9 | 1: 2 + 1, 5: **4 read** + 1, 7: **2 read** + 1 | 3 | 20 |
| 10 | 1: 3 + 1, 5: **1 read** + 1, 7: **3 read** + 1 | 2 | 22 |
| 11 | 1: 2 + 1, 5: **2 read** + 1, 7: **4 read** + 1 | 3 | 24 |

24 calls instead of 59. The program prints `3`.

#### Java code

```java title="Approach 2: remember each sum (only for small sums, because of the depth)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    static final int INF = 1_000_000_000;                   // "impossible"

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer st = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(st.nextToken());
        int x = Integer.parseInt(st.nextToken());
        int[] coins = new int[n];
        st = new StringTokenizer(in.readLine());
        for (int i = 0; i < n; i++) coins[i] = Integer.parseInt(st.nextToken());

        int best = remember(x, coins, new int[x + 1]);
        System.out.println(best == INF ? -1 : best);
    }

    /** The fewest coins with sum s, or INF. memo[s] == 0 means "not worked out yet". */
    static int remember(int s, int[] coins, int[] memo) {
        if (s == 0) return 0;
        if (memo[s] != 0) return memo[s];                   // a number of coins, or INF
        int best = INF;
        for (int c : coins) {
            if (c <= s) best = Math.min(best, remember(s - c, coins, memo) + 1);
        }
        memo[s] = best;                                     // INF is stored as well
        return best;
    }
}
```

#### Time complexity

**O(n · x).** Each sum is worked out once, with one step per coin. All calls come from these steps, plus the first one. For the coins 1, 5, 7 and x = 3,000 I counted 8,991 calls.

#### Space complexity

**O(x)** for the array, and up to **O(x) for the call stack**. With a coin of value 1, all x + 1 calls are open at the same time.

I tried this with the single coin 1, JDK 17 and default settings on my laptop. x = 12,000 worked. x = 15,000 worked in some runs and ended with a `StackOverflowError` in others. x = 20,000 always failed. The exact limit depends on the JVM and its settings, but 1,000,000 is far beyond it.

#### The bridge to the next approach

> "The number of steps is fine, but the depth isn't. In the dry run the sums were finished in the order 1, 2, 3, up to 11. Each one needs only smaller sums. So I can skip the way down and fill the array with a loop."

### Approach 3: Fill a table from small sums to large ones (recommended)

#### What I say out loud

> "`fewest[s]` is the smallest number of coins with the sum s, or INF. `fewest[0]` is 0. For each s from 1 to x I try every coin that fits, as the last coin, and take the smallest `fewest[s - c] + 1`. The entries I read belong to smaller sums, so they're final. At the end I print `fewest[x]`, or -1 if it's INF."

#### Intuition

This is **[[a11-tabulation|tabulation]]**: a loop fills the entries in an order in which everything needed is ready. With the coins 1, 5 and 7, every entry looks at three places: 1, 5 and 7 steps to the left.

```text
s            0   1   2   3   4   5   6   7   8   9  10  11
fewest[s]    0   1   2   3   4   1   2   1   2   3   2   ?
                             ^       ^               ^
                             11 - 7  11 - 5          11 - 1

fewest[11] = 1 + min(4, 2, 2) = 3
```

Notice that the row goes up and down: 4 needs four coins, 5 needs one. This is why greedy fails. Taking the 7 leaves the smallest rest, 4, but 4 is the most expensive of the three. The size of the rest says nothing about its price.

With impossible sums it looks like this, for the coins 3 and 5:

```text
s            0   1   2   3   4   5   6   7   8   9
fewest[s]    0   .   .   1   .   1   2   .   2   3      . means INF
                             ^       ^
                             9 - 5   9 - 3

fewest[9] = min(INF + 1, 2 + 1) = 3
```

Greedy takes the 5 and lands on 4, a sum that cannot be paid. The table has INF there, so this choice loses against the 3.

#### Algorithm

1. Make an array `fewest` with the places 0 to x. `fewest[0]` is 0.
2. For s from 1 to x: set `best` to INF. For each coin c ≤ s, take the smaller one of `best` and `fewest[s - c] + 1`. Store `best` in `fewest[s]`.
3. If `fewest[x]` is INF, print -1. Otherwise print it.

#### Why it is correct

**Invariant:** when the outer loop starts with s, the entries 0 to s − 1 hold the smallest number of coins for their sums, or INF if there is no payment.

- At the start this is true for the sum 0, which needs no coin.
- If s can be paid, a best payment has some last coin c ≤ s, and the other coins are a best payment for s − c. That entry is final. So `best` becomes at most the right value. It never gets smaller than that, because every candidate below INF stands for real coins.
- If s cannot be paid, then no s − c can be paid either, since adding c would give a payment for s. All candidates are INF + 1, and `best` stays INF.

**The 20-second version to say to the interviewer:**

> "Any payment for s has a last coin c, and the rest is a best payment for s minus c. I've already worked that out, because I go from small sums to large ones. So I try all coins and take the best rest plus one. Sums without a payment hold a big number that loses every minimum. That's x times n steps, 10^8 at most."

#### Dry run

Coins 1, 5, 7 and x = 11. A dash means that the coin does not fit.

| s | c = 1 | c = 5 | c = 7 | `fewest[s]` | One best payment |
|---|---|---|---|---|---|
| 0 | | | | 0 | no coin |
| 1 | 0 + 1 | – | – | 1 | 1 |
| 2 | 1 + 1 | – | – | 2 | 1 + 1 |
| 3 | 2 + 1 | – | – | 3 | 1 + 1 + 1 |
| 4 | 3 + 1 | – | – | 4 | 1 + 1 + 1 + 1 |
| 5 | 4 + 1 | 0 + 1 | – | 1 | 5 |
| 6 | 1 + 1 | 1 + 1 | – | 2 | 5 + 1 |
| 7 | 2 + 1 | 2 + 1 | 0 + 1 | 1 | 7 |
| 8 | 1 + 1 | 3 + 1 | 1 + 1 | 2 | 7 + 1 |
| 9 | 2 + 1 | 4 + 1 | 2 + 1 | 3 | 7 + 1 + 1 |
| 10 | 3 + 1 | 1 + 1 | 3 + 1 | 2 | 5 + 5 |
| 11 | 2 + 1 | 2 + 1 | 4 + 1 | 3 | 5 + 5 + 1 |

The program prints `3`.

#### Java code

```java title="Approach 3: fill a table from small sums to large ones (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    static final int INF = 1_000_000_000;                   // "impossible"

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer st = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(st.nextToken());
        int x = Integer.parseInt(st.nextToken());
        int[] coins = new int[n];
        st = new StringTokenizer(in.readLine());
        for (int i = 0; i < n; i++) coins[i] = Integer.parseInt(st.nextToken());

        int[] fewest = new int[x + 1];                      // fewest[s] = fewest coins with sum s
        for (int s = 1; s <= x; s++) {                      // fewest[0] stays 0
            int best = INF;
            for (int c : coins) {                           // c = the last coin
                if (c <= s) best = Math.min(best, fewest[s - c] + 1);
            }
            fewest[s] = best;
        }
        System.out.println(fewest[x] == INF ? -1 : fewest[x]);
    }
}
```

#### Time complexity

**O(n · x).** The outer loop runs x times, the inner one n times, and each round does a comparison, one array read and a minimum. In the worst case that is 100 · 10^6 = 10^8 rounds.

By the rough guide of 10^8 simple steps per second, this would be right at the limit of one second. The rounds are very short, though. On my laptop (Apple M2 Pro, JDK 17) the whole program took about 0.07 to 0.11 seconds for three inputs with 100 coins and x = 10^6. This is one machine, not the judge, so I take it as a sign that there is some room, not as a promise.

#### Space complexity

**O(x)**: 10^6 + 1 `int` values, about 4 MB. There is no recursion.

#### The bridge to the next approach

> "This is the answer I'd give. There's one more thing worth knowing. I went through the sums outside and the coins inside. For a minimum, I can also swap the two loops. Then I handle one kind of coin completely before the next one. It isn't better in theory, but it has its own uses, and the counting versions of this problem depend on this difference."

### Alternative: One kind of coin at a time

#### What I say out loud

> "Now the outer loop goes over the coins. `fewest[s]` means: the fewest coins with the sum s, if I may only use the kinds I've seen so far. A new kind c can improve an entry: take one coin c, plus the best payment for s − c. I go through the sums upwards, so that the entry for s − c may already contain coins of the kind c. That's how I allow several coins of the same kind."

#### Intuition

Here is the row after each kind of coin, for x = 11.

```text
s            0   1   2   3   4   5   6   7   8   9  10  11
no coin      0   .   .   .   .   .   .   .   .   .   .   .
coin 1       0   1   2   3   4   5   6   7   8   9  10  11
coin 5       0   1   2   3   4   1   2   3   4   5   2   3
coin 7       0   1   2   3   4   1   2   1   2   3   2   3
```

Notice the row for coin 5. At s = 10 it holds 2, for 5 + 5. The loop had reached s = 5 before, had written a 1 there, and read this new 1 at s = 10. Going upwards is what makes the choice unbounded. If the loop went downwards, each kind could be used only once. For problems with single items, this is what you want: see [[cses-book-shop|Book Shop]].

#### Algorithm

1. Fill `fewest` with INF, and set `fewest[0]` to 0.
2. For each coin c, and for s from c up to x: replace `fewest[s]` by `fewest[s - c] + 1` if that is smaller.
3. Print `fewest[x]`, or -1 for INF.

#### Why it is correct

**Invariant:** after a kind of coin has been handled, every entry is right for the kinds seen so far.

Take a best payment for s with the kinds seen so far, including the new kind c. If it doesn't use c, the old entry is already right. If it uses c, take away one coin c. The rest is a best payment for s − c with the same kinds, and because the loop goes upwards, that entry has already been updated for c. So the minimum of the two cases is right. After the last kind, all coins are allowed.

#### Dry run

The step of coin 5, with x = 11. The old row is 0 1 2 3 4 5 6 7 8 9 10 11.

| s | Old entry | `fewest[s - 5] + 1` | New entry |
|---|---|---|---|
| 5 | 5 | 0 + 1 | 1 |
| 6 | 6 | 1 + 1 | 2 |
| 7 | 7 | 2 + 1 | 3 |
| 8 | 8 | 3 + 1 | 4 |
| 9 | 9 | 4 + 1 | 5 |
| 10 | 10 | 1 + 1, from the **new** entry for 5 | 2 |
| 11 | 11 | 2 + 1, from the **new** entry for 6 | 3 |

Coin 7 then changes 7 (3 → 1), 8 (4 → 2) and 9 (5 → 3). The entry for 11 stays 3, because 7 + 1 + 1 + 1 + 1 is no improvement. The program prints `3`.

#### Java code

```java title="Alternative: one kind of coin at a time"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.Arrays;
import java.util.StringTokenizer;

public class Main {
    static final int INF = 1_000_000_000;                   // "impossible"

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer st = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(st.nextToken());
        int x = Integer.parseInt(st.nextToken());
        int[] coins = new int[n];
        st = new StringTokenizer(in.readLine());
        for (int i = 0; i < n; i++) coins[i] = Integer.parseInt(st.nextToken());

        int[] fewest = new int[x + 1];                      // with the coins used so far
        Arrays.fill(fewest, INF);
        fewest[0] = 0;
        for (int c : coins) {                               // allow one more kind of coin
            for (int s = c; s <= x; s++) {
                fewest[s] = Math.min(fewest[s], fewest[s - c] + 1);
            }
        }
        System.out.println(fewest[x] == INF ? -1 : fewest[x]);
    }
}
```

#### Time complexity

**O(n · x)**, more exactly the sum of x − c + 1 over all coins c ≤ x. A coin close to x costs almost nothing, and a coin above x costs nothing at all.

The memory is read in order, in two places that move side by side, which suits a processor's cache. I expected a clear gain from that, and measured it: about 0.05 to 0.11 seconds on my laptop for the same three inputs. It was faster for coins spread up to 10^6, and slower for the coins 1 to 100. A likely reason for the second result: with a small c, each step waits for an entry that was written only a few steps before. So the loop order is no reason to worry about speed here.

#### Space complexity

**O(x)**: the same array of about 4 MB.

## 5. Comparison table

n = the number of kinds of coins, x = the wanted sum. No approach depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Try every coin as the last one | exponential in x | exponential in x | O(x) call stack |
| 2. Remember each sum | O(n · x) | O(n · x) | O(x) array, calls up to x deep |
| 3. Fill a table over the sums | O(n · x) | O(n · x) | O(x) array |
| Alternative: one kind at a time | O(n · x) | O(n · x) | O(x) array |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Try every coin as the last one | It is the definition of the problem | Hopeless from about x = 60 | To explain the idea, and as a reference in tests |
| 2. Remember each sum | Asks only for sums that can come up | Overflows the call stack for large x | If the smallest coin is large compared with x, so that the depth is small |
| 3. Fill a table over the sums | Short; the meaning of an entry never changes | Works out every sum up to x | The answer in an interview |
| Alternative: one kind at a time | A new kind of coin can be added later in O(x) | An entry is not final until all coins are done | If kinds of coins arrive one after the other |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. Say first why greedy fails, with 11 = 7 + 1 + 1 + 1 + 1. Then give the recursion in one sentence, and write the table.

**Is it optimal?** It uses 10^8 short steps in the worst case, which fits the limit. I can't claim that it is the best possible in theory. Faster methods exist for special cases, and they are not expected here. Reading the input alone takes only n steps, so there is no simple argument that n · x steps are needed.

**When another one is better in practice:** the alternative, if a program keeps the table and gets a new kind of coin from time to time. For real currencies such as 1, 2, 5, 10, 20, 50, greedy is right and needs almost no time. But that is a property of these values, and it has to be proved for each currency.

**Where to stop:** after Approach 3. Don't try to save the 4 MB.

## 7. Interview script: code it and test it

### What I say while coding

> "First the comment: `fewest[s]` is the fewest coins with the sum s, or INF. Everything else follows from this sentence."

> "INF is a billion. A real answer is at most a million coins, so INF is larger than any of them. And INF plus 1 still fits in an `int`. I don't use `Integer.MAX_VALUE`, because plus 1 would turn it into the smallest negative number."

> "The array has x + 1 places, for the sums 0 to x. `fewest[0]` stays 0."

> "`c <= s` protects the index. A coin can be larger than the sum, even larger than x."

> "At the end I translate INF into -1. Inside the table I never store -1, because a minimum would prefer it."

### Testing out loud

**A normal case, `1 5 7` with x = 11:** the rests are 10, 6 and 4, with 2, 2 and 4 coins. The best is 2 + 1 = 3. It prints `3`. Correct.

**The sum is a coin, x = 5:** c = 5 reads `fewest[0]` = 0 and gives 1. It prints `1`. Correct.

**No payment exists, `3 6` with x = 10:** the rests are 7 and 4. Both hold INF, so the candidates are INF + 1, and `best` stays INF. It prints `-1`. Correct.

**Every coin is too large, coin 1,000,000 with x = 1:** no coin passes the test `c <= s`, so `best` stays INF. It prints `-1`. Correct.

**Greedy gets stuck, `3 5` with x = 9:** the rest 6 holds 2, and the rest 4 holds INF. It prints `3`. Correct.

**The smallest input, coin 1 with x = 1:** it reads `fewest[0]` and prints `1`. Correct.

**The largest answer, coin 1 with x = 1,000,000:** every entry is one more than the one before. It prints `1000000`, still far below INF. Correct.

**Official tests:** Approach 3 and the alternative pass all 12 CSES tests stored with this site. Approach 2 passes 11 of them, and overflows the call stack on the single coin 1 with x = 1,000,000. Approach 1 passes nine: it overflows on the same test, and it is too slow for the two tests with ten coins.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | Any number of each coin, exact sum, -1 |
| Greedy | 4 min | Two counterexamples: too many coins, and stuck |
| Recursion | 5 min | The last coin, sum 0, the meaning of INF |
| Table | 7 min | Meaning of an entry, order, 10^8 steps |
| Code | 6 min | Two loops and the translation to -1 |
| Test | 5 min | 11, 10 with 3 and 6, a coin that is too large |
| Swapped loops | 4 min | One kind at a time |
| Challenges and follow-ups | 9 min | Infinity, naming the coins, limited coins |
| Reserve | 2 min | |

**Where the time should go:** into the counterexample for greedy, and into the infinity. These are the two points where candidates lose.

**If you get stuck:**

1. Fill in the row for the coins 1, 5, 7 by hand, up to 11. Ask yourself for each entry which entries you looked at.
2. If your answers are negative, look at your value for "impossible" and what happens when you add 1.
3. If you still believe in greedy, test it with the coins 3 and 5 and the sum 9.

## 9. Interviewer challenges

### About the method

#### Greedy works for euros and dollars. Why not here?

**What they are testing:** whether you can say what is special about a coin system, and don't stop at "greedy is wrong".

**How to reason:** find the moment when the greedy choice does damage. What does it leave behind?

**What I say:** "For 11 with 1, 5, 7, greedy takes the 7 and leaves 4. A rest of 4 costs four coins. The 5 leaves 6, which is larger but costs only two coins. Greedy looks at the size of the rest, not at its price. With the usual euro coins this conflict doesn't come up. But I can't assume that for arbitrary values. For the coins 1, 5, 7, greedy gives a wrong number for 26 of the sums from 1 to 100."

**Nuance:** a set of coins for which greedy is always right is called canonical. If the interviewer promises such a set, greedy is the better answer. The general difference between locally best and globally best choices is in [[a10-local-vs-global|Local vs Global Optimum]].

#### Does the order of the two loops matter?

**What they are testing:** whether you know what each order means.

**How to reason:** write down what an entry means in the middle of the program, for both orders.

**What I say:** "Not for the result here. With the sums outside, an entry is final as soon as it's written. With the coins outside, an entry is right for the coins seen so far, and becomes final at the end. A payment is found in both orders, and a minimum doesn't care how often it is found."

**Nuance:** if we count payments instead of minimizing, it does matter how often a payment is found. Then the sums outside count 1 + 5 and 5 + 1 as two ways, and the coins outside count them as one. That is the difference between [[cses-coin-combinations-i|Coin Combinations I]] and [[cses-coin-combinations-ii|Coin Combinations II]].

### About the impossible sums

#### Why not use `Integer.MAX_VALUE` as infinity?

**What they are testing:** overflow, in a place where nobody looks.

**How to reason:** follow one impossible entry through the line with the minimum.

**What I say:** "The code computes `fewest[s - c] + 1`. With `Integer.MAX_VALUE` this wraps around to −2,147,483,648, and the minimum takes it with pleasure. I tried it: for the coins 3 and 6 with x = 10, the program prints −2147483647. The CSES example still gives the right answer, because with a coin of value 1 there are no impossible sums."

**Nuance:** the alternative is a check `if (fewest[s - c] != INF)` before adding. It is correct too, but it is one more thing to forget. A smaller infinity needs no check.

#### Could you use x itself as infinity? No payment needs more than x coins.

**What they are testing:** careful thinking about bounds.

**How to reason:** can a real answer be equal to the mark?

**What I say:** "No, because x coins is a possible answer. With the single coin 1, the real answer is x. If INF were x, I couldn't tell the two apart, and the program would print −1. I checked that for x = 1. x + 1 is the smallest value that works."

**Nuance:** x + 1 is a good choice too, and many people use it. It has the advantage that it can't overflow for any x below the largest `int` minus 1.

## 10. Follow-up questions the interviewer might ask

**"Print the coins, not only their number."**
Store in a second array which coin gave the minimum for each sum. Then walk back from x: print the coin, subtract it, and go on until 0. O(n · x) time and O(x) space. The walk back takes as many steps as the answer has coins.

**"Each coin exists only once."**
Now taking a coin uses it up. Go through the coins outside, and through the sums inside **from large to small**, so that `fewest[s - c]` doesn't contain this coin yet. O(n · x) time, O(x) space. The reason for the direction is explained in [[cses-book-shop|Book Shop]].

**"How many ways are there to pay x?"**
Replace the minimum by a sum, and INF by 0. Then you must decide whether the order counts. O(n · x) time, O(x) space for both versions: [[cses-coin-combinations-i|with order]] and [[cses-coin-combinations-ii|without order]].

**"There are many questions with different x, for the same coins."**
Fill the table once up to the largest x. Every question is then one array read. O(n · x) time for the preparation, O(1) per question.

**"The answer is always small, say at most 10 coins. Can you use that?"**
Search level by level: all sums that can be paid with one coin, then with two coins, and so on, and stop when x appears. This is a [[a8-bfs|breadth-first search]] over the sums. It is still O(n · x) time in the worst case and O(x) space, but it can stop early. [[nc-coin-change|Coin Change]] and [[nc-perfect-squares|Perfect Squares]] show it.

**"x is up to 10^12, but the coins are small."**
A table over all sums is impossible. For very large x, a best payment uses mostly the largest coin C. Its other coins number fewer than C: among any C of them, some have a sum divisible by C, and these can be exchanged for fewer coins of the value C. So it is enough to keep a cheapest payment for each remainder modulo C, which is a shortest-path problem with C places (for x of at least C², so that the other coins always fit). O(n · C) steps up to a logarithmic factor with Dijkstra's algorithm, O(C) space.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Taking the largest coin first.** For `1 5 7` and 11 it gives `5` instead of `3`. For `3 5` and 9 it finds nothing, although 3 + 3 + 3 works (both verified).
- **Sorting the coins and hoping.** Sorting changes nothing about the counterexamples. The table doesn't need it.
- **Treating "impossible" as 0 or −1 inside the table.** A minimum prefers small numbers. With −1 stored for impossible sums, the coins 5 and 7 with x = 8 give `0` (verified).
- **Putting the coins used so far into the state.** The supply is unlimited, so the remaining sum is enough.

### Implementation mistakes

> [!MISTAKE] `Integer.MAX_VALUE` plus 1
> With `Integer.MAX_VALUE` as infinity, the coins 3 and 6 with x = 10 give `-2147483647` (verified). The CSES example still passes, so a test without a coin of value 1 is needed to find this.

- **Leaving the array full of zeros in the version with the coins outside.** Then every entry stays 0, and the program prints `0` for the CSES example (verified). In Approach 3 this can't happen, since each entry is overwritten.
- **Going downwards through the sums.** Then each kind of coin is used at most once. For `1 5 7` and 11 the entry stays INF (verified), and the program prints `-1`.
- **Forgetting to translate INF.** The program prints `1000000000` for an impossible sum.
- **Not storing INF in the recursion with memory.** The answers are right, but impossible sums are searched again and again: 266,079 calls instead of 58 for the coins 2, 4, 6 and x = 41.
- **An array with x places.** Then `fewest[x]` doesn't exist.

## 12. Pattern recognition

**The pattern:** unbounded knapsack with a minimum. There is a total to be reached, a list of pieces that can be used any number of times, and one table entry per total. The lesson [[a11-knapsack|Knapsack]] shows the whole family.

**Signals in the problem statement:**

- "Fewest", "minimal number of", together with a sum that must be hit exactly.
- The pieces may be reused. Nothing is said about a limited supply.
- The total is small enough for an array, and the product of the total and the number of pieces is about 10^8 or less.
- "If it is not possible, print -1": the table needs an infinity.

**Related problems in this list:**

- [[nc-coin-change|Coin Change]]: the same task on LeetCode, with coins up to 2^31 − 1 and an amount that may be 0.
- [[nc-perfect-squares|Perfect Squares]]: the coins are 1, 4, 9, 16, …, and every sum is possible.
- [[cses-removing-digits|Removing Digits]]: the allowed steps depend on the number, and there greedy is right.
- [[cses-coin-combinations-i|Coin Combinations I]] and [[cses-coin-combinations-ii|Coin Combinations II]]: count the ways instead of minimizing.
- [[cses-book-shop|Book Shop]]: every piece can be used only once.

**Takeaway:** if you can't know which piece is right, try each one as the last, and let a table answer the rest. Give impossible states a value that loses every comparison and survives a plus 1.

## 13. 60-second revision card

**Key insight:** a best payment for s is one coin c plus a best payment for s − c.

**Invariant:** when s is worked out, all smaller sums hold their final number of coins, or INF.

**Complexity:** O(n · x) time, up to 10^8 short steps. O(x) space, about 4 MB.

**Code skeleton:**

```java title="Minimizing Coins with a table"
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
        int x = numbers(in)[1], INF = 1_000_000_000;
        int[] coins = numbers(in), fewest = new int[x + 1];
        for (int s = 1; s <= x; s++) {
            int best = INF;
            for (int c : coins) {
                if (c <= s) best = Math.min(best, fewest[s - c] + 1);
            }
            fewest[s] = best;
        }
        System.out.println(fewest[x] == INF ? -1 : fewest[x]);
    }
}
```

**Main traps:**

- Greedy is wrong for general coins.
- INF + 1 must not overflow, and INF must be larger than x.
- A coin can be larger than the sum.
- Print -1 instead of INF, but never store -1.

**What to say in one breath:** "Some coin c is the last one, and the rest is a best payment for s minus c. I fill a table from sum 1 to x, try all coins for each sum, and keep the smallest rest plus one. Impossible sums hold a billion, which loses every minimum. That's n times x steps."
