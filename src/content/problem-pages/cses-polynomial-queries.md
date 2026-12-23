---
problemId: cses-polynomial-queries
title: Polynomial Queries
source: cses
sourceUrl: https://cses.fi/problemset/task/1736
difficulty: hard
patterns: [range-queries, segment-tree, lazy-propagation, fenwick-tree]
relatedLessons: [a12-segment-trees, a12-fenwick, a2-difference-arrays, a2-prefix-suffix, a1-time-complexity]
companies: []
timeToSolve: 45
---

## 1. Problem restatement

You get an array of n integers and q queries, which must be handled in the given order. There are two kinds:

- `1 a b`: add 1 to the value at position a, 2 to the next one, 3 to the one after it, and so on, up to position b.
- `2 a b`: print the sum of the values from position a to position b.

Positions count from 1, and both ends belong to the range.

**Example 1** (the CSES example)

```text
Input                 Output
5 3
4 2 3 1 7
2 1 5                 17
1 1 5
2 1 5                 32
```

The sum of all values is 17. The change adds 1 + 2 + 3 + 4 + 5 = 15, so the second answer is 32.

**Example 2** (an extra example)

- Input: `8 4`, then the array `3 2 4 5 1 1 5 3`, then `1 2 8`, `1 4 7`, `2 3 6`, `2 8 8`
- Output: `31`, `10`
- Why: the first change adds 1, 2, …, 7 to the positions 2 to 8. The array is then 3 3 6 8 5 6 11 10. The second change adds 1, 2, 3, 4 to the positions 4 to 7, which gives 3 3 6 9 7 9 15 10. The positions 3 to 6 hold 6 + 9 + 7 + 9 = 31, and position 8 holds 10.

**What the problem statement guarantees**

- 1 ≤ n, q ≤ 2 · 10^5.
- 1 ≤ t_i ≤ 10^6, where t_i are the starting values.
- 1 ≤ a ≤ b ≤ n, so no range is empty.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. You should have solved a problem before in which the same number is added to a whole range. Here the numbers differ from position to position, and the question is what is still regular about them.

**How to practise**

1. Set a timer for 45 minutes and talk out loud.
2. Write the direct solution and count its steps for n = q = 200,000.
3. Add 1, 2, …, 7 to the positions 2 to 8. Which numbers do the positions 5 to 8 get? How would you tell them to somebody in a few words?
4. Now also add 1, 2, 3, 4 to the positions 4 to 7. Which numbers did the positions 5 and 6 get in total? Is that still easy to describe?
5. Test with both examples, and with the same change twice.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Take a group of neighbours in the middle of a changed range. It gets, for example, 4, 5, 6, 7. Two numbers describe this list completely, however long it is. What happens to these two numbers if a second change hits the same group?

> [!HINT] Hint 2: the kind of tool you need
> Use a segment tree with lazy propagation: if a change covers the block of a node, correct the sum of the node and leave a note for its children. The note is a pair: the amount for the first place of the block, and the step from place to place.

> [!HINT] Hint 3: almost the whole plan
> A block that starts at position l and lies completely in a changed range a to b gets the first amount l − a + 1 and the step 1. For a block of len places, a note (f, s) adds f · len + s · len · (len − 1) / 2 to the sum. Two notes are combined by adding the first amounts and adding the steps. When a note goes down, the left child gets (f, s). The right child starts later, so it gets (f + s · length of the left half, s).

**Check yourself before revealing the walkthrough**

- [ ] Example 1 gives 17, 32, and Example 2 gives 31, 10
- [ ] The same change twice gives steps of 2
- [ ] I can say what the right half of a block gets, and why
- [ ] I can say how large the sum can become

## 3. Interview script: understand the problem (≈4 min)

**Me:** A change adds 1, 2, 3 and so on. Does the counting start at position a, or at position 1?

**Interviewer:** At a. Position a always gets 1.

**Me:** So position i gets i − a + 1. That depends on where the change starts. Let me draw Example 2.

```text
position           1    2    3    4    5    6    7    8
start              3    2    4    5    1    1    5    3
change 2..8        .    1    2    3    4    5    6    7
change 4..7        .    .    .    1    2    3    4    .
total added        0    1    2    4    6    8   10    7
now                3    3    6    9    7    9   15   10
```

**Me:** Within the positions 4 to 7, the total is 4, 6, 8, 10. That's again a regular list: start with 4, then always 2 more. At position 8 it breaks, because the second change has ended.

**Interviewer:** Is it always like that?

**Me:** A list with a fixed step between neighbours is called an **arithmetic progression**. If I add two of them place by place, the steps are added too, so the result has a fixed step again. As long as I look at a block that lies completely inside or outside of each change, the total is a progression. That looks useful.

**Interviewer:** And how large can the numbers get?

**Me:** One change adds up to 200,000 to a single value. With 200,000 changes that's 4 · 10^10. And one change adds up to 1 + 2 + … + 200,000 = 20,000,100,000 to the sum of the array. Times 200,000 changes, that's about 4 · 10^15. So `long` is needed, and it's enough.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| n, q ≤ 2 · 10^5 | Changing value by value can take 4 · 10^10 steps. I need about log n steps per query. |
| t_i ≤ 10^6 | The start contributes at most 2 · 10^11. The changes contribute up to about 4 · 10^15. That fits in `long`, not in `int`. |
| 1 ≤ a ≤ b ≤ n | No empty range. |
| Time limit 1 s | Up to 800,002 numbers to read, so fast input matters. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| The count starts at 1 at position a of each change | A block in the middle of the range starts with a larger number, l − a + 1. |
| Changes and questions come in any mixture | I can't collect all changes first and work them out in one pass. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| A question sees all changes before it, and none after it | The example shows it. |
| There may be no question at all | Then the program prints nothing. |

### Edge cases I will keep in mind

- One value, which is changed twice.
- A change of a single position in the middle: the neighbours must not change.
- The same change twice: the step becomes 2.
- A change inside a range that was changed before.
- The largest possible sum.
- Only changes and no question.

## 4. Think out loud: from first idea to best solution

> "Carrying out a change is expensive because of its length. With equal amounts, I would leave a note 'everybody gets x more' at a whole block. Here the amounts differ, but within a block they are a progression: a first amount and a step. So my note has two numbers. I have to check three things: how much the sum of the block grows, how two notes are combined, and how a note is split between two halves."

### Approach 1: Change value by value (too slow)

#### What I say out loud

> "I walk from a to b and add 1, 2, 3 and so on. A question walks over the range and adds up."

#### Intuition

This is the problem statement as a program. Nothing is postponed.

#### Algorithm

1. Read the values into a `long` array.
2. For `1 a b`: add i − a + 1 to each place i from a to b.
3. For `2 a b`: add up the places a to b.

#### Why it is correct

For i = a the amount is 1, and it grows by 1 with each place. That is the change from the statement. The array holds the current values after every query.

#### Dry run

Example 2.

| Query | Array afterwards | Output |
|---|---|---|
| start | `3 2 4 5 1 1 5 3` | |
| `1 2 8` | `3 3 6 8 5 6 11 10` | |
| `1 4 7` | `3 3 6 9 7 9 15 10` | |
| `2 3 6` | 6 + 9 + 7 + 9 | 31 |
| `2 8 8` | 10 | 10 |

#### Java code

```java title="Approach 1: change value by value (only for small inputs)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), q = read(in);
        long[] t = new long[n + 1];                         // places 1..n
        for (int i = 1; i <= n; i++) t[i] = read(in);

        StringBuilder out = new StringBuilder();
        for (int k = 0; k < q; k++) {
            int type = read(in), a = read(in), b = read(in);
            if (type == 1) {
                for (int i = a; i <= b; i++) t[i] += i - a + 1;     // 1 for place a, 2 for the next, ...
            } else {
                out.append(sumEach(t, a, b)).append('\n');
            }
        }
        System.out.print(out);
    }

    static long sumEach(long[] t, int a, int b) {
        long total = 0;
        for (int i = a; i <= b; i++) total += t[i];
        return total;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

`StreamTokenizer` is much faster than `Scanner`. All answers go into one `StringBuilder`, because printing line by line is slow.

#### Time complexity

**O(n · q)** in the worst case. Every query costs b − a + 1 steps, so 200,000 queries on the whole array are 4 · 10^10 steps. At a rough 10^8 simple steps per second, that is several minutes.

#### Space complexity

**O(n)** for the values as `long`. The text to be printed needs O(q), here and in all other approaches.

#### The bridge to the next approach

> "I write 200,000 amounts, but the query consists of two numbers. For a block in the middle, I could say: 'the first of you gets 4, and each next one gets 1 more'. That's two numbers for a whole block. And the sum of such a list has a formula. So I leave a note at the block."

### Approach 2: Blocks with a progression as a note

#### What I say out loud

> "I cut the array into blocks of about √n values. For each block I store the true sum and a note with two numbers: `first` for the first place, and `step`. If a change covers a whole block, I correct these three numbers. At the ends of the range I change single values."

#### Intuition

**The sum of a progression.** The list f, f + s, f + 2s, … with len numbers has two parts: f for every place, and the steps 0, 1, 2, …, len − 1 times s.

```text
f = 4, s = 2, len = 4

place in block      0    1    2    3
f part              4    4    4    4         4 * 4           = 16
s part              0    2    4    6         2 * (0+1+2+3)   = 12
together            4    6    8   10                           28
```

The sum 0 + 1 + … + (len − 1) is len · (len − 1) / 2. So the block grows by f · len + s · len · (len − 1) / 2.

**Combining two notes.** One note gives f + s · j to the place j of the block, and another one gives f' + s' · j. Together this is (f + f') + (s + s') · j. So the first amounts are added, and the steps are added.

**Example 2 after both changes, with blocks of two:**

```text
position           1    2  |   3    4  |   5    6  |   7    8
stored value       3    3  |   4    6  |   1    1  |   9    3
note (first, step)   none  |   (2, 1)  |   (6, 2)  |   (6, 1)
true value         3    3  |   6    9  |   7    9  |  15   10
total                 6    |    15     |    16     |    25
```

Notice block 3, the positions 5 and 6. The first change gave it 4 and 5, so the note (4, 1). The second one gave it 2 and 3, so (2, 1). Together that is (6, 2), which means 6 and 8.

#### Algorithm

1. Let `size` be √n, rounded down. With places counted from 0, place i belongs to block `i / size`.
2. Walk through the range from the left. If a block starts here and ends inside the range, handle the whole block and jump behind it. Otherwise handle one place.
3. A change gives a whole block the note (i − a + 1, 1), where i is its first place, and corrects the total with the formula. For a single place it adds i − a + 1 to the value and to the total.
4. A question adds the total of a whole block. For a single place it adds the stored value plus `first + step * (place in the block)`.

#### Why it is correct

**Invariant:** the true value at place i is `t[i] + first[k] + step[k] * (i % size)`, where k is its block. And `total[k]` is the sum of the true values of the block.

A change of a whole block adds i − a + 1 to its first place and 1 more to each next one, so exactly the note (i − a + 1, 1). A change of a single place adds the amount to the stored value. In both cases the total grows by the same amount as the values.

Here a note doesn't have to be carried out before single values are changed. All changes are additions, and for additions the order doesn't matter.

#### Dry run

Example 2, `size` = 2. The lists show the blocks 1 to 4.

| Query | What happens | Totals | Notes |
|---|---|---|---|
| start | | 5, 9, 2, 8 | none |
| `1 2 8` | place 2 gets 1; block 2 gets (2, 1), block 3 gets (4, 1), block 4 gets (6, 1) | 6, 14, 11, 21 | none, (2, 1), (4, 1), (6, 1) |
| `1 4 7` | place 4 gets 1; block 3 gets (2, 1); place 7 gets 4 | 6, 15, 16, 25 | none, (2, 1), (6, 2), (6, 1) |
| `2 3 6` | total of block 2 and of block 3: 15 + 16 = **31** | | |
| `2 8 8` | place 8: 3 + 6 + 1 · 1 = **10** | | |

#### Java code

```java title="Approach 2: blocks with a progression as a note"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), q = read(in);
        int size = (int) Math.sqrt(n);                      // values per block
        long[] t = new long[n];                             // stored values, places from 0
        long[] total = new long[n / size + 1];              // total[k] = the true sum of block k
        long[] first = new long[n / size + 1];              // the first value of block k is owed first[k],
        long[] step = new long[n / size + 1];               // and each further value step[k] more
        for (int i = 0; i < n; i++) {
            t[i] = read(in);
            total[i / size] += t[i];
        }

        StringBuilder out = new StringBuilder();
        for (int j = 0; j < q; j++) {
            int type = read(in), a = read(in) - 1, b = read(in) - 1;
            long answer = 0;
            int i = a;
            while (i <= b) {
                int k = i / size;
                if (i % size == 0 && i + size - 1 <= b) {   // a whole block lies in the range
                    if (type == 1) {
                        first[k] += i - a + 1;
                        step[k]++;
                        total[k] += progression(i - a + 1, 1, size);
                    } else {
                        answer += total[k];
                    }
                    i += size;
                } else {
                    if (type == 1) {
                        t[i] += i - a + 1;
                        total[k] += i - a + 1;
                    } else {
                        answer += t[i] + first[k] + step[k] * (i % size);
                    }
                    i++;
                }
            }
            if (type == 2) out.append(answer).append('\n');
        }
        System.out.print(out);
    }

    /** first + (first + step) + (first + 2 step) + ..., count summands. */
    static long progression(long first, long step, long count) {
        return first * count + step * (count * (count - 1) / 2);
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n + q · √n).** For n = 200,000 a block has 447 values, and the longest walk has 1,337 steps, for example for the range 2 to 199,808: 446 single places in the first block, 445 whole blocks, and 446 single places at the end. For 200,000 queries that is about 2.7 · 10^8 steps.

By the rough rule of 10^8 simple steps per second that is too much for one second. In my measurements the program took between 0.32 and 0.65 seconds for two inputs with n = q = 200,000 (random ranges, and ranges over nearly the whole array). These times are from one laptop that was busy with other work, four runs each with JDK 17, including the start of the JVM. I wouldn't rely on it.

#### Space complexity

**O(n)** for the values and **O(√n)** for the totals and notes.

#### The bridge to the next approach

> "The note works for a block of any length. What costs time is the number of blocks: hundreds per query. In a segment tree a range is made of at most two blocks per level. So I put my note at the nodes of a tree. One question is new: a note at a node must be split between the two halves when a query goes below it. What does the right half get?"

### Approach 3: Lazy segment tree with (first, step) (recommended)

#### What I say out loud

> "I use a segment tree with sums. If a change covers the block of a node, I correct its sum with the formula and add a pair (first, step) to its note. The children learn about it only when a query goes below the node. The left child gets the same pair. The right child begins later in the progression, so its first amount is larger by the step times the length of the left half."

#### Intuition

In a [[a12-segment-trees|segment tree]], each node stands for a block, and its two children for the two halves of it. With **lazy propagation**, a change stops at the few largest nodes that lie completely in the range, and leaves a note there for the nodes below. A note means: *my own sum is already right, but my children haven't been told yet.* [[cses-range-updates-and-sums|Range Updates and Sums]] explains this technique from the beginning. Here only the content of the note is new.

**What a node gets.** The change `1 2 8` of Example 2 is made of three nodes. Each starts at a different point of the same list.

```text
position            2  |   3    4  |   5    6    7    8
amount              1  |   2    3  |   4    5    6    7
node             node 9|   node 5  |        node 3
note             (1, 1)|   (2, 1)  |        (4, 1)
grows by            1  |     5     |          22
```

A node that covers `from` to `to` begins with `from - a + 1`. The step is always 1.

**The tree after this change:**

```mermaid title="Example 2 after 1 2 8: notes at the nodes 3, 5 and 9 only"
flowchart TD
    A["node 1: 1..8<br/>sum 52"] --> B["node 2: 1..4<br/>sum 20"]
    A --> C["node 3: 5..8<br/>sum 32, note (4, 1)"]
    B --> D["node 4: 1..2<br/>sum 6"]
    B --> E["node 5: 3..4<br/>sum 14, note (2, 1)"]
    C --> F["node 6: 5..6<br/>sum 2, old"]
    C --> G["node 7: 7..8<br/>sum 8, old"]
    D --> H["node 8: 1<br/>sum 3"]
    D --> I["node 9: 2<br/>sum 3, note (1, 1)"]
```

The leaves below the nodes 5, 6 and 7 are not drawn; they are old too. Notice that node 3 has the sum 32, while its children have 2 + 8 = 10. The missing 22 is the note: 4 + 5 + 6 + 7.

**Splitting a note.** The second change `1 4 7` must go below node 3. So its note (4, 1) goes down first.

```text
node 3 gets          4    5    6    7          (4, 1)
                    |_______| |_______|
left child           4    5                    (4, 1)
right child                    6    7          (4 + 2 * 1, 1) = (6, 1)
```

Notice that the step stays the same in both halves. The right half begins two places later, so its first amount is larger by two steps.

#### Algorithm

1. **Build** the tree with the sums. All notes are (0, 0).
2. **`apply(v, length, f, s)`:** the sum grows by f · length + s · length · (length − 1) / 2. Add f to `first[v]` and s to `step[v]`.
3. **`push`:** if there is a note (f, s), apply (f, s) to the left child and (f + left · s, s) to the right child, where `left` is the length of the left half. Then delete the note.
4. **`raise` for a to b:** if the node lies outside, stop. If it lies completely inside, apply (from − a + 1, 1) and stop. Otherwise push, go to both children, and compute the sum again from them.
5. **`query`:** outside: 0. Completely inside: `sum[v]`. Otherwise push, and add the results of both children.

#### Why it is correct

**The note is exact.** In a node that lies completely in the range, the place `from + j` gets (from + j) − a + 1. This is (from − a + 1) + j · 1. So the pair (from − a + 1, 1) describes all amounts of the node.

**The sum is right.** The amounts f, f + s, …, f + (length − 1) · s add up to f · length + s · (0 + 1 + … + (length − 1)), and the bracket is length · (length − 1) / 2.

**Two notes combine into one.** At place j, (f, s) and (f', s') give f + s · j + f' + s' · j = (f + f') + (s + s') · j. This is the pair of the sums.

**The split is right.** The left half has the places 0 to left − 1 of the block, so nothing changes for it. Place j of the right half is place left + j of the block. It gets f + (left + j) · s = (f + left · s) + j · s.

**Invariant:** `sum[v]` is the true sum of the block of v, apart from notes at nodes above v. The four points above keep it true in `apply` and `push`. A question pushes at every node through which it goes down, so there is no note above the nodes that it reads. These nodes don't overlap and cover the range, so the answer is right.

**The 30-second version to say to the interviewer:**

> "Inside a node that is completely covered, the amounts are a progression: they start with from minus a plus 1 and grow by 1. I store the pair 'first and step' as a note. Two progressions added place by place are a progression again, so one pair per node is enough. The sum of a progression has a formula, so I can correct the node's sum in one step. When I go below a node, the left half gets the same pair, and the right half starts later, so its first amount is larger by the length of the left half times the step."

#### Dry run

Example 2. The nodes: 1 (places 1 to 8), 2 (1 to 4), 3 (5 to 8), 4 (1 to 2), 5 (3 to 4), 6 (5 to 6), 7 (7 to 8), and the leaves 8 to 15 for the places 1 to 8. At the start, the sums of the nodes 1 to 7 are 24, 14, 10, 5, 9, 2, 8.

| Query | Step | Nodes afterwards |
|---|---|---|
| `1 2 8` | apply (1, 1) to node 9, length 1: + 1 | node 9: 3 |
| | apply (2, 1) to node 5, length 2: + 5 | node 5: 14, note (2, 1) |
| | apply (4, 1) to node 3, length 4: + 22 | node 3: 32, note (4, 1) |
| | compute again on the way back | node 4: 6, node 2: 20, node 1: 52 |
| `1 4 7` | push (2, 1) at node 5 | node 10: 6, node 11: 8 |
| | apply (1, 1) to node 11 | node 11: 9, node 5: 15 |
| | push (4, 1) at node 3 | node 6: 11, note (4, 1); node 7: 21, note (6, 1) |
| | apply (2, 1) to node 6, length 2: + 5 | node 6: 16, note (6, 2) |
| | push (6, 1) at node 7 | node 14: 11, node 15: 10 |
| | apply (4, 1) to node 14 | node 14: 15, node 7: 25 |
| | compute again on the way back | node 3: 41, node 2: 21, node 1: 62 |
| `2 3 6` | read node 5 and node 6 | 15 + 16 = **31** |
| `2 8 8` | read node 15 | **10** |

The first change visited 7 nodes, the second one 11. Both questions visited 7 nodes.

#### Java code

```java title="Approach 3: lazy segment tree with (first, step) (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static long[] sum;                                      // the true sum of the node's block
    static long[] first, step;                              // owed to the children: first, first + step, ...

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), q = read(in);
        int leaves = 1;
        while (leaves < n) leaves *= 2;
        sum = new long[2 * leaves];
        first = new long[2 * leaves];
        step = new long[2 * leaves];
        build(in, 1, 1, n);

        StringBuilder out = new StringBuilder();
        for (int k = 0; k < q; k++) {
            int type = read(in), a = read(in), b = read(in);
            if (type == 1) raise(1, 1, n, a, b);
            else out.append(query(1, 1, n, a, b)).append('\n');
        }
        System.out.print(out);
    }

    static void build(StreamTokenizer in, int v, int from, int to) throws IOException {
        if (from == to) {
            sum[v] = read(in);
            return;
        }
        int mid = (from + to) / 2;
        build(in, 2 * v, from, mid);
        build(in, 2 * v + 1, mid + 1, to);
        sum[v] = sum[2 * v] + sum[2 * v + 1];
    }

    /** The values in the block of v grow by f, f + s, f + 2s, ... from left to right. */
    static void apply(int v, long length, long f, long s) {
        sum[v] += f * length + s * (length * (length - 1) / 2);
        first[v] += f;
        step[v] += s;
    }

    /** Hands the note of v to its two children. */
    static void push(int v, int from, int mid, int to) {
        if (step[v] == 0) return;                           // every raise brings a step of 1: 0 means no note
        long left = mid - from + 1;
        apply(2 * v, left, first[v], step[v]);
        apply(2 * v + 1, to - mid, first[v] + left * step[v], step[v]);
        first[v] = 0;
        step[v] = 0;
    }

    /** Adds 1 to place a, 2 to place a + 1, ..., up to place b. Node v covers from..to. */
    static void raise(int v, int from, int to, int a, int b) {
        if (b < from || to < a) return;                     // no common place
        if (a <= from && to <= b) {
            apply(v, to - from + 1, from - a + 1, 1);       // what the first place of this block gets
            return;
        }
        int mid = (from + to) / 2;
        push(v, from, mid, to);
        raise(2 * v, from, mid, a, b);
        raise(2 * v + 1, mid + 1, to, a, b);
        sum[v] = sum[2 * v] + sum[2 * v + 1];
    }

    static long query(int v, int from, int to, int a, int b) {
        if (b < from || to < a) return 0;
        if (a <= from && to <= b) return sum[v];
        int mid = (from + to) / 2;
        push(v, from, mid, to);
        return query(2 * v, from, mid, a, b) + query(2 * v + 1, mid + 1, to, a, b);
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

Leaves get notes too. Nobody ever goes below a leaf, so these notes are never used.

#### Time complexity

**O(n + q log n).** Building visits each of the 2n − 1 nodes once. In a query, only the nodes that contain a border of the range can be partly inside, so at most two per level. Each of them makes two calls. For n = 200,000 there are 19 levels, and the worst case is 71 calls. Each call does a constant amount of work, including a push.

200,000 queries need at most about 1.4 · 10^7 calls. By the rough rule of 10^8 simple steps per second that is well within the limit. On my laptop the program took between 0.14 and 0.19 seconds for the same two inputs as in Approach 2.

#### Space complexity

**O(n)**: three `long` arrays with 2 · 262,144 places each, about 12.6 MB for n = 200,000. The recursion is at most 19 calls deep.

#### The bridge to the next approach

> "This is my answer. But all changes are additions here, so their order doesn't matter, and a sum of a range is the difference of two prefix sums. For equal amounts, a Fenwick tree could use both facts. Can I write the effect of one change on a prefix sum as a formula in which only a few numbers depend on the change?"

### Alternative: Three Fenwick trees

#### What I say out loud

> "I look at one change from a to b and ask: how much does it add to the sum of the first p values? For p before a, nothing. For p from a to b, a formula in p. For p behind b, a fixed number. The formula has the same form for every change, with three numbers in front. So I add up these three numbers over all changes, with three Fenwick trees."

#### Intuition

Let s = a − 1. For a ≤ p ≤ b, the first p values contain the amounts 1, 2, …, p − s. Their sum is (p − s)(p − s + 1) / 2. I multiply this out and sort it by p:

```text
(p - s)(p + 1 - s) / 2  =  [ p(p+1)  -  s(2p + 1)  +  s*s ] / 2

                        =   1 * p(p+1)/2   -   s * (p+1)   +   s(s+1)/2
                            |                  |               |
                            x = 1              y = -s          z = s(s+1)/2
```

In the last step I used that s(2p + 1) = 2s(p + 1) − s. Check it with a = 2, p = 4: s = 1, so 10 − 5 + 1 = 6, and 1 + 2 + 3 = 6.

So every change is described by three numbers (x, y, z), with **x · p(p + 1)/2 + y · (p + 1) + z**. Which three numbers are valid depends on where p is:

```text
p before a             p from a to b              p behind b
(0, 0, 0)              (1, -s, s(s+1)/2)          (0, 0, all)

at place a:      switch on    (+1, -s, +s(s+1)/2)
at place b + 1:  switch over  (-1, +s, all - s(s+1)/2)
```

Here `all` is the sum of the whole change, 1 + 2 + … + (b − s). Notice that a change now consists of two switches. To know the numbers valid at p, I add up all switches at the places 1 to p. That is a prefix sum over numbers that change one at a time, and this is what a [[a12-fenwick|Fenwick tree]] is for. [[cses-dynamic-range-sum-queries|Dynamic Range Sum Queries]] explains it from zero.

#### Algorithm

1. Compute the prefix sums of the starting values. They never change.
2. For `1 a b`: add the first switch at place a and the second one at place b + 1, in three Fenwick trees `x`, `y`, `z`. If b = n, the second switch lies outside, and no question needs it.
3. `raised(p)`: read the three prefix sums at p and put them into the formula.
4. For `2 a b`: print (start[b] + raised(b)) − (start[a − 1] + raised(a − 1)).

#### Why it is correct

For a single change, the sum of the switches up to p is (0, 0, 0) before a, the numbers of the formula from a to b, and (0, 0, all) behind b. In each case the formula gives what the change adds to the first p values.

For several changes, the effects are added. The factors p(p + 1)/2 and p + 1 are the same for all changes. So I may add up the x, the y and the z first, and multiply once at the end.

All numbers fit into `long`: x is at most 2 · 10^5, times p(p + 1)/2 gives at most about 4 · 10^15. The part with y is at most 2 · 10^5 changes · 2 · 10^5 · 2 · 10^5 = 8 · 10^15.

#### Dry run

Example 2. The prefix sums of the starting values are `3 5 9 14 15 16 21 24`.

| Query | What happens |
|---|---|
| `1 2 8` | s = 1, all = 28. At place 2: (1, −1, 1). At place 9: outside |
| `1 4 7` | s = 3, all = 10. At place 4: (1, −3, 6). At place 8: (−1, 3, 4) |

| Question | p | (x, y, z) at p | Formula | `raised(p)` | Start | Together |
|---|---|---|---|---|---|---|
| `2 3 6` | 6 | (2, −4, 7) | 2 · 21 − 4 · 7 + 7 | 21 | 16 | 37 |
| | 2 | (1, −1, 1) | 1 · 3 − 1 · 3 + 1 | 1 | 5 | 6 |
| `2 8 8` | 8 | (1, −1, 11) | 1 · 36 − 1 · 9 + 11 | 38 | 24 | 62 |
| | 7 | (2, −4, 7) | 2 · 28 − 4 · 8 + 7 | 31 | 21 | 52 |

The answers are 37 − 6 = `31` and 62 − 52 = `10`.

#### Java code

```java title="Alternative: three Fenwick trees"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static long[] x, y, z;                                  // three Fenwick trees of formula changes

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), q = read(in);
        long[] start = new long[n + 1];                     // prefix sums of the starting values
        for (int i = 1; i <= n; i++) start[i] = start[i - 1] + read(in);
        x = new long[n + 1];                                // a change at place n + 1 is never asked for
        y = new long[n + 1];
        z = new long[n + 1];

        StringBuilder out = new StringBuilder();
        for (int k = 0; k < q; k++) {
            int type = read(in);
            long a = read(in), b = read(in);
            if (type == 1) {
                long s = a - 1, inside = s * a / 2, all = (b - s) * (b - s + 1) / 2;
                switchFormula((int) a, 1, -s, inside);      // from a on: p(p+1)/2 - s(p+1) + sa/2
                switchFormula((int) b + 1, -1, s, all - inside);    // behind b: the whole raise
            } else {
                long answer = start[(int) b] + raised((int) b) - start[(int) a - 1] - raised((int) a - 1);
                out.append(answer).append('\n');
            }
        }
        System.out.print(out);
    }

    /** From this place on, the formula has dx, dy and dz more. */
    static void switchFormula(int place, long dx, long dy, long dz) {
        for (int i = place; i < x.length; i += i & -i) {
            x[i] += dx;
            y[i] += dy;
            z[i] += dz;
        }
    }

    /** What all raises so far have added to the places 1..p together. */
    static long raised(long p) {
        long sx = 0, sy = 0, sz = 0;
        for (int i = (int) p; i > 0; i -= i & -i) {
            sx += x[i];
            sy += y[i];
            sz += z[i];
        }
        return sx * (p * (p + 1) / 2) + sy * (p + 1) + sz;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

The three trees are always used at the same places, so one loop serves all of them. `a` and `b` are `long`, because products like (b − s) · (b − s + 1) exceed `int`.

#### Time complexity

**O(n + q log n).** Every query makes two walks through the Fenwick trees with at most 18 steps each. On my laptop the program took between 0.09 and 0.13 seconds for the same two inputs. That is the fastest program on this page.

#### Space complexity

**O(n)**: four `long` arrays with n + 1 places, about 6.4 MB for n = 200,000. There is no recursion.

## 5. Comparison table

n = number of values, q = number of queries. No approach depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Change value by value | O(sum of the range lengths + q) | O(n · q) | O(n) |
| 2. Blocks with a progression | O(n + q · √n) | O(n + q · √n) | O(n) |
| 3. Lazy segment tree with (first, step) | O(n + q log n) | O(n + q log n) | O(n) |
| Alternative: three Fenwick trees | O(n + q log n) | O(n + q log n) | O(n) |

The auxiliary space includes the stored values. The output is not counted.

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Change value by value | Short, hard to get wrong | Up to 4 · 10^10 steps | As a reference for tests |
| 2. Blocks with a progression | No splitting of notes | Up to 1,337 steps per query | If the tree doesn't come together in time |
| 3. Lazy segment tree with (first, step) | Each step has a meaning that can be drawn; can be extended | More code than the Fenwick trees | The answer in an interview |
| Alternative: three Fenwick trees | Short loops, little memory, fast | The formula must be derived without a mistake | If only additions and sums are needed and the algebra is safe |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. Say first that the amounts in a covered block are a progression. Then show the two calculations: the sum of a progression, and the split between the halves.

**Is it optimal?** In the worst case a correct program has to read essentially the whole input, so O(n + q) is a lower bound. A factor of log n above that is fine for this size.

**When another one is better in practice:** the three Fenwick trees were faster in my measurements and need half the memory. I'd choose them if this were a finished product with only these two kinds of queries. In an interview, a wrong sign in the formula costs more time than the tree.

**Where to stop:** after Approach 3. Offer the Fenwick trees in two sentences: "The effect on a prefix sum is a formula in p with three numbers. I could keep these numbers in Fenwick trees."

## 7. Interview script: code it and test it

### What I say while coding

> "A note is a pair: `first[v]` is owed to the first place of the block, and each further place is owed `step[v]` more."

> "`apply` is the only place where a sum is corrected by a formula. I use it in `raise` and in `push`."

> "In `raise`, the first amount is `from - a + 1`, not 1. The block may begin in the middle of the change."

> "In `push`, the right child gets `first + left * step`. I compute `left` once, as the length of the left half."

> "I check `step[v] == 0` to see if there's a note. Every change brings a step of 1, and nothing is ever subtracted. So the step is 0 only if there's no note."

> "`length * (length - 1) / 2` is a product of up to 200,000 · 199,999. That's more than `int` can hold, so the length is a `long`."

### Testing out loud

**A normal case, Example 2:** after the first change, node 3 has the note (4, 1) for 4, 5, 6, 7. The second change splits it into (4, 1) and (6, 1). Node 6 then has (6, 2), so 6 and 8. It prints `31` and `10`. Correct.

**Example 1:** the change covers the root with length 5. It gets (1, 1), and the sum grows by 1 · 5 + 1 · 10 = 15. It prints `17` and `32`. Correct.

**One value, `7`, changed twice:** the root is a leaf. Each change adds 1. The sum is 7 before and 9 after. It prints `7` and `9`. Correct.

**A change of a single position, `1 1 1 1` with `1 3 3`:** only node 6 gets (1, 1). The sum of all is 5, position 3 is 2, and position 4 is still 1. It prints `5 2 1`. Correct.

**The same change twice, `1 1 1 1` with `1 1 4` two times, then `2 3 4` and `2 4 4`:** the root has the note (2, 2), so 2, 4, 6, 8. The push gives the left child (2, 2) and the right child (2 + 2 · 2, 2) = (6, 2). The positions 3 and 4 hold 7 and 9. It prints `16` and `9`. Correct.

**A change inside an older one, `1 1 1 1` with `1 1 4` and `1 2 3`, then `2 1 4` and `2 2 2`:** the values are 2, 4, 6, 5. It prints `17` and `4`. Correct.

**The largest sum:** n = 200,000 values of 10^6 and 199,999 changes of the whole array. My test compares the answer, about 4 · 10^15, with a separate program. It is right, and far below the limit of `long`, about 9.2 · 10^18.

**Only changes, `1 2` with `1 1 2`:** the root becomes 6, and nothing is printed. Correct.

**Official tests:** the site stores one small CSES test for this problem, with n = 100 and 100 queries. All programs on this page pass it. That is little. So I also compared them with a plain array on small random inputs with every possible range. Approaches 2 and 3 and the alternative also ran with n = q = 200,000 against a separate reference program.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 4 min | Counting starts at a, size of the sums |
| Direct solution | 2 min | Name it and its cost |
| Progressions | 8 min | First and step, sum formula, adding two of them |
| Tree with notes | 7 min | Split between the halves, on a drawing |
| Code | 12 min | apply, push, raise, query |
| Test | 5 min | Example 2, the same change twice |
| Challenges and follow-ups | 6 min | Other step sizes, Fenwick trees |
| Reserve | 1 min | |

**Where the time should go:** into the progression. If you can say what the right half gets, the rest is a usual lazy segment tree.

**If you get stuck:**

1. Solve the problem with equal amounts first: "add x to a range". Then ask what must be different in the note.
2. If the formula for the sum doesn't come, write down one block with the amounts 4, 5, 6, 7. Separate the 4s from the 0, 1, 2, 3.
3. If results are wrong, test the same change twice with n = 4. The amounts 2, 4, 6, 8 show at once whether the step is handed down.

## 9. Interviewer challenges

### About the idea

#### Why is a pair enough for any number of changes?

**What they are testing:** whether you can show that the notes are closed under addition.

**How to reason:** write down what place j of a block gets from two different notes.

**What I say:** "Place j gets f + s · j from one note and f' + s' · j from the other. The sum is (f + f') + (s + s') · j. That's again a first amount and a step. So after any number of changes one pair remains. This holds only for changes that cover the whole block. A change that ends inside the block never leaves its note here, it goes down to smaller blocks."

**Nuance:** with amounts 1, 4, 9, 16, … a pair isn't enough. But three numbers are, because the sum of two polynomials of degree 2 is a polynomial of degree 2. The split and the sum formula get longer.

#### In Range Updates and Sums the order of the changes was important. Is it here?

**What they are testing:** whether you know which property of the operation you use.

**How to reason:** compare "add" with "set".

**What I say:** "No. There are only additions, and they can be done in any order. That's why the blocks in Approach 2 may keep an old note while single values are changed. It's also the reason why Fenwick trees work: they add up the effects of all changes without knowing their order."

**Nuance:** the tree would still be right with sets included, if I add a set note and the rules for combining. The Fenwick trees would not.

### About the details

#### What happens if the change adds x, 2x, 3x, … instead?

**What they are testing:** whether the note is general or made for the step 1.

**How to reason:** which numbers in the code come from the step 1?

**What I say:** "A node gets (x · (from − a + 1), x) then. Everything else stays: the sum formula, combining, and the split already work with any step. One line must be checked: my test for 'no note' is step = 0. That's right for positive x. If x may be negative, notes could cancel in the step and still have a first amount. Then I test both numbers."

**Nuance:** the bound for the sum grows by the factor x. With x up to 1,000, about 4 · 10^18 would still fit in `long`. With 10^6 it wouldn't.

#### Why do you call the Fenwick version risky?

**What they are testing:** an honest judgement about implementation risk.

**How to reason:** where could a mistake hide, and which test would show it?

**What I say:** "There are six numbers with signs in the two switches. If I forget the second switch, Example 1 is still right, because the change ends at n. Only a question behind the end of a change shows the mistake. In the tree I can check each step with a drawing. If I have time, I test the formula with p = b + 1. It must give the total of the change."

**Nuance:** once it's tested, it's the better program for exactly this task: less memory, no recursion, and it was the fastest one in my measurements.

## 10. Follow-up questions the interviewer might ask

**"What if every value in the range gets the same x?"**
Then the step is 0, and the note is one number. O(log n) per query, O(n) space. This is the first half of [[cses-range-updates-and-sums|Range Updates and Sums]]. The test for an empty note must look at the first amount then.

**"What if a question asks only for one value?"**
Use two Fenwick trees with switches for "value at i = x · i + y": at a add (1, −(a − 1)), at b + 1 take both back, and the end of the change needs no third number. O(log n) per query, O(n) space.

**"Let the amounts go down: b gets 1, b − 1 gets 2, and so on."**
A node that covers `from` to `to` gets (b − from + 1, −1). Now steps can cancel out, so test both numbers of the note. O(log n) per query, O(n) space.

**"All changes come before all questions."**
Then no tree is needed. Mark at each a that a progression starts, and behind b that it ends, together with its last amount. One pass gives all values, a second one gives the prefix sums. O(n + q) time, O(n) space.

**"Add the squares 1, 4, 9, … along the range."**
Store three numbers per note, for a polynomial of degree 2, and use the formula for sums of squares. Splitting means that j is replaced by left + j. O(log n) per query with a larger constant, O(n) space.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Storing one number per node.** "Everybody gets x more" can't describe 4, 5, 6, 7. It needs the first amount and the step.
- **Thinking that the amount depends only on the position.** Position 5 gets 4 from the change 2 to 8, but 2 from the change 4 to 7. The start of the change matters.
- **Testing only with Example 1.** The change covers the whole array there. Most of the mistakes below still give 17 and 32.
- **Underestimating the sum.** The starting values are small, but the changes can add 4 · 10^15.

### Implementation mistakes

> [!MISTAKE] The right half gets the same note as the left half
> With `first[v]` instead of `first[v] + left * step[v]`, Example 1 is still right, but Example 2 gives `30 7` instead of `31 10` (verified). The right half must begin where the left half has stopped.

- **Every node starts with 1.** With `apply(v, length, 1, 1)` in `raise`, Example 2 gives `21 7` (verified).
- **The right half gets `first + left`, without the step.** Example 2 is right by luck. For `1 1 1 1` with `1 1 4` twice, the questions 3 to 4 and 4 to 4 give `12 6` instead of `16 9` (verified). The steps are 1 in Example 2 whenever a note is split.
- **`length * (length + 1) / 2` in the formula.** Example 1 gives `17 37` instead of `17 32` (verified). The first place has no step yet.
- **No push in `raise`.** Example 2 gives `26 10` (verified).
- **No push in `query`.** Example 2 is right by luck, since the second change has pushed everything that is needed. With the same change twice, the answers are `2 1` instead of `16 9` (verified).
- **`int` for the length.** For 200,000 values of 1 and one change of the whole array, the sum is `672947168` instead of 20000300000 (verified).
- **Fenwick trees without the second switch.** Example 2 gives `31 15` instead of `31 10` (verified): position 8 still gets something from the change that ended at 7.

## 12. Pattern recognition

**The pattern:** lazy propagation with a note that is a small formula. The note must be easy to add up, to split, and to turn into a sum.

**Signals in the problem statement:**

- A change hits a whole range with different but regular amounts.
- Questions ask for sums of ranges, mixed with the changes.
- The amounts can be described by a few numbers, whatever the length is.
- n and q are around 10^5.

**Related problems in this list:**

- [[cses-range-updates-and-sums|Range Updates and Sums]]: teaches the lazy tree, with adds and sets.
- [[cses-range-update-queries|Range Update Queries]]: equal amounts and questions about single values.
- [[cses-dynamic-range-sum-queries|Dynamic Range Sum Queries]]: the Fenwick tree that the alternative uses.
- [[cses-prefix-sum-queries|Prefix Sum Queries]]: another tree in which a node stores more than one number.
- [[cses-dynamic-range-minimum-queries|Dynamic Range Minimum Queries]]: the segment tree without notes.

**Takeaway:** before you design a lazy note, ask three questions. How much does it add to a block? What are two of them together? What does the right half get?

## 13. 60-second revision card

**Key insight:** in a covered block, the amounts are a progression. Two numbers describe it, and two progressions add up to one.

**Invariant:** `sum[v]` is right apart from notes above v. The children of v are owed `first[v]`, `first[v] + step[v]`, `first[v] + 2 * step[v]`, …

**Complexity:** O(n) to build, O(log n) per query, O(n) space.

**Code skeleton** (one method for both kinds):

```java title="Polynomial Queries with a lazy segment tree"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static long[] sum, first, step;

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), q = read(in);
        sum = new long[4 * n];
        first = new long[4 * n];
        step = new long[4 * n];
        build(in, 1, 1, n);
        StringBuilder out = new StringBuilder();
        while (q-- > 0) {
            int type = read(in);
            long answer = go(1, 1, n, read(in), read(in), type);
            if (type == 2) out.append(answer).append('\n');
        }
        System.out.print(out);
    }

    static void build(StreamTokenizer in, int v, int from, int to) throws IOException {
        int mid = (from + to) / 2;
        if (from < to) build(in, 2 * v, from, mid);
        if (from < to) build(in, 2 * v + 1, mid + 1, to);
        sum[v] = from == to ? read(in) : sum[2 * v] + sum[2 * v + 1];
    }

    static void apply(int v, long length, long f, long s) {
        sum[v] += f * length + s * (length * (length - 1) / 2);
        first[v] += f;
        step[v] += s;
    }

    /** Type 1 adds 1, 2, 3, ... to the places a..b, type 2 returns their sum. */
    static long go(int v, int from, int to, int a, int b, int type) {
        if (b < from || to < a) return 0;
        if (a <= from && to <= b) {
            if (type == 1) apply(v, to - from + 1, from - a + 1, 1);
            return sum[v];
        }
        int mid = (from + to) / 2;
        long left = mid - from + 1;
        apply(2 * v, left, first[v], step[v]);              // a note (0, 0) does no harm
        apply(2 * v + 1, to - mid, first[v] + left * step[v], step[v]);
        first[v] = 0;
        step[v] = 0;
        long answer = go(2 * v, from, mid, a, b, type) + go(2 * v + 1, mid + 1, to, a, b, type);
        sum[v] = sum[2 * v] + sum[2 * v + 1];
        return answer;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

**Main traps:**

- The first amount of a node is `from - a + 1`.
- The right child gets `first + left * step`.
- The formula has `length * (length - 1) / 2`, as `long`.
- Test the same change twice.

**What to say in one breath:** "I use a segment tree with sums. If a change covers a node, the amounts there are a progression, so I leave a note with the first amount and the step, and correct the sum with the formula. Notes are combined by adding both numbers. When I go below a node, the left half gets the same note, and the right half starts higher by the length of the left half times the step. Each query takes O(log n) steps, and everything fits in `long`."
