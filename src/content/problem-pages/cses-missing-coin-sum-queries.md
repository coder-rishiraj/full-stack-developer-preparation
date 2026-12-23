---
problemId: cses-missing-coin-sum-queries
title: Missing Coin Sum Queries
source: cses
sourceUrl: https://cses.fi/problemset/task/2184
difficulty: hard
patterns: [range-queries, greedy, offline-queries, persistent-segment-tree, sparse-table]
relatedLessons: [a10-sorting-greedy, a12-segment-trees, a12-sparse-tables, a2-prefix-suffix, a13-powers-of-two]
companies: []
timeToSolve: 55
---

## 1. Problem restatement

You have n coins in a row, numbered 1 to n. Each coin has a positive whole value. Now come q questions. Each one names a range from a to b. You may use only the coins a to b, and each of them at most once. Which is the smallest positive sum that you cannot make?

**Example 1** (the CSES example)

```text
Input                 Output
5 3
2 9 1 2 7
2 4                   4
4 4                   1
1 5                   6
```

With the coins 9, 1, 2 you can make 1, 2 and 3 = 1 + 2, but not 4. With the single coin 2 you cannot make 1. With all coins 2, 9, 1, 2, 7 you can make 1 to 5, but not 6.

**Example 2** (an extra example)

- Input: `8 4`, then the coins `6 1 20 3 1 2 9 4`, then the questions `2 8`, `4 7`, `1 3`, `3 3`
- Output: `41`, `7`, `2`, `1`
- Why: the coins 2 to 8 are 1, 20, 3, 1, 2, 9, 4. They can make everything up to their total of 40. The coins 4 to 7 are 3, 1, 2, 9. They can make 1 to 6, but not 7. The coins 1 to 3 are 6, 1, 20, and 2 is missing. With the coin 20 alone, 1 is missing.

**What the problem statement guarantees**

- 1 ≤ n, q ≤ 2 · 10^5.
- 1 ≤ x_i ≤ 10^9.
- 1 ≤ a ≤ b ≤ n, so there is always at least one coin.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. The version with one question and all coins is a good warm-up. Solve it first if you don't know it.

**How to practise**

1. Set a timer for 55 minutes and talk out loud.
2. Take the coins 1, 1, 2, 3, 4, 9, 20 and add them one by one. After each coin, write down which sums you can make.
3. Now find the answer without putting the coins in order. Which coins can you safely use if you know that all sums up to 4 work?
4. How often do you have to repeat that step for the largest inputs?
5. Test with no coin of value 1, with only ones, and with the coins 1, 2, 4, 8.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Suppose you can make every sum from 0 to r. Then each coin with a value of at most r + 1 is useful right now. You can add all of them at once. What is the new r? What if there is no new coin?

> [!HINT] Hint 2: the kind of tool you need
> The number r grows very fast, so few such rounds are needed. Each round asks for the sum of all small coins in a range. A tree with one version per prefix can answer this. Or look for a way to need even less: put the coins into groups 1, 2–3, 4–7, 8–15, … by their size.

> [!HINT] Hint 3: almost the whole plan
> Handle the groups from small to large, for all questions together. For a question, `reach` is the sum of all its coins from smaller groups. Look at the smallest coin of the new group inside the range. If it is at most `reach + 1`, then all coins of this group fit, and you add their sum. If it is larger, `reach + 1` can never be made. The sum comes from prefix sums over the group, the smallest coin from a table for range minimums. The answer is `reach + 1`.

**Check yourself before revealing the walkthrough**

- [ ] Example 1 gives 4, 1, 6
- [ ] A range without a coin of value 1 gives 1
- [ ] The coins 1, 2, 4, 8 give 16
- [ ] I can say why a coin larger than `reach + 1` never helps
- [ ] I can say how many rounds or groups a question needs at most

## 3. Interview script: understand the problem (≈5 min)

**Me:** Each coin can be used once, and only the coins a to b count. The sum 0 is not asked for, since the answer is the smallest positive one.

**Interviewer:** Right.

**Me:** Let me first solve it for one set of coins: 1, 20, 3, 1, 2, 9, 4. I put them in order and watch which sums I can make.

```text
coin added      sums I can make
(none)          0
1               0 .. 1
1               0 .. 2
2               0 .. 4
3               0 .. 7
4               0 .. 11
9               0 .. 20        9 <= 11 + 1, so no hole
20              0 .. 40        20 <= 20 + 1, so no hole
```

**Me:** The sums always form one block from 0 to some number. I call it the reach r. If I add a coin c, I can make the old sums 0..r, and also c..c + r. If c is at most r + 1, the two blocks touch, and the new reach is r + c.

**Interviewer:** And if c is larger than r + 1?

**Me:** Then r + 1 stays a hole. The coins used so far add up to only r. All other coins are at least as large as c, so each one alone is too large. The answer is r + 1.

**Interviewer:** Good. That's the known problem for one set. Now you have 200,000 ranges.

**Me:** Yes, and sorting each range is too slow. So I need the same answer without sorting. Let me think about what the sorted order gives me: at each moment it tells me whether there is a coin of at most r + 1 that I haven't used.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| n, q ≤ 2 · 10^5 | Touching all coins of each range can take 4 · 10^10 steps. I need at most some hundred steps per question. |
| x_i ≤ 10^9 | All coins together can make 2 · 10^14, so the reach needs `long`. Values are below 2^30. |
| x_i ≥ 1 | Coins are positive. A coin that is larger than a sum can't be part of it. |
| 1 ≤ a ≤ b ≤ n | No empty range. |
| Time limit 1 s | Up to 600,002 numbers to read: fast input. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Each coin is used at most once | Two coins of value 1 make 2, but one coin doesn't. |
| The coins are not given in order | The greedy rule for sorted coins can't be used directly. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| Questions may be answered in any order, or all together | They are all in the input, and they don't change the coins. |
| Equal values can appear many times | Then a group of equal coins is taken as a whole. |

### Edge cases I will keep in mind

- One coin with value 1: the answer is 2.
- No coin with value 1: the answer is 1.
- Only ones: the answer is the number of coins plus 1.
- Powers of two: the reach doubles each time.
- A hole directly after the first coin: `1 3`.
- Each coin is exactly as large as allowed: `1 2 3 7 14`.
- An answer above the limit of `int`.

## 4. Think out loud: from first idea to best solution

> "For one range I know the rule with sorted coins. Sorting is only needed to find the coins of at most r + 1. If I take all of them in one round, I don't need an order inside the round, and the reach grows so fast that few rounds are enough. Each round is a range question that a tree can answer. In the end I look for rounds that don't depend on the question. Groups by powers of two do that."

All programs use the input of Example 2 in their dry runs: the coins `6 1 20 3 1 2 9 4`.

### Approach 1: Sort each range (too slow)

#### What I say out loud

> "For each question I copy the coins a to b and sort them. Then I add them one by one while each one is at most reach + 1."

#### Intuition

This is [[cses-missing-coin-sum|Missing Coin Sum]], once per question. That page explains the rule in more detail. The table in section 3 is the picture.

#### Algorithm

1. Copy the coins of the range and sort the copy.
2. Start with `reach = 0`.
3. For each coin in increasing order: if it is larger than `reach + 1`, stop. Otherwise add it to `reach`.
4. Print `reach + 1`.

#### Why it is correct

**Invariant:** the coins added so far can make exactly the sums 0 to `reach`, and `reach` is their total.

- A coin c ≤ `reach + 1` extends the block: the sums with c are c to `reach + c`, and they begin at most one after the old block.
- If c > `reach + 1`, the sum `reach + 1` can't use c or any later coin, since they are too large. The coins before c make at most `reach`. So `reach + 1` is impossible.
- If all coins are used, more than their total is impossible.

#### Dry run

| Question | Sorted coins | `reach` after each coin | Stop | Answer |
|---|---|---|---|---|
| `2 8` | 1, 1, 2, 3, 4, 9, 20 | 1, 2, 4, 7, 11, 20, 40 | no coin left | 41 |
| `4 7` | 1, 2, 3, 9 | 1, 3, 6 | 9 > 7 | 7 |
| `1 3` | 1, 6, 20 | 1 | 6 > 2 | 2 |
| `3 3` | 20 | | 20 > 1 | 1 |

#### Java code

```java title="Approach 1: sort each range (only for small inputs)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.Arrays;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), q = read(in);
        int[] x = new int[n + 1];                           // coins 1..n
        for (int i = 1; i <= n; i++) x[i] = read(in);

        StringBuilder out = new StringBuilder();
        for (int k = 0; k < q; k++) {
            int a = read(in), b = read(in);
            out.append(sortAndWalk(x, a, b)).append('\n');
        }
        System.out.print(out);
    }

    /** The smallest sum that the coins a..b cannot make. */
    static long sortAndWalk(int[] x, int a, int b) {
        int[] coins = Arrays.copyOfRange(x, a, b + 1);
        Arrays.sort(coins);
        long reach = 0;                                     // all sums from 0 to reach can be made
        for (int coin : coins) {
            if (coin > reach + 1) break;                    // nobody can fill the hole at reach + 1
            reach += coin;
        }
        return reach + 1;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(q · m log m)**, where m is the length of the longest range, so O(q · n log n) in the worst case. The copies alone take up to 4 · 10^10 steps. At a rough 10^8 simple steps per second, that is several minutes, even before the sorting.

#### Space complexity

**O(m)** for the copy of the range.

#### The bridge to the next approach

> "Sorting puts all coins in order, also the large ones that I never use. What do I really need? Only the coins of at most reach + 1. And if several coins are that small, their order doesn't matter: I may add them all at once. So one round is: sum up all coins of at most reach + 1 in the range."

### Approach 2: Rounds without sorting (too slow)

#### What I say out loud

> "I start with reach 0. In each round I add up all coins in the range with a value of at most reach + 1. That sum is my new reach. When the sum doesn't grow any more, I'm finished."

#### Intuition

Here are the rounds for the question `2 8`. The number in brackets is the limit, reach + 1.

```text
coins                       1  20  3  1  2  9  4       new reach
round 1   limit 1           1  .   .  1  .  .  .       2
round 2   limit 3           1  .   3  1  2  .  .       7
round 3   limit 8           1  .   3  1  2  .  4       11
round 4   limit 12          1  .   3  1  2  9  4       20
round 5   limit 21          1  20  3  1  2  9  4       40
round 6   limit 41          the same coins             40, stop
```

Notice that no round needs an order. And notice how fast the last column grows. That is no accident, and it is the most important fact on this page.

**How fast does the reach grow?** Call the reach after round k R(k). A coin that is new in round k + 1 was too large in round k. So its value is at least R(k − 1) + 2. This gives:

R(k + 1) ≥ R(k) + R(k − 1) + 2

These are Fibonacci numbers: R(k) + 2 is at least 2, 3, 5, 8, 13, 21, … So the reach at least doubles every two rounds. When it has passed 10^9, all coins of the range are in, and one more round shows that nothing changes. With the exact Fibonacci numbers, this gives **at most 44 rounds**, for every input.

#### Algorithm

1. Start with `reach = 0` and `sum` = sum of all coins in the range with value 1.
2. While `sum` is larger than `reach`: set `reach = sum`, and compute `sum` again for the limit `reach + 1`.
3. Print `reach + 1`.

#### Why it is correct

**Every round is safe.** Suppose all sums from 0 to r can be made with the coins of at most some smaller limit, and r is their total. The new coins of the round have values of at most r + 1. Add them one after the other. The reach never gets smaller, so each of them is still at most reach + 1 at its turn. So the new reach is the total of all coins used.

**The end is right.** If the sum does not grow, there is no unused coin of at most `reach + 1`. All other coins are larger than `reach + 1`, and the used ones make at most `reach`. So `reach + 1` is impossible.

#### Dry run

| Question | Limit 1 | Next limits and sums | Answer |
|---|---|---|---|
| `2 8` | 2 | 3: 7, 8: 11, 12: 20, 21: 40, 41: 40 | 41 |
| `4 7` | 1 | 2: 3, 4: 6, 7: 6 | 7 |
| `1 3` | 1 | 2: 1 | 2 |
| `3 3` | 0 | no growth in the first round | 1 |

#### Java code

```java title="Approach 2: rounds without sorting (only for small inputs)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), q = read(in);
        int[] x = new int[n + 1];                           // coins 1..n
        for (int i = 1; i <= n; i++) x[i] = read(in);

        StringBuilder out = new StringBuilder();
        for (int k = 0; k < q; k++) {
            int a = read(in), b = read(in);
            long reach = 0, sum = sumUpTo(x, a, b, 1);
            while (sum > reach) {                           // this round found new coins
                reach = sum;
                sum = sumUpTo(x, a, b, reach + 1);
            }
            out.append(reach + 1).append('\n');
        }
        System.out.print(out);
    }

    /** The sum of all coins among a..b whose value is at most limit. */
    static long sumUpTo(int[] x, int a, int b, long limit) {
        long sum = 0;
        for (int i = a; i <= b; i++) {
            if (x[i] <= limit) sum += x[i];
        }
        return sum;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(q · n · K)** in the worst case, where K is the number of rounds. By the argument above, K is O(log V) for values up to V, and at most 44 here. So the worst case is even slower than Approach 1. With the Fibonacci coins 1, 2, 3, 5, 8, …, 701,408,733 I counted exactly 44 rounds. So the bound is reached.

#### Space complexity

**O(1)** besides the coins.

#### The bridge to the next approach

> "This is not faster yet. But the question changed its form. 'Sort this range' is hard to prepare in advance. 'Sum of all coins of at most v in the range a to b' is a normal range question. If I answer it in log n steps, a question costs 44 times log n in the worst case."

### Approach 3: Rounds with a tree for every prefix

#### What I say out loud

> "I sort all coins once, so every coin has a place by its value. For the first i coins, I imagine a segment tree over these places that stores sums. Tree b minus tree a − 1 contains exactly the coins a to b. A round asks for the sum of the first few places. I can't store n full trees, but tree i differs from tree i − 1 in only one path. So I copy only that path."

#### Intuition

This is a **persistent segment tree**: a tree that keeps all its old versions. [[cses-range-queries-and-copies|Range Queries and Copies]] teaches it. In short: a change never writes into a node. It makes new copies of the nodes from the root to the leaf. All other nodes are shared with the old version.

Here the sorted coins are 1, 1, 2, 3, 4, 6, 9, 20. The picture shows what happens when coin 4 (value 3) is added. Each box shows the node number and its sum.

```mermaid title="Version 4 shares nodes with version 3"
flowchart TD
    V3["node 9: 27, coins 1 to 3"] --> A["node 6: 1"]
    V3 --> B["node 10: 26, places 5 to 8"]
    V4["node 13: 30, coins 1 to 4"] --> C["node 14: 4, places 1 to 4"]
    V4 --> B
    A --> D["node 7: 1, places 1 to 2"]
    C --> D
    C --> E["node 15: 3, places 3 to 4"]
    E --> F["node 16: 3, value 3"]
```

Notice the two arrows into node 10 and into node 7. These parts did not change, so both versions use them. Only the nodes 13, 14, 15 and 16 are new. (Node 10 has children too. They are left out here.)

**The difference of two versions.** Both trees have the same shape. So I walk down in both at the same time, and subtract the sums of nodes at the same position.

#### Algorithm

1. Sort all coins. Node 0 stands for "empty". Its children are node 0 again, and its sum is 0.
2. For i from 1 to n: make version i. Copy the path to the leaf of coin i, and add its value to each copy.
3. For a round with the limit v: find by binary search how many sorted coins have a value of at most v. Call this number `places`.
4. Sum up the first `places` leaves in version b minus version a − 1. On the way down, if the border lies in the right half, add the whole left half and go to the right. Otherwise go to the left.
5. Repeat the rounds as in Approach 2.

#### Why it is correct

- **The version difference:** version b contains the coins 1..b, and version a − 1 contains the coins 1..a − 1. A sum is additive, so the difference is the sum of the coins a..b at these places.
- **The places:** the sorted order puts all coins of at most v first. So "value at most v" is the same as "one of the first `places` leaves".
- **Equal coins:** all coins with the same value go to the leaf of the last one of them. A leaf then holds the sum of several coins, and `places` always contains all or none of them.
- **The rounds** are those of Approach 2.

#### Dry run

The roots of the versions 0 to 8 are the nodes `0 1 5 9 13 17 21 25 29`. The tree has 33 nodes with node 0.

| Question | Roots | Limit | `places` | Sum | `reach` |
|---|---|---|---|---|---|
| `2 8` | 29 minus 1 | 1 | 2 | 2 | 2 |
| | | 3 | 4 | 7 | 7 |
| | | 8 | 6 | 11 | 11 |
| | | 12 | 7 | 20 | 20 |
| | | 21 | 8 | 40 | 40 |
| | | 41 | 8 | 40 | stop: 41 |
| `4 7` | 25 minus 9 | 1 | 2 | 1 | 1 |
| | | 2 | 3 | 3 | 3 |
| | | 4 | 5 | 6 | 6 |
| | | 7 | 6 | 6 | stop: 7 |
| `1 3` | 9 minus 0 | 1 | 2 | 1 | 1 |
| | | 2 | 3 | 1 | stop: 2 |
| `3 3` | 9 minus 5 | 1 | 2 | 0 | stop: 1 |

In the line with the limit 8, six sorted coins are small enough: 1, 1, 2, 3, 4, 6. The 6 is coin 1, which is outside the range. It is in both versions, so it disappears in the subtraction: 11 = 1 + 1 + 2 + 3 + 4.

#### Java code

```java title="Approach 3: rounds with a tree for every prefix"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.Arrays;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), q = read(in);
        int[] x = new int[n + 1];                           // coins 1..n
        for (int i = 1; i <= n; i++) x[i] = read(in);
        int[] sorted = Arrays.copyOfRange(x, 1, n + 1);     // the leaf of a coin is a place in this order
        Arrays.sort(sorted);

        int leaves = 1, levels = 1;
        while (leaves < n) {
            leaves *= 2;
            levels++;
        }
        int[] left = new int[n * levels + 1], right = new int[n * levels + 1];
        long[] sum = new long[n * levels + 1];              // node 0 = an empty block, its children are 0 too
        int[] root = new int[n + 1];                        // root[i] = the tree with the coins 1..i
        int nodes = 1;
        for (int i = 1; i <= n; i++) {
            int leaf = countUpTo(sorted, x[i]) - 1, old = root[i - 1];
            root[i] = nodes;
            for (int half = leaves / 2; ; half /= 2) {
                int v = nodes++;                            // the copy of node old, with the new coin
                sum[v] = sum[old] + x[i];
                if (half == 0) break;                       // this was the leaf
                left[v] = left[old];
                right[v] = right[old];
                if ((leaf & half) == 0) {
                    old = left[old];
                    left[v] = nodes;                        // the next copy
                } else {
                    old = right[old];
                    right[v] = nodes;
                }
            }
        }

        StringBuilder out = new StringBuilder();
        for (int k = 0; k < q; k++) {
            int a = read(in), b = read(in);
            long reach = 0, got = sumOfFirst(left, right, sum, root[a - 1], root[b], leaves, countUpTo(sorted, 1));
            while (got > reach) {
                reach = got;
                int places = countUpTo(sorted, reach + 1);
                got = sumOfFirst(left, right, sum, root[a - 1], root[b], leaves, places);
            }
            out.append(reach + 1).append('\n');
        }
        System.out.print(out);
    }

    /** How many sorted values are at most limit. */
    static int countUpTo(int[] sorted, long limit) {
        int low = 0, high = sorted.length;
        while (low < high) {
            int mid = (low + high) / 2;
            if (sorted[mid] <= limit) low = mid + 1;
            else high = mid;
        }
        return low;
    }

    /** The coins in the first places leaves that are in tree now, but not in tree before. */
    static long sumOfFirst(int[] left, int[] right, long[] sum, int before, int now, int leaves, int places) {
        if (places == leaves) return sum[now] - sum[before];
        long total = 0;
        for (int half = leaves / 2; half > 0; half /= 2) {
            if ((places & half) == 0) {                     // the border lies in the left half
                before = left[before];
                now = left[now];
            } else {                                        // the whole left half counts
                total += sum[left[now]] - sum[left[before]];
                before = right[before];
                now = right[now];
            }
        }
        return total;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

The nodes are numbers in three arrays, not objects. That saves memory. All sizes are known in advance: each coin makes one node per level.

#### Time complexity

**O(n log n + q · K · log n)**, with K ≤ 44 rounds per question.

A round takes a binary search with at most 18 steps, and a way down with 18 levels in two trees. In the worst case that is about 200,000 · 44 · 54 ≈ 5 · 10^8 small steps, and many of them jump around in memory. Usually it is much less: for coins of very different sizes, I counted 5.3 rounds per question on average.

On my laptop, the whole program took between 0.3 and 1.8 seconds for n = q = 200,000, depending on the input and on what else was running. These are times of one laptop. With a limit of one second, this is too close for comfort.

#### Space complexity

**O(n log n).** For n = 200,000 there are 19 nodes per coin, so 3.8 · 10^6 nodes. With two `int` and one `long` each, that is about 61 MB.

#### The bridge to the next approach

> "Each question has its own limits: 3, 8, 12, 21, … That is why I need a structure that can handle every limit. What if all questions used the same limits, for example the powers of two? Then I could handle one limit after the other for all questions together. I must check whether a whole group between two powers of two can be added at once."

### Approach 4: One group per power of two (recommended)

#### What I say out loud

> "I put the coins into groups by size: 1, then 2 to 3, 4 to 7, 8 to 15, and so on. I go through the groups from small to large. If the smallest coin of a group fits, then after adding it, the reach is at least twice this coin minus one. That's enough for every other coin of the group. So for each question and each group, I need two numbers: the smallest coin in the range, and the sum of the coins in the range."

#### Intuition

A group holds the values from `low` to 2 · `low` − 1. Let m be its smallest coin in the range, and let `reach` be the reach before this group. Suppose m ≤ `reach + 1`.

```text
0 ............ reach                       all sums so far
          m .............. reach + m       the same sums plus m
0 ........................ reach + m

m <= reach + 1   gives   reach + m + 1 >= 2 * m >= 2 * low
the largest coin of the group is at most           2 * low - 1
```

Notice the last two lines. After one coin of the group, the limit `reach + m + 1` is already above every coin of the group. So all others fit too, in any order. That's why one look at the smallest coin decides about the whole group.

Here is the decision for one question and one group:

```mermaid title="One question meets one group"
flowchart TD
    A{"Does the range have a coin of this group?"} -->|no| N["Go to the next group"]
    A -->|yes| B{"smallest coin <= reach + 1 ?"}
    B -->|yes| C["Add the sum of all its coins of this group to reach"]
    C --> N
    B -->|no| D["reach + 1 is a hole: reach never changes again"]
    D --> N
```

The box at the bottom says that nothing special has to be done. In later groups, the smallest coin is even larger, so the test fails again by itself.

**The two numbers per group.** I write the coins of the group into a list, in the order of their places. `before[i]` counts how many of the first i coins belong to the group. So the coins of the range a..b are a piece of the list, from index `before[a - 1]` to `before[b] - 1`.

```text
coins      6   1   20   3   1   2   9   4
group 4..7:  before = 0 1 1 1 1 1 1 1 2      list = 6 4
range 2..8:  from before[1] = 1 to before[8] - 1 = 1, so only the 4
range 1..3:  from before[0] = 0 to before[3] - 1 = 0, so only the 6
```

- The sum of the piece comes from prefix sums over the list.
- The minimum of the piece comes from a **sparse table**. It stores the minimum of each block of 1, 2, 4, … values. Two blocks that may overlap cover every piece. [[cses-static-range-minimum-queries|Static Range Minimum Queries]] explains it from the beginning.

#### Algorithm

1. Read all coins and all questions. Set `reach[k] = 0` for each question.
2. For `low` = 1, 2, 4, …, 2^29:
   - Build `before`, the list of the group, its prefix sums, and its sparse table.
   - For each question whose range contains coins of the group: get the smallest one. If it is at most `reach[k] + 1`, add the sum of the piece to `reach[k]`.
3. Print `reach[k] + 1` for each question.

#### Why it is correct

**Invariant:** before the group with the smallest value `low` is handled, one of these two holds for each question.

- (A) All coins of the range below `low` can make exactly the sums 0 to `reach`, and `reach` is their total.
- (B) `reach + 1` can never be made, and all coins of the range that were not added are larger than `reach + 1`.

At the start, (A) holds with no coins and `reach = 0`. Now take a group in case (A).

- **The group is empty in the range:** nothing changes.
- **The smallest coin m is at most `reach + 1`:** then all sums up to `reach + m` can be made. As shown above, every other coin of the group is at most `reach + m`, so each one extends the block. After all of them, the reach is the total of all coins below 2 · `low`. That is (A) for the next group.
- **m is larger than `reach + 1`:** all coins that are left are at least m. So none of them can help to make `reach + 1`, and the added ones make at most `reach`. That is (B).

In case (B), every later coin is larger than `reach + 1`. So the test always fails, and `reach` keeps its value.

After the last group, there are no coins left, since all values are below 2^30. In both cases, `reach + 1` is the smallest sum that can't be made.

**The 30-second version to say to the interviewer:**

> "If I can make all sums up to r, a coin of at most r + 1 extends that to r plus the coin. I group the coins by powers of two, and go from small to large. If the smallest coin of a group fits, the reach afterwards is at least twice this coin minus one, and that covers every coin in the group. So I add the whole group. If it doesn't fit, r + 1 is a hole for ever. For every group and question I need a range sum and a range minimum. With 30 groups, that is 30 constant-time steps per question."

#### Dry run

| Group | List | Question | `reach` before | Smallest | Sum | Decision | `reach` after |
|---|---|---|---|---|---|---|---|
| 1 | 1 1 | `2 8` | 0 | 1 | 2 | 1 ≤ 1, add | 2 |
| | | `4 7` | 0 | 1 | 1 | 1 ≤ 1, add | 1 |
| | | `1 3` | 0 | 1 | 1 | 1 ≤ 1, add | 1 |
| 2–3 | 3 2 | `2 8` | 2 | 2 | 5 | 2 ≤ 3, add | 7 |
| | | `4 7` | 1 | 2 | 5 | 2 ≤ 2, add | 6 |
| 4–7 | 6 4 | `2 8` | 7 | 4 | 4 | 4 ≤ 8, add | 11 |
| | | `1 3` | 1 | 6 | 6 | 6 > 2, no | 1 |
| 8–15 | 9 | `2 8` | 11 | 9 | 9 | 9 ≤ 12, add | 20 |
| | | `4 7` | 6 | 9 | 9 | 9 > 7, no | 6 |
| 16–31 | 20 | `2 8` | 20 | 20 | 20 | 20 ≤ 21, add | 40 |
| | | `1 3` | 1 | 20 | 20 | 20 > 2, no | 1 |
| | | `3 3` | 0 | 20 | 20 | 20 > 1, no | 0 |

Rows are missing where a range has no coin of the group. The groups from 32 on are empty. The output is `41 7 2 1`.

Look at `4 7` in the group 2–3: the 3 is larger than the limit 2 at that moment. It is still added, because after the 2 the limit is 4.

#### Java code

```java title="Approach 4: one group per power of two (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), q = read(in);
        int[] x = new int[n + 1];                           // coins 1..n
        for (int i = 1; i <= n; i++) x[i] = read(in);
        int[] a = new int[q], b = new int[q];
        for (int k = 0; k < q; k++) {
            a[k] = read(in);
            b[k] = read(in);
        }

        long[] reach = new long[q];                         // all sums from 0 to reach can be made
        int[] before = new int[n + 1];                      // before[i] = coins of this group among 1..i
        for (int low = 1; low <= 1_000_000_000; low *= 2) { // the group with the values low..2 * low - 1
            for (int i = 1; i <= n; i++) {
                before[i] = before[i - 1] + (x[i] >= low && x[i] < 2 * low ? 1 : 0);
            }
            int size = before[n];
            if (size == 0) continue;
            int[] group = new int[size];
            long[] sum = new long[size + 1];                // sum[j] = the first j coins of the group
            for (int i = 1, j = 0; i <= n; i++) {
                if (before[i] == j) continue;               // not in this group
                group[j] = x[i];
                sum[j + 1] = sum[j] + x[i];
                j++;
            }
            int[][] min = minimums(group);
            for (int k = 0; k < q; k++) {
                int from = before[a[k] - 1], to = before[b[k]];     // the coins from..to - 1 of the group
                if (from == to) continue;                   // no coin of this group
                int r = 31 - Integer.numberOfLeadingZeros(to - from);
                int smallest = Math.min(min[r][from], min[r][to - (1 << r)]);
                if (smallest <= reach[k] + 1) reach[k] += sum[to] - sum[from];  // one fits, so all fit
            }
        }

        StringBuilder out = new StringBuilder();
        for (long r : reach) out.append(r + 1).append('\n');
        System.out.print(out);
    }

    /** min[r][i] = the smallest of the 2^r values that start at i. */
    static int[][] minimums(int[] values) {
        int rows = 32 - Integer.numberOfLeadingZeros(values.length);
        int[][] min = new int[rows][];
        min[0] = values;
        for (int r = 1; r < rows; r++) {
            min[r] = new int[values.length - (1 << r) + 1];
            for (int i = 0; i < min[r].length; i++) {
                min[r][i] = Math.min(min[r - 1][i], min[r - 1][i + (1 << (r - 1))]);
            }
        }
        return min;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n log n + (n + q) · log V)**, where V is the largest coin value.

- There are 30 groups, since 10^9 < 2^30. Each one looks at all coins and all questions once. That is 30 · 400,000 = 1.2 · 10^7 steps, and each step does a constant amount of work.
- Each coin is in only one group. So all sparse tables together have at most n · 18 entries.

On my laptop, the whole program took between 0.2 and 0.7 seconds for n = q = 200,000. This includes the start of Java, and other programs were running too. These are times of one laptop.

#### Space complexity

**O(n log n + q)** in the worst case, if all coins are in one group: at most 18 rows with 200,000 `int` values, about 14 MB. The table of a group is not needed after the group.

## 5. Comparison table

n = number of coins, q = number of questions, m = length of the longest range, V = largest coin value (10^9), K = number of rounds for a question (at most 44 here, O(log V) in general). No approach uses randomness.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Sort each range | O(sum of m log m over the questions) | O(q · n log n) | O(n) |
| 2. Rounds without sorting | O(sum of m · K over the questions) | O(q · n · log V) | O(1) |
| 3. Rounds with a tree per prefix | O(n log n + q · K · log n) | O(n log n + q · log V · log n) | O(n log n) |
| 4. One group per power of two | O(n log n + (n + q) log V) | O(n log n + (n + q) log V) | O(n log n + q) |

The coins and the output are not counted.

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Sort each range | Uses the known rule directly | Touches each coin of each range | For few questions, and to test the others |
| 2. Rounds without sorting | No copy, shows the fast growth | Still touches all coins, up to 44 times | As the step that leads to Approach 3 |
| 3. Rounds with a tree per prefix | Answers questions one at a time; the tree also answers other questions about values | About 61 MB; many jumps in memory; close to the time limit | If you know the tree well and questions come one by one |
| 4. One group per power of two | Constant work per group and question, short code | Needs the group argument | The answer in an interview |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 4, if you find the group argument. The way there goes through Approach 2, because the fast growth of the reach suggests powers of two. Approach 3 is the solution that many people find first. It is a good answer as well, but you should name its cost.

**Is it optimal?** In the worst case a correct program must read essentially all numbers, so O(n + q) is a lower bound. Approach 4 is above it by a factor of about 30 for the groups, and a factor of log n for the sparse tables. I don't know a solution that is better in practice.

**When another one is better in practice:** if the questions come one at a time, the groups work too: keep `before`, the prefix sums and the tables of all 30 groups. Approach 3 is better if there are also other questions, such as "sum of all coins of at most v", for any v.

**Where to stop:** after Approach 4.

## 7. Interview script: code it and test it

### What I say while coding

> "`reach` is a `long`. The sum of all coins can be 2 · 10^14."

> "The outer loop goes over `low`: 1, 2, 4, up to 2^29. The next one would be 2^30, which is more than 10^9, so the loop ends before an `int` could overflow."

> "`before[i]` counts the coins of this group among the first i. With that, a range of places becomes a range of the list."

> "If `from` equals `to`, the question has no coin in this group. I must skip it, because there is no minimum."

> "For the minimum, I take the largest power of two that fits into the piece, and two blocks of that length. They may overlap, which does no harm for a minimum."

> "I don't need a flag for finished questions. Once a hole is found, all later coins are larger, so the test fails every time."

### Testing out loud

**A normal case, Example 1 (`2 9 1 2 7`):** for `2 4`, group 1 adds the 1, group 2–3 adds one 2, and the reach is 3. In group 8–15, the 9 is larger than 4. The answer is 4. For `4 4`, the 2 is larger than 1, and the answer is 1. For `1 5`, the reach goes 1, 5, then the 7 is larger than 6. The answer is 6. It prints `4 1 6`. Correct.

**One coin, `1` with `1 1`:** the reach is 1. It prints `2`. Correct.

**No coin with value 1, `5 2 3` with `1 3`:** in group 2–3 the smallest is 2 > 1, and in group 4–7 it is 5 > 1. It prints `1`. Correct.

**Only ones, `1 1 1 1` with `1 4` and `2 3`:** group 1 adds 4 and 2. It prints `5 3`. Correct.

**Powers of two, `8 4 2 1` with `1 4`, `1 3`, `3 4`:** for `1 4` the reach goes 1, 3, 7, 15, and each coin is exactly reach + 1. For `1 3` there is no 1. For `3 4` it ends at 3. It prints `16 1 4`. Correct.

**A hole after the first coin, `1 3` with `1 2`:** the reach is 1, and 3 > 2. It prints `2`. Correct.

**Coins exactly at the limit, `1 2 3 7 14` with `1 5`, `1 4`, `1 3`:** the reach goes 1, 6, 13, 27. The 7 is 6 + 1, and the 14 is 13 + 1. It prints `28 14 7`. Correct.

**An answer above `int`:** the coins 1, 2, 4, …, 2^29 and two coins of 10^9. The reach after the powers is 2^30 − 1 = 1,073,741,823. Then the two large coins fit. It prints `3073741824`. Correct.

**Official tests:** the site stores four small CSES tests for this problem, with n ≤ 100. All programs on this page pass them. As that is little, I also compared them with the sorted rule for every range of small random arrays. For small totals, that rule was checked with a table of all possible sums. Approaches 3 and 4 also ran with n = q = 200,000 against a separate reference program, and with the Fibonacci coins from Approach 2.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify, solve one range | 5 min | Reach, the rule with reach + 1, both directions |
| Rounds | 6 min | All small coins at once, why the reach grows fast |
| Range question | 5 min | "Sum of coins of at most v in a..b", the tree as a possible answer |
| Groups | 8 min | The argument with twice the smallest coin |
| Code | 9 min | `before`, prefix sums, sparse table |
| Test | 5 min | Example 1, no coin 1, powers of two |
| Challenges and follow-ups | 6 min | Number of rounds, factor 2, one question at a time |
| Reserve | 1 min | |

**Where the time should go:** into the rule for one range and into the growth. Without these two facts, no data structure helps.

**If you get stuck:**

1. If you don't know the rule for one set, add sorted coins one by one and write down the sums. The block 0..r becomes visible.
2. If the groups don't come to mind, give the rounds with a tree. It is a complete solution, and you can explain its cost.
3. If you forget how to build the tree with versions, describe what you need from it: "sum of values of at most v in a range". The interviewer may accept it as a known tool.

## 9. Interviewer challenges

### About the idea

#### Why are there only about 44 rounds in Approach 2? Why not n?

**What they are testing:** whether you can prove a bound instead of trusting an example.

**How to reason:** look at a coin that is used for the first time in a round. Why wasn't it used one round earlier?

**What I say:** "Because it was too large then. So it is at least two more than the reach of two rounds ago. The new reach is at least the old one plus this coin. So each reach is at least the sum of the two before it, plus 2. That grows like the Fibonacci numbers. They pass 10^9 after 42 rounds. Then one round takes all remaining coins, and one round notices that nothing changes."

**Nuance:** the coins 1, 2, 3, 5, 8, … need exactly 44 rounds, so the bound can't be improved. Random coins need far fewer.

#### Why groups by powers of two? Would groups by powers of ten work?

**What they are testing:** whether you know which step of the proof needs the factor 2.

**How to reason:** after the smallest coin m, the reach is at least 2m − 1. Is that enough for the largest coin of the group?

**What I say:** "With powers of ten it fails. Take nine coins of value 1, a 10 and a 90. The reach is 9, and the 10 fits. Then the reach is 19. But the 90 is in the same group, 10 to 99, and it doesn't fit. The answer is 20. With powers of two, the largest coin is less than twice the smallest possible one, and that is exactly what 2m − 1 covers."

**Nuance:** smaller factors than 2 would be right too, but they give more groups.

#### Why is it enough to know the smallest coin? The others could be much larger than reach + 1.

**What they are testing:** whether you see that the limit moves while coins are added.

**How to reason:** compare the limit before and after the smallest coin.

**What I say:** "They can be larger than the old limit, but not larger than the new one. In the example, the reach is 1 and the coins are 3 and 2. The limit is 2, so the 3 doesn't fit at first. After the 2, the reach is 3, and now the 3 fits. The order in the array doesn't matter, only the values."

**Nuance:** if the smallest coin doesn't fit, no coin fits. So there is no third case.

### About the data structures

#### Couldn't you use a merge sort tree or a Fenwick tree for the rounds?

**What they are testing:** whether you can compare tools for the same question.

**How to reason:** the rounds need "sum of values of at most v in a..b". Count the cost of one such question with each tool.

**What I say:** "Yes. A merge sort tree stores the sorted values and their prefix sums in every node. One round is then a binary search in up to about 34 nodes, so O(log² n). With 44 rounds, that is too slow in the worst case. With a Fenwick tree I can do one round for all questions together: sort them by their limit, and add the coins by value. That takes O((n + q) log n) per round and little memory. My reference program in the tests does this. But the groups need only a constant number of steps where these need a logarithm."

**Nuance:** all three tools are correct. The difference is a factor of log n or more in the time.

## 10. Follow-up questions the interviewer might ask

**"What if each question must be answered before the next one is known?"**
Keep the arrays of all 30 groups. The lists, sums and sparse tables together have O(n log n) entries. The arrays `before` need 30 · 200,001 `int` values, about 24 MB. Each question then takes 30 constant-time steps: O(log V).

**"What if a coin can change its value between questions?"**
Keep one segment tree per group, with the sum and the minimum of the coins of this group. A change removes the coin from one tree and adds it to another: O(log n). A question asks each of the 30 trees: O(log V · log n). With trees that create only the nodes they need, the space is O((n + number of changes) · log n).

**"What if every coin can be used as often as you like?"**
If the range has a coin 1, every sum can be made, and there is no answer. If not, the answer is 1. A prefix count of the ones decides this in O(1) per question, with O(n) space.

**"Show me which coins make a given sum s that is smaller than the answer."**
Take only the coins that were added, and go through them from the largest to the smallest. Use a coin if it is at most the rest of s. This works because each coin is at most one more than the total of all smaller ones. O(m log m) for a range of length m, with O(m) space.

**"How many coins must I add so that all sums up to S can be made?"**
When a hole appears at reach + 1 ≤ S, the best new coin is reach + 1 itself: it fills the hole and extends the reach the most. The reach then becomes 2 · reach + 1. Continue with the rounds of Approach 3. There are O(log S) new coins and O(log S) rounds with O(log n) each.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Adding coins in the order of the array.** Without sorting, the rule fails. Approach 1 without the sort gives `2 1 1 1` for Example 2 instead of `41 7 2 1` (verified).
- **Combining the answers of two halves.** The answers 1 and 2 for two halves don't tell you what the coins make together. The sums of small coins are needed, not the answers.
- **Thinking that the number of rounds depends on n.** It depends on the values: the reach grows until it passes the largest coin.
- **Stopping at the first empty group.** The coins 1, 1, 1, 4 have no value 2 or 3, but the 4 still fits. A program that ends there prints `4` instead of `8` (verified).

### Implementation mistakes

> [!MISTAKE] Comparing with reach instead of reach + 1
> With `smallest <= reach[k]`, no coin ever fits, because `reach` starts at 0. Every answer is `1` (verified). In Approach 2, the limit `reach` instead of `reach + 1` gives `41 2 2 1` for Example 2 (verified), so the first answer looks right.

- **`int` for the reach.** In Approach 1, the coins 1, 2, 4, …, 2^29 and two coins of 10^9 give `-1221225472` instead of `3073741824` (verified).
- **`reach += sum` in the rounds.** The sum already contains the coins of all earlier rounds. Example 2 gives `70 26 2 1` (verified).
- **Asking for the minimum of an empty piece.** Without the test `from == to`, the program stops with an `ArrayIndexOutOfBoundsException` (verified).
- **Printing `reach`.** Example 2 gives `40 6 1 0` (verified). The answer is one more.
- **One leaf per value without care for equal coins.** All equal coins must be counted together when the limit reaches their value.

## 12. Pattern recognition

**The pattern:** a greedy rule that needs a sorted order is replaced by a few rounds. In each round, everything below a limit is taken at once, and the limit grows fast. Groups by powers of two make the limits equal for all questions.

**Signals in the problem statement:**

- A greedy algorithm for one set, and then many ranges of an array.
- A running total decides which values are allowed next.
- Values up to 10^9, so about 30 groups by size.
- All questions are known in advance, and nothing changes.

**Related problems in this list:**

- [[cses-missing-coin-sum|Missing Coin Sum]]: the rule for one set of coins. Solve it first.
- [[cses-range-queries-and-copies|Range Queries and Copies]]: the tree with versions used in Approach 3.
- [[cses-static-range-minimum-queries|Static Range Minimum Queries]]: the sparse table used in Approach 4.
- [[cses-increasing-array-queries|Increasing Array Queries]]: another known task that is asked for many subarrays.
- [[cses-distinct-values-queries|Distinct Values Queries]]: questions about ranges that are answered in a better order.

**Takeaway:** if a running total at least doubles after each useful step, look at the values by powers of two.

## 13. 60-second revision card

**Key insight:** if all sums up to r can be made, every coin of at most r + 1 extends the reach by its value. In a group from `low` to 2 · `low` − 1, either all coins of the range fit, or none does.

**Invariant:** before each group, `reach` is the total of all smaller coins in the range and everything up to it can be made, or `reach + 1` is a hole for ever.

**Complexity:** O(n log n + (n + q) log V) time with 30 groups, O(n log n + q) space.

**Code skeleton:**

```java title="Missing Coin Sum Queries with groups"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), q = read(in);
        int[] x = new int[n + 1], a = new int[q], b = new int[q], before = new int[n + 1];
        for (int i = 1; i <= n; i++) x[i] = read(in);
        for (int k = 0; k < q; k++) {
            a[k] = read(in);
            b[k] = read(in);
        }
        long[] reach = new long[q], sum = new long[n + 1];
        int[][] min = new int[18][n + 1];                   // min[0] holds the coins of the group
        for (int low = 1; low <= 1_000_000_000; low *= 2) {
            for (int i = 1, j = 0; i <= n; i++) {
                if (x[i] >= low && x[i] < 2 * low) {
                    min[0][j] = x[i];
                    sum[j + 1] = sum[j] + x[i];
                    j++;
                }
                before[i] = j;
            }
            for (int r = 1; 1 << r <= before[n]; r++) {
                for (int i = 0; i + (1 << r) <= before[n]; i++) {
                    min[r][i] = Math.min(min[r - 1][i], min[r - 1][i + (1 << (r - 1))]);
                }
            }
            for (int k = 0; k < q; k++) {
                int from = before[a[k] - 1], to = before[b[k]];
                if (from == to) continue;
                int r = 31 - Integer.numberOfLeadingZeros(to - from);
                int smallest = Math.min(min[r][from], min[r][to - (1 << r)]);
                if (smallest <= reach[k] + 1) reach[k] += sum[to] - sum[from];
            }
        }
        StringBuilder out = new StringBuilder();
        for (long r : reach) out.append(r + 1).append('\n');
        System.out.print(out);
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

**Main traps:**

- Compare with reach + 1.
- `long` for the reach.
- Skip a question that has no coin in the group.
- An empty group doesn't end the loop.
- The answer is reach + 1.

**What to say in one breath:** "If I can make everything up to r, a coin of at most r + 1 extends it. I go through the coins by powers of two. If the smallest coin of a group fits, the reach is afterwards at least twice that coin minus one, so the whole group fits. I need a range minimum and a range sum per group, which are a sparse table and prefix sums. 30 groups, constant time each, and the answer is reach plus one."
