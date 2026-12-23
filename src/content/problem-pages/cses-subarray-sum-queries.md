---
problemId: cses-subarray-sum-queries
title: Subarray Sum Queries
source: cses
sourceUrl: https://cses.fi/problemset/task/1190
difficulty: medium
patterns: [range-queries, segment-tree, kadane, sqrt-decomposition, divide-and-conquer]
relatedLessons: [a2-kadane, a12-segment-trees, a2-prefix-suffix, a1-time-complexity]
companies: []
timeToSolve: 40
---

## 1. Problem restatement

You get an array of n integers, which may be negative, and then m updates. An update `k x` puts the value x at position k. After each update, find the group of neighbouring values with the largest sum, and print this sum. The group may also be empty, with the sum 0. The updates stay: each one starts from the array that the one before left behind.

**Example 1** (the CSES example)

```text
Input            Array after the update        Output
5 3              1   2  -3   5  -1
2 6              1   6  -3   5  -1             9
3 1              1   6   1   5  -1             13
2 -2             1  -2   1   5  -1             6
```

After the first update, 1 + 6 − 3 + 5 = 9 is the best. It is worth taking the −3 to connect both sides. After the second one it is 1 + 6 + 1 + 5 = 13. After the third one, 1 + 5 = 6.

**Example 2** (an extra example)

- Input: `8 3`, then the array `3 -2 4 -9 5 1 -3 2`, then `4 -1`, `4 -20`, `5 -5`
- Output: `10`, `6`, `5`
- Why: with −1 at position 4, the first six values give 3 − 2 + 4 − 1 + 5 + 1 = 10. With −20 nobody wants to go over position 4, and 5 + 1 = 6 is best. With −5 at position 5, the left side is better: 3 − 2 + 4 = 5.

**What the problem statement guarantees**

- 1 ≤ n, m ≤ 2 · 10^5.
- −10^9 ≤ x_i, x ≤ 10^9.
- 1 ≤ k ≤ n.
- Empty groups, with sum 0, are allowed.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. You may know how to find the best group of neighbours in an array that never changes. The new question is how little work you can do after one value has changed.

**How to practise**

1. Set a timer for 40 minutes and talk out loud.
2. Write the solution that starts from the beginning after each update. Count its steps for n = m = 200,000.
3. Cut the array of Example 2 in the middle. Which facts about each half do you need to find the answer 10 after the first update?
4. Check that you can compute the same facts for the whole array from the facts of the two halves.
5. Test with both examples, with n = 1, and with an array of negative values only.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> The best group lies in the left half, or in the right half, or it goes over the middle. In the third case it consists of two parts that touch the middle. Are these two parts independent of each other?

> [!HINT] Hint 2: the kind of tool you need
> Four numbers describe a group of neighbours for this question: its sum, the best part that begins at its left end, the best part that ends at its right end, and the best part anywhere. Store them for blocks of 1, 2, 4, 8, … values in a segment tree. One update changes only one block of each size.

> [!HINT] Hint 3: almost the whole plan
> A leaf with the value v stores v and three times max(0, v). For a parent with the children L and R: sum = L.sum + R.sum. Best from the left end = max(L.pre, L.sum + R.pre). Best to the right end = max(R.suf, L.suf + R.sum). Best anywhere = max(L.best, R.best, L.suf + R.pre). After an update, compute the nodes from the leaf up to the root again. The answer is the last number of the root.

**Check yourself before revealing the walkthrough**

- [ ] Example 1 gives 9, 13, 6
- [ ] Example 2 gives 10, 6, 5
- [ ] A single value −9 gives 0
- [ ] Three values of 10^9 give 3000000000
- [ ] I can say why each of the four numbers is needed

## 3. Interview script: understand the problem (≈3 min)

**Me:** After every update I report the largest sum of neighbouring values in the whole array. Do the updates add up, or does each one start from the original array?

**Interviewer:** They stay. Look at the example.

**Me:** The first update puts 6 at position 2, and in the second answer, 13 = 1 + 6 + 1 + 5, the 6 is still there. Good. And if everything is negative?

**Interviewer:** Then take nothing. The answer is 0.

**Me:** Without updates this is a known task: walk once over the array and keep the best sum that ends at the current value. That's **Kadane's algorithm**. With updates, I'd have to walk 200,000 times.

**Interviewer:** How far does the effect of one update reach?

**Me:** That's the difficulty. Let me use Example 2.

```text
position           1    2    3    4    5    6    7    8
start              3   -2    4   -9    5    1   -3    2     best 6
4 becomes -1       3   -2    4   -1    5    1   -3    2     best 10
                   [-------------------------]
```

**Me:** Position 4 was a barrier, and now it's a bridge. The two sides are connected, and the best group is suddenly six values long. So I can't look only near position 4. But the values on both sides haven't changed. If I had stored the right facts about them, I wouldn't need to read them again.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| n, m ≤ 2 · 10^5 | n · m = 4 · 10^10 is too much. An update may cost a few hundred simple steps at the most. |
| −10^9 ≤ x ≤ 10^9 | A sum can reach 2 · 10^5 · 10^9 = 2 · 10^14. That needs `long`. |
| 1 ≤ k ≤ n | Each update names a real position. |
| Time limit 1 s | There are up to 600,002 numbers to read, so fast input matters. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Updates stay | I keep one array and one structure, and repair it. |
| The empty group counts, with sum 0 | All "best" values start with 0. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| No answer is wanted for the starting array | The statement says "after each update". So there are exactly m answers. |
| An update may set the value that is already there | Then the answer stays the same, and nothing special happens. |

### Edge cases I will keep in mind

- One value: negative, positive, zero.
- Only negative values.
- Only positive values, so the whole array is best.
- One value that connects two sides, or separates them.
- An update that changes nothing.
- Sums above the limit of `int`.

## 4. Think out loud: from first idea to best solution

> "Kadane's algorithm solves one array in n steps. After an update I repeat it, although only one value is new. So I cut the array into blocks and store for each block what the rest needs to know. The question is what that is. A best group can go over a border, so I need the best part at each end of a block. Once I can join two blocks, I can build a tree of blocks, and an update repairs only one path."

### Approach 1: Kadane's algorithm after each update (too slow)

#### What I say out loud

> "I write the new value into the array and walk over it once. I keep the best sum of a group that ends at the current place. It is at least 0, because the group may be empty. The largest of these sums is the answer."

#### Intuition

A group that ends here is a group that ended one place before, plus the current value. If that gives a negative number, the empty group is better, and I start again with 0. [[cses-maximum-subarray-sum|Maximum Subarray Sum]] derives this from the slower solutions, and the lesson [[a2-kadane|Kadane's algorithm]] explains it too.

#### Algorithm

1. Read the array.
2. For each update: store the value. Set `end = 0` and `best = 0`.
3. For each value: `end = max(0, end + value)`, then `best = max(best, end)`.
4. Print `best`.

#### Why it is correct

`end` is the best sum of a group that ends at the current place, where the empty group counts as 0. It is right before the first value. A non-empty group that ends at the current value consists of this value and a group that ends one place before. So its best sum is the old `end` plus the value. Every group ends somewhere, so the largest `end` is the answer.

#### Dry run

Example 1. The table shows `end` for each place after the update.

| Update | Array | `end` at the five places | `best` | Output |
|---|---|---|---|---|
| `2 6` | 1 6 −3 5 −1 | 1, 7, 4, 9, 8 | 1, 7, 7, 9, 9 | 9 |
| `3 1` | 1 6 1 5 −1 | 1, 7, 8, 13, 12 | 1, 7, 8, 13, 13 | 13 |
| `2 -2` | 1 −2 1 5 −1 | 1, 0, 1, 6, 5 | 1, 1, 1, 6, 6 | 6 |

In the last row, 1 − 2 is negative. So `end` becomes 0, and a new group starts at place 3.

#### Java code

```java title="Approach 1: Kadane's algorithm after each update (only for small inputs)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), m = read(in);
        int[] x = new int[n];                               // places from 0
        for (int i = 0; i < n; i++) x[i] = read(in);

        StringBuilder out = new StringBuilder();
        for (int k = 0; k < m; k++) {
            int place = read(in) - 1;
            x[place] = read(in);
            out.append(scan(x)).append('\n');
        }
        System.out.print(out);
    }

    /** The largest sum of neighbouring values, at least 0. */
    static long scan(int[] x) {
        long end = 0, best = 0;                             // end = best sum that ends at the current place
        for (int value : x) {
            end = Math.max(0, end + value);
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

**O(n · m).** Each update reads all n values. For n = m = 200,000 that is 4 · 10^10 steps. At a rough 10^8 simple steps per second, this takes several minutes.

#### Space complexity

**O(1)** besides the array. The text to be printed needs O(m), here and in all other approaches.

#### The bridge to the next approach

> "The first and the second walk differ in one value. Left and right of it I repeat everything. I'd like to walk over groups of values in one step. What does Kadane's algorithm need from a group? It comes in with one number, `end`, and must leave with the new `end` and the new `best`."

### Approach 2: Blocks of about √n values with four numbers

#### What I say out loud

> "I cut the array into blocks of √n values. For each block I store four numbers: its sum, the best part from its left end, the best part up to its right end, and the best part anywhere inside. After an update I compute one block again. Then I walk over the blocks."

#### Intuition

I walk from left to right and arrive at a block with `end`, the best group that ends right before it. Where can the best group be now?

```text
         ... end ->|          block           |
                   [----------pre---->                 end + pre
                         [---best---]                  best
                              [------suf------]        suf      -> new end
         ... end ->[-----------sum------------]        end + sum -> new end
```

- For the answer: a group comes in from the left and stops inside the block. Its best sum is `end + pre`. Or it lies completely inside, which gives `best`.
- For the next block: a group that reaches the right border begins inside the block, which gives `suf`. Or it comes in from the left and goes through the whole block, which gives `end + sum`.

Notice that each of the four numbers is used once. That answers why I need exactly these four.

#### Algorithm

1. Let `size` be √n, rounded down. Compute the four numbers of each block in one walk. `suf` is the running value of Kadane's algorithm inside the block: the best group that ends at the current place.
2. For an update: store the value and compute its block again.
3. Set `end = 0` and `answer = 0`. For each block: `answer = max(answer, best, end + pre)`, then `end = max(suf, end + sum)`.
4. Print `answer`.

#### Why it is correct

**Invariant:** before each block, `end` is the best sum of a group that ends at the border in front of it, and `answer` is the best sum of a group that lies completely before the border.

A new group ends inside this block or at its right end. It begins inside the block or before it. The picture lists all cases. For a group that comes in from the left, the part before the border and the part inside can be chosen independently. So the best sum is the best of the one plus the best of the other.

#### Dry run

Example 2, `size` = 2. The four numbers are written as sum / pre / suf / best. At the start the blocks are 1/3/1/3, −5/4/0/4, 6/6/6/6, −1/0/2/2.

| Update | Changed block | After block 1 | After block 2 | After block 3 | After block 4 | Output |
|---|---|---|---|---|---|---|
| `4 -1` | block 2: 3/4/3/4 | answer 3, end 1 | answer 5, end 4 | answer 10, end 10 | answer 10, end 9 | 10 |
| `4 -20` | block 2: −16/4/0/4 | answer 3, end 1 | answer 5, end 0 | answer 6, end 6 | answer 6, end 5 | 6 |
| `5 -5` | block 3: −4/0/1/1 | answer 3, end 1 | answer 5, end 0 | answer 5, end 1 | answer 5, end 2 | 5 |

In the first row, block 3 is entered with `end` = 4, and 4 + 6 = 10. In the second row, block 2 lets nothing through: `end` is 0 after it. The answer 5 there is 1 + 4, the values 3, −2, 4.

#### Java code

```java title="Approach 2: blocks of about √n values with four numbers"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), m = read(in);
        int size = (int) Math.sqrt(n);                      // values per block
        int blocks = (n + size - 1) / size;                 // the last block may be shorter
        int[] x = new int[n];                               // places from 0
        for (int i = 0; i < n; i++) x[i] = read(in);
        long[] sum = new long[blocks];                      // sum of the whole block
        long[] pre = new long[blocks];                      // best piece that begins at its left end
        long[] suf = new long[blocks];                      // best piece that ends at its right end
        long[] best = new long[blocks];                     // best piece anywhere in it
        for (int b = 0; b < blocks; b++) refresh(x, size, b, sum, pre, suf, best);

        StringBuilder out = new StringBuilder();
        for (int k = 0; k < m; k++) {
            int place = read(in) - 1;
            x[place] = read(in);
            refresh(x, size, place / size, sum, pre, suf, best);
            long end = 0, answer = 0;                       // end = best piece that ends where block b begins
            for (int b = 0; b < blocks; b++) {
                answer = Math.max(answer, Math.max(best[b], end + pre[b]));
                end = Math.max(suf[b], end + sum[b]);
            }
            out.append(answer).append('\n');
        }
        System.out.print(out);
    }

    /** Computes the four numbers of one block again from its values. */
    static void refresh(int[] x, int size, int b, long[] sum, long[] pre, long[] suf, long[] best) {
        sum[b] = pre[b] = suf[b] = best[b] = 0;
        int stop = Math.min(x.length, (b + 1) * size);
        for (int i = b * size; i < stop; i++) {
            sum[b] += x[i];
            pre[b] = Math.max(pre[b], sum[b]);
            suf[b] = Math.max(0, suf[b] + x[i]);
            best[b] = Math.max(best[b], suf[b]);
        }
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n + m · √n).** For n = 200,000 a block has 447 values, and there are 448 blocks. An update costs up to 447 + 448 = 895 steps. With 200,000 updates that is about 1.8 · 10^8 steps, each with a few comparisons.

That is close to the limit by the rough rule of 10^8 simple steps per second. On my laptop the program took about 0.35 seconds for random input of this size (four runs with JDK 17, including the start of the JVM). I would call it possible, but not safe.

#### Space complexity

**O(√n)** besides the array: four numbers for each block.

#### The bridge to the next approach

> "Two things cost time: reading one block, and walking over all blocks. After an update, 447 of the 448 blocks are the same as before, and I still walk over all of them. If I join two neighbouring blocks into one with four numbers again, then I can store the joined result too. Then I join these pairs, and so on. An update changes only one block on each level."

### Approach 3: Segment tree with four numbers (recommended)

#### What I say out loud

> "I join blocks in pairs up to the whole array. That's a segment tree. Each node stores sum, best prefix, best suffix and best piece of its block. An update changes a leaf and the nodes above it, 18 for this size. The answer is the best piece of the root."

#### Intuition

A **segment tree** stores a summary for blocks of 1, 2, 4, 8, … neighbours. Node v has the children 2v and 2v + 1 and the parent v / 2. [[cses-dynamic-range-minimum-queries|Dynamic Range Minimum Queries]] and the lesson [[a12-segment-trees|Segment trees]] build it from the beginning. In [[cses-prefix-sum-queries|Prefix Sum Queries]] a node has two numbers, sum and best prefix. Here it has four.

**The join for the best piece has three cases.**

```text
              left child                 right child
        [----------------------] [----------------------]
case 1      [---------]                                     left best
case 2                                [---------]           right best
case 3                 [-------- --------]                  left suf
                                                            + right pre
```

Case 3 is the reason for `pre` and `suf`. The two parts touch the middle, one from each side. They don't influence each other, so each may be the best of its kind.

And `pre` and `suf` of the parent need the sums:

```text
pre of the parent:   [---->                             left pre
                     [---------------------- ---->      left sum + right pre

suf of the parent:                            <----]    right suf
                           <---- ----------------------]
                                                        left suf + right sum
```

```mermaid title="Example 2 after the update 4 -1: sum / pre / suf / best of each block"
flowchart TD
    N1["1: whole array, 9 / 10 / 9 / 10"] --> N2["2: places 1–4, 4 / 5 / 4 / 5"]
    N1 --> N3["3: places 5–8, 5 / 6 / 5 / 6"]
    N2 --> N4["4: values (3, -2), 1 / 3 / 1 / 3"]
    N2 --> N5["5: values (4, -1), 3 / 4 / 3 / 4"]
    N3 --> N6["6: values (5, 1), 6 / 6 / 6 / 6"]
    N3 --> N7["7: values (-3, 2), -1 / 0 / 2 / 2"]
```

Look at the root. The left child offers 5, the right child offers 6. Case 3 gives 4 + 6 = 10, and it wins. The leaves have the numbers 8 to 15 and are not drawn.

#### Algorithm

1. Take the smallest power of two that is at least n as the number of leaves. A leaf with the value v stores v and three times max(0, v). Unused leaves store zeros.
2. Compute all other nodes from the bottom up with `join`.
3. For an update: set the four numbers of the leaf. Then `join` its parent, and so on up to node 1.
4. Print `best[1]`.

#### Why it is correct

**Invariant:** each node holds the four right numbers of its block for the current array. For a leaf that is true by the definition: the only pieces are the empty one and the value itself. For a parent:

- **sum:** the block is the left block followed by the right block.
- **pre:** a piece that begins at the left end stops in the left block, or it takes the whole left block and goes on into the right one. The best values are `pre[l]` and `sum[l] + pre[r]`.
- **suf:** the mirror image.
- **best:** a piece lies in the left block, in the right block, or it goes over the middle. In the third case it is a suffix of the left block followed by a prefix of the right block. Every such pair is a legal piece, so the best sum is `suf[l] + pre[r]`.

The cases cover all pieces, and each number belongs to a real piece. So the maximum is right.

**After an update,** only blocks that contain the place can change. These are the leaf and the nodes above it. They are computed again, children before parents. The root is the block of the whole array, so its fourth number is the answer.

**Unused leaves** act like zeros behind the end of the array. A piece that goes into them doesn't get a larger sum.

**The 30-second version to say to the interviewer:**

> "Cut a block in the middle. The best piece is on the left, on the right, or it goes over the middle. The last one is the best suffix of the left half plus the best prefix of the right half. To keep best prefix and suffix up to date I also need the sum. So four numbers per node are enough to compute the parent. An update changes one leaf and its 18 ancestors, and the root has the answer."

#### Dry run

Example 2. The numbers are sum / pre / suf / best.

| Update | Leaf | Parent | Next parent | Root | Output |
|---|---|---|---|---|---|
| start | | | | 1/5/5/6 | |
| `4 -1` | 11: −1/0/0/0 | 5: 3/4/3/4 | 2: 4/5/4/5 | 9/10/9/10 | 10 |
| `4 -20` | 11: −20/0/0/0 | 5: −16/4/0/4 | 2: −15/5/0/5 | −10/5/5/6 | 6 |
| `5 -5` | 12: −5/0/0/0 | 6: −4/0/1/1 | 3: −5/0/2/2 | −20/5/2/5 | 5 |

How the root decides, from its two children:

| Update | Left best | Right best | Left suf + right pre | Winner |
|---|---|---|---|---|
| `4 -1` | 5 | 6 | 4 + 6 = 10 | over the middle |
| `4 -20` | 5 | 6 | 0 + 6 = 6 | right side, with a tie |
| `5 -5` | 5 | 2 | 0 + 0 = 0 | left side |

Only three joins are needed per update. The other half of the tree is read at the root, but not computed again.

#### Java code

```java title="Approach 3: segment tree with four numbers (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), m = read(in);
        int leaves = 1;
        while (leaves < n) leaves *= 2;                     // unused leaves stay 0
        long[] sum = new long[2 * leaves];                  // sum of the whole block of node v
        long[] pre = new long[2 * leaves];                  // best piece that begins at its left end
        long[] suf = new long[2 * leaves];                  // best piece that ends at its right end
        long[] best = new long[2 * leaves];                 // best piece anywhere in it
        for (int i = 0; i < n; i++) {
            int v = leaves + i;
            sum[v] = read(in);
            pre[v] = suf[v] = best[v] = Math.max(0, sum[v]);
        }
        for (int v = leaves - 1; v >= 1; v--) join(sum, pre, suf, best, v);

        StringBuilder out = new StringBuilder();
        for (int k = 0; k < m; k++) {
            int v = leaves + read(in) - 1;                  // the leaf of the changed place
            sum[v] = read(in);
            pre[v] = suf[v] = best[v] = Math.max(0, sum[v]);
            for (v /= 2; v >= 1; v /= 2) join(sum, pre, suf, best, v);
            out.append(best[1]).append('\n');               // the root is the whole array
        }
        System.out.print(out);
    }

    /** Node v = the block of its left child, followed by the block of its right child. */
    static void join(long[] sum, long[] pre, long[] suf, long[] best, int v) {
        int l = 2 * v, r = 2 * v + 1;
        sum[v] = sum[l] + sum[r];
        pre[v] = Math.max(pre[l], sum[l] + pre[r]);         // stop in the left block, or take all of it
        suf[v] = Math.max(suf[r], suf[l] + sum[r]);         // begin in the right block, or take all of it
        best[v] = Math.max(Math.max(best[l], best[r]), suf[l] + pre[r]);
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n + m log n).** For n = 200,000 there are 262,144 leaves. The build joins 262,143 pairs. An update joins 18 pairs, so all updates together need 3.6 · 10^6 joins of a few steps each. That is far below the rough 10^8 per second. On my laptop the program took about 0.15 seconds for the same random input as in Approach 2.

#### Space complexity

**O(n)**: four `long` arrays with 524,288 places each, about 16.8 MB together.

## 5. Comparison table

n = number of values, m = number of updates. No approach depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Kadane's algorithm after each update | O(n · m) | O(n · m) | O(1) |
| 2. Blocks of √n values with four numbers | O(n + m · √n) | O(n + m · √n) | O(√n) |
| 3. Segment tree with four numbers | O(n + m log n) | O(n + m log n) | O(n) |

The array of values and the output are not counted here.

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Kadane's algorithm after each update | Ten lines, constant memory | 4 · 10^10 steps for the largest input | If there are only a few updates, and as a reference for tests |
| 2. Blocks of √n values with four numbers | Shows why four numbers are needed; little memory | Near the time limit | As a step on the way, or if you run out of time |
| 3. Segment tree with four numbers | 18 joins per update; can also answer ranges | Four formulas that are easy to mix up | The answer in an interview |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. Start with the sentence "left, right, or over the middle". It leads to `pre` and `suf`, and these lead to the sum.

**Is it optimal?** In the worst case a correct program has to read essentially all n values and all m updates, so O(n + m) is a lower bound. The tree adds a factor of 18 joins per update. For these limits there is nothing to gain below that.

**When another one is better in practice:** for a handful of updates, repeat Kadane's algorithm. It needs no extra memory, and there is little that can go wrong.

**Where to stop:** after Approach 3. The four arrays could be put into one array to read memory in a better order. That is a detail to mention, not to write.

## 7. Interview script: code it and test it

### What I say while coding

> "I write down the meaning of the four numbers as comments first. `pre` begins at the left end, `suf` ends at the right end."

> "A leaf: the sum is the value itself. The other three are max(0, value), since the empty piece is allowed."

> "In `join`, `pre` uses the left sum and `suf` uses the right sum. I check this with a picture: to get into the right block from the left end, I must cross the left block."

> "`best` has three candidates: left, right, and `suf[l] + pre[r]`."

> "An update sets the leaf and walks up with `v /= 2` until node 1. If n is 1, the leaf is the root, and the loop does nothing."

> "Everything is `long`. The values fit into an `int`, their sums don't."

### Testing out loud

**A normal case, Example 1:** there are 8 leaves. After `2 6`, node 4 is 7/7/7/7. Node 5 has the values −3 and 5 and is 2/2/5/5. Node 2 joins them: 7 + 2 = 9. The root adds −1 behind it, and its best stays 9. After `3 1`, node 5 is 6/6/6/6 and the best is 7 + 6 = 13. After `2 -2`, node 4 is −1/1/0/1, and the best is 6 from node 5. It prints `9 13 6`. Correct.

**One value, `-8` with `1 -9`, `1 7`, `1 0`:** the root is the leaf. It becomes −9/0/0/0, then 7/7/7/7, then zeros. It prints `0 7 0`. Correct.

**Only negative values, `-1 -2 -3` with `1 -4`:** all `pre`, `suf` and `best` are 0. It prints `0`. Correct.

**Only positive values, `2 3 4` with `2 5`:** node 2 is 7/7/7/7, node 3 has the value 4 and an unused leaf. The root is 11/11/11/11. It prints `11`. Correct.

**A bridge that breaks, `4 -1 -1 -1 4` with `3 -1`, `3 -2`, `3 -3`:** node 2 has the suffix 1, then 0, then 0. With the 4 behind it, the root compares 4, 4 and 1 + 4 = 5, then 0 + 4, then 0 + 4. It prints `5 4 4`. The first update also sets a value that is already there. Correct.

**An update that changes nothing, `5 5` with `1 5` twice:** it prints `10` and `10`. Correct.

**Sums above `int`, `10^9 10^9 1` with `3 10^9` and `2 -10^9`:** the root becomes 3,000,000,000. After the second update, node 2 is 0 / 10^9 / 0 / 10^9 and node 3 is 10^9 in all four numbers. The suffix is 0, so the best is 0 + 10^9. It prints `3000000000` and `1000000000`. Correct.

**Official tests:** the site stores nine CSES tests for this problem, the largest with n = m = 10. All programs on this page pass them. As that is little, I also compared them with a loop over all pieces for random arrays up to n = 70. Approaches 2 and 3 also ran with n = m = 200,000 against a separate reference program.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | Updates stay, empty group, whole array |
| Kadane's algorithm | 4 min | The solution without updates, and its cost here |
| What a block must know | 9 min | Three cases, four numbers, blocks of √n |
| Tree | 6 min | Which nodes change, the root is the answer |
| Code | 10 min | Leaf, `join`, build, update |
| Test | 5 min | Example, one value, a bridge |
| Challenges and follow-ups | 6 min | Ranges, non-empty groups, positions |
| Reserve | 2 min | |

**Where the time should go:** into the four numbers. Once they are right, the rest is a standard tree with a single path.

**If you get stuck:**

1. If you have only `best` and see that it isn't enough, ask what the missing piece looks like. It touches the middle. So store the best piece that touches a border.
2. If you forget the sum, try to compute `pre` of two joined blocks for −5, 2 and 4, 4. You will need it.
3. If the tree doesn't work in time, write the blocks of √n values. They use the same four numbers, and the walk over them is a loop from left to right.

## 9. Interviewer challenges

### About the four numbers

#### Could you leave out one of the four numbers?

**What they are testing:** whether you can justify a data structure and not only write it.

**How to reason:** try to remove each one, and look which formula breaks.

**What I say:** "`best` is the answer. For it I need `suf` of the left and `pre` of the right child. To compute `pre` of a parent, I need the sum of the left child, because I have to cross it. So the sum is needed too. I start with one number and add another one whenever a join asks for it. After four numbers, all joins can be computed, and I stop."

**Nuance:** this is a method, not a lucky guess. It works for other questions as well: add what is missing until the summary of a parent follows from the summaries of its children. Other sets of numbers are possible. The lowest and the highest running sum, the largest rise between them and the total sum also work.

#### Why is it allowed to take the best suffix and the best prefix together?

**What they are testing:** the independence argument behind the third case.

**How to reason:** does the choice on the left limit the choice on the right?

**What I say:** "A piece over the middle is fixed by its beginning in the left block and its end in the right block. Any beginning goes together with any end, because the values between them are then neighbours. The sum is the sum of the left part plus the sum of the right part. So I can make each part as large as possible on its own."

**Nuance:** if there were a limit on the length, this would be wrong. Then a long left part would forbid a long right part.

### About the updates

#### Why don't you compute the change of the answer from the old and the new value?

**What they are testing:** whether you see that a maximum is not like a sum.

**How to reason:** the value grows by d. What can happen to the best sum?

**What I say:** "If the value lies in the best group and grows by d, then the best sum grows by d. But if it falls, another group may win, and I don't know the others. And a value outside the best group can connect two groups when it grows, as in Example 2: from 6 to 10. So the old answer alone isn't enough information."

**Nuance:** for a plain sum it would work. That is why a [[a12-fenwick|Fenwick tree]] can use differences and this tree computes the parents from both children.

#### How many nodes do you touch per update, exactly?

**What they are testing:** whether "log n" is a number for you.

**How to reason:** how often can 262,144 be halved?

**What I say:** "The leaf and 18 nodes above it, since 2^18 = 262,144. Each join reads the two children. So for 200,000 updates that's 3.6 million joins."

**Nuance:** you could stop early if a node did not change. That helps for some inputs, but not in the worst case, because the sum of the root changes with every real update.

## 10. Follow-up questions the interviewer might ask

**"Answer the question for a range a to b, not for the whole array."**
Collect the nodes that make up the range from left to right and join them in this order. Each is entered like a block in Approach 2, with `end` and `answer`. O(log n) per question, O(n) space. See [[cses-subarray-sum-queries-ii|Subarray Sum Queries II]].

**"The group must not be empty."**
A leaf stores its value in all four places, even if it is negative. The unused leaves need the sum 0 and a very small number like −10^18 for the other three. The joins stay as they are. Same costs.

**"Print the positions of the best group too."**
Store with `pre` where it ends, with `suf` where it begins, and with `best` both ends. In each `max`, take the positions of the winner. Same costs, with four more `int` arrays.

**"The array is a circle: the group may go over the end."**
Such a group is the whole array without a piece in the middle. So also keep the smallest prefix, suffix and piece in each node. The answer is max(best, sum − smallest piece). If all values are negative this gives 0, which is right for empty groups. O(log n) per update, O(n) space. The version without updates is [[nc-maximum-sum-circular-subarray|Maximum Sum Circular Subarray]].

**"An update adds d to a whole range."**
Then these four numbers are not enough. The best piece depends on its length, because a longer piece gains more. There is no small fixed summary for this in general, so it is a much harder problem. If an update sets a whole range to one value v, it works: a block of length c gets the sum c · v and three times max(0, c · v), with a pending mark as in [[cses-range-updates-and-sums|Range Updates and Sums]]. O(log n) per update.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Taking the larger one of the two halves.** Without the case over the middle, Example 1 gives `6 6 5` instead of `9 13 6` (verified).
- **Joining the wrong ends.** `pre[l] + suf[r]` adds two parts that don't touch each other. Example 1 gives `12 13 7` (verified).
- **Forgetting to pay for the left block.** With `max(pre[l], pre[r])`, a prefix appears that isn't connected to the left end. Example 1 gives `12 13 6` (verified).
- **Looking only near the changed place.** One value can connect two long groups. Example 2 shows it.

### Implementation mistakes

> [!MISTAKE] Updating only the sum of the leaf
> If `pre`, `suf` and `best` of the leaf keep their old values, Example 1 gives `9 13 8` instead of `9 13 6` (verified). The first two answers are right, so a short test misses it. A leaf has four numbers, and an update sets all of them.

- **Copying `pre[l]` without the second candidate.** Example 1 is still right. Example 2 gives `9 6 5` instead of `10 6 5` (verified).
- **Swapping the sides in `suf`.** With `max(suf[l], sum[l] + suf[r])`, Example 1 gives `9 13 7` (verified).
- **Stopping the way up too early.** With `v > 1` as the condition, the root is never repaired, and Example 1 gives `5 5 5` (verified).
- **No max with 0 in the leaf.** For one value and the update `1 -9`, the program prints `-9` instead of `0` (verified).
- **`int` sums.** Three values of 10^9 give `2000000000` instead of 3000000000 (verified). The overflow makes the third sum negative, so the maximum hides it.

## 12. Pattern recognition

**The pattern:** divide the array, store for each block a summary that is rich enough to be joined, and repair one path per update.

**Signals in the problem statement:**

- A task with a known solution for one array, and now single values change.
- The answer is about a group of neighbours, so it can go over any border.
- After each change an answer for the whole array is wanted.
- n and m are around 10^5.

**Related problems in this list:**

- [[cses-maximum-subarray-sum|Maximum Subarray Sum]]: the same question once, without updates.
- [[cses-subarray-sum-queries-ii|Subarray Sum Queries II]]: no updates, but any range can be asked.
- [[cses-prefix-sum-queries|Prefix Sum Queries]]: two of the four numbers, with ranges and updates.
- [[cses-bit-inversions|Bit Inversions]]: the longest run of equal bits, with the same three cases.
- [[nc-maximum-subarray|Maximum Subarray]]: divide and conquer uses the same join without storing it.
- [[cses-hotel-queries|Hotel Queries]]: a tree of maximums that is searched from the root.

**Takeaway:** begin with the number you want. Each time the join of two blocks asks for something else, add it to the node, until nothing is missing.

## 13. 60-second revision card

**Key insight:** the best piece lies on the left, on the right, or over the middle. The third case is best suffix left plus best prefix right.

**Invariant:** each node holds sum, best prefix, best suffix and best piece (the last three at least 0) of its block.

**Complexity:** O(n) to build, O(log n) per update, O(n) space.

**Code skeleton:**

```java title="Subarray Sum Queries with a segment tree"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), m = read(in), leaves = 1;
        while (leaves < n) leaves *= 2;
        long[][] t = new long[2 * leaves][4];               // sum, best prefix, best suffix, best piece
        for (int i = 0; i < n; i++) leaf(t[leaves + i], read(in));
        for (int v = leaves - 1; v >= 1; v--) join(t[v], t[2 * v], t[2 * v + 1]);
        StringBuilder out = new StringBuilder();
        while (m-- > 0) {
            int v = leaves + read(in) - 1;
            leaf(t[v], read(in));
            for (v /= 2; v >= 1; v /= 2) join(t[v], t[2 * v], t[2 * v + 1]);
            out.append(t[1][3]).append('\n');
        }
        System.out.print(out);
    }

    static void leaf(long[] t, int value) {
        t[0] = value;
        t[1] = t[2] = t[3] = Math.max(0, value);
    }

    static void join(long[] t, long[] l, long[] r) {
        t[0] = l[0] + r[0];
        t[1] = Math.max(l[1], l[0] + r[1]);
        t[2] = Math.max(r[2], l[2] + r[0]);
        t[3] = Math.max(Math.max(l[3], r[3]), l[2] + r[1]);
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

**Main traps:**

- `pre` needs the left sum, `suf` the right sum.
- Over the middle: `suf` of the left child plus `pre` of the right child.
- An update sets all four numbers of the leaf and goes up to node 1.
- The empty piece is 0; sums are `long`.

**What to say in one breath:** "The best piece is in the left half, in the right half, or it goes over the middle, and then it's the best suffix of the left plus the best prefix of the right. To keep these up to date I also store the sum. That's a segment tree with four numbers per node. An update repairs 18 nodes, and the root has the answer."
