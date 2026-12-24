---
problemId: cses-lines-and-queries-ii
title: Lines and Queries II
source: cses
sourceUrl: https://cses.fi/problemset/task/3430
difficulty: hard
patterns: [geometry, li-chao-tree, segment-tree, range-queries]
relatedLessons: [a12-segment-trees, a1-recursion, a3-binary-search, a1-time-complexity, a14-deriving-optimization]
companies: []
timeToSolve: 50
---

## 1. Problem restatement

You get n queries, one after the other. There are two kinds:

- `1 a b l r`: add the line y = a·x + b. It is active only for the positions l to r, both included.
- `2 x`: look at all lines added so far that are active at x. Print the greatest height that any of them has at x. If no line is active at x, print `NO`.

**Example 1** (the CSES example)

```text
Input                 Output
6
1 1 2 1 3             x + 2, active from 1 to 3
2 3                   5
2 4                   NO
1 0 4 1 5             the flat line 4, active from 1 to 5
2 3                   5
2 4                   4
```

At x = 4 the first line would have the height 6, but it ends at 3. So the first answer there is `NO`. Later the flat line is active at 4.

**Example 2** (an extra example)

```text
Input                 Output
11
2 2                   NO
1 0 3 0 5             the flat line 3, active from 0 to 5
1 2 -5 2 6            2x - 5, active from 2 to 6
2 2                   3
2 5                   5
2 6                   7
2 7                   NO
1 -1 6 0 7            -x + 6, active from 0 to 7
2 0                   6
2 4                   3
2 7                   -1
```

The first query is a question, and there is no line yet. The last answer is −1, a real height. It is not the same as `NO`.

**What the problem statement guarantees**

- 1 ≤ n ≤ 2 · 10^5.
- −10^9 ≤ a, b ≤ 10^9.
- 0 ≤ x ≤ 10^5, and x is a whole number.
- 0 ≤ l ≤ r ≤ 10^5.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. It helps a lot if you know how to solve the version in which every line is active everywhere. The new difficulty is the range of each line.

**How to practise**

1. Set a timer for 50 minutes and talk out loud.
2. Write the direct solution, and count its steps for 100,000 lines and 100,000 questions.
3. Suppose that all lines are active everywhere. How would you do that quickly?
4. Take one line that is active from 1 to 6 among the places 0 to 7. Into how few natural blocks can you cut this range?
5. Test with both examples, with ranges of one single place, and with negative heights.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> A line that is active in a whole block of places behaves there like a normal line without limits. Can you cut every range into a few blocks, so that all lines use the same set of possible blocks?

> [!HINT] Hint 2: the kind of tool you need
> A segment tree cuts each range into O(log) nodes. Inside one node that is covered completely, you can compare two lines in the middle and send the loser to one side. That is a Li Chao tree, and both ideas can share one tree.

> [!HINT] Hint 3: almost the whole plan
> Walk down from the root and split the range of the new line. In each node that lies completely inside l..r, start the Li Chao step: the winner in the middle stays, the loser goes to the one child where it can still win. For a question, walk from the root to the leaf of x and take the maximum. Don't stop at an empty node, because lines may hang below it.

**Check yourself before revealing the walkthrough**

- [ ] Example 1 gives 5, NO, 5, 4
- [ ] Example 2 gives NO, 3, 5, 7, NO, 6, 3, −1
- [ ] A height of −1 or 0 is printed as a number, not as NO
- [ ] A line with l = r works
- [ ] I can say why a loser that goes down stays inside its range

## 3. Interview script: understand the problem (≈4 min)

**Me:** A line has a range now. Are both ends included?

**Interviewer:** Yes, l and r are included.

**Me:** Can the first query be a question?

**Interviewer:** Yes. Then no line is active.

**Me:** So I print `NO`. And if the greatest height is negative, that's still a normal answer. I need a mark for "no line" that can't be a height. The lowest height is −10^9 · 10^5 − 10^9 = −100,001,000,000,000. So `Long.MIN_VALUE` is safe, but −1 or 0 is not.

**Interviewer:** Good.

**Me:** Let me draw Example 2, after all three lines.

```text
x                0    1    2    3    4    5    6    7
3                3    3    3    3    3    3    .    .
2x - 5           .    .   -1    1    3    5    7    .
-x + 6           6    5    4    3    2    1    0   -1
greatest         6    5    4    3    3    5    7   -1
```

**Me:** Without ranges, the leaders would get steeper from left to right. Here they don't: the slopes are −1, −1, −1, 0, 0, 2, 2, −1. A line can lead, stop at its end, and a flatter one takes over again. So one sorted border for all places is not enough.

**Interviewer:** Right. That's the difficulty.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| n ≤ 2 · 10^5 | Trying each line for each question means up to 10^10 checks. A query may cost some hundred steps. |
| 0 ≤ l ≤ r ≤ 10^5 | Ranges over 100,001 fixed places. A tree over the places fits. |
| 0 ≤ x ≤ 10^5, whole numbers | Each question is one leaf of such a tree. |
| −10^9 ≤ a, b ≤ 10^9 | Heights reach about ±10^14, so I need `long`. |
| Time limit 1 s | Up to 1,000,000 numbers must be read quickly. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| l and r are included | A line with l = r is active at exactly one place. |
| The first query can be a question | The empty state must give `NO`. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| A question sees only the lines before it | The example shows it. I answer in the given order. |
| Lines may be equal, and ranges may overlap in any way | Nothing forbids it. |

### Edge cases I will keep in mind

- A question before any line.
- A range of one single place, asked there and next to it.
- Heights of −1 and 0, which must not be confused with "no line".
- The lowest possible height, at the last place.
- Two ranges that touch, such as 0 to 3 and 4 to 7.
- Equal lines on the same range.

## 4. Think out loud: from first idea to best solution

> "The two direct ways are again too slow: all lines per question, or all places per line. If every line were active everywhere, I'd use a Li Chao tree. So I want to cut each range into pieces in which the line is active completely. A segment tree does this cutting."

### Approach 1: Try every line for each question (too slow)

#### What I say out loud

> "I store all lines with their ranges. For a question I go through all of them, skip those that are not active at x, and take the greatest height."

#### Intuition

This is the definition from the problem text. A line costs one step, a question looks at everything.

#### Algorithm

1. For `1 a b l r`: append the line to the list.
2. For `2 x`: start with `NONE`, a number far below every height. For each line with l ≤ x ≤ r, take the maximum with a·x + b.
3. Print `NO` if the result is still `NONE`.

#### Why it is correct

Each line added so far is checked, and exactly the active ones count. No real height is equal to `NONE`, since heights are never below about −10^14.

#### Dry run

Example 1.

| Query | Active lines at x | Heights | Output |
|---|---|---|---|
| `1 1 2 1 3` | | | |
| `2 3` | x + 2 | 5 | 5 |
| `2 4` | none, x + 2 ends at 3 | | NO |
| `1 0 4 1 5` | | | |
| `2 3` | x + 2, 4 | 5, 4 | 5 |
| `2 4` | 4 | 4 | 4 |

#### Java code

```java title="Approach 1: try every line for each question (only for small inputs)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static final long NONE = Long.MIN_VALUE;                // far below every real value

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in);
        int[][] line = new int[n][];                        // {a, b, l, r}
        int lines = 0;
        StringBuilder out = new StringBuilder();
        for (int q = 0; q < n; q++) {
            if (read(in) == 1) {
                line[lines++] = new int[] {read(in), read(in), read(in), read(in)};
            } else {
                long best = tryAll(line, lines, read(in));
                out.append(best == NONE ? "NO" : Long.toString(best)).append('\n');
            }
        }
        System.out.print(out);
    }

    static long tryAll(int[][] line, int lines, int x) {
        long best = NONE;
        for (int i = 0; i < lines; i++) {
            int[] g = line[i];
            if (g[2] <= x && x <= g[3]) best = Math.max(best, (long) g[0] * x + g[1]);
        }
        return best;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

`StreamTokenizer` is much faster than `Scanner`, and all answers are printed at once.

#### Time complexity

**O(L · Q)** for L lines and Q questions, L + Q = n. The worst case is 100,000 · 100,000 = 10^10 checks, more than a minute at a rough 10^8 simple steps per second.

#### Space complexity

**O(L)** for the lines. The output text needs O(Q), here and in all other approaches.

#### The bridge to the next approach

> "Questions repeat the same work. There are only 100,001 places, so I can keep the best height of each place. A line then changes the places from l to r."

### Approach 2: Store the best height of every place (too slow)

#### What I say out loud

> "`best[x]` is the greatest active height at x. A new line updates the entries from l to r. A question reads one entry."

#### Intuition

The range makes this rung better than before: a short line costs only a few steps.

```text
x                    0    1    2    3    4    5    6
at the start         -    -    -    -    -    -    -
after x + 2, 1..3    -    3    4    5    -    -    -
after 4, 1..5        -    4    4    5    4    4    -
```

Notice that the dash is a state of its own: there is no line yet. In the code it is `NONE`.

#### Algorithm

1. Fill `best` with `NONE`.
2. For a line: for x from l to r, set `best[x]` to the maximum of `best[x]` and a·x + b.
3. For a question: print `best[x]`, or `NO` if it is `NONE`.

#### Why it is correct

**Invariant:** `best[x]` is the maximum over all lines so far that are active at x. A new line changes this only for places in its range, and the loop visits exactly these.

#### Dry run

Example 1, with the places 0 to 6 of the table.

| Query | `best[0..6]` | Output |
|---|---|---|
| `1 1 2 1 3` | -, 3, 4, 5, -, -, - | |
| `2 3` | | 5 |
| `2 4` | | NO |
| `1 0 4 1 5` | -, 4, 4, 5, 4, 4, - | |
| `2 3` | | 5 |
| `2 4` | | 4 |

#### Java code

```java title="Approach 2: store the best height of every place (only for small inputs)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.Arrays;

public class Main {
    static final long NONE = Long.MIN_VALUE;                // far below every real value

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in);
        long[] best = new long[100_001];                    // best[x] = highest value at x so far
        Arrays.fill(best, NONE);
        StringBuilder out = new StringBuilder();
        for (int q = 0; q < n; q++) {
            if (read(in) == 1) {
                writeLine(best, read(in), read(in), read(in), read(in));
            } else {
                long value = best[read(in)];
                out.append(value == NONE ? "NO" : Long.toString(value)).append('\n');
            }
        }
        System.out.print(out);
    }

    static void writeLine(long[] best, long a, long b, int l, int r) {
        for (int x = l; x <= r; x++) best[x] = Math.max(best[x], a * x + b);
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(sum of the range lengths + Q)**. In the worst case, 200,000 lines cover all 100,001 places: 2 · 10^10 updates. If all ranges are short, this program is good.

#### Space complexity

**O(P)** for P = 100,001 places.

#### The bridge to the next approach

> "A long range is expensive, because I touch each place. I'd like to say 'the whole block 0 to 49,999' in one step. A segment tree offers such blocks: every range can be cut into at most two nodes per level. So let me first store the lines at the nodes and see what a question has to do."

### Approach 3: Lists of lines in a segment tree (too slow)

#### What I say out loud

> "Each node of a segment tree gets a list of lines. A line is written into the few nodes that cover its range exactly. A question at x collects the lists on the path from the leaf of x to the root."

#### Intuition

A [[a12-segment-trees|segment tree]] over the places has a node for each block of 1, 2, 4, 8, … neighbouring places. For the places 0 to 7, the line 2x − 5 with the range 2 to 6 needs three nodes:

```text
node 1        [ 0..7                                  ]
nodes 2, 3    [ 0..3             ][ 4..7              ]
nodes 4 to 7  [ 0..1   ][ 2..3 # ][ 4..5 # ][ 6..7    ]
leaves 8..15  [0 ][ 1 ][ 2 ][ 3 ][ 4 ][ 5 ][ 6 # ][ 7 ]

# = the nodes that get the line 2x - 5, active from 2 to 6
```

Notice that the three marked blocks cover 2 to 6 completely and nothing else. The path of x = 5 goes through the leaf 13 and the nodes 6, 3 and 1. It meets the mark in node 6, exactly once.

So the ranges are gone: inside a node, each line of its list is active everywhere. No check of l and r is needed any more.

#### Algorithm

1. Leaf `LEAVES + x` stands for the place x. The parent of node v is v / 2.
2. **Add:** start with the leaves of l and r. If l is a right child, write the line into node l and go one to the right. If r is a left child, write it into node r and go one to the left. Then go up one level. Stop when l has passed r.
3. **Ask:** go from the leaf of x up to the root. Compute the heights of all lines in the lists on this way.

The lists are linked lists in two arrays: each entry knows its line and the next older entry.

#### Why it is correct

The chosen nodes don't overlap, and together they cover l..r exactly. So for a place inside the range, exactly one node on its path holds the line. For a place outside, none does. The question therefore sees each active line once, and no other line.

#### Dry run

Example 2 with 8 leaves. The lines are numbered 0, 1, 2.

| Query | Nodes | Heights | Output |
|---|---|---|---|
| `2 2` | path 10, 5, 2, 1: all lists are empty | | NO |
| `1 0 3 0 5` | line 0 is written into nodes 6 and 2 | | |
| `1 2 -5 2 6` | line 1 is written into nodes 14, 5 and 6 | | |
| `2 2` | node 5: line 1, node 2: line 0 | −1, 3 | 3 |
| `2 5` | node 6: line 1 and line 0 | 5, 3 | 5 |
| `2 6` | node 14: line 1 | 7 | 7 |
| `2 7` | path 15, 7, 3, 1: all lists are empty | | NO |
| `1 -1 6 0 7` | line 2 is written into node 1 | | |
| `2 0` | node 2: line 0, node 1: line 2 | 3, 6 | 6 |
| `2 4` | node 6: line 1 and line 0, node 1: line 2 | 3, 3, 2 | 3 |
| `2 7` | node 1: line 2 | −1 | −1 |

#### Java code

```java title="Approach 3: lists of lines in a segment tree (only for small inputs)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.Arrays;

public class Main {
    static final long NONE = Long.MIN_VALUE;                // far below every real value
    static final int LEAVES = 1 << 17;                      // leaf LEAVES + x stands for the place x
    static int[] newest;                                    // node v: its newest list entry, 0 = empty list
    static int[] lineOf, older;                             // the list entries, counted from 1
    static int entries;

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        newest = new int[2 * LEAVES];
        lineOf = new int[1 << 10];
        older = new int[1 << 10];
        entries = 0;
        int n = read(in);
        long[] slope = new long[n], start = new long[n];
        int lines = 0;
        StringBuilder out = new StringBuilder();
        for (int q = 0; q < n; q++) {
            if (read(in) == 1) {
                slope[lines] = read(in);
                start[lines] = read(in);
                int l = LEAVES + read(in), r = LEAVES + read(in);
                while (l <= r) {                            // the few nodes that cover l..r exactly
                    if (l % 2 == 1) append(l++, lines);
                    if (r % 2 == 0) append(r--, lines);
                    l /= 2;
                    r /= 2;
                }
                lines++;
            } else {
                long best = scanLists(slope, start, read(in));
                out.append(best == NONE ? "NO" : Long.toString(best)).append('\n');
            }
        }
        System.out.print(out);
    }

    static void append(int v, int line) {
        if (++entries == lineOf.length) {
            lineOf = Arrays.copyOf(lineOf, 2 * entries);
            older = Arrays.copyOf(older, 2 * entries);
        }
        lineOf[entries] = line;
        older[entries] = newest[v];
        newest[v] = entries;
    }

    /** All lines in the lists on the way from the leaf of x to the root. */
    static long scanLists(long[] slope, long[] start, int x) {
        long best = NONE;
        for (int v = LEAVES + x; v >= 1; v /= 2) {
            for (int e = newest[v]; e != 0; e = older[e]) {
                best = Math.max(best, slope[lineOf[e]] * x + start[lineOf[e]]);
            }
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

**O(L log P + Q · (log P + L))** in the worst case. Adding is fast now. But a question still looks at every active line: if 100,000 lines are active everywhere, their lists are on every path, and 100,000 questions cost 10^10 steps again.

#### Space complexity

**O(P + L log P)**. A line needs at most two entries per level, so up to about 32 for the largest ranges.

#### The bridge to the next approach

> "The ranges are solved. What is slow is the long list in a node. But look at one node alone: all its lines are active in the whole block. This is exactly the easier problem, without ranges! There I don't need a list. I keep the line that wins in the middle, and send the loser to the one half where it can still win.
>
> And the halves of this block are the children of the node. They are already in the tree. So the loser can go down in the same tree."

### Approach 4: Li Chao tree with ranges (recommended)

#### What I say out loud

> "I use one tree for both jobs. First I split the range l..r into nodes that are covered completely. In each of these nodes I hang the line in as in a normal Li Chao tree: the winner in the middle stays, the loser goes to one child or is dropped. A question walks from the root to the leaf of x and takes the maximum. I must not stop at empty nodes."

#### Intuition

There are two kinds of steps, one after the other:

```mermaid title="Adding a line: first split the range, then compete"
flowchart TD
    A["node v with lo..hi, line active in l..r"] --> B{"how do lo..hi and l..r overlap?"}
    B -- "not at all" --> C["do nothing"]
    B -- "partly" --> D["split: same question for both children"]
    B -- "lo..hi lies inside l..r" --> E["compare with the stored line at mid"]
    E --> F["winner stays in v"]
    E --> G["loser goes to the one child where it can still win, or is dropped"]
    G --> E
```

The splitting can go to both children. The competing goes to one child at most. The reason is explained in [[cses-lines-and-queries-i|Lines and Queries I]]: the loser minus the winner is a straight line that is at most 0 in the middle, so it can't be positive on both sides.

**Why can the loser move down without checking its range again?** All lines that reach a node by competing are active in the whole block of the node above. The child is a part of this block. So they are active in the whole child as well.

**Example 2 on the places 0 to 7,** after all lines:

```text
node 1        [ 0..7   -x + 6                         ]
nodes 2, 3    [ 0..3   3         ][ 4..7   empty      ]
nodes 4 to 7  [ 0..1   ][ 2..3   ][ 4..5   ][ 6..7    ]
                empty     2x - 5     3        empty
leaves                                [ 5: 2x-5 ][ 6: 2x-5 ]
```

Notice node 3. It is empty, but there are lines below it. In the tree without ranges this could not happen. Here a line can start its way at a deep node.

#### Algorithm

**`addRange(v, lo, hi, …)`:**

1. If lo..hi and l..r have nothing in common, return.
2. If lo..hi lies inside l..r, call `pushDown` for this node.
3. Otherwise call `addRange` for both halves.

**`pushDown`:** as long as the node is used, let the two lines compete at mid. The winner stays. Go left with the loser if it is higher at lo, go right if it is higher at hi, stop otherwise. If the node is empty, put the line there.

**Ask for x:** walk from the root to the leaf of x. Take the maximum over the used nodes. Return `NONE` if there was none.

#### Why it is correct

**Invariant 1:** each stored line is active in the whole block of its node. When a line is hung into a node by `addRange`, the block lies inside l..r. When a loser goes to a child, the block gets smaller. So a question at x only sees lines that are active at x.

**Invariant 2:** for each x, the maximum over the path to x is the maximum of all lines so far that are active at x. A new line reaches the path of each active x exactly once, through the node that contains x. In this node, `pushDown` works as in the tree without ranges: a line is dropped for a place only if another line *in the same block* is at least as high there. That other line is active there too, by Invariant 1. So nothing is lost.

**`NO` is right:** if no line is active at x, then by Invariant 1 all nodes on its path are empty. If a line is active, some node on the path holds one: the first node that the line enters is used from then on.

**The 30-second version to say to the interviewer:**

> "A range is cut into at most two tree nodes per level. In each of them the line is active everywhere, so the normal Li Chao step works: the winner in the middle stays, the loser goes to one child. A loser stays inside its range, because the child is a part of the block. The path to x sees exactly the active lines or something better. Per line that's log squared steps, per question 18."

#### Dry run

Example 2 on the places 0 to 7.

| Line | Hung into node | What happens there |
|---|---|---|
| 3, range 0..5 | 2 (0..3) | empty: put it here |
| | 6 (4..5) | empty: put it here |
| 2x − 5, range 2..6 | 5 (2..3) | empty: put it here |
| | 6 (4..5) | mid 4: 3 : 3, a tie, the line 3 stays. 2x − 5 is higher at hi, 5 : 3, and goes to node 13 (5..5), which is empty |
| | 14 (6..6) | empty: put it here |
| −x + 6, range 0..7 | 1 (0..7) | empty: put it here |

| Question | Path with heights | Output |
|---|---|---|
| `2 2`, at the start | nodes 1, 2, 5, 10: all empty | NO |
| `2 2`, after two lines | 1 empty, 2: 3, 5: −1, 10 empty | 3 |
| `2 5` | 1 and 3 empty, 6: 3, 13: 5 | 5 |
| `2 6` | 1, 3, 7 empty, 14: 7 | 7 |
| `2 7` | 1, 3, 7, 15: all empty | NO |
| `2 0`, after −x + 6 | 1: 6, 2: 3, 4 and 8 empty | 6 |
| `2 4` | 1: 2, 3 empty, 6: 3, 12 empty | 3 |
| `2 7` | 1: −1, 3, 7, 15 empty | −1 |

In four of these questions there is a used node behind an empty one.

#### Java code

```java title="Approach 4: Li Chao tree with ranges (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static final long NONE = Long.MIN_VALUE;                // far below every real value
    static final int LAST = 100_000;                        // the largest x
    static final int NODES = 1 << 18;                       // node v has the children 2v and 2v + 1
    static long[] slope, start;                             // the line that node v holds
    static boolean[] used;                                  // does node v hold a line?

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        slope = new long[NODES];
        start = new long[NODES];
        used = new boolean[NODES];
        int n = read(in);
        StringBuilder out = new StringBuilder();
        for (int q = 0; q < n; q++) {
            if (read(in) == 1) {
                addRange(1, 0, LAST, read(in), read(in), read(in), read(in));
            } else {
                long best = highest(read(in));
                out.append(best == NONE ? "NO" : Long.toString(best)).append('\n');
            }
        }
        System.out.print(out);
    }

    /** Node v stands for lo..hi. Hang the line into the nodes that lie completely inside l..r. */
    static void addRange(int v, int lo, int hi, long a, long b, int l, int r) {
        if (r < lo || hi < l) return;                       // nothing in common
        if (l <= lo && hi <= r) {
            pushDown(v, lo, hi, a, b);                      // active in the whole node
            return;
        }
        int mid = (lo + hi) / 2;
        addRange(2 * v, lo, mid, a, b, l, r);
        addRange(2 * v + 1, mid + 1, hi, a, b, l, r);
    }

    /** The line a * x + b is active in all of lo..hi. It competes with the lines in and below node v. */
    static void pushDown(int v, int lo, int hi, long a, long b) {
        while (used[v]) {
            int mid = (lo + hi) / 2;
            if (a * mid + b > slope[v] * mid + start[v]) {  // the winner in the middle stays here
                long oldSlope = slope[v], oldStart = start[v];
                slope[v] = a;
                start[v] = b;
                a = oldSlope;
                b = oldStart;
            }
            if (a * lo + b > slope[v] * lo + start[v]) {    // the other line can win on one side only
                v = 2 * v;
                hi = mid;
            } else if (a * hi + b > slope[v] * hi + start[v]) {
                v = 2 * v + 1;
                lo = mid + 1;
            } else {
                return;
            }
        }
        used[v] = true;
        slope[v] = a;
        start[v] = b;
    }

    /** The highest active value at x, or NONE. */
    static long highest(int x) {
        long best = NONE;
        int v = 1, lo = 0, hi = LAST;
        while (true) {
            if (used[v]) best = Math.max(best, slope[v] * x + start[v]);
            if (lo == hi) return best;                      // an empty node is no reason to stop
            int mid = (lo + hi) / 2;
            if (x <= mid) {
                v = 2 * v;
                hi = mid;
            } else {
                v = 2 * v + 1;
                lo = mid + 1;
            }
        }
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(log² P) per line and O(log P) per question**, for P = 100,001 places.

- `addRange` finds at most two complete nodes per level.
- From a node on level d, `pushDown` can go down to the last level, so at most 18 − d further steps. Over two nodes per level, this sums up to about 300 steps in the worst case.

So 200,000 lines cost at most about 6 · 10^7 steps, and in practice far fewer, because most losers are dropped early. In a test with 63,245 lines that all matter, I counted at most 54 competing steps for one line. With 100,000 random lines on the range 1 to 99,999, each line was hung into 31 nodes, and there were about 3.1 million competing steps in total. On my laptop, the whole program took between 0.15 and 0.3 seconds for such inputs (JDK 17, three runs each, including the start of the JVM; one machine, so only a rough guide).

The recursion of `addRange` is only 18 levels deep.

#### Space complexity

**O(P)**: 262,144 nodes with one line each, about 4.5 MB. It does not grow with the number of lines, although a line can be stored in several nodes.

## 5. Comparison table

L = number of lines, Q = number of questions, n = L + Q, P = 100,001 places. No approach depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Every line per question | O(L · Q) | O(L · Q) | O(L) |
| 2. Best height of every place | O(sum of range lengths + P + Q) | O(L · P + Q) | O(P) |
| 3. Lists in a segment tree | O(L log P + Q log P + lines looked at) | O(L log P + Q · (log P + L)) | O(P + L log P) |
| 4. Li Chao tree with ranges | O(L log² P + Q log P), often less | O(L log² P + Q log P) | O(P) |

The output is not counted.

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Every line per question | No structure at all | Up to 10^10 checks | If there are few lines or few questions |
| 2. Best height of every place | A question is one look-up | A long range costs up to 100,001 steps | If the ranges are short |
| 3. Lists in a segment tree | Ranges are gone; it can also list all active lines at x | Long lists | As a step on the way, or if all active lines are wanted |
| 4. Li Chao tree with ranges | Fast for every mixture, fixed memory | Two ideas in one tree | The answer in an interview |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 4. Build it in two steps, also when you speak: first the problem without ranges, then the cutting of a range. If time gets short, the first half is already a useful result.

**Is it optimal?** In the worst case a correct program must read essentially all queries, so O(n) is a lower bound. I don't claim that log² P is the best possible for this problem. For the limits here it is far below what the time allows.

**When another one is better in practice:** if all ranges are short, Approach 2 is shorter and as fast.

**Where to stop:** after Approach 4. Making `addRange` a loop or storing the lines more densely saves a small factor, but no idea.

## 7. Interview script: code it and test it

### What I say while coding

> "`addRange` is the usual splitting of a segment tree: nothing in common, completely inside, or both halves."

> "`pushDown` is the Li Chao step. It gets a node in which the line is active everywhere, so it never looks at l and r."

> "In `highest` I go down to the leaf in any case. An empty node says nothing about the nodes below it."

> "For 'no line' I use `Long.MIN_VALUE`. The lowest height is about −10^14, so they can't be mixed up."

> "Heights are computed with `long`, because the slope is stored as `long`."

### Testing out loud

**A normal case, Example 1:** the range 1..3 is cut into 1..1 and 2..3. Both nodes are empty and get x + 2. At x = 3 the path meets node 2..3 with the height 5. At x = 4 all nodes are empty: `NO`. Then the line 4 comes with the range 1..5. In 1..1 it wins with 4 against 3. In 2..3 there is a tie at 2, and at 3 it has 4 against 5, so it is dropped. The node 4..5 is empty and gets it. The answers are 5 and 4. Correct.

**A question before any line, `2 0` and `2 100000`:** all nodes are empty. It prints `NO` twice. Correct.

**A range of one place, 7x − 3 at 4..4, asked at 3, 4, 5:** the line is hung into the leaf of 4 only. It prints `NO`, `25`, `NO`. Correct.

**Heights −1 and 0:** the flat line −1 is active everywhere, the flat line 0 only at 5. Asked at 5 before the second line, it prints −1. Afterwards it prints 0 at 5 and −1 at 6. No `NO` appears. Correct.

**The lowest height, −10^9 · x − 10^9 everywhere:** at x = 100,000 it prints `-100001000000000`, and at 0 it prints `-1000000000`. Correct.

**Two ranges that touch, 2 on 0..3 and 3 on 4..7:** the first one takes one node, the second one the nodes 4..6 and 7..7. Asked at 3, 4 and 8, it prints 2, 3, `NO`. Correct.

**Equal lines on the same range, the line 9 on 3..6 twice:** the second one has a tie at the middle and at both ends of each node, so it is dropped. At 5 it prints 9. Correct.

**Official tests:** the site stores two small CSES tests for this problem, with 100 and 3 queries. All programs on this page pass both. I also compared them with the direct definition on several hundred random inputs, with short and long ranges. Approach 4 ran with 200,000 queries too, among them 63,245 lines that are all needed somewhere and split into many nodes. In these large inputs about 400 answers per input were checked.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 4 min | Both ends included, `NO`, negative heights |
| Direct ways | 3 min | All lines per question, all places per line |
| Without ranges | 9 min | Two lines, winner in the middle, loser to one side |
| With ranges | 7 min | Cut the range into nodes; why the loser stays inside |
| Code | 11 min | `addRange`, `pushDown`, `highest` |
| Test | 5 min | Example 1, one place, height −1 |
| Challenges and follow-ups | 4 min | Cost, empty nodes |
| Reserve | 2 min | |

**Where the time should go:** into the step without ranges. The ranges are a standard segment tree on top of it.

**If you get stuck:**

1. Solve the version in which all lines are active everywhere, and say that you do so.
2. Then ask only this: for which nodes of the tree is a line with a range active everywhere?
3. If the Li Chao step doesn't come to mind, write Approach 3. It shows that you can handle the ranges, and you can name the long lists as the open point.

## 9. Interviewer challenges

### About the idea

#### Why can a loser go down without a check of its range?

**What they are testing:** whether you see how the two parts fit together.

**How to reason:** say in which nodes a line can be, and what a child is.

**What I say:** "A line enters the competition only in a node whose whole block lies inside its range. From there it only moves to children, and their blocks are parts of that block. So the line is active in all places of every node that it ever reaches."

**Nuance:** the same argument covers the line that was stored there before. It may come from a different range, but it is active in this whole block too. That's why comparing the two over the block is fair.

#### Why is it log squared and not log per line?

**What they are testing:** whether you can count nested work.

**How to reason:** count the starting nodes, then the steps from each of them.

**What I say:** "The range is cut into up to two nodes per level, so about 2 log P nodes. From each one, a loser can go down to the leaves, which is up to log P steps. Together that's O(log² P). Summed up exactly, it's about 300 steps at most for 18 levels."

**Nuance:** in my tests with random lines the count was far lower, about one competing step per hung node. The worst case needs many lines that are all useful.

#### Couldn't you keep one sorted border of lines, as without ranges?

**What they are testing:** whether you know what the ranges destroy.

**How to reason:** find the property that the sorted border needs.

**What I say:** "The border works because a steeper line stays ahead once it has caught up. With ranges, the steeper line can end. Then a flatter one leads again. In Example 2 the line −x + 6 leads at the start and again at x = 7. So the slopes along the border no longer rise."

**Nuance:** inside one tree node the property holds again. If all lines are known in advance, one can keep a small border per node. That is an alternative in [[cses-line-segments-trace-ii|Line Segments Trace II]].

### About the details

#### Why must a question not stop at an empty node?

**What they are testing:** whether you copy code from the simpler problem without thinking.

**How to reason:** in the simpler problem each line starts at the root. Is that still true?

**What I say:** "No. A line with a short range starts at a deep node, and the nodes above it can be empty. In Example 1, both lines hang on the last two levels. If I stop at the empty root, every answer is `NO`."

**Nuance:** in `pushDown`, stopping at an empty node is right: the line is put there and is on the path of all places of this block.

## 10. Follow-up questions the interviewer might ask

**"What if all lines are active everywhere?"**
Then each line starts at the root. O(log P) per line and question, O(P) space. See [[cses-lines-and-queries-i|Lines and Queries I]].

**"What if all lines are known first, and you need the answer for every x?"**
The same tree works without the question of order. Or sort by slope and build an envelope per node, which removes one log factor. O(L log L + (L + P) log P) time, O(P + L log P) space. See [[cses-line-segments-trace-ii|Line Segments Trace II]].

**"What if I want the number of the best line, not its height?"**
Store the number next to slope and start and swap it together with them. Same time and space.

**"x, l and r can be up to 10^9."**
If all queries may be read first, collect the asked places, sort them, and build the tree over their order. Compare lines at the real places. The places are no longer evenly spaced, but they are still in order, and that is all the argument about two lines needs. O(log² Q) per line, O(log Q) per question, O(Q) space.

**"What if a line is removed later?"**
Lines that lost are gone, so removing is not possible directly. If all queries are known first, use a segment tree over time and undo the changes. Each line is then added for O(log n) pieces of time. O(n log n log² P) time, and O(n log n + P) space for the lists of lines. For n = 200,000 this is slow in the worst case.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Hanging the line into the root and checking the range only at the end.** A line that is not active in the whole block may push out one that is needed. Without the range check in `addRange`, Example 1 gives `5 6 5 6` instead of `5 NO 5 4` (verified): x + 2 is also counted at x = 4.
- **Accepting a node that is covered only partly.** With `||` instead of `&&` in the test, Example 2 gives `NO 3 5 7 3 6 3 3` instead of `NO 3 5 7 NO 6 3 -1` (verified). Example 1 is still right by luck.
- **Expecting log P steps per line.** Many nodes start their own competition.

### Implementation mistakes

> [!MISTAKE] Stopping a question at an empty node
> This is right for lines without ranges. Here it prints `NO` for all four questions of Example 1 (verified), because the root is empty.

- **Using −1 or 0 as the mark for "no line".** With −1, the last answer of Example 2 becomes `NO` instead of `-1` (verified). The same happens with 0.
- **Heights in `int`.** The line −10^9 · x − 10^9 gives `-1276447232` at x = 100,000 instead of −100001000000000 (verified).
- **Reading the numbers in the wrong order.** A line is `a b l r`. Java evaluates method arguments from left to right, so calling `read` four times inside the call is safe.
- **Forgetting that l = r is allowed.** The splitting must reach single leaves. Test the overlap first. A leaf is then either outside or completely inside, and it is never split.

## 12. Pattern recognition

**The pattern:** cut a range into complete nodes of a segment tree, and solve the version without ranges inside each node.

**Signals in the problem statement:**

- Lines with a range of validity, and the maximum at a place.
- Lines and questions are mixed.
- The places are whole numbers from a small range.
- The version without ranges has a known solution over a tree.

**Related problems in this list:**

- [[cses-lines-and-queries-i|Lines and Queries I]]: the version without ranges, where the tree is explained from zero.
- [[cses-line-segments-trace-ii|Line Segments Trace II]]: all segments are known first, and all places are asked.
- [[cses-line-segments-trace-i|Line Segments Trace I]]: all segments have the same ends.
- [[cses-range-update-queries|Range Update Queries]]: a range is changed and a single place is asked, the same shape with plain numbers.
- [[cses-dynamic-connectivity|Dynamic Connectivity]]: edges with a range in time are cut into tree nodes in the same way.

**Takeaway:** if ranges make a problem hard, let a segment tree cut them. Inside a complete node the ranges are gone.

## 13. 60-second revision card

**Key insight:** in a node that lies completely inside l..r, a line has no range any more. There the normal Li Chao step works, and losers stay inside their range because they only go to children.

**Invariant:** each stored line is active in the whole block of its node. For each x, the best active line is on the path from the root to x.

**Complexity:** O(log² P) per line, O(log P) per question, O(P) space.

**Code skeleton:**

```java title="Lines and Queries II with a Li Chao tree and ranges"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static final int LAST = 100_000;
    static long[] slope, start;
    static boolean[] used;

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        slope = new long[1 << 18];
        start = new long[1 << 18];
        used = new boolean[1 << 18];
        StringBuilder out = new StringBuilder();
        for (int n = read(in); n > 0; n--) {
            if (read(in) == 1) {
                add(1, 0, LAST, read(in), read(in), read(in), read(in));
            } else {
                long best = highest(1, 0, LAST, read(in));
                out.append(best == Long.MIN_VALUE ? "NO" : Long.toString(best)).append('\n');
            }
        }
        System.out.print(out);
    }

    static void add(int v, int lo, int hi, long a, long b, int l, int r) {
        if (r < lo || hi < l) return;
        int mid = (lo + hi) / 2;
        if (lo < l || r < hi) {                             // only partly active: split
            add(2 * v, lo, mid, a, b, l, r);
            add(2 * v + 1, mid + 1, hi, a, b, l, r);
            return;
        }
        long c = slope[v], d = start[v];
        if (!used[v] || a * mid + b > c * mid + d) {        // the winner in the middle stays
            slope[v] = a;
            start[v] = b;
            if (used[v]) add(v, lo, hi, c, d, l, r);        // the loser tries again
            used[v] = true;
        } else if (a * lo + b > c * lo + d) {
            add(2 * v, lo, mid, a, b, l, r);
        } else if (a * hi + b > c * hi + d) {
            add(2 * v + 1, mid + 1, hi, a, b, l, r);
        }
    }

    static long highest(int v, int lo, int hi, int x) {
        long here = used[v] ? slope[v] * x + start[v] : Long.MIN_VALUE;
        if (lo == hi) return here;
        int mid = (lo + hi) / 2;
        return Math.max(here, x <= mid ? highest(2 * v, lo, mid, x) : highest(2 * v + 1, mid + 1, hi, x));
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

**Main traps:**

- Don't stop at empty nodes when you answer a question.
- `Long.MIN_VALUE` means "no line"; −1 and 0 are real heights.
- Split only when the node is partly covered.
- `long` for all heights.

**What to say in one breath:** "A segment tree cuts the range of a line into complete nodes. In each of them I compare it with the stored line in the middle. The winner stays, the loser goes to the one child where it can still win. For a question I walk from the root to the leaf and take the maximum over all used nodes, also behind empty ones. If there was none, I print NO."
