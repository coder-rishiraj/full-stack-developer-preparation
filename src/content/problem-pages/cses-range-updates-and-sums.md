---
problemId: cses-range-updates-and-sums
title: Range Updates and Sums
source: cses
sourceUrl: https://cses.fi/problemset/task/1735
difficulty: hard
patterns: [range-queries, segment-tree, lazy-propagation, sqrt-decomposition]
relatedLessons: [a12-segment-trees, a12-fenwick, a2-difference-arrays, a1-recursion, a1-time-complexity]
companies: []
timeToSolve: 45
---

## 1. Problem restatement

You get an array of n integers and q queries, which must be handled in the given order. There are three kinds:

- `1 a b x`: add x to every value from position a to position b.
- `2 a b x`: replace every value from position a to position b by x.
- `3 a b`: print the sum of the values from position a to position b.

Positions count from 1, and both ends belong to the range.

**Example 1** (the CSES example)

```text
Input                 Output
6 5
2 3 1 1 5 3
3 3 5                 7
1 2 4 2
3 3 5                 11
2 2 4 5
3 3 5                 15
```

First, the positions 3 to 5 hold 1, 1, 5, which is 7 together. After 2 is added to the positions 2 to 4, the array is 2 5 3 3 5 3, and the same range gives 11. Then the positions 2 to 4 all become 5, so the range holds 5, 5, 5.

**Example 2** (an extra example)

- Input: `6 4`, then the array `2 3 1 1 5 3`, then `1 1 6 1`, `2 1 3 4`, `1 1 6 2`, `3 2 5`
- Output: `24`
- Why: add 1 everywhere: 3 4 2 2 6 4. Replace the first three: 4 4 4 2 6 4. Add 2 everywhere: 6 6 6 4 8 6. The positions 2 to 5 give 6 + 6 + 4 + 8 = 24.

**What the problem statement guarantees**

- 1 ≤ n, q ≤ 2 · 10^5.
- 1 ≤ t_i, x ≤ 10^6, where t_i are the starting values.
- 1 ≤ a ≤ b ≤ n, so no range is empty.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. It helps to know a structure that answers range sums when *single* values change. The new difficulty is that a whole range changes at once, in two different ways.

**How to practise**

1. Set a timer for 45 minutes and talk out loud.
2. Write the direct solution and count its steps for n = q = 200,000.
3. Look at one group of neighbours that is completely inside a changed range. What is the new sum of the group? Which numbers do you need for that?
4. Take two changes of the same group, one of each kind. Try both orders on paper.
5. Test with both examples, and with a change of the whole array followed by a question about one position.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> If a whole group gets x more, its new sum is the old sum plus x times the size of the group. You don't have to touch the members for that. But somebody may ask about a single member later. What must you remember so that you can still answer?

> [!HINT] Hint 2: the kind of tool you need
> Use a segment tree: groups of all sizes, each made of two halves. When a change covers a whole group, correct its sum, leave a note at the group, and stop. This is called lazy propagation. A note is handed down to the two halves only when a later query has to go inside the group.

> [!HINT] Hint 3: almost the whole plan
> Each node has its sum and one note: "set all to s" or "add d to all". A set replaces any note. An add on a set note makes it s + d; an add on an add note makes it larger. Before you go from a node to its children, apply its note to both children and delete it. After a change of the children, compute the sum of the node again. A question reads only nodes that lie completely inside the range.

**Check yourself before revealing the walkthrough**

- [ ] Example 1 gives 7, 11, 15, and Example 2 gives 24
- [ ] Set to 2, then add 5: each value is 7
- [ ] Add 5, then set to 2: each value is 2
- [ ] I can say why an old note can't overtake a new one
- [ ] 3,000 values of 10^6 give the sum 3000000000

## 3. Interview script: understand the problem (≈4 min)

**Me:** There are two kinds of changes on a range: add x, and set to x. And there are sums of ranges. All mixed?

**Interviewer:** All mixed, in any order.

**Me:** Does the order of an add and a set matter? Let me try one value 1, with "add 5" and "set to 2".

```text
start 1   add 5 -> 6   set to 2 -> 2      result 2
start 1   set to 2 -> 2   add 5 -> 7      result 7
```

**Me:** So yes. If I postpone changes, I must be careful to keep their order.

**Interviewer:** Why would you want to postpone them?

**Me:** Because one query can change 200,000 values. The query itself has only four numbers. So I'd like to remember the change instead of carrying it out everywhere. Let me do Example 2 by hand to see what would have to be remembered.

```text
position           1   2   3   4   5   6
start              2   3   1   1   5   3
add 1 to 1..6      3   4   2   2   6   4
set 1..3 to 4      4   4   4   2   6   4
add 2 to 1..6      6   6   6   4   8   6
sum of 2..5            6 + 6 + 4 + 8  = 24
```

**Me:** The first half needs "everybody is 6". The second half needs "everybody has 3 more". So one short sentence per half is enough, although three changes happened.

**Interviewer:** That's a useful observation. Go on.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| n, q ≤ 2 · 10^5 | Changing value by value can take n · q = 4 · 10^10 steps. I need about log n steps per query. |
| t_i, x ≤ 10^6 | One value can grow to about 10^6 · 2 · 10^5 = 2 · 10^11. The sum of all values can reach 4 · 10^16. That fits in `long`, but not in `int`. |
| x ≥ 1 | The number 0 can stand for "no note". |
| 1 ≤ a ≤ b ≤ n | No empty range. |
| Time limit 1 s | There are up to a million numbers to read, so fast input matters. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| All three kinds come in any mixture | No kind may be slow. I can't collect all changes first. |
| The order of the changes matters | Postponed changes must be combined in the right order. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| A question sees all changes before it, and none after it | The example shows it. |
| There may be no question at all | Then the program prints nothing. |
| Lines have different lengths | I read the first number of a line and then know how many follow. |

### Edge cases I will keep in mind

- One value, which is added to, set and asked.
- Add, then set, on the same range: the add must disappear.
- Set, then add, on the same range: the add must survive.
- A set of the whole array, then a set of one position, then questions about single positions.
- Sums above the limit of `int`.
- Only changes and no question.

## 4. Think out loud: from first idea to best solution

> "Carrying out a change costs as many steps as the range is long. But for a group of values that changes as a whole, I can compute the new sum without visiting the members. So I want groups, and a note at each group that says what its members still have to do. With groups of one size I get about √n steps. With a tree of groups I get about log n. The careful part is the notes: how to combine two of them, and when to hand them down."

### Approach 1: Change value by value (too slow)

#### What I say out loud

> "I keep the plain array and do what the query says, position by position. This is my reference: it's slow, but it can hardly be wrong."

#### Intuition

The array is always up to date. Nothing is postponed, so there is no question about order.

#### Algorithm

1. Read the values into a `long` array.
2. For `1 a b x`: add x to the places a to b.
3. For `2 a b x`: write x to the places a to b.
4. For `3 a b`: add up the places a to b.

#### Why it is correct

Each loop visits every place of the range once and no other place. After every query the array holds the current values.

#### Dry run

Example 2.

| Query | Array afterwards | Output |
|---|---|---|
| start | `2 3 1 1 5 3` | |
| `1 1 6 1` | `3 4 2 2 6 4` | |
| `2 1 3 4` | `4 4 4 2 6 4` | |
| `1 1 6 2` | `6 6 6 4 8 6` | |
| `3 2 5` | 6 + 6 + 4 + 8 | 24 |

The three changes wrote 6 + 3 + 6 = 15 values. The question read four of them.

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
            if (type == 3) {
                out.append(sumEach(t, a, b)).append('\n');
            } else {
                int x = read(in);
                for (int i = a; i <= b; i++) t[i] = type == 1 ? t[i] + x : x;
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

`StreamTokenizer` reads one number after another and doesn't care about line ends. It is much faster than `Scanner`. All answers go into one `StringBuilder`, because printing line by line is slow.

#### Time complexity

**O(n · q)** in the worst case. Every query costs b − a + 1 steps. 200,000 queries on the whole array are 4 · 10^10 steps. At a rough 10^8 simple steps per second, that is several minutes.

#### Space complexity

**O(n)** for the values as `long`. The text to be printed needs O(q), here and in all other approaches.

#### The bridge to the next approach

> "In Example 2, position 1 is written three times, and nobody asks for it. The work is wasted. What do I need to know about a group that changes as a whole? Its sum: after 'add x' it's x times the length larger, and after 'set to x' it's x times the length. That's one step. For the members I leave a note. So let me cut the array into groups."

### Approach 2: Blocks with a note

#### What I say out loud

> "I cut the array into blocks of about √n values. For each block I store the true sum and a note. If a change covers a whole block, I correct the sum and the note. If it covers only a part, I first carry out the note, and then I change the single values."

#### Intuition

A note is a promise to the members of a block: "you all are s now", or "you all have d more". The stored values may be out of date, but together with the note they give the true ones. Here is Example 2 with blocks of two, before the question comes.

```text
position           1    2  |   3    4  |   5    6
stored value       2    3  |   4    2  |   5    3
note              set to 6 |   add 2   |   add 3
true value         6    6  |   6    4  |   8    6
total                12    |     10    |     14
```

Notice the first block. It still holds the old values 2 and 3, but they don't matter any more. The total is always the true one, so a question about a whole block never has to look at the note.

**Combining two notes.** What if a block already has a note and gets another change?

| Old note | New change | Note afterwards | Reason |
|---|---|---|---|
| none or add d | add x | add d + x | two raises are one larger raise |
| set to s | add x | set to s + x | all members are s, then all are s + x |
| any | set to x | set to x | what they were before doesn't matter |

So one note is always enough. There is never an add note next to a set note.

#### Algorithm

1. Let `size` be √n, rounded down. Block k holds the places k · `size` to (k + 1) · `size` − 1, counted from 0. The last block may be shorter.
2. For each query, go through the blocks that the range touches.
3. If the block lies completely in the range: a change corrects the total and the note, a question adds the total.
4. Otherwise carry out the note of this block on all its values and delete it. Then handle the places in the range one by one. A change corrects the total too.

#### Why it is correct

**Invariant:** `total[k]` is the true sum of block k, and carrying out the note on the stored values gives the true values.

- A whole-block change keeps it: the table above shows that the new note has the same effect as the old note followed by the change.
- Before single values are touched, the note is carried out. Then the stored values are the true ones, and a change of them doesn't get in front of an older note.

The range is cut at the block borders, so every place of it is handled once.

#### Dry run

Example 2, `size` = 2. The lists show the blocks 1 to 3.

| Query | What happens | Stored values | Totals | Notes |
|---|---|---|---|---|
| start | | `2 3, 1 1, 5 3` | 5, 2, 8 | none |
| `1 1 6 1` | three whole blocks | `2 3, 1 1, 5 3` | 7, 4, 10 | add 1, add 1, add 1 |
| `2 1 3 4` | block 1 whole: set replaces add. Block 2: carry out the note (2, 2), then place 3 becomes 4 | `2 3, 4 2, 5 3` | 8, 6, 10 | set 4, none, add 1 |
| `1 1 6 2` | three whole blocks | `2 3, 4 2, 5 3` | 12, 10, 14 | set 6, add 2, add 3 |
| `3 2 5` | block 1: carry out, read 6. Block 2: total 10. Block 3: carry out, read 8 | `6 6, 4 2, 8 6` | 12, 10, 14 | none, add 2, none |

The program prints 6 + 10 + 8 = `24`.

#### Java code

```java title="Approach 2: blocks with a note"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static int size;                                        // values per block
    static long[] t;                                        // stored values, places from 0
    static long[] total;                                    // total[k] = the true sum of block k
    static long[] set, add;                                 // notes of block k; 0 = no note; never both

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), q = read(in);
        size = (int) Math.sqrt(n);
        t = new long[n];
        total = new long[n / size + 1];
        set = new long[n / size + 1];
        add = new long[n / size + 1];
        for (int i = 0; i < n; i++) {
            t[i] = read(in);
            total[i / size] += t[i];
        }

        StringBuilder out = new StringBuilder();
        for (int j = 0; j < q; j++) {
            int type = read(in), a = read(in) - 1, b = read(in) - 1;
            int x = type == 3 ? 0 : read(in);
            long answer = 0;
            for (int k = a / size; k <= b / size; k++) {    // every block that the range touches
                int start = k * size, end = Math.min(n, start + size) - 1;
                int from = Math.max(a, start), to = Math.min(b, end);
                boolean whole = from == start && to == end;
                if (type == 3) answer += whole ? total[k] : sumPart(k, start, end, from, to);
                else if (whole) note(k, end - start + 1, type, x);
                else changePart(k, start, end, from, to, type, x);
            }
            if (type == 3) out.append(answer).append('\n');
        }
        System.out.print(out);
    }

    /** A change of the whole block: correct the total and write a note, leave the values alone. */
    static void note(int k, int length, int type, long x) {
        if (type == 2) {
            total[k] = x * length;
            set[k] = x;
            add[k] = 0;                                     // the set makes older adds meaningless
        } else {
            total[k] += x * length;
            if (set[k] != 0) set[k] += x;                   // "all are s", then "x more" = "all are s + x"
            else add[k] += x;
        }
    }

    /** Carries the note of a block out, so that its stored values are the true ones. */
    static void settle(int k, int start, int end) {
        if (set[k] == 0 && add[k] == 0) return;
        for (int i = start; i <= end; i++) t[i] = set[k] != 0 ? set[k] : t[i] + add[k];
        set[k] = 0;
        add[k] = 0;
    }

    static void changePart(int k, int start, int end, int from, int to, int type, long x) {
        settle(k, start, end);
        for (int i = from; i <= to; i++) {
            long now = type == 1 ? t[i] + x : x;
            total[k] += now - t[i];
            t[i] = now;
        }
    }

    static long sumPart(int k, int start, int end, int from, int to) {
        settle(k, start, end);
        long sum = 0;
        for (int i = from; i <= to; i++) sum += t[i];
        return sum;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n + q · √n).** For n = 200,000 a block has 447 values. A query touches at most 448 blocks, and only the two at the ends need work on single values. For the range 2 to 199,808 I counted 2,231 visited blocks and values, if both end blocks have a note to carry out. For 200,000 queries that is up to about 4.5 · 10^8 steps.

By the rough rule of 10^8 simple steps per second that is too much for one second. In my measurements the program needed between 0.37 and 0.78 seconds for two inputs with n = q = 200,000 (random ranges, and ranges over nearly the whole array). These times are from one laptop that was busy with other work, four runs each with JDK 17, including the start of the JVM. So it may pass, but I wouldn't promise it.

#### Space complexity

**O(n)** for the values and **O(√n)** for the totals and notes.

#### The bridge to the next approach

> "A query over a long range still visits hundreds of blocks, one after another. For a long range I'd like larger blocks. For the ends I'd like smaller ones. A segment tree has blocks of all sizes, and each range is made of only a few of them. My notes don't depend on the size of a block. So can I put a note at every node of the tree? Then I have to say what happens if a note sits above another note."

### Approach 3: Lazy segment tree (recommended)

#### What I say out loud

> "I use a segment tree with sums. If a change covers the block of a node completely, I correct the sum of this node, write a note, and stop there. The children don't know about it yet. Whenever I have to go below a node, I first hand its note to the two children. So I always arrive at nodes that are up to date. Each query touches at most about four nodes per level."

#### Intuition

**The tree.** In a [[a12-segment-trees|segment tree]], each node stands for a block of neighbours. The root covers the whole array, and the two children of a node cover its left and its right half. A leaf covers one value. Any range can be put together from at most two nodes per level. The page [[cses-dynamic-range-minimum-queries|Dynamic Range Minimum Queries]] builds this up from zero.

**The problem.** If one value changes, only the nodes on one way up must be corrected. If a whole range changes, nearly all nodes may be wrong. Correcting them all is even more work than Approach 1.

**The idea.** Be lazy. Correct only the few large nodes that make up the range, and leave a note at each of them for the nodes below. This technique is called **lazy propagation**. A note says: *my own sum is already right, but my children have not been told yet.*

Here is Example 2 after its three changes, before the question. The nodes 1, 2 and 3 have notes. Everything below them still shows the old sums.

```mermaid title="Example 2 after the three changes: true sums at the top, old sums below the notes"
flowchart TD
    A["node 1: 1..6<br/>sum 36, note: add 2"] --> B["node 2: 1..3<br/>sum 12, note: set 4"]
    A --> C["node 3: 4..6<br/>sum 12, note: add 1"]
    B --> D["node 4: 1..2<br/>sum 5, old"]
    B --> E["node 5: 3<br/>sum 1, old"]
    C --> F["node 6: 4..5<br/>sum 6, old"]
    C --> G["node 7: 6<br/>sum 3, old"]
    D --> H["node 8: 1<br/>sum 2, old"]
    D --> I["node 9: 2<br/>sum 3, old"]
    F --> J["node 12: 4<br/>sum 1, old"]
    F --> K["node 13: 5<br/>sum 5, old"]
```

Notice node 1. Its sum is 36, although its children say 12 + 12 = 24. The missing 12 is the note: 2 for each of the 6 values. The children haven't heard of it.

**Handing a note down.** The question about 2 to 5 must go below node 1. So the note goes down first. This step is called a **push**.

```text
before    node 1: 36 [add 2]     node 2: 12 [set 4]    node 3: 12 [add 1]
push 1    node 1: 36 [ ]         node 2: 18 [set 6]    node 3: 18 [add 3]
```

For node 2 this is "add 2" on top of "set to 4", so it becomes "set to 6". For node 3 it is "add 2" on top of "add 1", so it becomes "add 3". This is the same table as for the blocks. Now 18 + 18 = 36 fits again.

**Which note is older?** Take any value and look at the notes above it. A note higher up is always *newer* than a note further down. To write a note lower down, a query has to pass the higher node, and there it pushes the older note first. In the picture, "set 4" and "add 1" are older than "add 2". That is why the push applies the note of the parent after the note of the child.

#### Algorithm

1. **Build** the tree with the sums. No node has a note.
2. **`apply` a change to a whole node** with `length` values.
   - Add x: the sum grows by x · length. If there is a set note, it grows by x. Otherwise the add note grows by x.
   - Set to x: the sum is x · length, the set note is x, and the add note is deleted.
3. **`push`:** if the node has a note, apply it to both children and delete it.
4. **`change`:** if the node lies outside the range, stop. If it lies completely inside, apply the change to it and stop. Otherwise push, go to both children, and compute `sum[v]` again from them.
5. **`query`:** outside: 0. Completely inside: `sum[v]`. Otherwise push, and add the results of both children.

#### Why it is correct

Let me say exactly what a node promises.

**Invariant:** `sum[v]` is the true sum of the block of v, apart from notes at nodes *above* v, which still have to be applied. And if a node has a note, its children are older than this note: applying it to them gives what they should be.

**`apply` keeps it.** The sum of the node is corrected at once, for all its values. The combined note has the same effect on the children as the old note followed by the new change. For "set to s, then add x" this is "set to s + x". For "anything, then set to x" it is "set to x".

**`push` keeps it.** Both children get what they were still missing. After that the node has no note, and its sum is equal to the sum of its children.

**The order of changes is kept.** A change writes to a node only after all notes above it have been pushed away. So at this moment there's no older note above that could arrive later. Older changes can't overtake newer ones.

**A question reads true sums.** `query` pushes at every node through which it goes down. When it reads `sum[v]`, no node above v has a note. So by the invariant, `sum[v]` is the true sum. The nodes that are read lie completely inside the range, don't overlap, and cover it.

**After a change, the upper sums are right again.** On the way back, every node that was passed is computed from its two children, and these are correct.

**The 30-second version to say to the interviewer:**

> "The sum in a node is always right for its own block, once the notes above it are carried out. A note says what the children still have to do. Whenever I go below a node, I hand the note down first. So everything I read has no note above it. And a new note is never written below an old one, so the order of adds and sets is kept. Two notes at the same node combine into one: a set replaces everything, and an add on a set makes the set larger."

#### Dry run

**Example 2.** The tree has the nodes from the picture: 1 (places 1 to 6), 2 (1 to 3), 3 (4 to 6), 4 (1 to 2), 5 (3), 6 (4 to 5), 7 (6), 8 (1), 9 (2), 12 (4), 13 (5). At the start, `sum` for the nodes 1, 2, 3 is 15, 6, 9.

| Query | Step | Nodes afterwards |
|---|---|---|
| `1 1 6 1` | node 1 is completely inside: apply add 1, stop | node 1: 21, add 1 |
| `2 1 3 4` | node 1 is partly inside: push | node 2: 9, add 1; node 3: 12, add 1 |
| | node 2 is completely inside: apply set 4 | node 2: 12, set 4 (the add is gone) |
| | node 3 is outside; compute node 1 again | node 1: 12 + 12 = 24, no note |
| `1 1 6 2` | node 1 is completely inside: apply add 2 | node 1: 36, add 2 |
| `3 2 5` | push at node 1 | node 2: 18, set 6; node 3: 18, add 3 |
| | push at node 2 | node 4: 12, set 6; node 5: 6, set 6 |
| | push at node 4; node 8 is outside | node 8: 6; node 9: 6, **read 6** |
| | node 5 is inside | **read 6** |
| | push at node 3; node 7 is outside | node 7: 6; node 6: 12, **read 12** |

The program prints 6 + 6 + 12 = `24`. The three changes visited 1, 3 and 1 nodes. Approach 1 wrote 15 values.

**Example 1.** Here the ranges are short, and the notes sit at the leaves. A leaf has no children, so its note is never used.

| Query | Nodes | Output |
|---|---|---|
| `3 3 5` | read node 5 (1) and node 6 (6) | 7 |
| `1 2 4 2` | add 2 at the nodes 9, 5 and 12; the sums become 5, 3, 3; then node 4 = 7, node 2 = 10, node 6 = 8, node 3 = 11, node 1 = 21 | |
| `3 3 5` | read node 5 (3) and node 6 (8) | 11 |
| `2 2 4 5` | set 5 at the nodes 9, 5 and 12; then node 4 = 7, node 2 = 12, node 6 = 10, node 3 = 13, node 1 = 25 | |
| `3 3 5` | read node 5 (5) and node 6 (10) | 15 |

#### Java code

```java title="Approach 3: lazy segment tree (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static long[] sum;                                      // the true sum of the node's block
    static long[] set, add;                                 // what both children still have to do; 0 = nothing

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), q = read(in);
        int leaves = 1;
        while (leaves < n) leaves *= 2;
        sum = new long[2 * leaves];
        set = new long[2 * leaves];
        add = new long[2 * leaves];
        build(in, 1, 1, n);

        StringBuilder out = new StringBuilder();
        for (int k = 0; k < q; k++) {
            int type = read(in), a = read(in), b = read(in);
            if (type == 3) out.append(query(1, 1, n, a, b)).append('\n');
            else change(1, 1, n, a, b, type, read(in));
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

    /** Every value in the block of v grows by x. */
    static void applyAdd(int v, int length, long x) {
        sum[v] += x * length;
        if (set[v] != 0) set[v] += x;                       // "all are s", then "x more" = "all are s + x"
        else add[v] += x;
    }

    /** Every value in the block of v becomes x. */
    static void applySet(int v, int length, long x) {
        sum[v] = x * length;
        set[v] = x;
        add[v] = 0;                                         // older adds no longer matter
    }

    /** Hands the note of v to its two children. */
    static void push(int v, int from, int mid, int to) {
        if (set[v] != 0) {
            applySet(2 * v, mid - from + 1, set[v]);
            applySet(2 * v + 1, to - mid, set[v]);
            set[v] = 0;
        } else if (add[v] != 0) {
            applyAdd(2 * v, mid - from + 1, add[v]);
            applyAdd(2 * v + 1, to - mid, add[v]);
            add[v] = 0;
        }
    }

    /** Type 1 adds x to the places a..b, type 2 sets them to x. Node v covers from..to. */
    static void change(int v, int from, int to, int a, int b, int type, long x) {
        if (b < from || to < a) return;                     // no common place
        if (a <= from && to <= b) {                         // the whole block changes: note it and stop
            if (type == 1) applyAdd(v, to - from + 1, x);
            else applySet(v, to - from + 1, x);
            return;
        }
        int mid = (from + to) / 2;
        push(v, from, mid, to);
        change(2 * v, from, mid, a, b, type, x);
        change(2 * v + 1, mid + 1, to, a, b, type, x);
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

#### Time complexity

**O(n + q log n).** Building visits each of the 2n − 1 nodes once.

For a query, look at one level of the tree. Only the nodes that contain an end of the range can be partly inside, and there are at most two of them. Only these two call their children, so each level has at most four calls. For n = 200,000 there are 19 levels. The exact maximum is 71 calls: at most 18 nodes on each of the two border paths, with the root counted once, make 35 nodes that go on, and 1 + 2 · 35 = 71. Each call does a constant amount of work, including a push.

So 200,000 queries need at most about 1.4 · 10^7 calls. By the rough rule of 10^8 simple steps per second that is well within the limit. On my laptop the program took between 0.15 and 0.29 seconds for the same two inputs as in Approach 2.

#### Space complexity

**O(n)**: three `long` arrays with 2 · 262,144 places each, about 12.6 MB for n = 200,000. The recursion is at most 19 calls deep, so O(log n) for the call stack.

#### The bridge to the next approach

> "This is my answer. One thing bothers me a little: two kinds of notes and a rule for each pair. If a third kind comes, for example 'multiply by x', the table grows. Is there one kind of note that covers them all? Both changes replace a value y by a simple formula of y. Let me look at that."

### Alternative: One kind of note, "times m, plus c"

#### What I say out loud

> "Adding x turns y into 1 · y + x. Setting to x turns y into 0 · y + x. So both are 'm times y plus c', with different m and c. Then I need only one kind of note, with two numbers, and one rule for combining."

#### Intuition

Take a note (m, c), and then a new change (m', c'). A value y first becomes m · y + c. Then it becomes

```text
m' * (m * y + c) + c'   =   (m' * m) * y  +  (m' * c + c')
                             new times       new plus
```

This is again "times something, plus something". So two notes always combine into one. The empty note is (1, 0), because 1 · y + 0 = y.

| Old note | New change | Combined | In words |
|---|---|---|---|
| (1, 1) | set to 4: (0, 4) | (0, 4) | the add disappears |
| (0, 4) | add 2: (1, 2) | (0, 6) | the set grows |
| (1, 1) | add 2: (1, 2) | (1, 3) | the adds are added up |

The three rules from before come out by themselves.

#### Algorithm

1. Same tree as in Approach 3, with the arrays `times` and `plus`. At the start, `times` is 1 and `plus` is 0 everywhere.
2. `apply(v, length, m, c)`: the sum becomes m · sum + c · length. The note becomes (m · times, m · plus + c).
3. `push`, `change` and `query` stay the same, with one kind of note.

#### Why it is correct

The formula above shows that the combined note does the same as the two changes in their order. For the sum: if every value y in a block becomes m · y + c, then the sum becomes m times the old sum, plus c for each of the values. The rest of the argument is the one from Approach 3, because it only used that notes can be combined.

#### Dry run

Example 2. The nodes without a comment in the last column have the note (1, 0).

| Query | Step | Nodes afterwards |
|---|---|---|
| `1 1 6 1` | node 1 gets (1, 1) | node 1: 21, (1, 1) |
| `2 1 3 4` | push at node 1, then node 2 gets (0, 4) | node 2: 12, (0, 4); node 3: 12, (1, 1); node 1: 24 |
| `1 1 6 2` | node 1 gets (1, 2) | node 1: 36, (1, 2) |
| `3 2 5` | push at node 1 | node 2: 18, (0, 6); node 3: 18, (1, 3) |
| | push at the nodes 2 and 4 | nodes 9 and 5: **read 6** and **6** |
| | push at node 3 | node 6: **read 12** |

It prints `24`. Compare the notes with those in Approach 3: (0, 6) is "set 6", and (1, 3) is "add 3".

#### Java code

```java title="Alternative: one kind of note, times m plus c"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.Arrays;

public class Main {
    static long[] sum;                                      // the true sum of the node's block
    static long[] times, plus;                              // both children owe: value = times * value + plus

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), q = read(in);
        int leaves = 1;
        while (leaves < n) leaves *= 2;
        sum = new long[2 * leaves];
        times = new long[2 * leaves];
        plus = new long[2 * leaves];
        Arrays.fill(times, 1);                              // "1 * value + 0" changes nothing
        build(in, 1, 1, n);

        StringBuilder out = new StringBuilder();
        for (int k = 0; k < q; k++) {
            int type = read(in), a = read(in), b = read(in);
            if (type == 3) out.append(query(1, 1, n, a, b)).append('\n');
            else change(1, 1, n, a, b, type == 1 ? 1 : 0, read(in));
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

    /** Every value y in the block of v becomes m * y + c. */
    static void apply(int v, int length, long m, long c) {
        sum[v] = m * sum[v] + c * length;
        times[v] = m * times[v];
        plus[v] = m * plus[v] + c;
    }

    static void push(int v, int from, int mid, int to) {
        if (times[v] == 1 && plus[v] == 0) return;
        apply(2 * v, mid - from + 1, times[v], plus[v]);
        apply(2 * v + 1, to - mid, times[v], plus[v]);
        times[v] = 1;
        plus[v] = 0;
    }

    static void change(int v, int from, int to, int a, int b, long m, long c) {
        if (b < from || to < a) return;
        if (a <= from && to <= b) {
            apply(v, to - from + 1, m, c);
            return;
        }
        int mid = (from + to) / 2;
        push(v, from, mid, to);
        change(2 * v, from, mid, a, b, m, c);
        change(2 * v + 1, mid + 1, to, a, b, m, c);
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

#### Time complexity

**O(n + q log n)**, with the same calls as in Approach 3. On my laptop it took between 0.15 and 0.31 seconds for the same two inputs.

#### Space complexity

**O(n)**: three `long` arrays, as before, and O(log n) for the recursion.

## 5. Comparison table

n = number of values, q = number of queries. No approach depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Change value by value | O(sum of the range lengths + q) | O(n · q) | O(n) |
| 2. Blocks with a note | O(n + q · √n) | O(n + q · √n) | O(n) |
| 3. Lazy segment tree | O(n + q log n) | O(n + q log n) | O(n) |
| Alternative: times m, plus c | O(n + q log n) | O(n + q log n) | O(n) |

The auxiliary space includes the stored values. The output is not counted.

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Change value by value | Short, hard to get wrong | Up to 4 · 10^10 steps | As a reference for tests, or for short ranges |
| 2. Blocks with a note | No recursion; shows the note idea in its easiest form | Up to 2,231 steps per query | If the tree doesn't come together in time |
| 3. Lazy segment tree | Fast; the notes can be read in plain words | Several rules that must fit together | The answer in an interview |
| Alternative: times m, plus c | One rule for all notes; multiplication comes for free | The formula needs an explanation | If more kinds of changes are expected |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. Start with one block and its note, and write down the small table with the three rules. Then say that every node of a segment tree gets such a note.

**Is it optimal?** In the worst case a correct program has to read essentially the whole input, so O(n + q) is a lower bound. The tree adds a factor of log n. For this problem size nothing is gained by looking for less.

**When another one is better in practice:** if there are only adds and no sets, two [[a12-fenwick|Fenwick trees]] are shorter and use less memory. If multiplications may come, start with the alternative.

**Where to stop:** after Approach 3 with a tested push. Mention "times m, plus c" in one sentence.

## 7. Interview script: code it and test it

### What I say while coding

> "First I write down what the arrays mean. `sum[v]` is right for the block of v. `set[v]` and `add[v]` are what the children still have to do."

> "0 means 'no note'. That's allowed, because x is at least 1. If x could be 0, I'd need an extra boolean for the set note."

> "I write `applyAdd` and `applySet` first. They're used in two places: when a change covers a node, and in the push. So the rules for combining are in one place."

> "In `change` there's a fixed order: push, children, compute the sum again. If I forget the push, old notes get lost or come too late. If I forget the last line, the upper sums are old."

> "`query` pushes too. A question changes the inside of the tree, but not the values it stands for."

> "`x * length` must be computed as `long`, so the parameter x is a `long`."

### Testing out loud

**A normal case, Example 2:** the add goes to the root. The set pushes it down and replaces it at node 2. The second add stays at the root until the question comes. It prints `24`. Correct.

**One value, `7`, with ask, add 2, ask, set 5, ask:** the root is a leaf and always completely inside. Its sum is 7, 9, 5. It prints `7 9 5`. No push is ever needed. Correct.

**Add, then set: `1 1 1 1`, add 5 to all, set all to 2, ask 1 to 1, ask 1 to 4:** the root has 24 with add 5, then 8 with set 2, and the add note is deleted. The first question pushes set 2 to the nodes 2 and 4. It prints `2` and `8`. Correct.

**Set, then add: the same array, set all to 2, add 5 to all, the same questions:** the root has 8 with set 2, then 28 with set 7. The leaf gets 7. It prints `7` and `28`. Correct.

**Set all, then one position: `1 2 3 4`, set 1 to 4 to 9, set 2 to 2 to 1, ask 1 to 4, 1 to 1, 3 to 3:** the second set pushes 9 to the nodes 2 and 3, then to the leaves 4 and 5, and then leaf 5 becomes 1. Node 2 is 10, the root is 28. The last question pushes the 9 of node 3 to its leaves. It prints `28 9 9`. Correct.

**Sums above `int`: 3,000 values of 10^6, ask, add 10^6 to all, ask:** it prints `3000000000` and `6000000000`. Correct.

**Only changes: `1 2` with add 3 to both, then set position 1 to 4:** node 1 has 9 at the end, and nothing is printed. Correct.

**Official tests:** the site stores one small CSES test for this problem, with n = 100 and 100 queries. All programs on this page pass it. That is little. So I also compared them with a plain array on small random inputs with every possible range. Approaches 2 and 3 and the alternative also ran with n = q = 200,000 against a separate reference program.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 4 min | Three kinds of queries, the order of add and set |
| Direct solution | 2 min | Name it and its cost |
| One block with a note | 6 min | Sum in one step, the table of three rules |
| The tree with notes | 8 min | Picture, push, why older notes lie lower |
| Code | 12 min | apply, push, change, query |
| Test | 6 min | Set then add, add then set, question below a note |
| Challenges and follow-ups | 6 min | Invariant, further kinds of changes |
| Reserve | 1 min | |

**Where the time should go:** into the meaning of a note and the table of rules. The recursion is then the usual one of a segment tree.

**If you get stuck:**

1. Leave out the sets. Write the tree with adds only, and test it. Then add the set note.
2. If results are wrong, print sum and note of every node after each query for four values. The first node whose sum doesn't fit shows the missing push or the missing recomputation.
3. If the recursion doesn't come together, write the blocks. They use the same rules, without a tree.

## 9. Interviewer challenges

### About the notes

#### How do you know that an old add can't destroy a newer set?

**What they are testing:** whether you can argue about the order of postponed changes.

**How to reason:** where can the older note be when the newer change is written: at the same node, above it, or below it?

**What I say:** "There are three cases. If the old add is at the same node, the set deletes it. If it was above, then the set passed that node on its way down, and pushed the add first. So it has arrived before the set. If it's below, then the set lies above it as a note. When the set is pushed down later, it replaces the add. In all three cases the set wins, and that's right."

**Nuance:** this depends on the push being done by *every* walk that goes below a node, also by `change`. Without the push in `change`, Example 2 gives 26 instead of 24.

#### Why are two numbers per node enough for any number of changes?

**What they are testing:** whether you see that notes must be closed under combination.

**How to reason:** combine two notes and see whether the result is a note of the same kind.

**What I say:** "Because two notes combine into one note. Add and add is an add, set and add is a set, anything and set is a set. So however many changes hit a node, one note remains. If a change couldn't be combined like this, I'd need a list at each node, and the push would no longer cost a constant number of steps."

**Nuance:** the second condition is that the sum of a block can be corrected without looking at its members. For "replace each value by its square root" that isn't possible, so such a change needs a different argument.

### About the code

#### Could a question work without a push?

**What they are testing:** whether you understand the push as a choice.

**How to reason:** what does a question need from the notes above the node which it reads?

**What I say:** "Yes. The question could carry the notes along on its way down and apply them to the sum which it reads. With adds alone this is easy: add up all add notes above, times the common length. With sets, the uppermost set note decides, and then the adds above it. That's correct, but it's a second set of rules. With the push I have one."

**Nuance:** for changes, a similar trick exists if the order doesn't matter, as with adds alone. The notes then stay where they are for ever. With sets and adds mixed, they must be pushed.

#### What is the cost of one query, exactly?

**What they are testing:** whether you can count calls and not only say "log n".

**How to reason:** on each level, how many nodes can be partly inside?

**What I say:** "Only a node that contains a border of the range can be partly inside, so at most two per level. Each of them makes two calls. For 200,000 values the worst case is 71 calls. Each call may include one push, which corrects two nodes. So it's a few hundred simple steps per query."

**Nuance:** if the range is the whole array, it is one call. Long ranges are not slow in this tree.

## 10. Follow-up questions the interviewer might ask

**"What if there are only adds, no sets?"**
Then two Fenwick trees are enough: one for the changes, one for the changes times their position. O(log n) per query, O(n) space. The first half of this idea is on [[cses-range-update-queries|Range Update Queries]].

**"Add a query that multiplies a range by x, modulo a prime."**
Use the alternative. A multiplication is the change (x, 0). All three numbers of a node are kept modulo the prime. O(log n) per query, O(n) space.

**"Now I want the minimum of a range instead of the sum."**
`add x` raises the minimum by x, `set to x` makes it x. The length isn't needed. The notes and their rules stay the same, and the parent takes the smaller child. O(log n) per query, O(n) space.

**"What if the change adds 1, 2, 3, … along the range?"**
The note then holds two numbers, the first amount and the step. Two such notes add up to a note of the same kind. O(log n) per query, O(n) space. See [[cses-polynomial-queries|Polynomial Queries]].

**"n is 10^9, but there are only 200,000 queries, and all values start at 0."**
Create nodes only when a push or a change needs them. Each query creates at most about four nodes per level, so O(q log n) nodes, and O(log n) per query. If all queries are known at the start, you can also use only the end points of the ranges.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Treating the note as part of the node's own sum that is still missing.** Here the sum of the node is already right, and the note is for the children. Both conventions work, but mixing them counts a change twice or not at all.
- **Keeping an add note and a set note without a rule for their order.** "Set 2, then add 5" and "add 5, then set 2" would look the same.
- **Thinking that the direct tree solution is enough.** A segment tree without notes must correct up to 2n − 1 nodes for one change of the whole array. That is slower than the plain array.
- **Testing only short ranges.** Example 1 is right for nearly every broken version below. The notes sit at the leaves there, and nothing is ever pushed.

### Implementation mistakes

> [!MISTAKE] The set forgets to delete the add note
> With `1 1 1 1`, add 5 to all, set all to 2, the question 1 to 1 gives `2`, which is right. The next question 1 to 2 gives `14` instead of `4` (verified). The old add note was still there and went down with the second push.

- **An add ignores the set note.** If `applyAdd` always writes to `add[v]`, then set 2 and add 5 gives `2` instead of `7` for position 1 (verified). Example 2 gives `20` (verified).
- **No push in `query`.** Example 2 gives `10` instead of `24` (verified): the question reads the old sums below the notes.
- **No push in `change`.** Example 2 gives `26` (verified). For `1 2 3 4` with set all to 9 and set position 2 to 1, the total is `9` instead of `28` (verified).
- **Not computing the sum again after the children.** Example 1 gives `7 9 11` instead of `7 11 15` (verified).
- **Not deleting the note after the push.** For `1 1 1 1`, set all to 9, set position 2 to 1, ask position 1, ask position 2, the last answer is `9` instead of `1` (verified). The old set comes down a second time.
- **Forgetting the length.** `sum[v] += x` gives `21` for Example 2 (verified).
- **`int` for x in the product.** For 3,000 values of 10^6 and an add of 10^6, the second answer is `1705032704` instead of 6000000000 (verified).

## 12. Pattern recognition

**The pattern:** a segment tree with lazy propagation. A change of a whole block is noted at the block and handed down only when somebody goes inside.

**Signals in the problem statement:**

- Changes hit whole ranges, and questions ask about ranges.
- Changes and questions are mixed.
- The new value of a block (its sum, minimum, …) can be computed from the old one and the length, without the members.
- Two changes in a row can be written as one change.

**Related problems in this list:**

- [[cses-dynamic-range-minimum-queries|Dynamic Range Minimum Queries]]: the segment tree itself, with changes of single values.
- [[cses-range-update-queries|Range Update Queries]]: ranges change, but single values are asked, so no push is needed.
- [[cses-polynomial-queries|Polynomial Queries]]: the same tree with a note that is a progression.
- [[cses-prefix-sum-queries|Prefix Sum Queries]]: can be solved with a range add on prefix sums.
- [[cses-range-queries-and-copies|Range Queries and Copies]]: a tree whose old states must stay readable.

**Takeaway:** if you can correct a block without its members, and if two changes combine into one, then put a note at the block and be lazy.

## 13. 60-second revision card

**Key insight:** a change that covers a whole node costs one step: correct the sum and leave a note for the children.

**Invariant:** `sum[v]` is right apart from notes above v. A note at v is newer than everything below v.

**Complexity:** O(n) to build, O(log n) per query, O(n) space.

**Code skeleton** (one method for all three kinds):

```java title="Range Updates and Sums with a lazy segment tree"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static long[] sum, set, add;

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), q = read(in);
        sum = new long[4 * n];
        set = new long[4 * n];
        add = new long[4 * n];
        for (int i = 1; i <= n; i++) go(1, 1, n, i, i, 1, read(in));   // start with zeros, add each value
        StringBuilder out = new StringBuilder();
        while (q-- > 0) {
            int type = read(in), a = read(in), b = read(in);
            long answer = go(1, 1, n, a, b, type, type == 3 ? 0 : read(in));
            if (type == 3) out.append(answer).append('\n');
        }
        System.out.print(out);
    }

    static void apply(int v, int length, int type, long x) {
        sum[v] = (type == 1 ? sum[v] : 0) + x * length;
        if (type == 1 && set[v] == 0) {
            add[v] += x;
        } else {
            set[v] = type == 1 ? set[v] + x : x;
            add[v] = 0;
        }
    }

    /** Types 1 and 2 change the places a..b, type 3 returns their sum. */
    static long go(int v, int from, int to, int a, int b, int type, long x) {
        if (b < from || to < a) return 0;
        if (a <= from && to <= b) {
            if (type != 3) apply(v, to - from + 1, type, x);
            return sum[v];
        }
        int mid = (from + to) / 2, note = set[v] != 0 ? 2 : 1;
        long owed = set[v] + add[v];                        // at most one of the two is not 0
        if (owed != 0) {
            apply(2 * v, mid - from + 1, note, owed);
            apply(2 * v + 1, to - mid, note, owed);
            set[v] = 0;
            add[v] = 0;
        }
        long answer = go(2 * v, from, mid, a, b, type, x) + go(2 * v + 1, mid + 1, to, a, b, type, x);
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

- A set deletes the add note. An add goes into an existing set note.
- Push before going to the children, in changes and in questions.
- Compute `sum[v]` again after the children.
- Multiply by the length, with `long`.

**What to say in one breath:** "I use a segment tree with sums. If a change covers a node, I correct its sum and leave a note, either 'set to s' or 'add d'. A set replaces any note, an add makes an existing note larger. Before I go below a node, I hand its note to both children. So what I read is always up to date, and the order of the changes is kept. Each query takes at most about four calls per level, 71 for 200,000 values."
