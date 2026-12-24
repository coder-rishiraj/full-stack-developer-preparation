---
problemId: cses-lines-and-queries-i
title: Lines and Queries I
source: cses
sourceUrl: https://cses.fi/problemset/task/3429
difficulty: hard
patterns: [geometry, li-chao-tree, segment-tree, convex-hull-trick]
relatedLessons: [a12-segment-trees, a3-binary-search, a6-bst, a1-time-complexity, a14-deriving-optimization]
companies: []
timeToSolve: 50
---

## 1. Problem restatement

You start with nothing and get n queries, one after the other. There are two kinds:

- `1 a b`: add the straight line y = a·x + b.
- `2 x`: look at all lines added so far. What is the greatest height that any of them has at position x? Print it.

The first query always adds a line.

**Example 1** (the CSES example)

```text
Input                 Output
6
1 1 2                 the line x + 2
2 1                   3
2 3                   5
1 0 4                 the flat line 4
2 1                   4
2 3                   5
```

At x = 1 the line x + 2 has the height 3. After the flat line 4 is added, the greatest height at x = 1 is 4. At x = 3 the first line is still higher, with 5.

**Example 2** (an extra example)

```text
Input                 Output
12
1 0 4                 the line 4
2 0                   4
1 2 -3                the line 2x - 3
2 6                   9
1 -1 6                the line -x + 6
2 0                   6
1 1 2                 the line x + 2
2 2                   4
2 3                   5
2 5                   7
1 1 0                 the line x
2 7                   11
```

At x = 2, three lines meet at the height 4. The last line, x, is never needed: x + 2 is always higher.

**What the problem statement guarantees**

- 1 ≤ n ≤ 2 · 10^5.
- −10^9 ≤ a, b ≤ 10^9.
- 0 ≤ x ≤ 10^5, and x is a whole number.
- The first query is of type 1.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. There are two short solutions that are too slow, and they are slow for opposite reasons. The good one comes from asking how two straight lines can lie to each other.

**How to practise**

1. Set a timer for 50 minutes and talk out loud.
2. Write the direct solution. How many steps does it need for 100,000 lines and 100,000 questions?
3. Note that x is at most 100,000. What could you store for each x? What does a new line cost then?
4. Draw two lines on paper. Compare them at one single place. What do you know about the places on the left and on the right of it?
5. Test with both examples, with parallel lines, and with the greatest possible values.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Two different lines cross at most once. Compare two lines at the middle place of a range. The line that loses there can still be higher on the left part or on the right part. Can it be higher on both?

> [!HINT] Hint 2: the kind of tool you need
> Build a binary tree over the places 0 to 100,000. The root stands for all places, its two children for the two halves, and so on. Each node holds at most one line. This is called a Li Chao tree.

> [!HINT] Hint 3: almost the whole plan
> To add a line, start at the root. If the node is empty, put the line there and stop. Otherwise compare the two lines at the middle place. The winner stays in the node. The loser goes to the half in which it is still higher at the outer end, or it is thrown away if there is no such half. To answer a question, walk from the root down to the place x and take the greatest height of all lines on the way.

**Check yourself before revealing the walkthrough**

- [ ] Example 1 gives 3, 5, 4, 5
- [ ] Example 2 gives 4, 9, 6, 4, 5, 7, 11
- [ ] The line −10^9 · x − 10^9 gives −100001000000000 at x = 100,000
- [ ] Two equal lines cause no endless loop
- [ ] I can say why the losing line has to go to only one side

## 3. Interview script: understand the problem (≈4 min)

**Me:** I get lines and questions in a mixed order. A question looks only at lines that were added before it?

**Interviewer:** Yes, at all lines so far.

**Me:** Lines are never removed?

**Interviewer:** Never.

**Me:** Good, that helps: once a line is beaten at some place, it stays beaten there for ever. And x is a whole number from 0 to 100,000. So there are only 100,001 places that can be asked about.

**Interviewer:** How large can a height be?

**Me:** 10^9 · 10^5 + 10^9 = 100,001,000,000,000, about 10^14. That needs `long`. It can also be negative, so I must not start a maximum with 0.

**Me:** Let me write down the heights of Example 2 for the first places.

```text
x                 0    1    2    3    4    5    6    7
4                 4    4    4    4    4    4    4    4
2x - 3           -3   -1    1    3    5    7    9   11
-x + 6            6    5    4    3    2    1    0   -1
x + 2             2    3    4    5    6    7    8    9
greatest          6    5    4    5    6    7    9   11
```

**Me:** At the left end the falling line wins, in the middle x + 2, and at the right end the steepest line. So a line can be the best in one part and bad in all others.

**Interviewer:** May I ask at the same place several times?

**Me:** I expect that. The answer can only grow or stay the same.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| n ≤ 2 · 10^5 | 100,000 lines and 100,000 questions make 10^10 pairs. A query may cost some hundred steps at most. |
| 0 ≤ x ≤ 10^5, whole numbers | There are only 100,001 places. A structure over the places fits into memory. |
| −10^9 ≤ a, b ≤ 10^9 | Heights reach about 10^14 in both directions. I need `long`, also inside the comparison. |
| The first query adds a line | Each question has an answer. There is no "no line" case. |
| Time limit 1 s | Up to 600,000 numbers must be read quickly. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| A question sees the lines added before it | I answer the queries in the given order. |
| Lines are never removed | A line that is beaten everywhere can be forgotten for good. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The same line, or a parallel one, may be added again | Nothing forbids it. The program must not loop for ever on a tie. |
| There may be no question at all | Then the program prints nothing. |

### Edge cases I will keep in mind

- One line and no question.
- Only very negative heights.
- The greatest possible height.
- Parallel lines and equal lines.
- Three lines that meet in one point.
- Questions at the last place, x = 100,000.

## 4. Think out loud: from first idea to best solution

> "I can do the work when a question comes, or when a line comes. The first way tries every line per question. The second way updates every place per line. Both are too slow. The way out is a property of straight lines: one comparison in the middle settles half of the places."

### Approach 1: Try every line for each question (too slow)

#### What I say out loud

> "I store all lines in a list. For a question I compute the height of each line at x and keep the greatest one."

#### Intuition

This follows the problem text word by word. It does nothing when a line arrives and everything when a question arrives.

#### Algorithm

1. For `1 a b`: append the line to the list.
2. For `2 x`: compute a·x + b for all lines in the list and print the maximum.

#### Why it is correct

The list contains the lines added so far and no others. The loop looks at each of them.

#### Dry run

Example 1.

| Query | Lines in the list | Heights at x | Output |
|---|---|---|---|
| `1 1 2` | x + 2 | | |
| `2 1` | x + 2 | 3 | 3 |
| `2 3` | x + 2 | 5 | 5 |
| `1 0 4` | x + 2, 4 | | |
| `2 1` | x + 2, 4 | 3, 4 | 4 |
| `2 3` | x + 2, 4 | 5, 4 | 5 |

#### Java code

```java title="Approach 1: try every line for each question (only for small inputs)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in);
        long[] slope = new long[n], start = new long[n];    // line i is slope[i] * x + start[i]
        int lines = 0;
        StringBuilder out = new StringBuilder();
        for (int q = 0; q < n; q++) {
            if (read(in) == 1) {
                slope[lines] = read(in);
                start[lines++] = read(in);
            } else {
                out.append(tryAll(slope, start, lines, read(in))).append('\n');
            }
        }
        System.out.print(out);
    }

    /** The highest value of the first lines at x. */
    static long tryAll(long[] slope, long[] start, int lines, int x) {
        long best = Long.MIN_VALUE;
        for (int i = 0; i < lines; i++) best = Math.max(best, slope[i] * x + start[i]);
        return best;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

`StreamTokenizer` reads one number after another and is much faster than `Scanner`. All answers are collected in one `StringBuilder`, because printing line by line is slow.

I call b the *start* of a line, since it is the height at x = 0.

#### Time complexity

**O(L · Q)** for L lines and Q questions, with L + Q = n. The worst case is half and half: 100,000 · 100,000 = 10^10 heights. At a rough 10^8 simple steps per second, that is more than a minute.

#### Space complexity

**O(L)** for the lines. The printed text needs O(Q), here and in all other approaches.

#### The bridge to the next approach

> "The same place can be asked many times, and each time I compare all lines again. The best height at a place only changes when a line is added. There are only 100,001 places. So I could store the best height for each place."

### Approach 2: Store the best height of every place (too slow)

#### What I say out loud

> "`best[x]` is the greatest height at x so far. A question is one look into the table. For a new line I go over all places and raise the entries that the line beats."

#### Intuition

The costs are turned around: the question is free, and the line is expensive.

```text
x                       0    1    2    3    4   ...
after x + 2             2    3    4    5    6
the new line 4          4    4    4    4    4
best after both         4    4    4    5    6
                        ^    ^
                        only these two entries change
```

Notice that the entry at x = 2 is a tie, and from there on the new line wins nothing. Still the loop visits all places.

#### Algorithm

1. Fill `best` with a very small number.
2. For `1 a b`: for each x from 0 to 100,000, set `best[x]` to the maximum of `best[x]` and a·x + b.
3. For `2 x`: print `best[x]`.

#### Why it is correct

**Invariant:** after each query, `best[x]` is the maximum of all lines so far at x. A new line changes this maximum only by itself, and the loop compares it at every place.

#### Dry run

Example 1, with the places 0 to 4 of the table.

| Query | `best[0..4]` | Output |
|---|---|---|
| `1 1 2` | 2, 3, 4, 5, 6 | |
| `2 1` | | 3 |
| `2 3` | | 5 |
| `1 0 4` | 4, 4, 4, 5, 6 | |
| `2 1` | | 4 |
| `2 3` | | 5 |

#### Java code

```java title="Approach 2: store the best height of every place (only for small inputs)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.Arrays;

public class Main {
    static final int LAST = 100_000;                        // the largest x

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in);
        long[] best = new long[LAST + 1];                   // best[x] = highest value at x so far
        Arrays.fill(best, Long.MIN_VALUE);
        StringBuilder out = new StringBuilder();
        for (int q = 0; q < n; q++) {
            if (read(in) == 1) writeLine(best, read(in), read(in));
            else out.append(best[read(in)]).append('\n');
        }
        System.out.print(out);
    }

    /** Compare the new line with the old maximum at every x. */
    static void writeLine(long[] best, long a, long b) {
        for (int x = 0; x < best.length; x++) best[x] = Math.max(best[x], a * x + b);
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(L · P + Q)** for P = 100,001 places. 200,000 lines make 2 · 10^10 updates. If there are at most a few hundred lines, this is the best program on the page.

#### Space complexity

**O(P)**: one `long` per place, 0.8 MB.

#### The bridge to the next approach

> "For a new line I compare it with the old maximum at every single place. That treats the lines as if they were any numbers. But they are straight.
>
> Take two lines. They cross at most once. If I compare them at the middle place, I know a winner there. On one of the two sides the winner is ahead for good, because the loser would need a second crossing to win there too. So one comparison settles half of all places. Only on the other half is the question still open.
>
> So: let one stored line stand for a whole range of places, and send the loser into the half where it still has a chance. In that half I do the same again."

### Approach 3: Li Chao tree (recommended)

#### What I say out loud

> "I build a binary tree over the places 0 to 100,000. Each node stands for a range and holds at most one line. A new line meets the line of the root at the middle place. The winner stays. The loser can still be better on only one side, so it goes to that child and meets the next line there. Each step halves the range, so there are at most 18 steps. A question walks from the root to its place and takes the maximum of the lines on the way."

#### Intuition

**Two lines, one comparison.** Compare them in the middle of the range lo..hi. Call the higher one W (winner) and the other one L (loser).

```text
   L                                    W
     \                               /
       \                         /         left of the crossing: L is higher
         \                   /
           \             /                 right of it: W is higher, for good
             \       /
               \ /
              /  \
         /          \
    /                 \
  W                     \
   |            |     |                    |
   lo       crossing  mid                  hi
```

There are three cases for the loser:

- It is higher at the left end lo. Then it can win only on the left.
- It is higher at the right end hi. Then it can win only on the right.
- It is higher at neither end. Then it never wins in this range. Throw it away.

It can't be higher at both ends. A line that is above another one at both ends is above it everywhere between them, also in the middle.

**From two lines to many.** Give each range one line. The structure is the skeleton of a [[a12-segment-trees|segment tree]]: node 1 stands for all places, and node v has the children 2v (left half) and 2v + 1 (right half). It is called a **Li Chao tree**.

The stored line of a node is *not* the best line for the whole range. It is only the line that won the meeting in the middle. The other candidates hang further down. That is why a question has to look at the whole path.

**Example 2 on a small tree.** To fit it on the page, the pictures use the places 0 to 7. The program uses 0 to 100,000. After all lines are added, the nodes hold this:

```mermaid title="Example 2 on the places 0 to 7: the lines in the nodes after all queries"
flowchart TD
    N1["node 1, places 0..7: x + 2"] --> N2["node 2, places 0..3: -x + 6"]
    N1 --> N3["node 3, places 4..7: 2x - 3"]
    N2 --> N4["node 4, places 0..1: empty"]
    N2 --> N5["node 5, places 2..3: 4"]
    N3 --> N6["node 6, places 4..5: empty"]
    N3 --> N7["node 7, places 6..7: empty"]
```

For x = 7, the path is node 1, node 3, node 7. The heights are 9 and 11, and node 7 is empty. The answer is 11. Notice that the root holds x + 2, although 2x − 3 is higher at x = 7. The path finds the better line one level below.

#### Algorithm

**Add a·x + b.** Start with v = 1 and the range 0..100,000.

1. If node v is empty, put the line there and stop.
2. Let mid be the middle of the range. If the new line is higher at mid, swap it with the stored line. Now the line in my hand is the loser.
3. If the loser is higher at lo, go to the left child with the range lo..mid.
4. Otherwise, if it is higher at hi, go to the right child with the range mid + 1..hi.
5. Otherwise throw the loser away and stop.

**Ask for x.** Start at the root. Take the maximum of the heights at x in the visited nodes. Go to the child whose range contains x. Stop at an empty node or at a leaf.

The recipe for one meeting, as a picture:

```mermaid title="One meeting in node v: who stays, and where the loser goes"
flowchart TD
    A["compare both lines at mid"] --> B["the higher one stays in node v"]
    B --> C{"is the loser higher at lo?"}
    C -- yes --> D["loser goes to node 2v, range lo..mid"]
    C -- no --> E{"is the loser higher at hi?"}
    E -- yes --> F["loser goes to node 2v + 1, range mid + 1..hi"]
    E -- no --> G["throw the loser away"]
```

#### Why it is correct

**Invariant:** for every place x, the greatest height on the path from the root to x is the maximum of all lines added so far.

While a line is on its way, one line is in my hand, and the current node stands for lo..hi. I extend the invariant: for places inside lo..hi, the line in my hand counts too. I check that each step keeps it.

- **At the start** the range is everything, and the hand holds the new line. So the statement holds.
- **Swap:** both lines count for all places of lo..hi before and after it. Nothing changes.
- **Go left:** let d(x) be the height of the loser minus the height of the winner. This difference of two lines is a straight line itself. d(mid) ≤ 0, since the loser lost there. If d(lo) > 0, then d falls from left to right. So d(x) ≤ 0 for all x from mid on. In the right half, the stored winner already does the job, and the loser may be forgotten there.
- **Go right:** the same with d(hi) > 0. Then d rises, and d(x) ≤ 0 for all x up to mid.
- **Throw away:** if d(lo) ≤ 0 and d(hi) ≤ 0, then d ≤ 0 between them as well. The stored line is at least as high everywhere in the range.
- **Empty node:** the line now lies on the path of all places in lo..hi.

**The loop ends.** Each step goes to a smaller range. In a range with one place, lo = mid = hi. The loser is not higher at mid, so it is thrown away.

**Stopping at an empty node is safe.** A line passes a node only if it is used. So below an empty node there is nothing.

**The 30-second version to say to the interviewer:**

> "Every node keeps the line that wins at its middle. When a new line comes, the two lines meet in the middle. The loser minus the winner is a straight line that is at most 0 there, so it can be positive on one side only. I send the loser to that side, or drop it. So nothing that could be the maximum is ever lost, and everything that matters for x hangs on the path to x. The path has 18 nodes."

#### Dry run

Example 2 on the places 0 to 7. "3 : 4" means that the new line has the height 3 and the stored one 4.

| Line | Node, range | At mid (new : stored) | Loser at lo and hi | What happens |
|---|---|---|---|---|
| 4 | 1, 0..7 | | | empty: put it here |
| 2x − 3 | 1, 0..7 | mid 3: 3 : 4 | 2x − 3 has −3 : 4 and 11 : 4 | higher at hi: go right |
| | 3, 4..7 | | | empty: put it here |
| −x + 6 | 1, 0..7 | mid 3: 3 : 4 | −x + 6 has 6 : 4 and −1 : 4 | higher at lo: go left |
| | 2, 0..3 | | | empty: put it here |
| x + 2 | 1, 0..7 | mid 3: 5 : 4, swap | 4 has 4 : 2 and 4 : 9 | the old line 4 goes left |
| | 2, 0..3 | mid 1: 4 : 5 | 4 has 4 : 6 and 4 : 3 | higher at hi: go right |
| | 5, 2..3 | | | empty: put the line 4 here |
| x | 1, 0..7 | mid 3: 3 : 5 | x has 0 : 2 and 7 : 9 | higher at neither end: thrown away |

The interesting row is x + 2. It takes the root, and the line 4 has to move. It is still the equal best at x = 2, and it ends in node 5, which covers this place.

The questions, each at its moment in the input:

| Question | Nodes on the path, with heights | Output |
|---|---|---|
| `2 0`, after the line 4 | node 1: 4 | 4 |
| `2 6`, after 2x − 3 | node 1: 4, node 3: 9 | 9 |
| `2 0`, after −x + 6 | node 1: 4, node 2: 6 | 6 |
| `2 2`, after x + 2 | node 1: 4, node 2: 4, node 5: 4 | 4 |
| `2 3` | node 1: 5, node 2: 3, node 5: 4 | 5 |
| `2 5` | node 1: 7, node 3: 7 | 7 |
| `2 7`, after x | node 1: 9, node 3: 11 | 11 |

On the real tree with the places 0 to 100,000, the middle of the root is 50,000. So other lines win the meetings: the root ends with 2x − 3, node 2 with x + 2, node 4 with 4 and node 8 with −x + 6. The seven answers are the same.

#### Java code

```java title="Approach 3: Li Chao tree (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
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
            if (read(in) == 1) add(read(in), read(in));
            else out.append(highest(read(in))).append('\n');
        }
        System.out.print(out);
    }

    /** Hang the line a * x + b into the tree. */
    static void add(long a, long b) {
        int v = 1, lo = 0, hi = LAST;
        while (used[v]) {
            int mid = (lo + hi) / 2;
            if (a * mid + b > slope[v] * mid + start[v]) {  // the new line wins in the middle: swap
                long oldSlope = slope[v], oldStart = start[v];
                slope[v] = a;
                start[v] = b;
                a = oldSlope;
                b = oldStart;
            }
            // Now a * x + b is the line that does not win in the middle. Where can it still win?
            if (a * lo + b > slope[v] * lo + start[v]) {
                v = 2 * v;                                  // only on the left
                hi = mid;
            } else if (a * hi + b > slope[v] * hi + start[v]) {
                v = 2 * v + 1;                              // only on the right
                lo = mid + 1;
            } else {
                return;                                     // nowhere: this line is never needed
            }
        }
        used[v] = true;
        slope[v] = a;
        start[v] = b;
    }

    /** The highest value of all lines at x. */
    static long highest(int x) {
        long best = Long.MIN_VALUE;
        int v = 1, lo = 0, hi = LAST;
        while (used[v]) {
            best = Math.max(best, slope[v] * x + start[v]);
            if (lo == hi) break;
            int mid = (lo + hi) / 2;
            if (x <= mid) {
                v = 2 * v;
                hi = mid;
            } else {
                v = 2 * v + 1;
                lo = mid + 1;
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

**O(n log P)** for P = 100,001 places. Each step of `add` or `highest` goes one level down. The tree has 18 levels, because 100,001 places need 17 halvings.

- One step of `add` computes at most six heights.
- One step of `highest` computes one height.

So 200,000 queries take at most 200,000 · 18 = 3.6 · 10^6 steps. Most lines stop much earlier. In a test with 63,245 lines that all matter somewhere, I counted 931,011 steps, about 15 per line. With 99,937 random lines it was only 227,285 steps. On my laptop, the whole program took between 0.1 and 0.3 seconds for these inputs (JDK 17, three runs each, including the start of the JVM; one machine, so only a rough guide).

#### Space complexity

**O(P)**: 262,144 nodes with two `long` values and one `boolean`, about 4.5 MB. It does not depend on the number of lines, because each node holds one line at most.

#### The bridge to the next approach

> "This is what I'd hand in. It depends on one thing: I know the range of x in advance, and x is a whole number. If x could be anything, I would store the upper border of all lines directly, in sorted order. That is a second way worth knowing."

### Alternative: Keep the upper border in a sorted set

#### What I say out loud

> "I keep only the lines that are the highest somewhere, sorted by slope. From left to right, the best line gets steeper and steeper. For each line I store the last place at which it is the best. A question is a binary search for the first line whose last place is at least x. A new line may remove some neighbours."

#### Intuition

Draw all lines and follow the highest one from left to right. This border is called the **upper envelope**. A steeper line gains on a flatter one with each step to the right. So once a steeper line has taken the lead, the flatter one never comes back. The slopes on the envelope rise from left to right.

```text
Example 2 after the line x + 2

x            0    1    2    3    4    5    6    7   ...
best line   [ -x + 6     ][   x + 2       ][  2x - 3 ...
last place             2                5              no end
```

Notice that the line 4 is missing. It is only as high as the others at x = 2, and nowhere higher.

This is the envelope that [[cses-line-segments-trace-i|Line Segments Trace I]] builds from a sorted list of lines. Here the lines arrive in any order, so I need a sorted structure in which I can insert, a balanced [[a6-bst|search tree]]. In Java that is `TreeSet`.

#### Algorithm

1. `lastAhead(p, q)` for a flatter line p and a steeper line q is the last whole x with p(x) ≥ q(x). This is (p.b − q.b) / (q.a − p.a), rounded down.
2. **Add:** if a parallel line exists, keep the higher one. Find the neighbours by slope, `left` and `right`.
3. If `left` is ahead up to the place at which `right` takes over, the new line is useless.
4. Otherwise remove neighbours on the right whose whole piece is beaten, and then those on the left. Set the last places of the new line and of its left neighbour.
5. **Ask for x:** take the first piece whose last place is at least x.

#### Why it is correct

**Invariant:** the set holds pieces with rising slopes and rising last places. For each whole x, the first piece that reaches x is a highest line there.

If `lastAhead(left, line) >= lastAhead(line, right)`, then at every whole place either `left` or `right` is at least as high as the new line. It is never needed.

Otherwise the new line is needed at some place. To the right it is ahead of `right` up to `lastAhead(line, right)`. If this covers the whole piece of `right`, then `right` has nothing left and goes. The same holds on the left: a piece whose new end is not behind the end of the piece before it is empty. After that, all last places rise again.

#### Dry run

Example 2.

| Query | What happens | Pieces: line (last place) | Output |
|---|---|---|---|
| `1 0 4` | first line | 4 (no end) | |
| `2 0` | first piece | | 4 |
| `1 2 -3` | 4 stays ahead up to x = 3 | 4 (3), 2x − 3 (no end) | |
| `2 6` | second piece | | 9 |
| `1 -1 6` | it is ahead of 4 up to x = 2 | −x + 6 (2), 4 (3), 2x − 3 (no end) | |
| `2 0` | first piece | | 6 |
| `1 1 2` | x + 2 leaves nothing for the line 4: remove it | −x + 6 (2), x + 2 (5), 2x − 3 (no end) | |
| `2 2`, `2 3`, `2 5` | pieces 1, 2, 2 | | 4, 5, 7 |
| `1 1 0` | parallel to x + 2 and lower: ignored | unchanged | |
| `2 7` | third piece | | 11 |

#### Java code

```java title="Alternative: the upper border in a sorted set"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.TreeSet;

public class Main {
    /** A line and the last whole x at which it is the highest. A question is a Piece with only an x. */
    static final class Piece {
        final long a, b;
        final boolean question;
        long last;

        Piece(long a, long b, long last, boolean question) {
            this.a = a;
            this.b = b;
            this.last = last;
            this.question = question;
        }
    }

    static TreeSet<Piece> pieces;                           // the envelope from left to right

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        // Lines are ordered by slope, questions by place. Both orders agree: steeper pieces end later.
        pieces = new TreeSet<>((p, q) ->
                p.question || q.question ? Long.compare(p.last, q.last) : Long.compare(p.a, q.a));
        int n = read(in);
        StringBuilder out = new StringBuilder();
        for (int q = 0; q < n; q++) {
            if (read(in) == 1) {
                add(new Piece(read(in), read(in), Long.MAX_VALUE, false));
            } else {
                int x = read(in);
                Piece p = pieces.ceiling(new Piece(0, 0, x, true));     // the first piece that reaches x
                out.append(p.a * x + p.b).append('\n');
            }
        }
        System.out.print(out);
    }

    static void add(Piece line) {
        Piece same = pieces.floor(line);
        if (same != null && same.a == line.a) {
            if (same.b >= line.b) return;                   // parallel, and not higher
            pieces.remove(same);
        }
        Piece left = pieces.lower(line), right = pieces.higher(line);
        if (left != null && right != null && lastAhead(left, line) >= lastAhead(line, right)) return;

        while (right != null && lastAhead(line, right) >= right.last) {
            pieces.remove(right);                           // its whole piece is below the new line
            right = pieces.higher(line);
        }
        line.last = right == null ? Long.MAX_VALUE : lastAhead(line, right);

        while (left != null) {
            Piece before = pieces.lower(left);
            long end = lastAhead(left, line);
            if (before == null || end > before.last) {
                left.last = end;                            // it keeps a part of its piece
                break;
            }
            pieces.remove(left);
            left = before;
        }
        pieces.add(line);
    }

    /** p is less steep than q: the last whole x at which p is at least as high as q. */
    static long lastAhead(Piece p, Piece q) {
        return Math.floorDiv(p.b - q.b, q.a - p.a);
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

`Math.floorDiv` rounds down also for negative numbers. The normal `/` in Java rounds towards zero, and that is wrong here for crossings left of 0.

#### Time complexity

**O(n log n).** A question is one search in the set. A new line makes a few searches, and each removal in the two loops deletes a line for good. Each line is removed at most once, so all removals together cost O(L log L). One single line can be expensive, but not many of them. This kind of average over the whole run is called *amortized*.

#### Space complexity

**O(L)** for the pieces.

## 5. Comparison table

L = number of lines, Q = number of questions, n = L + Q, P = 100,001 places. No approach depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Every line per question | O(L · Q) | O(L · Q) | O(L) |
| 2. Best height of every place | O(L · P + Q) | O(L · P + Q) | O(P) |
| 3. Li Chao tree | O(n log P), often less | O(n log P) | O(P) |
| Alternative: sorted set | O(n log n) | O(n log n) in total | O(L) |

The output is not counted.

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Every line per question | A few lines of code, no limit on x | Up to 10^10 steps | If there are few lines or few questions |
| 2. Best height of every place | A question is one look-up | Each line costs 100,001 steps | If there are at most a few hundred lines |
| 3. Li Chao tree | Short, no division, no special cases for parallel lines | The range of x must be known | The answer in an interview |
| Alternative: sorted set | No limit on x, memory only for useful lines | Neighbours, removals and rounding are easy to get wrong | If x has no useful limit, or if the envelope itself is needed |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. Mention the two slow programs in two sentences. Then draw two crossing lines and say what one comparison in the middle tells you. The tree follows from this picture.

**Is it optimal?** In the worst case a correct program must read essentially all queries, so O(n) is a lower bound. The tree adds a factor of at most 18. That is far below the limit, so I would not look for less.

**When another one is better in practice:** if all lines are known before the first question, sort them by slope and build the envelope once. That is shown in [[cses-line-segments-trace-i|Line Segments Trace I]]. If x can be any number, take the sorted set.

**Where to stop:** after Approach 3. The sorted set is worth one sentence.

## 7. Interview script: code it and test it

### What I say while coding

> "The tree has the root 1 and the children 2v and 2v + 1. It has 18 levels, so 2^18 places in the arrays are enough. Twice the number of places would be too small, because the tree isn't perfectly regular."

> "`add` needs only a loop. a and b always describe the line in my hand."

> "First the middle: the winner stays. After the swap, I hold the loser. Then I look at the ends."

> "I use `>` and not `>=`. On a tie the line in my hand has no advantage, so it may be thrown away. That also ends the case of equal lines."

> "a and b are `long`, so `a * mid` is computed as `long`. With `int` it would overflow."

> "The left child contains mid, the right child starts at mid + 1. `add` and `highest` must agree on that."

### Testing out loud

**A normal case, Example 1:** x + 2 goes into the empty root. The questions give 3 and 5. The line 4 meets it at 50,000: 4 against 50002. It loses, but at x = 0 it has 4 against 2. So it goes to node 2, which is empty. For x = 1 the path has 3 and 4, so 4. For x = 3 it has 5 and 4, so 5. Correct.

**One line, no question, `1 5 7`:** the line goes into the root. Nothing is printed. Correct.

**Only very negative heights, −10^9 · x − 10^9 at 0, 10 and 100,000:** `best` starts at `Long.MIN_VALUE`, so negative heights win against it. It prints `-1000000000`, `-11000000000` and `-100001000000000`. Correct.

**The greatest height, 10^9 · x + 10^9 at 100,000:** it prints `100001000000000`. Correct.

**Parallel and equal lines, 3x + 1, 3x + 5, 3x + 2, 3x + 5:** 3x + 5 takes the root by a swap. The loser 3x + 1 is lower at both ends, 1 against 5 and 300001 against 300005, and is thrown away. So is 3x + 2. The second 3x + 5 has a tie at the middle and at both ends. It isn't higher anywhere, so it is thrown away too. The answers at 0 and 2 are 5 and 11. Correct.

**Three lines in one point: 5, x, −x + 10, asked at 4, 5 and 6:** the root ends with x, node 2 with 5, and node 4 with −x + 10. The paths give 4, 5, 6 at x = 4, then 5, 5, 5, and then 6, 5, 4. It prints 6, 5, 6. Correct.

**The last place: x and the flat line 99,999, asked at 100,000, 99,999 and 99,998:** at 50,000 the flat line wins and takes the root. The loser x is higher only at hi, 100000 against 99999, and goes to node 3. It prints 100000, 99999, 99999. Correct.

**Official tests:** the site stores two small CSES tests for this problem, with 100 and 7 queries. All programs on this page pass both. As that is little, I also compared them with the direct definition on small random inputs and at every place of some inputs. Approach 3 and the alternative also ran with 200,000 queries, among them 63,245 lines that are all needed somewhere. In these large inputs about 400 answers per input were checked.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 4 min | Mixed order, no removal, range of x, size of the heights |
| Two slow ways | 5 min | Work per question, work per line, and the cost of each |
| Two lines | 6 min | Draw the crossing; one comparison settles one half |
| Tree | 8 min | Winner stays, loser goes down; what a question must visit |
| Code | 9 min | `add`, `highest`, reading |
| Test | 5 min | Example 1, equal lines, negative heights |
| Challenges and follow-ups | 6 min | Proof, ranges of x, minimum |
| Reserve | 2 min | |

**Where the time should go:** into the picture of two lines. If you can explain the three cases of the loser, the code is a direct translation.

**If you get stuck:**

1. Go back to Approach 2 and ask which entries of the table a new line really changes. You will see that comparing at every place is a waste for straight lines.
2. If you don't see the tree, compare only two lines on a small range by hand. Ask what is still unknown after one comparison.
3. If the tree doesn't work out, collect the lines in a list and sort them by slope. For a fixed set of lines the envelope is easy. Say honestly that new lines would then be expensive.

## 9. Interviewer challenges

### About the idea

#### Why does the loser never need both sides?

**What they are testing:** whether you can prove the central step.

**How to reason:** look at the difference of the two lines. It is a straight line too.

**What I say:** "Take the height of the loser minus the height of the winner. This is a straight line, and it is 0 or less in the middle. If it is positive at the left end, it falls. Then it stays at 0 or below to the right of the middle. So the loser can be ahead on the left or on the right, but not on both sides."

**Nuance:** I use only one property: two of these curves cross at most once. So the same tree works for other families of curves with this property.

#### A node stores only one line. How can the answer be right if better lines are elsewhere?

**What they are testing:** whether you know the meaning of a node.

**How to reason:** say which statement holds for a node, and which one holds for a path.

**What I say:** "A single node promises nothing about the best line in its range, except at its middle among the lines that came there. The promise is about the path: for each x, a best line lies in one of the nodes from the root to x. That's why `highest` takes the maximum of up to 18 heights."

**Nuance:** in Example 2 the answer for x = 7 comes from the second node, and the answer for x = 3 comes from the first one.

#### Why don't you keep the envelope in a sorted set?

**What they are testing:** whether you can compare two good solutions.

**How to reason:** compare limits, code and risk.

**What I say:** "Both are fast enough. For the set I need the crossing of two lines, rounded down correctly, and I must remove neighbours on both sides. The tree only compares heights. It needs to know the range of x, and here I know it. If x were unbounded, I'd take the set."

**Nuance:** the set keeps only useful lines, so it can use less memory if few lines matter. The tree always has 262,144 nodes here.

### About the details

#### How large must the arrays be?

**What they are testing:** whether you know the shape of your own tree.

**How to reason:** 100,001 places are halved with rounding. How deep is the deepest leaf?

**What I say:** "100,001 is between 2^16 and 2^17. So the deepest leaf is 17 steps below the root, on level 18. Node numbers on level 18 are below 2^18. The largest number that really occurs is 262,141, for the place 99,999. An array with 2 · 100,001 places is too small."

**Nuance:** I tried it. With 200,002 places the program works on the examples and then fails on a large test with an `ArrayIndexOutOfBoundsException`.

## 10. Follow-up questions the interviewer might ask

**"What if each line is only valid for a range of x?"**
Split the range into at most about 2 log P tree nodes, and add the line in each of them. O(log² P) per line, O(log P) per question, O(P) space. This is [[cses-lines-and-queries-ii|Lines and Queries II]].

**"What if I want the minimum instead of the maximum?"**
Add −a and −b and negate the answer, or turn all comparisons around. Same time and space.

**"x can be up to 10^9."**
Create nodes only when a line is put into them. Each line fills at most one new node, so O(L) space and about 30 steps per query. The sorted set works too.

**"All lines are known before the first question."**
Sort them by slope, build the envelope once and answer each question by binary search. O(L log L + Q log L) time, O(L) space. See [[cses-line-segments-trace-i|Line Segments Trace I]].

**"Lines can also be removed."**
The tree forgets losers, so it can't bring them back. If all queries may be read first, each line is active in an interval of time. Hang these intervals into a segment tree over time, walk through it, and undo the changes of the Li Chao tree when you leave a node. O(n log n log P) time, O(n log n + P) space. The undo idea is explained in [[cses-dynamic-connectivity|Dynamic Connectivity]].

**"Where does this appear outside of geometry?"**
In dynamic programming with costs of the form "slope of an earlier step times a value of this step, plus a constant". Each earlier step is a line, and each new step is a question. See [[cses-monster-game-ii|Monster Game II]].

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Thinking that the root holds the best line for all places.** It holds the winner of one meeting at one place.
- **Reading only the last line on the path.** If `highest` returns the height of the deepest line instead of the maximum, Example 2 gives `4 4 6 4 3 1 -1` instead of `4 9 6 4 5 7 11` (verified).
- **Letting the old line always stay.** Without the swap, a new line that wins in the middle goes to only one side and is lost on the other one. Example 2 then gives `4 4 6 4 4 4 4` (verified). Example 1 is still right by luck.
- **Hoping that few lines are on the envelope.** With 63,245 suitable lines, each one is the highest somewhere within the limits of this problem.

### Implementation mistakes

> [!MISTAKE] Heights in `int`
> With `int` for a and b, the line 10^9 · x + 10^9 gives `1276447232` at x = 100,000 instead of 100001000000000 (verified). Both examples are still right.

- **Starting the maximum with 0.** For the flat line −5, the program prints `0` instead of `-5` (verified).
- **Arrays that are too small.** With 200,002 nodes, my large test with many useful lines stops with an `ArrayIndexOutOfBoundsException` (verified).
- **Different halves in `add` and `highest`.** If one puts mid into the left child and the other into the right one, questions at the middle places look at the wrong nodes.
- **In the sorted set: `/` instead of `Math.floorDiv`.** For the lines −5x − 4 and 3x + 2, the question x = 0 gives `-4` instead of `2` (verified). The crossing lies at −0.75, and `/` rounds it to 0.

## 12. Pattern recognition

**The pattern:** the maximum of many straight lines at one place, with new lines in between. Compare in the middle, keep the winner, send the loser to the side where it can still win.

**Signals in the problem statement:**

- Lines, or costs of the form a · x + b.
- "Maximum" or "minimum" over all of them at a given x.
- New lines and questions are mixed, and the slopes come in no special order.
- The values of x come from a known range.

**Related problems in this list:**

- [[cses-lines-and-queries-ii|Lines and Queries II]]: each line is active only in a range.
- [[cses-line-segments-trace-i|Line Segments Trace I]]: all lines are known first, so sorting is enough.
- [[cses-line-segments-trace-ii|Line Segments Trace II]]: segments with different left and right ends.
- [[cses-monster-game-i|Monster Game I]] and [[cses-monster-game-ii|Monster Game II]]: dynamic programming in which each step adds a line and asks for the best one.
- [[cses-dynamic-range-minimum-queries|Dynamic Range Minimum Queries]]: the same tree of ranges with plain values.

**Takeaway:** two straight lines cross at most once. So one comparison in the middle settles half of the places for ever.

## 13. 60-second revision card

**Key insight:** the line that loses in the middle of a range can still win on one side only.

**Invariant:** for each x, the maximum of all lines on the path from the root to x is the maximum of all lines added so far.

**Complexity:** O(log P) per query with P = 100,001 places, O(P) space.

**Code skeleton:**

```java title="Lines and Queries I with a Li Chao tree"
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
            if (read(in) == 1) add(1, 0, LAST, read(in), read(in));
            else out.append(highest(read(in))).append('\n');
        }
        System.out.print(out);
    }

    static void add(int v, int lo, int hi, long a, long b) {
        if (!used[v]) {
            used[v] = true;
            slope[v] = a;
            start[v] = b;
            return;
        }
        int mid = (lo + hi) / 2;
        long c = slope[v], d = start[v];
        if (a * mid + b > c * mid + d) {                    // the winner in the middle stays
            slope[v] = a;
            start[v] = b;
            add(v, lo, hi, c, d);                           // the loser tries again
        } else if (a * lo + b > c * lo + d) {
            add(2 * v, lo, mid, a, b);
        } else if (a * hi + b > c * hi + d) {
            add(2 * v + 1, mid + 1, hi, a, b);
        }
    }

    static long highest(int x) {
        long best = Long.MIN_VALUE;
        for (int v = 1, lo = 0, hi = LAST; used[v]; ) {
            best = Math.max(best, slope[v] * x + start[v]);
            if (lo == hi) break;
            int mid = (lo + hi) / 2;
            v = x <= mid ? 2 * v : 2 * v + 1;
            if (x <= mid) hi = mid;
            else lo = mid + 1;
        }
        return best;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

**Main traps:**

- Heights reach 10^14: use `long`, also in the products.
- Start the maximum with `Long.MIN_VALUE`, not with 0.
- Swap first, then look at the ends.
- 2^18 nodes, not 2 · 100,001.
- Take the maximum of the whole path.

**What to say in one breath:** "Each node of a binary tree over the places keeps the line that wins at its middle. A new line meets it there. The winner stays, and the loser goes to the one side where it is still higher at the end, or it is dropped. For a question I walk down to x and take the maximum. Both take at most 18 steps."
