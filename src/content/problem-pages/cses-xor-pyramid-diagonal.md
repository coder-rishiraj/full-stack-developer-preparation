---
problemId: cses-xor-pyramid-diagonal
title: Xor Pyramid Diagonal
source: cses
sourceUrl: https://cses.fi/problemset/task/3194
difficulty: hard
patterns: [bit-manipulation, sum-over-subsets, divide-and-conquer, combinatorics]
relatedLessons: [a13-bitmasking, a13-xor-tricks, a13-powers-of-two, a11-bitmask-dp, a14-deriving-optimization]
companies: []
timeToSolve: 40
---

## 1. Problem restatement

You get n numbers, the bottom row of a pyramid. Each number above the bottom row is the XOR of the two numbers below it, the lower-left and the lower-right one. So every row is one number shorter than the row below, and the top row has one number.

Print the leftmost number of each row, from the bottom row to the top row. These are n numbers.

XOR compares two numbers bit by bit. The result has a 1 where the bits are different. For example, 6 XOR 2 is `110` XOR `010` = `100`, which is 4.

**Example 1** (the CSES example)

- Input: `8`, then `2 10 5 12 9 5 1 5`
- Output: `2 8 7 1 11 4 15 9`

The statement shows a picture. This is my own drawing for the example. The asked numbers are the left edge, read from the bottom to the top.

```text
                               [9]
                            [15]   6
                          [4]  11   13
                       [11]  15    4    9
                      [1]  10    5    1    8
                   [7]   6   12    9    8    0
                [8]  15    9    5   12    4    4
             [2]  10    5   12    9    5    1    5     the input
```

**Example 2** (an extra example)

- Input: `6`, then `6 2 7 1 4 3`
- Output: `6 4 1 2 2 3`
- Why: the rows above the input are `4 5 6 5 7`, `1 3 3 2`, `2 0 1`, `2 1` and `3`. The first numbers are 4, 1, 2, 2, 3.

**What the problem statement guarantees**

- 1 ≤ n ≤ 2 · 10^5.
- 1 ≤ a_i ≤ 10^9 for each number of the bottom row.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. If you have solved the version that asks only for the top, you can use what you learned there. But now there are n answers instead of one.

**How to practise**

1. Set a timer for 40 minutes and talk out loud.
2. Write the slow program, and count its steps for n = 200,000.
3. Use letters a, b, c, … for the bottom row. Write down which letters are left at the left edge of each row, for the first eight rows.
4. Compare the lists of the rows 0 to 3 with the lists of the rows 4 to 7. What do you notice?
5. Test with both examples, and with an n that is not a power of two.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Which bottom numbers are left in the row that is s steps above the bottom? Going up two rows, the middle number cancels. Going up four rows, three middle numbers cancel. Look for a rule in the binary form of s.

> [!HINT] Hint 2: the kind of tool you need
> The answer for row s is the XOR of all a[i] where i has a 1 only in positions where s has a 1. Such an i is called a submask of s. So the task is: for every s, combine the values of all its submasks. The answers of different rows share most of their work.

> [!HINT] Hint 3: almost the whole plan
> Go through the bit positions one after another. In the round for one position, look at all places that have a 1 there. Each of them takes the XOR with the place that is equal except for a 0 in this position. After the last round, the array holds the left edge, from the bottom to the top. No second array is needed.

**Check yourself before revealing the walkthrough**

- [ ] Example 1 gives `2 8 7 1 11 4 15 9`
- [ ] Example 2 (n = 6) gives `6 4 1 2 2 3`
- [ ] n = 1 prints the number itself
- [ ] n = 2 works without a special case
- [ ] n = 200,000 finishes within a second

## 3. Interview script: understand the problem (≈4 min)

**Me:** I print n numbers, one per row, and the first one is a[0] itself, from the bottom row?

**Interviewer:** Yes. From the bottom to the top.

**Me:** So let me give each row a number s: how many steps it is above the bottom. Row 0 is the input, and row n − 1 is the top. I draw the first rows with letters, to see which inputs are left at the left edge.

```text
s   s in binary   leftmost number of row s
0      000        a
1      001        a b
2      010        a   c
3      011        a b c d
4      100        a       e
5      101        a b     e f
6      110        a   c   e   g
7      111        a b c d e f g h
```

**Me:** Each line is the XOR of the letters. In row 2, b came from both sides, and b XOR b is 0. That's why there are gaps.

**Interviewer:** What do you see in this table?

**Me:** The lines 4 to 7 look like the lines 0 to 3, written twice: once with a to d, and once more with e to h. That's repeated work. If I compute line 7 from scratch, I do all the work of line 3 again.

**Interviewer:** Good observation. Keep it.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ n ≤ 2 · 10^5 | The pyramid has about 2 · 10^10 numbers. I can't build all rows in one second. |
| 1 ≤ a_i ≤ 10^9 | 10^9 is below 2^30, and XOR creates no higher bits. `int` is enough. |
| Time limit 1 s | n log n is about 3.6 million steps for n = 200,000. That's comfortable. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| The order is from the bottom row to the top row | The first printed number is a[0], the last one is the top. |
| All n numbers go on one line, with spaces | I collect them in one text and print once. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| n doesn't have to be a power of two | The statement allows any n. My rounds must not read outside the array. |
| The output may contain 0 and numbers above 10^9 | The limit of 10^9 holds for the input only. |

### Edge cases I will keep in mind

- One number: `7`.
- Two numbers: `6 3`.
- An n that is not a power of two: `1 2 4 8 16`.
- All numbers equal: `5 5 5 5`.
- Large values: `1000000000 1 1000000000`.
- The largest n, 200,000.

## 4. Think out loud: from first idea to best solution

> "Building all rows is n²/2 steps, although I need only one number per row. For one row, the rule from the top of the pyramid tells me which inputs are left: the submasks of the row number. If I walk through the submasks for each row, that's already much less. But the tables of the rows are copies of each other. So I combine two halves, and then I notice that all these combinations can be done bit by bit in one array."

Places and rows are counted from 0. So a[i] is the input, and row s lies s steps above the bottom.

### Approach 1: Build all rows (too slow)

#### What I say out loud

> "I keep one row, note its first number, and replace the row by the one above it."

#### Intuition

The next row needs only the current one. I can write it over the old row, from left to right: place i needs the old places i and i + 1, and place i + 1 is overwritten later.

#### Algorithm

1. Read the row.
2. For the sizes n, n − 1, …, 1: note `row[0]`. Then set `row[i] = row[i] ^ row[i + 1]` for all places of the shorter row.
3. Print the noted numbers.

#### Why it is correct

At the start of each round, the array holds the row of this size, exactly as the statement builds it. Its first number is noted before it changes. The first round has the bottom row, so the order is right.

#### Dry run

Example 2, `6 2 7 1 4 3`.

| size | Row at the start of the round | Noted |
|---|---|---|
| 6 | 6 2 7 1 4 3 | 6 |
| 5 | 4 5 6 5 7 | 4 |
| 4 | 1 3 3 2 | 1 |
| 3 | 2 0 1 | 2 |
| 2 | 2 1 | 2 |
| 1 | 3 | 3 |

It prints `6 4 1 2 2 3`.

#### Java code

```java title="Approach 1: build all rows (only for small n)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in);
        int[] row = new int[n];
        for (int i = 0; i < n; i++) row[i] = read(in);
        System.out.println(climb(row));
    }

    /** Builds every row in the same array and notes the first number of each. */
    static StringBuilder climb(int[] row) {
        StringBuilder out = new StringBuilder();
        for (int size = row.length; size >= 1; size--) {
            out.append(row[0]).append(' ');
            for (int i = 0; i + 1 < size; i++) row[i] ^= row[i + 1];
        }
        return out;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

`StreamTokenizer` reads the numbers fast, and the output is collected in one `StringBuilder`, because printing 200,000 numbers one by one is slow.

#### Time complexity

**O(n²).** There are n(n − 1)/2 XORs, which is 19,999,900,000 for n = 200,000. On my laptop the program needed about 16 seconds (one run, JDK 17).

#### Space complexity

**O(1)** besides the row. The text for the output needs O(n), here and in all other approaches.

#### The bridge to the next approach

> "I compute whole rows, but I need only their first numbers. In the table with letters, line s contains only some of the inputs. If I know which ones, I can compute each answer directly from the input. The rows 1, 3 and 7 use everything up to s. In binary they are 1, 11 and 111. And row 4 = 100 uses only a and e, so the places 000 and 100."

### Approach 2: For each row, walk through its submasks

#### What I say out loud

> "The leftmost number of row s is the XOR of all a[i] where every 1-bit of i is also a 1-bit of s. I walk through these i with the formula i = (i − 1) & s."

#### Intuition

**Which inputs are left?** Going up one row combines the places i and i + 1. Going up two rows gives a[i] ^ a[i + 2], because the middle number is there twice and cancels. Two jumps of 2 make a jump of 4, and again the middle cancels. So a jump over 2^t rows combines only the places i and i + 2^t.

To go up s rows, I split s into powers of two. For s = 5 these are 4 and 1. Starting at place 0, each jump gives a choice: stay, or add the power.

```text
s = 5 = 101         places   0      1      4      5
                    binary   000    001    100    101
```

These are the numbers that have a 1 only where 101 has a 1, the **submasks** of 101. The page [[cses-xor-pyramid-peak|Xor Pyramid Peak]] proves this rule step by step, and also what it says about Pascal's triangle.

**How to list the submasks.** Start with i = s. Subtract 1, and cut away all bits outside s with `&`:

```text
i = 101                                 5
i = (101 - 1) & 101 = 100 & 101 = 100   4
i = (100 - 1) & 101 = 011 & 101 = 001   1
i = (001 - 1) & 101 = 000 & 101 = 000   0     the last one
```

#### Algorithm

1. Read a.
2. For each row s from 0 to n − 1: start with i = s and `xor = 0`. Repeat: `xor ^= a[i]`; stop if i is 0; otherwise `i = (i - 1) & s`.
3. Print each `xor`.

#### Why it is correct

By the rule of the jumps, a[i] is in the answer for row s exactly once if i is a submask of s, and otherwise it cancels completely.

The walk misses no submask: i − 1 is the largest number below i. The step `& s` removes the bits that are not allowed. The result is the largest submask of s that is smaller than i. All places are at most s, so the program never reads outside the array.

#### Dry run

Example 2, `6 2 7 1 4 3`.

| s | Places i in the order of the walk | a[i] | `xor` step by step |
|---|---|---|---|
| 0 = 000 | 0 | 6 | 6 |
| 1 = 001 | 1, 0 | 2, 6 | 2, 4 |
| 2 = 010 | 2, 0 | 7, 6 | 7, 1 |
| 3 = 011 | 3, 2, 1, 0 | 1, 7, 2, 6 | 1, 6, 4, 2 |
| 4 = 100 | 4, 0 | 4, 6 | 4, 2 |
| 5 = 101 | 5, 4, 1, 0 | 3, 4, 2, 6 | 3, 7, 5, 3 |

The last value of each line is the answer: 6, 4, 1, 2, 2, 3.

#### Java code

```java title="Approach 2: walk through the submasks of each row"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in);
        int[] a = new int[n];
        for (int i = 0; i < n; i++) a[i] = read(in);

        StringBuilder out = new StringBuilder();
        for (int i = 0; i < n; i++) out.append(leftmost(a, i)).append(' ');
        System.out.println(out);
    }

    /** The leftmost number of the row that is s steps above the bottom. */
    static int leftmost(int[] a, int s) {
        int xor = 0;
        for (int i = s; ; i = (i - 1) & s) {                // all i whose 1-bits are 1-bits of s, falling
            xor ^= a[i];
            if (i == 0) return xor;
        }
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(3^B)**, where B is the number of bits of n − 1.

A number s with p ones has 2^p submasks. Add this up over all s with B bits: for each bit position there are three possibilities, namely 0 in both, 1 only in s, or 1 in both. That gives 3 · 3 · … · 3 = 3^B pairs. Because 3^B = (2^B)^1.585, this is about n^1.585.

For n = 200,000 I counted the steps with a program: 216,542,889. That is more than the rough 10^8 per second. But the steps are very short, and the program took about 0.27 seconds on my laptop. So for this limit it would probably pass. For an n ten times as large, it would do about 38 times the work.

#### Space complexity

**O(1)** besides the array and the output.

#### The bridge to the next approach

> "Row 7 has eight submasks: 0 to 3, and the same ones plus 4. The first four are exactly the submasks of row 3. So answer(7) is answer(3), combined with the same thing computed on the numbers from a[4] on. In the table of letters, the lower half was the upper half written twice. So let me compute the left edge for each half once, and combine the halves."

### Approach 3: Combine two halves

#### What I say out loud

> "I cut the array into two halves, where the size is a power of two. For each half I compute the left edge of its own small pyramid. The rows in the lower half of the big pyramid are already right. For a row in the upper half, I take the answer of the left half and the answer of the right half, and XOR them."

#### Intuition

Take a block of 2h numbers, where h is a power of two. A row s below h uses only the left half. A row h + r uses the submasks of h + r. These are the submasks i of r, and all h + i.

```text
row 1 of the left half    a b
row 1 of the right half           e f
row 5 of the whole block  a b     e f        5 = 4 + 1

edge(whole)[4 + r]  =  edge(left)[r]  ^  edge(right)[r]
```

There is also a picture for it: the place h + r of the left edge is reached by going up r rows first, and then making one jump over h rows. The jump combines the places 0 and h of row r. These are the leftmost numbers of the two small pyramids at height r.

```mermaid title="Example 2: which blocks are combined (size 8, places 6 and 7 do not exist)"
flowchart TD
    W["0 to 7: result 6 4 1 2 2 3"] --> L["0 to 3: 6 4 1 2"]
    W --> R["4 to 7: 4 7"]
    L --> LL["0 to 1: 6 4"]
    L --> LR["2 to 3: 7 6"]
    R --> RL["4 to 5: 4 7"]
    R --> RR["6 to 7: outside"]
```

Look at the box for the places 4 to 7. It holds 4 7. The whole result takes 6 4 from the left and combines it with 4 7: 6 ^ 4 = 2 and 4 ^ 7 = 3. These are the last two answers.

This technique is called **divide and conquer**: solve two halves, then combine them.

#### Algorithm

1. Let `size` be the smallest power of two that is at least n. Places from n on don't exist, and the program skips them.
2. `edge(from, size)`: if the size is 1, or the block starts outside the array, there is nothing to do.
3. Otherwise compute both halves with `edge`. Then, for each place i in the right half, set `a[i] ^= a[i - half]`.
4. Print the array.

#### Why it is correct

**Claim:** after `edge(from, size)`, the place from + s holds the leftmost number of row s of the pyramid on this block. For size 1 this is the number itself.

For a larger block, suppose that both halves are right. For s < half, row s starts with numbers of the left half only, so nothing has to change. For s = half + r with r < half, the submasks of s are the submasks of r, without and with the bit `half`. The ones without it give the left result at r. The ones with it are the same places in the right half, so they give the right result at r. The loop combines these two.

**Missing places:** an answer for s < n uses only places up to s, so it never needs a place from n on. That's why they can be skipped.

#### Dry run

Example 2, n = 6, `size` = 8. The table shows the loops that combine two halves, in the order in which they run.

| Block | Combined places | Array afterwards |
|---|---|---|
| 0 to 1 | 1 with 0 | 6 4 7 1 4 3 |
| 2 to 3 | 3 with 2 | 6 4 7 6 4 3 |
| 0 to 3 | 2 with 0, 3 with 1 | 6 4 1 2 4 3 |
| 4 to 5 | 5 with 4 | 6 4 1 2 4 7 |
| 4 to 7 | none, 6 and 7 are outside | 6 4 1 2 4 7 |
| 0 to 7 | 4 with 0, 5 with 1 | 6 4 1 2 2 3 |

It prints `6 4 1 2 2 3`.

#### Java code

```java title="Approach 3: combine two halves"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in);
        int[] a = new int[n];
        for (int i = 0; i < n; i++) a[i] = read(in);
        int size = 1;
        while (size < n) size *= 2;
        edge(a, 0, size);

        StringBuilder out = new StringBuilder();
        for (int i = 0; i < n; i++) out.append(a[i]).append(' ');
        System.out.println(out);
    }

    /**
     * Replaces a[from], ..., a[from + size - 1] by the left edge of the pyramid on these numbers.
     * size is a power of two. Places from a.length on do not exist and are skipped.
     */
    static void edge(int[] a, int from, int size) {
        if (size == 1 || from >= a.length) return;
        int half = size / 2;
        edge(a, from, half);
        edge(a, from + half, half);
        int end = Math.min(from + size, a.length);
        for (int i = from + half; i < end; i++) a[i] ^= a[i - half];
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n log n).** The blocks of one size lie next to each other, so all loops for one size together have at most n/2 steps, rounded up to the next power of two. There are 18 sizes above 1 for n = 200,000.

#### Space complexity

**O(log n)** for the calls that are open at the same time: at most 19 here. The array itself is changed in place.

#### The bridge to the next approach

> "What does this recursion do to the array? First it combines neighbours, places that differ by 1. Then places that differ by 2, then by 4. The blocks of one size don't touch each other. So I can do all blocks of size 2 first, then all of size 4, and so on. And the two places of a pair differ in exactly one bit. So I don't need recursion, only a loop over the bits."

### Approach 4: One bit after another, in place (recommended)

#### What I say out loud

> "For each bit position, I go over the array. Each place with a 1 at this position takes the XOR with its partner, the same place with a 0 there. After all positions, a[s] is the XOR over all submasks of s, and that's the leftmost number of row s."

#### Intuition

These are the three rounds for Example 2. An arrow goes from the place that is read to the place that changes.

```text
place           000   001   010   011   100   101
a                6     2     7     1     4     3

bit 1           000 -> 001   010 -> 011   100 -> 101
                 6     4     7     6     4     7

bit 2           000 -> 010   001 -> 011
                 6     4     1     2     4     7

bit 4           000 -> 100   001 -> 101
                 6     4     1     2     2     3      the left edge
```

Notice that in one round, a place either gives or receives, never both: it has a 0 or a 1 at this position. So no value is overwritten before it is read, and one array is enough.

The rows of this table have a meaning too. After the first round, place 101 holds a[4] ^ a[5]. That is the number at place 4 in the row above the bottom. Each round lets one more bit "be free".

The same technique with addition instead of XOR is called **sum over subsets**. [[cses-sos-bit-problem|SOS Bit Problem]] teaches it from the beginning.

#### Algorithm

1. Read a.
2. For `bit` = 1, 2, 4, … while `bit` < n: for every place i with this bit set, `a[i] ^= a[i ^ bit]`.
3. Print a[0], …, a[n − 1].

Here `i & bit` tests whether i has a 1 at this position. `i ^ bit` flips the bit, so it turns the 1 into a 0.

#### Why it is correct

**Invariant:** after the rounds for some bit positions, a[s] is the XOR of the input values at all places i that are equal to s outside these positions and a submask of s inside them.

- **Before the first round** no position is done. Only i = s fits, and a[s] is the input.
- **One round for a new position:** if s has a 0 there, i must have a 0 there too, and nothing changes. If s has a 1, then i may have a 1 or a 0. The places with a 1 are in the old a[s]. The places with a 0 are in the old value of the partner `s ^ bit`. No place is in both. So the XOR of the two is right.
- **The partner is still old:** it has a 0 at this position, so it doesn't change in this round.
- **After the last round** all bit positions that occur in the places 0 to n − 1 are done. a[s] is the XOR over all submasks of s. By the rule from Approach 2, that is the leftmost number of row s.

**Any n works.** The partner `i ^ bit` is smaller than i, so it is always inside the array.

**The 30-second version to say to the interviewer:**

> "The leftmost number of row s is the XOR of all inputs whose place is a submask of s, since a jump of 2^t rows combines only two places. So I need, for every s, the XOR over its submasks. I process one bit after another: each place with this bit takes the value of the place without it. Givers and receivers are different places, so I do it in one array. That's n log n steps, about 3.6 million tests for the largest input."

#### Dry run

Example 2. One line for each change, in the order of the program.

| `bit` | i | Partner | Change | Array after the round |
|---|---|---|---|---|
| 1 | 1 | 0 | 2 ^ 6 = 4 | |
| 1 | 3 | 2 | 1 ^ 7 = 6 | |
| 1 | 5 | 4 | 3 ^ 4 = 7 | 6 4 7 6 4 7 |
| 2 | 2 | 0 | 7 ^ 6 = 1 | |
| 2 | 3 | 1 | 6 ^ 4 = 2 | 6 4 1 2 4 7 |
| 4 | 4 | 0 | 4 ^ 6 = 2 | |
| 4 | 5 | 1 | 7 ^ 4 = 3 | 6 4 1 2 2 3 |

It prints `6 4 1 2 2 3`. That took 7 XORs.

#### Java code

```java title="Approach 4: one bit after another, in place (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in);
        int[] a = new int[n];
        for (int i = 0; i < n; i++) a[i] = read(in);
        for (int bit = 1; bit < n; bit *= 2) {
            for (int i = 0; i < n; i++) {
                if ((i & bit) != 0) a[i] ^= a[i ^ bit];     // the partner without this bit
            }
        }

        StringBuilder out = new StringBuilder();
        for (int i = 0; i < n; i++) out.append(a[i]).append(' ');
        System.out.println(out);
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n log n).** The outer loop runs once for each bit of n − 1, at most 18 times. The inner loop has n rounds. That is 3,600,000 rounds for n = 200,000, and 1,730,048 of them do an XOR. The whole program took about 0.07 seconds on my laptop, including the start of the JVM.

#### Space complexity

**O(1)** besides the array and the output text.

## 5. Comparison table

n is the number of values, and B is the number of bits of n − 1 (at most 18). No approach depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Build all rows | O(n²) | O(n²) | O(1) |
| 2. Submasks of each row | O(3^B), about n^1.585 | O(3^B) | O(1) |
| 3. Combine two halves | O(n log n) | O(n log n) | O(log n) for the calls |
| 4. One bit after another | O(n log n) | O(n log n) | O(1) |

The array and the text for the output are not counted.

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Build all rows | No idea needed | 2 · 10^10 steps | To test other programs |
| 2. Submasks of each row | One rule and a short walk; fast enough here | Grows faster than n log n | If only some rows are asked |
| 3. Combine two halves | The sharing is easy to see | Recursion, borders to check | If you see the two copies, but not the bits |
| 4. One bit after another | Four lines, no extra memory | You must explain why one array is enough | The answer in an interview |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 4. Draw the table with the letters a to h. From there you can explain the rule for one row, the repeated half, and the loop over the bits.

**Is it optimal?** All n numbers must be read and n numbers must be printed, so O(n) is a lower bound. I don't know a method with fewer than about n log n XORs, and I would not claim that none exists. For n = 200,000 the factor is 18.

**When another one is better in practice:** if somebody asks for a few single rows, Approach 2 answers one row s with 2^(number of ones in s) steps.

**Where to stop:** after Approach 4. Reading and printing cost more than the loops now.

## 7. Interview script: code it and test it

### What I say while coding

> "The outer loop goes over the bits, the inner loop over the places. This order is important. With the loops swapped, the partners are not in the right state."

> "The condition is `bit < n`. The largest place is n − 1, so higher bits never occur."

> "I read `a[i ^ bit]` only if the bit is set in i. Then the partner is smaller, so I never leave the array, whatever n is."

> "After the loops, place s holds the answer of row s, so I print from 0 to n − 1. That's already the order from the bottom to the top."

### Testing out loud

**A normal case, Example 2:** after bit 1 the array is `6 4 7 6 4 7`, after bit 2 it is `6 4 1 2 4 7`, and after bit 4 it is `6 4 1 2 2 3`. Correct.

**Example 1:** the rounds give `2 8 5 9 9 12 1 4`, then `2 8 7 1 9 12 8 8`, then `2 8 7 1 11 4 15 9`. Correct.

**One number, `7`:** 1 < 1 is false, so there is no round. It prints `7`. Correct.

**Two numbers, `6 3`:** one round, 3 ^ 6 = 5. It prints `6 5`. Correct.

**n is not a power of two, `1 2 4 8 16`:** bit 1 gives `1 3 4 12 16`, bit 2 gives `1 3 5 15 16`, bit 4 changes only place 4: 16 ^ 1 = 17. It prints `1 3 5 15 17`. Every input is one bit here, so I can read off which inputs are in each answer. Row 4 = `100` has only the first and the last. Correct.

**All equal, `5 5 5 5`:** bit 1 gives `5 0 5 0`, bit 2 gives `5 0 0 0`. It prints `5 0 0 0`. Correct: above the bottom row there are only zeros.

**Large values, `1000000000 1 1000000000`:** it prints `1000000000 1000000001 0`. Correct, and no value is too large for `int`.

**The largest input:** for n = 200,000 random numbers, all four programs print the same line.

**Official tests:** the site stores three small CSES tests with n = 5, 8 and 10. All programs on this page pass them. I also compared them with a separate pyramid program on random rows of every size up to 70, and checked large rows in single places with a different formula.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 4 min | Order of the output, table with letters |
| Slow way | 3 min | All rows, 2 · 10^10 steps |
| Rule for one row | 8 min | Jumps of 1, 2, 4 rows; submasks |
| Sharing | 9 min | Two halves, then one bit at a time |
| Code | 5 min | Two loops |
| Test | 5 min | n = 1, 5, 6, all equal |
| Challenges and follow-ups | 8 min | One array, order of the loops, the way back |
| Reserve | 3 min | |

**Where the time should go:** into the table of the first eight rows. Both ideas, the rule and the sharing, can be read from it.

**If you get stuck:**

1. Write the lines with letters for s = 0 to 7. The gaps lead to the rule, and the two equal halves lead to the fast solution.
2. If you have the rule but no fast way, write Approach 2. Count its steps honestly. It's a real solution.
3. If you're not sure that one array is enough, use two arrays, an old and a new one per round. Then ask which places really change.

## 9. Interviewer challenges

### About the idea

#### Why is one array enough? You read and write it in the same loop.

**What they are testing:** whether you checked for overwritten values, or hoped for the best.

**How to reason:** for one fixed bit, list who is read and who is written.

**What I say:** "In the round for one bit, I write only places that have a 1 there, and I read their partners, which have a 0 there. These are two separate groups. So whatever I read was not changed in this round. That's also why the order inside the round doesn't matter."

**Nuance:** Approach 1 also works in place, but for a different reason. There the order matters: it must go from left to right.

#### Does the order of the bits matter?

**What they are testing:** whether you understand the invariant.

**How to reason:** the invariant talks about a set of finished positions, not about an order.

**What I say:** "No. Each round frees one position. I could start with the highest bit. The result is the same, since every pair of input and answer is still decided bit by bit."

**Nuance:** what does matter is that one bit is finished for all places before the next bit starts.

#### What if I give you the left edge and ask for the bottom row?

**What they are testing:** whether you can read your own transformation backwards.

**How to reason:** each round changes a[i] to a[i] ^ partner. What happens if the same round runs again?

**What I say:** "XOR with the same number twice gives the old value. So each round undoes itself. And the order of the rounds doesn't matter. So I run the same program on the left edge, and I get the bottom row back. For Example 2, the input `6 4 1 2 2 3` gives `6 2 7 1 4 3`."

**Nuance:** you can also see it in the picture. In each small triangle, every number is the XOR of the other two. So the pyramid can be turned, with its left edge as the new bottom row.

### About the costs

#### You said that the walk through submasks passes as well. Why not hand it in?

**What they are testing:** whether you can judge a solution that is "good enough".

**How to reason:** compare the steps now, and the growth.

**What I say:** "For n = 200,000 it has about 217 million short steps, against 3.6 million. It ran in time on my laptop, but it depends on the machine. The loop over the bits is as short, and it leaves a large reserve. So there's no reason to take the risk."

**Nuance:** Approach 2 can start printing at once, and it answers a single row without computing the others.

## 10. Follow-up questions the interviewer might ask

**"What if I want only the top?"**
One loop with the test `(i & (n - 1)) == i`: O(n) time, O(1) space. See [[cses-xor-pyramid-peak|Xor Pyramid Peak]].

**"What about the right edge of the pyramid?"**
The pyramid is symmetric. Reverse the input, and run the same program. O(n log n) time, O(1) extra space.

**"I want one complete row in the middle."**
Go up with jumps of 1, 2, 4, … rows. O(n log n) time, O(n) space. See [[cses-xor-pyramid-row|Xor Pyramid Row]].

**"The upper number is the sum of the two lower ones, modulo a prime."**
Then the leftmost number of row s is the sum of C(s, i) · a[i]. With factorials this becomes a product of two polynomials, so FFT methods solve it in O(n log n) time and O(n) space, if the prime is larger than n. [[cses-signal-processing|Signal Processing]] shows how such products are computed.

**"The bottom row grows at its right end, and after each new number I ask for the new top."**
Store the numbers. When the number at place s arrives, the top of the pyramid of size s + 1 is the XOR over the submasks of s. This is exactly Approach 2, one row at a time: 2^(number of ones in s) steps per number, O(n) space.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Taking the first s + 1 numbers for row s.** This is right only if s + 1 is a power of two, so for s = 0, 1, 3, 7, …. In the other rows, some numbers cancel.
- **Solving each row on its own and stopping there.** The rule for one row is only half of the solution. Always ask what two rows have in common.
- **Assuming that n is a power of two.** Example 1 has n = 8, so it doesn't warn you. Test with n = 5 or 6.

### Implementation mistakes

> [!MISTAKE] Swapping the two loops
> With the places outside and the bits inside, Example 2 gives `6 4 1 4 2 5` instead of `6 4 1 2 2 3` (verified). Place 3 reads place 1 when place 1 is already finished for all bits, so some inputs are counted twice.

- **Combining every place with the place `bit` to the left.** The condition `i >= bit` instead of `(i & bit) != 0` gives `6 4 5 6 5 7` for Example 2 (verified).
- **Stopping one bit too early.** With `bit * 2 < n`, Example 2 gives `6 4 1 2 4 7` (verified): the last round is missing.
- **Printing from the top to the bottom.** Example 2 gives `3 2 2 1 4 6` (verified). The statement wants the bottom row first.
- **Adding instead of XOR.** `+=` gives `6 8 13 16 10 15` for Example 2 (verified).

## 12. Pattern recognition

**The pattern:** a value for every mask that combines the values of all its submasks. Free one bit after another, in one array.

**Signals in the problem statement:**

- For every index there is an answer that depends on many inputs.
- The set of inputs can be read from the binary form of the index.
- Tables for small sizes show copies of themselves.
- The operation doesn't care about the order.

**Related problems in this list:**

- [[cses-xor-pyramid-peak|Xor Pyramid Peak]]: the rule for one row, with its proof.
- [[cses-xor-pyramid-row|Xor Pyramid Row]]: a whole row instead of an edge.
- [[cses-sos-bit-problem|SOS Bit Problem]]: the same loops with addition, for subsets and supersets.
- [[cses-and-subset-count|And Subset Count]]: the loops forwards and backwards.
- [[nc-counting-bits|Counting Bits]]: a table in which each mask uses a smaller mask.

**Takeaway:** write the first eight answers with letters. If the second half is a copy of the first half with something added, there is a solution that handles one bit at a time.

## 13. 60-second revision card

**Key insight:** the leftmost number of row s is the XOR of a[i] over all submasks i of s. All these answers together are made by one round per bit.

**Invariant:** after some rounds, a[s] is the XOR over all places that are submasks of s in the finished positions and equal to s in the others.

**Complexity:** O(n log n) time, O(1) extra space.

**Code skeleton:**

```java title="Xor Pyramid Diagonal, one bit after another"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in);
        int[] a = new int[n];
        for (int i = 0; i < n; i++) a[i] = read(in);
        for (int bit = 1; bit < n; bit *= 2) {
            for (int i = 0; i < n; i++) if ((i & bit) != 0) a[i] ^= a[i ^ bit];
        }

        StringBuilder out = new StringBuilder();
        for (int i = 0; i < n; i++) out.append(a[i]).append(' ');
        System.out.println(out);
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

**Main traps:**

- Bits outside, places inside.
- Only places with the bit set are changed.
- `bit < n`, and n need not be a power of two.
- The output starts with the bottom row.

**What to say in one breath:** "A jump of 2^t rows combines only two places, because everything between cancels. So row s starts with the XOR of all inputs whose place is a submask of s. To get this for all rows, I go through the bits: each place with the bit takes the XOR with the place without it. Readers and writers are different places, so it works in one array, in n log n steps."
