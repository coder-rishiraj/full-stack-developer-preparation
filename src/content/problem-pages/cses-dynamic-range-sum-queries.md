---
problemId: cses-dynamic-range-sum-queries
title: Dynamic Range Sum Queries
source: cses
sourceUrl: https://cses.fi/problemset/task/1648
difficulty: medium
patterns: [range-queries, fenwick-tree, prefix-sums, sqrt-decomposition]
relatedLessons: [a12-fenwick, a2-prefix-suffix, a12-segment-trees, a13-and-or-xor, a13-powers-of-two, a1-time-complexity]
companies: []
timeToSolve: 35
---

## 1. Problem restatement

You get an array of n integers and then q queries. There are two kinds. The query `1 k u` puts the value u at position k; the old value is gone. The query `2 a b` asks for the sum of all values from position a to position b, both included. Positions count from 1. Print the answer to each query of the second kind.

**Example 1** (the CSES example)

```text
Input                 Output
8 4
3 2 4 5 1 1 5 3
2 1 4                 14
2 5 6                 2
1 3 1
2 1 4                 11
```

The positions 1 to 4 hold 3, 2, 4, 5, which is 14 together. The positions 5 and 6 hold 1 and 1. Then position 3 changes from 4 to 1. So the same range as at the start now gives 3 + 2 + 1 + 5 = 11.

**Example 2** (an extra example)

- Input: `5 5`, then the array `2 7 1 8 2`, then `2 2 5`, `1 5 9`, `2 2 5`, `1 2 3`, `2 1 5`
- Output: `18`, `25`, `23`
- Why: 7 + 1 + 8 + 2 = 18. With 9 at position 5 it is 7 + 1 + 8 + 9 = 25. With 3 at position 2 the whole array is 2 + 3 + 1 + 8 + 9 = 23.

**What the problem statement guarantees**

- 1 ≤ n, q ≤ 2 · 10^5.
- 1 ≤ x_i, u ≤ 10^9.
- 1 ≤ k ≤ n and 1 ≤ a ≤ b ≤ n, so no range is empty.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. Two slow solutions are easy to find. The interesting question is why each of them is slow, and what lies between them.

**How to practise**

1. Set a timer for 35 minutes and talk out loud.
2. Write the direct solution. Count its steps for n = q = 200,000.
3. Find a second solution in which a sum costs only one or two steps. What does a change cost there?
4. Look for something in between: a little work for a change, and a little work for a sum.
5. Test with both examples, with n = 1, and with values of 10^9.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Suppose you store the sums of some groups of neighbours. For a question, you want to use few groups. For a change, you want few groups to be affected. What goes wrong if all groups are very small? What goes wrong if they are very large?

> [!HINT] Hint 2: the kind of tool you need
> Use groups of many sizes: 1, 2, 4, 8, … values. Every number is a sum of different powers of two, for example 7 = 4 + 2 + 1. So the first 7 values can be split into groups of 4, 2 and 1. The tool that is built on this is called a Fenwick tree.

> [!HINT] Hint 3: almost the whole plan
> Keep an array `tree` with places 1 to n. Place i stores the sum of a group that ends at i. The length of the group is the largest power of two that divides i; in Java this is `i & -i`. To add up the first i values, take `tree[i]`, go to `i - (i & -i)`, and repeat until 0. To change a value at i by d, add d to `tree[i]`, go to `i + (i & -i)`, and repeat while you are inside the array. A range is the difference of two such sums. Remember that the query gives the new value, not the change.

**Check yourself before revealing the walkthrough**

- [ ] Example 1 gives 14, 2, 11
- [ ] Setting the same position twice works
- [ ] Three values of 10^9 give the sum 3000000000
- [ ] I can say which groups are touched by a change at position 5 of 8
- [ ] I can say how many steps a query takes for n = 200,000

## 3. Interview script: understand the problem (≈3 min)

**Me:** There are two kinds of queries, mixed: change one value, and sum up a range. "Update to u" means that the old value is replaced, not that u is added?

**Interviewer:** Replaced. Look at the example.

**Me:** Position 3 goes from 4 to 1, and the sum goes from 14 to 11. So that's a change of −3. I'll keep this in mind: the input gives me the new value, but for stored sums I need the difference.

**Interviewer:** Good. How would you do it if the array never changed?

**Me:** Then I'd store the sum of the first i values for every i. This is called a **prefix sum**. The range a to b is the prefix up to b minus the prefix up to a − 1. Let me see what a change does to it.

```text
position              1   2   3   4   5   6   7   8
value                 3   2   4   5   1   1   5   3
prefix sum            3   5   9  14  15  16  21  24

position 3 becomes 1  3   5   6  11  12  13  18  21
                              ^   ^   ^   ^   ^   ^     six repairs
```

**Me:** One value changed, but six prefix sums must be repaired. In the worst case that's all of them. So the question is cheap and the change is expensive. If I store nothing, it's the other way round.

**Interviewer:** Do you know the mixture of the queries?

**Me:** No. All 200,000 could be questions, or half and half. So I need both to be cheap.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| n, q ≤ 2 · 10^5 | n · q = 4 · 10^10 is too much. Each query may cost a few hundred steps at the most, better a few dozen. |
| x_i, u ≤ 10^9 | A sum can reach 2 · 10^5 · 10^9 = 2 · 10^14. That needs `long`. |
| 1 ≤ a ≤ b ≤ n | No empty range and no swapped ends. |
| Time limit 1 s | There are up to 800,002 numbers to read, so fast input matters. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| "Update to u" replaces the value | I must know the current value, to compute the difference u − old. |
| Changes and questions come in any mixture | Neither of them may be slow. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| A question sees all changes before it, and none after it | The example shows it. I handle the queries in the given order. |
| There may be no question at all | Then the program prints nothing. |
| The new value may be equal to the old one | The difference is 0, and nothing changes. |

### Edge cases I will keep in mind

- One value, asked before and after a change.
- A range that starts at position 1.
- The same position changed twice.
- A new value that is equal to the old one.
- Sums above the limit of `int`.
- Only changes and no question.

## 4. Think out loud: from first idea to best solution

> "Without any stored sums, a change is one step and a question is n steps. With all prefix sums, a question is one step and a change is n steps. Sums of blocks are in between: a change touches one block, and a question uses about √n blocks. To get better, I need blocks of different sizes, so that a question can take large ones and a change touches only a few of them."

### Approach 1: Walk over the range (too slow)

#### What I say out loud

> "I keep the plain array. A change writes one value. For a question I walk from a to b and add up."

#### Intuition

This is what I would do on paper. It stores nothing extra, so nothing has to be repaired.

#### Algorithm

1. Read the array into places 1 to n.
2. For `1 k u`: write u to place k.
3. For `2 a b`: add up the places a to b.

#### Why it is correct

The array always holds the current values, since every change is written at once. The loop visits each place of the range once and no other place.

#### Dry run

Example 1.

| Query | Values that are added | Running sum | Output |
|---|---|---|---|
| `2 1 4` | 3, 2, 4, 5 | 3, 5, 9, 14 | 14 |
| `2 5 6` | 1, 1 | 1, 2 | 2 |
| `1 3 1` | | | place 3 is now 1 |
| `2 1 4` | 3, 2, 1, 5 | 3, 5, 6, 11 | 11 |

Between the first and the last question only one value changed. Still, all four are read again.

#### Java code

```java title="Approach 1: walk over the range (only for small inputs)"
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
            int type = read(in), a = read(in), b = read(in);
            if (type == 1) x[a] = b;                        // place a gets the value b
            else out.append(walk(x, a, b)).append('\n');
        }
        System.out.print(out);
    }

    /** x[a] + ... + x[b]. */
    static long walk(int[] x, int a, int b) {
        long sum = 0;
        for (int i = a; i <= b; i++) sum += x[i];
        return sum;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

`StreamTokenizer` reads one number after another. It is much faster than `Scanner`. All answers go into one `StringBuilder`, because printing line by line is slow.

#### Time complexity

**O(n · q)** in the worst case. A change is O(1), a question is O(b − a + 1), which can be n. For 200,000 questions about the whole array that is 4 · 10^10 additions. At a rough 10^8 simple steps per second, this takes several minutes.

#### Space complexity

**O(1)** besides the array. The text to be printed needs O(q), here and in all other approaches.

#### The bridge to the next approach

> "The questions repeat the same additions. If I had the sum of the first i values for every i, a question would be one subtraction. I know this from arrays that never change. Let me see how bad the changes are."

### Approach 2: Prefix sums, repaired after each change (too slow)

#### What I say out loud

> "`sum[i]` is the sum of the first i values. A question is `sum[b] - sum[a - 1]`. If the value at k grows by d, then every prefix that contains k grows by d. These are the prefixes k to n. So I add d to all of them."

#### Intuition

This turns the costs around. The question is now two reads, and the change is a loop.

```text
              a - 1            b
places   1 ... | a ............. |  ... n
sum[b]   [-----------------------]
sum[a-1] [-----]
                [ what is left   ]      sum[b] - sum[a-1]
```

Notice that the part before a is in both sums, so it disappears. This is the trick from [[cses-static-range-sum-queries|Static Range Sum Queries]], and it stays the heart of the final solution too.

#### Algorithm

1. While reading, set `sum[i] = sum[i - 1] + x[i]`, with `sum[0] = 0`.
2. For `1 k u`: compute `change = u - x[k]`. Add it to `sum[k]`, …, `sum[n]`. Then store u in `x[k]`.
3. For `2 a b`: print `sum[b] - sum[a - 1]`.

#### Why it is correct

**Invariant:** before each query, `sum[i]` is the sum of the first i current values. It is true after reading. A change at k changes exactly the prefixes with i ≥ k, each by u minus the old value. That is what the loop does.

#### Dry run

Example 1. At the start, `sum` for the places 1 to 8 is `3 5 9 14 15 16 21 24`.

| Query | What happens | Output |
|---|---|---|
| `2 1 4` | `sum[4] - sum[0]` = 14 − 0 | 14 |
| `2 5 6` | `sum[6] - sum[4]` = 16 − 14 | 2 |
| `1 3 1` | change = 1 − 4 = −3; the places 3 to 8 become `6 11 12 13 18 21` | |
| `2 1 4` | `sum[4] - sum[0]` = 11 − 0 | 11 |

#### Java code

```java title="Approach 2: prefix sums, repaired after each change (only for small inputs)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), q = read(in);
        int[] x = new int[n + 1];                           // places 1..n
        long[] sum = new long[n + 1];                       // sum[i] = x[1] + ... + x[i]
        for (int i = 1; i <= n; i++) {
            x[i] = read(in);
            sum[i] = sum[i - 1] + x[i];
        }

        StringBuilder out = new StringBuilder();
        for (int k = 0; k < q; k++) {
            int type = read(in), a = read(in), b = read(in);
            if (type == 1) {
                repair(sum, a, b - x[a]);                   // the new value minus the old one
                x[a] = b;
            } else {
                out.append(sum[b] - sum[a - 1]).append('\n');
            }
        }
        System.out.print(out);
    }

    /** The value at this place has grown by change: correct every prefix sum that contains it. */
    static void repair(long[] sum, int place, long change) {
        for (int i = place; i < sum.length; i++) sum[i] += change;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n · q)** in the worst case. A question is O(1), but a change at place 1 corrects all n sums. 200,000 such changes are 4 · 10^10 steps. If the task has very few changes, this approach is good.

#### Space complexity

**O(n)**: one `long` array for the prefix sums.

#### The bridge to the next approach

> "A prefix sum is a very large group, and one value lies in up to n of them. A single value is a very small group, and a question needs up to n of them. I want something in the middle. So I cut the array into blocks. Each value then lies in only one block."

### Approach 3: Blocks of about √n values

#### What I say out loud

> "I cut the array into blocks of √n values, and store the sum of each block. A change corrects one value and one block sum. A question adds up whole blocks in the middle and single values at the two ends."

#### Intuition

This is called **square root decomposition**. For n = 200,000, a block has 447 values, and there are 448 blocks. With blocks of s values, a question needs at most about n / s blocks and 2s single values. Both parts are of the same order if s is about √n.

```text
position       1   2 | 3   4 | 5   6 | 7   8
value          3   2 | 4   5 | 1   1 | 5   3
block total      5   |   9   |   2   |   8

question 2 7       2     9       2     5         = 18
                   ^     ^       ^     ^
                value  block   block  value
```

Notice that the first block can't be used here, because position 1 is outside the range. The sum of a block is only useful if the whole block is inside.

#### Algorithm

1. Let `size` be √n, rounded down. With places counted from 0, place i belongs to block `i / size`.
2. For a change: add `u - x[i]` to the total of the block, and store u.
3. For a question: start at the left end. If a block starts here and ends inside the range, add its total and jump behind it. Otherwise add one value and go one step.

#### Why it is correct

Each block total is right after reading, and a change corrects the only block that contains the value. In a question, each step covers either one place or one block that lies inside the range, and the next step goes on right behind it. So every place of the range is counted once.

#### Dry run

Example 1, `size` = 2. The totals are `5 9 2 8`.

| Query | Steps | Running sum | Output |
|---|---|---|---|
| `2 1 4` | block 1 (5), block 2 (9) | 5, 14 | 14 |
| `2 5 6` | block 3 (2) | 2 | 2 |
| `1 3 1` | block 2: 9 − 3 = 6, place 3 becomes 1 | | |
| `2 1 4` | block 1 (5), block 2 (6) | 5, 11 | 11 |

And the question `2 2 7` from the picture, on the starting array: place 2 (2), block 2 (9), block 3 (2), place 7 (5). The running sum is 2, 11, 13, 18.

#### Java code

```java title="Approach 3: blocks of about √n values"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), q = read(in);
        int size = (int) Math.sqrt(n);                      // values per block
        int[] x = new int[n];                               // places from 0
        long[] total = new long[n / size + 1];              // total[b] = sum of block b
        for (int i = 0; i < n; i++) {
            x[i] = read(in);
            total[i / size] += x[i];
        }

        StringBuilder out = new StringBuilder();
        for (int k = 0; k < q; k++) {
            int type = read(in), a = read(in), b = read(in);
            if (type == 1) {
                int i = a - 1;
                total[i / size] += b - x[i];                // the new value minus the old one
                x[i] = b;
            } else {
                long sum = 0;
                int i = a - 1, r = b - 1;
                while (i <= r) {
                    if (i % size == 0 && i + size - 1 <= r) {   // a whole block lies in the range
                        sum += total[i / size];
                        i += size;
                    } else {
                        sum += x[i];
                        i++;
                    }
                }
                out.append(sum).append('\n');
            }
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

**O(n + q · √n).** A change is O(1). For n = 200,000, the longest walk of a question has 1,337 steps, for example for the range 2 to 199,808. With 200,000 such questions, that is 267,400,000 steps.

By the rough rule of 10^8 simple steps per second, that is too slow for one second. The steps are very simple, though. On my laptop the whole program took about 0.4 seconds for exactly this input (four runs with JDK 17, including the start of the JVM). So it may pass, but I would not promise it.

#### Space complexity

**O(√n)** besides the array: 448 totals.

#### The bridge to the next approach

> "A change costs one step and a question about a thousand. That's still not balanced. All my blocks have the same size. For a long range I'd like larger blocks, and for the ends smaller ones. So I need blocks of many sizes. But if I store too many blocks, a change has to correct too many.
>
> What do I really need? A range is the difference of two prefixes. So it's enough to build prefixes from blocks. A prefix of length 7 can be cut into 4 + 2 + 1, and a prefix of length 6 into 4 + 2. Each number is a sum of different powers of two, at most 18 of them here. Let me see which blocks appear if I cut every prefix this way."

### Approach 4: Fenwick tree (recommended)

#### What I say out loud

> "I cut each prefix into blocks whose lengths are powers of two, the largest first. It turns out that I need only one block for each place i: the one that ends at i. Its length is the lowest 1 bit of i. A prefix sum walks to the left over these blocks. A change walks to the right over all blocks that contain the place. Both take at most log n steps, so about 18."

#### Intuition

**Cut the prefixes.** I write the length in binary and take the parts from the largest to the smallest.

```text
prefix of length 4 = 100     1..4
prefix of length 5 = 101     1..4 | 5
prefix of length 6 = 110     1..4 | 5..6
prefix of length 7 = 111     1..4 | 5..6 | 7
prefix of length 8 = 1000    1..8
```

Look at the last block of each line: `1..4`, `5`, `5..6`, `7`, `1..8`. The last block of the prefix i ends at i. Its length is the smallest power of two in i. All the blocks before it make up a shorter prefix, and that one is cut in the same way. So I store one block per place, the last one. The structure is called a **[[a12-fenwick|Fenwick tree]]** or binary indexed tree.

**The lowest 1 bit.** The smallest power of two in i is the value of the last 1 in its binary form. Java computes it with `i & -i`. To get −i, the computer flips all bits of i and adds 1. For 12 it looks like this:

```text
 12        =  0000 1100
 flipped   =  1111 0011
 plus 1    =  1111 0100     this is -12
 12 & -12  =  0000 0100     = 4
```

The zeros behind the last 1 become ones, and adding 1 turns them back to zeros and restores the last 1. All bits before it stay flipped. The operator `&` keeps only the bits that are 1 in both numbers, and that is only the last 1. (More on this in [[a13-and-or-xor|AND, OR, XOR]].)

**The blocks for Example 1:**

```text
place      1     2     3     4     5     6     7     8
value      3     2     4     5     1     1     5     3

cell 1   [-3]
cell 2   [-------5]
cell 3               [-4]
cell 4   [------------------14]
cell 5                           [-1]
cell 6                           [-------2]
cell 7                                       [-5]
cell 8   [------------------------------------------24]
```

Each bracket shows which values the cell covers, and the number is their sum. Notice two things.

- **Reading a prefix:** for the first 7 values, start at cell 7. In front of its block, cell 6 ends. In front of that, cell 4 ends. The sum is 5 + 2 + 14 = 21.
- **Changing a value:** put a finger on place 5 and go down the picture. The brackets that contain it are those of the cells 5, 6 and 8. Only these three must be corrected.

**How to find these cells without a picture.** For reading, the block of cell i has the length `i & -i`, so the next block to the left ends at `i - (i & -i)`. For changing, the next larger block that contains block i ends at `i + (i & -i)`. The arrows below show this second rule for all cells.

```mermaid title="The way of a change: from cell i to cell i + (i & -i), for n = 8"
flowchart LR
    C1["cell 1: place 1"] --> C2["cell 2: places 1–2"]
    C2 --> C4["cell 4: places 1–4"]
    C3["cell 3: place 3"] --> C4
    C4 --> C8["cell 8: places 1–8"]
    C5["cell 5: place 5"] --> C6["cell 6: places 5–6"]
    C6 --> C8
    C7["cell 7: place 7"] --> C8
```

Notice that each arrow leads to a block that contains the whole block before it. A change at place 3 follows the arrows 3, 4, 8.

#### Algorithm

1. **Build.** Go through i = 1 to n. Add `x[i]` to `tree[i]`. Then `tree[i]` is complete, and I add it to the next larger block, `tree[i + (i & -i)]`, if that is inside the array.
2. **`1 k u`:** compute `change = u - x[k]`. For i = k, then `i + (i & -i)`, and so on, while i ≤ n: add `change` to `tree[i]`. Store u in `x[k]`.
3. **`prefix(p)`:** for i = p, then `i - (i & -i)`, and so on, while i > 0: add up `tree[i]`.
4. **`2 a b`:** print `prefix(b) - prefix(a - 1)`.

#### Why it is correct

Let low(i) be the lowest 1 bit of i. **Invariant:** `tree[i]` is the sum of the low(i) current values that end at place i, so of the places i − low(i) + 1 to i.

**The prefix sum uses each place once.** Cell i covers the last low(i) places of the prefix i. What is left is the prefix of length i − low(i), and there the loop goes on. So the blocks lie next to each other, without a gap and without an overlap. The loop ends, because each step removes one 1 bit from i.

**A change touches every block that contains k.** The blocks of cells before k end before k. So start at i = k, which contains k. Let j = i + low(i).

- *Block j contains all of block i.* Write i = m · 2^t with an odd m, so low(i) = 2^t. Then j = (m + 1) · 2^t. As m + 1 is even, low(j) is at least 2 · 2^t. So block j starts at place j − 2 · 2^t + 1 or earlier. This is place i − 2^t + 1, exactly where block i starts.
- *No cell between i and j is missed.* Such a cell is c = i + r with 0 < r < 2^t. Its last 1 bit is the last 1 bit of r, so low(c) ≤ r. Its block starts behind i, and so it can't contain k, which is at most i.

So the loop visits all blocks that contain k, and no others. All of them grow by the same `change`.

**The build is right.** The block of cell i consists of the value `x[i]` and the smaller blocks whose next larger block is i. For i = 8 these are the cells 4, 6 and 7. They all have smaller numbers, so they were complete and added before the loop comes to i.

**The 30-second version to say to the interviewer:**

> "Cell i stores the sum of a block that ends at i. Its length is the lowest 1 bit of i. For a prefix, I take cell i, remove the lowest bit, and go on. That's one block per 1 bit, and together they cover the prefix exactly. For a change, I add the lowest bit. This leads to the next larger block that contains the place, and everything in between is too short to reach it. Both walks have at most 18 steps for 200,000 values. A range is the difference of two prefixes."

#### Dry run

**Build, Example 1.** `tree[i]` before the step holds what smaller cells have added.

| i | `tree[i]` before | `x[i]` | `tree[i]` complete | Added to cell |
|---|---|---|---|---|
| 1 | 0 | 3 | 3 | 2, which is now 3 |
| 2 | 3 | 2 | 5 | 4, which is now 5 |
| 3 | 0 | 4 | 4 | 4, which is now 9 |
| 4 | 9 | 5 | 14 | 8, which is now 14 |
| 5 | 0 | 1 | 1 | 6, which is now 1 |
| 6 | 1 | 1 | 2 | 8, which is now 16 |
| 7 | 0 | 5 | 5 | 8, which is now 21 |
| 8 | 21 | 3 | 24 | 16, outside |

**The queries of Example 1:**

| Query | Cells visited | Output |
|---|---|---|
| `2 1 4` | `prefix(4)`: cell 4 (14). `prefix(0)`: none, 0 | 14 |
| `2 5 6` | `prefix(6)`: cell 6 (2), cell 4 (14) = 16. `prefix(4)`: cell 4 (14) | 2 |
| `1 3 1` | change −3: cell 3 becomes 1, cell 4 becomes 11, cell 8 becomes 21 | |
| `2 1 4` | `prefix(4)`: cell 4 (11). `prefix(0)`: none, 0 | 11 |

**Longer walks**, on the same starting array:

| Query | Cells visited | Output |
|---|---|---|
| `2 2 7` | `prefix(7)`: 7 (5), 6 (2), 4 (14) = 21. `prefix(1)`: 1 (3) | 18 |
| `2 1 7` | `prefix(7)` = 21 again, minus 0 | 21 |
| `1 5 9` | change +8: cell 5 becomes 9, cell 6 becomes 10, cell 8 becomes 32 | |
| `2 1 7` | `prefix(7)`: 7 (5), 6 (10), 4 (14) = 29 | 29 |
| `2 1 8` | `prefix(8)`: 8 (32) | 32 |

The change visited 5, 6 and 8. The question `2 1 7` visited 7, 6 and 4. They meet in cell 6, and that is how the change reaches the question.

#### Java code

```java title="Approach 4: Fenwick tree (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), q = read(in);
        int[] x = new int[n + 1];                           // places 1..n
        long[] tree = new long[n + 1];                      // tree[i] = sum of the i & -i values that end at place i
        for (int i = 1; i <= n; i++) {
            x[i] = read(in);
            tree[i] += x[i];                                // the smaller blocks inside are already added
            int up = i + (i & -i);                          // the next larger block that contains block i
            if (up <= n) tree[up] += tree[i];
        }

        StringBuilder out = new StringBuilder();
        for (int k = 0; k < q; k++) {
            int type = read(in), a = read(in), b = read(in);
            if (type == 1) {
                add(tree, a, b - x[a]);                     // the new value minus the old one
                x[a] = b;
            } else {
                out.append(prefix(tree, b) - prefix(tree, a - 1)).append('\n');
            }
        }
        System.out.print(out);
    }

    /** The value at this place has grown by change: correct every block that contains the place. */
    static void add(long[] tree, int place, long change) {
        for (int i = place; i < tree.length; i += i & -i) tree[i] += change;
    }

    /** x[1] + ... + x[place]. */
    static long prefix(long[] tree, int place) {
        long sum = 0;
        for (int i = place; i > 0; i -= i & -i) sum += tree[i];
        return sum;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n + q log n).** The build does a constant amount of work per place.

- `prefix(i)` takes one step for each 1 bit of i. For i ≤ 200,000 that is at most 17, reached for example at 196,607. The two prefixes of a range take at most 34 steps together.
- `add` moves the lowest 1 bit to a higher place in each step. For n = 200,000 it takes at most 18 steps, for the start at place 1.

So all queries together take fewer than 200,000 · 34 = 6.8 · 10^6 steps. That is far below the rough 10^8 per second.

#### Space complexity

**O(n)**: the array `tree` has n + 1 places of type `long`, about 1.6 MB. The current values need another 0.8 MB.

#### The bridge to the next approach

> "For sums this is what I'd hand in. It depends on one thing, though: I get a range by subtracting two prefixes. For a minimum there is nothing to subtract. If the question changes in this direction, I need a structure that puts the range together directly."

### Alternative: Segment tree

#### What I say out loud

> "I build a binary tree over the array. Each leaf is one value, and each inner node is the sum of its two children. A change corrects the nodes on the way from the leaf to the root. A range is put together from a few nodes that lie completely inside it."

#### Intuition

It is the block idea again, but with all sizes at once: blocks of 1, 2, 4, 8, … that lie next to each other. The lesson [[a12-segment-trees|Segment trees]] explains it in detail.

```text
node 1                        24
nodes 2, 3            14              10
nodes 4 to 7       5       9       2       8
nodes 8 to 15    3   2   4   5   1   1   5   3
place            1   2   3   4   5   6   7   8
```

Node v has the children 2v and 2v + 1, and the parent v / 2. Compare this with the Fenwick tree: its cells 1 to 8 hold 3, 5, 4, 14, 1, 2, 5, 24. These are the root and all *left* children. The right children are missing, because subtraction can replace them.

#### Algorithm

1. Take the smallest power of two that is at least n as the number of leaves. Unused leaves are 0.
2. Fill the inner nodes from the bottom up.
3. For a change: write the new value into the leaf. Go up and compute each parent again.
4. For a range: start with the leaves l and r. If l is a right child, its parent also covers a place outside. So add node l and move l one to the right. If r is a left child, do the same to the left. Then go up one level. Stop when l has passed r.

#### Why it is correct

Every node is the sum of its two children after each change, since all nodes above the changed leaf are computed again. In a question, the part that is still to be added is always the nodes from l to r on the current level. A node at the border is added by itself if its parent would stick out. After that, the rest consists of complete pairs of children, so I can replace the pairs by their parents.

#### Dry run

Example 1.

| Query | Nodes | Output |
|---|---|---|
| `2 1 4` | node 2 (14) | 14 |
| `2 5 6` | node 6 (2) | 2 |
| `1 3 1` | leaf 10 becomes 1, node 5 becomes 6, node 2 becomes 11, node 1 becomes 21 | |
| `2 1 4` | node 2 (11) | 11 |

The question `2 2 7` on the starting array takes four nodes: 9 (2), 14 (5), 5 (9) and 6 (2). The sum is 18.

#### Java code

```java title="Alternative: segment tree"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), q = read(in);
        int leaves = 1;
        while (leaves < n) leaves *= 2;                     // a power of two, so that all levels are full
        long[] node = new long[2 * leaves];                 // node[v] = node[2v] + node[2v + 1]
        for (int i = 0; i < n; i++) node[leaves + i] = read(in);
        for (int v = leaves - 1; v >= 1; v--) node[v] = node[2 * v] + node[2 * v + 1];

        StringBuilder out = new StringBuilder();
        for (int k = 0; k < q; k++) {
            int type = read(in), a = read(in), b = read(in);
            if (type == 1) {
                int v = leaves + a - 1;                     // the leaf of place a
                node[v] = b;
                for (v /= 2; v >= 1; v /= 2) node[v] = node[2 * v] + node[2 * v + 1];
            } else {
                out.append(rangeSum(node, leaves + a - 1, leaves + b - 1)).append('\n');
            }
        }
        System.out.print(out);
    }

    /** The sum of the leaves l..r. */
    static long rangeSum(long[] node, int l, int r) {
        long sum = 0;
        while (l <= r) {
            if (l % 2 == 1) sum += node[l++];               // a right child: its parent reaches too far left
            if (r % 2 == 0) sum += node[r--];               // a left child: its parent reaches too far right
            l /= 2;
            r /= 2;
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

**O(n + q log n).** For n = 200,000 there are 262,144 leaves and 19 levels. A change computes 18 nodes above the leaf. A question adds at most two nodes per level.

#### Space complexity

**O(n)**: 524,288 `long` values, about 4.2 MB. The number of nodes is less than 4n, since the number of leaves is less than 2n.

## 5. Comparison table

n = number of values, q = number of queries. No approach depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Walk over the range | O(sum of the range lengths + q) | O(n · q) | O(1) |
| 2. Prefix sums, repaired | O(n + q + places repaired) | O(n · q) | O(n) |
| 3. Blocks of √n values | O(n + q · √n) | O(n + q · √n) | O(√n) |
| 4. Fenwick tree | O(n + q log n) | O(n + q log n) | O(n) |
| Alternative: segment tree | O(n + q log n) | O(n + q log n) | O(n) |

The array of values and the output are not counted here.

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Walk over the range | Shortest code, change in one step | Up to 4 · 10^10 steps | If ranges are short or questions are rare |
| 2. Prefix sums, repaired | Question in two reads | A change can cost n steps | If changes are rare |
| 3. Blocks of √n values | Easy to explain; change in one step; works for minimums with a small addition | About a thousand steps for a long range | If there are far more changes than questions, or as a step on the way |
| 4. Fenwick tree | Two loops of one line, little memory | Needs subtraction, so no minimum | The answer in an interview |
| Alternative: segment tree | Works for minimum, maximum and more | More code, more memory | If the operation can't be undone |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 4. Name the two extremes in two sentences, walking and prefix sums. Then say that you want blocks of different sizes, and draw the picture of the eight cells.

**Is it optimal?** In the worst case a correct program has to read essentially all n values and all q queries, so O(n + q) is a lower bound. The Fenwick tree adds a factor of at most 34 small steps per query. For this problem there is nothing worth gaining below that.

**When another one is better in practice:** if the array never changes, take plain prefix sums. If the question is about the minimum, take a segment tree.

**Where to stop:** after Approach 4. Mention the segment tree in one sentence.

## 7. Interview script: code it and test it

### What I say while coding

> "I write the meaning of a cell as a comment first: `tree[i]` is the sum of the `i & -i` values that end at place i."

> "I count places from 1. Place 0 has no 1 bit, so its block would have the length 0. And the input counts from 1 anyway."

> "I keep the current values in `x`. The query gives me the new value, but the tree needs the difference."

> "The order matters: first compute `b - x[a]`, then overwrite `x[a]`."

> "The difference fits into an `int`, since both values are between 1 and 10^9. The sums don't, so the tree holds `long` values."

> "For the build I pass each finished cell on to the next larger block. n calls of `add` would be right too, with n log n steps."

### Testing out loud

**A normal case, Example 1:** `prefix(4)` is cell 4 with 14. For the range 5 to 6 I get 16 − 14 = 2. The change −3 goes to the cells 3, 4 and 8. Then cell 4 holds 11. It prints `14 2 11`. Correct.

**One value, `7`, with `2 1 1`, `1 1 4`, `2 1 1`:** cell 1 holds 7. `prefix(0)` is 0, as the loop doesn't start. The change is −3, and the next cell would be 2, outside. It prints `7` and `4`. Correct.

**A range that starts at position 1:** that was `2 1 4` in Example 1. `prefix(a - 1)` is `prefix(0)` = 0, without a special case.

**The same position changed twice, `5 5 5` with `1 2 9`, `1 2 1`, `2 1 3`, `2 2 2`:** the changes are +4 and then −8, because the current value is 9 by then. Cell 2 goes from 10 to 14 to 6. `prefix(3)` is 5 + 6 = 11, and the range 2 to 2 is 6 − 5 = 1. It prints `11` and `1`. Correct.

**A new value equal to the old one, `4 6` with `1 1 4` and `2 1 2`:** the change is 0. It prints `10`. Correct.

**Sums above `int`, three times 10^9:** cell 2 holds 2,000,000,000 and cell 3 holds 1,000,000,000. It prints `3000000000`. After `1 2 1` it prints `2000000001`. Correct.

**Only changes, `1 2` with `1 1 5`:** the cells become 5 and 7, and nothing is printed. Correct.

**Official tests:** the site stores one small CSES test for this problem, with n = 8 and 80 queries. All programs on this page pass it. As that is little, I also compared them with a plain loop on every range of small random arrays. Approaches 3 and 4 and the alternative also ran with n = q = 200,000 against a separate reference program.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | Replace, not add; sizes; mixture of queries |
| Two extremes | 4 min | Walk, prefix sums, and the cost of each |
| Blocks | 4 min | The idea of a balance, √n |
| Fenwick picture | 10 min | Cut prefixes into powers of two, draw 8 cells |
| Code | 8 min | Two loops, the difference, the build |
| Test | 5 min | Example, two changes at one place, large sums |
| Challenges and follow-ups | 9 min | Correctness of the change, minimums, ranges |
| Reserve | 2 min | |

**Where the time should go:** into the picture of the cells. The two loops can be read off from it.

**If you get stuck:**

1. Say what is slow in both extremes. The sentence "one value lies in too many sums" leads to blocks.
2. If you forget which loop adds and which one subtracts, draw the cells for n = 8. A prefix goes to the left, a change goes to the larger blocks on the right.
3. If the Fenwick tree doesn't come back to you, write the segment tree. It has the same O(log n). If that fails too, write the blocks of √n values. It is a correct solution that you can finish.

## 9. Interviewer challenges

### About the idea

#### How do you know that a change reaches all cells that contain the place?

**What they are testing:** whether you understand the loop or only remember it.

**How to reason:** compare the block of i with the block of i + low(i). Then look at the cells between them.

**What I say:** "Let the block of i have the length 4, for example i = 12, which covers 9 to 12. The next cell is 16. It covers 1 to 16, so everything that block 12 covers. The cells 13, 14 and 15 lie between them. Their blocks have at most the lengths 1, 2 and 1, so they begin after 12. They can't contain a place up to 12. It works like this for every i, because the cells between i and i + low(i) have lowest bits that are too small to reach back."

**Nuance:** the same argument shows that the visited blocks are nested. Each one contains the previous one.

#### Why don't you use a segment tree? It can do everything.

**What they are testing:** whether you choose a tool for a reason.

**How to reason:** list what the problem needs. Then compare code, memory and flexibility.

**What I say:** "This problem needs sums and changes of single values. For that, both have O(log n). The Fenwick tree has two short loops and n + 1 numbers. My segment tree has 524,288 nodes for n = 200,000. If you tell me that the next question is about minimums, I start with the segment tree."

**Nuance:** a Fenwick tree works for every operation that can be undone, for example XOR. For a minimum over any range, it doesn't.

#### Could you leave out the array with the current values?

**What they are testing:** whether you see what information the structure already holds.

**How to reason:** can the tree give back a single value?

**What I say:** "Yes. The current value at k is `prefix(k) - prefix(k - 1)`. That costs up to 34 more steps for each change and saves 0.8 MB. I keep the array, because it is simpler and faster."

**Nuance:** there is a shorter way to read one value. Start with `tree[k]` and subtract the cells k − 1, and so on, until you reach the start of the block. That is a nice detail, but not needed.

### About the costs

#### What is the exact number of steps for a query?

**What they are testing:** whether "log n" is more than a phrase for you.

**How to reason:** what happens to the binary form of i in one step?

**What I say:** "In a prefix sum, each step removes one 1 bit. So the number of steps is the number of 1 bits, at most 17 for places up to 200,000. In a change, each step moves the lowest 1 bit at least one place to the left. For place 1 it goes 1, 2, 4, … up to 131,072. That's 18 cells, and it is the maximum."

**Nuance:** on average it is less. Over all places up to 200,000 I counted about 8.7 steps for a prefix and 9.3 for a change.

## 10. Follow-up questions the interviewer might ask

**"What if the query adds u to the value instead of replacing it?"**
Then `change` is u, and the array of current values isn't needed. O(log n) per query, O(n) space.

**"What if a change adds u to a whole range, and a question asks for one value?"**
Store differences in the Fenwick tree. A range needs two single changes, and a value is a prefix sum. O(log n) per query and O(n) space. This is [[cses-range-update-queries|Range Update Queries]].

**"And changes of ranges with sums of ranges?"**
Two Fenwick trees can do it, or a segment tree with stored amounts for whole nodes. O(log n) per query, O(n) space. See [[cses-range-updates-and-sums|Range Updates and Sums]].

**"What if I ask for the minimum of a range?"**
A minimum can't be subtracted. Use the segment tree and replace `+` with `Math.min`, and 0 with a very large number for the unused leaves. O(log n) per query, O(n) space. See [[cses-dynamic-range-minimum-queries|Dynamic Range Minimum Queries]].

**"Now it's a grid with changes, and the sum of a rectangle."**
Use a Fenwick tree in both directions, with two nested loops. O(log² n) per query and O(n²) space for an n × n grid. See [[cses-forest-queries-ii|Forest Queries II]].

**"The values are 0 or 1. Find the position of the k-th one."**
Walk through the Fenwick tree from the largest power of two to the smallest. Take a block if it has fewer ones than you still need. O(log n) time, O(n) space. [[cses-list-removals|List Removals]] uses this.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Treating `tree[i]` as a prefix sum.** `tree[b] - tree[a - 1]` gives `14 -12 11` for Example 1 instead of 14, 2, 11 (verified). The first and the last answer are right by luck, because cell 4 covers the whole prefix.
- **Looking only at the cost of a question.** Prefix sums answer in one step, but they lose all of that with the first change at place 1.
- **Using it for minimums.** Two prefix minimums don't tell you the minimum of the range between them.
- **Thinking that any step size reaches the right cells.** The steps follow from the block lengths. With `i++` in `add`, the examples may still look right, as Example 1 does (verified), but each change costs O(n) steps, and cells that don't contain the place are changed too.

### Implementation mistakes

> [!MISTAKE] Adding the new value instead of the difference
> With `add(tree, a, b)`, Example 1 prints `14 2 15` instead of `14 2 11` (verified). The value 1 was added on top of the 4 that is still there.

- **Forgetting to store the new value.** Without `x[a] = b`, Example 1 is still right. For `5 5 5` with `1 2 9`, `1 2 1`, `2 1 3`, the program prints `15` instead of `11` (verified). Always test two changes at the same place.
- **`prefix(a)` instead of `prefix(a - 1)`.** Example 1 gives `11 1 8` (verified): the value at a is missing.
- **`int` sums.** Three values of 10^9 give `-1294967296` instead of 3000000000 (verified).
- **Counting places from 0.** `add` for place 0 never ends, because `0 & -0` is 0. My test had to be stopped after 5 seconds (verified).
- **Building with the wrong amount.** If the build passes on `x[i]` instead of the finished `tree[i]`, Example 1 gives `11 2 8` (verified).
- **In the block solution: not correcting the total.** Example 1 prints `14 2 14` (verified).

## 12. Pattern recognition

**The pattern:** keep sums of blocks whose lengths are powers of two. Then a prefix sum and a change of one value both cost O(log n).

**Signals in the problem statement:**

- Changes and questions are mixed.
- The question is a sum or a count over a range.
- A change touches one value.
- n and q are around 10^5, so √n per query is risky and n is impossible.

**Related problems in this list:**

- [[cses-static-range-sum-queries|Static Range Sum Queries]]: the same question without changes, so prefix sums are enough.
- [[cses-range-update-queries|Range Update Queries]]: the roles are swapped, ranges change and single values are asked.
- [[cses-forest-queries-ii|Forest Queries II]]: the same tree in two directions.
- [[cses-salary-queries|Salary Queries]]: counts how many values lie in a range of values.
- [[cses-sliding-window-inversions|Sliding Window Inversions]]: counts larger and smaller values in a moving window.
- [[cses-subtree-queries|Subtree Queries]]: turns a subtree into a range and then uses this solution.
- [[cses-dynamic-range-minimum-queries|Dynamic Range Minimum Queries]]: where subtraction fails and a segment tree is needed.

**Takeaway:** if questions are too slow with single values and changes are too slow with prefix sums, store blocks of all sizes in between.

## 13. 60-second revision card

**Key insight:** cut each prefix into blocks by the 1 bits of its length. Only one block per place is needed: the one that ends there, with the length of the lowest 1 bit.

**Invariant:** `tree[i]` is the sum of the `i & -i` current values that end at place i.

**Complexity:** O(n) to build, O(log n) per query, O(n) space.

**Code skeleton:**

```java title="Dynamic Range Sum Queries with a Fenwick tree"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), q = read(in);
        int[] x = new int[n + 1];
        long[] tree = new long[n + 1];
        for (int i = 1; i <= n; i++) {
            x[i] = read(in);
            add(tree, i, x[i]);                             // n log n, a little shorter than the linear build
        }
        StringBuilder out = new StringBuilder();
        while (q-- > 0) {
            int type = read(in), a = read(in), b = read(in);
            if (type == 1) {
                add(tree, a, b - x[a]);
                x[a] = b;
            } else {
                out.append(prefix(tree, b) - prefix(tree, a - 1)).append('\n');
            }
        }
        System.out.print(out);
    }

    static void add(long[] tree, int i, long change) {
        for (; i < tree.length; i += i & -i) tree[i] += change;
    }

    static long prefix(long[] tree, int i) {
        long sum = 0;
        for (; i > 0; i -= i & -i) sum += tree[i];
        return sum;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

**Main traps:**

- The query gives the new value; the tree needs new minus old.
- Store the new value after computing the difference.
- Places start at 1.
- `prefix(b) - prefix(a - 1)`, with `long`.

**What to say in one breath:** "Walking makes questions slow, prefix sums make changes slow. So I store sums of blocks. Cell i covers as many values as its lowest 1 bit says, ending at i. For a prefix I remove the lowest bit step by step, for a change I add it. Both take at most 18 steps here. A range is the difference of two prefixes, and a change is new minus old."
