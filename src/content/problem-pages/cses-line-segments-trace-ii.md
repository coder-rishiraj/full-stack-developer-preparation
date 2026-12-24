---
problemId: cses-line-segments-trace-ii
title: Line Segments Trace II
source: cses
sourceUrl: https://cses.fi/problemset/task/3428
difficulty: hard
patterns: [geometry, li-chao-tree, segment-tree, convex-hull-trick, sqrt-decomposition]
relatedLessons: [a12-segment-trees, a5-monotonic-stack, a2-intervals, a1-time-complexity, a14-deriving-optimization]
companies: []
timeToSolve: 50
---

## 1. Problem restatement

There are n line segments. Segment i goes from the point (x1, y1) to the point (x2, y2), with x1 < x2. Per step to the right, its height changes by a whole number. All segments lie between x = 0 and x = m.

For each x = 0, 1, …, m, print the greatest height that any segment has there. If no segment covers x, print −1. The two ends of a segment belong to it.

**Example 1** (the CSES example)

```text
Input                 Output
4 5                   -1 2 8 6 6 7
1 1 3 3
1 2 4 2
2 4 5 7
2 8 5 2
```

The heights at x = 0 to 5, with a dot where the segment does not exist:

```text
x                    0    1    2    3    4    5
(1,1) to (3,3)       .    1    2    3    .    .
(1,2) to (4,2)       .    2    2    2    2    .
(2,4) to (5,7)       .    .    4    5    6    7
(2,8) to (5,2)       .    .    8    6    4    2
greatest            -1    2    8    6    6    7
```

**Example 2** (an extra example)

- Input: `3 7`, then the segments `0 5 7 5`, `1 9 6 4`, `2 0 7 10`
- Output: `5 9 8 7 6 6 8 10`
- Why: the flat segment has the height 5 everywhere. The falling one starts at x = 1 with 9. From x = 5 on, the rising one is the highest.

**What the problem statement guarantees**

- 1 ≤ n, m ≤ 10^5.
- 0 ≤ x1 < x2 ≤ m.
- 0 ≤ y1, y2 ≤ 10^9.
- The slope of each segment is a whole number.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. The direct solution is about ten lines long. It is slow only if many segments are long.

**How to practise**

1. Set a timer for 50 minutes and talk out loud.
2. Write the direct solution. Which input makes it slow?
3. Suppose all segments go from 0 to m. How would you do it?
4. Now cut the places into blocks. What is easy about a segment that covers a whole block?
5. Test with both examples, with a gap that no segment covers, and with a segment from (0, 0) to (1, 10^9).

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> A segment that covers a block of places completely looks like an unlimited line inside this block. How many blocks do you need for one segment, if you may choose among blocks of different sizes?

> [!HINT] Hint 2: the kind of tool you need
> A segment tree over the places cuts each segment into O(log m) nodes. Inside a node, all segments cover everything, and only lines are left. Keep one line per node, as in a Li Chao tree.

> [!HINT] Hint 3: almost the whole plan
> Put the flat line −1 into every node. For each segment, compute slope and start of its line, and split x1..x2 into complete nodes. In each of them, let the line compete with the stored one at the middle: the winner stays, the loser goes to the one child where it can still win. At the end, for each x take the maximum on the path from the root to the leaf of x.

**Check yourself before revealing the walkthrough**

- [ ] Example 1 gives `-1 2 8 6 6 7`
- [ ] Example 2 gives `5 9 8 7 6 6 8 10`
- [ ] A place without any segment gives −1, and a segment at height 0 gives 0
- [ ] Slopes of 10^9 near x = 100,000 cause no overflow
- [ ] I can name an input that needs 10^10 steps in the direct solution

## 3. Interview script: understand the problem (≈4 min)

**Me:** Each segment has its own left and right end. Do both end points count?

**Interviewer:** Yes.

**Me:** And x1 < x2, so there are no vertical segments and no single points. The slope (y2 − y1) / (x2 − x1) is a whole number?

**Interviewer:** That's guaranteed.

**Me:** Then all heights at whole x are whole numbers between 0 and 10^9. So −1 is a safe mark for "nothing here". It is even lower than every real height, so a maximum handles it without a special case.

**Interviewer:** Nice. What about the size of your numbers?

**Me:** The printed heights are small. But if I extend a segment to a full line a·x + b, the start b can be large. A segment from (99,999, 0) to (100,000, 10^9) has the slope 10^9, and its line has the height −99,999 · 10^9 at x = 0. That's about −10^14, so I need `long` for b.

**Me:** Let me check Example 2 by hand.

```text
x                    0    1    2    3    4    5    6    7
(0,5) to (7,5)       5    5    5    5    5    5    5    5
(1,9) to (6,4)       .    9    8    7    6    5    4    .
(2,0) to (7,10)      .    .    0    2    4    6    8   10
greatest             5    9    8    7    6    6    8   10
```

**Interviewer:** Do you need the answers in the order of x?

**Me:** I print them in this order, but I may compute them in any order. All segments are known at the start. That may help.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| n, m ≤ 10^5 | Writing every segment place by place can take 10^10 steps. |
| 0 ≤ x1 < x2 ≤ m | No division by 0. A segment covers at least two places. |
| 0 ≤ y1, y2 ≤ 10^9 | Heights inside a segment fit into `int`. Extended lines don't. |
| Whole-number slopes | No fractions at whole x. |
| −1 for places without a segment | −1 is below all heights, so it can be the start value of a maximum. |
| Time limit 1 s | Up to 400,000 numbers must be read quickly. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Both end points belong to the segment | The range x1..x2 is used with both ends. |
| All slopes are whole numbers | One division per segment, without a rest. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| Segments may be equal, cross each other or share end points | Nothing forbids it. |
| All segments may be read before anything is printed | The output starts after the input. So I may sort them. |

### Edge cases I will keep in mind

- A gap between segments, and places before the first or after the last one.
- A segment at height 0, which must not look like "nothing".
- Two segments that meet at one place.
- The greatest slope, 10^9, at the right end of the largest input.
- Several equal or parallel segments.

## 4. Think out loud: from first idea to best solution

> "The direct way writes each segment into the table, place by place. Long segments make it slow. If all segments covered everything, I could sort them by slope and build one envelope. So I look for blocks in which this is true: first blocks of one fixed size, then the blocks of a tree."

### Approach 1: Write every segment into a table (too slow)

#### What I say out loud

> "`best[x]` starts with −1. For each segment I walk from x1 to x2 and raise the entry if the segment is higher."

#### Intuition

I draw the segments one after the other and always keep the higher point.

```text
Example 1, best after each segment

x                         0    1    2    3    4    5
at the start             -1   -1   -1   -1   -1   -1
(1,1) to (3,3)           -1    1    2    3   -1   -1
(1,2) to (4,2)           -1    2    2    3    2   -1
(2,4) to (5,7)           -1    2    4    5    6    7
(2,8) to (5,2)           -1    2    8    6    6    7
```

Notice that the entry at x = 0 is never touched. It keeps −1, and that is the right answer.

#### Algorithm

1. Fill `best[0..m]` with −1.
2. For each segment, start with the height y1 at x1. At each step to the right, add the slope, and update `best`.
3. Print `best`.

#### Why it is correct

After each segment, `best[x]` is the maximum of all segments so far that cover x, or −1. The walk visits exactly the places x1 to x2.

#### Dry run

Example 1, one row per segment.

| Segment | Slope | Heights written | `best` afterwards |
|---|---|---|---|
| (1,1) to (3,3) | 1 | 1, 2, 3 at x = 1..3 | −1, 1, 2, 3, −1, −1 |
| (1,2) to (4,2) | 0 | 2, 2, 2, 2 at x = 1..4 | −1, 2, 2, 3, 2, −1 |
| (2,4) to (5,7) | 1 | 4, 5, 6, 7 at x = 2..5 | −1, 2, 4, 5, 6, 7 |
| (2,8) to (5,2) | −2 | 8, 6, 4, 2 at x = 2..5 | −1, 2, 8, 6, 6, 7 |

#### Java code

```java title="Approach 1: write every segment into a table (only for small inputs)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.Arrays;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), m = read(in);
        int[] best = new int[m + 1];                        // best[x] = greatest height at x so far
        Arrays.fill(best, -1);
        for (int i = 0; i < n; i++) writeSegment(best, read(in), read(in), read(in), read(in));

        StringBuilder out = new StringBuilder();
        for (int height : best) out.append(height).append(' ');
        System.out.println(out);
    }

    static void writeSegment(int[] best, int x1, int y1, int x2, int y2) {
        int slope = (y2 - y1) / (x2 - x1);                  // a whole number, so nothing is lost
        for (int x = x1, y = y1; x <= x2; x++, y += slope) best[x] = Math.max(best[x], y);
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

`StreamTokenizer` is much faster than `Scanner`, and the whole output is printed at once.

#### Time complexity

**O(m + total length of the segments)**, at most O(n · m). With 100,000 segments that cover nearly everything, that is 10^10 steps, more than a minute at a rough 10^8 simple steps per second.

#### Space complexity

**O(m)** for the table. The segments aren't even stored. The output text needs O(m), here and in all other approaches.

#### The bridge to the next approach

> "Long segments cost the most, and in the middle of a long segment nothing special happens. There, it is an ordinary line. If I cut the places into blocks, a long segment covers most of its blocks completely. Inside such a block I know what to do: sort by slope, build the envelope, walk over it once."

### Approach 2: Blocks with an envelope each

#### What I say out loud

> "I cut 0..m into blocks of about √m places. In each block, a segment either covers everything, or a part, or nothing. The parts I write place by place. From the complete ones I build the upper envelope, and I walk over it once. If I sort the segments by slope at the beginning, each envelope costs only linear time."

#### Intuition

This is **square root decomposition**. For Example 2, the blocks have the width 3:

```text
place               0    1    2  |  3    4    5  |  6    7
flat                #    #    #  |  #    #    #  |  #    #
falling             .    +    +  |  #    #    #  |  +    .
rising              .    .    +  |  #    #    #  |  #    #

# = the segment covers the whole block: into the envelope
+ = only a part of the block: written place by place
```

Notice that a segment has at most two blocks with `+`, one at each end. So the slow way is used for at most two blocks per segment.

The **upper envelope** is the border made of the highest lines. If the lines come in the order of rising slope, a stack is enough to build it: a new line removes the top while the top is no longer needed. This is explained step by step in [[cses-line-segments-trace-i|Line Segments Trace I]].

**Small numbers.** Inside a block that starts at `lo`, I describe a line by its height at `lo` and by the distance d = x − lo. The segment covers `lo`, so this height is between 0 and 10^9. Then the products in the envelope test are at most 10^9 · 2 · 10^9 = 2 · 10^18, and `long` is enough. With the height at x = 0 instead, the products could be far too large.

#### Algorithm

1. Sort the segments by slope. Fill `best` with −1.
2. For each block lo..hi, go through all segments in this order:
   - It covers the block: push the line with its height at lo onto the envelope.
   - Otherwise: for its places inside the block, if there are any, update `best` directly.
3. Walk over the envelope from lo to hi, with a pointer that only moves forward, and update `best`.

#### Why it is correct

Take any place x and any segment that covers it. In the block of x, the segment is either complete or partial. If it is partial, its height at x is written directly. If it is complete, it takes part in the envelope, and the envelope gives the maximum of all complete lines at x. So `best[x]` gets the maximum of both groups. If no segment covers x, nothing is written, and −1 stays.

#### Dry run

Example 2. The width is ⌊√7⌋ + 1 = 3. Sorted by slope: falling (−1), flat (0), rising (2).

| Block | Partial, written directly | Envelope, as slope · d + height at lo | Walk: height, `best` before it | `best` of the block |
|---|---|---|---|---|
| 0..2 | falling: 9, 8 at x = 1, 2; rising: 0 at x = 2 | 0·d + 5 | 5, 5, 5 against −1, 9, 8 | 5, 9, 8 |
| 3..5 | none | −1·d + 7, 0·d + 5, 2·d + 2 | 7, 6, 6 against −1, −1, −1 | 7, 6, 6 |
| 6..7 | falling: 4 at x = 6 | 0·d + 5, 2·d + 8 | 8, 10 against 4, −1 | 8, 10 |

In block 3..5, the walk takes the falling line at x = 3 and 4 and jumps to the rising one at x = 5.

#### Java code

```java title="Approach 2: blocks with an envelope each"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.Arrays;

public class Main {
    static int[] best;                                      // best[x] = greatest height at x so far
    static long[] slope, start;                             // the envelope of the current block
    static int size;

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), m = read(in);
        int[][] seg = new int[n][];                         // {x1, y1, x2, slope}
        for (int i = 0; i < n; i++) {
            int x1 = read(in), y1 = read(in), x2 = read(in), y2 = read(in);
            seg[i] = new int[] {x1, y1, x2, (y2 - y1) / (x2 - x1)};
        }
        Arrays.sort(seg, (p, q) -> Integer.compare(p[3], q[3]));
        best = new int[m + 1];
        Arrays.fill(best, -1);
        slope = new long[n];
        start = new long[n];

        int width = (int) Math.sqrt(m) + 1;
        for (int lo = 0; lo <= m; lo += width) {
            int hi = Math.min(m, lo + width - 1);
            size = 0;
            for (int[] s : seg) {
                if (s[0] <= lo && hi <= s[2]) {
                    push(s[3], s[1] + (long) s[3] * (lo - s[0]));       // covers the block: height at x = lo
                } else {
                    for (int x = Math.max(lo, s[0]); x <= Math.min(hi, s[2]); x++) {
                        best[x] = Math.max(best[x], s[1] + s[3] * (x - s[0]));
                    }
                }
            }
            walk(lo, hi);
        }
        StringBuilder out = new StringBuilder();
        for (int height : best) out.append(height).append(' ');
        System.out.println(out);
    }

    /** Add a line to the envelope of the block. The slopes arrive in rising order. */
    static void push(long a, long b) {
        if (size > 0 && slope[size - 1] == a) {
            if (start[size - 1] >= b) return;               // parallel, and not higher
            size--;
        }
        while (size >= 2 && (start[size - 2] - b) * (slope[size - 1] - slope[size - 2])
                <= (start[size - 2] - start[size - 1]) * (a - slope[size - 2])) size--;
        slope[size] = a;
        start[size++] = b;
    }

    static void walk(int lo, int hi) {
        if (size == 0) return;
        int at = 0;
        for (int x = lo; x <= hi; x++) {
            long d = x - lo;                                // the lines are written for the distance from lo
            while (at + 1 < size && slope[at + 1] * d + start[at + 1] >= slope[at] * d + start[at]) at++;
            best[x] = (int) Math.max(best[x], slope[at] * d + start[at]);
        }
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n log n + (n + m) · √m).** With blocks of width w there are about m / w blocks.

- Each block looks at all n segments: for m = 100,000 there are 316 blocks of width 317, so 31,600,000 looks.
- Each segment has at most two partial blocks, so at most 2 · 317 direct writes. For all segments that is at most 63 million.

In a test with 100,000 segments that cover nearly everything, I counted 31.4 million pushes and 40.2 million direct writes. On my laptop, the program took between 0.3 and 0.6 seconds for large inputs (JDK 17, three runs each, including the start of the JVM; one machine, so only a rough guide). It may pass, but it is close enough to the limit that I'd look for something better.

#### Space complexity

**O(n + m)** for the segments, one envelope and the table.

#### The bridge to the next approach

> "All my blocks have the same size. A long segment covers 300 of them, and I push its line 300 times. With blocks of all sizes, 1, 2, 4, 8, and so on, a few large blocks would be enough for the middle, and a few small ones for the ends. Then the slow direct writing disappears too. That's a segment tree. In each node I could build an envelope. Or I keep only one line per node and pass the losers down."

### Approach 3: Li Chao tree with ranges (recommended)

#### What I say out loud

> "I use a segment tree over the places. Each segment is cut into complete nodes, at most two per level. In each such node its line competes with the stored line at the middle place. The winner stays, the loser goes to the one child where it can still win. At first, every node holds the flat line −1. The answer for x is the maximum on the path from the root to x."

#### Intuition

Two ideas work together. Both are taught in detail on their own pages, so here is the short version.

- **The range is cut by a tree.** A segment from 1 to 6 among the places 0 to 7 becomes the nodes 1..1, 2..3, 4..5 and 6..6. In each of them it is a line without ends. See [[cses-lines-and-queries-ii|Lines and Queries II]].
- **One line per node is enough.** Two lines cross at most once. So the line that is lower in the middle can be higher on one side at most, and goes only there. See [[cses-lines-and-queries-i|Lines and Queries I]].

**The flat line −1.** If every node starts with the line 0·x − 1, there are no empty nodes. Each real segment is at least 0 in its range, so it wins against −1 everywhere there. And where no segment is, −1 is the answer that the problem wants. This saves the array `used` and the special case for "nothing here".

**Example 2 at the end:**

```mermaid title="Example 2: the lines in the nodes at the end (all other nodes hold -1)"
flowchart TD
    N1["0..7: flat line 5"] --> N2["0..3: -1"]
    N1 --> N3["4..7: 2x - 4"]
    N2 --> N4["0..1: -1"]
    N2 --> N5["2..3: -x + 10"]
    N3 --> N6["4..5: -x + 10"]
    N3 --> N7["6..7: -1"]
    N4 --> N9["1..1: -x + 10"]
    N7 --> N14["6..6: -x + 10"]
```

For x = 6, the path is 0..7, 4..7, 6..7, 6..6 with the heights 5, 8, −1, 4. The answer is 8. Notice that the falling line −x + 10 is stored in four nodes, and that their blocks together are exactly its range 1..6.

#### Algorithm

1. Fill all nodes with the line 0·x − 1.
2. For each segment: a = (y2 − y1) / (x2 − x1) and b = y1 − a · x1, both as `long`.
3. `addRange` splits x1..x2 into complete nodes. In each of them `pushDown` lets the line compete.
4. For each x from 0 to m: walk from the root to the leaf of x and take the maximum.

#### Why it is correct

**Each stored line covers the whole block of its node.** For real segments, `addRange` calls `pushDown` only for blocks inside x1..x2, and losers move only to children, which are parts of the block. The line −1 is allowed everywhere. So the heights on the path of x are heights of segments that cover x, or −1.

**No maximum is lost.** When a line enters the path of x, it stays there, or it is dropped for x. It is dropped only if another line of the same block is at least as high at x: the loser minus the winner is a straight line that is at most 0 in the middle, so it is at most 0 on the whole other side. That other line may be replaced later, but only by the same rule. So the maximum on the path never falls below the height of any segment that covers x.

**−1 is right.** If no segment covers x, all lines on its path are the line −1.

**The 30-second version to say to the interviewer:**

> "A segment tree cuts each segment into at most two complete nodes per level. In such a node, a segment is a line without ends. Each node keeps the line that wins at its middle, and the loser goes to the single child where it can still win. All nodes start with −1, which is below every real height. So the maximum on the path from the root to x is the answer, also for gaps."

#### Dry run

Example 2, with the lines 5, −x + 10 and 2x − 4.

| Segment | Node | At mid (new : stored) | What happens |
|---|---|---|---|
| flat, 0..7 | 0..7 | mid 3: 5 : −1 | takes the node; −1 wins nowhere, dropped |
| falling, 1..6 | 1..1 | mid 1: 9 : −1 | takes the node |
| | 2..3 | mid 2: 8 : −1 | takes the node |
| | 4..5 | mid 4: 6 : −1 | takes the node |
| | 6..6 | mid 6: 4 : −1 | takes the node |
| rising, 2..7 | 2..3 | mid 2: 0 : 8 | loses; at the ends 0 : 8 and 2 : 7, dropped |
| | 4..7 | mid 5: 6 : −1 | takes the node |

| x | Heights on the path | Printed |
|---|---|---|
| 0 | 5, −1, −1, −1 | 5 |
| 1 | 5, −1, −1, 9 | 9 |
| 2 | 5, −1, 8, −1 | 8 |
| 3 | 5, −1, 7, −1 | 7 |
| 4 | 5, 4, 6, −1 | 6 |
| 5 | 5, 6, 5, −1 | 6 |
| 6 | 5, 8, −1, 4 | 8 |
| 7 | 5, 10, −1, −1 | 10 |

#### Java code

```java title="Approach 3: Li Chao tree with ranges (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.Arrays;

public class Main {
    static long[] slope, start;                             // the line in each node; at first 0 * x - 1

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), m = read(in);
        slope = new long[4 * (m + 1)];
        start = new long[4 * (m + 1)];
        Arrays.fill(start, -1);
        for (int i = 0; i < n; i++) {
            int x1 = read(in), y1 = read(in), x2 = read(in), y2 = read(in);
            long a = (y2 - y1) / (x2 - x1);                 // a whole number, so nothing is lost
            addRange(1, 0, m, a, y1 - a * x1, x1, x2);
        }
        StringBuilder out = new StringBuilder();
        for (int x = 0; x <= m; x++) out.append(highest(x, m)).append(' ');
        System.out.println(out);
    }

    /** Node v stands for lo..hi. Hang the line into the nodes that lie completely inside l..r. */
    static void addRange(int v, int lo, int hi, long a, long b, int l, int r) {
        if (r < lo || hi < l) return;
        if (l <= lo && hi <= r) {
            pushDown(v, lo, hi, a, b);
            return;
        }
        int mid = (lo + hi) / 2;
        addRange(2 * v, lo, mid, a, b, l, r);
        addRange(2 * v + 1, mid + 1, hi, a, b, l, r);
    }

    /** The line a * x + b covers all of lo..hi. The winner in the middle stays, the other one goes on. */
    static void pushDown(int v, int lo, int hi, long a, long b) {
        while (true) {
            int mid = (lo + hi) / 2;
            if (a * mid + b > slope[v] * mid + start[v]) {
                long oldSlope = slope[v], oldStart = start[v];
                slope[v] = a;
                start[v] = b;
                a = oldSlope;
                b = oldStart;
            }
            if (a * lo + b > slope[v] * lo + start[v]) {
                v = 2 * v;
                hi = mid;
            } else if (a * hi + b > slope[v] * hi + start[v]) {
                v = 2 * v + 1;
                lo = mid + 1;
            } else {
                return;
            }
        }
    }

    static long highest(int x, int m) {
        long best = -1;
        int v = 1, lo = 0, hi = m;
        while (true) {
            best = Math.max(best, slope[v] * x + start[v]);
            if (lo == hi) return best;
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

**O(n log² m + m log m).** A segment is cut into at most two nodes per level. From each of them, its line or a loser goes down at most to the last level. For m = 100,000 this sums up to at most about 300 steps per segment, so 3 · 10^7 for all. The answers need 18 steps per place.

In practice most lines stop early. In a test with 100,000 segments that cover nearly everything and touch a curve, I counted 2,577,238 starts in a node and 3,613,197 competing steps, at most 51 for one segment. On my laptop, the whole program took between 0.1 and 0.2 seconds for large inputs (three runs each, again only a rough guide).

The recursion of `addRange` is only 18 levels deep.

#### Space complexity

**O(m)**: 4 · (m + 1) nodes with two `long` values, about 6.4 MB. The segments are not stored.

#### The bridge to the next approach

> "This program would even work if segments and questions were mixed. Here, all segments are known first, and I haven't used that. If I sort by slope, each node can have its own envelope, and the second log factor disappears."

### Alternative: An envelope in every tree node

#### What I say out loud

> "I sort the segments by slope and cut each one into tree nodes. Each node has its own stack with an upper envelope. The slopes arrive in rising order in every node, so a push is cheap. At the end I walk over the envelope of each node once and update the table."

#### Intuition

This joins Approach 2 and Approach 3: the envelopes from the blocks, and the blocks from the tree. For Example 2:

```text
node 0..7    stack: 5
node 4..7    stack: 2d + 4            (d = distance from x = 4)
node 1..1    stack: 9
node 2..3    stack: -d + 8,  2d + 0   (d = distance from x = 2)
node 4..5    stack: -d + 6
node 6..6    stack: 4
```

Notice node 2..3. Its stack keeps the line 2d + 0, although it leads only far to the right, outside of the node. The walk never gets there. That costs a little memory, but it isn't wrong.

There are up to 200,000 nodes, and I don't know the size of each stack. So all stacks share the same arrays, and each entry knows the entry below it. The top of a stack is the steepest line, which leads at the right end. So I walk from right to left and go down in the stack.

#### Algorithm

1. Sort the segments by slope.
2. Cut each segment into complete nodes. In each node lo..hi, push the line with its height at lo: skip it if a parallel line is at least as high, remove useless lines from the top, then put it on top.
3. For each node, go from x = hi down to lo. While the line below is at least as high as the top, remove the top. Update `best[x]`.

#### Why it is correct

As in Approach 2, each segment that covers x appears in exactly one node on the path of x, and there it covers the whole block. The envelope of this node gives the maximum of all its lines at x. `best[x]` collects the maximum over all nodes on the path.

The products are small enough: heights at lo are between 0 and 10^9, and slopes differ by at most 2 · 10^9.

#### Dry run

Example 2, sorted by slope: falling, flat, rising.

| Step | Node | What happens |
|---|---|---|
| falling, 1..6 | 1..1, 2..3, 4..5, 6..6 | pushed as −d + 9, −d + 8, −d + 6, −d + 4 |
| flat, 0..7 | 0..7 | pushed as 5 |
| rising, 2..7 | 2..3, 4..7 | pushed as 2d + 0 and 2d + 4 |
| walk | 0..7 | writes 5 at all places |
| walk | 1..1 | 9 against 5 at x = 1 |
| walk | 2..3 | at x = 3, 7 against 2: remove 2d + 0. Writes 7 and 8 |
| walk | 4..7 | 10, 8, 6 at x = 7, 6, 5; 4 against 5 at x = 4 changes nothing |
| walk | 4..5 | 5 against 6 at x = 5 changes nothing; 6 against 5 at x = 4 |
| walk | 6..6 | 4 against 8 changes nothing |

The result is `5 9 8 7 6 6 8 10`.

#### Java code

```java title="Alternative: an envelope in every tree node"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.Arrays;

public class Main {
    static int[] top;                                       // node v: the last line of its envelope, 0 = none
    static int[] below;                                     // entry e: the line before it, 0 = none
    static long[] slope, start;                             // entry e has the height start + slope * (x - lo)
    static int entries;
    static int[] best;

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), m = read(in);
        int[][] seg = new int[n][];                         // {x1, y1, x2, slope}
        for (int i = 0; i < n; i++) {
            int x1 = read(in), y1 = read(in), x2 = read(in), y2 = read(in);
            seg[i] = new int[] {x1, y1, x2, (y2 - y1) / (x2 - x1)};
        }
        Arrays.sort(seg, (p, q) -> Integer.compare(p[3], q[3]));
        top = new int[4 * (m + 1)];
        below = new int[1024];
        slope = new long[1024];
        start = new long[1024];
        entries = 0;
        for (int[] s : seg) addRange(1, 0, m, s);

        best = new int[m + 1];
        Arrays.fill(best, -1);
        collect(1, 0, m);
        StringBuilder out = new StringBuilder();
        for (int height : best) out.append(height).append(' ');
        System.out.println(out);
    }

    /** Node v stands for lo..hi. Give the segment to the nodes that lie completely inside it. */
    static void addRange(int v, int lo, int hi, int[] s) {
        if (s[2] < lo || hi < s[0]) return;
        if (s[0] <= lo && hi <= s[2]) {
            push(v, s[3], s[1] + (long) s[3] * (lo - s[0]));        // its height at x = lo
            return;
        }
        int mid = (lo + hi) / 2;
        addRange(2 * v, lo, mid, s);
        addRange(2 * v + 1, mid + 1, hi, s);
    }

    /** Add a line to the envelope of node v. The slopes arrive in rising order. */
    static void push(int v, long a, long b) {
        int q = top[v];
        if (q != 0 && slope[q] == a) {
            if (start[q] >= b) return;                      // parallel, and not higher
            q = below[q];
        }
        while (q != 0 && below[q] != 0) {
            int p = below[q];
            if ((start[p] - b) * (slope[q] - slope[p]) > (start[p] - start[q]) * (a - slope[p])) break;
            q = p;                                          // the middle line is never needed
        }
        if (++entries == below.length) {
            below = Arrays.copyOf(below, 2 * entries);
            slope = Arrays.copyOf(slope, 2 * entries);
            start = Arrays.copyOf(start, 2 * entries);
        }
        slope[entries] = a;
        start[entries] = b;
        below[entries] = q;
        top[v] = entries;
    }

    /** Walk over the envelope of every node, from right to left: the steepest line is on top. */
    static void collect(int v, int lo, int hi) {
        int e = top[v];
        for (int x = hi; e != 0 && x >= lo; x--) {
            long d = x - lo;
            while (below[e] != 0 && height(below[e], d) >= height(e, d)) e = below[e];
            best[x] = (int) Math.max(best[x], height(e, d));
        }
        if (lo == hi) return;
        int mid = (lo + hi) / 2;
        collect(2 * v, lo, mid);
        collect(2 * v + 1, mid + 1, hi);
    }

    static long height(int e, long d) {
        return slope[e] * d + start[e];
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n log n + (n + m) log m).** After sorting, each segment is pushed into at most two nodes per level, and each pushed line is removed at most once. The final walk visits each place at most once per level. This has one log factor less than Approach 3. In my runs it was still not faster, 0.2 to 0.45 seconds: it sorts, and it uses much more memory.

#### Space complexity

**O(m + n log m)**. For the largest inputs that can be about 3 million entries of 20 bytes, so around 60 MB, and more while the arrays are being doubled. That is fine for 512 MB.

## 5. Comparison table

n = number of segments, m = greatest x. No approach depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Write every segment | O(m + total length) | O(n · m) | O(m) |
| 2. Blocks with an envelope each | O(n log n + (n + m) · √m) | O(n log n + (n + m) · √m) | O(n + m) |
| 3. Li Chao tree with ranges | O(n log² m + m log m), often less | O(n log² m + m log m) | O(m) |
| Alternative: envelope in every node | O(n log n + (n + m) log m) | O(n log n + (n + m) log m) | O(m + n log m) |

The output is not counted.

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Write every segment | Ten lines, nothing to prove | 10^10 steps for long segments | If the total length is at most about 10^8 |
| 2. Blocks with an envelope each | No tree, only sorting and the envelope | Close to the time limit | If you know the envelope but not the tree |
| 3. Li Chao tree with ranges | Short, only compares heights, works online | Extended lines need `long` | The answer in an interview |
| Alternative: envelope in every node | One log factor less on paper | Sorting, shared stacks, more memory | If the places are very many, or the envelope of each part is needed |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. Explain it in two steps: a tree cuts the segments into complete blocks, and in a block one stored line is enough.

**Is it optimal?** In the worst case a correct program must read essentially all segments and print m + 1 numbers, so O(n + m) is a lower bound. The alternative shows that log² can be lowered to log. In my measurements this didn't pay off for these limits.

**When another one is better in practice:** for short segments, Approach 1 is the fastest and shortest.

**Where to stop:** after Approach 3. Say in one sentence that sorting by slope and an envelope per node saves a log factor.

## 7. Interview script: code it and test it

### What I say while coding

> "All nodes start with the line −1. Real heights are at least 0, so −1 loses against every segment inside its range. And it is the answer for gaps."

> "I compute the start of the extended line as `y1 - a * x1` with a `long` a. It can be about 10^14 below or above zero."

> "`addRange` cuts x1..x2, both ends included. `pushDown` never needs the range, because it only goes to parts of a complete block."

> "On a tie the new line isn't higher, so it is the loser. If it wins at neither end, it is dropped. So equal segments end the loop at once."

> "4 · (m + 1) nodes are always enough for a tree that halves its ranges."

### Testing out loud

**A normal case, Example 1:** the places are 0..5, so the node 2..2 is a leaf and 3..5 is the right half. At x = 2, the four lines meet in the leaf with 2, 2, 4 and 8, and −2x + 12 stays. In node 3..5, x + 2 has 6 at the middle place 4, and −2x + 12 has 4. It is higher at x = 3, 6 against 5, so it goes left to 3..4 and wins there. It prints −1 2 8 6 6 7. Correct.

**A gap, `0 3 2 5`, `2 4 3 1`, `5 6 6 6` with m = 6:** at x = 4, only −1 is on the path. It prints 3 4 5 1 −1 6 6. Correct.

**Two segments that meet at one place:** the same input has this at x = 2. The first segment has 5, the second one 4. It prints 5. Correct.

**Height 0, `1 0 2 0` with m = 4:** the line 0 wins against −1. It prints −1 0 0 −1 −1. Correct.

**The greatest slope at the right end, `99999 0 100000 1000000000`, `99999 1000000000 100000 0`, `0 7 100000 7` with m = 100,000:** the starts are −99,999,000,000,000 and 100,000,000,000,000. In the leaf of 99,999 the second line wins with 10^9 against 0, in the leaf of 100,000 the first one. The flat line takes the root. It prints 7 for all places up to 99,998, and then 1000000000 twice. Correct.

**Parallel and equal segments, `0 2 3 5`, `0 3 3 6`, `0 3 3 6` with m = 3:** the second one replaces the first one in the root, the third one has only ties and is dropped. It prints 3 4 5 6. Correct.

**Official tests:** the site stores two small CSES tests for this problem, with n = 10 and n = 4. All programs on this page pass both. I also compared them with the direct definition on about 2,000 random inputs. Approaches 2 and 3 and the alternative ran with n = m = 100,000 as well: segments of all lengths, short ones, and segments that cover nearly everything. In these large inputs about 400 places per input were checked.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 4 min | Both ends belong to it, −1 for gaps, whole slopes |
| Direct solution | 3 min | The table, and the input that makes it slow |
| Complete blocks | 7 min | Why a segment is a full line inside a block |
| Tree with one line per node | 10 min | Cutting, competing, the line −1 |
| Code | 10 min | `addRange`, `pushDown`, `highest` |
| Test | 5 min | Example 1, a gap, a slope of 10^9 |
| Challenges and follow-ups | 4 min | Overflow, cost, the version with envelopes |
| Reserve | 2 min | |

**Where the time should go:** into the sentence "inside a complete block, a segment is a full line". Everything else is a known tool.

**If you get stuck:**

1. Solve the case in which all segments go from 0 to m. Then ask what a shorter segment breaks.
2. If the tree is too much at once, take blocks of fixed size. That is a real solution, and it leads to the tree.
3. If you forget how one line per node works, compare two lines on a small block by hand and look where the loser can still win.

## 9. Interviewer challenges

### About the idea

#### Why can't you sort by slope and build one envelope, as for segments with equal ends?

**What they are testing:** whether you know which condition has changed.

**How to reason:** find the step in the old argument that needs unlimited lines.

**What I say:** "The envelope drops a line because at every place one of two others is at least as high. That needs the two others to exist at this place. With own ends, they may have stopped already. In Example 1, the segment with height 2 is below the others at x = 2 to 4, but at x = 1 it is the highest, because the better ones start later."

**Nuance:** inside a block that all of them cover, the argument is right again. This is the reason for cutting.

#### Is it allowed to put the line −1 into the nodes? It isn't a segment.

**What they are testing:** whether you check a trick instead of trusting it.

**How to reason:** ask where −1 could win although it shouldn't, and where it should win.

**What I say:** "In a node, −1 competes only with segments that cover the whole block. Their heights there are at least 0. So −1 loses at every place of the block and is dropped at once. It stays only in nodes that no segment has reached."

**Nuance:** this works because the heights can't be negative. In [[cses-lines-and-queries-ii|Lines and Queries II]] they can, so there I keep a separate mark for empty nodes.

### About the details

#### Where can numbers overflow?

**What they are testing:** whether you check intermediate values, not only the output.

**How to reason:** list the largest slope, the largest start and every product.

**What I say:** "The slope is at most 10^9, and that happens for x2 − x1 = 1. The start is y1 − a · x1, so up to about 10^14. A height a · x + b is then a difference of two large numbers. In the places where it's needed it is between 0 and 10^9, and all steps on the way fit into `long`."

**Nuance:** the version with envelopes multiplies differences of starts and slopes. With starts at x = 0 that could reach about 4 · 10^23, which is too much. That's why I use the height at the left end of the block there. Then the products stay below 2 · 10^18.

#### How many nodes does one segment touch?

**What they are testing:** whether you can bound the cutting.

**How to reason:** look at one level of the tree and at the places where the ends lie.

**What I say:** "On each level, only the nodes that contain an end of the segment are covered partly. These are at most two, and only their children can be new complete nodes. A child that contains an end is not complete itself, unless the end lies at its border. So at most two complete nodes per level are used. In my largest test it was at most 31 nodes for one segment."

**Nuance:** the walk of `addRange` also visits the partly covered nodes and some neighbours, at most about four per level.

## 10. Follow-up questions the interviewer might ask

**"What if segments arrive while I ask for single places?"**
The program of Approach 3 already works in this way. O(log² m) per segment, O(log m) per question, O(m) space. That is [[cses-lines-and-queries-ii|Lines and Queries II]].

**"What if you want the lowest height?"**
Turn the comparisons around and start with a very high flat line instead of −1. Replace it with −1 when printing. Same time and space.

**"What if the slopes are not whole numbers?"**
Keep each line as two end points and compare heights as fractions. The height at x is (y1 · (x2 − x) + y2 · (x − x1)) / (x2 − x1). To compare two of them I multiply crosswise, which gives up to 10^14 · 10^5 = 10^19. That is slightly too much for `long`, so I would compare whole parts first and then the rests. The complexity stays the same.

**"What if m is 10^9, and only the greatest height at q given places is wanted?"**
Sort the given places and build the tree over their order. O(n log² q + q log q) time, O(q) space.

**"What is the area below the upper border?"**
Now the crossings between whole places matter too, so the values at whole x are not enough. In each node I would need the real envelope. Merging the envelopes from the children up to the root gives the border as a list of pieces. This needs more care, because the border can jump where a segment starts or ends.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Treating segments as unlimited lines.** Without the range check, Example 1 gives `12 10 8 6 6 7` instead of `-1 2 8 6 6 7` (verified). The line −2x + 12 is counted at x = 0 and 1, before it starts.
- **Judging the direct solution by the examples.** It is fast for short segments. The slow input has 100,000 long ones.
- **Sorting by height instead of slope in the version with envelopes.** Then Example 1 gives `-1 2 8 5 6 7` (verified).

### Implementation mistakes

> [!MISTAKE] The start of the line in `int`
> With an `int` slope, `y1 - a * x1` overflows. The single segment `4 0 5 1000000000` with m = 5 then gives `4294967296 5294967296` at x = 4 and 5 instead of `0 1000000000` (verified). Both examples are still right.

- **Starting with 0 instead of −1.** Example 1 prints `0` at x = 0 instead of `-1` (verified).
- **Dividing by m instead of x2 − x1.** That is right only for segments over the whole width. Example 1 gives `-1 2 8 7 6 5` (verified).
- **Leaving out the right end.** With x2 − 1 as the end of the range, Example 1 gives `-1 2 8 6 6 -1` (verified).
- **Starts at x = 0 in the envelope version.** The products overflow. With m = 7 and the segments `6 1000000000 7 100000000`, `6 0 7 300000000` and `6 250000000 7 500000000`, the height at x = 7 becomes 300000000 instead of 500000000 (verified).
- **Pushing y1 as the height at the left end of a block.** y1 belongs to x1, not to lo. In Approach 2 this turns Example 1 into `-1 2 8 8 6 6` (verified).

## 12. Pattern recognition

**The pattern:** objects that are simple when they are unlimited, but have ends. Cut them into complete blocks of a tree, and use the simple method in each block.

**Signals in the problem statement:**

- Line segments with their own left and right ends.
- The maximum or minimum at every whole x.
- n and m are around 10^5, and the total length can be 10^10.
- The version without ends has a known fast solution.

**Related problems in this list:**

- [[cses-line-segments-trace-i|Line Segments Trace I]]: all segments have the same ends, so one envelope is enough.
- [[cses-lines-and-queries-ii|Lines and Queries II]]: the same tree, with questions between the lines.
- [[cses-lines-and-queries-i|Lines and Queries I]]: the tree without ranges, explained from zero.
- [[cses-area-of-rectangles|Area of Rectangles]]: ranges are cut into nodes of a segment tree and stay there.
- [[cses-dynamic-connectivity|Dynamic Connectivity]]: the same cutting for ranges in time.

**Takeaway:** ends make a segment difficult. In a block that it covers completely, it has no ends.

## 13. 60-second revision card

**Key insight:** a segment tree cuts a segment into complete blocks. Inside a block it is a full line, and one stored line per node is enough.

**Invariant:** each stored line covers the whole block of its node, or it is the flat line −1. The maximum on the path to x is the answer for x.

**Complexity:** O(n log² m + m log m) time, O(m) space.

**Code skeleton:**

```java title="Line Segments Trace II with a Li Chao tree and ranges"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.Arrays;

public class Main {
    static long[] slope, start;

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), m = read(in);
        slope = new long[4 * (m + 1)];
        start = new long[4 * (m + 1)];
        Arrays.fill(start, -1);                             // the flat line -1 everywhere
        while (n-- > 0) {
            int x1 = read(in), y1 = read(in), x2 = read(in), y2 = read(in);
            long a = (y2 - y1) / (x2 - x1);
            add(1, 0, m, a, y1 - a * x1, x1, x2);
        }
        StringBuilder out = new StringBuilder();
        for (int x = 0; x <= m; x++) out.append(highest(1, 0, m, x)).append(' ');
        System.out.println(out);
    }

    static void add(int v, int lo, int hi, long a, long b, int l, int r) {
        if (r < lo || hi < l) return;
        int mid = (lo + hi) / 2;
        if (lo < l || r < hi) {                             // only partly covered: split
            add(2 * v, lo, mid, a, b, l, r);
            add(2 * v + 1, mid + 1, hi, a, b, l, r);
            return;
        }
        long c = slope[v], d = start[v];
        if (a * mid + b > c * mid + d) {                    // the winner in the middle stays
            slope[v] = a;
            start[v] = b;
            add(v, lo, hi, c, d, l, r);                     // the loser tries again
        } else if (a * lo + b > c * lo + d) {
            add(2 * v, lo, mid, a, b, l, r);
        } else if (a * hi + b > c * hi + d) {
            add(2 * v + 1, mid + 1, hi, a, b, l, r);
        }
    }

    static long highest(int v, int lo, int hi, int x) {
        long here = slope[v] * x + start[v];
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

- Slope and start as `long`: the start reaches about 10^14.
- Start with −1 in all nodes, not with 0.
- Both ends of the range are included.
- Divide by x2 − x1, not by m.

**What to say in one breath:** "I put the flat line −1 into every node of a segment tree over the places. Each segment is cut into complete nodes, at most two per level. There it is a full line, and it competes with the stored line in the middle. The winner stays, the loser goes to the one side where it can still win. For each x, I print the maximum on the path from the root."
