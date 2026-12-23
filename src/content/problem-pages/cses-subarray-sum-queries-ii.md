---
problemId: cses-subarray-sum-queries-ii
title: Subarray Sum Queries II
source: cses
sourceUrl: https://cses.fi/problemset/task/3226
difficulty: hard
patterns: [range-queries, segment-tree, kadane, disjoint-sparse-table, sqrt-decomposition]
relatedLessons: [a2-kadane, a12-segment-trees, a12-sparse-tables, a13-powers-of-two, a13-xor-tricks, a1-time-complexity]
companies: []
timeToSolve: 45
---

## 1. Problem restatement

You get an array of n integers, which may be negative. The array never changes. Then come q queries. A query `a b` looks only at the positions a to b. Inside this range, choose a group of neighbouring values with the largest sum, and print that sum. The group may also be empty, with the sum 0.

**Example 1** (the CSES example)

```text
Input                    Output     Best group
8 4
2 5 1 -2 3 -1 -7 1
2 4                      6          5 1
2 5                      7          5 1 -2 3
6 7                      0          nothing
4 8                      3          3
```

The 2 at position 1 would make the first group better. But it is outside the range, so it can't be used.

**Example 2** (an extra example)

- Input: `5 4`, then the array `4 -3 5 -9 6`, then `1 5`, `1 3`, `2 4`, `4 4`
- Output: `6`, `6`, `5`, `0`
- Why: in the whole array, both 4 − 3 + 5 = 6 and the 6 at the end are best. In the range 1 to 3 it is 4 − 3 + 5 = 6. In the range 2 to 4 it is the 5 alone. The range 4 to 4 has only −9, so nothing is best.

**What the problem statement guarantees**

- 1 ≤ n, q ≤ 2 · 10^5.
- −10^9 ≤ x_i ≤ 10^9.
- 1 ≤ a ≤ b ≤ n, so no range is empty.
- Empty groups, with sum 0, are allowed.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. For one range, a single walk is enough. Here you have 200,000 ranges, and they may overlap in any way.

**How to practise**

1. Set a timer for 45 minutes and talk out loud.
2. Write the solution that walks over each range. Count its steps for the largest input.
3. Look at the walk again. Which variables does it carry from one value to the next? How would they change if you could skip a hundred values at once?
4. The array never changes. What does this allow you to prepare?
5. Test with both examples, with n = 1, and with ranges of one value.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> The walk carries two numbers: the best sum of a group that ends here, and the best sum so far. Suppose a group of values comes next that you have studied before. Which facts about it are enough to compute the two numbers behind it?

> [!HINT] Hint 2: the kind of tool you need
> Four facts are enough: the sum, the best part from the left end, the best part up to the right end, and the best part anywhere. Store them for blocks of 1, 2, 4, 8, … values, as a segment tree does. Any range can be cut into a few of these blocks.

> [!HINT] Hint 3: almost the whole plan
> Fill a segment tree with the four numbers per node. For a query, start at a with `end = 0` and `best = 0`. Take the largest tree block that begins at the current place and ends inside the range. Set best = max(best, block best, end + block prefix), and then end = max(block suffix, end + block sum). Go to the place behind the block, and repeat until you are past b.

**Check yourself before revealing the walkthrough**

- [ ] Example 1 gives 6, 7, 0, 3
- [ ] Example 2 gives 6, 6, 5, 0
- [ ] The range 2 to 2 of `9 -1 9` gives 0, and the range 1 to 3 gives 17
- [ ] Three values of 10^9 give 3000000000
- [ ] I can say how many blocks a range needs at most

## 3. Interview script: understand the problem (≈4 min)

**Me:** The array is fixed, and each query asks for the best group of neighbours inside its range. There are no updates?

**Interviewer:** No updates.

**Me:** And the empty group is allowed, so the answer is at least 0. Do I get all queries at once, or must I answer one before I see the next?

**Interviewer:** You can read them all. But let's say I'd like a solution that doesn't depend on it.

**Me:** Then I'll prepare something from the array and answer the queries one by one. Without updates, my first thought is prefix sums. The sum of a group is the difference of two of them. So I look for the largest rise from an earlier to a later point.

```text
place           0   1   2   3   4   5   6   7   8
prefix sum      0   2   7   8   6   9   8   1   2

query 2 5           2 [ 7   8   6   9 ]           2 -> 9    rise 7
query 6 7                           9 [ 8   1 ]   only falls, rise 0
```

**Interviewer:** So is the answer the largest prefix sum minus the smallest one?

**Me:** Only if the smallest one comes first. In the range 6 to 7 the largest is 9 and the smallest is 1, but the 9 is before the 1. The difference would be 8, and the right answer is 0. So two separate tables for the minimum and the maximum aren't enough. The order inside the range matters.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| n, q ≤ 2 · 10^5 | n · q = 4 · 10^10 is too much. There are about 2 · 10^10 different ranges, so I can't store all answers either. |
| −10^9 ≤ x_i ≤ 10^9 | A sum can reach 2 · 10^5 · 10^9 = 2 · 10^14. That needs `long`. |
| 1 ≤ a ≤ b ≤ n | No empty range and no swapped ends. |
| Time limit 1 s | There are up to 600,002 numbers to read, so fast input matters. |
| Memory limit 512 MB | A table with about 18 entries per value is fine. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| No updates | I may spend time on preparation. |
| Queries are answered one by one | No sorting of the queries in the main solution. |
| The empty group counts, with sum 0 | All "best" values start with 0. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The same query may come several times | It gets the same answer each time. I don't store old answers. |
| Preparation may take O(n log n) | It is done once and stays far below the time limit. |

### Edge cases I will keep in mind

- One value, positive or negative.
- A range of one place in a longer array.
- Only negative values.
- The best group fills the whole range.
- A range that cuts off a good value right outside.
- Sums above the limit of `int`.

## 4. Think out loud: from first idea to best solution

> "Kadane's algorithm answers one range with a walk. The walk carries only two numbers. So I ask what I need to know about a block to carry these two numbers over it in one step. With blocks of one size I need about √n jumps, with blocks of all sizes about 2 · log n. And since nothing changes, I can even prepare the results around fixed borders. Then a query needs no walk at all."

### Approach 1: Kadane's algorithm for each query (too slow)

#### What I say out loud

> "For each query I walk from a to b. I keep the best sum of a group that ends at the current place, at least 0, and the best sum so far."

#### Intuition

A group that ends here is a group that ended one place before, plus the current value. If the result is negative, the empty group is better. This is [[a2-kadane|Kadane's algorithm]], and [[cses-maximum-subarray-sum|Maximum Subarray Sum]] derives it step by step. The only change is that the walk begins at a and stops at b.

#### Algorithm

1. Read the array into places 1 to n.
2. For each query set `end = 0` and `best = 0`.
3. For each place from a to b: `end = max(0, end + x[i])`, then `best = max(best, end)`.
4. Print `best`.

#### Why it is correct

Since `end` starts with 0 at a, no value in front of a is used. After place i, `end` is the best sum of a group that lies in a to i and ends at i, or 0. Every group inside the range ends somewhere between a and b, so `best` finds the largest one.

#### Dry run

Example 1.

| Query | Values | `end` | `best` | Output |
|---|---|---|---|---|
| `2 4` | 5, 1, −2 | 5, 6, 4 | 5, 6, 6 | 6 |
| `2 5` | 5, 1, −2, 3 | 5, 6, 4, 7 | 5, 6, 6, 7 | 7 |
| `6 7` | −1, −7 | 0, 0 | 0, 0 | 0 |
| `4 8` | −2, 3, −1, −7, 1 | 0, 3, 2, 0, 1 | 0, 3, 3, 3, 3 | 3 |

The second query repeats the whole walk of the first one and adds one step.

#### Java code

```java title="Approach 1: Kadane's algorithm for each query (only for small inputs)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), q = read(in);
        int[] x = new int[n + 1];                           // places 1..n
        for (int i = 1; i <= n; i++) x[i] = read(in);

        StringBuilder out = new StringBuilder();
        for (int k = 0; k < q; k++) {
            int a = read(in), b = read(in);
            out.append(walk(x, a, b)).append('\n');
        }
        System.out.print(out);
    }

    /** The largest sum of a piece inside a..b, at least 0. */
    static long walk(int[] x, int a, int b) {
        long end = 0, best = 0;                             // end = best piece that ends at place i
        for (int i = a; i <= b; i++) {
            end = Math.max(0, end + x[i]);
            best = Math.max(best, end);
        }
        return best;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

`StreamTokenizer` reads one number after another and understands the minus sign. It is much faster than `Scanner`. All answers go into one `StringBuilder`, because printing line by line is slow.

#### Time complexity

**O(n · q)** in the worst case, or more exactly the sum of the lengths of all ranges. For 200,000 queries about the whole array that is 4 · 10^10 steps. At a rough 10^8 simple steps per second, this takes several minutes.

#### Space complexity

**O(1)** besides the array. The text to be printed needs O(q), here and in all other approaches.

#### The bridge to the next approach

> "Long ranges share most of their values. The walk over a group in the middle always reads the same values, only `end` is different when it comes in. So I want a description of the group that works for every incoming `end`."

### Approach 2: Jump over blocks of about √n values

#### What I say out loud

> "I cut the array into blocks of √n values and prepare four numbers for each: sum, best part from the left end, best part up to the right end, and best part inside. In a query, I walk over single values at the two ends and jump over whole blocks in between."

#### Intuition

Kadane's algorithm arrives at a block with `end` and `best`. What are the two numbers behind the block?

```text
              before the jump      block (sum, pre, suf, most)

best behind = the largest of      best        nothing new
                                  most        a group inside the block
                                  end + pre   comes in and stops inside

end behind  = the larger of       suf         begins inside the block
                                  end + sum   comes in and goes through
```

Notice that a jump with a block of one value v is the normal step. All four numbers are then v or max(0, v). So the jump is not a new algorithm. It is Kadane's algorithm with larger steps.

[[cses-subarray-sum-queries|Subarray Sum Queries]] uses the same four numbers for an array with updates. Here the blocks are prepared once and never change.

#### Algorithm

1. Let `size` be √n, rounded down. Compute the four numbers of each full block in one walk. A shorter rest at the end of the array gets no block.
2. For a query, set `end = 0`, `best = 0`, and start at the left end.
3. If a whole block begins here and ends inside the range, jump: first compute the new `best`, then the new `end`.
4. Otherwise walk over one value as in Approach 1.

#### Why it is correct

**Invariant:** before each step, `end` is the best sum of a group in the range that ends right in front of the current place, or 0. `best` is the best sum of a group that lies in front of it.

The walk keeps this true. For a jump, a new group ends inside the block. It begins inside the block, or before it. If it comes from the front, its two parts can be chosen independently, so the best sum is `end + pre`. If it reaches the right border, it is a suffix of the block, or it goes through the whole block. These are all cases.

The order of the two lines matters: `best` needs the old `end`.

#### Dry run

Example 1, `size` = 2. The blocks are (sum / pre / suf / most): 7/7/7/7, −1/1/0/1, 2/3/2/3, −6/0/1/1.

| Query | Step | `best` | `end` | Why |
|---|---|---|---|---|
| `2 4` | value 5 at place 2 | 5 | 5 | block 1 begins outside |
| | block 2 | 6 | 4 | 5 + 1 = 6, 5 − 1 = 4 |
| `2 5` | value 5 at place 2 | 5 | 5 | |
| | block 2 | 6 | 4 | |
| | value 3 at place 5 | 7 | 7 | block 3 ends outside |
| `6 7` | value −1 at place 6 | 0 | 0 | |
| | value −7 at place 7 | 0 | 0 | no whole block fits |
| `4 8` | value −2 at place 4 | 0 | 0 | |
| | block 3 | 3 | 2 | 0 + 3 = 3 |
| | block 4 | 3 | 1 | 2 + 0 is not better; suf 1 against 2 − 6 |

It prints `6 7 0 3`.

#### Java code

```java title="Approach 2: jump over blocks of about √n values"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), q = read(in);
        int size = (int) Math.sqrt(n);                      // values per block
        int blocks = n / size;                              // full blocks only
        int[] x = new int[n];                               // places from 0
        for (int i = 0; i < n; i++) x[i] = read(in);
        long[] sum = new long[blocks];                      // sum of the whole block
        long[] pre = new long[blocks];                      // best piece that begins at its left end
        long[] suf = new long[blocks];                      // best piece that ends at its right end
        long[] most = new long[blocks];                     // best piece anywhere in it
        for (int i = 0; i < blocks * size; i++) {
            int b = i / size;
            sum[b] += x[i];
            pre[b] = Math.max(pre[b], sum[b]);
            suf[b] = Math.max(0, suf[b] + x[i]);
            most[b] = Math.max(most[b], suf[b]);
        }

        StringBuilder out = new StringBuilder();
        for (int k = 0; k < q; k++) {
            int i = read(in) - 1, r = read(in) - 1;
            long end = 0, best = 0;                         // about the part of the range in front of i
            while (i <= r) {
                if (i % size == 0 && i + size - 1 <= r) {   // jump over a whole block
                    int b = i / size;
                    best = Math.max(best, Math.max(most[b], end + pre[b]));
                    end = Math.max(suf[b], end + sum[b]);
                    i += size;
                } else {                                    // walk over one value
                    end = Math.max(0, end + x[i]);
                    best = Math.max(best, end);
                    i++;
                }
            }
            out.append(best).append('\n');
        }
        System.out.print(out);
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n + q · √n).** For n = 200,000 a block has 447 values. The longest query has 1,337 steps, for example the range 2 to 199,808. With 200,000 such queries, that is 267,400,000 steps.

By the rough rule of 10^8 simple steps per second, that is too slow for one second. On my laptop the program took 0.5 to 0.7 seconds for exactly this input (four runs with JDK 17, including the start of the JVM). I would not rely on it.

#### Space complexity

**O(√n)** besides the array: four numbers for each of the 447 full blocks.

#### The bridge to the next approach

> "In this longest query, 892 of the 1,337 steps go over single values at the two ends, and 445 are jumps. For the ends I'd like smaller blocks, and for the middle larger ones. So I prepare blocks of all sizes that are powers of two. I can compute a block of 2s values from its two halves, because a jump over two blocks is again a jump."

### Approach 3: Jump over the blocks of a segment tree (recommended)

#### What I say out loud

> "I store the four numbers for blocks of 1, 2, 4, 8, … values in a segment tree. For a query I go from left to right. At each place I take the largest block that begins here and still fits into the range. The blocks get larger and then smaller again, so there are at most two of each size."

#### Intuition

A **segment tree** stores a summary for each block. Node v has the children 2v and 2v + 1 and the parent v / 2. [[cses-dynamic-range-minimum-queries|Dynamic Range Minimum Queries]] and the lesson [[a12-segment-trees|Segment trees]] build it from the beginning.

**The preparation** joins two halves. This is the same join as in [[cses-subarray-sum-queries|Subarray Sum Queries]]. The best group lies on the left, on the right, or goes over the middle. In the third case it is the best suffix of the left half plus the best prefix of the right half.

```mermaid title="The tree for Example 1: sum / pre / suf / most of each block"
flowchart TD
    N1["1: places 1–8, 2 / 9 / 2 / 9"] --> N2["2: places 1–4, 6 / 8 / 6 / 8"]
    N1 --> N3["3: places 5–8, -4 / 3 / 1 / 3"]
    N2 --> N4["4: values (2, 5), 7 / 7 / 7 / 7"]
    N2 --> N5["5: values (1, -2), -1 / 1 / 0 / 1"]
    N3 --> N6["6: values (3, -1), 2 / 3 / 2 / 3"]
    N3 --> N7["7: values (-7, 1), -6 / 0 / 1 / 1"]
```

The leaves have the numbers 8 to 15 and are not drawn. Notice node 1: its best group has the sum 9 and goes over the middle, 6 from the left half and 3 from the right half.

**The query** is a walk with steps of different sizes. For the range 2 to 7:

```text
place        1    2    3    4    5    6    7    8
value        2    5    1   -2    3   -1   -7    1
                 [9]  [-- 5 --][-- 6 --] [14]
length            1       2        2       1

best              5       6        7       7
end               5       4        6       0
```

How do I find the largest block that begins at place i? The leaf of i begins there. If a node is a left child, its parent begins at the same place and is twice as long. So I go up as long as the node is a left child and the parent still ends inside the range. Behind the taken block comes node v + 1, which has the same length. If that one is too long, I go down to its left child.

Many programs collect the blocks from both ends at the same time. Then the order needs extra care, as [[cses-prefix-sum-queries|Prefix Sum Queries]] shows. Going from left to right avoids this.

#### Algorithm

1. Take the smallest power of two that is at least n as the number of leaves. Fill the leaves, and join the other nodes from the bottom up.
2. For a query with the first place i and the last place r (counted from 0): start with the leaf v of i, length 1, `end = 0`, `best = 0`.
3. While i ≤ r:
   - While v is a left child and the parent ends inside the range: go to the parent and double the length.
   - While the block ends behind r: go to the left child and halve the length.
   - Jump over the block: new `best`, then new `end`.
   - Move i behind the block, and v to v + 1.
4. Print `best`.

#### Why it is correct

**The nodes** hold the right four numbers: for a leaf by the definition, and for a parent by the three cases above and the matching ones for `pre` and `suf`.

**The blocks cover the range exactly.** Node v always begins at place i. Going up from a left child and going down to a left child don't change where the block begins. Before a jump, the block ends inside the range, because the second loop sees to that. After the jump, node v + 1 begins right behind it. So there is no gap, no overlap, and nothing outside the range.

**The jump is right** for the same reason as in Approach 2: the invariant about `end` and `best` holds before and after it.

**The number of blocks.** First the lengths grow. Each block of length s that is followed by a larger one is a right child, or else its parent would have been taken. So on the way up there is at most one block of each length. When the parent does not fit any more, less than 2s places are left. From then on the lengths fall, again with at most one block of each length, apart from the largest length. So there are at most about 2 · log₂ n blocks.

**The 30-second version to say to the interviewer:**

> "Kadane's algorithm carries two numbers. To jump over a block, I need four facts about it: sum, best prefix, best suffix, best inside. I prepare these for all blocks of a segment tree. A query goes from left to right and always takes the largest block that begins at the current place and still fits. The lengths grow and then shrink, so there are at most about 2 log n jumps. Nothing outside the range is touched."

#### Dry run

Example 1, and then the ranges 2 to 7 and 1 to 8.

| Query | Move in the tree | Node, places | sum / pre / suf / most | `best` | `end` |
|---|---|---|---|---|---|
| `2 4` | leaf 9 is a right child | 9: 2–2 | 5/5/5/5 | 5 | 5 |
| | from 10 up to 5 | 5: 3–4 | −1/1/0/1 | 6 | 4 |
| `2 5` | leaf 9 | 9: 2–2 | 5/5/5/5 | 5 | 5 |
| | from 10 up to 5 | 5: 3–4 | −1/1/0/1 | 6 | 4 |
| | 6 is too long, down to 12 | 12: 5–5 | 3/3/3/3 | 7 | 7 |
| `6 7` | leaf 13 | 13: 6–6 | −1/0/0/0 | 0 | 0 |
| | 14 is a left child, but 7 is too long | 14: 7–7 | −7/0/0/0 | 0 | 0 |
| `4 8` | leaf 11 | 11: 4–4 | −2/0/0/0 | 0 | 0 |
| | from 12 up to 6 and 3 | 3: 5–8 | −4/3/1/3 | 3 | 1 |
| `2 7` | leaf 9 | 9: 2–2 | 5/5/5/5 | 5 | 5 |
| | from 10 up to 5 | 5: 3–4 | −1/1/0/1 | 6 | 4 |
| | 6 fits, 3 would not | 6: 5–6 | 2/3/2/3 | 7 | 6 |
| | 7 is too long, down to 14 | 14: 7–7 | −7/0/0/0 | 7 | 0 |
| `1 8` | from 8 up to 4, 2 and 1 | 1: 1–8 | 2/9/2/9 | 9 | 2 |

The first four queries print `6 7 0 3`, the last two `7` and `9`.

#### Java code

```java title="Approach 3: jump over the blocks of a segment tree (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), q = read(in);
        int leaves = 1;
        while (leaves < n) leaves *= 2;                     // unused leaves stay 0
        long[] sum = new long[2 * leaves];                  // sum of the whole block of node v
        long[] pre = new long[2 * leaves];                  // best piece that begins at its left end
        long[] suf = new long[2 * leaves];                  // best piece that ends at its right end
        long[] most = new long[2 * leaves];                 // best piece anywhere in it
        for (int i = 0; i < n; i++) {
            int v = leaves + i;
            sum[v] = read(in);
            pre[v] = suf[v] = most[v] = Math.max(0, sum[v]);
        }
        for (int v = leaves - 1; v >= 1; v--) {             // left child first, then right child
            int l = 2 * v, r = 2 * v + 1;
            sum[v] = sum[l] + sum[r];
            pre[v] = Math.max(pre[l], sum[l] + pre[r]);
            suf[v] = Math.max(suf[r], suf[l] + sum[r]);
            most[v] = Math.max(Math.max(most[l], most[r]), suf[l] + pre[r]);
        }

        StringBuilder out = new StringBuilder();
        for (int k = 0; k < q; k++) {
            int i = read(in) - 1, r = read(in) - 1;
            int v = leaves + i, len = 1;                    // node v covers the places i .. i + len - 1
            long end = 0, best = 0;                         // about the part of the range in front of i
            while (i <= r) {
                while (v % 2 == 0 && i + 2 * len - 1 <= r) {    // the parent begins here too, and it fits
                    v /= 2;
                    len *= 2;
                }
                while (i + len - 1 > r) {                   // too long: take the left half
                    v *= 2;
                    len /= 2;
                }
                best = Math.max(best, Math.max(most[v], end + pre[v]));
                end = Math.max(suf[v], end + sum[v]);
                i += len;
                v++;                                        // the next block of the same length
            }
            out.append(best).append('\n');
        }
        System.out.print(out);
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n + q log n).** For n = 200,000 there are 262,144 leaves, and the build joins 262,143 pairs. The largest query I found takes 33 jumps and 32 moves up or down in the tree, for the range 2 to 196,607. So 200,000 queries need about 1.3 · 10^7 such steps at the most. That is far below the rough 10^8 per second. On my laptop the program took 0.13 to 0.17 seconds, for the same input as in Approach 2 and for random ranges.

#### Space complexity

**O(n)**: four `long` arrays with 524,288 places each, about 16.8 MB together.

#### The bridge to the next approach

> "This is what I'd hand in. But I haven't used the full power of 'no updates' yet. A segment tree could also handle changes, and I don't have any. What if I choose a border inside the range and prepare everything on both sides of it? Then a query has only two parts: from a to the border and from the border to b."

### Approach 4: Prepare the results around fixed borders

#### What I say out loud

> "For each level I choose borders: one in the middle of each block. For every place I store two numbers: the best group between the place and its border, and the best one of these that touches the border. A query finds the one level where a and b lie on different sides of the same border. Then it reads four numbers."

#### Intuition

This structure is called a **disjoint sparse table**. The normal [[a12-sparse-tables|sparse table]] covers a range with two overlapping blocks. For a minimum the overlap does no harm. Here it would: values in the overlap would be counted twice in a sum. So the two parts of the range must touch and not overlap.

For the places 0 to 7 there are three levels:

```text
place (from 0)     0    1    2    3    4    5    6    7
binary           000  001  010  011  100  101  110  111
level 0, half 1    a  |  a    b  |  b    c  |  c    d  |  d
level 1, half 2    a    a  |  a    a    b    b  |  b    b
level 2, half 4    a    a    a    a  |  a    a    a    a
```

The same letter means the same block, and `|` is its border.

**Which level?** Compare the binary forms of a and b, and look for the highest bit in which they differ. All bits before it are equal, so both places are in the same block of that level. In this bit, a has 0 and b has 1. So a is left of the border and b is right of it. In Java, `a ^ b` has a 1 exactly where the bits differ (see [[a13-xor-tricks|XOR tricks]]), and `31 - Integer.numberOfLeadingZeros(...)` gives the number of its highest 1 bit.

**What is stored?** On level 2 for Example 1, with the border between the values −2 and 3:

```text
place (from 0)     0    1    2    3  |  4    5    6    7
value              2    5    1   -2  |  3   -1   -7    1
edge               6    4    0    0  |  3    3    3    3
most               8    6    1    0  |  3    3    3    3
```

`edge` at place 1 is 4: the values 5, 1, −2 up to the border. `most` at place 1 is 6: the best group between place 1 and the border is 5, 1. Notice that the numbers can only grow with the distance from the border.

#### Algorithm

1. For each level h with half = 2^h, and each border half, 3 · half, 5 · half, … below n: walk from the border to the left over `half` places, and from the border to the right over `half` places or to the end of the array.
2. In each walk, keep the running sum and store its maximum as `edge`. Run Kadane's algorithm at the same time and store its best as `most`.
3. For a query with a = b, the answer is max(0, x[a]).
4. Otherwise find the level h, and print the largest of `most[h][a]`, `most[h][b]` and `edge[h][a] + edge[h][b]`.

#### Why it is correct

**The level is right.** Let h be the highest bit in which a and b differ. The places with the same higher bits form one block of 2 · 2^h places. Its border is the first place in the block where bit h is 1. Bit h of a is 0 and bit h of b is 1, because a < b. So a < border ≤ b.

**The four numbers are enough.** The walk from the border to the left reaches place a after it has read exactly the values from a to the border. So `most[h][a]` is the best group among them, and `edge[h][a]` is the best one that touches the border. The same is true for b on the right side. A group in the range lies on the left, on the right, or goes over the border. These are the three candidates.

Kadane's algorithm works in both directions, because a sum doesn't depend on the direction of reading.

#### Dry run

Example 1. The places are counted from 0 here.

| Query | a, b in binary | Level | `most` of a and b | `edge` of a and b | Output |
|---|---|---|---|---|---|
| `2 4` | 001, 011 | 1 | 5, 1 | 5 + 1 = 6 | 6 |
| `2 5` | 001, 100 | 2 | 6, 3 | 4 + 3 = 7 | 7 |
| `6 7` | 101, 110 | 1 | 0, 0 | 0 + 0 = 0 | 0 |
| `4 8` | 011, 111 | 2 | 0, 3 | 0 + 3 = 3 | 3 |
| `2 7` | 001, 110 | 2 | 6, 3 | 4 + 3 = 7 | 7 |

The queries `2 5` and `2 7` read the same table row. No values are visited at all.

#### Java code

```java title="Approach 4: prepare the results around fixed borders"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), q = read(in);
        int[] x = new int[n];                               // places from 0
        for (int i = 0; i < n; i++) x[i] = read(in);
        int levels = 32 - Integer.numberOfLeadingZeros(n - 1);      // the bits of the largest place
        long[][] edge = new long[levels][n];                // best piece from place i up to the border
        long[][] most = new long[levels][n];                // best piece between place i and the border
        for (int h = 0; h < levels; h++) {
            int half = 1 << h;                              // borders at half, 3 * half, 5 * half, ...
            for (int border = half; border < n; border += 2 * half) {
                fill(x, edge[h], most[h], border - 1, border - half - 1, -1);
                fill(x, edge[h], most[h], border, Math.min(n, border + half), 1);
            }
        }

        StringBuilder out = new StringBuilder();
        for (int k = 0; k < q; k++) {
            int a = read(in) - 1, b = read(in) - 1;
            long best = Math.max(0, x[a]);                  // the answer if a == b
            if (a < b) {
                int h = 31 - Integer.numberOfLeadingZeros(a ^ b);   // the highest bit in which they differ
                best = Math.max(Math.max(most[h][a], most[h][b]), edge[h][a] + edge[h][b]);
            }
            out.append(best).append('\n');
        }
        System.out.print(out);
    }

    /** Walks from a border to one side, from place i up to the place before stop. */
    static void fill(int[] x, long[] edge, long[] most, int i, int stop, int step) {
        long sum = 0, reach = 0, end = 0, best = 0;
        for (; i != stop; i += step) {
            sum += x[i];
            reach = Math.max(reach, sum);                   // the piece touches the border
            end = Math.max(0, end + x[i]);
            best = Math.max(best, end);                     // the piece lies anywhere on this side
            edge[i] = reach;
            most[i] = best;
        }
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n log n + q).** For n = 200,000 there are 18 levels, and each level fills at most n places. That is at most 3.6 · 10^6 steps for the preparation. A query is O(1): one XOR and four reads. The whole program took 0.11 to 0.14 seconds on my laptop. That is only a little faster than Approach 3, because reading the input costs most of the time in both.

#### Space complexity

**O(n log n)**: 2 · 18 · 200,000 `long` values, about 57.6 MB. That fits into 512 MB, but it is more than three times the memory of the segment tree.

## 5. Comparison table

n = number of values, q = number of queries. No approach depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Kadane's algorithm for each query | O(sum of the range lengths) | O(n · q) | O(1) |
| 2. Jump over blocks of √n values | O(n + q · √n) | O(n + q · √n) | O(√n) |
| 3. Jump over the blocks of a segment tree | O(n + q log n) | O(n + q log n) | O(n) |
| 4. Results around fixed borders | O(n log n + q) | O(n log n + q) | O(n log n) |

The array of values and the output are not counted here.

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Kadane's algorithm for each query | Ten lines, constant memory | Up to 4 · 10^10 steps | If ranges are short, and as a reference for tests |
| 2. Jump over blocks of √n values | Shows the jump; little memory | Near the time limit | As a step on the way, or if you run out of time |
| 3. Jump over the blocks of a segment tree | Fast, linear memory, updates could be added | The moves in the tree need care | The answer in an interview |
| 4. Results around fixed borders | A query is four reads | Three times the memory, no updates | If there are far more queries than values |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. Explain the jump first, with the two lines for `best` and `end`. Then the tree is only a store of good blocks.

**Is it optimal?** In the worst case a correct program has to read essentially all n values and all q queries, so O(n + q) is a lower bound. Approach 3 adds a logarithm per query, and Approach 4 adds one to the preparation instead. For these limits, reading the input dominates in both.

**When another one is better in practice:** Approach 4, if millions of queries come for the same array. Approach 3, if memory is scarce or if the array might change one day.

**Where to stop:** after Approach 3. Mention Approach 4 in two sentences: "The array is static, so I can prepare the results around fixed borders. Then each query is O(1), for O(n log n) memory."

## 7. Interview script: code it and test it

### What I say while coding

> "Four arrays, with their meaning as comments: sum, best prefix, best suffix, best inside. The last three are at least 0."

> "In the build, the left child is the left half. `pre` crosses the left half with its sum, `suf` crosses the right half."

> "In the query I keep i, v and `len` together: node v covers the places i to i + len − 1. Every line must keep this true."

> "Up: only from an even v, because a left child begins where its parent begins. And only if the parent, with 2 · len places, ends inside the range."

> "Down: to the left child, as long as the block sticks out."

> "Then the two lines of the jump. First `best`, since it needs the old `end`."

> "`v++` is the next block of the same length. If I'm at the end of a level, v + 1 is not a block of this level, but then i is already behind r and the loop ends."

### Testing out loud

**A normal case, Example 1:** the range 2 to 5 takes the nodes 9, 5 and 12. `best` is 5, then 5 + 1 = 6, then 4 + 3 = 7. The range 4 to 8 takes the leaf 11 and node 3 and gives 3. It prints `6 7 0 3`. Correct.

**One value, `5` or `-5`, with `1 1`:** the root is the leaf. It is an odd node, and it fits. The jump gives 5, or 0 for −5. Correct.

**A range of one place, `9 -1 9` with `2 2`:** leaf 5 is a right child, so there is no move up. The jump over −1/0/0/0 leaves both numbers 0. It prints `0`. Correct.

**A good value right outside, the same array with `1 2`:** leaf 4 goes up to node 2, which covers places 1 and 2, with 8/9/8/9. The parent would end outside. It prints `9`, not 17. Correct.

**The best group fills the range, the same array with `1 3`:** node 2 gives `best` = 9 and `end` = 8. Node 3 is too long, so I go down to leaf 6: 8 + 9 = 17. It prints `17`. Correct.

**Only negative values, `-3 -1 -2` with `1 3`:** all numbers except the sums are 0. It prints `0`. Correct.

**Sums above `int`, three times 10^9, with `1 3` and `2 3`:** node 2 gives 2,000,000,000 and leaf 6 adds 1,000,000,000. It prints `3000000000`. The second query takes two leaves and prints `2000000000`. Correct.

**Official tests:** the site has no stored CSES tests for this problem. So my own tests carry the weight. I compared all programs with a loop over all pieces on every range of random arrays up to n = 70. Approaches 2, 3 and 4 also ran with n = q = 200,000 against a separate reference program that works with prefix sums.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 4 min | No updates, empty group, one query after another |
| Kadane's algorithm per query | 3 min | The two numbers that are carried |
| The jump | 8 min | Four facts about a block, the two lines |
| Tree and cutting a range | 8 min | Largest block that begins here and fits |
| Code | 11 min | Build, moves, jump |
| Test | 4 min | Example, one place, a value right outside |
| Challenges and follow-ups | 5 min | O(1) per query, updates |
| Reserve | 2 min | |

**Where the time should go:** into the jump. If you can explain how `end` and `best` change over a block, every version of this solution is within reach.

**If you get stuck:**

1. Write Kadane's algorithm and ask what a long block does to `end` and `best`. Draw the cases.
2. If the moves in the tree get confusing, use a recursion from the root: skip nodes outside the range, jump over nodes inside it, and otherwise go to the left child and then to the right child. This also visits the blocks from left to right.
3. If time runs out, write the blocks of √n values. The two lines of the jump are the same.

## 9. Interviewer challenges

### About the idea

#### Why not take the largest prefix sum minus the smallest one in the range?

**What they are testing:** whether you see the role of the order.

**How to reason:** a group is a difference "later minus earlier". What if the smallest prefix sum comes after the largest one?

**What I say:** "Then the difference belongs to no group. I'd be subtracting a later point from an earlier one. In Example 1 the range 6 to 7 has the prefix sums 9, 8, 1. The difference would be 8, but the values are −1 and −7, so the answer is 0. I need the largest rise in the right order. That can't be put together from one minimum and one maximum of the whole range."

**Nuance:** the idea can be repaired. A node can store the smallest prefix sum, the largest one, and the largest rise. For two neighbours, the third case is the largest one on the right minus the smallest one on the left. That is a correct solution with three numbers per node, and it needs no sum, because the prefix sums are taken over the whole array and never change.

#### Why does the order of the blocks matter?

**What they are testing:** whether you know what the jump assumes.

**How to reason:** what does `end` mean, and for which next block is it valid?

**What I say:** "`end` describes a group that touches the border in front of the next block. That is only true if I go from left to right without a gap. If I collect nodes from both ends and jump over them in the order in which I find them, `end` is added to a prefix that isn't its neighbour. In Example 1, for the range 2 to 5, the loop from both ends finds the nodes 9, 12 and 5: the 5, then the 3, and only then the block 1, −2 between them. I tried it, and it prints 9 instead of 7."

**Nuance:** collecting from both ends is possible if you keep a left result and a right result with all four numbers and join them at the end.

### About the costs

#### Your query is O(log n). Can it be faster?

**What they are testing:** whether you use the fact that the array is static.

**How to reason:** what could be prepared if nothing ever changes?

**What I say:** "Yes, with Approach 4. For each level I prepare the best group between each place and a border. Then a query looks up the level from the highest bit in which a and b differ, and reads four numbers. That's O(1) per query and 57.6 MB instead of 16.8. In my measurements the whole program hardly gets faster, because reading 600,000 numbers takes most of the time."

**Nuance:** if an update is added, the table is useless: a value next to the border of a high level can influence more than 100,000 entries. In the tree it is part of only 19 nodes.

#### Can you save the memory of Approach 4 if you know all queries in advance?

**What they are testing:** whether you see which part of the table is needed at the same time.

**How to reason:** how many levels does one query read?

**What I say:** "Only one. So I sort the queries by their level first, with one list per level. Then I fill the two arrays for level 0, answer its queries, and use the same arrays for level 1. That's O(n + q) memory and the same time. The answers go into an array, so that I can print them in the original order."

**Nuance:** this is divide and conquer over the queries: each level answers the queries that cross one of its borders. It doesn't work if each query depends on the answer before.

## 10. Follow-up questions the interviewer might ask

**"Now single values change between the queries."**
Approach 3 can do that. Set the leaf and join the nodes above it again. O(log n) per change and per query, O(n) space. If only the whole array is asked, it is [[cses-subarray-sum-queries|Subarray Sum Queries]].

**"The group must not be empty."**
A leaf stores its value in all four places, even if it is negative. `end` and `best` start with a number like −10^18, and so do the unused leaves, except for their sum 0. Same costs.

**"Which positions belong to the best group?"**
Store the end of `pre`, the beginning of `suf` and both ends of `most` in each node. Carry the beginning of `end` in the query. In each `max`, take the positions of the winner. O(log n) per query, O(n) space.

**"The group must begin at a."**
Then two numbers per node are enough: sum and best prefix. That is [[cses-prefix-sum-queries|Prefix Sum Queries]]. O(log n) per query, or O(1) with a sparse table over the prefix sums, as there are no updates.

**"The group must begin in one range and end in another one behind it."**
If the ranges don't overlap: best suffix of the first range, plus the sum between them, plus best prefix of the second range. O(log n) with the same tree, O(n) space. If they overlap, split at the borders of the overlap and take the best of the cases.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Largest prefix sum minus smallest prefix sum.** Example 1 gives `6 7 8 8` instead of `6 7 0 3` (verified). The first two are right by luck.
- **Only comparing the best groups of the blocks.** Without `end + pre`, Example 1 gives `5 5 0 3` (verified).
- **Thinking that a normal sparse table works.** Its two blocks overlap. For the sum of a group that goes over both blocks, the overlap would count twice.
- **Storing all answers.** There are about 2 · 10^10 ranges for n = 200,000. As `long` values they would need about 160 GB.

### Implementation mistakes

> [!MISTAKE] Computing `end` before `best`
> If the two lines of the jump are swapped, `end` already contains the block when its prefix is added. The prefix counts twice, and Example 1 gives `10 10 0 4` instead of `6 7 0 3` (verified).

- **Setting `end` to `suf` alone.** Then no group can go through a whole block. Example 1 gives `6 6 0 3` (verified).
- **Leaving out the way down.** If the block that sticks out is taken anyway, values outside the range are used. Example 1 is right by luck. For four ones and the range 1 to 3, the program prints `4` instead of `3` (verified).
- **In Approach 4: no special case for a = b.** Then `a ^ b` is 0, the level is −1, and the program stops with an `ArrayIndexOutOfBoundsException` (verified).
- **In Approach 4: using the length `b - a` for the level.** For eight ones and the range 3 to 6 the program prints `2` instead of `4` (verified). The two places have the distance 3, but the border between them belongs to level 2.
- **`int` sums.** Three values of 10^9 give `2000000000` instead of 3000000000 for the range 1 to 3 (verified).

## 12. Pattern recognition

**The pattern:** take the algorithm for one walk, find out what it needs to know about a block, and prepare that for blocks of all sizes.

**Signals in the problem statement:**

- Many questions about ranges of a fixed array.
- For one range there is a solution with one walk and a few variables.
- The answer can go over any border, so results of parts must be joined with care.
- n and q are around 10^5.

**Related problems in this list:**

- [[cses-subarray-sum-queries|Subarray Sum Queries]]: the same four numbers, with updates and one question about the whole array.
- [[cses-maximum-subarray-sum|Maximum Subarray Sum]]: one range, one walk.
- [[cses-prefix-sum-queries|Prefix Sum Queries]]: two of the four numbers, and the order from both ends.
- [[cses-static-range-minimum-queries|Static Range Minimum Queries]]: a static array and the normal sparse table, where overlap is harmless.
- [[cses-bit-inversions|Bit Inversions]]: runs of equal bits with prefix, suffix and best.
- [[nc-maximum-subarray|Maximum Subarray]]: divide and conquer with the same three cases.

**Takeaway:** if a walk carries only a few variables, a block can be described by how it changes them.

## 13. 60-second revision card

**Key insight:** Kadane's algorithm carries `end` and `best`. Sum, best prefix, best suffix and best piece of a block are enough to carry them over the block in one step.

**Invariant:** before each jump, node v begins at place i, `end` is the best group that ends right in front of i, and `best` is the best group in front of i.

**Complexity:** O(n) to build, O(log n) per query, O(n) space. With fixed borders: O(n log n) to prepare, O(1) per query.

**Code skeleton:**

```java title="Subarray Sum Queries II with a segment tree"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), q = read(in), leaves = 1;
        while (leaves < n) leaves *= 2;
        long[] sum = new long[2 * leaves], pre = new long[2 * leaves];
        long[] suf = new long[2 * leaves], most = new long[2 * leaves];
        for (int v = leaves; v < leaves + n; v++) {
            sum[v] = read(in);
            pre[v] = suf[v] = most[v] = Math.max(0, sum[v]);
        }
        for (int v = leaves - 1; v >= 1; v--) {
            int l = 2 * v, r = l + 1;
            sum[v] = sum[l] + sum[r];
            pre[v] = Math.max(pre[l], sum[l] + pre[r]);
            suf[v] = Math.max(suf[r], suf[l] + sum[r]);
            most[v] = Math.max(Math.max(most[l], most[r]), suf[l] + pre[r]);
        }
        StringBuilder out = new StringBuilder();
        while (q-- > 0) {
            int i = read(in) - 1, r = read(in) - 1, v = leaves + i, len = 1;
            long end = 0, best = 0;
            for (; i <= r; i += len, v++) {
                for (; v % 2 == 0 && i + 2 * len - 1 <= r; v /= 2) len *= 2;
                for (; i + len - 1 > r; v *= 2) len /= 2;
                best = Math.max(best, Math.max(most[v], end + pre[v]));
                end = Math.max(suf[v], end + sum[v]);
            }
            out.append(best).append('\n');
        }
        System.out.print(out);
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

**Main traps:**

- `best` first, then `end`.
- Go up only from a left child, and only if the parent fits into the range.
- Go down if the block sticks out.
- The empty group is 0; sums are `long`.

**What to say in one breath:** "One walk with Kadane's algorithm carries the best group that ends here and the best so far. To jump over a block I need its sum, best prefix, best suffix and best piece. A segment tree has these for all block sizes. A query goes from left to right and takes the largest block that fits, at most about 2 log n. Since the array is static, results around fixed borders would even give O(1) per query."
