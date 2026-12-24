---
problemId: cses-line-segments-trace-i
title: Line Segments Trace I
source: cses
sourceUrl: https://cses.fi/problemset/task/3427
difficulty: hard
patterns: [geometry, convex-hull-trick, monotonic-stack, divide-and-conquer]
relatedLessons: [a5-monotonic-stack, a3-comparator-sorting, a2-two-pointers, a3-binary-search, a1-time-complexity]
companies: []
timeToSolve: 45
---

## 1. Problem restatement

There are n line segments. All of them start at x = 0 and end at x = m. Segment i goes from the height y1 on the left to the height y2 on the right. Per step to the right, its height changes by a whole number.

For each x = 0, 1, …, m, print the greatest height that any segment has there.

**Example 1** (the CSES example)

```text
Input                 Output
4 5                   10 8 6 5 5 6
1 6
7 2
5 5
10 0
```

The heights of the four segments at x = 0 to 5 are:

```text
x           0    1    2    3    4    5
1 to 6      1    2    3    4    5    6
7 to 2      7    6    5    4    3    2
5 to 5      5    5    5    5    5    5
10 to 0    10    8    6    4    2    0
greatest   10    8    6    5    5    6
```

**Example 2** (an extra example)

- Input: `5 6`, then the segments `12 0`, `8 2`, `5 5`, `0 12`, `4 10`
- Output: `12 10 8 7 8 10 12`
- Why: at first the falling segment 12 to 0 is the highest. At x = 3 it has 6, and 4 to 10 has 7. From x = 4 on, the segment 0 to 12 is at least as high as all others.

**What the problem statement guarantees**

- 1 ≤ n, m ≤ 10^5.
- 0 ≤ y1, y2 ≤ 10^9.
- The slope of each segment is a whole number, so y2 − y1 is divisible by m.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. The direct solution takes a few lines and is too slow. To do better, draw the segments and follow the highest one with your finger.

**How to practise**

1. Set a timer for 45 minutes and talk out loud.
2. Write the direct solution. Count its steps for n = m = 100,000.
3. Draw five segments. Mark the highest one at each x. What do you notice about the slopes of the marked ones, from left to right?
4. Find a segment that is never the highest, although it is not lower than one single other segment everywhere.
5. Test with both examples, with equal segments, and with m = 1 and heights of 10^9.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> A segment with a greater slope gains on a segment with a smaller slope at each step. Once it is ahead, it stays ahead. So in which order do the segments take the lead?

> [!HINT] Hint 2: the kind of tool you need
> Sort by slope. Keep a stack with the segments that are the highest somewhere, in the order in which they lead. This upper border is called the upper envelope, and building it this way is called the convex hull trick.

> [!HINT] Hint 3: almost the whole plan
> Add the lines in the order of rising slope. Let p and q be the last two on the stack, and r the new one. If r overtakes p not later than q overtakes p, then q is never needed: pop it, and check again. Then push r. At the end, walk over x = 0 to m with one pointer into the stack. Move the pointer on while the next line is at least as high.

**Check yourself before revealing the walkthrough**

- [ ] Example 1 gives `10 8 6 5 5 6`
- [ ] Example 2 gives `12 10 8 7 8 10 12`
- [ ] Several segments with the same slope work
- [ ] I can say why a popped line is never needed again
- [ ] I know the greatest product in my comparison, and that it fits

## 3. Interview script: understand the problem (≈4 min)

**Me:** All segments span the whole width from 0 to m. So at each x, every segment takes part?

**Interviewer:** Yes. There are no gaps.

**Me:** And I need the greatest height at whole numbers x only, not at the crossings between them?

**Interviewer:** Right, m + 1 numbers.

**Me:** The slope is (y2 − y1) / m, a whole number. So all heights I print are whole numbers too, and I don't need fractions. Can a height leave the range from 0 to 10^9?

**Interviewer:** What do you think?

**Me:** No. Between its two ends, a segment never goes above the higher end or below the lower one. So every height is between 0 and 10^9 and fits into an `int`.

**Me:** Let me look at Example 2 and mark who is the highest.

```text
x                     0    1    2    3    4    5    6
12 to 0  (slope -2)  12*  10*   8*   6    4    2    0
 8 to 2  (slope -1)   8    7    6    5    4    3    2
 5 to 5  (slope  0)   5    5    5    5    5    5    5
 4 to 10 (slope  1)   4    5    6    7*   8*   9   10
 0 to 12 (slope  2)   0    2    4    6    8*  10*  12*
```

**Me:** The stars move to greater slopes from left to right: −2, then 1, then 2. The slopes −1 and 0 are never the highest. That looks like the thing to use.

**Interviewer:** Is it always like that?

**Me:** I think so. A steeper line gains on a flatter one at every step. When it has caught up, it stays ahead. So the lead can only go to a steeper line.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| n, m ≤ 10^5 | n · m = 10^10 is too much. Sorting and one or a few passes are fine. |
| 0 ≤ y1, y2 ≤ 10^9 | All heights fit into `int`. Products of two differences need `long`. |
| All segments go from 0 to m | In this range they behave like whole straight lines. |
| Whole-number slopes | No fractions in the output. The division by m has no rest. |
| Time limit 1 s | Fast input and one single output text. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Only whole x count | A line that leads only between two neighbouring x is never printed. |
| Every segment takes part at each x | There is always an answer. No "nothing here" case. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| Segments may be equal or parallel | Nothing forbids it. Parallel lines never cross, so I must not divide by a slope difference of 0 or rely on it. |
| The segments come in no special order | I sort them myself. |

### Edge cases I will keep in mind

- One segment.
- Equal and parallel segments.
- Three segments that meet in one point.
- A middle segment that lies below the crossing of the two others.
- m = 1 with heights of 10^9, so slopes up to 10^9.
- All heights 0.

## 4. Think out loud: from first idea to best solution

> "For each x I could try all segments. But the winner at x tells me something about the winner at x + 1: its slope can't be smaller. I use that in two ways. First to cut the search into halves, and then to build the list of all leaders directly."

### Approach 1: Try every segment at every place (too slow)

#### What I say out loud

> "I compute the slope of each segment once. Then for each x I compute all heights and print the greatest one."

#### Intuition

This is the table from Example 1, column by column.

#### Algorithm

1. For each segment store y1 as `start` and (y2 − y1) / m as `slope`.
2. For each x from 0 to m: compute `start + slope * x` for all segments and append the maximum to the output.

#### Why it is correct

The height formula is right at x = 0 and x = m and changes by the same amount at each step, so it is the height of the segment. The loop looks at all segments.

#### Dry run

Example 1. The segments have the slopes 1, −1, 0 and −2.

| x | Heights | Greatest |
|---|---|---|
| 0 | 1, 7, 5, 10 | 10 |
| 1 | 2, 6, 5, 8 | 8 |
| 2 | 3, 5, 5, 6 | 6 |
| 3 | 4, 4, 5, 4 | 5 |
| 4 | 5, 3, 5, 2 | 5 |
| 5 | 6, 2, 5, 0 | 6 |

#### Java code

```java title="Approach 1: try every segment at every place (only for small inputs)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), m = read(in);
        int[] slope = new int[n], start = new int[n];       // segment i has the height start[i] + slope[i] * x
        for (int i = 0; i < n; i++) {
            start[i] = read(in);
            slope[i] = (read(in) - start[i]) / m;           // a whole number, so nothing is lost
        }
        StringBuilder out = new StringBuilder();
        for (int x = 0; x <= m; x++) out.append(tryAll(slope, start, x)).append(' ');
        System.out.println(out);
    }

    static int tryAll(int[] slope, int[] start, int x) {
        int best = 0;                                       // no height is below 0
        for (int i = 0; i < slope.length; i++) best = Math.max(best, start[i] + slope[i] * x);
        return best;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

`StreamTokenizer` is much faster than `Scanner`, and one `StringBuilder` for the whole output is much faster than printing number by number.

`int` is enough here: `slope * x` lies between −10^9 and 10^9, because it is the height difference between 0 and x.

#### Time complexity

**O(n · m).** For n = m = 100,000 that is 10^10 heights, more than a minute at a rough 10^8 simple steps per second.

#### Space complexity

**O(n)** for the segments. The output text needs O(m), here and in all other approaches.

#### The bridge to the next approach

> "At each x I search from zero. But I saw that the leaders get steeper from left to right. Suppose I know the winner at the middle place. Then all places on the left need only segments that are at most as steep, and all places on the right only those that are at least as steep. So one full search in the middle cuts both remaining searches."

### Approach 2: Search the middle first, then both halves

#### What I say out loud

> "I sort the segments by slope. I find the winner at the middle x by trying all. For the left half I only try the segments up to the winner, for the right half only those from the winner on. Then I repeat this in each half."

#### Intuition

This is **divide and conquer**: solve one place, and split the rest into two independent parts. For Example 2, with the segments sorted by slope and numbered 0 to 4:

```mermaid title="Example 2: which segments are tried at which place"
flowchart TD
    A["x = 3: try 0..4, winner 3"] --> B["x = 1: try 0..3, winner 0"]
    A --> C["x = 5: try 3..4, winner 4"]
    B --> D["x = 0: try only 0"]
    B --> E["x = 2: try 0..3, winner 0"]
    C --> F["x = 4: try 3..4, winner 3"]
    C --> G["x = 6: try only 4"]
```

Notice that two neighbouring boxes on one level share at most the winner above them. So one whole level tries each segment about once, no matter how many places it has.

#### Algorithm

1. Sort the segments by slope.
2. `solve(lo, hi, first, last)` fills the answers for lo..hi, using the segments first..last.
3. Try all segments first..last at the middle place. Store the best height and the number of the winner.
4. Call `solve` for lo..mid − 1 with first..winner, and for mid + 1..hi with winner..last.

#### Why it is correct

Let w be the winner at mid. Take a segment s with a slope at least as great as that of w. At mid it is not higher than w. Going to the left, s loses at least as much per step as w. So s is not higher than w at any place on the left, and it may be left out there. On the right, the same holds for all segments that are at most as steep as w. So in each call, one of the segments first..last is a highest one, at every place of lo..hi.

#### Dry run

Example 2. The sorted segments, as slope and start: 0 = (−2, 12), 1 = (−1, 8), 2 = (0, 5), 3 = (1, 4), 4 = (2, 0).

| Places | Segments tried | mid | Heights | Winner | Answer |
|---|---|---|---|---|---|
| 0..6 | 0..4 | 3 | 6, 5, 5, 7, 6 | 3 | 7 |
| 0..2 | 0..3 | 1 | 10, 7, 5, 5 | 0 | 10 |
| 0..0 | 0..0 | 0 | 12 | 0 | 12 |
| 2..2 | 0..3 | 2 | 8, 6, 5, 6 | 0 | 8 |
| 4..6 | 3..4 | 5 | 9, 10 | 4 | 10 |
| 4..4 | 3..4 | 4 | 8, 8 | 3 (tie, the first one stays) | 8 |
| 6..6 | 4..4 | 6 | 12 | 4 | 12 |

#### Java code

```java title="Approach 2: search the middle first, then both halves"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.Arrays;

public class Main {
    static int[][] line;                                    // {slope, start}, sorted by slope
    static int[] best;                                      // best[x] = greatest height at x

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), m = read(in);
        line = new int[n][2];
        for (int i = 0; i < n; i++) {
            line[i][1] = read(in);
            line[i][0] = (read(in) - line[i][1]) / m;
        }
        Arrays.sort(line, (p, q) -> Integer.compare(p[0], q[0]));
        best = new int[m + 1];
        solve(0, m, 0, n - 1);

        StringBuilder out = new StringBuilder();
        for (int height : best) out.append(height).append(' ');
        System.out.println(out);
    }

    /** Fill best[lo..hi]. For each of these x, one of the lines first..last is the highest. */
    static void solve(int lo, int hi, int first, int last) {
        if (lo > hi) return;
        int mid = (lo + hi) / 2, winner = first;
        for (int i = first + 1; i <= last; i++) {
            if (height(i, mid) > height(winner, mid)) winner = i;
        }
        best[mid] = height(winner, mid);
        solve(lo, mid - 1, first, winner);                  // to the left, no steeper line is needed
        solve(mid + 1, hi, winner, last);                   // to the right, no flatter line is needed
    }

    static int height(int i, int x) {
        return line[i][0] * x + line[i][1];
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n log n + (n + m) log m).** The first part is sorting. In `solve`, the calls of one level split the segments among themselves and share only the winners. So a level costs at most n plus the number of calls. For m = 100,000 there are 17 levels. In a test with n = m = 100,000 I counted 1,668,779 comparisons of heights.

This is fast enough. The recursion is only 17 levels deep.

#### Space complexity

**O(n + m)** for the segments and the answers, and O(log m) for the recursion.

#### The bridge to the next approach

> "Here I still search for each leader, by trying segments that never lead. After sorting, could I find the list of leaders directly? I add the segments one after the other, from the flattest to the steepest. A new one is steeper than all before. So far to the right it wins, and it can only push out leaders at the right end of the list. That is a stack."

### Approach 3: Upper envelope of sorted lines (recommended)

#### What I say out loud

> "I treat the segments as lines and sort them by slope. I keep a stack of the lines that lead somewhere, from left to right. A new line is the steepest so far, so it leads at the far right. Before I push it, I remove lines from the top that no longer lead anywhere. For that I compare two crossing points, without division. At the end I walk over all x with a pointer into the stack."

#### Intuition

**The border.** Follow the highest line from left to right. This border is called the **upper envelope**. It is made of straight pieces, and the slopes rise from piece to piece.

```text
height of the envelope in Example 2

12    *                                   *
11
10          *                       *
 9
 8                *           *
 7                      *
x     0     1     2     3     4     5     6

      [ -2x + 12      ] [x+4] [ 2x          ]
```

Notice that the whole border is made of only three of the five lines, and that the line x + 4 leads at a single whole place.

**When is a line useless?** Take three lines with rising slopes: p, q and r. Look at two moments, going from left to right:

- the place where q overtakes p,
- the place where r overtakes p.

If r overtakes p first, or at the same place, then q comes too late. Left of its own overtaking, q is below p. After that, r is already above p and steeper than q, so q stays below r.

```text
  q is needed                           q is useless

  p ---->| q ------->| r ---->          p ------>| r ------------->
         ^           ^                           ^      ^
     q passes p   r passes q             r passes p    q would pass p
```

This is the whole idea of the **convex hull trick**: sort by slope, and drop each middle line that comes too late.

**Comparing without division.** Write a line as a·x + b. Lines p and q meet at x = (b_p − b_q) / (a_q − a_p). Lines p and r meet at x = (b_p − b_r) / (a_r − a_p). Both denominators are positive, because the slopes rise. So I can multiply both sides with them, and the direction of the comparison stays:

```text
r passes p not later than q does:

   b_p - b_r         b_p - b_q
  -----------  <=   -----------
   a_r - a_p         a_q - a_p

  (b_p - b_r) * (a_q - a_p)  <=  (b_p - b_q) * (a_r - a_p)
```

**The numbers fit.** The starts are between 0 and 10^9, so their difference is at most 10^9. The slopes are between −10^9 and 10^9, so their difference is at most 2 · 10^9. The products are at most 2 · 10^18, and a `long` holds up to about 9.2 · 10^18.

**Example 2, step by step.** The stack grows to the right:

```text
new line    test                                     stack afterwards
-2x + 12                                             -2x+12
 -x + 8                                              -2x+12 | -x+8
      5     passes -2x+12 at 3.5, -x+8 at 4:  pop    -2x+12 | 5
  x + 4     passes -2x+12 at 2.67, 5 at 3.5:  pop    -2x+12 | x+4
     2x     passes -2x+12 at 3, x+4 at 2.67:  keep   -2x+12 | x+4 | 2x
```

Notice that both popped lines were good candidates for a while. Each was pushed out by a steeper line that came later.

#### Algorithm

1. Compute slope and start of each segment. Sort by slope, and by start for equal slopes.
2. For each line r in this order:
   - If the top of the stack has the same slope, pop it. It is not higher than r.
   - While the stack has at least two lines, and r passes the second one from the top not later than the top does: pop the top.
   - Push r.
3. Set the pointer to the first line. For x from 0 to m: while the next line is at least as high at x, move the pointer on. Print the height of the current line.

#### Why it is correct

**A popped line is never needed.** For parallel lines, the lower one is never above the other. For the test with p, q and r: let s be the place where q passes p. At all x up to s, p is at least as high as q. At s, r has already passed p, so r is at least as high as p, and p and q are equal there. So r is at least as high as q at s, and since r is steeper, also at all x after s. So at every x, p or r is at least as high as q.

**The passing places rise strictly along the stack.** Suppose r is pushed on top of q, with p below q. Then q passes p strictly before r does. At the place where r passes p, the line q is already above p, and so above r. So r passes q even later. That means that the place for q and r is behind the place for p and q.

**The walk finds the highest line.** Take the current line at x when the pointer stops. The next line has not passed it yet. The passing places rise, so the lines behind have not passed their predecessors either. They are lower still. And all lines before the pointer have been passed by the next one, and stay behind.

**The 30-second version to say to the interviewer:**

> "Steeper lines gain at every step, so the leaders appear in the order of their slopes. I add the lines by rising slope. A middle line is useless if the new line passes the one before it no later than the middle line does. Then before that point the older line is better, and after it the new one. What stays on the stack has rising passing places. So a single pointer walk over x finds the leader everywhere."

#### Dry run

Example 2. Left and right are the two sides of the test `(p.b - r.b) * (q.a - p.a) <= (p.b - q.b) * (r.a - p.a)`.

| New line r | Stack before | Test with p, q | Left, right | Decision |
|---|---|---|---|---|
| −2x + 12 | empty | | | push |
| −x + 8 | −2x + 12 | only one line | | push |
| 5 | −2x + 12, −x + 8 | p = −2x + 12, q = −x + 8 | 7 · 1 = 7, 4 · 2 = 8 | 7 ≤ 8: pop −x + 8, push 5 |
| x + 4 | −2x + 12, 5 | p = −2x + 12, q = 5 | 8 · 2 = 16, 7 · 3 = 21 | 16 ≤ 21: pop 5, push x + 4 |
| 2x | −2x + 12, x + 4 | p = −2x + 12, q = x + 4 | 12 · 3 = 36, 8 · 4 = 32 | 36 > 32: keep, push 2x |

The walk over x:

| x | Current line and height | Next line | Decision | Printed |
|---|---|---|---|---|
| 0 | −2x + 12: 12 | x + 4: 4 | stay | 12 |
| 1 | 10 | 5 | stay | 10 |
| 2 | 8 | 6 | stay | 8 |
| 3 | 6 | 7 | move on; then 2x has 6 < 7, stay | 7 |
| 4 | x + 4: 8 | 2x: 8 | a tie: move on | 8 |
| 5 | 2x: 10 | none | stay | 10 |
| 6 | 12 | none | stay | 12 |

#### Java code

```java title="Approach 3: upper envelope of sorted lines (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.Arrays;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), m = read(in);
        long[][] line = new long[n][2];                     // {slope, start}
        for (int i = 0; i < n; i++) {
            line[i][1] = read(in);
            line[i][0] = (read(in) - line[i][1]) / m;
        }
        Arrays.sort(line, (p, q) -> p[0] != q[0] ? Long.compare(p[0], q[0]) : Long.compare(p[1], q[1]));

        long[][] top = new long[n][];                       // the envelope from left to right
        int size = 0;
        for (long[] next : line) {
            if (size > 0 && top[size - 1][0] == next[0]) size--;        // parallel, and not higher
            while (size >= 2 && useless(top[size - 2], top[size - 1], next)) size--;
            top[size++] = next;
        }

        StringBuilder out = new StringBuilder();
        int at = 0;
        for (int x = 0; x <= m; x++) {
            while (at + 1 < size && height(top[at + 1], x) >= height(top[at], x)) at++;
            out.append(height(top[at], x)).append(' ');
        }
        System.out.println(out);
    }

    /** Slopes p < q < r. Does r overtake p before or exactly when q overtakes p? Then q is never needed. */
    static boolean useless(long[] p, long[] q, long[] r) {
        return (p[1] - r[1]) * (q[0] - p[0]) <= (p[1] - q[1]) * (r[0] - p[0]);
    }

    static long height(long[] line, long x) {
        return line[0] * x + line[1];
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n log n + m).** Sorting costs O(n log n). Each line is pushed once and popped at most once, so the stack costs O(n) in total, although a single line can pop many. The pointer moves at most n times to the right, and x takes m + 1 steps. For n = m = 100,000, sorting is the largest part, with about 1.7 million comparisons.

On my laptop, the programs of Approach 2, Approach 3 and the alternative all took between 0.1 and 0.35 seconds for a large input (JDK 17, three runs each, including the start of the JVM; one machine, so only a rough guide). So the reason to prefer this one is its short code, not a large difference in time.

#### Space complexity

**O(n)** for the lines and the stack.

#### The bridge to the next approach

> "This needs all lines before the first answer, because I sort them. If lines arrive while questions are asked, I can't insert in the middle of a stack cheaply. For that case there is a tree that takes the lines in any order. It works here too."

### Alternative: Li Chao tree

#### What I say out loud

> "I build a binary tree over the places 0 to m. Each node keeps one line, the winner at the middle of its range. A new line meets the stored one there. The loser goes to the only side on which it can still win. The answer for x is the maximum on the path to x."

#### Intuition

Two lines cross at most once. So the line that loses in the middle can be ahead on one side at most. The tree uses this at each node. [[cses-lines-and-queries-i|Lines and Queries I]] teaches it from zero, with pictures and a proof.

Here every node starts with the line 0·x + 0. No height is below 0, so this line changes nothing, and I need no mark for empty nodes.

```text
Example 2 at the end, places 0..6

node 1, 0..6             x + 4
node 2, 0..3   -2x + 12          node 3, 4..6    2x
all other nodes: the zero line
```

Notice that the three lines of the envelope are exactly the three lines in the tree here. In general, some useless lines may stay in it.

#### Algorithm

1. Fill the tree with the line 0.
2. For each segment, start at the root. At the middle place, the higher line stays. If the other one is higher at the left end, take it to the left child. If it is higher at the right end, take it to the right child. Otherwise drop it.
3. For each x, walk down to x and take the maximum.

#### Why it is correct

The height of the loser minus the height of the winner is a straight line that is at most 0 in the middle. So it can be positive on one side only. A line is dropped at a place only if another line on the path is at least as high there. So the path to x always contains a highest line for x.

#### Dry run

Example 2, in the order of the input.

| Line | Node, range | At mid (new : stored) | What happens |
|---|---|---|---|
| −2x + 12 | 1, 0..6 | mid 3: 6 : 0 | takes the root; the zero line is dropped |
| −x + 8 | 1, 0..6 | mid 3: 5 : 6 | higher at x = 6, 2 : 0, go right |
| | 3, 4..6 | mid 5: 3 : 0 | takes node 3 |
| 5 | 1, 0..6 | mid 3: 5 : 6 | higher at x = 6, 5 : 0, go right |
| | 3, 4..6 | mid 5: 5 : 3 | takes node 3; −x + 8 is dropped |
| 2x | 1, 0..6 | mid 3: 6 : 6 | higher at x = 6, 12 : 0, go right |
| | 3, 4..6 | mid 5: 10 : 5 | takes node 3; 5 is dropped |
| x + 4 | 1, 0..6 | mid 3: 7 : 6 | takes the root; −2x + 12 is higher at x = 0, go left |
| | 2, 0..3 | mid 1: 10 : 0 | −2x + 12 takes node 2 |

The question x = 3 visits node 1 with 7, node 2 with 6, and two nodes with 0. The answer is 7.

#### Java code

```java title="Alternative: Li Chao tree"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static long[] slope, start;                             // the line in each node; at first 0 * x + 0

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), m = read(in);
        slope = new long[4 * (m + 1)];
        start = new long[4 * (m + 1)];
        for (int i = 0; i < n; i++) {
            int y1 = read(in), y2 = read(in);
            add((y2 - y1) / m, y1, m);
        }
        StringBuilder out = new StringBuilder();
        for (int x = 0; x <= m; x++) out.append(highest(x, m)).append(' ');
        System.out.println(out);
    }

    static void add(long a, long b, int m) {
        int v = 1, lo = 0, hi = m;
        while (true) {
            int mid = (lo + hi) / 2;
            if (a * mid + b > slope[v] * mid + start[v]) {  // the winner in the middle stays
                long oldSlope = slope[v], oldStart = start[v];
                slope[v] = a;
                start[v] = b;
                a = oldSlope;
                b = oldStart;
            }
            if (a * lo + b > slope[v] * lo + start[v]) {    // the other one can win on one side only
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
        long best = 0;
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

**O((n + m) log m).** Each line and each place goes down at most 18 levels for m = 100,000. No sorting is needed. In a test with n = m = 100,000, I counted 1,236,148 steps for adding all lines.

#### Space complexity

**O(m)** for the tree. The segments need not be stored at all.

## 5. Comparison table

n = number of segments, m = greatest x. No approach depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Every segment at every place | O(n · m) | O(n · m) | O(n) |
| 2. Middle first, then both halves | O(n log n + (n + m) log m) | O(n log n + (n + m) log m) | O(n + m) |
| 3. Upper envelope | O(n log n + m) | O(n log n + m) | O(n) |
| Alternative: Li Chao tree | O((n + m) log m) | O((n + m) log m) | O(m) |

The output is not counted.

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Every segment at every place | No idea needed, no sorting | 10^10 steps | If n · m is at most about 10^8, and as a check for the others |
| 2. Middle first, then both halves | No crossings, no products | Still tries useless segments; recursion | If you can show that the winners are in order, but have no simple formula for a crossing |
| 3. Upper envelope | Short, two linear passes after sorting | The test must be right, and all lines are needed first | The answer in an interview |
| Alternative: Li Chao tree | Lines in any order, also between questions | More code | If lines arrive later, or if segments have different ends |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. Say first that the leaders get steeper from left to right. Then draw three lines, with a useless one in the middle.

**Is it optimal?** In the worst case a correct program must read essentially all n segments and print m + 1 numbers, so O(n + m) is a lower bound. Sorting adds a factor log n. For whole-number slopes in a known range one could try to sort by digits, but that gains nothing useful here.

**When another one is better in practice:** if lines and questions are mixed, take the Li Chao tree. If you are unsure about the test with the products, Approach 2 is a good and safe answer. It is only slightly longer in running time.

**Where to stop:** after Approach 3. Mention the tree in one sentence.

## 7. Interview script: code it and test it

### What I say while coding

> "All segments go from 0 to m, so I treat them as lines: slope and start."

> "I sort by slope. For equal slopes the higher start comes last. Then the line on top of the stack is never higher than a new parallel line, and I can pop it."

> "The method `useless` gets three lines with strictly rising slopes. I multiply instead of dividing. Both slope differences are positive, so the direction of the comparison stays."

> "The products reach 2 · 10^18, so everything is `long`."

> "`<=` in the test also removes a line that only touches the crossing of the two others. It would do no harm, but it isn't needed."

> "In the walk I need `while`, not `if`. A piece of the envelope can be shorter than one step of x, and then the pointer jumps over it."

### Testing out loud

**A normal case, Example 1:** sorted: −2x + 10, −x + 7, 5, x + 1. The line 5 pops −x + 7, because 5 · 1 ≤ 3 · 2. The line x + 1 does not pop 5: 9 · 2 = 18 is greater than 5 · 3 = 15. The stack is −2x + 10, 5, x + 1. It prints 10 8 6, then 5 at x = 3, then x + 1 with 5 and 6. Correct.

**One segment, `4 7` with m = 3:** the stack has one line, and the pointer never moves. It prints 4 5 6 7. Correct.

**Equal and parallel segments, `2 6`, `3 7`, `1 5`, `3 7` with m = 4:** all have slope 1. Each one pops the one before it, and x + 3 is left. It prints 3 4 5 6 7. Correct.

**Three segments in one point, `0 4`, `2 2`, `4 0` with m = 4:** the test for the middle line 2 is 4 · 1 ≤ 2 · 2, a tie, so it is popped. It prints 4 3 2 3 4. At x = 2 the other two also have the height 2. Correct.

**A middle segment below the crossing, `0 4`, `1 1`, `4 0`:** 4 · 1 ≤ 3 · 2, popped. It prints 4 3 2 3 4 too. Correct.

**m = 1 and 10^9, segments `0 1000000000`, `1000000000 0`, `999999999 999999999`:** the slopes are ±10^9 and 0. The test compares 10^9 · 10^9 with 1 · 2 · 10^9, so the flat line stays on the stack. It leads only between 0 and 1. At x = 1 the pointer moves twice. It prints 1000000000 twice. Correct.

**All heights 0, `0 0` twice with m = 2:** the second line pops the first one. It prints 0 0 0. Correct.

**Official tests:** the site stores one small CSES test for this problem, with n = 10 and m = 100. All programs on this page pass it. I also compared them with the direct definition on more than a thousand random inputs. Approaches 2 and 3 and the alternative ran with n = m = 100,000 as well, among them an input with 9,999 lines on the envelope. In these large inputs about 400 places per input were checked.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 4 min | All segments span 0..m, whole slopes, size of the heights |
| Direct solution | 2 min | n · m and why it is too slow |
| Observation | 5 min | Leaders get steeper; say why |
| Envelope | 10 min | Three lines, the useless one, the test without division |
| Code | 9 min | Sort, stack, walk |
| Test | 6 min | Example 1, parallel lines, m = 1 |
| Challenges and follow-ups | 7 min | Overflow, proof, lines that arrive later |
| Reserve | 2 min | |

**Where the time should go:** into the three lines p, q and r. Write down both crossing points as fractions before you write any code.

**If you get stuck:**

1. Make a table of a small example and mark the winners. The rising slopes are easy to see in it.
2. If the test for the useless line gets confusing, go for Approach 2. It needs only the sorted slopes.
3. If you forget the direction of the test, try it with a flat line far below two crossing lines. It must be popped.

## 9. Interviewer challenges

### About the idea

#### Why is it enough to compare the new line with the last two lines?

**What they are testing:** whether you know what the stack guarantees.

**How to reason:** use the order of the passing places on the stack.

**What I say:** "On the stack, the places where one line passes the previous one rise from bottom to top. If the top survives the new line, then the new line passes the top after the top has passed the line below it. So the order still holds with the new line, and all lines further down keep their pieces. If the top doesn't survive, I pop it and ask the same about the new top."

**Nuance:** one new line can remove many. The sum is still at most n, since each line is popped at most once.

#### Can a line be on the stack and never be printed?

**What they are testing:** whether you distinguish real numbers from whole places.

**How to reason:** the envelope is built for all real x, but only whole x are printed.

**What I say:** "Yes. A piece can lie completely between two whole places, or outside of 0 to m. For example with m = 1 and the segments 10 to 2, 6 to 6 and 1 to 7, the flat line leads only between 0 and 1. That's harmless, because the walk uses `while` and jumps over it."

**Nuance:** one could pop such lines too, but not by rounding both crossing points of my test down and comparing them. That removes lines that are needed.

### About the details

#### Do the products fit into a `long`?

**What they are testing:** whether you check sizes instead of hoping.

**How to reason:** bound both factors separately.

**What I say:** "Starts are between 0 and 10^9, so a difference of starts is at most 10^9. Slopes are between −10^9 and 10^9, and that extreme needs m = 1. So a difference of slopes is at most 2 · 10^9. The product is at most 2 · 10^18. The limit of `long` is about 9.2 · 10^18."

**Nuance:** in a problem with larger starts this can fail. Then I would compare rounded crossing points of neighbours, move the zero point of x, or use a method that only compares heights, like the tree.

#### What changes if you want the minimum?

**What they are testing:** whether you can turn the argument around.

**How to reason:** either negate the lines, or mirror the picture.

**What I say:** "For the minimum, flatter lines win further to the right. I'd sort by falling slope and swap the direction in the walk. The safest way is to negate slope and start, use the same code, and negate the answers."

**Nuance:** dynamic programming usually asks for a minimum, so this version is common.

## 10. Follow-up questions the interviewer might ask

**"What if the questions come for arbitrary x, not in rising order?"**
Keep the same stack and find the piece by binary search over the passing places. O(n log n) to build, O(log n) per question, O(n) space.

**"What if lines are added between the questions, in any order?"**
Use a Li Chao tree or a sorted set of pieces. O(log m) per line and question with the tree, O(m) space. See [[cses-lines-and-queries-i|Lines and Queries I]].

**"What if lines arrive in the order of rising slope, and the questions also rise?"**
Then no sorting is needed. Push to the back and move the pointer at the front. O(n + q) in total, O(n) space. That is the situation in [[cses-monster-game-i|Monster Game I]].

**"What if each segment has its own left and right end?"**
Then a line is not valid everywhere, and one stack is not enough. Split each segment into tree ranges. O((n log² m) + m log m) time with a Li Chao tree, O(m) space. See [[cses-line-segments-trace-ii|Line Segments Trace II]].

**"How does this look like the convex hull of points?"**
Take each line a·x + b as a point (a, b). The lines on the upper envelope are the corners of the upper hull of these points, and the test with the two products is a cross product. O(n log n) time and O(n) space, as in [[cses-convex-hull|Convex Hull]].

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Taking the highest segment at the left end, at the right end, and nothing between.** In Example 2 the segment 4 to 10 is the highest at neither end, and still it leads at x = 3.
- **Sorting by the height at x = 0.** The order of the leaders is the order of the slopes. Without sorting by slope, Example 1 gives `10 8 6 4 2 0` (verified).
- **Popping only once per new line.** With `if` instead of `while`, the segments `6 4`, `1 1`, `2 8`, `12 6` with m = 2 give `12 9 6` instead of `12 9 8` (verified). Both examples are still right by luck.
- **Counting the stack as O(n²).** The `while` loop looks like a nested loop, but each line is popped at most once.

### Implementation mistakes

> [!MISTAKE] Comparing crossing points with whole-number division
> Rounded values make different places look equal. With `/` in the test, the segments `5 5`, `11 1`, `0 5` with m = 5 give `11 9 7 5 4 5` instead of `11 9 7 5 5 5` (verified). Multiply instead.

- **`if` instead of `while` in the walk.** The segments `10 2`, `1 7`, `6 6` with m = 1 give `10 6` instead of `10 7` (verified). The pointer has to jump over the flat piece.
- **`int` products.** With m = 3 and the segments `56574377 14746061`, `98032558 8906773`, `19989613 73503277`, the height at x = 2 becomes `38615368` instead of `55665389` (verified).
- **Sorting only by slope.** For parallel lines the later one replaces the earlier one. The segments `12 3`, `10 1` with m = 3 give `10 7 4 1` instead of `12 9 6 3` (verified). Sort by start as well, or keep the higher one explicitly.

## 12. Pattern recognition

**The pattern:** the maximum of many straight lines, all known in advance. Sort by slope, drop useless middle lines with a stack, and walk over the border.

**Signals in the problem statement:**

- Straight lines, or costs of the form slope · x + start.
- The maximum or minimum of all of them at many places x.
- All lines are known first, or they arrive sorted by slope.
- n and the number of places are around 10^5.

**Related problems in this list:**

- [[cses-monster-game-i|Monster Game I]]: the same test inside dynamic programming, with slopes that are already sorted.
- [[cses-monster-game-ii|Monster Game II]]: the same costs without the sorted order.
- [[cses-lines-and-queries-i|Lines and Queries I]]: lines and questions are mixed.
- [[cses-line-segments-trace-ii|Line Segments Trace II]]: segments with their own ends.
- [[cses-convex-hull|Convex Hull]]: the same stack for points.
- [[cses-nearest-smaller-values|Nearest Smaller Values]]: a simpler stack that drops useless candidates.

**Takeaway:** steeper lines take the lead later. A line that would take the lead after a steeper one already has is never needed.

## 13. 60-second revision card

**Key insight:** from left to right the leaders have rising slopes. The middle one of three lines is useless if the steepest passes the flattest first, or at the same place.

**Invariant:** on the stack, slopes rise and the places where each line passes the previous one rise too.

**Complexity:** O(n log n + m) time, O(n) space.

**Code skeleton:**

```java title="Line Segments Trace I with the upper envelope"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.Arrays;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), m = read(in);
        long[][] line = new long[n][2];
        for (long[] l : line) {
            l[1] = read(in);
            l[0] = (read(in) - l[1]) / m;
        }
        Arrays.sort(line, (p, q) -> p[0] != q[0] ? Long.compare(p[0], q[0]) : Long.compare(p[1], q[1]));
        int size = 0;                                       // line[0..size-1] is the envelope
        for (long[] r : line) {
            if (size > 0 && line[size - 1][0] == r[0]) size--;
            while (size >= 2 && useless(line[size - 2], line[size - 1], r)) size--;
            line[size++] = r;
        }
        StringBuilder out = new StringBuilder();
        for (int x = 0, at = 0; x <= m; x++) {
            while (at + 1 < size && height(line[at + 1], x) >= height(line[at], x)) at++;
            out.append(height(line[at], x)).append(' ');
        }
        System.out.println(out);
    }

    static boolean useless(long[] p, long[] q, long[] r) {
        return (p[1] - r[1]) * (q[0] - p[0]) <= (p[1] - q[1]) * (r[0] - p[0]);
    }

    static long height(long[] l, long x) {
        return l[0] * x + l[1];
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

**Main traps:**

- Sort by slope, then by start.
- `while` in both places, for popping and for walking.
- Multiply, don't divide, and use `long`.
- Equal slopes: keep the higher line.

**What to say in one breath:** "I turn the segments into lines and sort them by slope. A stack keeps the lines that lead somewhere. Before I push a new line, I pop the top while the new line passes the second one no later than the top does. I compare the crossing points by multiplying. Then one pointer walks over x and over the stack. Sorting is the slowest part."
