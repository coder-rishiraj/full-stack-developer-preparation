---
problemId: cses-dynamic-range-minimum-queries
title: Dynamic Range Minimum Queries
source: cses
sourceUrl: https://cses.fi/problemset/task/1649
difficulty: medium
patterns: [range-queries, segment-tree, sparse-table, sqrt-decomposition]
relatedLessons: [a12-segment-trees, a12-sparse-tables, a12-fenwick, a7-min-heap, a1-recursion, a1-time-complexity]
companies: []
timeToSolve: 35
---

## 1. Problem restatement

You get an array of n integers and then q queries. There are two kinds. The query `1 k u` puts the value u at position k; the old value is gone. The query `2 a b` asks for the smallest value from position a to position b, both included. Positions count from 1. Print the answer to each query of the second kind.

**Example 1** (the CSES example)

```text
Input                 Output
8 4
3 2 4 5 1 1 5 3
2 1 4                 2
2 5 6                 1
1 2 3
2 1 4                 3
```

The positions 1 to 4 hold 3, 2, 4, 5, and the smallest is 2. The positions 5 and 6 both hold 1. Then position 2 changes from 2 to 3. So the first range now holds 3, 3, 4, 5, and its smallest value is 3.

**Example 2** (an extra example)

- Input: `5 5`, then the array `4 6 2 7 5`, then `2 2 5`, `1 3 9`, `2 2 5`, `1 1 1`, `2 1 5`
- Output: `2`, `5`, `1`
- Why: in 6, 2, 7, 5 the smallest value is 2. After position 3 becomes 9, the same range holds 6, 9, 7, 5. After position 1 becomes 1, the whole array has the minimum 1.

**What the problem statement guarantees**

- 1 ≤ n, q ≤ 2 · 10^5.
- 1 ≤ x_i, u ≤ 10^9.
- 1 ≤ k ≤ n and 1 ≤ a ≤ b ≤ n, so no range is empty.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. The direct solution takes a few minutes. The rest of the time belongs to one question: what can you store so that neither kind of query is slow?

**How to practise**

1. Set a timer for 35 minutes and talk out loud.
2. Write the direct solution. Count its steps for n = q = 200,000.
3. Suppose you know the minimums of some groups of neighbours. Which groups help a question? Which ones must be corrected after a change?
4. Ask yourself what is different when a value gets larger instead of smaller.
5. Test with both examples, with n = 1, and with a value that appears twice.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> If you know the minimum of the left half and the minimum of the right half, how many steps do you need for the minimum of the whole array? And if one value on the left changes, what do you still know about the right half?

> [!HINT] Hint 2: the kind of tool you need
> Pair up neighbours and store the minimum of each pair. Then pair up the pairs, and so on, until one number is left. Each value is then part of one group on each level, and there are only about 18 levels. This is a binary tree over the array, called a segment tree.

> [!HINT] Hint 3: almost the whole plan
> Use an array `node`. The root is node 1, and node v has the children 2v and 2v + 1. The values are in the leaves at the bottom. For a change, write the leaf and compute its parent again, then the parent's parent, up to the root. For a question, put one finger on the leaf of a and one on the leaf of b. If the left finger is on a right child, take this node and move the finger one to the right. If the right finger is on a left child, take this node and move the finger one to the left. Then both fingers go up one level. Stop when they have passed each other.

**Check yourself before revealing the walkthrough**

- [ ] Example 1 gives 2, 1, 3
- [ ] The minimum of a range can also go up after a change
- [ ] n = 1 works, and so does an n that is not a power of two
- [ ] I can name the groups that are combined for the range 2 to 7 of 8 values
- [ ] I can say how many groups must be corrected after one change

## 3. Interview script: understand the problem (≈3 min)

**Me:** Two kinds of queries, mixed: replace one value, and find the minimum of a range. The changes stay in place for all later queries?

**Interviewer:** Yes. Look at the example.

**Me:** Position 2 goes from 2 to 3, and the answer for 1 to 4 goes from 2 to 3. So the minimum went up. That's worth a second look. If a value gets smaller, I can compare it with the old minimum. If the smallest value gets larger, I need to know who comes next.

```text
position      1   2   3   4
before        3  [2]  4   5      minimum 2
after         3   3   4   5      minimum 3: found among the other values
```

**Interviewer:** Right. Do you know a solution for an array that never changes?

**Me:** A sparse table: it stores the minimum of every block whose length is a power of two. Two such blocks cover any range. But a value lies in many of these blocks, so I have to check what a change costs.

**Interviewer:** And you've probably seen this problem with sums.

**Me:** With sums, I'd take a prefix up to b and subtract the prefix before a. A minimum can't be subtracted. In this array, the first two values have the minimum 2, and the first four also have the minimum 2. From 2 and 2 I can't find out that the range 3 to 4 has the minimum 4. So I need groups that lie inside the range, and nothing outside of it.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| n, q ≤ 2 · 10^5 | n · q = 4 · 10^10 is too much. A query may cost a few hundred steps at the most, better a few dozen. |
| x_i, u ≤ 10^9 | A minimum is never larger than the values, so `int` is enough. `Integer.MAX_VALUE` is larger than every value and can stand for "nothing here". |
| 1 ≤ a ≤ b ≤ n | Every question has an answer. |
| Time limit 1 s | There are up to 800,002 numbers to read, so fast input matters. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| A change replaces the value and stays | Queries must be handled in the given order. |
| A value may become larger or smaller | It's not enough to compare the new value with stored minimums. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| Any mixture of the two kinds is possible | Neither of them may be slow. |
| There may be no question at all | Then the program prints nothing. |
| Equal values may appear | Raising one of two equal minimums must not change the answer. |

### Edge cases I will keep in mind

- One value, asked before and after a change.
- The smallest value gets larger.
- The minimum appears twice, and only one of them is raised.
- n is not a power of two, and a range ends at n.
- Values of 10^9.
- Only changes and no question.

## 4. Think out loud: from first idea to best solution

> "Storing nothing makes changes cheap and questions slow. Storing very many blocks makes questions cheap and changes slow. So the real design question is: which blocks do I store? I want few blocks around each value, but enough of them to build every range from a few."

### Approach 1: Walk over the range (too slow)

#### What I say out loud

> "I keep the plain array. A change writes one value. For a question I walk from a to b and remember the smallest value."

#### Intuition

This is the problem statement as a program. Nothing is stored besides the array, so nothing can be out of date.

#### Algorithm

1. Read the array into the places 1 to n.
2. For `1 k u`: write u to place k.
3. For `2 a b`: start with the value at a, and compare it with the places a + 1 to b.

#### Why it is correct

The array always holds the current values. The loop looks at every place of the range and at no other, and `best` is the smallest value seen so far.

#### Dry run

Example 1.

| Query | Values that are read | `best` after each | Output |
|---|---|---|---|
| `2 1 4` | 3, 2, 4, 5 | 3, 2, 2, 2 | 2 |
| `2 5 6` | 1, 1 | 1, 1 | 1 |
| `1 2 3` | | | place 2 is now 3 |
| `2 1 4` | 3, 3, 4, 5 | 3, 3, 3, 3 | 3 |

The places 3 and 4 have not changed. The last question compares them again anyway.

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
        int[] x = new int[n + 1];                           // positions 1..n
        for (int i = 1; i <= n; i++) x[i] = read(in);

        StringBuilder out = new StringBuilder();
        for (int j = 0; j < q; j++) {
            int type = read(in), a = read(in), b = read(in);
            if (type == 1) x[a] = b;                        // position a gets the value b
            else out.append(walk(x, a, b)).append('\n');
        }
        System.out.print(out);
    }

    /** The smallest of x[a], ..., x[b]. */
    static int walk(int[] x, int a, int b) {
        int best = x[a];
        for (int i = a + 1; i <= b; i++) best = Math.min(best, x[i]);
        return best;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

`StreamTokenizer` reads one number after another and is much faster than `Scanner`. All answers are collected in one `StringBuilder`, because printing line by line is slow.

#### Time complexity

**O(n · q)** in the worst case. A change is O(1). A question takes b − a + 1 steps, which can be n. With 200,000 questions about the whole array that is 4 · 10^10 steps. At a rough 10^8 simple steps per second, this takes several minutes.

#### Space complexity

**O(1)** besides the array. The text to be printed needs O(q), here and in all other approaches.

#### The bridge to the next approach

> "Questions compare the same neighbours again and again. For an array without changes I know the fix: store the minimums of blocks. Let me take this table and see what happens to it when a value changes."

### Approach 2: Sparse table, repaired after each change (too slow)

#### What I say out loud

> "I store the minimum of every block of length 1, 2, 4, 8, …, for every start. A question needs two of them. After a change at k, I compute all blocks again that contain k, from the short ones to the long ones."

#### Intuition

This table is called a **[[a12-sparse-tables|sparse table]]**. [[cses-static-range-minimum-queries|Static Range Minimum Queries]] explains it from the beginning. Two facts are enough here:

- A block of length 2^j consists of two halves of length 2^(j − 1), so its minimum is one comparison.
- For a range, take the largest 2^j that fits. One block starts at a, one ends at b. They may overlap, because a value that is compared twice doesn't change a minimum.

The problem is the other direction. Here are the blocks that contain position 2:

```text
position     1   2   3   4   5   6   7   8
length 1        [2]
length 2    [1...2]
length 2        [2...3]
length 4    [1...........4]
length 4        [2...........5]
length 8    [1...........................8]
```

Notice how the number of blocks grows with the length: a value in the middle of a large array lies in up to 2^j blocks of length 2^j.

#### Algorithm

1. Row 0 of the table is the array. Fill row j from row j − 1.
2. For `1 k u`: write row 0. Then for each j, compute the blocks again that start at k − 2^j + 1, …, k, as far as they exist.
3. For `2 a b`: find the largest 2^j ≤ b − a + 1. Print the smaller one of `min[j][a]` and `min[j][b - 2^j + 1]`.

#### Why it is correct

**Invariant:** before each query, every table entry is the minimum of its block. A block that starts at s contains k exactly if s ≤ k ≤ s + 2^j − 1. These are the starts that are repaired. The rows are repaired from short to long, so both halves are right when they are read. In a question, the two blocks lie inside the range and together cover it, since 2 · 2^j is larger than the length of the range.

#### Dry run

Example 1.

| Query | What happens | Output |
|---|---|---|
| `2 1 4` | length 4 fits: the block at 1 is used twice, 2 and 2 | 2 |
| `2 5 6` | length 2 fits: the block at 5 is used twice, 1 and 1 | 1 |
| `1 2 3` | length 2: start 1 goes 2 → 3, start 2 goes 2 → 3. Length 4: start 1 goes 2 → 3, start 2 stays 1. Length 8: start 1 stays 1 | |
| `2 1 4` | the block at 1 with length 4: 3 and 3 | 3 |

One change made five blocks out of date, already for n = 8. A question with an overlap is `2 2 7` on the starting array: the blocks 2 to 5 (minimum 1) and 4 to 7 (minimum 1).

#### Java code

```java title="Approach 2: sparse table, repaired after each change (only for small inputs)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), q = read(in);
        int levels = 32 - Integer.numberOfLeadingZeros(n);  // the largest block length is 2^(levels - 1) <= n
        int[][] min = new int[levels][n + 1];               // min[j][s] = smallest of the 2^j values from s on
        for (int i = 1; i <= n; i++) min[0][i] = read(in);
        for (int j = 1; j < levels; j++) repair(min, j, 1, n);

        StringBuilder out = new StringBuilder();
        for (int t = 0; t < q; t++) {
            int type = read(in), a = read(in), b = read(in);
            if (type == 1) {
                min[0][a] = b;
                for (int j = 1; j < levels; j++) repair(min, j, a - (1 << j) + 1, a);   // the blocks that contain a
            } else {
                int j = 31 - Integer.numberOfLeadingZeros(b - a + 1);                   // 2^j fits into the range
                out.append(Math.min(min[j][a], min[j][b - (1 << j) + 1])).append('\n');
            }
        }
        System.out.print(out);
    }

    /** Computes the blocks of length 2^j again that start at the positions from..to, as far as they exist. */
    static void repair(int[][] min, int j, int from, int to) {
        int n = min[0].length - 1, half = 1 << (j - 1);
        for (int s = Math.max(1, from); s <= to && s + 2 * half - 1 <= n; s++) {
            min[j][s] = Math.min(min[j - 1][s], min[j - 1][s + half]);
        }
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n log n + n · q)** in the worst case. A question is O(1). A change repairs up to 1 + 2 + 4 + … blocks. For n = 200,000 I counted up to 199,999 repaired blocks for one change, for example at position 131,072. With 200,000 changes that is about 4 · 10^10 steps.

#### Space complexity

**O(n log n)**: 18 rows with 200,001 `int` values, about 14 MB.

#### The bridge to the next approach

> "The questions are great, but each value lies in far too many blocks. So I go to the other extreme and cut the array into blocks that don't overlap. Then each value lies in only one block."

### Approach 3: Blocks of about √n values

#### What I say out loud

> "I cut the array into blocks of √n values and store the minimum of each block. A question uses the stored minimum for blocks that lie completely in the range, and single values at the ends. After a change I look through the whole block again, because the old minimum may be the value that has gone."

#### Intuition

This is **square root decomposition**. For n = 200,000, a block has 447 values, and there are 448 blocks.

```text
position       1   2 | 3   4 | 5   6 | 7   8
value          3   2 | 4   5 | 1   1 | 5   3
minimum          2   |   4   |   1   |   3

question 2 7       2     4       1     5         smallest: 1
                   ^     ^       ^     ^
                value  block   block  value
```

Notice the first block: its stored 2 can't be used for this question, because the block sticks out of the range. Here the value at position 2 gives the same number, but that is luck.

For sums, a change corrects the block with one addition. Here it can't. If the smallest value of a block is replaced by a larger one, the stored number doesn't tell me the second smallest.

#### Algorithm

1. Let `size` be √n, rounded down. With places counted from 0, place i belongs to block `i / size`.
2. For a change: write the value, then find the minimum of its block with a loop.
3. For a question: start at the left end. If a block starts here and ends inside the range, use its minimum and jump behind it. Otherwise use one value and go one step.

#### Why it is correct

After a change, only the block with the changed value can have a new minimum, and it is computed from the current values. In a question, each step covers one place or one whole block inside the range, and the next step continues right behind it. So every value of the range is considered, and no value outside.

#### Dry run

Example 1, `size` = 2. The block minimums are `2 4 1 3`.

| Query | Steps | `best` after each | Output |
|---|---|---|---|
| `2 1 4` | block 1 (2), block 2 (4) | 2, 2 | 2 |
| `2 5 6` | block 3 (1) | 1 | 1 |
| `1 2 3` | block 1 is read again: 3 and 3, minimum 3 | | |
| `2 1 4` | block 1 (3), block 2 (4) | 3, 3 | 3 |

The question `2 2 7` from the picture, on the starting array: position 2 (2), block 2 (4), block 3 (1), position 7 (5). `best` is 2, 2, 1, 1.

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
        int[] x = new int[n];                               // positions from 0
        for (int i = 0; i < n; i++) x[i] = read(in);
        int[] min = new int[(n - 1) / size + 1];            // min[c] = smallest value of block c
        for (int c = 0; c < min.length; c++) min[c] = blockMin(x, size, c);

        StringBuilder out = new StringBuilder();
        for (int j = 0; j < q; j++) {
            int type = read(in), a = read(in), b = read(in);
            if (type == 1) {
                x[a - 1] = b;
                int c = (a - 1) / size;
                min[c] = blockMin(x, size, c);              // look at the whole block again
            } else {
                int best = Integer.MAX_VALUE;
                int i = a - 1, r = b - 1;
                while (i <= r) {
                    if (i % size == 0 && i + size - 1 <= r) {   // a whole block lies in the range
                        best = Math.min(best, min[i / size]);
                        i += size;
                    } else {
                        best = Math.min(best, x[i]);
                        i++;
                    }
                }
                out.append(best).append('\n');
            }
        }
        System.out.print(out);
    }

    /** The smallest value of block c. */
    static int blockMin(int[] x, int size, int c) {
        int best = Integer.MAX_VALUE;
        for (int i = c * size; i < Math.min(x.length, (c + 1) * size); i++) best = Math.min(best, x[i]);
        return best;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n + q · √n).** A change reads one block, at most 447 values. The longest question for n = 200,000 takes 1,337 steps, for the range 2 to 199,808. With 200,000 such questions that is about 2.7 · 10^8 steps.

By the rough rule of 10^8 simple steps per second, that's too much for one second. The steps are very simple, though. For exactly this input, three runs on one laptop took 0.5 to 0.9 seconds, including the start of the JVM (JDK 17). That is too close to the limit to promise anything.

#### Space complexity

**O(√n)** besides the array: 448 minimums.

#### The bridge to the next approach

> "Now a value lies in one block, but a long range needs hundreds of blocks. In the sparse table, a range needs two blocks, but a value lies in thousands. What about the middle: blocks of all the lengths 1, 2, 4, 8, … as in the sparse table, but on each level they lie next to each other without overlap? Then each value lies in one block per level. That's about 18 blocks to correct. The open question is whether a range can still be built from only a few of them."

### Approach 4: Segment tree (recommended)

#### What I say out loud

> "I pair up the values and store the minimum of each pair. Then I pair up the pairs, and so on, until one number is left. That's a binary tree. A change corrects the nodes on the way from a leaf to the root. A question collects nodes from both ends of the range, at most two on each level."

#### Intuition

**The structure.** Each number in this tree is the minimum of the block below it. It is called a **[[a12-segment-trees|segment tree]]**, because each node stands for a segment, that is, a block of neighbours.

```mermaid title="The tree for Example 1. Each node covers a block of positions"
flowchart TD
    N1["node 1: positions 1–8, min 1"] --> N2["node 2: positions 1–4, min 2"]
    N1 --> N3["node 3: positions 5–8, min 1"]
    N2 --> N4["node 4: positions 1–2, min 2"]
    N2 --> N5["node 5: positions 3–4, min 4"]
    N3 --> N6["node 6: positions 5–6, min 1"]
    N3 --> N7["node 7: positions 7–8, min 3"]
```

Below the last row are the **leaves**: nodes without children, one for each value. The top node is the **root**.

**No pointers are needed.** The nodes are numbered row by row, from left to right. Then everything can be computed from the number:

```text
node 1                         1
nodes 2, 3             2               1
nodes 4 to 7       2       4       1       3
nodes 8 to 15    3   2   4   5   1   1   5   3
position         1   2   3   4   5   6   7   8
```

- The children of node v are 2v and 2v + 1. For example, node 5 has the children 10 and 11.
- The parent of node v is v / 2, without the remainder. For example, 11 / 2 is 5.
- A left child has an even number, a right child an odd one.
- With 8 leaves, position a is node 8 + a − 1.

A binary heap uses the same numbering ([[a7-min-heap|Min Heap]]).

**A change goes straight up.** Position 2 is leaf 9. Its ancestors are 4, 2 and 1. No other node contains position 2. Each of them is computed again from its two children. So a minimum that goes up is no problem: the other child knows its own minimum.

**A question collects nodes from both ends.** Take the range 2 to 7, so the leaves 9 to 14.

```text
level of the leaves   8  [9  10  11  12  13  14] 15
                          ^                   ^
             right child: take 9     left child: take 14

one level up              4  [5   6]  7
                              ^   ^
             right child: take 5     left child: take 6
```

Leaf 9 is a right child. Its parent 4 also covers position 1, which is outside. So node 4 is of no use, and I take the 2 in leaf 9 by itself. In the same way, the parent of leaf 14 also covers position 8, so I take leaf 14 by itself. The leaves 10 to 13 are left. These are two complete pairs, so I can replace them by their parents 5 and 6 and repeat the same argument one level higher.

Notice that only the ends of the range cause extra work. Everything between them is passed on in complete pairs.

#### Algorithm

1. **Leaves.** Take the smallest power of two that is at least n as the number of leaves. Then all levels are full. Put the values into the leaves, and a very large number into unused ones.
2. **Build.** Go from the last inner node down to node 1. Set each node to the smaller one of its children.
3. **`1 k u`:** write u into the leaf. Go to v / 2 again and again, and compute each node from its children, up to node 1.
4. **`2 a b`:** let l and r be the leaves of a and b. While l ≤ r:
   - If l is odd, use node l and move l one to the right.
   - If r is even, use node r and move r one to the left.
   - Go up: divide l and r by 2.

#### Why it is correct

**The tree stays right.** Invariant: before each query, every inner node is the minimum of its two children, and so of all leaves below it. The build creates this from the bottom up, and children have larger numbers than their parent, so they are ready first. After a change, only the ancestors of the leaf have a changed leaf below them. All of them are computed again, from the bottom up.

**The question finds the minimum.** Invariant: at the start of each round, the answer is the smaller one of `best` and the minimum of the nodes l to r on the current level.

- At the start, `best` is empty and l to r are the leaves of the range.
- If l is a right child, I put it into `best` and leave it out of l to r. Nothing is lost. The same holds for r if it is a left child.
- Now l is a left child and r is a right child, or nothing is left. So l to r consists of complete pairs. The minimum of a pair is stored in its parent. So the nodes l / 2 to r / 2 have the same minimum.
- What if l has passed r? Then all nodes are used up. For example, l = 6 and r = 5 become 3 and 2, and the loop ends. An l that has passed r is even and r is odd at this moment, so l / 2 is larger than r / 2.

**Only a few nodes are used.** Each round goes up one level and uses at most one node at the left end and one at the right end. So there are at most two nodes per level.

**The 30-second version to say to the interviewer:**

> "Every node stores the minimum of a block, and its parent stores the minimum of two neighbouring blocks. A value lies in one block per level, so a change corrects about 18 nodes. For a range, I start with its leaves. If the left end is a right child, its parent sticks out of the range, so I use this node alone. The same for the right end. What remains are complete pairs, and I replace them by their parents. So I use at most two nodes per level."

#### Dry run

**Build, Example 1.** The inner nodes from 7 to 1.

| Node | Children | Values | Minimum |
|---|---|---|---|
| 7 | 14, 15 | 5, 3 | 3 |
| 6 | 12, 13 | 1, 1 | 1 |
| 5 | 10, 11 | 4, 5 | 4 |
| 4 | 8, 9 | 3, 2 | 2 |
| 3 | 6, 7 | 1, 3 | 1 |
| 2 | 4, 5 | 2, 4 | 2 |
| 1 | 2, 3 | 2, 1 | 1 |

**The queries of Example 1:**

| Query | l and r in each round | Nodes used | Output |
|---|---|---|---|
| `2 1 4` | 8, 11 → 4, 5 → 2, 2 | node 2 (2), because r = 2 is a left child | 2 |
| `2 5 6` | 12, 13 → 6, 6 | node 6 (1) | 1 |
| `1 2 3` | | leaf 9 becomes 3. Node 4 = min(3, 3) = 3. Node 2 = min(3, 4) = 3. Node 1 = min(3, 1) = 1 | |
| `2 1 4` | 8, 11 → 4, 5 → 2, 2 | node 2 (3) | 3 |

**More questions**, on the same starting array:

| Query | l and r in each round | Nodes used | Output |
|---|---|---|---|
| `2 2 7` | 9, 14 → 5, 6 | 9 (2), 14 (5), then 5 (4), 6 (1) | 1 |
| `2 2 4` | 9, 11 → 5, 5 | 9 (2), then 5 (4) | 2 |
| `2 1 8` | 8, 15 → 4, 7 → 2, 3 → 1, 1 | node 1 (1) | 1 |
| `1 5 9` | | leaf 12 becomes 9. Node 6 = min(9, 1) = 1. Node 3 = min(1, 3) = 1. Node 1 = min(2, 1) = 1 | |
| `2 2 7` | 9, 14 → 5, 6 | 9 (2), 14 (5), then 5 (4), 6 (1) | 1 |

In `1 5 9`, one of two equal minimums went away. Node 6 still knows the other one.

#### Java code

```java title="Approach 4: segment tree (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.Arrays;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), q = read(in);
        int leaves = 1;
        while (leaves < n) leaves *= 2;                     // a power of two, so that all levels are full
        int[] node = new int[2 * leaves];                   // node[v] = smaller one of node[2v] and node[2v + 1]
        Arrays.fill(node, Integer.MAX_VALUE);               // unused leaves: larger than every value
        for (int i = 0; i < n; i++) node[leaves + i] = read(in);
        for (int v = leaves - 1; v >= 1; v--) node[v] = Math.min(node[2 * v], node[2 * v + 1]);

        StringBuilder out = new StringBuilder();
        for (int j = 0; j < q; j++) {
            int type = read(in), a = read(in), b = read(in);
            if (type == 1) set(node, leaves + a - 1, b);
            else out.append(rangeMin(node, leaves + a - 1, leaves + b - 1)).append('\n');
        }
        System.out.print(out);
    }

    /** Leaf v gets a new value: compute every node above it again. */
    static void set(int[] node, int v, int value) {
        node[v] = value;
        for (v /= 2; v >= 1; v /= 2) node[v] = Math.min(node[2 * v], node[2 * v + 1]);
    }

    /** The smallest value in the leaves l..r. */
    static int rangeMin(int[] node, int l, int r) {
        int best = Integer.MAX_VALUE;
        while (l <= r) {
            if (l % 2 == 1) best = Math.min(best, node[l++]);   // a right child: its parent reaches too far left
            if (r % 2 == 0) best = Math.min(best, node[r--]);   // a left child: its parent reaches too far right
            l /= 2;
            r /= 2;
        }
        return best;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n + q log n).** For n = 200,000 there are 262,144 leaves and 19 levels.

- The build computes 262,143 inner nodes, one comparison each.
- A change writes a leaf and computes 18 nodes.
- A question uses at most two nodes per level. The most I counted for ranges that start at position 2 is 33 nodes, for the range 2 to 196,607.

So 200,000 queries take fewer than 10^7 steps. For the input that took Approach 3 between 0.5 and 0.9 seconds, this program took 0.1 seconds on the same laptop.

#### Space complexity

**O(n)**: 524,288 `int` values, about 2.1 MB. The number of leaves is less than 2n for n > 1, and there are fewer inner nodes than leaves. So the tree has fewer than 4n nodes.

#### The bridge to the next approach

> "This is my answer. There's a second way to ask the same tree, from the root down. It isn't faster. But some harder problems need it, so I want to have it ready."

### Alternative: The same tree, asked from the root down

#### What I say out loud

> "I start at the root and ask: is this block completely inside the range, completely outside, or partly? Inside: use the stored minimum. Outside: ignore it. Partly: ask both children."

#### Intuition

The tree is the same, and so is a change. Only the question works differently. Each call knows which positions its node covers.

```text
question 2 to 7
node 1   1..8  partly
  node 2   1..4  partly
    node 4   1..2  partly
      node 8   1..1  outside
      node 9   2..2  inside    2
    node 5   3..4  inside      4
  node 3   5..8  partly
    node 6   5..6  inside      1
    node 7   7..8  partly
      node 14  7..7  inside    5
      node 15  8..8  outside
```

Notice that the blocks marked "inside" are the nodes 9, 5, 6 and 14. These are the same four nodes as in Approach 4, in another order: from left to right.

#### Algorithm

1. Build the tree and handle changes as before.
2. `ask(v, from, to)`: node v covers the positions from..to.
   - If this block is outside of a..b, return a very large number.
   - If it is completely inside, return `node[v]`.
   - Otherwise return the smaller one of the answers of both children.

#### Why it is correct

A call returns the minimum of those values that lie in its block and also in a..b. For a block outside there is none, and the large number never wins. For a block inside, it is the stored minimum. Otherwise, the two halves together make up the block, so the smaller answer is right. A leaf is never "partly" inside, so the recursion ends.

#### Dry run

Example 1.

| Query | Calls | Output |
|---|---|---|
| `2 1 4` | node 1 partly, node 2 inside (2), node 3 outside | 2 |
| `2 5 6` | node 1 partly, node 2 outside, node 3 partly, node 6 inside (1), node 7 outside | 1 |
| `1 2 3` | leaf 9, then the nodes 4, 2, 1 as before | |
| `2 1 4` | node 1 partly, node 2 inside (3), node 3 outside | 3 |

The question `2 2 7` makes the 11 calls in the picture above and gives 1.

#### Java code

```java title="Alternative: the same tree, asked from the root down"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.Arrays;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), q = read(in);
        int leaves = 1;
        while (leaves < n) leaves *= 2;
        int[] node = new int[2 * leaves];
        Arrays.fill(node, Integer.MAX_VALUE);
        for (int i = 0; i < n; i++) node[leaves + i] = read(in);
        for (int v = leaves - 1; v >= 1; v--) node[v] = Math.min(node[2 * v], node[2 * v + 1]);

        StringBuilder out = new StringBuilder();
        for (int j = 0; j < q; j++) {
            int type = read(in), a = read(in), b = read(in);
            if (type == 1) {
                int v = leaves + a - 1;
                node[v] = b;
                for (v /= 2; v >= 1; v /= 2) node[v] = Math.min(node[2 * v], node[2 * v + 1]);
            } else {
                out.append(ask(node, 1, 1, leaves, a, b)).append('\n');
            }
        }
        System.out.print(out);
    }

    /** Node v covers the positions from..to. The smallest value among those that also lie in a..b. */
    static int ask(int[] node, int v, int from, int to, int a, int b) {
        if (to < a || b < from) return Integer.MAX_VALUE;   // completely outside
        if (a <= from && to <= b) return node[v];           // completely inside
        int mid = (from + to) / 2;
        return Math.min(ask(node, 2 * v, from, mid, a, b), ask(node, 2 * v + 1, mid + 1, to, a, b));
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n + q log n).** On each level, only the blocks with the two ends of the range can be "partly" inside. Only they call their children, so there are at most four calls per level. For n = 200,000, the most I counted for ranges that start at position 2 was 71 calls.

#### Space complexity

**O(n)** for the tree, and O(log n) for the call stack: at most 19 open calls here.

## 5. Comparison table

n = number of values, q = number of queries. No approach depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Walk over the range | O(sum of the range lengths + q) | O(n · q) | O(1) |
| 2. Sparse table, repaired | O(n log n + q + blocks repaired) | O(n log n + n · q) | O(n log n) |
| 3. Blocks of √n values | O(n + q · √n) | O(n + q · √n) | O(√n) |
| 4. Segment tree | O(n + q log n) | O(n + q log n) | O(n) |
| Alternative: from the root down | O(n + q log n) | O(n + q log n) | O(n), and O(log n) call stack |

The array of values and the output are not counted here.

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Walk over the range | Shortest code, change in one step | Up to 4 · 10^10 steps | If ranges are short or questions are rare |
| 2. Sparse table, repaired | Question in two reads | A change can cost n steps, much memory | If the array never or almost never changes |
| 3. Blocks of √n values | Easy to explain and hard to get wrong | Over a thousand steps for a long range | If you can't remember the tree |
| 4. Segment tree | Short loops, few steps, no recursion | The two conditions with odd and even must be right | The answer in an interview |
| Alternative: from the root down | Close to the definition; can be extended to changes of whole ranges | About twice as many nodes visited, recursion | For range changes, or if you find it easier to explain |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 4. Say in two sentences why walking and the sparse table each make one query slow. Then draw the tree for eight values.

**Is it optimal?** In the worst case, a correct program has to read essentially all n values and q queries, so O(n + q) is a lower bound. The tree adds a factor of about 33 small steps. For these limits, there's nothing worth gaining below that.

**When another one is better in practice:** if the array never changes, take the sparse table. For sums, a [[a12-fenwick|Fenwick tree]] is shorter and needs less memory.

**Where to stop:** after Approach 4. If the interviewer asks about changes to whole ranges, mention the version from the root down.

## 7. Interview script: code it and test it

### What I say while coding

> "First the meaning: `node[v]` is the smaller one of its two children. The leaves start at index `leaves`. I write this next to the array."

> "I round the number of leaves up to a power of two. Then position a is always at `leaves + a - 1`, and all leaves are on the same level."

> "Unused leaves get `Integer.MAX_VALUE`. A question never uses a node with an unused leaf below it, since such a node reaches beyond n. But this way, every node is what its description says."

> "In `set`, I compute the parent from both children. I don't compare only with the new value, because the minimum may go up."

> "In `rangeMin`, odd on the left means right child, so I use it alone. Even on the right means left child. Both ends are included, so the loop condition is `l <= r`."

### Testing out loud

**A normal case, Example 1:** the range 1 to 4 climbs to node 2 with 2. The range 5 to 6 climbs to node 6 with 1. The change makes leaf 9, node 4 and node 2 equal to 3. It prints `2 1 3`. Correct.

**One value, `7`, with `2 1 1`, `1 1 9`, `2 1 1`:** there is one leaf, and it is also the root: node 1. The question uses it, because 1 is odd. The change writes node 1, and there is no parent. It prints `7` and `9`. Correct.

**The smallest value gets larger, `5 1 8` with `1 2 6`:** before the change, the range 1 to 3 uses node 6 (8) and node 2 (1). The change makes node 2 = min(5, 6) = 5. It prints `1` and `5`. Correct.

**The minimum appears twice, `2 2 6`:** after `1 1 9`, node 2 is min(9, 2) = 2, and the answer stays 2. After `1 2 9`, node 2 is 9, and the range uses node 6 (6) and node 2 (9). It prints `2` and `6`. Correct.

**n = 5, a range that ends at 5, `9 8 7 6 5`:** there are 8 leaves, and three of them are unused. The range 4 to 5 uses the leaves 11 (6) and 12 (5). The range 5 to 5 uses leaf 12. The range 1 to 5 uses leaf 12 (5) and node 2 (6). It prints `5 5 5`. Correct.

**Values of 10^9:** two of them with the range 1 to 2 use node 1. It prints `1000000000`, not the number for "nothing here". After setting position 1 to 10^9 again, the answer for 1 to 1 is the same. Correct.

**Only changes, `1 2` with `1 1 5`:** leaf 2 becomes 5, node 1 becomes 2, and nothing is printed. Correct.

**Official tests:** this site stores one small CSES test for this problem, with n = 8 and 80 queries. All programs on this page pass it. As that is little, I also compared them with a plain loop on every range of small random arrays. Approaches 3 and 4 and the alternative also ran with n = q = 200,000 against a separate reference program.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | Replace, any mixture, the minimum can go up |
| Two extremes | 4 min | Walk, sparse table, and why subtraction fails |
| Blocks | 4 min | One block per value, but long questions |
| Tree picture | 9 min | Eight leaves, numbering, a change, the range 2 to 7 |
| Code | 9 min | Build, `set`, `rangeMin` |
| Test | 5 min | Example, one value, n = 5 |
| Challenges and follow-ups | 9 min | Two nodes per level, other operations, range changes |
| Reserve | 2 min | |

**Where the time should go:** into the range 2 to 7 on the picture. The two conditions in the loop are explained by it.

**If you get stuck:**

1. If you forget which end is odd and which is even, look at leaf 9 in the picture. Its parent also covers position 1. So on the left, the odd node must be used alone.
2. If the loop from the bottom doesn't come back to you, write the version from the root down. It follows from three sentences: inside, outside, partly.
3. If the tree as a whole is gone, write blocks of √n values. It's correct, and you can say where it gets slow.

## 9. Interviewer challenges

### About the idea

#### Why can't you use a Fenwick tree as for sums?

**What they are testing:** whether you know what the simpler tool depends on.

**How to reason:** how does a Fenwick tree get a range? What would be the opposite of "take the minimum"?

**What I say:** "A Fenwick tree gives me prefixes, and I get a range by subtracting. A minimum has no opposite. In 3, 2, 4, 5, the first two values have the minimum 2, and all four have the minimum 2. The minimum of the last two is 4, and it can't be computed from 2 and 2. The segment tree never looks outside the range, so it doesn't need to take anything back."

**Nuance:** if all questions start at position 1 and values only get smaller, a Fenwick tree with minimums works. There are also versions with two such trees for the general case, but they are harder to explain than this one.

#### Prove that a question uses only O(log n) nodes.

**What they are testing:** whether you can argue about the loop.

**How to reason:** what happens in one round? How many rounds are there?

**What I say:** "In each round I use at most one node for l and one for r. After the round, both are divided by 2. That's one level up. With 262,144 leaves there are 19 levels, so at most 38 nodes. The real maximum is a little smaller, because at the root both ends are the same node."

**Nuance:** the total can't be reached near the top either. On the level with two nodes, using both of them separately would mean that the left one is a right child, which it is not.

#### After a change, can you stop on the way up when a node doesn't change?

**What they are testing:** whether you see which information flows up.

**How to reason:** what does the parent read?

**What I say:** "Yes. The parent reads only the numbers of its children. If a node gets the same number as before, all nodes above it stay the same. In Example 1, a change at position 5 to 9 leaves node 6 at 1, so I could stop there. The worst case stays 18 nodes, so I keep the loop simple."

**Nuance:** you may stop if the *stored minimum* is unchanged. Stopping because the new value is larger than the minimum would be wrong: the old minimum may be the value that was replaced.

### About the implementation

#### Why do you round up to a power of two?

**What they are testing:** whether you know which parts of your code depend on it.

**How to reason:** which statements would break with exactly n leaves?

**What I say:** "All leaves are on one level, every node covers a block of 1, 2, 4, … positions, and node 1 is the minimum of everything. The root-down version needs this. The loop from the bottom would also work with exactly n leaves at the places n to 2n − 1. That saves memory, but some nodes then combine values from the end and the start of the array, and that's hard to explain."

**Nuance:** those strange nodes are never used by a question. For operations where the order of the parts matters, the loop must also keep the left and the right results apart.

## 10. Follow-up questions the interviewer might ask

**"What if I want the maximum, the greatest common divisor, or the sum?"**
Replace `Math.min` by the operation, and the large number by its neutral value: 0 for sums and for the greatest common divisor, 0 for a maximum of positive numbers. O(log n) nodes per query, O(n) space.

**"Also tell me the position of the minimum."**
Store the position in each node instead of the value, and compare the values at two positions. For equal values, take the left one, so the answer is unique. O(log n) per query, O(n) space.

**"Now a change adds a number to a whole range."**
Keep an amount in each node that counts for everything below it, and go through the tree from the root. This is called lazy propagation. O(log n) per query, O(n) space. See [[cses-range-updates-and-sums|Range Updates and Sums]].

**"Find the first position with a value of at most v."**
Start at the root. If the left child's minimum is at most v, go left, otherwise go right. O(log n) time, O(n) space. [[cses-hotel-queries|Hotel Queries]] uses this with maximums.

**"There are no changes at all."**
Build the sparse table once: O(n log n) time and space, then O(1) per question. See [[cses-static-range-minimum-queries|Static Range Minimum Queries]].

**"New values are appended at the end."**
Reserve enough leaves for the largest possible n. An unused leaf holds the large number, and appending is a change of that leaf. O(log n) per step. If the size isn't known, double the number of leaves when they are full; this costs O(1) extra steps per value on average.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Assuming that a minimum only goes down.** If the way up uses `Math.min(node[v], value)`, Example 1 prints `2 1 2` instead of `2 1 3` (verified). The old 2 stays in node 4 for ever.
- **Subtracting prefixes.** That works for sums because they can be undone. See the first challenge.
- **Looking only at the cost of a question.** The sparse table answers with two reads, but one change can touch about n of its entries.
- **Thinking that a larger new value needs no work.** In Approach 3, leaving the block minimum as it is gives `2 1 2` for Example 1 (verified).

### Implementation mistakes

> [!MISTAKE] Not moving the end after using it
> With `node[r]` instead of `node[r--]`, Example 1 prints `1 1 1` (verified). The node was used, but then r goes up to a parent that also covers positions outside the range.

- **Changing only the leaf.** Without the loop upwards, Example 1 prints `2 1 2` (verified).
- **`while (l < r)`.** A range that shrinks to a single node loses it. For one value the program prints 2147483647 (verified).
- **Starting with `best = 0`.** Every answer is `0` (verified). The start value must be larger than all values.
- **Mixing up odd and even.** With both conditions swapped, my test with Example 1 did not finish (verified). At node 1 the ends no longer pass each other.
- **Stopping before the root.** With `v > 1`, node 1 is never repaired. Example 1 still looks right. But for `1 5` with `1 1 9` and `2 1 2`, the program prints `1` instead of `5` (verified).
- **A wrong leaf number.** Position a is at `leaves + a - 1`. With `leaves + a`, Example 1 prints `1 1 1` (verified), and a range that ends at n = 8 leaves the array.

## 12. Pattern recognition

**The pattern:** store a summary for blocks of 1, 2, 4, 8, … neighbours. Each parent combines two children. A change corrects one block per level, and a range is put together from at most two blocks per level.

**Signals in the problem statement:**

- Changes of single values and questions about ranges are mixed.
- The answer for two neighbouring blocks can be combined into the answer for both.
- The operation can't be undone, as with minimum or maximum.
- n and q are around 10^5.

**Related problems in this list:**

- [[cses-static-range-minimum-queries|Static Range Minimum Queries]]: the same question without changes; a sparse table is enough.
- [[cses-dynamic-range-sum-queries|Dynamic Range Sum Queries]]: sums can be subtracted, so a Fenwick tree is shorter.
- [[cses-hotel-queries|Hotel Queries]]: walks down the tree to find a position.
- [[cses-pizzeria-queries|Pizzeria Queries]]: two of these trees with prepared values.
- [[cses-prefix-sum-queries|Prefix Sum Queries]] and [[cses-subarray-sum-queries|Subarray Sum Queries]]: a node stores more than one number.
- [[cses-range-updates-and-sums|Range Updates and Sums]]: changes of whole ranges.

**Takeaway:** if two neighbouring blocks can be combined but nothing can be taken away, store the blocks in a tree and build the range from blocks inside it.

## 13. 60-second revision card

**Key insight:** one block per level contains each value, and at most two blocks per level are needed for a range.

**Invariant:** `node[v]` is the smaller one of `node[2v]` and `node[2v + 1]`, so it is the minimum of all leaves below v. In a question, the answer is the minimum of `best` and the nodes l to r.

**Complexity:** O(n) to build, O(log n) per query, O(n) space.

**Code skeleton:**

```java title="Dynamic Range Minimum Queries with a segment tree"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.Arrays;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), q = read(in), leaves = 1;
        while (leaves < n) leaves *= 2;
        int[] node = new int[2 * leaves];
        Arrays.fill(node, Integer.MAX_VALUE);
        for (int i = 0; i < n; i++) node[leaves + i] = read(in);
        for (int v = leaves - 1; v >= 1; v--) node[v] = Math.min(node[2 * v], node[2 * v + 1]);

        StringBuilder out = new StringBuilder();
        while (q-- > 0) {
            int type = read(in), l = leaves + read(in) - 1, b = read(in);
            if (type == 1) {
                node[l] = b;
                for (int v = l / 2; v >= 1; v /= 2) node[v] = Math.min(node[2 * v], node[2 * v + 1]);
            } else {
                int best = Integer.MAX_VALUE;
                for (int r = leaves + b - 1; l <= r; l /= 2, r /= 2) {
                    if (l % 2 == 1) best = Math.min(best, node[l++]);
                    if (r % 2 == 0) best = Math.min(best, node[r--]);
                }
                out.append(best).append('\n');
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

**Main traps:**

- Compute a parent from both children; the minimum may go up.
- Odd on the left, even on the right, and move the end after using it.
- `l <= r`, since both ends are included.
- The leaf of position a is `leaves + a - 1`.

**What to say in one breath:** "A sparse table makes changes slow, walking makes questions slow, and a minimum can't be subtracted. So I store the minimums of blocks in a binary tree. A change corrects the way from the leaf to the root. For a range I start at both ends. A left end that is a right child is used alone, a right end that is a left child too, and the rest goes up in pairs. That's at most two nodes per level."
