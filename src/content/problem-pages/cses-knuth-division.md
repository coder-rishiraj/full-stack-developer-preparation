---
problemId: cses-knuth-division
title: Knuth Division
source: cses
sourceUrl: https://cses.fi/problemset/task/2088
difficulty: hard
patterns: [advanced, interval-dp, knuth-optimization, prefix-sums]
relatedLessons: [a11-partition-dp, a11-2d-dp, a11-memoization, a2-prefix-suffix, a1-time-complexity]
companies: []
timeToSolve: 50
---

## 1. Problem restatement

You get an array of n positive numbers. Split it step by step until every number stands alone. In one move you take one of the current subarrays with at least two numbers and split it into two parts, at any place. The move costs the sum of the subarray that you split. Print the smallest possible total cost.

**Example 1** (the CSES example)

- Input: n = 5, array `2 7 3 2 5`
- Output: `43`
- Why: split `2 7 3 2 5` into `2 7` and `3 2 5` for 19. Split `2 7` for 9. Split `3 2 5` into `3 2` and `5` for 10. Split `3 2` for 5. Together 19 + 9 + 10 + 5 = 43.

**Example 2** (an extra example)

- Input: n = 4, array `7 3 3 5`
- Output: `35`
- Why: split off the 7 first, for 18. Then split `3 3 5` for 11 and `3 3` for 6. Splitting in the middle first, into `7 3` and `3 5`, costs 18 + 10 + 8 = 36.

**What the problem statement guarantees**

- 1 ≤ n ≤ 5000.
- 1 ≤ x_i ≤ 10^9.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. A solution with three nested loops is within reach. It is too slow for n = 5000, and the question is which part of the inner loop you can skip.

**How to practise**

1. Set a timer for 50 minutes and talk out loud.
2. After the first split, what is left to do? Describe the two parts as smaller problems.
3. Write the solution with three nested loops. Count its steps for n = 5000, and its memory.
4. Print the best first split for every subarray of a small array. Compare neighbouring subarrays.
5. Test with n = 1, with equal numbers, and with values of 10^9.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> After the first split, the two parts have nothing to do with each other. So look for the best cost of every subarray, from short ones to long ones. What does the first split of a subarray cost, and does this depend on where you split?

> [!HINT] Hint 2: the kind of tool you need
> This is a table over intervals. Let cut(l, r) be the best place for the first split of the part from l to r. If the part gets one number longer on the right, the best place doesn't move to the left. If it loses its first number, the best place doesn't move to the left either. Using this is called Knuth's optimization.

> [!HINT] Hint 3: almost the whole plan
> cost(l, r) = sum(l, r) + minimum over m of cost(l, m) + cost(m, r). Let l run from right to left, and r from left to right. Search m only from cut(l, r − 1) to cut(l + 1, r). All searches together then take about n² steps. The costs need long. Store only the half of the table with l < r. For the cuts, one row is enough.

**Check yourself before revealing the walkthrough**

- [ ] The examples give 43 and 35
- [ ] n = 1 gives 0
- [ ] Four values of 10^9 give 8000000000
- [ ] I can say why the ranges of all searches add up to about n²
- [ ] I can say how much memory my table needs for n = 5000

## 3. Interview script: understand the problem (≈4 min)

**Me:** A move costs the sum of the part that I split, no matter where I split it?

**Interviewer:** Yes. Both parts together have the same sum, wherever you cut.

**Me:** So the first move always costs the whole sum. The place of the cut matters only for later moves. How many moves are there?

**Interviewer:** You tell me.

**Me:** Each move makes one more part, so always n − 1. I can't save moves, only choose which numbers are in expensive parts often. A number is paid for once in every split of a part that contains it. So the cost is the sum of value times depth:

```text
                2 7 3 2 5            19
               /         \
            2 7           3 2 5      9 + 10
           /   \         /     \
          2     7      3 2      5    5
                      /   \
                     3     2

number        2    7    3    2    5
depth         2    2    3    3    2
product       4   14    9    6   10      sum 43
```

**Me:** Large numbers should come off early. But I can't pick any two numbers, because the parts must stay connected.

**Interviewer:** Right. What would be a tempting shortcut?

**Me:** Always split into two halves with sums as equal as possible. For `7 3 3 5` this gives 10 and 8, and then the total is 36. The best is 35. So this greedy rule is wrong, and I have to compare the choices.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| n ≤ 5000 | About 12.5 million subarrays fit into a table. All cuts for all of them are 2 · 10^10, which is too much. |
| x_i ≥ 1 | Longer parts have larger sums. The proof uses this. |
| x_i ≤ 10^9 | The whole sum is up to 5 · 10^12. With at most n − 1 moves the cost is below 2.5 · 10^16, so `long` is enough. |
| Memory limit 512 MB | A full square of `long` values takes 200 MB. That is worth a thought. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| The cost doesn't depend on the place of the cut | I add the sum outside of the minimum. |
| The order of the numbers stays | Parts are intervals. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| For n = 1 the answer is 0 | Nothing has to be split. |
| Several best plans may exist | Only the cost is printed. For the proof I take the leftmost best cut. |

### Edge cases I will keep in mind

- One number, no move.
- Two numbers, one forced move.
- All numbers equal.
- Numbers that double each time, so the plan is one long chain.
- The largest values.

## 4. Think out loud: from first idea to best solution

> "After the first cut I have two independent smaller problems. That's a recursion over intervals. With a table it takes n³/6 steps. To get to n², I need to know in advance roughly where the best cut is. The two slightly shorter intervals can tell me."

### Approach 1: Try every first cut (too slow)

#### What I say out loud

> "I try each place for the first cut and solve both parts in the same way. The cost of the cut is the sum of the part."

#### Intuition

I use *borders* instead of numbers: border 0 is in front of the first number, border n behind the last one. The part (l, r) contains the numbers l + 1 to r. A cut m lies strictly between l and r, and the two new parts are (l, m) and (m, r). Both have the border m in common, so there is no + 1 anywhere.

```mermaid title="All calls for 7 3 3: borders and returned cost"
flowchart TD
    A["(0,3): 19"] -- "cut 1" --> B["(0,1): 0"]
    A -- "cut 1" --> C["(1,3): 6"]
    A -- "cut 2" --> D["(0,2): 10"]
    A -- "cut 2" --> E["(2,3): 0"]
    C --> F["(1,2): 0"]
    C --> G["(2,3): 0"]
    D --> H["(0,1): 0"]
    D --> I["(1,2): 0"]
```

Notice that all three single numbers are asked twice. In a larger input, long parts are asked again and again too.

#### Algorithm

1. Compute prefix sums: `sum[i]` is the sum of the first i numbers.
2. `trySplits(l, r)` returns 0 if r − l = 1.
3. Otherwise it returns `sum[r] - sum[l]` plus the minimum over m of `trySplits(l, m) + trySplits(m, r)`.

#### Why it is correct

Every plan for a part with two or more numbers starts with one cut. After it, moves in the left part don't change the right part. So both parts can be solved for themselves, and their best costs add up. The loop tries every first cut.

#### Dry run

`7 3 3`, with the prefix sums 0, 7, 10, 13.

| Call | Candidates | Returns |
|---|---|---|
| (1, 3) | cut 2: 0 + 0 | 0 + 6 = 6 |
| (0, 2) | cut 1: 0 + 0 | 0 + 10 = 10 |
| (0, 3) | cut 1: 0 + 6 = 6; cut 2: 10 + 0 = 10 | 6 + 13 = 19 |

#### Java code

```java title="Approach 1: try every first cut (only for small inputs)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in);
        long[] sum = new long[n + 1];                       // sum[i] = x[1] + ... + x[i]
        for (int i = 1; i <= n; i++) sum[i] = sum[i - 1] + read(in);
        System.out.println(trySplits(sum, 0, n));
    }

    /** The smallest cost to split the part between the borders l and r into single values. */
    static long trySplits(long[] sum, int l, int r) {
        if (r - l == 1) return 0;                           // one value: nothing to split
        long best = Long.MAX_VALUE;
        for (int m = l + 1; m < r; m++) {
            best = Math.min(best, trySplits(sum, l, m) + trySplits(sum, m, r));
        }
        return best + sum[r] - sum[l];
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(3^n).** A part with n numbers makes 3^(n − 1) calls: 9 for three numbers and 27 for four. By the rough rule of 10^8 simple steps per second, about 18 numbers take a second.

#### Space complexity

**O(n)**: prefix sums and the recursion depth.

#### The bridge to the next approach

> "There are only n(n + 1)/2 different parts, but exponentially many calls. So I store the cost of each part. I need an order in which both smaller parts are finished before the larger one."

### Approach 2: A table over all parts (too slow)

#### What I say out loud

> "This is interval DP. For the part (l, r) I need parts that start at l and are shorter, and parts that start further right. So I let l run from right to left, and r from left to right."

#### Intuition

```text
              r = 1    2    3    4    5
        l = 0     0    9   21   28   43
        l = 1          0   10   17   32
        l = 2               0    5   15
        l = 3                    0    7
        l = 4                         0

cost(0, 5) = 19 + min over m of  cost(0, m)  +  cost(m, 5)
                                 row 0,          column 5,
                                 to the left     below
```

This is the finished table of Example 1. The entry for (l, r) needs entries to its left and below it. Rows from the bottom up, each from left to right, fit this. (More on this shape in [[a11-partition-dp|partition DP]].)

**Memory.** Only l < r is used. A full square with 5001 · 5001 `long` values takes 200 MB. If row l has only n − l + 1 places, it is 100 MB. So I store cost(l, r) at `cost[l][r - l]`.

#### Algorithm

1. For l = n − 1 down to 0: create row l. The entry for one number is 0.
2. For r = l + 2 to n: try all cuts m, take the minimum of `cost[l][m - l] + cost[m][r - m]`, and add the sum of the part.
3. Print `cost[0][n]`.

#### Why it is correct

The formula is the one of Approach 1. When (l, r) is computed, all (l, m) are ready, because m < r in the same row. All (m, r) are ready, because the rows m > l were filled before.

#### Dry run

Example 1, in the order of the program. Parts with one number are left out.

| Part | Candidates (left + right) | Cost |
|---|---|---|
| (3, 5) | 0 + 0 | 0 + 7 = 7 |
| (2, 4) | 0 + 0 | 0 + 5 = 5 |
| (2, 5) | 0 + 7, 5 + 0 | 5 + 10 = 15 |
| (1, 3) | 0 + 0 | 0 + 10 = 10 |
| (1, 4) | 0 + 5, 10 + 0 | 5 + 12 = 17 |
| (1, 5) | 0 + 15, 10 + 7, 17 + 0 | 15 + 17 = 32 |
| (0, 2) | 0 + 0 | 0 + 9 = 9 |
| (0, 3) | 0 + 10, 9 + 0 | 9 + 12 = 21 |
| (0, 4) | 0 + 17, 9 + 5, 21 + 0 | 14 + 14 = 28 |
| (0, 5) | 0 + 32, 9 + 15, 21 + 7, 28 + 0 | 24 + 19 = 43 |

#### Java code

```java title="Approach 2: a table over all parts (only for small inputs)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in);
        long[] sum = new long[n + 1];                       // sum[i] = x[1] + ... + x[i]
        for (int i = 1; i <= n; i++) sum[i] = sum[i - 1] + read(in);
        System.out.println(allSplits(sum, n));
    }

    /** cost[l][r - l] = smallest cost for the part between the borders l and r. */
    static long allSplits(long[] sum, int n) {
        long[][] cost = new long[n][];
        for (int l = n - 1; l >= 0; l--) {
            cost[l] = new long[n - l + 1];                  // cost[l][1] = 0: a single value
            for (int r = l + 2; r <= n; r++) {
                long best = Long.MAX_VALUE;
                for (int m = l + 1; m < r; m++) best = Math.min(best, cost[l][m - l] + cost[m][r - m]);
                cost[l][r - l] = best + sum[r] - sum[l];
            }
        }
        return cost[0][n];
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n³).** The number of tried cuts is (n³ − n) / 6. For n = 5000 that is about 2.1 · 10^10, which takes minutes by the rough rule.

#### Space complexity

**O(n²)**: 12.5 million `long` values, 100 MB for n = 5000.

#### The bridge to the next approach

> "12.5 million entries are fine. The problem is that each one searches all its cuts. Let me write down the leftmost best cut for each part of Example 1."

```text
              r = 2    3    4    5
        l = 0     1    2    2    2
        l = 1          2    2    2
        l = 2               3    4
        l = 3                    4
```

> "In each row the numbers don't fall from left to right. In each column they don't fall from top to bottom. So the cut for (l, r) lies between its left neighbour and the one below. If that's always true, I need to search only between these two."

### Approach 3: Knuth's rule for the cuts (recommended)

#### What I say out loud

> "The best cut for (l, r) lies between the best cut for (l, r − 1) and the best cut for (l + 1, r). Both are known when I come to (l, r). So I search only this range. A single range can be long, but along a diagonal of the table the ranges join end to end. So all ranges on a diagonal together have about n steps, and there are n diagonals."

#### Intuition

**Why should the cut move like this?** Add a number at the right end. The right part gets heavier. To balance this, the cut may move to the right, but there is no reason to move it to the left. In the same way, remove the first number. The left part gets lighter, and the cut may move to the right to give it more.

This is **Knuth's optimization**, which gave the problem its name.

**Why are the short ranges cheap in total?** Look at the parts with the same length. Each range starts where the one before it ended:

```text
parts of length 3 in Example 1       range of cuts

(0, 3)     cut(0,2) .. cut(1,3)      1 .. 2
(1, 4)     cut(1,3) .. cut(2,4)           2 .. 3
(2, 5)     cut(2,4) .. cut(3,5)                3 .. 4
```

Notice that neighbours share only one cut. So the ranges of one length together cover at most the n borders once, plus one shared cut per part.

**One row for the cuts.** The entry (l, r) needs `cut(l, r - 1)` from the same row and `cut(l + 1, r)` from the row below. If I overwrite one array from left to right, then `cut[r - 1]` is already new and `cut[r]` is still old. That is exactly what I need.

```mermaid title="Where the search range for (l, r) comes from"
flowchart LR
    A["cut[r - 1]: already from row l"] --> C["search m from cut[r - 1] to cut[r]"]
    B["cut[r]: still from row l + 1"] --> C
    C --> D["store the best m in cut[r]"]
    D --> E["it is the lower end for (l, r + 1)"]
    D --> F["it is the upper end for (l - 1, r)"]
```

#### Algorithm

1. Compute the prefix sums. For l = n − 1 down to 0, create row l of `cost`.
2. Set `cut[l + 1] = l + 1`. The part (l, l + 1) has no cut. This value makes the first range right: for r = l + 2, the only cut is l + 1.
3. For r = l + 2 to n: let `from = cut[r - 1]` and `to` be the smaller of `cut[r]` and r − 1. Search m in this range, and store the leftmost best cut in `cut[r]`.
4. `cost[l][r - l]` is the best value plus the sum of the part. At the end print `cost[0][n]`.

#### Why it is correct

I write C(l, r) for the best cost and w(l, r) for the sum of the part. C is 0 for parts with one number or none. For a ≤ b ≤ c ≤ d, two facts about sums are needed:

- w(a, c) + w(b, d) = w(a, d) + w(b, c). Both sides count the middle twice.
- w(b, c) ≤ w(a, d), because all numbers are positive.

**Step 1: C fulfils the quadrangle inequality**, for all a ≤ b ≤ c ≤ d:

C(a, c) + C(b, d) ≤ C(a, d) + C(b, c).

I use induction on the length d − a. If a = b or c = d, both sides are equal. Otherwise let y be a best cut of (a, d).

- *y ≤ b.* If y = b = c, the left side is C(a, y) + C(y, d), which is C(a, d) − w(a, d). Done. Otherwise y < c, so y is a possible cut of (a, c). Then

  C(a, d) + C(b, c) = w(a, d) + C(a, y) + C(y, d) + C(b, c)
  ≥ w(a, c) + C(a, y) + C(y, c) + C(b, d) ≥ C(a, c) + C(b, d).

  The first ≥ uses the inequality for the shorter range y ≤ b ≤ c ≤ d.
- *y ≥ c.* This is the mirror image.
- *b < y < c.* Then (b, c) has at least two numbers. Let z be its best cut, and let z ≤ y; the other case is the mirror image. Cut (a, c) at z and (b, d) at y. The sums w are equal on both sides. What remains is C(a, z) + C(b, y) ≤ C(a, y) + C(b, z), and this is the inequality for the shorter range a ≤ b ≤ z ≤ y.

**Step 2: the best cuts are in order.** Let u be the leftmost best cut of (l, r − 1), and take a cut m < u. For (l, r − 1), m is strictly worse than u. The inequality for m < u ≤ r − 1 < r says

C(m, r) − C(u, r) ≥ C(m, r − 1) − C(u, r − 1).

So m is strictly worse than u for (l, r) as well. The leftmost best cut of (l, r) is at u or behind it.

Now let v be the leftmost best cut of (l + 1, r), and take m > v. The inequality for l < l + 1 ≤ v < m says

C(l, m) − C(l, v) ≥ C(l + 1, m) − C(l + 1, v).

So for (l, r), m isn't better than v. The leftmost best cut is at v or before it.

So the search range always contains the leftmost best cut, and the cost is right.

**The source:** the rule is from D. E. Knuth, "Optimum Binary Search Trees", Acta Informatica 1, 1971. F. F. Yao gave the general form with the quadrangle inequality in "Efficient Dynamic Programming Using Quadrangle Inequalities", STOC 1980.

**The 30-second version to say to the interviewer:**

> "If I add a number on the right, the right part gets heavier, so the best cut can only move right. If I take a number away on the left, the left part gets lighter, and again the cut can only move right. So the cut of (l, r) is between the cuts of (l, r − 1) and (l + 1, r). The exact proof uses the quadrangle inequality, which passes from the sums to the costs by induction. And the ranges of all parts with the same length join end to end, so each length costs O(n)."

#### Dry run

Example 1, in the order of the program. "Cut" is the value that is stored in `cut[r]`.

| Part | Range of cuts | Best (left + right) | Cut | Cost |
|---|---|---|---|---|
| (3, 5) | 4..4 | 0 | 4 | 7 |
| (2, 4) | 3..3 | 0 | 3 | 5 |
| (2, 5) | 3..4 | 5 | 4 | 15 |
| (1, 3) | 2..2 | 0 | 2 | 10 |
| (1, 4) | 2..3 | 5 | 2 | 17 |
| (1, 5) | 2..4 | 15 | 2 | 32 |
| (0, 2) | 1..1 | 0 | 1 | 9 |
| (0, 3) | 1..2 | 9 | 2 | 21 |
| (0, 4) | 2..2 | 14 | 2 | 28 |
| (0, 5) | 2..2 | 24 | 2 | 43 |

In the last two rows one candidate is left, because both neighbours have the cut 2. In total 15 cuts are tried instead of 20. The gain grows quickly with n.

#### Java code

```java title="Approach 3: Knuth's rule for the cuts (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in);
        long[] sum = new long[n + 1];                       // sum[i] = x[1] + ... + x[i]
        for (int i = 1; i <= n; i++) sum[i] = sum[i - 1] + read(in);

        long[][] cost = new long[n][];                      // cost[l][r - l] for the borders l < r
        int[] cut = new int[n + 1];                         // cut[r] = leftmost best cut of the part l..r
        for (int l = n - 1; l >= 0; l--) {
            cost[l] = new long[n - l + 1];                  // cost[l][1] = 0: a single value
            cut[l + 1] = l + 1;                             // no real cut; a border for the next search
            for (int r = l + 2; r <= n; r++) {
                // cut[r - 1] is already from this row, cut[r] is still from the row l + 1.
                int from = cut[r - 1], to = Math.min(cut[r], r - 1);
                long best = Long.MAX_VALUE;
                for (int m = from; m <= to; m++) {
                    long both = cost[l][m - l] + cost[m][r - m];
                    if (both < best) {
                        best = both;
                        cut[r] = m;
                    }
                }
                cost[l][r - l] = best + sum[r] - sum[l];
            }
        }
        System.out.println(cost[0][n]);
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n²).** Take all parts with the length d. Their ranges have the sizes cut(l + 1, l + d) − cut(l, l + d − 1) + 1. In the sum over l, almost everything cancels. What stays is one last cut minus one first cut, less than n, plus 1 for each part. Over all lengths this is at most about n² + n²/2 = 1.5 · n², that is 37.5 million for n = 5000.

I counted the tried cuts for n = 5000: 25,144,384 for random numbers, 24,990,001 for equal ones, and 37,477,504 for many ones between two values of 10^9. The full search would try 20,833,332,500.

The entry `cost[m][r - m]` lies in another row for each m, so the processor often has to wait for memory. On my laptop the whole program took between 0.16 and 0.19 seconds per run (JDK 17, three runs for two of these inputs, with 450 MB of heap; one machine, so only a rough guide).

#### Space complexity

**O(n²)**: 12.5 million `long` values for the costs, 100 MB. The cuts take only one row. A full square for costs and a full square for cuts would take 300 MB.

#### The bridge to the next approach

> "The table is the largest part now. Every cost is needed later, so I can't throw rows away. If I want less memory, I need a way without a table. There is one: build the plan from the leaves up."

### Alternative: Join neighbours without a table (Garsia and Wachs)

#### What I say out loud

> "I can also read the problem backwards. Start with single numbers and join neighbours until one part is left. Joining costs the new sum. There is a known greedy rule for which two to join. It needs only the list itself. I know the rule and can test it, but I can't prove it here."

#### Intuition

Joining the two smallest neighbours first is tempting, but wrong: `9 4 7 5` gives 52 that way, and 50 is the best. The rule of Garsia and Wachs repairs this with one more step. It joins a pair, and then it *moves* the sum to the left, behind the first number that isn't smaller.

```text
9  4  7  5       9 > 7, but 4 <= 5: join 4 and 7, sum 11
11 9  5          11 moves left, in front of the 9
14 11            11 > 5, so join the last pair 9 and 5; 14 moves too
25               join the rest: 11 + 14 + 25 = 50
```

Look at the second line. After the move, 11 stands in front of 9, and then 9 and 5 are joined. They weren't neighbours in the original array. So the joins themselves are not a legal plan. The theorem says that a legal plan with the same total cost exists. Here it is `9 4` and `7 5`: 25 + 13 + 12 = 50.

#### Algorithm

1. Find the first place i where the left neighbour of a[i] isn't larger than its right neighbour. If there is none, take the last pair.
2. Join a[i − 1] and a[i], and add the sum to the total.
3. Remove both. Going left from there, put the sum directly behind the first value that is at least as large.
4. Repeat until one value is left.

#### Why it is correct

The proof is long, and I don't give it here. The source is A. M. Garsia and M. L. Wachs, "A New Algorithm for Minimum Cost Binary Trees", SIAM Journal on Computing 6(4), 1977. It shows two things: the joins give each number a depth, there is a legal tree with exactly these depths, and no legal tree is cheaper.

What I did check: the program gives the same results as the table on 1,700 random arrays with up to 99 numbers, and on arrays with 5000 numbers.

#### Dry run

Example 1.

| List | Joined | Sum moves to | Total |
|---|---|---|---|
| `2 7 3 2 5` | 2 and 7 (2 ≤ 3) | the front: `9 3 2 5` | 9 |
| `9 3 2 5` | 3 and 2 (3 ≤ 5) | behind the 9: `9 5 5` | 14 |
| `9 5 5` | 5 and 5 (last pair) | in front of the 9: `10 9` | 24 |
| `10 9` | 10 and 9 | `19` | 43 |

In the third row the sum 10 passes the 9. This is the step that a plain greedy rule doesn't have.

#### Java code

```java title="Alternative: join neighbours without a table"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in);
        long[] a = new long[n];                             // the sums that are still there, in a[0..size-1]
        for (int i = 0; i < n; i++) a[i] = read(in);

        long total = 0;
        for (int size = n; size > 1; size--) {
            int i = 1;                                      // the first i whose left neighbour is not larger than its right one
            while (i < size - 1 && a[i - 1] > a[i + 1]) i++;
            long joined = a[i - 1] + a[i];
            total += joined;
            System.arraycopy(a, i + 1, a, i, size - i - 1); // close the gap at i; place i - 1 is free now
            int j = i - 1;
            while (j > 0 && a[j - 1] < joined) {            // move left, behind the first value that is not smaller
                a[j] = a[j - 1];
                j--;
            }
            a[j] = joined;
        }
        System.out.println(total);
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n²)** as written: each of the n − 1 joins may walk through the whole list. For n = 5000 the walks took at most 20,822,502 steps in my tests, for falling numbers. With a balanced search tree for the list, O(n log n) is possible.

#### Space complexity

**O(n)**: one array.

## 5. Comparison table

n = number of values. No approach depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Try every first cut | O(3^n) | O(3^n) | O(n) |
| 2. Table over all parts | O(n³) | O(n³) | O(n²) |
| 3. Knuth's rule | O(n²) | O(n²) | O(n²) |
| Alternative: join neighbours | O(n²) | O(n²) | O(n) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Try every first cut | Shows the recursion | Exponential | To check other programs |
| 2. Table over all parts | Works for every cost function | 2 · 10^10 steps | If n is at most a few hundred |
| 3. Knuth's rule | One more array, and only the borders of a loop change | Needs a proof; 100 MB | The answer in an interview |
| Alternative: join neighbours | Very little memory, short | Hard to prove; only for this cost | If n is much larger than 5000 |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. Write Approach 2 first, or at least its formula. Then change the borders of the inner loop and explain why this is allowed.

**Is it optimal?** For the table method, yes: it has about n²/2 entries, and each one costs O(1) on average. For the problem itself, no: Garsia and Wachs show an O(n log n) method.

**When another one is better in practice:** if memory is tight or n is around 10^5, take the alternative with a search tree.

**Where to stop:** after Approach 3. Mention the memory of the table on your own. It is the most practical question here.

## 7. Interview script: code it and test it

### What I say while coding

> "I use borders 0 to n. The part (l, r) has the numbers l + 1 to r. Both halves of a cut share the border m."

> "Row l has n − l + 1 places, and the index is r − l. That halves the memory."

> "l runs downwards, because (l, r) needs rows with a larger l."

> "I read `cut[r]` into `to` before the loop. The loop overwrites `cut[r]`, so I must not use it as the loop border directly."

> "The minimum with r − 1 matters only for r = l + 2. There `cut[r]` is the value l + 2 that I set for the single number."

> "I add the sum once, after the search. It is the same for all cuts."

### Testing out loud

**A normal case, Example 1:** the part (0, 5) has only the candidate 2. The cost is 9 + 15 + 19 = 43. Correct.

**One number, `7`:** the row has two places, and the loop over r doesn't start. It prints `0`. Correct.

**Two numbers, `5 9`:** the part (0, 2) has the range 1..1. It prints `14`. Correct.

**All equal, `4 4 4 4`:** (0, 4) has the range 1..2. Cut 1 gives 0 + 20, cut 2 gives 8 + 8 = 16. It prints 16 + 16 = `32`. Correct.

**Doubling numbers, `1 2 4 8 16`:** the last part has the range 3..4 and takes the cut 4. The largest number comes off first each time. It prints 31 + 15 + 7 + 3 = `56`. Correct.

**The largest values, four times 10^9:** the cost is 4 · 10^9 + 2 · 2 · 10^9. It prints `8000000000`. Correct.

**Official tests:** the site stores two of the three CSES tests for this problem, with n = 10 and n = 500. Approaches 2 and 3 and the alternative pass both. Approach 1 can't finish 500 numbers. As these tests are small, I also compared all programs with an independent one, up to n = 5000 for the fast ones.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 4 min | Cost of a move, number of moves, one tree by hand |
| Recursion and table | 8 min | Borders, formula, order of the rows, n³ |
| Observation | 6 min | Best cuts in a small table, order in rows and columns |
| Why it is fast | 5 min | Ranges of one length join end to end |
| Code | 8 min | Triangular rows, one row of cuts |
| Test | 5 min | Example 1, one number, equal numbers |
| Challenges and follow-ups | 7 min | Proof idea, memory |
| Reserve | 2 min | |

**Where the time should go:** into a correct table with a clear order. Knuth's rule then changes two loop borders.

**If you get stuck:**

1. If the formula doesn't come, draw a plan as a tree. The root is the first cut, and its two children are smaller problems.
2. If n³ is all you have, write it. Then print the best cuts for a small input and look for an order.
3. If you can't prove the rule, say what you know: the intuition with the heavier side, the name of the rule, and that it needs a condition on the cost.

## 9. Interviewer challenges

### About the idea

#### A single search range can still be long. Why is the total only O(n²)?

**What they are testing:** an amortized argument, that is, counting over many steps together.

**How to reason:** group the parts so that the ranges fit together.

**What I say:** "I group by length. For parts of the same length, the upper end of one range is the lower end of the next one. So on one diagonal the ranges cover the borders once, with one shared cut between neighbours. That's less than 2n steps for one length, and there are n lengths."

**Nuance:** the order in which the program computes the parts is different, row by row. That doesn't matter for counting.

#### What do you need from the cost function?

**What they are testing:** whether you would use the rule blindly.

**How to reason:** look at the two facts about sums in the proof.

**What I say:** "Two things. First, the quadrangle inequality: two overlapping parts cost at most as much as the outer one plus the inner one. For sums it holds with equality. Second, a part inside another one costs at most as much. For this I need that the numbers aren't negative. Then the inequality passes on to the table, and the cuts are in order."

**Nuance:** these conditions are sufficient, not necessary. For costs like the product in [[nc-burst-balloons|Burst Balloons]], they don't hold in general, so the cubic loop stays.

#### Isn't this Huffman coding?

**What they are testing:** whether you see the difference between free and neighbouring pairs.

**How to reason:** in both problems the cost is value times depth. What may be joined?

**What I say:** "Huffman may join any two numbers. Here only neighbours belong together. For Example 1, Huffman's rule gives 42, and the right answer is 43. So it's only a lower bound. The version with free order is [[cses-stick-divisions|Stick Divisions]]."

**Nuance:** if the numbers are sorted, both give the same cost, because Huffman's tree can then be arranged in the given order.

### About the implementation

#### How much memory do you use, and can it be less?

**What they are testing:** practical numbers.

**How to reason:** count the entries for n = 5000, and ask which are needed later.

**What I say:** "There are 12.5 million parts with 8 bytes each, so 100 MB. I store only the half with l < r. For the cuts, one row is enough, since I read one value from the current row and one from the row below. The costs must all stay, because a later search can ask for (m, r) with any m."

**Nuance:** if the plan itself has to be printed, all cuts are needed too. As `short` values that is another 25 MB.

## 10. Follow-up questions the interviewer might ask

**"Print the splits, not only the cost."**
Keep the cuts of all parts in a triangular table and walk down from (0, n). O(n²) time and space.

**"What if n is 10^5?"**
The table has 5 · 10^9 entries, which is too much. Use the joining method of Garsia and Wachs with a balanced search tree: O(n log n) time and O(n) space.

**"What if parts may be split into any two groups, not only neighbours?"**
Then it's Huffman coding: always join the two smallest numbers, with a heap. O(n log n) time, O(n) space. See [[cses-stick-divisions|Stick Divisions]].

**"What if a split costs the length of the part, not its sum?"**
That is the case where all numbers are 1. The same program works, in O(n²). Splitting into equal halves is best then, so even O(log n) different lengths are enough.

**"Cut the array into exactly k pieces with the smallest sum of squares."**
Then the table is over prefixes and pieces, and the best cuts are again in order. Divide and conquer gives O(k · n log n) time and O(n) space. See [[cses-subarray-squares|Subarray Squares]].

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Splitting into halves of nearly equal sums.** `7 3 3 5` gives 36 instead of 35 (verified).
- **Joining the two smallest neighbours first.** `9 4 7 5` gives 52 instead of 50 (verified).
- **Using Huffman's rule.** Example 1 gives 42, which no legal plan reaches (verified).
- **Using Knuth's rule for any interval table.** Without the condition on the cost, the best cut may lie outside the range, and the program gives no warning.

### Implementation mistakes

> [!MISTAKE] Using `cut[r]` as the loop border while the loop changes it
> With `m <= Math.min(cut[r], r - 1)` in the loop head, the first improvement sets `cut[r]` to m and ends the search. Example 1 gives 53 instead of 43 (verified). Read the border into `to` first.

- **No minimum with r − 1.** The search for (l, l + 2) then tries the cut l + 2, which isn't inside. Example 1 ends with an `ArrayIndexOutOfBoundsException` (verified).
- **`from = cut[r]` instead of `cut[r - 1]`.** The range is empty for parts with two numbers, and the program prints nonsense such as `-9223372036854775790` for Example 1 (verified).
- **`int` prefix sums.** Four values of 10^9 give `-3884901888` (verified).
- **l from left to right.** The rows below don't exist yet. Example 1 ends with an exception (verified).
- **A full square of `long` for the costs and another table for the cuts.** That is 300 MB for n = 5000, if the cuts are `int`.

## 12. Pattern recognition

**The pattern:** interval DP with Knuth's optimization. The best split of an interval lies between the best splits of the two intervals that are shorter by one.

**Signals in the problem statement:**

- Something is split or joined step by step, and only neighbours count.
- The cost of a step is the sum of the whole interval, not dependent on the split place.
- n is around 5000: n² fits and n³ doesn't.
- All values are positive.

**Related problems in this list:**

- [[cses-stick-divisions|Stick Divisions]]: the same cost with free order, solved by a heap.
- [[nc-burst-balloons|Burst Balloons]]: a table over intervals, for which all splits must be tried.
- [[cses-removal-game|Removal Game]]: a table over intervals with only two choices per entry.
- [[cses-subarray-squares|Subarray Squares]]: ordered cuts in a table over prefixes.
- [[cses-houses-and-schools|Houses and Schools]]: ordered cuts with another cost.

**Takeaway:** after writing an interval table, print the best splits. If they are ordered in rows and columns, look for a proof, and search only between the neighbours.

## 13. 60-second revision card

**Key insight:** cut(l, r − 1) ≤ cut(l, r) ≤ cut(l + 1, r). The search ranges of one length join end to end.

**Invariant:** when (l, r) is computed, `cut[r - 1]` belongs to row l and `cut[r]` to row l + 1.

**Complexity:** O(n²) time, O(n²) space (100 MB for n = 5000 as a triangle).

**Code skeleton:**

```java title="Knuth Division with one row of cuts"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in);
        long[] sum = new long[n + 1];
        for (int i = 1; i <= n; i++) sum[i] = sum[i - 1] + read(in);
        long[][] cost = new long[n][];
        int[] cut = new int[n + 1];
        for (int l = n - 1; l >= 0; l--) {
            cost[l] = new long[n - l + 1];
            cut[l + 1] = l + 1;
            for (int r = l + 2; r <= n; r++) {
                int from = cut[r - 1], to = Math.min(cut[r], r - 1);
                long best = Long.MAX_VALUE;
                for (int m = from; m <= to; m++) {
                    long both = cost[l][m - l] + cost[m][r - m];
                    if (both < best) {
                        best = both;
                        cut[r] = m;
                    }
                }
                cost[l][r - l] = best + sum[r] - sum[l];
            }
        }
        System.out.println(cost[0][n]);
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

**Main traps:**

- l from right to left, r from left to right.
- Copy `cut[r]` into `to` before the loop, and limit it to r − 1.
- `cut[l + 1] = l + 1` for a single number.
- Add the sum once, outside the search.
- `long`, and only half of the table.

**What to say in one breath:** "The first cut costs the whole sum, and then both parts are independent. So it's a table over intervals with n cubed steps. The best cut can only move right when I add a number on the right or remove one on the left. So I search only between the cuts of these two shorter parts. For one length these ranges join end to end, so the total is n squared."
