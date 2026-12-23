---
problemId: cses-increasing-subsequence-ii
title: Increasing Subsequence II
source: cses
sourceUrl: https://cses.fi/problemset/task/1748
difficulty: medium
patterns: [dp, counting, fenwick-tree, coordinate-compression]
relatedLessons: [a11-lis, a12-fenwick, a11-1d-dp, a11-subsequences, a3-lower-upper-bounds, a2-prefix-suffix]
companies: []
timeToSolve: 40
---

## 1. Problem restatement

You are given an array of n integers. Choose one or more positions and read the numbers there from left to right. Count the choices for which each number is larger than the one before it. Two choices with different positions count as two, even if they show the same numbers. Print the count modulo 10^9 + 7.

**Example 1** (the CSES example)

- Input: `3` and `2 1 3`
- Output: `5`
- Why: the choices are 2, 1, 3, then 2 3 and 1 3. The pair 2 1 falls, so it is not counted.

**Example 2** (an extra example)

- Input: `5` and `3 1 2 2 4`
- Output: `13`
- Why: there are five single numbers. The pairs are 3 4, 1 4, and with each of the two 2s: 1 2 and 2 4. That makes six pairs. And 1 2 4 is possible with each of the two 2s. 5 + 6 + 2 = 13. The pair 2 2 does not count, since the second 2 is not larger.

**What the problem statement guarantees**

- 1 ≤ n ≤ 2 · 10^5.
- 1 ≤ x_i ≤ 10^9.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. The question sounds like the one for the longest increasing choice. But try whether the fast method for that question helps you here.

**How to practise**

1. Set a timer for 40 minutes and talk out loud.
2. Write down all 13 choices for `3 1 2 2 4`, and group them by their last number.
3. Find a solution that compares all pairs of positions. Test it with both examples.
4. Look at what the inner loop adds up. How could you get this sum without looking at every earlier number?
5. Write the fast version. Test it with equal numbers.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Take all choices that end with one fixed number. Remove this number from each of them. What is left, and how many of these can be empty?

> [!HINT] Hint 2: the kind of tool you need
> For each number you need a sum over all earlier, smaller numbers. Store the counts by value instead of by position. Then you need the sum of the beginning of an array, while the array keeps changing. There is a tree structure for this that needs only a few lines.

> [!HINT] Hint 3: almost the whole plan
> Replace each number by its place in the sorted order; equal numbers get the same place. Keep a Fenwick tree with one counter per place. For each number: ways = 1 + the sum over all smaller places. Add ways to the counter of its own place, and to the total. Everything modulo 10^9 + 7.

**Check yourself before revealing the walkthrough**

- [ ] `2 1 3` gives 5
- [ ] `3 1 2 2 4` gives 13, not 17
- [ ] `4 4 4` gives 3
- [ ] Thirty rising numbers give 73741816
- [ ] 200,000 numbers finish within a second

## 3. Interview script: understand the problem (≈3 min)

**Me:** I count increasing subsequences of every length, not only the longest ones?

**Interviewer:** All of them. A single number counts too.

**Me:** Does the empty one count?

**Interviewer:** Check it with the example.

**Me:** For `2 1 3`, the explanation lists five: [2], [1], [3], [2, 3] and [1, 3]. So the empty one isn't counted. And if the array contains the same number twice?

**Interviewer:** Same values at different positions are counted separately.

**Me:** So I count positions, not value lists. Two equal numbers can't both be in one subsequence, though, because the second isn't larger. Let me do an example with that, sorted by the last number.

```text
array:   3   1   2   2   4            (2a and 2b are the two 2s)

last number 3:    3                                          1
last number 1:    1                                          1
last number 2a:   2a    1 2a                                 2
last number 2b:   2b    1 2b                                 2
last number 4:    4     3 4    1 4    2a 4    1 2a 4
                                      2b 4    1 2b 4         7
                                                           ----
                                                            13
```

**Me:** In the group of the 4, everything except the single 4 is one of the earlier subsequences with a 4 added. There were 1 + 1 + 2 + 2 = 6 earlier ones, and all of them end with something smaller than 4. So 6 + 1 = 7.

**Interviewer:** Good observation. How large can the count be?

**Me:** If all numbers rise, every non-empty choice counts: 2^n − 1. That's why there is a modulus.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ n ≤ 2 · 10^5 | All pairs are 2 · 10^10, too many. I need about O(n log n). |
| 1 ≤ x_i ≤ 10^9 | An array with one counter per possible value would need about 4 GB. I use ranks instead. |
| Result modulo 10^9 + 7 | I only add, so I can reduce after each addition. |
| Same values at other positions count separately | Every position has its own number of ways. I must not merge equal numbers into one. |
| Time limit 1 s | Fast input with `BufferedReader` and `StringTokenizer`. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| All lengths count, the empty choice does not | The answer is the sum over all possible last numbers. |
| Strictly increasing | Equal numbers never stand in the same subsequence. The sum must stop **before** the own value. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| All numbers can be read before the calculation starts | I need the sorted order to give out the ranks. |
| "Modulo" means the remainder from 0 to 10^9 + 6 | There are no subtractions, so negative remainders can't appear. |

### Edge cases I will keep in mind

- One number: `5`, answer 1.
- All equal: `4 4 4`, answer n.
- Falling: `3 2 1`, also n.
- Rising: `1 2 3`, answer 2^n − 1.
- The largest values with a repetition: `1000000000 1 1000000000`.
- The first rising array whose count is above the modulus: 30 numbers.
- The largest input: 200,000 numbers.

## 4. Think out loud: from first idea to best solution

> "I group the subsequences by their last number. The number of ways for one position is 1, plus the ways of all earlier smaller numbers. As a recursion this is exponential, as a table it's quadratic. The inner loop is a sum over smaller values. If I store the ways by value, it's the sum of a prefix, and a Fenwick tree gives me that in log n."

The method "answer a small question once, store it, and build larger answers from it" is explained in [[cses-dice-combinations|Dice Combinations]]. There, the last throw was one of six. Here, the number before the last one can be any earlier, smaller number.

The fast trick from [[cses-increasing-subsequence|Increasing Subsequence]] does not help. It keeps only the best subsequence of each length and forgets the others. For counting, nothing may be forgotten.

### Approach 1: Build every subsequence from its end (too slow)

#### What I say out loud

> "`endingAt(i)` is the number of increasing subsequences whose last number is x[i]. One of them is x[i] alone. In all others, some x[j] stands directly before it, with j smaller than i and x[j] smaller than x[i]. For each such j, there are `endingAt(j)` ways to begin. I add them all up."

#### Intuition

Here are all calls for the 4 in Example 2.

```mermaid title="All calls of endingAt for the 4 in 3 1 2 2 4"
flowchart TD
    A["4: 7 ways"] --> B["3: 1 way"]
    A --> C["1: 1 way"]
    A --> D["2a: 2 ways"]
    A --> E["2b: 2 ways"]
    D --> F["1: 1 way, again"]
    E --> G["1: 1 way, again"]
```

Notice that there are seven boxes and seven ways. Each box is exactly one subsequence: read the numbers from the box up to the root. The box at the bottom left is 1, 2a, 4. So this program really visits every subsequence once. That is why it can't be fast, and also why it is a good reference for tests.

There is no arrow from 2b to 2a. They are equal, so one can't follow the other.

#### Algorithm

1. `endingAt(i)`: start with `ways = 1` for x[i] alone.
2. For each j < i with x[j] < x[i]: add `endingAt(j)`, modulo 10^9 + 7.
3. The answer is the sum of `endingAt(i)` over all i.

#### Why it is correct

- **Nothing is missing:** each increasing subsequence has a last position i. It is a single number, or it has exactly one position j directly before the last.
- **Nothing is counted twice:** the last position and the position before it are fixed for each subsequence. So it belongs to one group only. Two 2s at different positions are different values of j, so they are counted separately, as required.
- **Only increasing ones are counted:** x[i] is added only behind a smaller number.

#### Dry run

Example 2, `3 1 2 2 4`.

| i | x[i] | Smaller numbers before it | `endingAt(i)` | Calls | `total` |
|---|---|---|---|---|---|
| 0 | 3 | none | 1 | 1 | 1 |
| 1 | 1 | none | 1 | 1 | 2 |
| 2 | 2 | 1 | 1 + 1 = 2 | 2 | 4 |
| 3 | 2 | 1 | 1 + 1 = 2 | 2 | 6 |
| 4 | 4 | 3, 1, 2, 2 | 1 + 1 + 1 + 2 + 2 = 7 | 7 | 13 |

It prints `13`, after 13 calls.

#### Java code

```java title="Approach 1: build every subsequence from its end (only for small n)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    static BufferedReader in;
    static StringTokenizer st;
    static final int MOD = 1_000_000_007;

    public static void main(String[] args) throws IOException {
        in = new BufferedReader(new InputStreamReader(System.in));
        st = new StringTokenizer("");
        int n = nextInt();
        int[] x = new int[n];
        for (int i = 0; i < n; i++) x[i] = nextInt();

        int total = 0;
        for (int i = 0; i < n; i++) total = (total + endingAt(x, i)) % MOD;
        System.out.println(total);
    }

    /** The number of increasing subsequences whose last number is x[i]. */
    static int endingAt(int[] x, int i) {
        int ways = 1;                                    // x[i] alone
        for (int j = 0; j < i; j++) {                    // x[j] = the number directly before x[i]
            if (x[j] < x[i]) ways = (ways + endingAt(x, j)) % MOD;
        }
        return ways;
    }

    static int nextInt() throws IOException {
        while (!st.hasMoreTokens()) st = new StringTokenizer(in.readLine());
        return Integer.parseInt(st.nextToken());
    }
}
```

#### Time complexity

**O(n · 2^n) in the worst case.** There is one call for each increasing subsequence, and each call has a loop of up to n steps. For 20 rising numbers I counted 1,048,575 calls, for 29 rising numbers 536,870,911. One more number doubles the work.

#### Space complexity

**O(n)** for the array and the call stack. A subsequence has at most n numbers, so at most n calls are open.

#### The bridge to the next approach

> "The program counts in steps of one. But look at the picture: `endingAt` for the 1 is always 1, whoever asks. There are only n different questions. If I store the n answers, I can add a whole group at once, instead of visiting each member."

### Approach 2: A table with the number of ways per position (too slow for this n)

#### What I say out loud

> "`ways[i]` is the number of increasing subsequences that end with x[i]. I go from left to right. `ways[i]` is 1 plus the sum of `ways[j]` over all smaller earlier numbers. The answer is the sum of the whole table, because every subsequence ends at exactly one position."

#### Intuition

```text
position    0     1     2     3     4
number      3     1     2     2     4
ways        1     1     2     2     ?

all four earlier numbers are smaller than 4:
            1  +  1  +  2  +  2  = 6,  and the 4 alone: 7
total       1  +  1  +  2  +  2  +  7  = 13
```

Compare this with the table for the **longest** subsequence. There, each entry takes the maximum over the smaller earlier numbers, and the answer is a maximum too. Here both are sums. The set of numbers that may stand before x[i] is the same.

#### Algorithm

1. For i from 0 to n − 1: `ways[i]` = 1 + the sum of `ways[j]` over all j < i with x[j] < x[i], modulo 10^9 + 7.
2. Add `ways[i]` to `total`.
3. Print `total`.

#### Why it is correct

**Invariant:** before the round for i, `ways[0]` to `ways[i − 1]` are right. The rule reads only these. By the grouping of Approach 1, `ways[i]` is right as well. Reducing after each addition is allowed, since the remainder of a sum depends only on the remainders of its parts.

#### Dry run

Example 2. The parts are written as number (ways).

| i | x[i] | What is added to 1 | `ways[i]` | `total` |
|---|---|---|---|---|
| 0 | 3 | nothing | 1 | 1 |
| 1 | 1 | nothing, 3 is larger | 1 | 2 |
| 2 | 2 | 1 (1) | 2 | 4 |
| 3 | 2 | 1 (1), but not the other 2 | 2 | 6 |
| 4 | 4 | 3 (1), 1 (1), 2 (2), 2 (2) | 7 | 13 |

It prints `13`.

#### Java code

```java title="Approach 2: a table with the number of ways per position (only for small n)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    static BufferedReader in;
    static StringTokenizer st;
    static final int MOD = 1_000_000_007;

    public static void main(String[] args) throws IOException {
        in = new BufferedReader(new InputStreamReader(System.in));
        st = new StringTokenizer("");
        int n = nextInt();
        int[] x = new int[n];
        int[] ways = new int[n];                         // ways[i] = increasing subsequences that end with x[i]
        int total = 0;
        for (int i = 0; i < n; i++) {
            x[i] = nextInt();
            ways[i] = (1 + waysBefore(x, ways, i)) % MOD;     // alone, or added to an earlier one
            total = (total + ways[i]) % MOD;             // every one ends somewhere: add them all
        }
        System.out.println(total);
    }

    /** The number of earlier increasing subsequences that x[i] can be added to. */
    static int waysBefore(int[] x, int[] ways, int i) {
        int sum = 0;
        for (int j = 0; j < i; j++) {
            if (x[j] < x[i]) sum = (sum + ways[j]) % MOD;
        }
        return sum;
    }

    static int nextInt() throws IOException {
        while (!st.hasMoreTokens()) st = new StringTokenizer(in.readLine());
        return Integer.parseInt(st.nextToken());
    }
}
```

#### Time complexity

**O(n²):** n(n − 1)/2 pairs. For n = 200,000 that is 19,999,900,000. At a rough 10^8 simple steps per second, that takes minutes.

#### Space complexity

**O(n)** for the two arrays.

#### The bridge to the next approach

> "The inner loop computes one sum: the ways of all earlier numbers that are smaller than x. I scan positions, but the condition is about values. So let me keep the ways in an array by value. Then the sum is the beginning of this array, up to x − 1. With a plain array, adding is one step, but the sum is long. With ready prefix sums, reading is one step, but each new number changes many of them. I need something in between: both in O(log n). That's what a Fenwick tree does."

### Approach 3: A Fenwick tree over the sorted values (recommended)

#### What I say out loud

> "First I replace each number by its rank in the sorted order. Equal numbers get the same rank. Then I go from left to right. The Fenwick tree has one counter per rank: the ways of all subsequences that end with this value. For x with rank r, the ways are 1 plus the sum over the ranks 1 to r − 1. I stop at r − 1, so equal numbers don't chain. Then I add the ways at rank r and to the total."

#### Intuition

**Step 1, ranks.** The values go up to 10^9, but there are at most 200,000 different ones. Only their order matters. The rank of a number is the index of its first occurrence in the sorted array, plus 1. This is called **coordinate compression**.

```text
sorted array      1   2   2   3   4
first index + 1   1   2       4   5

input             3   1   2   2   4
ranks             4   1   2   2   5
```

Notice that both 2s have rank 2, and rank 3 is not used. A gap does no harm: its counter stays 0.

**Step 2, the tree.** A **Fenwick tree** is an array in which cell c holds the sum of a block of counters. The block ends at c, and its length is the lowest 1-bit of c. In Java this bit is `c & -c`.

```text
rank             1     2     3     4     5
cell 1         [ 1 ]
cell 2         [ 1  -  2 ]
cell 3                     [ 3 ]
cell 4         [ 1  -  2  -  3  -  4 ]
cell 5                                 [ 5 ]
```

- **Sum of the ranks 1 to r:** take cell r, remove its block, and go on with what is left: `r -= r & -r`. For r = 3, these are the cells 3 and 2.
- **Add at rank r:** all cells whose block contains r must grow: `r += r & -r`. For r = 1, these are the cells 1, 2 and 4.

Both walks have at most about log₂ n steps. The reason is in the lesson [[a12-fenwick|Fenwick Tree]].

#### Algorithm

1. Read all numbers and sort a copy.
2. For each number x, from left to right:
   - r = the first index of x in the sorted copy, plus 1, found by binary search.
   - `ways` = (1 + sum of the ranks 1 to r − 1) modulo 10^9 + 7.
   - Add `ways` at rank r, and to `total`.
3. Print `total`.

#### Why it is correct

**Invariant:** before the round for position i, the counter of rank r is the sum of `ways[j]` over all j < i whose number has rank r.

- **The sum is the inner loop of Approach 2.** The tree contains only earlier positions, because later ones have not been added yet. The ranks below r are exactly the smaller values. Equal values have rank r itself and are left out. So the sum has the same parts.
- **Adding, not replacing.** The second 2 must not delete the first one, since both can stand before the 4. So the counter of rank 2 grows from 2 to 4.
- **The modulus** is applied after every addition, in the cells and in the sums. All stored numbers are below 10^9 + 7, so a sum of two is at most 2,000,000,012 and fits in an `int`.

**The 30-second version to say to the interviewer:**

> "I count subsequences by their last number. For x, there is x alone, plus every earlier subsequence that ends with something smaller. I keep the counts by value in a Fenwick tree, over compressed values. A prefix query up to the rank before x gives the sum, and then I add the new count at the rank of x. Going from left to right takes care of the positions, and the prefix takes care of the values. That's O(n log n)."

#### Dry run

Example 2. The last column shows the counters by rank, not the cells of the tree.

| x | Rank r | Cells read for 1 to r − 1 | `ways` | Cells changed | Counters of the ranks 1 to 5 | `total` |
|---|---|---|---|---|---|---|
| 3 | 4 | 3, 2 → 0 | 1 | 4 | `0 0 0 1 0` | 1 |
| 1 | 1 | none | 1 | 1, 2, 4 | `1 0 0 1 0` | 2 |
| 2 | 2 | 1 → 1 | 2 | 2, 4 | `1 2 0 1 0` | 4 |
| 2 | 2 | 1 → 1 | 2 | 2, 4 | `1 4 0 1 0` | 6 |
| 4 | 5 | 4 → 6 | 7 | 5 | `1 4 0 1 7` | 13 |

It prints `13`. In the last row, one single cell gives the sum 1 + 4 + 0 + 1 = 6, for which Approach 2 looks at four numbers.

At the end, the cells 1 to 5 of the tree are 1, 5, 0, 6, 7.

#### Java code

```java title="Approach 3: a Fenwick tree over the sorted values (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.Arrays;
import java.util.StringTokenizer;

public class Main {
    static BufferedReader in;
    static StringTokenizer st;    static final int MOD = 1_000_000_007;

    public static void main(String[] args) throws IOException {
        in = new BufferedReader(new InputStreamReader(System.in));
        st = new StringTokenizer("");
        int n = nextInt();
        int[] x = new int[n];
        for (int i = 0; i < n; i++) x[i] = nextInt();
        int[] sorted = x.clone();
        Arrays.sort(sorted);

        int[] tree = new int[n + 1];                     // Fenwick tree: number of ways for each rank
        int total = 0;
        for (int i = 0; i < n; i++) {
            int rank = firstNotSmaller(sorted, x[i]) + 1;     // equal numbers get the same rank
            int ways = (1 + sumUpTo(tree, rank - 1)) % MOD;   // alone, or after a smaller number
            add(tree, rank, ways);
            total = (total + ways) % MOD;
        }
        System.out.println(total);
    }

    /** The sum of the ways stored at the ranks 1..r. */
    static int sumUpTo(int[] tree, int r) {
        int sum = 0;
        for (; r > 0; r -= r & -r) sum = (sum + tree[r]) % MOD;
        return sum;
    }

    /** Adds ways at rank r. */
    static void add(int[] tree, int r, int ways) {
        for (; r < tree.length; r += r & -r) tree[r] = (tree[r] + ways) % MOD;
    }

    /** The first index in the sorted array with a value >= x. */
    static int firstNotSmaller(int[] sorted, int x) {
        int lo = 0, hi = sorted.length;
        while (lo < hi) {
            int mid = (lo + hi) >>> 1;
            if (sorted[mid] < x) lo = mid + 1;
            else hi = mid;
        }
        return lo;
    }

    static int nextInt() throws IOException {
        while (!st.hasMoreTokens()) st = new StringTokenizer(in.readLine());
        return Integer.parseInt(st.nextToken());
    }
}
```

#### Time complexity

**O(n log n).** Sorting takes O(n log n). For each number there is one binary search with at most 18 steps, and there are two walks through the tree with at most 18 cells each. I counted the visited cells for n = 200,000: 3,586,048 in total, about 18 per number for both walks together. By the rough guide of 10^8 simple steps per second, that is well within the limit.

#### Space complexity

**O(n)**: the numbers, the sorted copy and the tree, three `int` arrays with about 200,000 places. That is about 2.4 MB.

#### The bridge to the next approach

> "This is my answer. One thing can still be exchanged. I go through the positions in order and let the tree take care of the values. I could also go through the values in order and let the tree take care of the positions. Then I need no ranks at all, only a sort. But equal values need some care."

### Alternative: From the smallest value to the largest, with a tree over positions

#### What I say out loud

> "I sort the positions by their value. Then I handle the smallest number first. When it's the turn of x at position p, all smaller numbers are already in the tree. The ones that may stand before x are those at positions 1 to p − 1. So the query is over positions. For equal values, I take the later position first. Then the earlier one, which would be allowed to stand before it, isn't in the tree yet."

#### Intuition

Two conditions must hold for a number before x: an earlier position and a smaller value. One of them is handled by the order in which I work, the other one by the tree. In Approach 3, the order handles the position. Here the order handles the value.

The danger is in the equal values. If the first 2 were handled before the second one, the second one would find it at an earlier position and count it. In the other order this can't happen: when the second 2 asks, the first one is not there.

#### Algorithm

1. For each position p from 1 to n, make one `long` key: x · (n + 1) + (n − p). Larger keys mean larger values, and among equal values a smaller position.
2. Sort the keys.
3. For each key: get p back. `ways` = 1 + the sum over the positions 1 to p − 1. Add `ways` at position p and to `total`.
4. Print `total`.

#### Why it is correct

When position p with value x is handled, the tree contains all smaller values, and those equal values that stand further right. The query looks only at positions left of p. So it finds the smaller values on the left, and none of the equal ones. These are exactly the parts of the sum in Approach 2. Their `ways` are final, since each position is handled once.

The key fits in a `long`: it is at most about 10^9 · 200,001 + 200,000, which is about 2 · 10^14.

#### Dry run

Example 2, `3 1 2 2 4`, with the positions 1 to 5.

| Value | Position p | Sum over 1 to p − 1 | `ways` | Stored at the positions 1 to 5 | `total` |
|---|---|---|---|---|---|
| 1 | 2 | 0 | 1 | `. 1 . . .` | 1 |
| 2 | 4 | 1 | 2 | `. 1 . 2 .` | 3 |
| 2 | 3 | 1 | 2 | `. 1 2 2 .` | 5 |
| 3 | 1 | 0 | 1 | `1 1 2 2 .` | 6 |
| 4 | 5 | 1 + 1 + 2 + 2 = 6 | 7 | `1 1 2 2 7` | 13 |

It prints `13`. The numbers of ways are the same as before, in another order.

#### Java code

```java title="Alternative: from the smallest value to the largest, with a tree over positions"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.Arrays;
import java.util.StringTokenizer;

public class Main {
    static BufferedReader in;
    static StringTokenizer st;    static final int MOD = 1_000_000_007;

    public static void main(String[] args) throws IOException {
        in = new BufferedReader(new InputStreamReader(System.in));
        st = new StringTokenizer("");
        int n = nextInt();
        long[] order = new long[n];
        for (int p = 1; p <= n; p++) {
            // sorts by value; equal values with the larger position first
            order[p - 1] = nextInt() * (n + 1L) + (n - p);
        }
        Arrays.sort(order);

        int[] tree = new int[n + 1];                     // Fenwick tree: number of ways for each position
        int total = 0;
        for (long key : order) {
            int p = n - (int) (key % (n + 1));
            int ways = 1;                                // alone
            for (int c = p - 1; c > 0; c -= c & -c) ways = (ways + tree[c]) % MOD;
            for (int c = p; c <= n; c += c & -c) tree[c] = (tree[c] + ways) % MOD;
            total = (total + ways) % MOD;
        }
        System.out.println(total);
    }

    static int nextInt() throws IOException {
        while (!st.hasMoreTokens()) st = new StringTokenizer(in.readLine());
        return Integer.parseInt(st.nextToken());
    }
}
```

#### Time complexity

**O(n log n)**: one sort of n `long` keys, and two walks through the tree per number. There are no binary searches.

#### Space complexity

**O(n)**: the keys and the tree. The keys contain the values, so the input array is not needed.

## 5. Comparison table

n = how many numbers there are. No approach depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Build every subsequence | exponential for rising input | O(n · 2^n) | O(n) with the call stack |
| 2. Ways per position | O(n²) | O(n²) | O(n) |
| 3. Fenwick tree over values | O(n log n) | O(n log n) | O(n) |
| Alternative: tree over positions | O(n log n) | O(n log n) | O(n) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Build every subsequence | One call per subsequence, easy to trust | Hopeless from about 35 rising numbers | As a test reference |
| 2. Ways per position | Very short, no extra structure | 2 · 10^10 pairs here | Up to about 10,000 numbers |
| 3. Fenwick tree over values | Follows the table directly; the same idea solves many problems | Ranks and the tree must be right | The answer |
| Alternative: tree over positions | One sort, no ranks | Key packing; the order of equal values is a trap | If the data is already sorted by value |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. Write the rule of Approach 2 on the board first, because the tree only makes its inner loop faster.

**Is it optimal?** It is the standard solution, and a few million steps are enough for this limit. I don't need to know whether something faster than O(n log n) exists.

**When another one is better in practice:** Approach 2 for a few thousand numbers. If you don't remember the Fenwick tree, a [[a12-segment-trees|segment tree]] with sums does the same with more code. Say so, and write the one you know.

**Where to stop:** after Approach 3. The alternative is worth one sentence.

## 7. Interview script: code it and test it

### What I say while coding

> "I read all numbers and sort a copy. The binary search returns the **first** index, so equal numbers get the same rank. The plus 1 is there because a Fenwick tree starts at 1."

> "The query goes to `rank - 1`. This one character is the word 'strictly' in the problem."

> "1 plus the sum: x alone, and x behind every earlier subsequence with a smaller end."

> "I add to the counter, and never overwrite it. Equal numbers at different positions are different subsequences."

> "I reduce in three places: in the query, in the update, and in the total. Each time I add two numbers below 10^9 + 7, and that fits in an `int`."

### Testing out loud

**A normal case, `2 1 3`:** the ranks are 2, 1, 3. The 2 has 1 way. The 1 has 1 way. The 3 has 1 + 1 + 1 = 3 ways. It prints `5`. Correct.

**One number, `5`:** rank 1, the query up to 0 is 0, so 1 way. It prints `1`. Correct.

**All equal, `4 4 4`:** all have rank 1, and every query goes up to 0. Three times 1 way. It prints `3`. Correct.

**Falling, `3 2 1`:** the ranks are 3, 2, 1. When a number comes, only larger ones are in the tree. It prints `3`. Correct.

**Rising, `1 2 3`:** 1, 2 and 4 ways. It prints `7`, which is 2^3 − 1. Correct.

**The largest values, `1000000000 1 1000000000`:** the ranks are 2, 1, 2. The ways are 1, 1 and 2: the last number alone, and behind the 1. The first one is equal, so it doesn't count. It prints `4`. Correct.

**Thirty rising numbers:** 2^30 − 1 is 1,073,741,823. Minus 1,000,000,007 that is 73,741,816. It prints `73741816`. Correct.

**The largest input:** for 200,000 rising numbers it prints `175895281`. In my tests, this agrees with 2^200000 − 1, computed by repeated doubling modulo 10^9 + 7.

**Official tests:** all approaches pass the 6 CSES tests that are stored with this site. They are small, with n ≤ 10.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | All lengths, positions count, strict, no empty one |
| By hand | 5 min | Group by the last number |
| Table | 6 min | The rule, the sum as the answer, n² pairs |
| Sum by value | 7 min | Prefix sum with changes, ranks |
| Code | 9 min | Fenwick tree, binary search |
| Test | 5 min | Equal numbers, rising numbers |
| Challenges and follow-ups | 8 min | Different value lists, fixed length |
| Reserve | 2 min | |

**Where the time should go:** into seeing that the inner loop is a prefix sum over values. After that, the rest is a known tool.

**If you get stuck:**

1. If the counts are wrong, list the subsequences of `3 1 2 2 4` by their last number and compare them with your table.
2. If you can't find the fast version, write down in words what the inner loop adds: "the ways of all earlier numbers that are smaller". Each part of this sentence must be handled by something: the order of the loop, or a data structure.
3. If you forgot how the tree moves, write the bits: reading removes the lowest 1-bit, adding goes up by the lowest 1-bit.

## 9. Interviewer challenges

### About the counting

#### Can you reuse the binary search solution for the longest increasing subsequence?

**What they are testing:** whether you understand what that solution throws away.

**How to reason:** which information does it keep? Is that enough to count?

**What I say:** "No. It keeps one number per length, the smallest end, and forgets every other subsequence of this length. For the maximum that's fine, because the forgotten ones are never better. For counting, each one adds 1 to the result. So I need a structure that keeps all of them as sums."

**Nuance:** the change from maximum to sum is small in the quadratic table, but large in the fast solution. A tree over the values can do both: maxima for the length, sums for the count.

#### Where exactly do you prevent 2, 2 from being counted?

**What they are testing:** whether the treatment of equal values is planned or lucky.

**How to reason:** follow the second 2 through the query. Which ranks does it read?

**What I say:** "In two places that belong together. Equal numbers get the same rank, because the binary search returns the first index. And the query stops at `rank - 1`, so it never reads the own rank. If I ask up to `rank`, `3 1 2 2 4` gives 17 instead of 13."

**Nuance:** the CSES example has three different numbers and gives 5 with both versions. With different ranks for equal numbers, the query up to `rank - 1` would be wrong too: the second 2 would find the first one.

### About the numbers

#### What if you forget the modulus inside the query?

**What they are testing:** whether you can estimate the size of intermediate results.

**How to reason:** how many cells does a query add, and how large is each one?

**What I say:** "Up to 17 cells, each below 10^9 + 7. In an `int` that overflows as soon as the sum passes about 2.1 · 10^9. With rising numbers, the result is right for n up to 47. For 48 numbers my test printed −320226938 instead of 974740337. A `long` for the sum, reduced at the end, is also fine."

**Nuance:** such an error doesn't show up in small tests, because the overflow needs large counters in several cells of the same query.

#### Why a Fenwick tree, and not a TreeMap from value to number of ways?

**What they are testing:** whether you know which operations a structure supports in what time.

**How to reason:** adding to one entry is easy in both. What about the sum of all smaller entries?

**What I say:** "A `TreeMap` finds the smaller keys with `headMap`, but to add up their values it must visit each one. That's O(n) per query. The Fenwick tree stores sums of blocks, so a prefix needs only log n additions."

**Nuance:** a balanced tree that keeps the sum of each subtree would work too, and it wouldn't need the ranks in advance. Java's library doesn't offer one.

## 10. Follow-up questions the interviewer might ask

**"Count each list of values only once, even if it occurs at different positions."**
For `3 1 2 2 4` there are 9 different lists. For each value, keep the number of different lists that end with it. When x comes, the new number is 1 + the sum over the smaller ranks, as before. But it **replaces** the old number for x, because every old list appears again in the new set. So add the difference, new − old, to the tree and to the total, and make it non-negative before taking the remainder. O(n log n) time, O(n) space.

**"Count only the increasing subsequences with exactly k numbers."**
The length becomes part of the state: `ways[len][i]` is the sum of `ways[len − 1][j]` over the smaller earlier numbers. Use one Fenwick tree per length, or go through the lengths one after another. O(k · n log n) time, O(k · n) space, or O(n) if only the previous length is kept.

**"Count the longest ones only."**
Store a pair for each rank: the best length and how many subsequences reach it. When two pairs are combined, the larger length wins, and equal lengths add their counts. The Fenwick tree works with this rule too. O(n log n) time, O(n) space. The lesson [[a11-lis|Longest Increasing Subsequence]] shows the quadratic version.

**"Equal numbers may follow each other."**
Ask up to `rank` instead of `rank - 1`. `4 4 4` then gives 7, all non-empty choices. Same time and space.

**"The numbers arrive one by one, and I want the count after each of them."**
The total after each step is already the answer for the part so far. Only the ranks are a problem, because they need all numbers. If all numbers are known to be at most 10^9, use a segment tree that creates its nodes when they are first needed. O(log V) time per number for the value range V, and O(n log V) space.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Printing only the last entry of the table.** `2 1 3` gives `3` instead of `5` (verified). Every position can be the end, so all entries are added.
- **Letting equal numbers chain.** With `x[j] <= x[i]` in Approach 2, `3 1 2 2 4` gives `17` instead of `13` (verified). The CSES example still gives 5.
- **Forgetting the number alone.** Without the 1, every entry is a sum of zeros, and the program prints `0` (verified).
- **Trying to keep only the best.** Ideas from the longest subsequence don't carry over to counting.

### Implementation mistakes

> [!MISTAKE] Overwriting a cell instead of adding
> `tree[r] = ways` looks harmless. But the cells hold sums of blocks, and equal values share a rank. `2 1 3` then prints `4` instead of `5`, and `3 1 2 2 4` prints `9` instead of `13` (verified).

- **The wrong order of equal values in the alternative.** If equal values are sorted by rising position, the second 2 finds the first one, and Example 2 gives `17` (verified).
- **Starting the ranks at 0.** For index 0, `c & -c` is 0, and the update loop never moves on. The program hangs.
- **An array over the values themselves.** 10^9 + 1 `int` places need about 4 GB. The limit is 512 MB.
- **No modulus in the query.** For 48 rising numbers the program prints `-320226938` instead of `974740337`, because an `int` overflows (verified).

## 12. Pattern recognition

**The pattern:** a table whose rule is a sum over "earlier and smaller", made fast by a structure for prefix sums over values. The order of the loop handles one condition, the tree handles the other.

**Signals in the problem statement:**

- "Count the number of", with a modulus.
- Pairs (j, i) with j < i and x[j] < x[i], or a sum over them.
- n is around 10^5, values up to 10^9, and only the order of the values matters.
- A quadratic table is easy to find, and its inner loop has one condition on the value.

**Related problems in this list:**

- [[cses-increasing-subsequence|Increasing Subsequence]]: the longest one instead of the number of all.
- [[nc-longest-increasing-subsequence|Longest Increasing Subsequence]]: the quadratic table with maxima, step by step.
- [[cses-nested-ranges-count|Nested Ranges Count]]: sort by one end, count with a Fenwick tree over the other.
- [[cses-distinct-subsequences|Distinct Subsequences]]: counts value lists only once, without the condition "increasing".
- [[cses-dice-combinations|Dice Combinations]]: the basic form of counting with a table.

**Takeaway:** when the inner loop adds up entries under a condition on their value, store the entries by value. Then the loop is a prefix sum.

## 13. 60-second revision card

**Key insight:** the number of increasing subsequences that end with x is 1 plus the sum over all earlier, smaller numbers. By value, this is a prefix sum.

**Invariant:** the counter of a rank is the sum of the ways of all earlier positions with this value.

**Complexity:** O(n log n) time, O(n) space.

**Code skeleton:**

```java title="Increasing Subsequence II with a Fenwick tree"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.Arrays;
import java.util.StringTokenizer;

public class Main {
    static BufferedReader in;
    static StringTokenizer st;
    public static void main(String[] args) throws IOException {
        in = new BufferedReader(new InputStreamReader(System.in));
        st = new StringTokenizer("");
        int n = nextInt(), mod = 1_000_000_007, total = 0;
        int[] x = new int[n], tree = new int[n + 1];
        for (int i = 0; i < n; i++) x[i] = nextInt();
        int[] sorted = Arrays.stream(x).sorted().distinct().toArray();
        for (int v : x) {
            int rank = Arrays.binarySearch(sorted, v) + 1, ways = 1;
            for (int c = rank - 1; c > 0; c -= c & -c) ways = (ways + tree[c]) % mod;
            for (int c = rank; c <= n; c += c & -c) tree[c] = (tree[c] + ways) % mod;
            total = (total + ways) % mod;
        }
        System.out.println(total);
    }

    static int nextInt() throws IOException {
        while (!st.hasMoreTokens()) st = new StringTokenizer(in.readLine());
        return Integer.parseInt(st.nextToken());
    }
}
```

Here the ranks come from the sorted **different** values. Each value occurs once in this list, so `Arrays.binarySearch` finds the right place.

**Main traps:**

- Query up to `rank - 1`: equal numbers must not chain.
- Add to the counter, don't overwrite it.
- The answer is the total over all positions.
- Modulo after every addition, ranks from 1.

**What to say in one breath:** "I group by the last number. x alone is one way, and x can follow every earlier subsequence that ends with a smaller number. So I need the sum of the counts over smaller values. I compress the values, keep the counts in a Fenwick tree, ask up to the rank before x, and add the result at the rank of x. All modulo 10^9 + 7, in O(n log n)."
