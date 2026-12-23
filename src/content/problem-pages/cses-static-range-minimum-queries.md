---
problemId: cses-static-range-minimum-queries
title: Static Range Minimum Queries
source: cses
sourceUrl: https://cses.fi/problemset/task/1647
difficulty: medium
patterns: [range-queries, sparse-table, doubling]
relatedLessons: [a12-sparse-tables, a13-powers-of-two, a2-prefix-suffix, a12-segment-trees, a5-monotonic-stack, a1-time-complexity]
companies: []
timeToSolve: 30
---

## 1. Problem restatement

You get an array of n integers and then q questions. Each question names two positions a and b, with a ≤ b. Print the smallest value from position a to position b, both included. Positions count from 1. The array never changes.

**Example 1** (the CSES example)

```text
Input                 Output
8 4
3 2 4 5 1 1 5 3
2 4                   2
5 6                   1
1 8                   1
3 3                   4
```

The positions 2 to 4 hold 2, 4, 5, and the smallest is 2. The positions 5 and 6 both hold 1. The whole array has the minimum 1. The last question asks for one single value, the 4 at position 3.

**Example 2** (an extra example)

- Input: `5 3`, then the array `4 9 2 7 6`, then the questions `1 2`, `4 5`, `2 5`
- Output: `4`, `6`, `2`
- Why: min(4, 9) = 4, min(7, 6) = 6, and min(9, 2, 7, 6) = 2.

**What the problem statement guarantees**

- 1 ≤ n, q ≤ 2 · 10^5.
- 1 ≤ x_i ≤ 10^9.
- 1 ≤ a ≤ b ≤ n, so no range is empty.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. The slow solution takes two minutes. The interesting part is what you can prepare before the first question arrives.

**How to practise**

1. Set a timer for 30 minutes and talk out loud.
2. Write the direct solution. How many values does it read in the worst case, for n = q = 200,000?
3. If you know the fast solution for sums of ranges, try it with minimums. Find the exact step that fails.
4. Decide what to prepare, and compute how much memory it needs.
5. Test your program with both examples and with an array of one value.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> You know the minimum of the positions 1 to 4, and the minimum of the positions 3 to 6. Do you know the minimum of the positions 1 to 6? Is it a problem that 3 and 4 were looked at twice?

> [!HINT] Hint 2: the kind of tool you need
> You can't store the answer for every range, because there are too many. But you may store it for every start and only a few lengths. Which lengths let you cover every range with two stored pieces?

> [!HINT] Hint 3: almost the whole plan
> For every start, store the minimum of the next 1, 2, 4, 8, … values. A block of 8 is made of two blocks of 4, so each new length is quick to fill. For a question, take the largest power of two that fits into the range. Put one block of this length at the left end and one at the right end. They cover the range. The answer is the smaller of the two stored values.

**Check yourself before revealing the walkthrough**

- [ ] Example 1 gives 2, 1, 1, 4
- [ ] A question with a = b works
- [ ] An array with n = 1 works
- [ ] I can say why overlapping pieces do no harm here
- [ ] I know how many numbers I store for n = 200,000

## 3. Interview script: understand the problem (≈3 min)

**Me:** I get a fixed array and many questions about the minimum of a range. Do the values ever change between two questions?

**Interviewer:** No. That's what "static" means.

**Me:** Good, then I can prepare something once and use it for all questions. How large do n and q get?

**Interviewer:** Both up to 200,000. One second.

**Me:** So looking through each range is up to 4 · 10^10 steps. Too slow. For sums I know a trick: store the sum of the first i values for each i, and subtract two of them. Let me test whether this works for minimums. I use Example 1 and the range 3 to 4.

```text
position              1   2   3   4   5   6   7   8
value                 3   2   4   5   1   1   5   3
smallest so far       3   2   2   2   1   1   1   1

wanted: positions 3 to 4, the answer is 4
known:  first 4 values -> 2,  first 2 values -> 2
```

**Me:** From "2" and "2" I can't get 4. The small value at position 2 hides everything after it. A sum can be undone by subtracting, but a minimum can't be undone.

**Interviewer:** So what does work with a minimum?

**Me:** Joining. If I know the minimum of two pieces, I know the minimum of both together. So I want prepared pieces that I can join, instead of prefixes that I subtract.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| n, q ≤ 2 · 10^5 | n · q = 4 · 10^10 is too much. A question may cost a few hundred steps at the most, better a few. |
| x_i ≤ 10^9 | Every value and every answer fits in an `int`. |
| 1 ≤ a ≤ b ≤ n | A range has at least one value, so there is always an answer. |
| The array is static | A preparation is never outdated. |
| Time limit 1 s, 512 MB | About 128 million `int` values would fit. That's enough for n · 18, not for n². |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| No updates | I don't need a structure that can be repaired. |
| Both ends belong to the range | The length is b − a + 1, not b − a. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| Answers are printed one per line, in the order of the questions | The example shows it. It matters if I answer them in another order internally. |
| Equal values may occur | The example has two ones. I only need the value, not its position. |

### Edge cases I will keep in mind

- One value and one question about it.
- A range with a = b.
- All values equal.
- The whole array, with a length that is a power of two.
- A length that is not a power of two, with the minimum at the right end.
- The largest value, 10^9.

## 4. Think out loud: from first idea to best solution

> "I can scan each range. To save work, I prepare the minimum of whole blocks and jump over them. That leaves a few hundred steps per question. To get fewer, I need prepared pieces of many different sizes. Powers of two are enough, because two of them cover any range. They may overlap, and for a minimum that is harmless."

### Approach 1: Look through every range (too slow)

#### What I say out loud

> "For each question I start with the value at the left end, go to the right end, and keep the smallest value."

#### Intuition

It is what I would do with a finger on the paper. Nothing is remembered from one question to the next.

#### Algorithm

1. Read the array.
2. For each question, set `best` to the first value of the range. Compare it with all other values of the range.
3. Collect the answers and print them together.

#### Why it is correct

After looking at some values, `best` is the smallest of them. This is true for the first value, and `Math.min` keeps it true for each further one. At the end all values of the range were looked at, and no others.

#### Dry run

Example 1. The table shows `best` after each value.

| Question | Values | `best` after each value | Answer | Values read |
|---|---|---|---|---|
| 2 4 | 2, 4, 5 | 2, 2, 2 | 2 | 3 |
| 5 6 | 1, 1 | 1, 1 | 1 | 2 |
| 1 8 | 3, 2, 4, 5, 1, 1, 5, 3 | 3, 2, 2, 2, 1, 1, 1, 1 | 1 | 8 |
| 3 3 | 4 | 4 | 4 | 1 |

The first two questions looked at the positions 2, 3, 4, 5 and 6. The third question reads all of them again.

#### Java code

```java title="Approach 1: look through every range (only for small inputs)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), q = read(in);
        int[] x = new int[n];
        for (int i = 0; i < n; i++) x[i] = read(in);

        StringBuilder out = new StringBuilder();
        for (int k = 0; k < q; k++) {
            int l = read(in) - 1, r = read(in) - 1;         // places from 0
            out.append(scan(x, l, r)).append('\n');
        }
        System.out.print(out);
    }

    /** The smallest of x[l], ..., x[r]. */
    static int scan(int[] x, int l, int r) {
        int best = x[l];
        for (int i = l + 1; i <= r; i++) best = Math.min(best, x[i]);
        return best;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

`StreamTokenizer` reads the numbers one after another. It is much faster than `Scanner`, and there are up to 600,002 numbers. The answers go into one `StringBuilder`, because printing 200,000 lines one by one is slow.

#### Time complexity

**O(n · q)** in the worst case: every question can cover the whole array. That is 200,000 · 200,000 = 4 · 10^10 values. At a rough 10^8 simple steps per second, it takes several minutes. If all ranges are short, it is fast, but nobody promises that.

#### Space complexity

**O(n)** for the array. The answers to be printed need O(q) more.

#### The bridge to the next approach

> "Long ranges are the problem, and long ranges overlap a lot. The values in the middle are read again and again, always together. If I store the minimum of a whole group of neighbours, I can replace the group by one number. So I cut the array into blocks."

### Approach 2: Cut the array into blocks

#### What I say out loud

> "I cut the array into blocks of about √n values, and store the minimum of each block. A range consists of some whole blocks in the middle and some single values at both ends. For a whole block I read one stored number. For the ends I read the values."

#### Intuition

This is called **square root decomposition**. For n = 200,000, a block has 447 values, and there are 448 blocks, the last one shorter.

```text
position       1   2 | 3   4 | 5   6 | 7   8
value          3   2 | 4   5 | 1   1 | 5   3
block            2   |   4   |   1   |   3        stored minimums

question 2 7       2     4       1     5
                   ^     ^       ^     ^
                value  block   block  value       4 steps, not 6
```

Notice that the range starts in the middle of the first block. I can't use the 2 that is stored for this block without a check: the minimum could come from position 1, which is outside.

Why √n? Small blocks mean many blocks to jump over. Large blocks mean long ends to read. With blocks of s values, a question reads at most about n / s blocks and 2s single values. The two parts are of the same order if s is about √n.

#### Algorithm

1. Choose `size`, the root of n rounded down.
2. While reading the values, keep `low[b]`, the smallest value in block b. The value with index i (counted from 0) belongs to block `i / size`.
3. For a question, start with i at the left end. If a block starts at i and ends inside the range, use `low` and jump to the next block. Otherwise use the single value and go one step.

#### Why it is correct

Each step takes the minimum of either one value or one whole block that lies inside the range. The next step continues right behind it. So every value of the range is covered exactly once, and nothing outside is used. The minimum of the minimums of all pieces is the minimum of the range.

#### Dry run

Example 1 and the extra question `2 7`. The blocks have 2 values, with `low` = 2, 4, 1, 3.

| Question | Steps | `best` after each step | Answer |
|---|---|---|---|
| 2 4 | value 2, block 2 (4) | 2, 2 | 2 |
| 5 6 | block 3 (1) | 1 | 1 |
| 1 8 | block 1 (2), block 2 (4), block 3 (1), block 4 (3) | 2, 2, 1, 1 | 1 |
| 3 3 | value 4 | 4 | 4 |
| 2 7 | value 2, block 2 (4), block 3 (1), value 5 | 2, 2, 1, 1 | 1 |

Look at `3 3`: position 3 is the start of block 2, but this block ends at position 4, outside the range. So the program takes the single value.

#### Java code

```java title="Approach 2: cut the array into blocks"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.Arrays;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), q = read(in);
        int size = (int) Math.sqrt(n);                      // values per block
        int[] x = new int[n];
        int[] low = new int[n / size + 1];                  // low[b] = smallest value in block b
        Arrays.fill(low, Integer.MAX_VALUE);
        for (int i = 0; i < n; i++) {
            x[i] = read(in);
            low[i / size] = Math.min(low[i / size], x[i]);
        }

        StringBuilder out = new StringBuilder();
        for (int k = 0; k < q; k++) {
            int l = read(in) - 1, r = read(in) - 1;         // places from 0
            int best = Integer.MAX_VALUE;
            int i = l;
            while (i <= r) {
                if (i % size == 0 && i + size - 1 <= r) {   // a whole block lies in the range
                    best = Math.min(best, low[i / size]);
                    i += size;
                } else {
                    best = Math.min(best, x[i]);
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

The array `low` has `n / size + 1` places. If n is a multiple of `size`, the last place stays unused, with the value `Integer.MAX_VALUE`.

#### Time complexity

**O(n + q · √n).** A question reads fewer than 2 · size single values and at most n / size blocks. For n = 200,000 the worst range takes 1,337 steps: it starts one place behind the beginning of the first block and ends one place before the end of a block. With 200,000 such questions, that is 267,400,000 steps.

By the rough rule of 10^8 simple steps per second, this looks too slow for one second. The steps are very simple reads of neighbouring values, though. On my laptop the whole program took about 0.34 seconds for an input with 200,000 long ranges, measured once with JDK 17 from start to end. I would call it risky, not hopeless.

#### Space complexity

**O(√n)** besides the array: 448 numbers.

#### The bridge to the next approach

> "All my blocks have the same size, and they start at fixed places. That's why the ends don't fit. The other extreme would be to store the answer for every range. Then a question is one read, but for n = 200,000 there are 20,000,100,000 ranges. That's 80 GB of `int` values.
>
> Is there something in between? I want a block that starts exactly at my left end, so I need every start. But I don't need every length. For a minimum, two pieces may overlap. So if I have a block that covers at least half of the range, I put it once at the left end and once at the right end, and I'm done. With the lengths 1, 2, 4, 8, … there is always one that is at least half as long as the range and not longer than it."

### Approach 3: Sparse table with blocks of length 2^j (recommended)

#### What I say out loud

> "For every start i and every power of two, I store the minimum of the 2^j values from i on. For a question with the length L, I take the largest power of two that is at most L. Twice this power is more than L. So one block from the left end and one block up to the right end cover everything. I take the smaller of two stored numbers."

#### Intuition

First the question. The range 2 to 7 has 6 values. The largest power of two that fits is 4.

```text
position       1   2   3   4   5   6   7   8
value          3   2   4   5   1   1   5   3

range              [---------------------]        6 values
left block         [-------------]                2 to 5, minimum 1
right block                [-------------]        4 to 7, minimum 1
```

Notice the positions 4 and 5. They lie in both blocks. For a sum this would be a mistake, since they would be counted twice. For a minimum it is fine: looking at a value twice doesn't make it smaller. This property, min(x, x) = x, is called **idempotent**.

Now the preparation. A block of 4 consists of two blocks of 2, and a block of 8 of two blocks of 4. So I fill the short lengths first. Such a table is called a **[[a12-sparse-tables|sparse table]]**: "sparse" because it holds only a few of all possible ranges.

```mermaid title="Example 1: how the block of 8 values is built from smaller ones"
flowchart TD
    A["positions 1–8: 1"] --> B["1–4: 2"]
    A --> C["5–8: 1"]
    B --> D["1–2: 2"]
    B --> E["3–4: 4"]
    C --> F["5–6: 1"]
    C --> G["7–8: 3"]
```

Each box is the smaller one of its two children. The picture shows only the blocks that are needed for the top box. The table also has the blocks 2–3, 2–5, 3–6 and so on: one for every start at which the block still fits.

#### Algorithm

The program counts places from 0.

1. Row 0 of `low` is the array itself, since a block of 2^0 = 1 value is its own minimum.
2. For j = 1, 2, …, as long as 2^j ≤ n: for each start i, `low[j][i]` is the smaller one of `low[j - 1][i]` and `low[j - 1][i + half]`, where `half` is 2^(j − 1).
3. For a question from l to r: find the largest j with 2^j ≤ r − l + 1. The answer is the smaller one of `low[j][l]` and `low[j][r - 2^j + 1]`.

To find j, I look at the length in binary. Its highest 1 bit has the value 2^j. The length 6 is `110`: the highest bit is worth 4, so j = 2. `Integer.numberOfLeadingZeros` counts the zeros before this bit in the 32 bits of an `int`. For 6 there are 29, and 31 − 29 = 2. More about this is in [[a13-powers-of-two|Powers of two]].

#### Why it is correct

**The table.** Row 0 is right. If row j − 1 is right, then row j is right too: the 2^j values from i on are the 2^(j−1) values from i on, followed by the 2^(j−1) values from i + 2^(j−1) on. Together they are exactly the block, without a gap.

**The question.** Let L = r − l + 1 be the length and 2^j the chosen power.

- **Nothing outside is used:** 2^j ≤ L. So the left block, which starts at l, ends at r or earlier. The right block, which ends at r, starts at l or later.
- **Nothing is missed:** 2^j is the largest power that fits, so 2 · 2^j > L. If there were a gap between the blocks, the range would be longer than both together, that is, longer than 2 · 2^j. That's a contradiction.
- **The overlap does no harm:** the smaller one of the two block minimums is at most every value in the range, and it is itself one of these values. So it is the minimum of the range.

**The 30-second version to say to the interviewer:**

> "I store the minimum for each start and each length that is a power of two. Each block is made of two halves, so the table takes n log n steps. For a range I take the largest power of two that fits. It is more than half of the length. So one block at each end covers the range. The blocks may overlap, but a minimum doesn't care about seeing a value twice. So each question is two reads."

#### Dry run

Example 1. This is the table that the program builds. A dash means that the block would leave the array.

| Position of the start | 1 | 2 | 3 | 4 | 5 | 6 | 7 | 8 |
|---|---|---|---|---|---|---|---|---|
| j = 0, 1 value | 3 | 2 | 4 | 5 | 1 | 1 | 5 | 3 |
| j = 1, 2 values | 2 | 2 | 4 | 1 | 1 | 1 | 3 | – |
| j = 2, 4 values | 2 | 1 | 1 | 1 | 1 | – | – | – |
| j = 3, 8 values | 1 | – | – | – | – | – | – | – |

An example: the 1 in the row j = 2 at position 2 is min(2, 1), from the row above at the positions 2 and 4.

| Question | Length | j | Left block | Right block | Answer |
|---|---|---|---|---|---|
| 2 4 | 3 | 1 | 2–3: 2 | 3–4: 4 | 2 |
| 5 6 | 2 | 1 | 5–6: 1 | 5–6: 1 | 1 |
| 1 8 | 8 | 3 | 1–8: 1 | 1–8: 1 | 1 |
| 3 3 | 1 | 0 | 3–3: 4 | 3–3: 4 | 4 |
| 2 7 | 6 | 2 | 2–5: 1 | 4–7: 1 | 1 |

If the length is a power of two, both blocks are the same one. The program doesn't need a special case for it.

#### Java code

```java title="Approach 3: sparse table with blocks of length 2^j (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), q = read(in);
        int[][] low = new int[log(n) + 1][];                // low[j][i] = smallest of the 2^j values from place i on
        low[0] = new int[n];
        for (int i = 0; i < n; i++) low[0][i] = read(in);   // 2^0 = 1 value: the array itself
        for (int j = 1; j < low.length; j++) {
            int half = 1 << (j - 1);
            low[j] = new int[n - 2 * half + 1];             // only starts where 2^j values fit
            for (int i = 0; i < low[j].length; i++) {
                low[j][i] = Math.min(low[j - 1][i], low[j - 1][i + half]);
            }
        }

        StringBuilder out = new StringBuilder();
        for (int k = 0; k < q; k++) {
            int l = read(in) - 1, r = read(in) - 1;         // places from 0
            int j = log(r - l + 1);
            out.append(Math.min(low[j][l], low[j][r - (1 << j) + 1])).append('\n');
        }
        System.out.print(out);
    }

    /** The largest j with 2^j <= length: the place of the highest 1 bit. */
    static int log(int length) {
        return 31 - Integer.numberOfLeadingZeros(length);
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

`1 << j` is a 1 followed by j zeros in binary, which is 2^j.

#### Time complexity

**O(n log n + q).** The table has ⌊log₂ n⌋ + 1 rows, and each entry needs one comparison. For n = 200,000 there are 18 rows, because 2^17 = 131,072 fits and 2^18 = 262,144 doesn't. Together they have 3,337,875 entries. Each question reads two of them. So the whole work is about four million simple steps, far below one second. Reading the input takes longer than that.

#### Space complexity

**O(n log n)** for the table. 3,337,875 `int` values are about 13.4 MB, and 512 MB are allowed. Row j has only the n − 2^j + 1 places where a block fits.

#### The bridge to the next approach

> "For this problem I'm done. The price is memory: 18 numbers for each value. If n were a hundred times larger, that would hurt. All questions are known before I have to answer the first one. So I could sort them in a clever way and need only O(n + q) memory."

### Alternative: Answer the questions sorted by their right end

#### What I say out loud

> "I go through the array from left to right. When I'm at position r, I answer all questions that end at r. For these I need the minimum from some a up to here. I keep only the positions that can still be such a minimum. A value that has a smaller or equal value to its right can never be the answer again."

#### Intuition

Answering all questions together, in an order that I choose, is called working **offline**.

Suppose I am at r. Which positions can be the minimum of a range that ends at r or later? If a later value is smaller or equal, then every such range which contains the old value also contains the later one. So I may forget the old one. What is left are values that grow from left to right. This is a **[[a5-monotonic-stack|monotonic stack]]**.

```text
r = 4, array so far:   3   2   4   5

stack:    position     2   3   4
          value        2   4   5       3 is gone: the 2 came later

question 2 4: first position >= 2 is 2, value 2
question 3 4: first position >= 3 is 3, value 4
```

Notice how to read it: the answer is the first position on the stack that is not left of a. All positions between a and it were removed because of a smaller or equal value.

#### Algorithm

1. Read all questions. For each right end r, make a list of the questions that end there.
2. For r from 1 to n: remove positions from the top of the stack as long as their value is at least `x[r]`. Then put r on top.
3. For each question that ends at r: find the first position on the stack that is ≥ a with a binary search. Store its value as the answer.
4. Print all answers in the original order.

#### Why it is correct

**Invariant:** after step 2, the stack holds exactly the positions i ≤ r for which all values between i + 1 and r are larger than `x[i]`.

Take a question from a to r, and let i be the last position of the minimum in this range. All values after i are larger, so i is on the stack. Could another stack position lie between a and i? Its value would have to be smaller than all later ones, so also smaller than `x[i]`. But `x[i]` is the minimum of the range. So i is the first position ≥ a on the stack.

The positions on the stack grow from bottom to top, which is what the binary search needs. Position r itself is always on it, so there is always a result.

#### Dry run

Example 1. The stack is written as position:value.

| r | Removed | Stack after | Question answered |
|---|---|---|---|
| 1 | | 1:3 | |
| 2 | 1 | 2:2 | |
| 3 | | 2:2, 3:4 | `3 3`: position 3, answer 4 |
| 4 | | 2:2, 3:4, 4:5 | `2 4`: position 2, answer 2 |
| 5 | 4, 3, 2 | 5:1 | |
| 6 | 5 | 6:1 | `5 6`: position 6, answer 1 |
| 7 | | 6:1, 7:5 | |
| 8 | 7 | 6:1, 8:3 | `1 8`: position 6, answer 1 |

The answers come out in the order 4, 2, 1, 1. The program stores them by the number of the question and prints `2`, `1`, `1`, `4`.

#### Java code

```java title="Alternative: answer the questions sorted by their right end"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), q = read(in);
        int[] x = new int[n + 1];
        for (int i = 1; i <= n; i++) x[i] = read(in);
        int[] left = new int[q + 1], next = new int[q + 1]; // next[k] = another question with the same right end
        int[] first = new int[n + 1];                       // first[r] = a question that ends at r, 0 = none
        for (int k = 1; k <= q; k++) {
            left[k] = read(in);
            int r = read(in);
            next[k] = first[r];
            first[r] = k;
        }

        int[] answer = new int[q + 1];
        int[] stack = new int[n];                           // places whose values grow from bottom to top
        int size = 0;
        for (int r = 1; r <= n; r++) {
            while (size > 0 && x[stack[size - 1]] >= x[r]) size--;
            stack[size++] = r;
            for (int k = first[r]; k != 0; k = next[k]) {
                int lo = 0, hi = size - 1;                  // find the first place that is >= left[k]
                while (lo < hi) {
                    int mid = (lo + hi) / 2;
                    if (stack[mid] >= left[k]) hi = mid;
                    else lo = mid + 1;
                }
                answer[k] = x[stack[lo]];
            }
        }

        StringBuilder out = new StringBuilder();
        for (int k = 1; k <= q; k++) out.append(answer[k]).append('\n');
        System.out.print(out);
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n + q log n).** Each position is put on the stack once and removed at most once, so all rounds of the `while` loop together are at most n. Each question needs one binary search with at most about 18 steps.

#### Space complexity

**O(n + q)**: six arrays with n or q places, about 4.8 MB in total for the largest input. That is less than the table of Approach 3, but all questions must be known in advance.

## 5. Comparison table

n = number of values, q = number of questions. No approach depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Look through every range | O(sum of the range lengths) | O(n · q) | O(1) |
| 2. Cut the array into blocks | O(n + q · √n) | O(n + q · √n) | O(√n) |
| 3. Sparse table | O(n log n + q) | O(n log n + q) | O(n log n) |
| Alternative: sorted by right end | O(n + q log n) | O(n + q log n) | O(n + q) |

The array itself (n values) and the output are not counted here.

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Look through every range | No preparation, very short | Up to 4 · 10^10 steps | If there are few questions or only short ranges |
| 2. Cut the array into blocks | Easy to explain, almost no memory; one value can be changed with O(√n) work | About a thousand steps for a long range | If memory is very tight, or as a step on the way |
| 3. Sparse table | Two reads per question, short code | Useless after a change of the array; 18 numbers per value | The answer in an interview |
| Alternative: sorted by right end | Linear memory | All questions must be known first; harder to explain | If n is so large that n log n numbers don't fit |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. Mention the scan in one sentence. Then say why the trick for sums fails, and go to blocks whose lengths are powers of two.

**Is it optimal?** For each question yes: O(1). The preparation takes O(n log n), and in the worst case at least the n values must be read. There are structures that need only O(n) preparation and still answer in O(1). They combine blocks of about log n values with a sparse table over the blocks. For n = 200,000 that saves nothing you would notice, since reading the input dominates.

**When another one is better in practice:** if values change, take a [[a12-segment-trees|segment tree]]. It needs O(log n) for a question and for a change. [[cses-dynamic-range-minimum-queries|Dynamic Range Minimum Queries]] asks for that.

**Where to stop:** after Approach 3. Mention the linear preparation as something that exists, but don't write it.

## 7. Interview script: code it and test it

### What I say while coding

> "`low[j][i]` is the smallest of the 2^j values that start at place i. I write this as a comment first."

> "The number of rows is log(n) + 1, since the longest block must fit into the array."

> "Row j has n − 2^j + 1 places. With exactly this size, I can't read a block that leaves the array without getting an exception."

> "The input counts from 1, my arrays count from 0. I subtract 1 right when I read, and nowhere else."

> "The right block has to end at r. It has 2^j values, so it starts at r − 2^j + 1."

> "I use `numberOfLeadingZeros` for the logarithm. `Math.log` works with rounded decimal numbers, and I don't want to think about rounding."

### Testing out loud

**A normal case, Example 1:** the question `2 4` becomes l = 1, r = 3, length 3, j = 1. The blocks start at the places 1 and 2, with the minimums 2 and 4. The answer is 2. All four answers are `2 1 1 4`. Correct.

**One value, `1 1`, `7`, `1 1`:** the table has one row. The length is 1, j = 0, and both reads give 7. It prints `7`. Correct.

**A range with a = b:** the question `3 3` in Example 1. Again j = 0, and it prints the value itself, `4`. Correct.

**All values equal, `5 5 5` with `1 3` and `2 3`:** for the length 3 the two blocks are 1–2 and 2–3. Both are 5. It prints `5` and `5`. Correct.

**The whole array with a length that is a power of two:** `1 8 9 2` with `1 4`. j = 2, both blocks are the whole array. It prints `1`. Correct.

**Minimum at the right end, length 3:** the same array with `2 4`. The left block holds 8 and 9, the right one 9 and 2. Only the right block sees the 2. It prints `2`. Correct.

**The largest value:** two times 10^9, question `1 2`. It prints `1000000000`. Nothing is added, so nothing can overflow.

**Official tests:** all programs on this page pass the 2 CSES tests stored with this site. They are small: every range of an array with 8 values, and every range of 1 to 31. So I also compared the programs with a plain loop on all ranges of 140 random arrays. The fast ones also ran with n = q = 200,000 against a segment tree.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | No updates, both ends included, sizes |
| Scan | 2 min | One sentence and the number of steps |
| Why prefixes fail | 4 min | A small value hides what comes after it |
| Blocks | 5 min | Joining works, fixed blocks don't fit the ends |
| Powers of two | 8 min | Two blocks cover the range, overlap is harmless |
| Code | 8 min | Table, logarithm, two reads |
| Test | 5 min | Lengths 1, 2, 3 and n = 1 |
| Challenges and follow-ups | 8 min | Sums, updates, memory |
| Reserve | 2 min | |

**Where the time should go:** into the picture with two overlapping blocks. After that, the program is almost dictated.

**If you get stuck:**

1. Say which operation works with minimums: joining two pieces. Then ask which pieces you would like to have.
2. If you can't choose the lengths, take a range of 6 and cover it with as few equal pieces as possible.
3. If the time gets short, write the solution with blocks of √n values. It is correct and a good base for the discussion.

## 9. Interviewer challenges

### About the idea

#### Your two blocks overlap. Why is that allowed? Would it work for sums?

**What they are testing:** whether you know which property of the minimum you use.

**How to reason:** take a value that lies in both blocks. How often does it go into the result, and does that change the result?

**What I say:** "A value in the overlap is compared twice. min(x, x) is x, so nothing changes. With a sum, it would be added twice. For the range 2 to 4 of the example, the blocks 2–3 and 3–4 have the sums 6 and 9. That gives 15, but the right sum is 11, because the 4 was counted twice. For sums I'd use prefix sums instead."

**Nuance:** maximum, greatest common divisor, bitwise AND and bitwise OR are idempotent too, so the same table works for them. XOR isn't. For it, prefixes work, as in [[cses-range-xor-queries|Range Xor Queries]].

#### What happens if the power of two is one too small?

**What they are testing:** whether you can prove that the two blocks cover the range.

**How to reason:** compare the length of both blocks together with the length of the range.

**What I say:** "Then there can be a gap in the middle. For the array 4 5 1 6 7 and the whole range, the length is 5. The right choice is 4. With 2, I'd look at 4 5 and 6 7, and miss the 1. I tried it, and it prints 4. It's a nasty mistake, because it's often right by luck. If the length is exactly a power of two, the two smaller blocks lie next to each other and cover everything."

**Nuance:** if the power is too large, a block leaves the range. Then the answer can be too small, or the program stops with an exception at the end of the array.

### About the costs

#### Is a table with n log n numbers not wasteful?

**What they are testing:** whether you can judge memory with real numbers.

**How to reason:** count the entries for the largest n, and compare with the limit and with other structures.

**What I say:** "It is 3.3 million `int` values, about 13 MB of 512 MB. So here it doesn't matter. A segment tree would need about 2n numbers, but around 17 levels per question. If n were 10^8, I'd not take the sparse table: 27 rows with 4 bytes each would be more than 10 GB."

**Nuance:** you can also combine the ideas: blocks of 16 values, a sparse table over the block minimums, and a short scan at both ends. That divides the memory by 16 and costs up to about 30 more reads per question.

#### Why did you store the rows by length and not by start?

**What they are testing:** whether you think about how memory is read.

**How to reason:** which entries does the loop that builds the table read one after another?

**What I say:** "`low[j]` is one array with all starts for one length. The inner loop runs over the starts, so it reads neighbouring places. The processor loads memory in larger pieces, so neighbours are cheap. With `low[i][j]` I'd have 200,000 tiny arrays, each with its own overhead, and every step would jump to another one."

**Nuance:** the result is the same. For small n the difference doesn't matter.

## 10. Follow-up questions the interviewer might ask

**"What if single values can change between the questions?"**
One change can affect about n entries of the sparse table, so rebuilding is too slow. Use a segment tree: O(log n) for a change and for a question, O(n) space. That is [[cses-dynamic-range-minimum-queries|Dynamic Range Minimum Queries]].

**"Return the position of the minimum instead of the value."**
Store positions in the table, and compare the values at these positions. For equal values, decide which position wins, for example the left one. O(n log n) preparation, O(1) per question, O(n log n) space.

**"All ranges have the same length k."**
Then the ranges form a window that slides over the array. A queue of candidates finds all minimums in O(n) time and O(k) space, see [[cses-sliding-window-minimum|Sliding Window Minimum]].

**"The questions arrive one by one, and I want the answer at once."**
Approach 3 does that. After the table is built, it doesn't matter when a question arrives. The alternative with the sorted questions no longer works, as it needs all of them first.

**"Now it is a grid, and you ask for the minimum of a rectangle."**
Use powers of two for the height and for the width. Four overlapping blocks, one in each corner, cover the rectangle. O(1) per question, and O(n · m · log n · log m) time and space for the table. For a grid of 1000 × 1000 that is about 100 million numbers, so check the memory first.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Subtracting prefix minimums.** From the smallest value of the first 4 and of the first 2 positions you can't tell the minimum of the positions 3 and 4.
- **Using the same table for sums.** For Example 1, a sum table with two overlapping blocks prints `15` instead of 11 for the range 2 to 4 (verified).
- **Avoiding the overlap by all means.** Splitting the range into separate powers of two is right, but it takes up to about log n pieces per question. For minimums that is wasted work.
- **Counting only the time.** The table for all ranges answers in one step, but it needs 80 GB.

### Implementation mistakes

> [!MISTAKE] Reading only the left block
> `low[j][l]` alone is right for all questions of both examples, so the examples don't show the mistake. For the array `5 3 1` and the question `1 3` it prints `3` instead of `1` (verified). Test a length that is not a power of two, with the minimum at the end.

- **Forgetting the + 1 in the right block.** `low[j][r - (1 << j)]` starts one place too early. Example 1 ends with an `ArrayIndexOutOfBoundsException` for index −1 at the third question (verified).
- **Filling each row up to n.** The block of the last starts leaves the array. For Example 1 the program stops with an exception for index 8 (verified).
- **In the block solution: jumping without a look at the end.** If you only check that a block starts at i, the array `5 6 4 1` and the question `3 3` give `1` instead of `4` (verified).
- **Starting with `best = 0`.** All values are at least 1, so every answer is 0 (verified). Start with a value of the range or with `Integer.MAX_VALUE`.
- **`Math.log` for j.** The result is a rounded decimal number. On my JVM it was right for all lengths up to 200,000, but the integer method needs no such test.
- **Reading with `Scanner`.** 600,000 numbers are too many for it in one second, or at least a risk that you don't need.

## 12. Pattern recognition

**The pattern:** prepare answers for all blocks whose length is a power of two, by doubling. Then put any range together from two of them.

**Signals in the problem statement:**

- "Static", or no word about changes.
- Very many questions about ranges.
- The operation can be joined, but not undone: minimum, maximum, greatest common divisor, AND, OR.
- n log n numbers fit into the memory.

**Related problems in this list:**

- [[cses-static-range-sum-queries|Static Range Sum Queries]]: the same input for sums, where subtracting prefixes works.
- [[cses-dynamic-range-minimum-queries|Dynamic Range Minimum Queries]]: values change, so a segment tree is needed.
- [[cses-sliding-window-minimum|Sliding Window Minimum]]: all ranges have the same length.
- [[cses-company-queries-i|Company Queries I]]: the same doubling, for steps up in a tree instead of blocks.
- [[cses-company-queries-ii|Company Queries II]]: shows how a common boss can be found with a range minimum.

**Takeaway:** if an operation doesn't mind seeing a value twice, two overlapping prepared blocks are enough for any range.

## 13. 60-second revision card

**Key insight:** the largest power of two that fits into a range covers more than half of it. So two such blocks, one at each end, cover the range, and for a minimum the overlap is harmless.

**Invariant:** `low[j][i]` is the smallest of the 2^j values from place i on. It is built from two halves of row j − 1.

**Complexity:** O(n log n) time and space for the table, O(1) per question.

**Code skeleton:**

```java title="Static Range Minimum Queries with a sparse table"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), q = read(in);
        int[][] low = new int[32 - Integer.numberOfLeadingZeros(n)][];
        low[0] = new int[n];
        for (int i = 0; i < n; i++) low[0][i] = read(in);
        for (int j = 1; j < low.length; j++) {
            low[j] = new int[n - (1 << j) + 1];
            for (int i = 0; i < low[j].length; i++) {
                low[j][i] = Math.min(low[j - 1][i], low[j - 1][i + (1 << (j - 1))]);
            }
        }
        StringBuilder out = new StringBuilder();
        while (q-- > 0) {
            int l = read(in) - 1, r = read(in) - 1;
            int j = 31 - Integer.numberOfLeadingZeros(r - l + 1);
            out.append(Math.min(low[j][l], low[j][r - (1 << j) + 1])).append('\n');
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

- The right block starts at r − 2^j + 1.
- Row j has n − 2^j + 1 starts.
- The length is r − l + 1.
- Never use overlapping blocks for sums.

**What to say in one breath:** "The array is static, so I prepare. I can't subtract minimums, but I can join them. For each start I store the minimum of 1, 2, 4, 8 and so on values, each made of two halves. For a range I take the largest power that fits, one block at the left end and one at the right end. They overlap, but that doesn't matter for a minimum. n log n to build, two reads per question."
