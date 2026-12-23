---
problemId: cses-range-update-queries
title: Range Update Queries
source: cses
sourceUrl: https://cses.fi/problemset/task/1651
difficulty: medium
patterns: [range-queries, difference-array, fenwick-tree, sqrt-decomposition]
relatedLessons: [a2-difference-arrays, a12-fenwick, a2-prefix-suffix, a12-segment-trees, a1-time-complexity]
companies: []
timeToSolve: 30
---

## 1. Problem restatement

You get an array of n integers and then q queries of two kinds. The query `1 a b u` increases every value from position a to position b by u, both ends included. The query `2 k` asks for the current value at position k. Positions count from 1. Print the answer to each query of the second kind.

**Example 1** (the CSES example)

```text
Input                 Output
8 3
3 2 4 5 1 1 5 3
2 4                   5
1 2 5 1
2 4                   6
```

At first, position 4 holds 5. Then the positions 2 to 5 grow by 1, and position 4 is one of them. So it holds 6.

**Example 2** (an extra example, with the same array)

```text
Input                 Output
8 6
3 2 4 5 1 1 5 3
1 2 5 1
2 5                   2
1 4 8 10
2 4                   16
2 1                   3
2 8                   13
```

Position 4 lies in both ranges: 5 + 1 + 10 = 16. Position 1 lies in none, and position 8 only in the second one.

**What the problem statement guarantees**

- 1 ≤ n, q ≤ 2 · 10^5.
- 1 ≤ x_i, u ≤ 10^9.
- 1 ≤ k ≤ n and 1 ≤ a ≤ b ≤ n, so no range is empty.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. The input looks harmless, but one line of it can change 200,000 values. Look for a way to write down such a change without doing it.

**How to practise**

1. Set a timer for 30 minutes and talk out loud.
2. Write the direct solution. Count its steps if every second query raises the whole array.
3. Ask yourself: how much information does a query `1 a b u` contain? How little could you write down for it?
4. Then find out what your notes cost when a question comes.
5. Test with both examples and with a range that ends at position n.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Walk from position 1 to position n and look at the total raise of each position. For a single query `1 a b u`, at which positions does this number differ from its left neighbour?

> [!HINT] Hint 2: the kind of tool you need
> It differs at only two positions: at a it goes up by u, and at b + 1 it goes down by u. Store these differences instead of the values. The raise at k is then the sum of all differences up to k. You need a structure that changes single numbers and adds up the first k numbers, both quickly.

> [!HINT] Hint 3: almost the whole plan
> Keep the starting values in an array and don't touch them. Keep a Fenwick tree for the differences, with zeros at the start. For `1 a b u`, add u at place a and −u at place b + 1; if b + 1 is outside the array, nothing has to be done there. For `2 k`, print the starting value at k plus the sum of the first k differences. Use `long`.

**Check yourself before revealing the walkthrough**

- [ ] Example 2 gives 2, 16, 3, 13
- [ ] A raise that ends at position n works
- [ ] A raise of one single position leaves its neighbours alone
- [ ] I can say how large a value can get
- [ ] I can explain why two numbers are enough for a whole range

## 3. Interview script: understand the problem (≈3 min)

**Me:** A change now concerns a whole range, and a question only one position. So the big part of the work is in the changes. Is u always positive?

**Interviewer:** In this problem yes, from 1 to 10^9.

**Me:** And the raises stay? If a position is in three ranges, it gets all three amounts?

**Interviewer:** Yes, they add up.

**Me:** Then the values can grow. In the worst case, 200,000 raises of 10^9 hit the same position. That's 2 · 10^14, too much for `int`. Let me play Example 2 and write down only the total raise of each position, without the starting values.

```text
position             1    2    3    4    5    6    7    8
after 1 2 5 1        0    1    1    1    1    0    0    0
after 1 4 8 10       0    1    1   11   11   10   10   10
```

**Me:** The rows consist of a few long steps. In the last row there are eight numbers, but only four different ones in a row: 0, then 1, then 11, then 10. It changes at the positions 2, 4 and 6. These are the start of the first range, the start of the second one, and the first position behind the first range.

**Interviewer:** What do you make of that?

**Me:** A raise has two interesting places, not b − a + 1. If I store only what happens at these two places, a raise is cheap. Then I have to see how I get a single value back.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| n, q ≤ 2 · 10^5 | Raising value by value can take n · q = 4 · 10^10 steps. Too much. |
| x_i, u ≤ 10^9 | A value can reach 10^9 + (2 · 10^5 − 1) · 10^9 = 2 · 10^14. That needs `long`. |
| 1 ≤ a ≤ b ≤ n | b + 1 can be n + 1, one place behind the array. |
| Time limit 1 s | Up to 1,000,002 numbers to read, so fast input matters. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Raises add up and are never taken back | I can store all raises together in one sum per place. |
| u is positive | Good to know, but my plan doesn't need it. The second mark is negative anyway. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| A question sees only the raises before it | Example 1 asks for the same position before and after a raise. |
| The two kinds of lines have different lengths | I read the first number and then decide how many follow. |

### Edge cases I will keep in mind

- One position that is raised and asked.
- A raise of a single position in the middle: the neighbours must not change.
- A raise of the whole array, so that b + 1 lies outside.
- A question before any raise.
- Values above the limit of `int`.
- Only raises and no question.

## 4. Think out loud: from first idea to best solution

> "Raising each value makes questions free and raises expensive. Two marks per raise make raises free and questions expensive, since I must add up all marks in front of the position. Blocks give a compromise. And then I notice: adding up marks in front of a position is a prefix sum, and single marks change. There is a structure for exactly this."

### Approach 1: Raise value by value (too slow)

#### What I say out loud

> "I do what the query says: go from a to b and add u to each value. A question reads one value."

#### Intuition

The array is always up to date. Every raise is finished before the next query comes.

#### Algorithm

1. Read the values into a `long` array.
2. For `1 a b u`: add u to the places a to b.
3. For `2 k`: print place k.

#### Why it is correct

After each raise, every value in the range has grown by u, and no other value has changed. So the array holds the current values at every moment.

#### Dry run

Example 2.

| Query | Array afterwards | Output |
|---|---|---|
| start | `3 2 4 5 1 1 5 3` | |
| `1 2 5 1` | `3 3 5 6 2 1 5 3` | |
| `2 5` | | 2 |
| `1 4 8 10` | `3 3 5 16 12 11 15 13` | |
| `2 4` | | 16 |
| `2 1` | | 3 |
| `2 8` | | 13 |

The two raises wrote 4 + 5 = 9 values. The questions read only four.

#### Java code

```java title="Approach 1: raise value by value (only for small inputs)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), q = read(in);
        long[] x = new long[n + 1];                         // places 1..n
        for (int i = 1; i <= n; i++) x[i] = read(in);

        StringBuilder out = new StringBuilder();
        for (int t = 0; t < q; t++) {
            if (read(in) == 1) {
                int a = read(in), b = read(in), u = read(in);
                addToEach(x, a, b, u);
            } else {
                out.append(x[read(in)]).append('\n');
            }
        }
        System.out.print(out);
    }

    static void addToEach(long[] x, int a, int b, int u) {
        for (int i = a; i <= b; i++) x[i] += u;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

The first number of a line decides how many numbers follow: three for a raise, one for a question. `StreamTokenizer` doesn't care about line ends, so this works well with it.

#### Time complexity

**O(n · q)** in the worst case: a raise costs O(b − a + 1), and a question O(1). 200,000 raises of the whole array are 4 · 10^10 steps. At a rough 10^8 simple steps per second, that is several minutes.

#### Space complexity

**O(n)** for the values as `long`. The text to be printed needs O(q), here and in all other approaches.

#### The bridge to the next approach

> "In the loop I add the same u again and again. The query itself has only three numbers. What does it say? 'From place a on, u more. From place b + 1 on, no longer.' These are two facts. So let me write down two facts, and work out a value only when somebody asks."

### Approach 2: Two marks per raise (too slow)

#### What I say out loud

> "I keep an array `mark`. A raise writes +u at place a and −u at place b + 1. When I'm asked for place k, I add up all marks from place 1 to k. That is the total raise at k. Then I add the starting value."

#### Intuition

Think of the raise as a road with steps. A mark says by how much the road goes up or down at this place. To know the height at k, I walk from the left to k and add up all steps on my way.

```text
place                1    2    3    4    5    6    7    8    9

raise 2..5 by 1      0    1    1    1    1    0    0    0
marks                    +1                  -1

raise 4..8 by 10     0    0    0   10   10   10   10   10
marks                             +10                      -10

both together        0    1    1   11   11   10   10   10
marks                0    1    0   10    0   -1    0    0  -10
```

Notice the last two lines. Each number in "both together" is the sum of all marks up to this place, for example 0 + 1 + 0 + 10 = 11 at place 4. The array of marks is called a **[[a2-difference-arrays|difference array]]**: each entry is the difference between a place and its left neighbour.

Place 9 is behind the array. Nobody asks for it, but the mark must go somewhere. So `mark` gets one place more.

#### Algorithm

1. Read the starting values. Create `mark` with the places 1 to n + 1, all 0.
2. For `1 a b u`: `mark[a] += u` and `mark[b + 1] -= u`.
3. For `2 k`: print `x[k]` plus the sum of `mark[1]` to `mark[k]`.

#### Why it is correct

Look at a single raise and a place k.

- If k < a, neither mark is in front of k or at k. The sum gets 0.
- If a ≤ k ≤ b, only the mark +u is in the sum. It gets u.
- If k > b, both marks are in the sum. They give u − u = 0.

That is exactly the effect of the raise on place k. For several raises, the marks at the same place are added up. A sum doesn't care about the order, so the total is the sum of the effects of all raises.

#### Dry run

Example 2. The marks are written for the places 1 to 9.

| Query | Marks afterwards or sum of marks | Output |
|---|---|---|
| `1 2 5 1` | `0 1 0 0 0 -1 0 0 0` | |
| `2 5` | 0 + 1 + 0 + 0 + 0 = 1, plus the starting value 1 | 2 |
| `1 4 8 10` | `0 1 0 10 0 -1 0 0 -10` | |
| `2 4` | 0 + 1 + 0 + 10 = 11, plus 5 | 16 |
| `2 1` | 0, plus 3 | 3 |
| `2 8` | 0 + 1 + 0 + 10 + 0 − 1 + 0 + 0 = 10, plus 3 | 13 |

#### Java code

```java title="Approach 2: two marks per raise (only for small inputs)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), q = read(in);
        int[] x = new int[n + 1];                           // the starting values, never changed
        for (int i = 1; i <= n; i++) x[i] = read(in);
        long[] mark = new long[n + 2];                      // mark[i] = by how much the raise changes at place i

        StringBuilder out = new StringBuilder();
        for (int t = 0; t < q; t++) {
            if (read(in) == 1) {
                int a = read(in), b = read(in), u = read(in);
                mark[a] += u;                               // from place a on: u more
                mark[b + 1] -= u;                           // from place b + 1 on: no longer
            } else {
                int k = read(in);
                out.append(x[k] + sumOfMarks(mark, k)).append('\n');
            }
        }
        System.out.print(out);
    }

    /** mark[1] + ... + mark[k]: the total raise at place k. */
    static long sumOfMarks(long[] mark, int k) {
        long sum = 0;
        for (int i = 1; i <= k; i++) sum += mark[i];
        return sum;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n · q)** in the worst case. A raise is O(1) now, but a question adds up to n marks. 200,000 questions for place n are again 4 · 10^10 steps.

If all raises come before all questions, this approach is excellent: go through the marks once, compute all values, and answer in O(1). That is O(n + q) in total. Here the queries are mixed, so it doesn't work.

#### Space complexity

**O(n)** for the marks.

#### The bridge to the next approach

> "I've moved the work from one side to the other. Value by value: n for a raise, 1 for a question. With marks: 1 for a raise, up to n for a question. A usual way to balance such a pair is to use blocks of √n values."

### Approach 3: Blocks with a pending amount

#### What I say out loud

> "I cut the array into blocks of √n values. If a raise covers a whole block, I don't touch its values. I note at the block: everybody here gets u more. At the ends of the range I raise single values. The current value is then the stored value plus the note of its block."

#### Intuition

```text
position         1    2 |  3    4 |  5    6 |  7    8
stored value     3    3 |  4   15 |  2    1 |  5    3
pending            0    |    1    |   10    |   10

value at 4  =  15 + 1  =  16
value at 8  =   3 + 10 =  13
```

This is the state after both raises of Example 2. Notice the block with the positions 3 and 4. The first raise covered it completely, so its 1 is in the note. The second raise covered only position 4, so its 10 is in the stored value. Both ways count.

An amount that is noted at a group and not yet given to the members is called **pending** or lazy.

#### Algorithm

1. Let `size` be √n, rounded down. With places counted from 0, place i belongs to block `i / size`.
2. For a raise: start at the left end. If a block starts here and ends inside the range, add u to its `pending` and jump behind it. Otherwise add u to this one value and go one step.
3. For a question: print `x[i] + pending[i / size]`.

#### Why it is correct

**Invariant:** the current value of place i is `x[i] + pending[i / size]`. A raise covers each place of the range once, either alone or with its whole block. Either way, this sum grows by u. For a place outside the range, neither part changes: its block is only noted if it lies completely inside the range.

#### Dry run

Example 2, `size` = 2.

| Query | Steps | Output |
|---|---|---|
| `1 2 5 1` | place 2 becomes 3, block 2 gets pending 1, place 5 becomes 2 | |
| `2 5` | 2 + 0 | 2 |
| `1 4 8 10` | place 4 becomes 15, block 3 gets pending 10, block 4 gets pending 10 | |
| `2 4` | 15 + 1 | 16 |
| `2 1` | 3 + 0 | 3 |
| `2 8` | 3 + 10 | 13 |

#### Java code

```java title="Approach 3: blocks with a pending amount"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), q = read(in);
        int size = (int) Math.sqrt(n);                      // values per block
        long[] x = new long[n];                             // places from 0
        for (int i = 0; i < n; i++) x[i] = read(in);
        long[] pending = new long[n / size + 1];            // pending[b] = still to be added to all of block b

        StringBuilder out = new StringBuilder();
        for (int t = 0; t < q; t++) {
            if (read(in) == 1) {
                int i = read(in) - 1, r = read(in) - 1, u = read(in);
                while (i <= r) {
                    if (i % size == 0 && i + size - 1 <= r) {   // a whole block lies in the range
                        pending[i / size] += u;
                        i += size;
                    } else {
                        x[i] += u;
                        i++;
                    }
                }
            } else {
                int i = read(in) - 1;
                out.append(x[i] + pending[i / size]).append('\n');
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

**O(n + q · √n).** A question is O(1). For n = 200,000 the blocks have 447 values, and the longest raise takes 1,337 steps. With 200,000 of them that is 267,400,000 steps.

By the rough rule of 10^8 simple steps per second, that is over the limit. On my laptop, an input with 196,000 such raises and 4,000 questions took about 0.45 seconds in four runs with JDK 17, including the start of the JVM. So it may pass, but without much room.

#### Space complexity

**O(√n)** besides the values: 448 pending amounts.

#### The bridge to the next approach

> "That's still a thousand steps for a raise. Back to the marks, because there a raise costs only two writes. What was slow? Adding up the first k marks. So in terms of marks, the problem reads: change one number, and ask for the sum of the first k numbers. That is a prefix sum with changes. A Fenwick tree does both in log n steps."

### Approach 4: Marks in a Fenwick tree (recommended)

#### What I say out loud

> "I keep the starting values as they are. The marks go into a Fenwick tree. A raise is two changes: +u at a, −u at b + 1. A question is one prefix sum up to k, plus the starting value. If b + 1 is behind the array, the loop doesn't start, and that's right."

#### Intuition

A short recap of the **[[a12-fenwick|Fenwick tree]]**; [[cses-dynamic-range-sum-queries|Dynamic Range Sum Queries]] builds it up from zero. Cell i stores the sum of a block that ends at i. The block has `i & -i` places, the largest power of two that divides i. For a prefix sum, I add cell i and go to `i - (i & -i)`. For a change, I correct cell i and go to `i + (i & -i)`.

What's new here is what I put in: not the values, but the marks. Changing a range and asking for a place turns into changing two places and asking for a prefix.

```mermaid title="The raise 1 2 5 1 in the tree: cells after both marks, n = 8"
flowchart LR
    U1["+1 at place 2"] --> C2["cell 2: 1"]
    C2 --> C4["cell 4: 1"]
    C4 --> C8["cell 8: 1 − 1 = 0"]
    U2["−1 at place 6"] --> C6["cell 6: −1"]
    C6 --> C8
```

Notice cell 8. It covers all places from 1 to 8, so it contains both marks, and they cancel out. That is right, because place 8 is behind the range and gets nothing. Cell 4 covers only the places 1 to 4 and contains only the first mark.

#### Algorithm

1. Read the starting values into `x`. The tree starts with zeros, as there are no marks yet.
2. For `1 a b u`: `add(a, u)` and `add(b + 1, -u)`.
3. For `2 k`: print `x[k] + prefix(k)`.

#### Why it is correct

Two facts together:

- The sum of the marks up to k is the total raise at place k. Approach 2 showed this with the three cases k < a, a ≤ k ≤ b and k > b.
- `prefix(k)` returns exactly this sum. The blocks it visits lie next to each other and cover the places 1 to k once, and `add` corrects every block that contains the changed place. The proof is on [[cses-dynamic-range-sum-queries|Dynamic Range Sum Queries]].

**The mark behind the array:** if b = n, the second mark belongs to place n + 1. It would only count for places k > n, and there are none. So it may be left out. In the code, the condition `i < tree.length` is false at once, and nothing happens.

**The 25-second version to say to the interviewer:**

> "If I draw how much each position is raised, one query changes the height at only two places: up by u at a, down by u behind b. I store these two differences. The raise at k is the sum of all differences up to k. Before a the sum has nothing, inside the range it has u, behind it u minus u. So a range change becomes two point changes, and a point question becomes a prefix sum. The Fenwick tree does each in log n."

#### Dry run

Example 2. The last column shows the cells 1 to 8 whenever they change.

| Query | Cells visited | Result | Cells 1 to 8 |
|---|---|---|---|
| `1 2 5 1` | +1 in the cells 2, 4, 8; −1 in the cells 6, 8 | | `0 1 0 1 0 -1 0 0` |
| `2 5` | cell 5 (0), cell 4 (1) | 1 + 1 = 2 | |
| `1 4 8 10` | +10 in the cells 4, 8; place 9 is outside | | `0 1 0 11 0 -1 0 10` |
| `2 4` | cell 4 (11) | 5 + 11 = 16 | |
| `2 1` | cell 1 (0) | 3 + 0 = 3 | |
| `2 8` | cell 8 (10) | 3 + 10 = 13 | |

The raise `1 4 8 10` touched two cells instead of five values.

#### Java code

```java title="Approach 4: marks in a Fenwick tree (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), q = read(in);
        int[] x = new int[n + 1];                           // the starting values, never changed
        for (int i = 1; i <= n; i++) x[i] = read(in);
        long[] tree = new long[n + 1];                      // Fenwick tree over the marks, all 0 at first

        StringBuilder out = new StringBuilder();
        for (int t = 0; t < q; t++) {
            if (read(in) == 1) {
                int a = read(in), b = read(in), u = read(in);
                add(tree, a, u);                            // from place a on: u more
                add(tree, b + 1, -u);                       // from place b + 1 on: no longer
            } else {
                int k = read(in);
                out.append(x[k] + prefix(tree, k)).append('\n');
            }
        }
        System.out.print(out);
    }

    /** Adds change to the mark at this place. Does nothing if the place is behind the array. */
    static void add(long[] tree, int place, long change) {
        for (int i = place; i < tree.length; i += i & -i) tree[i] += change;
    }

    /** The sum of the marks at the places 1..place. */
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

You could also put the starting values into the tree, as differences between neighbours. Then `x` is not needed. I keep them apart, because it saves the build and one possible mistake.

#### Time complexity

**O(n + q log n).** Reading the values takes O(n). For n = 200,000, one `add` visits at most 18 cells. The two marks of a raise together visit at most 35. A prefix sum visits at most 17. So 200,000 queries take at most 7 · 10^6 steps, far below the rough 10^8 per second.

#### Space complexity

**O(n)**: the tree has n + 1 `long` values, about 1.6 MB, plus 0.8 MB for the starting values.

#### The bridge to the next approach

> "This is what I'd hand in. It works because I can add up the marks and cancel a raise with a negative mark. If a change were 'set the whole range to at least u', there would be nothing to cancel. A tree over the array can note an amount directly at the range, without a counter-mark."

### Alternative: Segment tree, read from the leaf upwards

#### What I say out loud

> "I build a binary tree over the array. A node stands for a range of positions. A raise is noted at a few nodes that cover the range exactly. For a question I start at the leaf and climb to the root, and add up all notes on the way."

#### Intuition

This is Approach 3 with blocks of all sizes. Each node has a pending amount. The nodes above a leaf are exactly the blocks that contain this position. The picture shows the question `2 8` after both raises.

```mermaid title="The question 2 8: from leaf 15 up to the root"
flowchart BT
    L["leaf 15, position 8: 3"] --> P["node 7, positions 7–8: 0"]
    P --> H["node 3, positions 5–8: 10"]
    H --> R["node 1, positions 1–8: 0"]
```

The sum on this way is 3 + 0 + 10 + 0 = 13. The starting value lies in the leaf, and the raise by 10 was noted once at node 3 for four positions.

Node v has the parent v / 2 and the children 2v and 2v + 1. The lesson [[a12-segment-trees|Segment trees]] explains this layout.

#### Algorithm

1. Take the smallest power of two that is at least n as the number of leaves. Write the starting values into the leaves; all other nodes are 0.
2. For a raise: start with the leaves l and r. If l is a right child, its parent also covers a place outside. So add u to node l and move l one to the right. If r is a left child, do the same to the left. Then go up one level. Stop when l has passed r.
3. For a question: add up the leaf of k and all nodes above it.

#### Why it is correct

The chosen nodes cover the range without gaps and without overlap: at each level, a node at the border is taken if its parent would stick out, and the rest consists of complete pairs. So exactly one chosen node lies on the way from each leaf of the range to the root, and none on the way from a leaf outside. The sum on this way therefore grows by u exactly for the positions in the range.

#### Dry run

Example 2, with 8 leaves: position p is node 7 + p.

| Query | Nodes | Output |
|---|---|---|
| `1 2 5 1` | leaf 9 becomes 3, leaf 12 becomes 2, node 5 (positions 3–4) becomes 1 | |
| `2 5` | leaf 12 (2), nodes 6, 3, 1 (0) | 2 |
| `1 4 8 10` | leaf 11 becomes 15, node 3 (positions 5–8) becomes 10 | |
| `2 4` | leaf 11 (15), node 5 (1), nodes 2, 1 (0) | 16 |
| `2 1` | leaf 8 (3), nodes 4, 2, 1 (0) | 3 |
| `2 8` | leaf 15 (3), node 7 (0), node 3 (10), node 1 (0) | 13 |

#### Java code

```java title="Alternative: segment tree, read from the leaf upwards"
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
        long[] node = new long[2 * leaves];                 // node[v] = added to every leaf below v
        for (int i = 0; i < n; i++) node[leaves + i] = read(in);

        StringBuilder out = new StringBuilder();
        for (int t = 0; t < q; t++) {
            if (read(in) == 1) {
                int a = read(in), b = read(in), u = read(in);
                raise(node, leaves + a - 1, leaves + b - 1, u);
            } else {
                long value = 0;
                for (int v = leaves + read(in) - 1; v >= 1; v /= 2) value += node[v];
                out.append(value).append('\n');
            }
        }
        System.out.print(out);
    }

    /** Adds u to the leaves l..r by noting it at few nodes that cover exactly these leaves. */
    static void raise(long[] node, int l, int r, int u) {
        while (l <= r) {
            if (l % 2 == 1) node[l++] += u;                 // a right child: its parent reaches too far left
            if (r % 2 == 0) node[r--] += u;                 // a left child: its parent reaches too far right
            l /= 2;
            r /= 2;
        }
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n + q log n).** For n = 200,000 there are 262,144 leaves and 19 levels. A raise notes u at no more than two nodes per level. A question reads 19 nodes.

#### Space complexity

**O(n)**: 524,288 `long` values, about 4.2 MB.

## 5. Comparison table

n = number of values, q = number of queries. No approach depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Raise value by value | O(n + q + sum of the range lengths) | O(n · q) | O(1) |
| 2. Two marks per raise | O(n + q + sum of the places k asked) | O(n · q) | O(n) |
| 3. Blocks with a pending amount | O(n + q · √n) | O(n + q · √n) | O(√n) |
| 4. Marks in a Fenwick tree | O(n + q log n) | O(n + q log n) | O(n) |
| Alternative: segment tree | O(n + q log n) | O(n + q log n) | O(n) |

The array of values and the output are not counted here.

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Raise value by value | Shortest code, question in one read | A raise can cost n steps | If ranges are short |
| 2. Two marks per raise | Raise in two writes | A question can cost n steps | If all raises come before all questions: one pass is enough |
| 3. Blocks with a pending amount | Easy to explain; question in two reads | About a thousand steps for a long raise | If questions are far more frequent than raises |
| 4. Marks in a Fenwick tree | Short, fast, little memory | Needs changes that can be cancelled | The answer in an interview |
| Alternative: segment tree | Also works for "set to at least u" and similar changes | More code and memory | If a change can't be cancelled by a second mark |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 4. Say first that a raise is only two facts, and draw the marks. Then say "prefix sum with changes" and name the Fenwick tree.

**Is it optimal?** In the worst case the input has to be read, which is O(n + q). The Fenwick tree adds a factor of at most 35 small steps per query. Below that there is nothing to gain here.

**When another one is better in practice:** if all raises come first, Approach 2 with a single pass is linear and shorter. If the changes are maximums instead of additions, take the segment tree.

**Where to stop:** after Approach 4. If you know the Fenwick tree, you can skip the blocks and mention them in one sentence.

## 7. Interview script: code it and test it

### What I say while coding

> "`x` keeps the starting values. I never write to it again."

> "The tree holds marks. At the start there are none, so I don't have to build anything."

> "The second mark goes to b + 1, not to b. Position b still gets the raise."

> "If b is n, then b + 1 is behind the array. The loop condition catches that, so I need no `if`."

> "u fits into an `int`, and so does −u. The tree needs `long`, because many raises add up."

> "The number of values per line depends on the first one. I read the type first and then the rest."

### Testing out loud

**A normal case, Example 1:** the first question reads cell 4 with 0, so the answer is 5. After the raise 2 to 5 by 1, cell 4 holds 1, so the answer is 6. Correct.

**Overlapping raises, Example 2:** position 4 is asked after both raises. Cell 4 holds 11, and 5 + 11 = 16. All four answers are `2 16 3 13`. Correct.

**One position, `1` with `1 1 1 1` and `2 1`:** the mark +1 goes to cell 1, and the second mark would be at place 2, outside. It prints `2`. Correct. This is also one of the official tests.

**A raise of a single position, `4 4 4` with `1 2 2 5`:** cell 2 gets +5 and cell 3 gets −5. Position 1 reads cell 1 (0), position 2 reads cell 2 (5), position 3 reads the cells 3 and 2 (−5 + 5 = 0). It prints `4 9 4`. Correct.

**The whole array, `1 2 3` with `1 1 3 7`:** the cells 1 and 2 get +7, and the mark at place 4 is left out. Position 3 reads cell 3 (0) and cell 2 (7). It prints `8` for position 1 and `10` for position 3. Correct.

**A question before any raise, `1 2 3` with `2 1` and `2 3`:** all cells are 0. It prints `1` and `3`. Correct.

**Values above `int`, two values of 10^9 and two raises by 10^9:** cell 2 holds 2,000,000,000. It prints `3000000000`. Correct.

**Only raises, `1 2` with `1 1 2 5`:** nothing is printed. Correct.

**Official tests:** the site stores two small CSES tests for this problem, one with n = 8 and 900 queries, and the one with a single position. All programs on this page pass both. As that is little, I also raised every range of small random arrays and asked for every position each time. Approaches 3 and 4 and the alternative also ran with n = q = 200,000, among them 199,999 raises of the whole array by 10^9.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | Raises add up, size of the values |
| Value by value | 2 min | One sentence and the cost |
| Two marks | 8 min | Draw the steps, prove the three cases |
| Balance | 4 min | Blocks, in words only |
| Fenwick tree | 6 min | "Prefix sum with changes", both loops |
| Code | 7 min | Two marks, one prefix sum |
| Test | 5 min | Overlap, single position, b = n, large values |
| Challenges and follow-ups | 8 min | Range sums, other operations |
| Reserve | 2 min | |

**Where the time should go:** into the drawing with the marks. If the three cases are understood, the rest is known material.

**If you get stuck:**

1. Write down the total raise per position after two queries, as a row of numbers. Mark the places where it changes.
2. If you have the marks but the question is too slow, say the task again in terms of marks: "change one number, sum up the first k".
3. If you can't remember the Fenwick tree, write the blocks with a pending amount. It is a complete solution with √n steps per raise.

## 9. Interviewer challenges

### About the idea

#### Why does the second mark go to b + 1 and not to b?

**What they are testing:** whether you know exactly what a mark means.

**How to reason:** the sum for place k contains the mark at k itself. Which is the first place where the raise must be gone?

**What I say:** "A mark at place p counts for p and all places behind it. Position b still belongs to the range, so there the raise must be complete. The first position without it is b + 1. With the mark at b, I'd lose the raise for the last position. In Example 2, the output would start with 1 instead of 2, and it would end with 3 instead of 13."

**Nuance:** Example 1 doesn't show this mistake, since it only asks for position 4 in the middle of the range.

#### You had a Fenwick tree for sums of ranges. Now it answers single values. What changed?

**What they are testing:** whether you see the connection between the two problems, or have learned two separate tricks.

**How to reason:** say in both cases what is stored, what is changed, and what a prefix sum means.

**What I say:** "The tree is the same, only its content is different. If it stores values, one change is one value, and a prefix sum is a sum of values. If it stores differences, a prefix sum is one value. So a question for a value is cheap, and a change of a range is two changes. The code of `add` and `prefix` is the same, character by character."

**Nuance:** with differences in the tree, the sum of a range is not one prefix sum any more. Then a second tree is needed.

#### Could you use the marks for "multiply the range by u"?

**What they are testing:** whether you know which property of the operation you use.

**How to reason:** what cancels a change behind the range?

**What I say:** "I need an operation that can be undone and whose order doesn't matter. For addition, −u cancels +u. For XOR, a value cancels itself, so it works with two equal marks. For multiplication I'd have to divide by u. With whole numbers that grow without a limit, this isn't practical. Modulo a prime it works, if u is not a multiple of the prime. For 'set to at least u' there is no way to cancel, so I'd use the segment tree."

**Nuance:** mixing additions and multiplications is harder, because their order matters. Then a segment tree has to hand its notes down before it takes a new one.

### About the costs

#### Can you get rid of the log factor?

**What they are testing:** whether you ask about the situation before you optimize.

**How to reason:** are the queries really mixed? Do I know them in advance?

**What I say:** "If all raises come first, yes: two marks each, one pass, and then every question is one read. With mixed queries, the log factor means at most 35 steps, and the whole program needs a few million. Reading a million numbers is work of the same size. So I'd stop here."

**Nuance:** there is also the plain choice of balance. Blocks give a question in two reads, and pay with up to about 1,300 steps per raise.

## 10. Follow-up questions the interviewer might ask

**"Now a question asks for the sum of a range instead of one value."**
Use two Fenwick trees over marks, or a segment tree that stores sums and pending amounts. O(log n) per query, O(n) space. See [[cses-range-updates-and-sums|Range Updates and Sums]].

**"All raises are known before the first question."**
Two marks per raise, then one pass from left to right. O(n + q) time, O(n) space. [[nc-car-pooling|Car Pooling]] is of this kind.

**"A change replaces all values in the range by u."**
Marks don't work, because a replacement forgets the old values. Use a segment tree and store the number of the query next to each note. For a question, the newest note on the way from the leaf to the root wins. O(log n) per query, O(n) space.

**"The array is a tree, and a change raises a whole subtree."**
Number the nodes in depth-first order, so that each subtree is a range. Then this solution works unchanged. O(log n) per query, O(n) space. [[cses-path-queries|Path Queries]] does this.

**"It is a grid, and a change raises a rectangle."**
Four marks, one at each corner, in a two-dimensional Fenwick tree. O(log² n) per query and O(n²) space for an n × n grid. [[cses-forest-queries-ii|Forest Queries II]] shows this tree.

**"The positions go up to 10^9, but there are only 200,000 queries."**
Read all queries first. Only the places a, b + 1 and k matter, so number these from 1 to at most 400,000. Then use the same tree. O(q log q) time, O(q) space.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Looking for a structure for ranges first.** The step that helps is to say the problem again with differences. After that, a known tool fits.
- **Treating the tree as an array of raises.** `tree[k]` is a sum of marks over one block, not the raise at k. Printing `x[k] + tree[k]` gives `1` instead of 2 for the first question of Example 2, and the other three answers are right by luck (verified).
- **Asking for a range sum by habit.** `prefix(k) - prefix(k - 1)` is the mark at k, not the raise. Example 2 then gives `1 15 3 3` (verified).

### Implementation mistakes

> [!MISTAKE] The second mark at b instead of b + 1
> Example 2 prints `1 16 3 3` instead of `2 16 3 13` (verified). Both wrong answers belong to the last position of a range. Example 1 doesn't show the mistake.

- **No second mark.** For Example 1 the output is still right. For the array `1 1 1 1` with `1 2 3 5`, `2 3`, `2 4`, the program prints `6 6` instead of `6 1` (verified). Always ask for a position behind the range.
- **Forgetting the starting value.** Example 1 prints `0 1` instead of `5 6` (verified).
- **`int` in the tree.** Two raises by 10^9 on the value 10^9 give `-1294967296` instead of 3000000000 (verified).
- **No room for the mark at n + 1.** In Approach 2, an array with only n + 1 places ends with an `ArrayIndexOutOfBoundsException` for Example 2 (verified). In the Fenwick tree the loop condition takes care of it.
- **In the block solution: jumping without a look at the end.** If you only check that a block starts here, then after `1 2 5 1` in Example 2 the question `2 6` gives `2` instead of 1 (verified).
- **Reading four numbers for every line.** A question has only one number after the type. The rest of the input would be shifted.

## 12. Pattern recognition

**The pattern:** a change of a whole range is two changes in the differences. If changes and questions are mixed, keep the differences in a structure for prefix sums.

**Signals in the problem statement:**

- "Increase each value in the range".
- Questions about single positions.
- Changes and questions in any order.
- The change is an addition, or something else that can be cancelled.

**Related problems in this list:**

- [[cses-dynamic-range-sum-queries|Dynamic Range Sum Queries]]: the opposite task, with the full explanation of the Fenwick tree.
- [[cses-range-updates-and-sums|Range Updates and Sums]]: ranges in both kinds of queries.
- [[cses-path-queries|Path Queries]]: the same solution, on a tree instead of an array.
- [[nc-car-pooling|Car Pooling]]: marks at the start and the end, with all changes known first.
- [[cses-forest-queries-ii|Forest Queries II]]: the Fenwick tree in two directions.

**Takeaway:** if a change is wide and its content is small, store where it begins and where it ends.

## 13. 60-second revision card

**Key insight:** raising a range by u is +u at a and −u at b + 1. The raise at k is the sum of all marks up to k.

**Invariant:** the current value at k is `x[k]` plus the sum of the marks at the places 1 to k. The Fenwick tree holds the marks.

**Complexity:** O(log n) per query, O(n) space.

**Code skeleton:**

```java title="Range Update Queries with marks in a Fenwick tree"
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
        long[] tree = new long[n + 1];                      // sums of marks

        StringBuilder out = new StringBuilder();
        while (q-- > 0) {
            if (read(in) == 1) {
                int a = read(in), b = read(in), u = read(in);
                add(tree, a, u);
                add(tree, b + 1, -u);
            } else {
                int k = read(in);
                out.append(x[k] + prefix(tree, k)).append('\n');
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

- The second mark belongs to b + 1.
- Add the starting value to the sum of the marks.
- Use `long`.
- A question line has only two numbers.

**What to say in one breath:** "A raise changes the height at two places only: up at a, down behind b. I store these differences. The raise at k is the sum of all differences up to k: nothing before the range, u inside, zero behind it. So I need single changes and prefix sums, and a Fenwick tree does both in log n steps. The answer is the starting value plus this sum."
