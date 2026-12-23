---
problemId: cses-prefix-sum-queries
title: Prefix Sum Queries
source: cses
sourceUrl: https://cses.fi/problemset/task/2166
difficulty: medium
patterns: [range-queries, segment-tree, prefix-sums, sqrt-decomposition, lazy-propagation]
relatedLessons: [a12-segment-trees, a2-prefix-suffix, a2-kadane, a12-sparse-tables, a1-time-complexity]
companies: []
timeToSolve: 40
---

## 1. Problem restatement

You get an array of n integers, which may be negative, and then q queries. The query `1 k u` puts the value u at position k; the old value is gone. The query `2 a b` looks only at the positions a to b. Start at a and add up values one after another. You may stop whenever you like, but not later than b, and you may also stop before the first value. Print the largest sum you can have at the moment you stop.

Such a beginning of the range is called a prefix of the range. The empty prefix has the sum 0, so no answer is negative.

**Example 1** (the CSES example)

```text
Input                 Output
8 4
1 2 -1 3 1 -5 1 4
2 2 6                 5
1 4 -2
2 2 6                 2
2 3 4                 0
```

The positions 2 to 6 hold 2, −1, 3, 1, −5. Stopping after four values gives 2 − 1 + 3 + 1 = 5. Then position 4 changes from 3 to −2. Now the sums are 2, 1, −1, 0, −5, and stopping after the first value is best. The positions 3 and 4 hold −1 and −2, so it is best not to start at all.

**Example 2** (an extra example)

- Input: `4 5`, then the array `4 -6 3 5`, then `2 1 4`, `2 2 4`, `1 1 -1`, `2 1 4`, `2 3 4`
- Output: `6`, `2`, `1`, `8`
- Why: 4 − 6 + 3 + 5 = 6. From position 2 it is −6 + 3 + 5 = 2. With −1 at position 1 the whole array gives −1 − 6 + 3 + 5 = 1. The last range is 3 + 5 = 8.

**What the problem statement guarantees**

- 1 ≤ n, q ≤ 2 · 10^5.
- −10^9 ≤ x_i, u ≤ 10^9.
- 1 ≤ k ≤ n and 1 ≤ a ≤ b ≤ n, so no range is empty.
- Empty prefixes, with sum 0, are allowed.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. The direct solution takes a few minutes. The rest of the time belongs to one question: what must you know about a group of neighbours so that you never have to look at its values again?

**How to practise**

1. Set a timer for 40 minutes and talk out loud.
2. Write the direct solution. Count its steps for n = q = 200,000.
3. Take the range 2 to 6 of Example 1 and cut it in two. Write down what you need from each part to get the answer 5.
4. Now cut a range into four parts. Does it matter in which order you put them together?
5. Test with both examples, with n = 1, and with an array of negative values only.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Suppose somebody tells you the answer for the first half of the range and the answer for the second half. The best stopping point may lie in the second half. Which single number about the first half is still missing then?

> [!HINT] Hint 2: the kind of tool you need
> Two numbers describe a group of neighbours completely for this question: its sum, and its best prefix. From the two numbers of the left group and the two of the right group you get the two of both together. A tool that stores such summaries for groups of 1, 2, 4, 8, … values is the segment tree.

> [!HINT] Hint 3: almost the whole plan
> Build a binary tree over the array. Each node stores the sum of its block and the best prefix of its block, at least 0. For a parent, the sum is left sum + right sum. The best prefix is the larger of "left best" and "left sum + right best". A change repairs the nodes from the leaf to the root. For a range, collect the few nodes that make it up. Keep one result for the pieces from the left end and one for the pieces from the right end, and put them together in the order of the array at the end.

**Check yourself before revealing the walkthrough**

- [ ] Example 1 gives 5, 2, 0
- [ ] The array `2 3 4` with the range 1 to 3 gives 9
- [ ] A single value −1 gives 0, not −1
- [ ] Three values of 10^9 give 3000000000
- [ ] I can say why swapping two groups can change the answer

## 3. Interview script: understand the problem (≈3 min)

**Me:** "Maximum prefix sum in the range a to b": does the prefix start at a, or at position 1?

**Interviewer:** At a. Look at the first query of the example.

**Me:** Positions 2 to 6. If I also counted position 1, I'd get 6. The answer is 5, so I start at a. Let me write down the running sum.

```text
position        2    3    4    5    6
value           2   -1    3    1   -5
running sum     2    1    4    5    0
                              ^
                              largest: stop after position 5
```

**Interviewer:** Right. And the last query?

**Me:** The values are −1 and −2, and the answer is 0. So I may take nothing. The answer is never negative.

**Interviewer:** Yes. What makes this harder than a sum over a range?

**Me:** A sum doesn't care where in the range a value lies. Here it does. With the values 2, −5 I get 2, and with −5, 2 I get 0. The same values, another order, another answer. So whatever I store, I have to put it together from left to right.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| n, q ≤ 2 · 10^5 | n · q = 4 · 10^10 is too much. A query may cost a few hundred simple steps at the most, better a few dozen. |
| −10^9 ≤ x_i, u ≤ 10^9 | Negative values are the reason why stopping early can be better. Sums reach 2 · 10^5 · 10^9 = 2 · 10^14, so I need `long`. |
| 1 ≤ a ≤ b ≤ n | No empty range and no swapped ends. |
| Time limit 1 s | There are up to 800,002 numbers to read, so fast input matters. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| The prefix starts at a | The part before a must not have any influence. |
| The empty prefix counts, with sum 0 | Every "best" in my program starts with 0. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| A question sees all changes before it, and none after it | The example shows it. I handle the queries in the given order. |
| Changes and questions come in any mixture | Neither of them may be slow. |
| There may be no question at all | Then the program prints nothing. |

### Edge cases I will keep in mind

- One value, negative or positive.
- Only negative values, so the empty prefix wins.
- A bad beginning and a good end: `-5 2 4`.
- The best stopping point is the last place of the range.
- Sums above the limit of `int`.
- Only changes and no question.

## 4. Think out loud: from first idea to best solution

> "Walking over the range is right but slow. To skip a group of values, I need its sum, because that shifts everything behind it, and its best prefix, because the best stop may be inside. With these two numbers I can jump over blocks. Then I use blocks of all sizes in a binary tree. The one thing I have to watch is the order: left before right."

### Approach 1: Walk over the range (too slow)

#### What I say out loud

> "For a question I walk from a to b, keep the running sum, and remember the largest one. It starts with 0 for the empty prefix. A change writes one value."

#### Intuition

This is the definition of the question turned into a loop. Each running sum is the sum of one prefix, so I see all of them.

#### Algorithm

1. Read the array into places 1 to n.
2. For `1 k u`: write u to place k.
3. For `2 a b`: set `sum = 0` and `best = 0`. For each place from a to b, add the value to `sum`, and raise `best` if `sum` is larger.

#### Why it is correct

After place i, `sum` is the sum of the prefix that ends at i. The loop goes through all ends from a to b, and `best` starts with the empty prefix. So all allowed prefixes are compared, and nothing else.

#### Dry run

Example 1.

| Query | i | Value | `sum` | `best` | What happened |
|---|---|---|---|---|---|
| `2 2 6` | 2 | 2 | 2 | 2 | better than nothing |
| | 3 | −1 | 1 | 2 | worse, keep 2 |
| | 4 | 3 | 4 | 4 | |
| | 5 | 1 | 5 | 5 | |
| | 6 | −5 | 0 | 5 | prints 5 |
| `1 4 -2` | | | | | place 4 is now −2 |
| `2 2 6` | 2 | 2 | 2 | 2 | |
| | 3 | −1 | 1 | 2 | |
| | 4 | −2 | −1 | 2 | |
| | 5 | 1 | 0 | 2 | |
| | 6 | −5 | −5 | 2 | prints 2 |
| `2 3 4` | 3 | −1 | −1 | 0 | the empty prefix stays best |
| | 4 | −2 | −3 | 0 | prints 0 |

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

    /** The largest of 0, x[a], x[a] + x[a + 1], ..., x[a] + ... + x[b]. */
    static long walk(int[] x, int a, int b) {
        long sum = 0, best = 0;                             // best = 0 is the empty prefix
        for (int i = a; i <= b; i++) {
            sum += x[i];
            best = Math.max(best, sum);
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

**O(n · q)** in the worst case. A change is O(1), and a question is O(b − a + 1), which can be n. For 200,000 questions about the whole array that is 4 · 10^10 steps. At a rough 10^8 simple steps per second, this takes several minutes.

#### Space complexity

**O(1)** besides the array. The text to be printed needs O(q), here and in all other approaches.

#### The bridge to the next approach

> "Two long questions walk over the same values again. What do I learn from such a walk over a group in the middle? Only two things: how much my running sum grows from start to end, and how high it gets on the way. If I store these two numbers for a group, I can jump over it."

### Approach 2: Blocks of about √n values

#### What I say out loud

> "I cut the array into blocks of √n values. For each block I store its sum and its best prefix. A question walks over single values at the two ends and jumps over whole blocks in between. A change computes the two numbers of one block again."

#### Intuition

Draw the running sum as a path that goes up and down. A block in the middle is a piece of this path. Its shape does not depend on what was before. Only its height does: the whole piece is lifted by the sum of everything in front of it.

```text
values          2  -1 |  3   1 | -5   1
running sum     2   1    4   5    0   1

                          block (3, 1): sum 4, best prefix 4
sum before the block = 1
highest point inside = 1 + 4 = 5
sum after the block  = 1 + 4 = 5
```

Notice that one addition replaces the walk inside the block. The numbers in the picture are the values 3 and 1 of Example 1, seen as one group. With fixed blocks the cuts are at fixed places, so the dry run below has other groups.

This is the block idea from [[cses-dynamic-range-sum-queries|Dynamic Range Sum Queries]]. New is that each block stores two numbers.

#### Algorithm

1. Let `size` be √n, rounded down. With places counted from 0, place i belongs to block `i / size`.
2. For each block compute `total` (its sum) and `peak` (its best prefix, at least 0).
3. For a change: write the value, and compute both numbers of its block again.
4. For a question: start with `sum = 0`, `best = 0` at the left end. If a whole block begins here and ends inside the range, compare `best` with `sum + peak`, add `total` to `sum`, and jump. Otherwise walk one value as in Approach 1.

#### Why it is correct

**Invariant:** before each step, `sum` is the sum of the range in front of the current place, and `best` is the best prefix that ends there or earlier.

Walking one value keeps this true, as in Approach 1. For a jump, a prefix that ends inside the block consists of everything before the block and a prefix of the block. The best one has the value `sum + peak`. Afterwards the running sum has grown by `total`.

#### Dry run

Example 1, `size` = 2. The blocks have (total, peak) = (3, 3), (2, 2), (−4, 1), (5, 5).

| Query | Step | `sum` | `best` | Why |
|---|---|---|---|---|
| `2 2 6` | value at place 2 | 2 | 2 | block 1 begins outside, so walk |
| | block 2 (2, 2) | 4 | 4 | 2 + 2 = 4 |
| | block 3 (−4, 1) | 0 | 5 | 4 + 1 = 5, prints 5 |
| `1 4 -2` | block 2 becomes (−3, 0) | | | computed again from −1 and −2 |
| `2 2 6` | value at place 2 | 2 | 2 | |
| | block 2 (−3, 0) | −1 | 2 | |
| | block 3 (−4, 1) | −5 | 2 | −1 + 1 = 0, prints 2 |
| `2 3 4` | block 2 (−3, 0) | −3 | 0 | prints 0 |

#### Java code

```java title="Approach 2: blocks of about √n values"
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
        for (int i = 0; i < n; i++) x[i] = read(in);
        long[] total = new long[n / size + 1];              // total[b] = sum of block b
        long[] peak = new long[n / size + 1];               // peak[b] = best prefix of block b, at least 0
        for (int start = 0; start < n; start += size) refresh(x, size, start / size, total, peak);

        StringBuilder out = new StringBuilder();
        for (int k = 0; k < q; k++) {
            int type = read(in), a = read(in), b = read(in);
            if (type == 1) {
                x[a - 1] = b;
                refresh(x, size, (a - 1) / size, total, peak);
            } else {
                long sum = 0, best = 0;
                int i = a - 1, r = b - 1;
                while (i <= r) {
                    if (i % size == 0 && i + size - 1 <= r) {   // a whole block lies in the range
                        best = Math.max(best, sum + peak[i / size]);
                        sum += total[i / size];
                        i += size;
                    } else {
                        sum += x[i];
                        best = Math.max(best, sum);
                        i++;
                    }
                }
                out.append(best).append('\n');
            }
        }
        System.out.print(out);
    }

    /** Computes the two numbers of one block again from its values. */
    static void refresh(int[] x, int size, int block, long[] total, long[] peak) {
        long sum = 0, best = 0;
        int end = Math.min(x.length, (block + 1) * size);
        for (int i = block * size; i < end; i++) {
            sum += x[i];
            best = Math.max(best, sum);
        }
        total[block] = sum;
        peak[block] = best;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n + q · √n).** For n = 200,000 a block has 447 values. A change reads at most 447 values. The longest walk of a question has 1,337 steps, for example for the range 2 to 199,808. With 200,000 such questions, that is 267,400,000 steps.

By the rough rule of 10^8 simple steps per second, that is too slow for one second. The steps are very simple, though. On my laptop the whole program took 0.5 to 0.6 seconds for exactly this input (four runs with JDK 17, including the start of the JVM). So it may pass, but I would not promise it.

#### Space complexity

**O(√n)** besides the array: two numbers for each of the 448 blocks.

#### The bridge to the next approach

> "A long question still makes about 450 jumps. And a change reads a whole block, although only one value is new. I'd like larger blocks for the jumps and smaller blocks for the repairs. I can have both if I join neighbouring blocks in pairs, then the pairs, and so on. For that I need one more thing: from the two numbers of two neighbours, I must get the two numbers of both together. The jump above already does this."

### Approach 3: Segment tree with sum and best prefix (recommended)

#### What I say out loud

> "I build a binary tree over the array. A leaf is one value, and a node stands for the block of its two children together. Each node stores the sum and the best prefix of its block. A change repairs the nodes on the way to the root. A question is put together from a few nodes, and I'm careful to keep them in the order of the array."

#### Intuition

A **segment tree** stores a summary for blocks of 1, 2, 4, 8, … neighbours. Node v has the children 2v and 2v + 1 and the parent v / 2, and the leaves come last. [[cses-dynamic-range-minimum-queries|Dynamic Range Minimum Queries]] builds it from the beginning, and so does the lesson [[a12-segment-trees|Segment trees]]. Here I need a different summary: two numbers per node.

**How to join two neighbours.** The best stop is in the left block or in the right block.

```text
          left block              right block
        [--------------------][--------------------]
stop in the left block:
        [---------->                                left best
stop in the right block:
        [--------------------][------>              left sum + right best
```

So the best prefix of both is the larger of these two numbers. The sum is left sum + right sum. Notice that the left sum appears in the formula and the right sum does not. The two sides have different roles.

```mermaid title="The tree for Example 1: sum / best prefix of each block"
flowchart TD
    N1["1: places 1–8, 6 / 6"] --> N2["2: places 1–4, 5 / 5"]
    N1 --> N3["3: places 5–8, 1 / 1"]
    N2 --> N4["4: values (1, 2), 3 / 3"]
    N2 --> N5["5: values (-1, 3), 2 / 2"]
    N3 --> N6["6: values (1, -5), -4 / 1"]
    N3 --> N7["7: values (1, 4), 5 / 5"]
```

Look at node 3. Its left child has −4 / 1, its right child 5 / 5. Stopping in the right child gives −4 + 5 = 1, and stopping in the left child gives 1 too. The leaves have the numbers 8 to 15 and are not drawn.

**How to put a range together.** For the range 2 to 7, the tree gives me the nodes 9, 5, 6 and 14. The usual loop starts at both ends and goes up. So it finds them in the order 9, 14, 5, 6, and that is not the order of the array.

```mermaid title="The four nodes of the range 2 to 7, in the order of the array"
flowchart LR
    subgraph L["left part, grows to the right"]
        A["node 9: place 2, 2 / 2"] --> B["node 5: places 3–4, 2 / 2"]
    end
    subgraph R["right part, grows to the left"]
        C["node 6: places 5–6, -4 / 1"] --> D["node 14: place 7, 1 / 1"]
    end
    B --> C
```

For a sum the order would not matter. Here it does. So I keep two results. The left part is extended at its right end, and the right part is extended at its left end. When both ends of the loop have met, I put the right part behind the left one.

#### Algorithm

1. Take the smallest power of two that is at least n as the number of leaves. A leaf stores its value v and max(0, v). Unused leaves store 0 and 0.
2. Compute all other nodes from the bottom up with `join`.
3. **`1 k u`:** set the leaf. Then compute its parent, the parent of the parent, and so on up to node 1.
4. **`2 a b`:** let l and r be the leaves of a and b. While l ≤ r:
   - If l is a right child, append node l to the left part and move l one to the right.
   - If r is a left child, put node r in front of the right part and move r one to the left.
   - Go up one level with both.
5. Print the larger of `leftBest` and `leftSum + rightBest`.

#### Why it is correct

**The join.** A prefix of the whole block ends in the left child, or it contains the left child completely and ends in the right one. In the first case the best value is `best[left]`. In the second case it is `sum[left] + best[right]`. The empty prefix of the right child belongs to the first case as well (all of the left block), so nothing is lost and nothing is invented.

**The invariant of the tree.** After each query, every node holds the sum and the best prefix of its block. A change affects only the blocks that contain the place. These are the leaf and the nodes above it, and all of them are computed again, children before parents.

**The question.** At any moment, the range consists of three parts in this order: the finished left part, the nodes l to r on the current level, and the finished right part. If l is a right child, its parent would reach out of the range to the left, so node l is taken alone. It lies directly behind the left part, so it is appended there. With r it is the mirror image. What remains consists of complete pairs of brothers, and I can go up. At the end the middle is empty.

**Why the right part needs no sum.** Something is put in front of the right part, never behind it. The formula for a new best uses the sum of the block in front, which is node r itself. The sum of the right part is never on the left side of a join.

**Unused leaves** have the sum 0 and the best prefix 0. They lie behind all real values and add nothing.

**The 30-second version to say to the interviewer:**

> "Each node knows the sum and the best prefix of its block. For two neighbours, the best stop is in the left block, or I take the whole left block and stop in the right one. So one line computes the parent. A change repairs 18 parents. A range is made of at most two nodes per level. I collect the ones from the left end and the ones from the right end separately, because the order matters, and join the two at the end."

#### Dry run

**Example 1.** The tree is the one in the drawing. Leaf 9 is place 2, leaf 13 is place 6.

| Query | Step | `leftSum` | `leftBest` | `rightBest` |
|---|---|---|---|---|
| `2 2 6` | l = 9 is a right child: append node 9 (2 / 2) | 2 | 2 | 0 |
| | r = 13 is a right child: nothing. Go up: l = 5, r = 6 | 2 | 2 | 0 |
| | append node 5 (2 / 2) | 4 | 4 | 0 |
| | r = 6 is a left child: put node 6 (−4 / 1) in front | 4 | 4 | 1 |
| | l = 3, r = 2: finished. max(4, 4 + 1) = **5** | | | |
| `1 4 -2` | leaf 11 = −2 / 0, node 5 = −3 / 0, node 2 = 0 / 3, node 1 = 1 / 3 | | | |
| `2 2 6` | append node 9 (2 / 2) | 2 | 2 | 0 |
| | append node 5 (−3 / 0) | −1 | 2 | 0 |
| | put node 6 (−4 / 1) in front | −1 | 2 | 1 |
| | max(2, −1 + 1) = **2** | | | |
| `2 3 4` | l = 10, r = 11: nothing. Go up: l = r = 5. Append node 5 (−3 / 0) | −3 | 0 | 0 |
| | max(0, −3 + 0) = **0** | | | |

**The range 2 to 7** on the starting array, where the right part gets two nodes:

| Step | `leftSum` | `leftBest` | `rightBest` |
|---|---|---|---|
| append node 9 (2 / 2) | 2 | 2 | 0 |
| put node 14 (1 / 1) in front | 2 | 2 | max(1, 1 + 0) = 1 |
| append node 5 (2 / 2) | 4 | 4 | 1 |
| put node 6 (−4 / 1) in front | 4 | 4 | max(1, −4 + 1) = 1 |
| finished: max(4, 4 + 1) = **5** | | | |

In the last row for node 6, the right part is −5, 1 with a 1 before it. Stopping after that first 1 is best. The later 1 cannot make up for the −5.

#### Java code

```java title="Approach 3: segment tree with sum and best prefix (recommended)"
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
        long[] sum = new long[2 * leaves];                  // sum[v] = sum of the block of node v
        long[] best = new long[2 * leaves];                 // best[v] = its best prefix, at least 0
        for (int i = 0; i < n; i++) {
            int v = leaves + i;
            sum[v] = read(in);
            best[v] = Math.max(0, sum[v]);
        }
        for (int v = leaves - 1; v >= 1; v--) join(sum, best, v);

        StringBuilder out = new StringBuilder();
        for (int k = 0; k < q; k++) {
            int type = read(in), a = read(in), b = read(in);
            if (type == 1) {
                int v = leaves + a - 1;                     // the leaf of place a
                sum[v] = b;
                best[v] = Math.max(0, b);
                for (v /= 2; v >= 1; v /= 2) join(sum, best, v);
            } else {
                out.append(bestPrefix(sum, best, leaves + a - 1, leaves + b - 1)).append('\n');
            }
        }
        System.out.print(out);
    }

    /** Node v = the block of its left child, followed by the block of its right child. */
    static void join(long[] sum, long[] best, int v) {
        int left = 2 * v, right = 2 * v + 1;
        sum[v] = sum[left] + sum[right];
        best[v] = Math.max(best[left], sum[left] + best[right]);
    }

    /** The best prefix of the leaves l..r. */
    static long bestPrefix(long[] sum, long[] best, int l, int r) {
        long leftSum = 0, leftBest = 0;                     // the finished part at the left end
        long rightBest = 0;                                 // the finished part at the right end
        while (l <= r) {
            if (l % 2 == 1) {                               // append node l behind the left part
                leftBest = Math.max(leftBest, leftSum + best[l]);
                leftSum += sum[l];
                l++;
            }
            if (r % 2 == 0) {                               // put node r in front of the right part
                rightBest = Math.max(best[r], sum[r] + rightBest);
                r--;
            }
            l /= 2;
            r /= 2;
        }
        return Math.max(leftBest, leftSum + rightBest);
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n + q log n).** For n = 200,000 there are 262,144 leaves and 19 levels.

- The build joins 262,143 pairs, once each.
- A change computes 18 nodes above the leaf.
- A question takes at most two nodes per level. The largest number I found is 33, for the range 2 to 196,607.

So all queries together take fewer than 200,000 · 38 = 7.6 · 10^6 such steps. That is far below the rough 10^8 per second. On my laptop the program took 0.13 to 0.16 seconds for the input on which the blocks needed 0.5 to 0.6.

#### Space complexity

**O(n)**: two `long` arrays with 524,288 places each, about 8.4 MB together. The question itself needs three numbers.

#### The bridge to the next approach

> "I'm done with this version. There is a second way to look at the task, though. The running sums are heights of a path over the whole array. A prefix of the range is a difference of two heights. Then the question becomes a plain maximum, and the change becomes the difficult part. It's worth knowing, because sometimes only that view works."

### Alternative: Maximum over the heights, with pending additions

#### What I say out loud

> "Let height i be the sum of the first i values of the whole array. The answer is the largest height between a − 1 and b, minus height a − 1. A change at k raises all heights from k to n by the same amount. So I need a maximum tree that can add a number to a whole range of places."

#### Intuition

```text
place i          0   1   2   3   4   5   6   7   8
height           0   1   3   2   5   6   1   2   6

question 2 6         1 [.................]          max = 6, 6 - 1 = 5
place 4 falls by 5               0   1  -4  -3   1    all from 4 on
```

The part of the path before a lifts all heights of the range by the same number, height a − 1. Subtracting it removes that part. Place a − 1 itself is in the maximum too: it stands for the empty prefix.

The change touches many heights. To avoid that, a node can remember "add 5 to everything in my block" and not pass it on to its children. This is a small form of **lazy propagation**, which [[cses-range-updates-and-sums|Range Updates and Sums]] teaches in full. Here the stored amounts are never pushed down. A question adds them up on its way.

#### Algorithm

1. Compute the heights 0 to n and a tree of maximums over them. `top[v]` is the maximum of the block of v, with all additions stored at v or below it. `add[v]` is the amount that the children of v do not know.
2. For a change by d at place k: raise the leaf k. On the way up, whenever the current node is a left child, its brother lies completely behind k, so raise `top` and `add` of the brother by d. Compute each parent as the larger child plus its own `add`.
3. For a question: `highest(a - 1, b) - highest(a - 1, a - 1)`. The method goes down from the root and adds `add[v]` for each node it passes.

#### Why it is correct

Each prefix of the range that ends at i has the sum height i − height (a − 1), and i = a − 1 gives the empty one. So the answer is right if the heights are right.

The places behind k are exactly the blocks of the right brothers that the way up passes, and they do not overlap. Each of them gets d once. For a parent, `top` must be the largest height of the block as far as it is known at this node: the larger child value, plus what the children don't know. That is how it is computed.

#### Dry run

Example 1 has 9 heights, so there are 16 leaves. Height i is leaf 16 + i.

| Query | What happens | Output |
|---|---|---|
| `2 2 6` | height 1 is leaf 17 with 1. The range 1 to 6 takes the nodes 17 (1), 9 (3), 10 (6), 22 (1). 6 − 1 | 5 |
| `1 4 -2` | change −5. Leaf 20 falls to 0, brother 21 to 1. Node 10 = 1, brother 11 falls to −3 with `add` −5. Node 5 = 1, node 2 = 3, brother 3 falls to 1 with `add` −5. Node 1 = 3 | |
| `2 2 6` | height 1 is still 1. The nodes are 17 (1), 9 (3), 10 (1) and 22 (1). Node 22 lies below node 11, so it counts as 1 − 5 = −4. 3 − 1 | 2 |
| `2 3 4` | height 2 is leaf 18 with 3. The nodes are 9 (3) and 20 (0). 3 − 3 | 0 |

#### Java code

```java title="Alternative: maximum over the heights, with pending additions"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), q = read(in);
        int leaves = 1;
        while (leaves < n + 1) leaves *= 2;                 // one leaf for each height 0..n
        int[] x = new int[n + 1];
        long[] top = new long[2 * leaves];                  // largest height in the block; adds above v are missing
        long[] add = new long[2 * leaves];                  // added to the whole block; its children don't know it
        for (int i = 1; i <= n; i++) {
            x[i] = read(in);
            top[leaves + i] = top[leaves + i - 1] + x[i];   // height i = x[1] + ... + x[i]
        }
        for (int v = leaves - 1; v >= 1; v--) top[v] = Math.max(top[2 * v], top[2 * v + 1]);

        StringBuilder out = new StringBuilder();
        for (int k = 0; k < q; k++) {
            int type = read(in), a = read(in), b = read(in);
            if (type == 1) {
                raiseFrom(top, add, leaves + a, b - x[a]);
                x[a] = b;
            } else {
                long before = highest(top, add, 1, 0, leaves - 1, a - 1, a - 1);
                out.append(highest(top, add, 1, 0, leaves - 1, a - 1, b) - before).append('\n');
            }
        }
        System.out.print(out);
    }

    /** Adds change to the leaf v and to every leaf on its right. */
    static void raiseFrom(long[] top, long[] add, int v, long change) {
        top[v] += change;
        while (v > 1) {
            if (v % 2 == 0) {                               // the right brother lies completely behind
                top[v + 1] += change;
                add[v + 1] += change;
            }
            v /= 2;
            top[v] = Math.max(top[2 * v], top[2 * v + 1]) + add[v];
        }
    }

    /** The largest height at the places l..r, which all lie in the block lo..hi of node v. */
    static long highest(long[] top, long[] add, int v, int lo, int hi, int l, int r) {
        if (l == lo && r == hi) return top[v];
        int mid = (lo + hi) / 2;
        if (r <= mid) return add[v] + highest(top, add, 2 * v, lo, mid, l, r);
        if (l > mid) return add[v] + highest(top, add, 2 * v + 1, mid + 1, hi, l, r);
        return add[v] + Math.max(highest(top, add, 2 * v, lo, mid, l, mid),
                highest(top, add, 2 * v + 1, mid + 1, hi, mid + 1, r));
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n + q log n).** A change goes up 18 levels and writes at most two nodes per level. A question goes down on at most two paths. It took 0.11 to 0.15 seconds on my laptop, about the same as Approach 3.

#### Space complexity

**O(n)**: two `long` arrays with 524,288 places. The recursion is 19 calls deep.

## 5. Comparison table

n = number of values, q = number of queries. No approach depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Walk over the range | O(sum of the range lengths + q) | O(n · q) | O(1) |
| 2. Blocks of √n values | O(n + q · √n) | O(n + q · √n) | O(√n) |
| 3. Segment tree with sum and best prefix | O(n + q log n) | O(n + q log n) | O(n) |
| Alternative: maximum over the heights | O(n + q log n) | O(n + q log n) | O(n), calls 19 deep |

The array of values and the output are not counted here.

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Walk over the range | Shortest code, no order to think about | Up to 4 · 10^10 steps | If ranges are short, and as a reference for tests |
| 2. Blocks of √n values | Goes from left to right, so the order is free | About a thousand steps for a long range | As a step on the way, or if you run out of time |
| 3. Segment tree with sum and best prefix | Fast; no lazy additions; the idea carries over to many questions | Two half results that must be joined in the right order | The answer in an interview |
| Alternative: maximum over the heights | The question is a plain maximum | Range additions and pending amounts | If the task also changes whole ranges of heights |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. Say first which two numbers describe a block, and show the join with a drawing of two blocks. Everything else is a segment tree as usual.

**Is it optimal?** In the worst case a correct program has to read essentially all n values and all q queries, so O(n + q) is a lower bound. The tree adds a logarithm, at most 38 small steps per query here. For these limits there is nothing to gain below that.

**When another one is better in practice:** if the array never changes, no segment tree is needed. A sparse table over the heights answers each question in O(1), see [[cses-static-range-minimum-queries|Static Range Minimum Queries]].

**Where to stop:** after Approach 3. Mention the view with the heights in two sentences.

## 7. Interview script: code it and test it

### What I say while coding

> "`sum[v]` and `best[v]` belong to the block of node v. I write `join` first. All the thinking is in its second line."

> "A leaf has the best prefix max(0, value), because I may stop before it."

> "The values fit into an `int`, their sums don't. Both arrays are `long`."

> "In the question I keep a left part and a right part. The left one needs its sum, because more is appended behind it. The right one doesn't."

> "For the right part, node r comes first: `max(best[r], sum[r] + rightBest)`. If I write it the other way round, I put the blocks in the wrong order."

> "The loop runs while l ≤ r. For a range of one place, l and r are equal, and exactly one of the two conditions takes the node."

### Testing out loud

**A normal case, Example 1:** the first question takes the nodes 9, 5 and 6. `leftSum` = 4, `leftBest` = 4, `rightBest` = 1, so 4 + 1 = 5. After the change, node 5 is −3 / 0 and the result is max(2, −1 + 1) = 2. The last question is node 5 alone: 0. It prints `5 2 0`. Correct.

**One value, `-1` with `2 1 1`:** there is one leaf, and it is the root, node 1. It holds −1 / 0. It prints `0`. Correct.

**One value, `5` with `2 1 1`, `1 1 -5`, `2 1 1`:** the root holds 5 / 5, then −5 / 0. The loop that goes up has nothing to do. It prints `5` and `0`. Correct.

**Only negative values, `-3 -1 -2` with `2 1 3` and `2 2 2`:** every `best` in the tree is 0. It prints `0` and `0`. Correct.

**A bad beginning and a good end, `-5 2 4` with `2 1 3` and `2 2 3`:** for the first question both nodes go to the right part. Node 6 gives `rightBest` = 4. Node 2 is −3 / 0 and comes in front: max(0, −3 + 4) = 1. For the second question node 5 goes to the left part (2, 2) and node 6 to the right (4): 2 + 4 = 6. It prints `1` and `6`. Correct.

**The best stop is the last place, `2 3 -9` with `2 1 3`, `2 3 3`, `1 3 4`, `2 1 3`:** at first the best is 5, and position 3 alone gives 0. After the change node 6 is 4 / 4, and node 2 (5 / 5) comes in front of it: max(5, 5 + 4) = 9. It prints `5 0 9`. Correct.

**Sums above `int`, three times 10^9:** node 6 gives 1,000,000,000 and node 2 in front of it 3,000,000,000. After `1 1 -1000000000`, node 2 is 0 / 0 and the result is 1,000,000,000. It prints `3000000000` and `1000000000`. Correct.

**Only changes, `1 2` with `1 1 5`:** leaf 2 becomes 5 / 5, the root 7 / 7, and nothing is printed. Correct.

**Official tests:** the site stores four CSES tests for this problem, the largest with n = q = 100. All programs on this page pass them. As that is little, I also compared them with a plain loop on every range of small random arrays. All programs except Approach 1 also ran with n = q = 200,000 against a separate reference program.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | Start at a, empty prefix, updates replace |
| Walk | 3 min | Running sum and its cost |
| Two numbers | 7 min | What a block must tell me, the join, blocks of √n |
| Tree and order | 8 min | Draw 8 leaves, a range, left part and right part |
| Code | 11 min | `join`, build, change, question |
| Test | 5 min | Example, `-5 2 4`, one value |
| Challenges and follow-ups | 6 min | Order, heights, static array |
| Reserve | 2 min | |

**Where the time should go:** into the join of two blocks and the order in the question. The change and the build follow from the join.

**If you get stuck:**

1. If you don't know what to store, take two blocks with real numbers and ask which question about the left block you can't answer.
2. If the loop with two ends confuses you, write the question as a recursion from the root: ask the left child, then the right child, and join the two results. The order is right by itself then.
3. If the tree doesn't work in time, write the blocks of √n values. It walks from left to right and has no trouble with the order.

## 9. Interviewer challenges

### About the join

#### Why isn't the best prefix alone enough?

**What they are testing:** whether you know why a node has two numbers.

**How to reason:** find two left blocks with the same best prefix that lead to different results.

**What I say:** "Take the left blocks 3, −1 and 3, −7. Both have the best prefix 3. Behind them comes a 5. In the first case I can go on and get 3 − 1 + 5 = 7. In the second case that would be 1, so 3 stays best. The difference is the sum of the left block, 2 or −4. So I have to store it."

**Nuance:** the sum alone isn't enough either. It says where the path ends, but not how high it was in between.

#### What happens if you add the nodes in the order in which the loop finds them?

**What they are testing:** whether you see that this join is not like a sum or a minimum.

**How to reason:** in which order does the loop find the nodes of the range 2 to 7? Which wrong array does that belong to?

**What I say:** "The loop finds the nodes 9, 14, 5, 6. If I append all of them on the right, I solve the question for the values 2, 1, −1, 3, 1, −5. There the best prefix is 6, and the right answer is 5. I tried it, and the program prints 6. Example 1 does not show the mistake, because there the right end contributes only one node."

**Nuance:** an operation for which a and b may be swapped is called commutative. Sums and minimums are. This join isn't. It is still associative: I may choose the brackets, and that is what the tree needs.

### About the structure

#### Could a Fenwick tree do this?

**What they are testing:** whether you choose the tool for a reason.

**How to reason:** a [[a12-fenwick|Fenwick tree]] gives results for the beginning of the array. A range is found by taking a part away again. Can a best prefix be taken away?

**What I say:** "Not directly. From the best prefix of the places 1 to b and of the places 1 to a − 1, I can't compute the one of a to b. The best stop of the first b places may lie before a, and then I know nothing about the rest. A segment tree puts the range together from pieces inside it, so nothing has to be removed."

**Nuance:** the sum could be kept in a Fenwick tree, but the second number is the difficult one.

#### Your unused leaves hold 0. Can they change an answer?

**What they are testing:** care with array sizes that are not a power of two.

**How to reason:** where are these leaves, and what does a block of zeros do in the join?

**What I say:** "They lie behind the last real value, and no question goes there. But their parents mix them with real values. Joining with a right block 0 / 0 gives sum + 0 and max(best, sum + 0). The best prefix is already at least the sum of the whole block. So nothing changes."

**Nuance:** if empty prefixes were not allowed, 0 would be wrong here. Then the unused leaves need a very small number.

## 10. Follow-up questions the interviewer might ask

**"The array never changes. Can you answer faster?"**
Use the heights. Build a [[a12-sparse-tables|sparse table]] for maximums over the heights 0 to n. The answer is the maximum from a − 1 to b, minus height a − 1. O(n log n) time and space to prepare, O(1) per question.

**"Empty prefixes are not allowed."**
A leaf stores its value as the best prefix, even if it is negative. The two half results and the unused leaves start with a number like −10^18 and not 0. Everything else stays. O(log n) per query, O(n) space.

**"Print where the best prefix ends."**
Store the end place next to the best value. In the join, take the place of the left child or of the right child, whichever wins. On a tie, take the left one to get the shortest prefix. O(log n) per query, O(n) space.

**"What is the first position in the range where the running sum reaches t?"**
Go down in the tree. If the sum so far plus the best prefix of a block is at least t, the position is inside this block; otherwise add its sum and go on behind it. O(log n) per question. The walk down is the topic of [[cses-hotel-queries|Hotel Queries]].

**"I want the best subarray of the range, not the best prefix."**
Then a node needs four numbers: sum, best prefix, best suffix and best piece. Still O(log n) per query and O(n) space. See [[cses-subarray-sum-queries|Subarray Sum Queries]] and [[cses-subarray-sum-queries-ii|Subarray Sum Queries II]].

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Starting the prefix at place 1.** If the running sum contains the values before a, Example 1 gives `6 3 2` instead of `5 2 0` (verified).
- **Joining with max(left best, right best).** This forgets that the left block must be paid for. For the range 2 to 8 of the starting array it gives `8` instead of `5` (verified). Example 1 itself still looks right.
- **Treating the join like a sum.** Appending the nodes from the right end behind the left part gives `6` instead of `5` for the range 2 to 7 (verified).
- **Trusting Example 1.** Several of the wrong programs in these two lists print `5 2 0`. Test an array whose best prefix goes over several blocks, such as `2 3 4` or `-5 2 4`.

### Implementation mistakes

> [!MISTAKE] Taking the maximum on the right side without the sum
> `rightBest = Math.max(rightBest, best[r])` looks harmless, and Example 1 is right with it. For `2 3 4` and the range 1 to 3 it prints `5` instead of `9` (verified). The node in front must be added in full before the later nodes count.

- **Changing only `sum` in the leaf.** If `best` of the leaf keeps its old value, Example 1 gives `5 4 2` instead of `5 2 0` (verified).
- **`while (l < r)`.** A range of one place is skipped then: for the array `5` the program prints `0` (verified).
- **`int` sums.** Three values of 10^9 give `2000000000` instead of 3000000000 (verified). The third addition overflows and becomes negative, so the maximum stays at the second one. The result looks believable.
- **In the block solution: not computing the block again.** Example 1 gives `5 5 2` (verified).
- **In the alternative: asking from a and not from a − 1.** Then the empty prefix is missing, and the last answer of Example 1 is `-1` (verified).

## 12. Pattern recognition

**The pattern:** a segment tree whose nodes store a small summary with several numbers. Two summaries of neighbours can be joined, in the order of the array.

**Signals in the problem statement:**

- Single values change, and the questions are about ranges.
- The answer for a range is not a sum or a minimum, but it can be put together from two halves with a little more information.
- The order of the values matters.
- n and q are around 10^5.

**Related problems in this list:**

- [[cses-subarray-sum-queries|Subarray Sum Queries]]: two more numbers per node, and only the root is asked.
- [[cses-subarray-sum-queries-ii|Subarray Sum Queries II]]: the best piece of a range, with the same care for the order.
- [[cses-dynamic-range-sum-queries|Dynamic Range Sum Queries]]: only the sum, so a Fenwick tree is enough.
- [[cses-dynamic-range-minimum-queries|Dynamic Range Minimum Queries]]: the segment tree with one number per node.
- [[cses-range-updates-and-sums|Range Updates and Sums]]: pending additions in full.
- [[cses-static-range-sum-queries|Static Range Sum Queries]]: heights and their differences, without changes.

**Takeaway:** ask what the right half needs to know about the left half. The answer tells you what each node must store.

## 13. 60-second revision card

**Key insight:** a block is described by two numbers, its sum and its best prefix. For two neighbours the best stop is in the left block, or it is the whole left block plus a prefix of the right one.

**Invariant:** every node holds the sum and the best prefix (at least 0) of the current values of its block.

**Complexity:** O(n) to build, O(log n) per query, O(n) space.

**Code skeleton:**

```java title="Prefix Sum Queries with a segment tree"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), q = read(in), leaves = 1;
        while (leaves < n) leaves *= 2;
        long[] sum = new long[2 * leaves], best = new long[2 * leaves];
        for (int i = 0; i < n; i++) set(sum, best, leaves + i, read(in));
        StringBuilder out = new StringBuilder();
        while (q-- > 0) {
            int type = read(in), l = leaves + read(in) - 1, b = read(in);
            if (type == 1) {
                set(sum, best, l, b);
                continue;
            }
            long leftSum = 0, leftBest = 0, rightBest = 0;
            for (int r = leaves + b - 1; l <= r; l /= 2, r /= 2) {
                if (l % 2 == 1) {
                    leftBest = Math.max(leftBest, leftSum + best[l]);
                    leftSum += sum[l++];
                }
                if (r % 2 == 0) {
                    rightBest = Math.max(best[r], sum[r] + rightBest);
                    r--;
                }
            }
            out.append(Math.max(leftBest, leftSum + rightBest)).append('\n');
        }
        System.out.print(out);
    }

    static void set(long[] sum, long[] best, int v, long value) {
        sum[v] = value;
        best[v] = Math.max(0, value);
        for (v /= 2; v >= 1; v /= 2) {
            sum[v] = sum[2 * v] + sum[2 * v + 1];
            best[v] = Math.max(best[2 * v], sum[2 * v] + best[2 * v + 1]);
        }
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

**Main traps:**

- `best = max(leftBest, leftSum + rightBest)`: the left sum belongs to it.
- Keep the left part and the right part apart, and join them at the end.
- For the right part, the new node comes in front.
- The empty prefix is 0; sums are `long`.

**What to say in one breath:** "To skip a block I need its sum and its best prefix. Two neighbours are joined by: stop in the left one, or take all of it and stop in the right one. A segment tree stores this for all block sizes. A change repairs 18 nodes. A question collects a left part and a right part, because the order matters, and joins them at the end."
