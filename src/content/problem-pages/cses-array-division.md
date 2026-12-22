---
problemId: cses-array-division
title: Array Division
source: cses
sourceUrl: https://cses.fi/problemset/task/1085
difficulty: medium
patterns: [sorting-searching, binary-search, greedy, dynamic-programming]
relatedLessons: [a3-binary-search-on-answer, a3-binary-search, a11-partition-dp, a2-prefix-suffix, a10-local-vs-global, a1-recursion, a1-java-syntax-competitive, a14-deriving-optimization]
companies: []
timeToSolve: 25
---

## 1. Problem restatement

You get n positive integers in a row and a number k. Cut the row into exactly k pieces, each a non-empty run of neighbouring elements. Each piece has a sum. Choose the cuts so that the largest of the k sums is as small as possible, and print that sum. This is a whole program: it reads standard input and writes standard output.

**Example 1** (the CSES example)

- Input: `5 3` on the first line, `2 4 7 3 5` on the second
- Output: `8`
- Why: `[2, 4] [7] [3, 5]` has the sums 6, 7 and 8. No division into three pieces stays at 7 or below.

**Example 2** (an extra example: the CSES statement has only one)

- Input: `4 2` / `1 1 1 9`
- Output: `9`
- Why: some piece contains the 9, so the largest sum is at least 9, and `[1, 1, 1] [9]` reaches it. The average per piece, 12 / 2 = 6, is out of reach.

**What the problem statement guarantees**

- 1 ≤ n ≤ 2 · 10^5.
- 1 ≤ k ≤ n, so a division into k non-empty pieces always exists.
- 1 ≤ x_i ≤ 10^9: every element is positive.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yourself yet, stop here. Everything below this section stays hidden until you ask for it.

**How to practise**

1. Set a timer for 25 minutes and talk out loud.
2. Solve Example 1 by hand, and write down every division you looked at.
3. Find the largest possible sum under the limits, and choose your types.
4. Estimate the cost of your first correct idea for n = 2 · 10^5 and k = 10^5.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Suppose a colleague claims: "I can do it with every piece at 8 or below." How would you check the claim for Example 1, without trying all divisions?

> [!HINT] Hint 2: the kind of tool you need
> If a limit of 8 can be kept, a limit of 9 can be kept too. Over all limits the answers read no, …, no, yes, …, yes. You need the first yes, and testing one limit costs one pass.

> [!HINT] Hint 3: almost the whole plan
> Search the limit between the largest element and the total. To test a limit, walk along the row and start a new piece only when the next element would not fit. That uses as few pieces as possible. The limit works if you needed at most k. Then explain why "at most k" is good enough when the task says exactly k.

**Check yourself before revealing the walkthrough**

- [ ] My program prints 8 for Example 1 and 9 for Example 2
- [ ] I can argue that no division into exactly k pieces beats my answer
- [ ] My method is fast enough for k = 1, for k = n and for k in between
- [ ] My sums are `long`, and I know the largest value they can take

## 3. Interview script: understand the problem (≈2 min)

**Me:** I cut the array into k runs of neighbours. Each run has a sum, and I want the biggest of these sums to be as small as possible. I print that number, not the cuts?

**Interviewer:** Only the number.

**Me:** Exactly k pieces, or up to k? And may a piece be empty?

**Interviewer:** Exactly k, and none may be empty.

**Me:** The order stays fixed? I can't rearrange elements to balance the pieces?

**Interviewer:** Right, the order is fixed.

**Me:** That matters, because with rearranging it would be a much harder balancing problem. The elements are positive, so making a piece longer always makes its sum larger. I expect to use that. Let me do the example by hand: `2 4 7 3 5`, k = 3. The 7 sits in some piece, so the answer is at least 7. With a limit of 7: `2 4`, then `7`, then `3`, then `5`. That's four pieces, one too many. With 8, the 3 and the 5 fit together: three pieces. So 8.

**Interviewer:** Good. Sizes?

**Me:** n up to 2 · 10^5 and values up to 10^9, so the total can be 2 · 10^14. That needs `long`. And k can be as large as n, so anything that costs k times n can reach 4 · 10^10 steps, too slow for a second.

### Given constraints

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ n ≤ 2 · 10^5 | Around 50 passes over the array are fine; n² is not. |
| 1 ≤ k ≤ n | A division always exists. k can be large, so k · n is too slow as well. |
| 1 ≤ x_i ≤ 10^9 | Sums reach 2 · 10^14: `long`. Positive values mean a longer piece has a larger sum, which the fast check relies on. |
| Subarrays (runs of neighbours) | A division is a choice of k − 1 cuts among n − 1 gaps. |
| Time limit 1 s | Roughly 10^8 simple operations, as a rough guide. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Exactly k pieces, none empty | A check that finds *at most* k pieces needs one more argument. |
| Only the largest sum is printed | No need to store the cuts. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| Tokens may be split over lines differently from the statement | My reader takes tokens wherever they are. |

### Edge cases I will keep in mind

- n = 1: the answer is the element.
- k = 1: one piece, the answer is the total. `3 1` / `3 1 4` gives 8.
- k = n: every element alone, the answer is the largest element. `4 4` / `2 4 2 4` gives 4.
- One element larger than everything else together: `2 2` / `1 10` gives 10.
- The largest total: 2 · 10^5 values of 10^9 with k = 1 gives 2 · 10^14.

## 4. Think out loud: from first idea to best solution

The first three rungs decide where the pieces go: all cuts, then a table, then a faster table. The last three ask the opposite question, "does this limit work?": first for every limit in turn, then by binary search, then with a faster check.

### Approach 1: Try every set of cuts (too slow)

The number of divisions grows exponentially, so this rung only works for tiny inputs.

#### What I say out loud

> "The first piece ends somewhere. For each possible end, I solve the rest with one piece fewer, by recursion, and take the larger of the two values. Then I keep the best end. That tries every division, so it's right, but the number of divisions explodes."

#### Intuition

A division is decided by its first piece plus a division of what is left. "What is left" is the same problem on a shorter array with k − 1 pieces, so a [[a1-recursion|recursive]] method fits.

#### Algorithm

`best(start, pieces)` returns the smallest possible largest sum for the elements from `start` on:

1. If `pieces == 1`, return the sum of everything from `start` on.
2. For each end of the first piece that leaves at least one element for every other piece: compute max(sum of the first piece, `best(end, pieces − 1)`).
3. Return the smallest of these values.

The answer is `best(0, k)`.

#### Why it is correct

- **Only real divisions count:** each value belongs to a first piece plus a division of the rest into `pieces − 1` non-empty pieces.
- **None is missed:** every division has a first piece, and the loop tries all possible ends for it. The bound on `end` only skips ends that leave too few elements.

#### Dry run

Example 1, `2 4 7 3 5` with k = 3. For each end of the first piece, the recursion finds the best division of the rest into 2 pieces.

| First piece | Its sum | Ways to divide the rest (largest sum) | Best rest | max |
|---|---|---|---|---|
| `[2]` | 2 | `[4] [7, 3, 5]` 15, `[4, 7] [3, 5]` 11, `[4, 7, 3] [5]` 14 | 11 | 11 |
| `[2, 4]` | 6 | `[7] [3, 5]` 8, `[7, 3] [5]` 10 | 8 | 8 |
| `[2, 4, 7]` | 13 | `[3] [5]` 5 | 5 | 13 |

The smallest value in the last column is 8.

#### Java code

```java title="Approach 1: try every set of cuts (exponential)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    static BufferedReader in;
    static StringTokenizer st;

    public static void main(String[] args) throws IOException {
        in = new BufferedReader(new InputStreamReader(System.in));
        st = new StringTokenizer("");
        int n = (int) nextLong();
        int k = (int) nextLong();
        long[] x = new long[n];
        for (int i = 0; i < n; i++) x[i] = nextLong();
        System.out.println(tryAllCuts(x, k));
    }

    static long tryAllCuts(long[] x, int k) {
        return best(x, 0, k);
    }

    /** The smallest possible largest sum when x[start..] is cut into exactly `pieces` pieces. */
    static long best(long[] x, int start, int pieces) {
        long sum = 0;
        if (pieces == 1) {                                       // no cut left: one piece takes the rest
            for (int i = start; i < x.length; i++) sum += x[i];
            return sum;
        }
        long smallest = Long.MAX_VALUE;
        for (int end = start + 1; end <= x.length - (pieces - 1); end++) {
            sum += x[end - 1];                                   // the first piece is x[start..end-1]
            smallest = Math.min(smallest, Math.max(sum, best(x, end, pieces - 1)));
        }
        return smallest;
    }

    static long nextLong() throws IOException {
        while (!st.hasMoreTokens()) {
            st = new StringTokenizer(in.readLine());
        }
        return Long.parseLong(st.nextToken());
    }
}
```

#### Time complexity

**Exponential.** There are C(n − 1, k − 1) ways to choose k − 1 cuts among n − 1 gaps. Every division is reached by its own path through the recursion, and every path ends with a loop that adds up the last piece, so the time is at least C(n − 1, k − 1) and at most O(n · C(n − 1, k − 1)). For n = 2000 and k = 1000 the number of divisions already has 601 digits.

#### Space complexity

**O(k) auxiliary space**: the recursion is k calls deep, and each call keeps a few variables.

#### The bridge to the next approach

> "Where is the repeated work? `best(3, 1)` is computed once for `[2] [4, 7]` and again for `[2, 4] [7]`. The value doesn't depend on how the elements before position 3 were cut. There are only n · k different questions (position, pieces), and I ask them exponentially often. So I store each answer once, in a table."

### Approach 2: A table over pieces and prefixes (too slow)

This is dynamic programming in O(k · n²), too slow beyond a few thousand elements.

#### What I say out loud

> "Let dp of j and i be the best largest sum for the first i elements cut into j pieces. The last piece starts at some p. Its sum comes from prefix sums in one subtraction, and the first p elements in j − 1 pieces are already in the table. I try all p."

#### Intuition

**Dynamic programming** means: solve each smaller problem once, store the result, and build larger results from the stored ones. Here a smaller problem is a **prefix**, the first i elements, cut into j pieces. For the piece sums we use **prefix sums**: `prefix[i]` is the sum of the first i elements, so the piece from p to i − 1 has the sum `prefix[i] − prefix[p]` (see [[a2-prefix-suffix|Prefix and Suffix]]). The shape "choose where the last piece starts" is taught in [[a11-partition-dp|Partition DP]].

#### Algorithm

1. Build `prefix`.
2. For one piece, `dp[1][i] = prefix[i]`.
3. For j = 2 … k and i = j … n: `dp[j][i]` is the smallest value of max(`dp[j − 1][p]`, `prefix[i] − prefix[p]`) over p = j − 1 … i − 1.
4. The answer is `dp[k][n]`. Only the previous row is needed, so two arrays are enough.

#### Why it is correct

- **Every value belongs to a real division:** a stored division of the first p elements plus the non-empty piece from p to i − 1.
- **No better one exists:** take the best division of the first i elements into j pieces, and let its last piece start at p. Its first j − 1 pieces have a largest sum of at least `dp[j − 1][p]`. So the value computed for this p is not worse.
- **The range of p** leaves at least one element for each piece.

#### Dry run

Example 1: `prefix = 0, 2, 6, 13, 16, 21`. A dash means "fewer elements than pieces".

| i | 1 | 2 | 3 | 4 | 5 |
|---|---|---|---|---|---|
| 1 piece | 2 | 6 | 13 | 16 | 21 |
| 2 pieces | – | 4 | 7 | 10 | 13 |
| 3 pieces | – | – | 7 | 7 | 8 |

The last cell (3 pieces, 5 elements) comes from these three candidates:

| p | First p elements in 2 pieces | Last piece | max |
|---|---|---|---|
| 2 | 4 | 21 − 6 = 15 | 15 |
| 3 | 7 | 21 − 13 = 8 | **8** |
| 4 | 10 | 21 − 16 = 5 | 10 |

#### Java code

```java title="Approach 2: DP, all starts of the last piece (O(k · n²))"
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
        int n = (int) nextLong();
        int k = (int) nextLong();
        long[] x = new long[n];
        for (int i = 0; i < n; i++) x[i] = nextLong();
        System.out.println(dpAllStarts(x, k));
    }

    static long dpAllStarts(long[] x, int k) {
        int n = x.length;
        long[] prefix = new long[n + 1];                         // prefix[i] = x[0] + ... + x[i-1]
        for (int i = 0; i < n; i++) prefix[i + 1] = prefix[i] + x[i];

        long[] prev = prefix.clone();                            // one piece: the whole prefix
        for (int j = 2; j <= k; j++) {
            long[] cur = new long[n + 1];
            Arrays.fill(cur, Long.MAX_VALUE);                    // fewer elements than pieces: impossible
            for (int i = j; i <= n; i++) {
                for (int p = j - 1; p < i; p++) {                // the last piece is x[p..i-1]
                    cur[i] = Math.min(cur[i], Math.max(prev[p], prefix[i] - prefix[p]));
                }
            }
            prev = cur;
        }
        return prev[n];
    }

    static long nextLong() throws IOException {
        while (!st.hasMoreTokens()) {
            st = new StringTokenizer(in.readLine());
        }
        return Long.parseLong(st.nextToken());
    }
}
```

#### Time complexity

**O(k · n²) in the worst case**: k rows, up to n cells per row, up to n starts per cell. For n = 2000 and k = 1000 this took about 1 s (whole program, JDK 26, one Apple M2 Pro laptop). At n = 2 · 10^5 a single row already costs n² / 2 = 2 · 10^10 steps.

#### Space complexity

**O(n) auxiliary space**: the prefix sums and two rows.

#### The bridge to the next approach

> "For each cell I scan all starts p. Look at the two columns in the last table: as p moves right, the first part grows, 4, 7, 10, and the last piece shrinks, 15, 8, 5. The larger of the two is smallest where they cross. So I don't need to scan; I need the crossing. And when i grows by one, the last piece gets heavier, so the crossing can only move right."

### Approach 3: The same table with a moving start (too slow)

This brings the table down to O(k · n). That is a big gain when k is small, and still too slow when k is around n / 2.

#### What I say out loud

> "Within one row I keep one pointer p at the crossing point. For the next i, I continue from where p was. It never goes back, so a whole row costs O(n)."

#### Intuition

For a fixed cell, call the best value for the first p elements L(p) and the last piece's sum R(p). L never goes down as p grows, and R always goes down. The larger of the two is smallest at the first p with L(p) ≥ R(p), or one step before it:

```text
p            2    3    4
L(p)         4    7   10     never goes down
R(p)        15    8    5     always goes down
max         15    8   10
                       ^ first p with L ≥ R; the best is here or one step before
```

#### Algorithm

For each row j ≥ 2:

1. Set `p = j − 1`.
2. For i = j … n: while `p < i − 1` and L(p) < R(p), add 1 to p.
3. The cell is the smaller of max(L, R) at p and at p − 1 (if p − 1 is still allowed).

#### Why it is correct

- **L never goes down.** Take the best division of p + 1 elements into j − 1 pieces and remove the last element. If its piece becomes empty, cut another piece that has at least two elements. One exists, because p ≥ j − 1. No sum has grown, since all elements are positive. So L(p) ≤ L(p + 1).
- **The minimum is at the crossing.** Before the crossing the maximum is R, which falls, so the last such p is the best of them. From the crossing on the maximum is L, which does not fall, so the first such p is the best of them.
- **p never has to move back.** If L(p) < R(p) for some i, then for i + 1 the last piece is even heavier and the same p is still before the crossing.

#### Dry run

Example 1, rows 2 and 3. A dash means p − 1 is not allowed.

| Pieces | i | p after moving | L(p), R(p) | At p − 1: L, R | Cell |
|---|---|---|---|---|---|
| 2 | 2 | 1 | 2, 4 | – | 4 |
| 2 | 3 | 2 | 6, 7 | 2, 11 | 7 |
| 2 | 4 | 3 | 13, 3 | 6, 10 | 10 |
| 2 | 5 | 3 | 13, 8 | 6, 15 | 13 |
| 3 | 3 | 2 | 4, 7 | – | 7 |
| 3 | 4 | 3 | 7, 3 | 4, 10 | 7 |
| 3 | 5 | 4 | 10, 5 | 7, 8 | 8 |

The cells equal the table of the previous rung, and the last one is the answer, 8.

#### Java code

```java title="Approach 3: DP with a moving start (O(k · n))"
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
        int n = (int) nextLong();
        int k = (int) nextLong();
        long[] x = new long[n];
        for (int i = 0; i < n; i++) x[i] = nextLong();
        System.out.println(dpMovingStart(x, k));
    }

    static long dpMovingStart(long[] x, int k) {
        int n = x.length;
        long[] prefix = new long[n + 1];                         // prefix[i] = x[0] + ... + x[i-1]
        for (int i = 0; i < n; i++) prefix[i + 1] = prefix[i] + x[i];

        long[] prev = prefix.clone();                            // one piece: the whole prefix
        for (int j = 2; j <= k; j++) {
            long[] cur = new long[n + 1];
            Arrays.fill(cur, Long.MAX_VALUE);
            int p = j - 1;                                       // never moves left within a row
            for (int i = j; i <= n; i++) {
                while (p < i - 1 && prev[p] < prefix[i] - prefix[p]) {
                    p++;                                         // the last piece is still the larger side
                }
                cur[i] = Math.max(prev[p], prefix[i] - prefix[p]);
                if (p > j - 1) {                                 // the start just before the crossing
                    cur[i] = Math.min(cur[i], Math.max(prev[p - 1], prefix[i] - prefix[p - 1]));
                }
            }
            prev = cur;
        }
        return prev[n];
    }

    static long nextLong() throws IOException {
        while (!st.hasMoreTokens()) {
            st = new StringTokenizer(in.readLine());
        }
        return Long.parseLong(st.nextToken());
    }
}
```

#### Time complexity

**O(k · n) in the worst case**: in each row, i takes at most n values and p moves right at most n times in total. For n = 2 · 10^5 and k = 100 the program took about 0.25 s on the same laptop. For k = n / 2 = 10^5 it needs on the order of 10^10 steps, far beyond the limit.

#### Space complexity

**O(n) auxiliary space**: the prefix sums and two rows.

#### The bridge to the next approach

> "The factor k comes from solving the problem for 1 piece, 2 pieces, 3 pieces, … on the way to k. Nobody asked for those. What do I want? The smallest limit that k pieces can keep. So let me fix the limit instead of the pieces. Given a limit, how many pieces do I need? That's easy: fill each piece as far as it goes. One pass, and k plays no role in the cost."

### Approach 4: Try the limits one after another (too slow)

This rung introduces the check that the rest of the page uses. Trying every limit is too slow, because there can be about 2 · 10^14 of them.

#### What I say out loud

> "The answer is at least the largest element, since that element is in some piece. So I start with this limit and ask: how many pieces do I need if no piece may exceed it? If it's at most k, done. Otherwise I raise the limit by one."

#### Intuition

For a fixed limit, walk from left to right and put elements into the current piece as long as they fit. Start a new piece only when the next element would break the limit. Going as far as possible each time leaves the least for later. This is a **greedy** method: it takes the best-looking step now and never revises it. It needs a proof, which follows.

#### Algorithm

1. `limit = max(x)`.
2. Count the pieces for `limit` with the greedy walk.
3. If the count is at most k, print `limit`. Otherwise add 1 to `limit` and repeat.

#### Why it is correct

**Fact 1: the walk uses the fewest pieces possible.** Compare it with any other division that keeps the limit. After the first piece, the walk has covered at least as many elements, because it only stopped when the next one did not fit. Suppose that is true after some number of pieces. The other division's next piece ends at some position e and keeps the limit. The walk's next piece starts at the same place or later, so the elements from there to e are part of the other piece. Their sum is not larger, since all elements are positive, and they fit. So the walk again gets at least as far as e. It is never behind, so it never needs more pieces.

**Fact 2: at most k pieces means exactly k is possible.** Suppose the walk needs m < k pieces. Since k ≤ n, not every piece can be a single element, so some piece has at least two. Cut it in two. Both parts have a smaller sum, so the limit still holds, and there are m + 1 pieces. Repeat until there are k.

**Together:** a limit works for exactly k pieces if and only if the walk needs at most k. Limits below max(x) can never work, and the first one that works is the answer.

#### Dry run

Example 1, k = 3, starting at the largest element 7.

| Limit | Pieces found by the walk | Count | At most 3? |
|---|---|---|---|
| 7 | `[2, 4] [7] [3] [5]` | 4 | no |
| 8 | `[2, 4] [7] [3, 5]` | 3 | yes, print 8 |

#### Java code

```java title="Approach 4: raise the limit one by one (too slow for large sums)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    static BufferedReader in;
    static StringTokenizer st;

    public static void main(String[] args) throws IOException {
        in = new BufferedReader(new InputStreamReader(System.in));
        st = new StringTokenizer("");
        int n = (int) nextLong();
        int k = (int) nextLong();
        long[] x = new long[n];
        for (int i = 0; i < n; i++) x[i] = nextLong();
        System.out.println(scanLimits(x, k));
    }

    /** Tries the limits max(x), max(x) + 1, ... until k pieces are enough. */
    static long scanLimits(long[] x, int k) {
        long limit = 0;
        for (long value : x) limit = Math.max(limit, value);
        while (piecesNeeded(x, limit) > k) {
            limit++;
        }
        return limit;
    }

    /** The fewest consecutive pieces with every sum at most limit (needs limit >= max(x)). */
    static int piecesNeeded(long[] x, long limit) {
        int pieces = 1;
        long sum = 0;
        for (long value : x) {
            if (sum + value > limit) {                           // does not fit: it opens a new piece
                pieces++;
                sum = 0;
            }
            sum += value;
        }
        return pieces;
    }

    static long nextLong() throws IOException {
        while (!st.hasMoreTokens()) {
            st = new StringTokenizer(in.readLine());
        }
        return Long.parseLong(st.nextToken());
    }
}
```

#### Time complexity

**O(n · (A − M + 1)) in the worst case**, where A is the answer and M the largest element: one O(n) walk per limit tried. With k = 1 and 2 · 10^5 values of 10^9, that is about 2 · 10^14 walks.

#### Space complexity

**O(1) auxiliary space.**

#### The bridge to the next approach

> "One check is cheap. Trying the limits one by one is the waste. But the checks are related: a division that keeps the limit 8 also keeps 9. So once a limit works, every larger one works. The answers read no, …, no, yes, …, yes, and I want the first yes. I test the middle of the range and throw away half."

### Approach 5: Binary search on the limit (recommended)

#### What I say out loud

> "I binary search the largest allowed sum. The low end is the largest element, the high end is the total. For each middle value the greedy walk counts pieces. At most k: the limit works, try smaller. More than k: it doesn't, go larger. The range has at most 2 · 10^14 values, so that's at most 48 walks, about 10^7 steps, whatever k is."

#### Intuition

The check turns "divide the array well" into a yes/no question per limit, and the answers change once:

```text
limit         7    8    9   10  ...  13   14  ...  21
pieces        4    3    3    3  ...   2    2  ...   1
at most 3?   no   yes  yes  yes ...  yes  yes ...  yes
                   ^
                   the answer: the first yes
```

A sequence that changes at most once is called **monotonic**. That is all [[a3-binary-search-on-answer|binary search on the answer]] needs.

#### Algorithm

1. `lo = max(x)`, `hi = sum(x)`.
2. While `lo < hi`:
   1. `mid = lo + (hi − lo) / 2`.
   2. If `piecesNeeded(mid) ≤ k`, set `hi = mid`. Otherwise set `lo = mid + 1`.
3. Print `lo`.

#### Why it is correct

- **The check is exact.** By Facts 1 and 2 of the previous rung, a limit of at least max(x) works for exactly k pieces if and only if the walk needs at most k.
- **It is monotonic.** A division that keeps a limit also keeps every larger limit.
- **The range contains the answer.** Below max(x) nothing works, and the total works with one piece, which is at most k.
- **Invariant:** `hi` works, and everything below `lo` does not. Both updates keep this true. Both also shrink the range, because `mid < hi` while `lo < hi`.
- **The result is a real piece sum.** The search ends at the smallest limit L that works. The best division has some largest sum S. S works as a limit, so L ≤ S. And L can be kept by some division, whose largest sum is at least S, so S ≤ L. Hence L = S.

**The 30-second version to say to the interviewer:**

> "For a limit, I fill each piece as far as it goes. This walk is never behind any other valid division, so it uses the fewest pieces. If it needs fewer than k, I can cut pieces further, and since the values are positive the sums only shrink. So a limit works exactly when the walk needs at most k pieces. Larger limits stay valid, so I binary search the first valid one between the largest element and the total."

#### Dry run

Example 1: k = 3, `lo = 7`, `hi = 21`.

| lo | hi | mid | Pieces at mid | Count | Action |
|---|---|---|---|---|---|
| 7 | 21 | 14 | `[2, 4, 7] [3, 5]` | 2 | ≤ 3: works, `hi = 14` |
| 7 | 14 | 10 | `[2, 4] [7, 3] [5]` | 3 | works, `hi = 10` |
| 7 | 10 | 8 | `[2, 4] [7] [3, 5]` | 3 | works, `hi = 8` |
| 7 | 8 | 7 | `[2, 4] [7] [3] [5]` | 4 | > 3: fails, `lo = 8` |
| 8 | 8 | | | | one value left: print 8 |

#### Java code

```java title="Approach 5: binary search on the limit (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    static BufferedReader in;
    static StringTokenizer st;

    public static void main(String[] args) throws IOException {
        in = new BufferedReader(new InputStreamReader(System.in));
        st = new StringTokenizer("");
        int n = (int) nextLong();
        int k = (int) nextLong();
        long[] x = new long[n];
        for (int i = 0; i < n; i++) x[i] = nextLong();
        System.out.println(smallestLimit(x, k));
    }

    static long smallestLimit(long[] x, int k) {
        long lo = 0;                                             // the largest element
        long hi = 0;                                             // the total, at most 2 * 10^14
        for (long value : x) {
            lo = Math.max(lo, value);
            hi += value;
        }
        while (lo < hi) {
            long mid = lo + (hi - lo) / 2;
            if (piecesNeeded(x, mid) <= k) {
                hi = mid;                                        // mid works: the answer is mid or less
            } else {
                lo = mid + 1;                                    // mid fails, and so does anything less
            }
        }
        return lo;
    }

    /** The fewest consecutive pieces with every sum at most limit (needs limit >= max(x)). */
    static int piecesNeeded(long[] x, long limit) {
        int pieces = 1;
        long sum = 0;
        for (long value : x) {
            if (sum + value > limit) {                           // does not fit: it opens a new piece
                pieces++;
                sum = 0;
            }
            sum += value;
        }
        return pieces;
    }

    static long nextLong() throws IOException {
        while (!st.hasMoreTokens()) {
            st = new StringTokenizer(in.readLine());
        }
        return Long.parseLong(st.nextToken());
    }
}
```

#### Time complexity

**O(n log S) in the worst case**, where S is the total of the array. The range has fewer than S values and halves each round: at most ⌈log₂(2 · 10^14)⌉ = 48 rounds. Each round is one walk over n elements. That gives at most 48 · 2 · 10^5 ≈ 10^7 steps, well inside one second. The whole program took under 0.1 s on one laptop (JDK 26, Apple M2 Pro) for n = 2 · 10^5 and every k I tried from 1 to n. The bound does not depend on k.

#### Space complexity

**O(1) auxiliary space** beside the input array.

#### The bridge to the next approach

> "This is the solution I'd submit. One thing can still be improved. When k is small, a check makes only a few pieces, but it walks over every element to find where they end. The end of a piece is the furthest position where the prefix sum stays below a bound, and prefix sums are sorted. So I can search for each end instead of walking to it."

### Approach 6: Binary search on the limit, jumping from piece to piece

#### What I say out loud

> "I compute prefix sums once. They increase, because the values are positive. In a check, the current piece starts at some position, and I want the furthest end whose prefix sum is at most start plus limit. I double my step until it's too far, then binary search the last stretch. And I stop after k pieces. A check then costs about k times a logarithm, not n."

#### Intuition

```text
position         0    1    2    3    4    5
prefix           0    2    6   13   16   21
                      limit 8:
piece 1:  start 0, bound 0 + 8 = 8     furthest end 2  (6 ≤ 8 < 13)
piece 2:  start 2, bound 6 + 8 = 14    furthest end 3  (13 ≤ 14 < 16)
piece 3:  start 3, bound 13 + 8 = 21   furthest end 5  (21 ≤ 21)
```

**Doubling the step** (also called galloping): try 1, 2, 4, 8, … elements until the piece no longer fits. For a piece of length L this takes about log₂ L steps, and the remaining stretch has at most L positions to search. Short pieces therefore stay cheap. Searching the whole rest of the array each time would cost log n even for a piece of one element.

#### Algorithm

1. Build `prefix`, and set `lo = max(x)`, `hi = prefix[n]`.
2. Binary search the limit as in Approach 5, with this check:
   1. `start = 0`.
   2. Up to k times, while `start < n`: move `start` to the furthest end with `prefix[end] ≤ prefix[start] + limit`, found by doubling and then binary search.
   3. The limit works if `start == n`.

#### Why it is correct

- **Same pieces as the walk.** The walk ends a piece at the last element that still fits. Prefix sums increase strictly, so "fits" is true up to some end and false after it, and the search finds that last end.
- **At least one element always fits,** because the limit is at least max(x). So the search may start from a step of 1, and `start` always moves.
- **Stopping after k pieces** is safe: if elements are left, the walk would need more than k pieces, and the limit fails.
- The outer search is the one from Approach 5, with the same invariant.

#### Dry run

Example 1, `prefix = 0, 2, 6, 13, 16, 21`. Each check lists the positions where the pieces end.

| lo | hi | mid | Ends of up to 3 pieces | Reaches 5? | Action |
|---|---|---|---|---|---|
| 7 | 21 | 14 | 3, 5 | yes | `hi = 14` |
| 7 | 14 | 10 | 2, 4, 5 | yes | `hi = 10` |
| 7 | 10 | 8 | 2, 3, 5 | yes | `hi = 8` |
| 7 | 8 | 7 | 2, 3, 4 | no | `lo = 8` |

Print 8. In the last check the doubling stops at step 2 for the first piece (positions 2 to 3 remain, and 2 is the end) and at step 1 for the other two.

#### Java code

```java title="Approach 6: prefix sums and jumps"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    static BufferedReader in;
    static StringTokenizer st;

    public static void main(String[] args) throws IOException {
        in = new BufferedReader(new InputStreamReader(System.in));
        st = new StringTokenizer("");
        int n = (int) nextLong();
        int k = (int) nextLong();
        long[] x = new long[n];
        for (int i = 0; i < n; i++) x[i] = nextLong();
        System.out.println(smallestLimitByJumps(x, k));
    }

    static long smallestLimitByJumps(long[] x, int k) {
        int n = x.length;
        long[] prefix = new long[n + 1];                         // strictly increasing, since x[i] >= 1
        long lo = 0;
        for (int i = 0; i < n; i++) {
            prefix[i + 1] = prefix[i] + x[i];
            lo = Math.max(lo, x[i]);
        }
        long hi = prefix[n];
        while (lo < hi) {
            long mid = lo + (hi - lo) / 2;
            if (fits(prefix, k, mid)) {
                hi = mid;
            } else {
                lo = mid + 1;
            }
        }
        return lo;
    }

    /** Whether at most k consecutive pieces, each with sum <= limit, cover the array. */
    static boolean fits(long[] prefix, int k, long limit) {
        int n = prefix.length - 1;
        int start = 0;                                           // elements covered so far
        for (int pieces = 0; pieces < k && start < n; pieces++) {
            start = furthestEnd(prefix, start, prefix[start] + limit);
        }
        return start == n;
    }

    /** The largest end > start with prefix[end] <= bound; prefix[start + 1] <= bound is known. */
    static int furthestEnd(long[] prefix, int start, long bound) {
        int n = prefix.length - 1;
        int step = 1;                                            // start + step always fits
        while (start + 2 * step <= n && prefix[start + 2 * step] <= bound) {
            step *= 2;                                           // double the jump while it fits
        }
        int lo = start + step;
        int hi = Math.min(n, start + 2 * step - 1);              // start + 2 * step does not fit
        while (lo < hi) {
            int mid = (lo + hi + 1) >>> 1;                       // rounds up, because lo = mid below
            if (prefix[mid] <= bound) {
                lo = mid;
            } else {
                hi = mid - 1;
            }
        }
        return lo;
    }

    static long nextLong() throws IOException {
        while (!st.hasMoreTokens()) {
            st = new StringTokenizer(in.readLine());
        }
        return Long.parseLong(st.nextToken());
    }
}
```

#### Time complexity

**O(n + k · log(1 + n / k) · log S) in the worst case.** Building the prefix sums costs n. A check makes at most k pieces with lengths L₁, L₂, … that add up to at most n, and piece i costs O(1 + log L_i). For a fixed total, such a sum of logarithms is largest when all lengths are equal, which gives k · log(1 + n / k), plus k. This is never more than O(n) per check, so Approach 6 is never worse than Approach 5 by more than a constant factor.

For n = 2 · 10^5 random values, I counted 13,072 steps of the inner searches over the whole run for k = 10, against 47 · 2 · 10^5 ≈ 9.4 · 10^6 for the walk. For k = n it was 8.1 · 10^6, about the same as the walk. The total time of the program did not improve measurably, because reading the input dominates.

#### Space complexity

**O(n) auxiliary space** for the prefix sums, or O(1) if they may overwrite the input array.

## 5. Comparison table

n = number of elements, k = number of pieces, S = their total, A = the answer, M = the largest element. Nothing is hashed or randomized, so expected and worst case agree.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. All sets of cuts | Exponential | At least C(n − 1, k − 1) | O(k) recursion |
| 2. DP, all starts | O(k · n²) | O(k · n²) | O(n) |
| 3. DP, moving start | O(k · n) | O(k · n), about 10^10 steps at k = n / 2 | O(n) |
| 4. Limits one by one | O(n · (A − M + 1)) | O(n · (A − M + 1)), up to about 2 · 10^14 walks | O(1) |
| 5. Binary search, walk | O(n log S) | O(n log S), about 10^7 steps | O(1) |
| 6. Binary search, jumps | O(n + k log(1 + n/k) log S) | The same | O(n) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. All sets of cuts | Defines the problem precisely | Unusable beyond about 20 elements | As a checker for small tests |
| 2. DP, all starts | Needs no property of the values; works with negative numbers and other costs | Quadratic per piece | Small n with negative values or another cost function |
| 3. DP, moving start | Gives the answer for every number of pieces up to k | Slow for large k; needs non-negative values | Small k, or when all piece counts are wanted |
| 4. Limits one by one | Isolates the greedy check | Depends on the size of the values | When the answer is known to be close to the largest element |
| 5. Binary search, walk | Short, O(1) memory, independent of k | The check needs two arguments | The default answer |
| 6. Binary search, jumps | Very cheap checks for small k | More code, more places for off-by-one errors | Many queries on one array with small k |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 5. The code is two short loops. Spend the saved time on the two facts behind the check.

**Mention the table on the way.** "Cut into k pieces and optimise" often leads to dynamic programming first. Say the recurrence and its cost O(k · n²), then say why the limits rule it out: k · n alone is up to 4 · 10^10.

**Is it optimal?** In the worst case a correct algorithm must look at essentially every element, since an unread one could be the largest. So there is an Ω(n) worst-case lower bound, and Approach 5 is within a factor of 48 of it for these limits. Approach 6 comes closer when k is small. I do not claim that either is the best known bound.

**When another one is better:** Approach 6 when the same array is queried many times with small k. The first table when values can be negative.

**Where to stop:** after Approach 5. Mention the jump idea in one sentence if asked for an improvement.

## 7. Interview script: code it and test it

### What I say while coding

> "Sums go up to 2 · 10^14, so `lo`, `hi`, `mid` and the running sum are `long`. In one pass I compute the largest element for `lo` and the total for `hi`."

> "`lo` has to be the largest element, not 0 or 1. The counting method assumes that every single element fits."

> "In the walk, when an element doesn't fit, I count a new piece and reset the sum to 0. Then I add the element, in both cases. The element that didn't fit is the first of the new piece."

> "The comparison is `<= k`, because fewer pieces can always be cut further."

### Testing out loud

**Example 1:** traced in section 4, prints 8.

**Example 2, `4 2` / `1 1 1 9`:** `lo = 9`, `hi = 12`. mid 10: `[1, 1, 1] [9]`, 2 pieces, `hi = 10`. mid 9: the same 2 pieces, `hi = 9`. Prints 9.

**n = 1, `1 1` / `1000000000`:** `lo = hi`, the loop does not run. Prints 1000000000.

**k = 1, `3 1` / `3 1 4`:** `lo = 4`, `hi = 8`. mid 6: `[3, 1] [4]`, 2 > 1, `lo = 7`. mid 7: again 2, `lo = 8`. Prints 8, the total.

**k = n, `4 4` / `2 4 2 4`:** `lo = 4`, `hi = 12`. mid 8: 2 pieces, `hi = 8`. mid 6: 2 pieces, `hi = 6`. mid 5: 4 pieces, `hi = 5`. mid 4: 4 pieces, `hi = 4`. Prints 4. The first two checks found only 2 pieces, and `<= k` accepted them.

**One large element, `2 2` / `1 10`:** `lo = 10`, `hi = 11`. mid 10: `[1] [10]`, 2 pieces, `hi = 10`. Prints 10.

**Largest total:** 2 · 10^5 values of 10^9 with k = 1 print 200000000000000 (in the tests of this page).

**Official tests:** Approaches 5 and 6 and the skeleton in section 13 pass the 10 official CSES tests stored with this site (n up to 100). The slow rungs pass the ones they can finish.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | Exactly k, non-empty, fixed order, positive values, total 2 · 10^14 |
| Recursion and table | 7 min | Last piece starts at p; O(k · n²); why the limits rule it out |
| Turn to the limit | 5 min | The greedy walk, monotonic, bounds |
| Correctness | 5 min | Fewest pieces; at most k means exactly k |
| Code | 7 min | Bounds, search, walk |
| Test | 6 min | Example 1, k = 1, k = n, one large element |
| Challenges and follow-ups | the rest | Negative values, printing the cuts, small k |

**Where the time should go:** the correctness of the check. The code is short, and an interviewer will ask why greedy is allowed.

**If stuck:** ask, "If the answer were X, how would I verify it?" If that does not help, offer the table; it is correct and leads to the same discussion.

## 9. Interviewer challenges

### About the check

#### Why does filling each piece as far as possible give the fewest pieces?

**What they are testing:** whether you can justify a greedy step.

**How to reason:** compare the walk with any other valid division, piece by piece, and show that it is never behind.

**What I say:** "After every piece, the walk has covered at least as much as any other division within the limit. If that's true so far, then the other division's next piece, minus the part I've already covered, still fits into my next piece, because removing positive numbers makes a sum smaller. So I reach at least as far again. Never behind means never more pieces."

**Nuance:** this argument needs values that are not negative. With negative values an element that does not fit now might fit after a later negative one, and the walk is no longer optimal.

#### The task says exactly k. Why do you accept fewer?

**What they are testing:** the step many candidates skip.

**How to reason:** try to turn a division into m < k pieces into one with m + 1 pieces, without breaking the limit.

**What I say:** "If there are fewer than k pieces and k is at most n, some piece has two or more elements. I cut it. Both halves are smaller than the whole, so the limit still holds. I repeat until I have k."

**Nuance:** testing `== k` breaks the search. For `4 4` / `2 4 2 4`, that version printed 12 instead of 4 (reproduced): the limits 8, 6 and so on allow fewer than 4 pieces and would be rejected.

### About bounds

#### Why start at the largest element and not at 0?

**What they are testing:** whether you know what your helper assumes.

**How to reason:** run the walk with a limit below some element.

**What I say:** "Below the largest element no division works, but the walk doesn't notice. It puts the large element into a piece of its own and carries on. So the check would accept limits that are impossible. For 1, 10 and k = 2, a search from 0 prints 1 instead of 10."

**Nuance:** the alternative is to let the helper reject any element above the limit. Then 0 is a valid lower end, at the cost of a few extra rounds. The wrong output above was reproduced.

#### Does the search end at a number that is really a piece sum?

**What they are testing:** whether "smallest limit that works" and "smallest largest sum" are the same thing, and why.

**How to reason:** compare the two numbers in both directions.

**What I say:** "The best division's largest sum works as a limit, so my result isn't larger than it. My result can be kept by some division, so it isn't smaller either. They're equal. The values tested on the way, such as 14 and 10 in the example, don't have to be piece sums."

**Nuance:** this uses integers. If the values were real numbers, the search would only get close, and the last step would have to compute the sum from the division it found.

## 10. Follow-up questions the interviewer might ask

**"Print the division as well."**
Run the walk once more with the answer and record where pieces start. If there are fewer than k, cut pieces of length two or more until there are k. O(n) extra time.

**"What if values can be zero or negative?"**
Zero is fine: nothing in the argument needs strictly positive values except the strictly increasing prefix sums, and "furthest end" also works with equal neighbours. Negative values break the greedy walk, and the table with all starts, O(k · n²), still works.

**"Make the smallest piece sum as large as possible instead."**
The mirror image. Close a piece as soon as it reaches the limit, count the pieces, and look for the largest limit with at least k pieces. Leftover elements join the last piece. O(n log S).

**"Many queries (k changes), same array."**
Prefix sums once, then Approach 6 for each query: O(k · log(1 + n/k) · log S) each.

**"The elements may be rearranged."**
Then the pieces are arbitrary groups, and this becomes scheduling jobs on k machines to finish as early as possible, which is NP-hard. The greedy walk no longer decides whether a limit works.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Aiming for the average.** ⌈S / k⌉ is only a lower bound: Example 1 has 21 / 3 = 7, but the answer is 8.
- **Building the table for these limits.** Even the improved table costs k · n steps. Multiply the limits before coding.
- **Accepting only exactly k pieces in the check.** See section 9.

### Implementation mistakes

> [!MISTAKE] Losing the element that did not fit
> Writing `if (sum + value > limit) { pieces++; sum = 0; } else { sum += value; }` forgets to add the element that opens the new piece. Example 1 then prints 7 instead of 8 (reproduced).

- **Starting at `lo = 0`.** `2 2` / `1 10` prints 1 instead of 10 (reproduced).
- **A total kept in an `int`.** For `3 1` / `1000000000 1000000000 1000000000` the total wraps to a negative number, the loop never runs, and the program prints 1000000000 instead of 3000000000 (reproduced).
- **`hi = mid − 1` when the limit works.** It discards a limit that may be the answer: Example 1 prints 7 (reproduced).

## 12. Pattern recognition

**The pattern:** minimise the maximum. Fix the maximum as a limit, check it with a greedy walk, and binary search the smallest limit that works.

**Signals in the problem statement:**

- "The maximum sum is as small as possible", or its mirror "the minimum is as large as possible".
- Pieces are runs of neighbours, and the values are positive.
- n and k are both large, so a table over (pieces, position) does not fit.

**Related problems in this list:**

- [[nc-split-array-largest-sum|Split Array Largest Sum]]: the same problem as a function, with n ≤ 1000, where the table is also fast enough.
- [[nc-capacity-to-ship-packages-within-d-days|Capacity to Ship Packages Within D Days]]: the same check, told as ships and days.
- [[nc-koko-eating-bananas|Koko Eating Bananas]]: search a speed, with a sum as the check.
- [[cses-factory-machines|Factory Machines]]: search a time, with a count as the check.

**Takeaway:** "minimise the largest" is hard to build but easy to check. Check a limit, make sure that larger limits stay valid, and binary search.

## 13. 60-second revision card

**Key insight:** a limit works exactly when filling pieces as far as possible needs at most k of them, and larger limits stay valid.

**Invariant:** `hi` works; everything below `lo` does not.

**Complexity:** O(n log S) time, at most 48 passes at the limits; O(1) auxiliary space.

**Code skeleton:**

```java title="Array Division, binary search on the limit"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer st = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(st.nextToken()), k = Integer.parseInt(st.nextToken());
        long[] x = new long[n];
        long lo = 0, hi = 0;
        st = new StringTokenizer(in.readLine());
        for (int i = 0; i < n; i++) {
            x[i] = Long.parseLong(st.nextToken());
            lo = Math.max(lo, x[i]);
            hi += x[i];
        }
        while (lo < hi) {
            long mid = lo + (hi - lo) / 2, sum = 0;
            int pieces = 1;
            for (long v : x) {
                if (sum + v > mid) { pieces++; sum = 0; }
                sum += v;
            }
            if (pieces <= k) hi = mid; else lo = mid + 1;
        }
        System.out.println(lo);
    }
}
```

**Main traps:**

- `lo` is the largest element, not 0.
- Add the element that did not fit to the new piece.
- `<= k`, not `== k`: a division with fewer pieces can be cut further.
- `long` for the total, the limit and the running sum.

**What to say in one breath:** "I binary search the largest allowed sum between the largest element and the total. For each limit a greedy walk gives the fewest pieces, and at most k is enough because positive pieces can be cut further. That's about 48 passes, independent of k."
