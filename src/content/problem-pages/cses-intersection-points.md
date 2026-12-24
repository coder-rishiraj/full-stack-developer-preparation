---
problemId: cses-intersection-points
title: Intersection Points
source: cses
sourceUrl: https://cses.fi/problemset/task/1740
difficulty: hard
patterns: [geometry, sweep-line, fenwick-tree, offline-queries]
relatedLessons: [a12-fenwick, a2-intervals, a12-segment-trees, c1-treemap, a1-time-complexity]
companies: []
timeToSolve: 40
---

## 1. Problem restatement

You get n line segments. Each one is either horizontal or vertical. Count the points in which two of them cross.

**Example 1** (the CSES example)

- Input: `3`, then the segments `2 3 7 3`, `3 1 3 5`, `6 2 6 6` (each one as x₁ y₁ x₂ y₂)
- Output: `2`
- Why: the first segment is horizontal at height 3. The two vertical ones cross it at (3, 3) and (6, 3).

**Example 2** (an extra example)

```text
  6                  |           |
  5      ------------X-----------X----       (2,5)-(9,5)
  4          |       |           |
  3          |   ----X----       |           (4,3)-(6,3)
  2  --------X-------X--------   |           (1,2)-(7,2)
  1          |       |           |
  y  1   2   3   4   5   6   7   8   9  x
           (3,1)   (5,1)       (8,1)
           (3,4)   (5,6)       (8,6)
```

- Input: `6`, then `3 1 3 4`, `1 2 7 2`, `8 1 8 6`, `2 5 9 5`, `5 1 5 6`, `4 3 6 3`
- Output: `5`
- Why: every X in the drawing is one point.

**What the problem statement guarantees**

- 1 ≤ n ≤ 10^5.
- −10^6 ≤ x₁ ≤ x₂ ≤ 10^6 and −10^6 ≤ y₁ ≤ y₂ ≤ 10^6, and the two end points of a segment are different.
- Parallel segments never intersect.
- No end point of a segment is an intersection point.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. Testing one pair of segments is easy. The difficulty is that there can be billions of pairs, and even billions of points.

**How to practise**

1. Set a timer for 40 minutes and talk out loud.
2. Write the test for one horizontal and one vertical segment. Four comparisons are enough.
3. How large can the answer be? Which type do you need?
4. Cover the drawing with a sheet of paper and move it slowly to the right. What do you have to know when you meet a vertical segment?
5. Test with both examples, with negative coordinates, and with segments that miss each other by one.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> A vertical segment lives at one single x. Which horizontal segments can cross it at all? Only those that exist at this x. Imagine that you walk through the drawing from left to right and keep a list of them. When does this list change?

> [!HINT] Hint 2: the kind of tool you need
> For a vertical segment from y₁ to y₂, you don't need to know which horizontal segments it crosses. You only need how many of the current heights lie between y₁ and y₂. So you want a structure for heights that can do three things quickly: put one in, take one out, count a range.

> [!HINT] Hint 3: almost the whole plan
> Make two events for each horizontal segment, "opens at x₁" and "closes at x₂", and one event "ask at x" for each vertical one. Sort all events by x. Keep a Fenwick tree with one counter per height. Opening adds 1 at the height, closing subtracts 1. Asking adds (sum up to y₂) − (sum up to y₁ − 1) to the answer. The answer needs a `long`.

**Check yourself before revealing the walkthrough**

- [ ] Example 1 gives 2, Example 2 gives 5
- [ ] A vertical segment before the start or behind the end of a horizontal one isn't counted
- [ ] Negative coordinates work, also −10^6
- [ ] I know the largest possible answer
- [ ] I can say what happens if two events have the same x

## 3. Interview script: understand the problem (≈4 min)

**Me:** All segments are parallel to an axis. Do I count points or pairs of segments? If three segments met in one point, that would be a difference.

**Interviewer:** Good question. Look at the guarantees. Can three segments meet in one point?

**Me:** Two of them would have the same direction, and parallel segments never intersect. So no. Each point belongs to exactly one horizontal and one vertical segment, and I can count pairs.

**Interviewer:** Right.

**Me:** What about touching, like a T?

**Interviewer:** It doesn't occur. No end point is an intersection point.

**Me:** Then I don't have to worry about "smaller" against "smaller or equal". How large can the answer be? With 50,000 horizontal and 50,000 vertical segments, all pairs can cross. That's 2.5 billion.

**Interviewer:** Does that tell you something?

**Me:** Two things. An `int` ends at about 2.1 billion, so I need a `long`. And I can't visit the points one by one. I have to count many of them in one step.

Let me take the vertical segment at x = 5 of Example 2 by hand:

```text
horizontal segments that exist at x = 5      heights 2, 3, 5
the vertical segment covers the heights      1 to 6
crossed:                                     2, 3 and 5  ->  3 points
```

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| n ≤ 10^5 | Up to 50,000 · 50,000 = 2.5 · 10^9 pairs. Testing all of them is too slow. |
| Coordinates from −10^6 to 10^6 | Only 2,000,001 different heights. One counter per height fits into memory (8 MB). Negative indices need a shift. |
| Parallel segments never intersect | One point is one pair. At one x, two open horizontal segments never have the same height. |
| No end point is an intersection point | Touching never happens. The order of events with the same x doesn't change the result. |
| x₁ ≤ x₂ and y₁ ≤ y₂ | I don't have to swap the end points. |
| Time limit 1 s | 400,001 numbers must be read quickly. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Three segments never meet in one point | Count pairs (horizontal, vertical). |
| T-shapes don't occur | `<` and `<=` give the same answer. I use `<=`, which matches closed segments. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| There may be only horizontal or only vertical segments | Nothing forbids it. The answer is then 0. |
| The segments come in any order | The examples are not sorted. So I must sort. |

### Edge cases I will keep in mind

- One segment, or segments of one direction only.
- Segments that miss each other: the vertical one is too far left or too far right.
- Two horizontal segments at the same height with a gap between them.
- Two vertical segments at the same x.
- Negative coordinates and the limits ±10^6.
- An answer above the range of `int`.

## 4. Think out loud: from first idea to best solution

> "Testing every pair costs 2.5 billion tests. But a vertical segment only cares about the horizontal ones that exist at its x. If I go through the drawing from left to right, I can keep exactly those. Then the question is: how many of the kept heights are between y₁ and y₂? If I walk over them, I pay for each point. A Fenwick tree counts them in about 20 steps."

### Approach 1: Test every pair (too slow)

#### What I say out loud

> "I take every horizontal segment with every vertical one. They cross if the x of the vertical one is inside the x range of the horizontal one, and the y of the horizontal one is inside the y range of the vertical one."

#### Intuition

A horizontal segment has one height, a vertical one has one x. So the only possible meeting point is known: the x of the vertical and the y of the horizontal segment. The rest is to check that both segments reach this point.

#### Algorithm

1. Store all segments.
2. For each horizontal segment h (y₁ = y₂) and each vertical segment v (x₁ = x₂), let x be the x of v and y the y of h.
3. Count the pair if h.x₁ ≤ x ≤ h.x₂ and v.y₁ ≤ y ≤ v.y₂.

#### Why it is correct

Every common point of h and v has the height of h and the x of v, so (x, y) is the only candidate. The four comparisons say exactly that (x, y) lies on both. Parallel segments don't meet, and three segments never share a point. So each point is counted for one pair, once.

#### Dry run

Example 2.

| Horizontal segment | x = 3, y 1–4 | x = 8, y 1–6 | x = 5, y 1–6 | Points so far |
|---|---|---|---|---|
| height 2, x 1–7 | cross | x too large | cross | 2 |
| height 5, x 2–9 | height too large | cross | cross | 4 |
| height 3, x 4–6 | x too small | x too large | cross | 5 |

#### Java code

```java title="Approach 1: test every pair (only for small inputs)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = next(in);
        int[][] lines = new int[n][4];
        for (int[] line : lines) {
            for (int c = 0; c < 4; c++) line[c] = next(in);         // x1, y1, x2, y2
        }

        long points = 0;
        for (int[] h : lines) {
            if (h[1] != h[3]) continue;                             // h must be horizontal
            for (int[] v : lines) {
                if (v[0] == v[2] && cross(h, v)) points++;
            }
        }
        System.out.println(points);
    }

    /** Does the vertical line v cross the horizontal line h? */
    static boolean cross(int[] h, int[] v) {
        int x = v[0], y = h[1];
        return h[0] <= x && x <= h[2] && v[1] <= y && y <= v[3];
    }

    static int next(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

`StreamTokenizer` reads the numbers directly from the buffered input. It is much faster than `Scanner`, and it handles the minus signs.

#### Time complexity

**O(n + h · v)**, with h horizontal and v vertical segments and h + v = n. The worst case is h = v = n/2: 2.5 · 10^9 tests. (The outer loop also skips over the horizontal segments, which costs h · n steps in total, at most twice as many in this case.) By the rough rule of 10^8 simple steps per second, that's far above the limit. My laptop needed 6 seconds for a full grid, measured once with JDK 17 from start to end.

#### Space complexity

**O(n)** for the stored segments. The search itself needs O(1).

#### The bridge to the next approach

> "Each vertical segment looks at all horizontal ones, also at those that ended long ago or start much later. If I handle everything in the order of x, I know at each moment which horizontal segments are open. They change only at their two ends. So I keep the open ones in a sorted set and look only at the heights from y₁ to y₂."

### Approach 2: Walk from left to right with a set of open heights (too slow for many points)

#### What I say out loud

> "I imagine a vertical line that moves from left to right over the drawing. This is called a sweep line. I store the heights of all horizontal segments that the line touches at the moment. When I reach a vertical segment, I walk through the stored heights from y₁ to y₂ and count them."

#### Intuition

Nothing changes between two interesting x values. So the line can jump from one **event** to the next. There are three kinds:

```text
  x     event                         open heights after it     points
  1     height 2 opens                2
  2     height 5 opens                2  5
  3     ask 1..4                      2  5                      +1
  4     height 3 opens                2  3  5
  5     ask 1..6                      2  3  5                   +3
  6     height 3 closes               2  5
  7     height 2 closes               5
  8     ask 1..6                      5                         +1
  9     height 5 closes               (empty)
```

Notice what happened to the drawing. The x axis became time, and only a list of heights is left. A question about the plane became a question about a list that changes. That is the main idea of every sweep.

#### Algorithm

1. A horizontal segment gives two events: open at x₁, close at x₂. A vertical one gives one event: ask at x.
2. Pack each event into one `long`: first x, then the type, then the number of the segment. Sorting these numbers sorts by x, and at the same x by open, ask, close.
3. Keep the heights of the open segments in a `TreeSet`, which is always sorted.
4. For "ask", start at the first height ≥ y₁ (`ceiling`) and go to the next one (`higher`) until a height is above y₂. Count the steps.

#### Why it is correct

When the program handles "ask" at x, the set holds exactly the heights of the horizontal segments with x₁ ≤ x ≤ x₂. All of these were opened before, because at the same x "open" comes first. None of them was closed, because "close" comes last. And all segments that end before x are gone.

A set can't hold the same height twice. That's fine here: two open segments with the same height would overlap, and parallel segments never intersect.

The walk counts the heights from y₁ to y₂. By Approach 1, these are exactly the segments that cross. Each vertical segment asks once, so each pair is counted once.

#### Dry run

Example 2. The picture above shows the states of the set. This table shows the walks:

| x | Walk | Stops because | Points so far |
|---|---|---|---|
| 3 | 2 | the next height 5 is above 4 | 1 |
| 5 | 2, 3, 5 | no height is left | 4 |
| 8 | 5 | no height is left | 5 |

#### Java code

```java title="Approach 2: sweep with a sorted set (only for small numbers of points)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.Arrays;
import java.util.TreeSet;

public class Main {
    static final int OPEN = 0, ASK = 1, CLOSE = 2;                  // order at the same x

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = next(in);
        int[] low = new int[n], high = new int[n];                  // the y range of each line
        long[] events = new long[2 * n];
        int size = 0;
        for (int i = 0; i < n; i++) {
            int x1 = next(in);
            low[i] = next(in);
            int x2 = next(in);
            high[i] = next(in);
            if (x1 == x2) {
                events[size++] = event(x1, ASK, i);
            } else {
                events[size++] = event(x1, OPEN, i);
                events[size++] = event(x2, CLOSE, i);
            }
        }
        Arrays.sort(events, 0, size);

        TreeSet<Integer> open = new TreeSet<>();                    // heights of the open horizontal lines
        long points = 0;
        for (int e = 0; e < size; e++) {
            int line = (int) (events[e] & 0x1FFFF), type = (int) ((events[e] >> 17) % 3);
            if (type == OPEN) open.add(low[line]);
            else if (type == CLOSE) open.remove(low[line]);
            else points += walk(open, low[line], high[line]);
        }
        System.out.println(points);
    }

    /** Counts the open lines with a height from a to b, one by one. */
    static int walk(TreeSet<Integer> open, int a, int b) {
        int count = 0;
        Integer y = open.ceiling(a);                                // the lowest open line from a on
        while (y != null && y <= b) {
            count++;
            y = open.higher(y);
        }
        return count;
    }

    /** One number that sorts by x, then by type. The lowest 17 bits hold the line. */
    static long event(int x, int type, int line) {
        return ((x + 1_000_000L) * 3 + type) << 17 | line;
    }

    static int next(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

Packing the event into a `long` avoids objects and comparators. The shift by 1,000,000 makes x non-negative, so that `% 3` gives the type back. 17 bits are enough for the number of the segment, since 2^17 = 131,072.

#### Time complexity

**O(n log n + K · log n)** in the worst case, where K is the number of points. Sorting up to 2n events and changing the set costs O(n log n). Each step of a walk calls `higher`, which goes down the tree from the root.

If there are few points, this is fast. But K can be 2.5 · 10^9. For the full grid, my laptop needed 164 seconds in one run, much more than Approach 1 with its 6 seconds. A step in a tree is far more expensive than four comparisons.

#### Space complexity

**O(n)** for the events and the set.

#### The bridge to the next approach

> "The sweep is right, but I pay for every single point. The walk visits heights although I only want their number. Counting a range with changes in between is a known job. I put one counter on each height: 1 if a segment is open there. Then I need 'change one counter' and 'sum of a range of counters'. A Fenwick tree does both in log time."

### Approach 3: Sweep with a Fenwick tree over the heights (recommended)

#### What I say out loud

> "I keep the same events. Instead of the set I use a Fenwick tree with one counter per height. Opening adds one, closing subtracts one. A vertical segment asks for the number of open heights up to y₂, minus the number up to y₁ − 1."

#### Intuition

A **Fenwick tree** stores an array of counters in such a way that changing one counter and adding up the first i counters both take at most about log₂ of the size steps. Each entry holds the sum of one block of counters. [[cses-dynamic-range-sum-queries|Dynamic Range Sum Queries]] builds it from zero, and there is a [[a12-fenwick|lesson about it]]. Here you can use it as a black box with two methods, `add` and `upTo`.

The counters at the moment x = 5 of Example 2:

```text
height                 0    1    2    3    4    5    6    7
open segments          0    0    1    1    0    1    0    0
                           [  ask for the heights 1..6   ]
upTo(6)                     1 + 1 + 1          = 3
upTo(0)                                        = 0
points at x = 5                                  3 - 0 = 3
```

Notice that the answer 3 comes from one subtraction. With 50,000 open segments, it would be the same amount of work.

```mermaid title="What one event does"
flowchart TD
  E["next event in the order of x"] --> T{"type?"}
  T -->|open| O["add +1 at the height y"]
  T -->|ask| A["points += upTo(y2) - upTo(y1 - 1)"]
  T -->|close| C["add -1 at the height y"]
  O --> N["next event"]
  A --> N
  C --> N
```

Only "ask" changes the answer. The other two keep the counters right.

#### Algorithm

1. Create and sort the events as in Approach 2.
2. Create a Fenwick tree with 2,000,001 counters. The height y has the index y + 1,000,001, so that the smallest index is 1.
3. Open: `add(y, 1)`. Close: `add(y, -1)`.
4. Ask: add `upTo(y2) - upTo(y1 - 1)` to a `long`.

#### Why it is correct

**Invariant:** when an "ask" at x is handled, the counter of each height is the number of horizontal segments at this height with x₁ ≤ x ≤ x₂. The reason is the same as in Approach 2: everything that starts up to x was added before, and only what ended before x was taken out.

The number of open heights from y₁ to y₂ is the number up to y₂ without those below y₁. Heights are whole numbers, so "below y₁" means "up to y₁ − 1". So each "ask" adds the number of horizontal segments that cross this vertical one. Summed over all vertical segments, that's the number of pairs, and so the number of points.

**In 20 seconds:** "I sweep from left to right. At each x my tree knows which heights are open. A vertical segment crosses exactly the open heights between its ends, and the tree counts them with two sums. Each point belongs to one vertical and one horizontal segment, so nothing is counted twice."

#### Dry run

Example 2. The columns "upTo" show the two sums that the program computed.

| x | Event | upTo(y₂) | upTo(y₁ − 1) | Points | Why |
|---|---|---|---|---|---|
| 1 | open height 2 | | | 0 | +1 at 2 |
| 2 | open height 5 | | | 0 | +1 at 5 |
| 3 | ask 1–4 | 1 | 0 | 1 | only height 2 is up to 4 |
| 4 | open height 3 | | | 1 | +1 at 3 |
| 5 | ask 1–6 | 3 | 0 | 4 | 2, 3 and 5 are open |
| 6 | close height 3 | | | 4 | −1 at 3 |
| 7 | close height 2 | | | 4 | −1 at 2 |
| 8 | ask 1–6 | 1 | 0 | 5 | only 5 is still open |
| 9 | close height 5 | | | 5 | the tree is empty again |

#### Java code

```java title="Approach 3: sweep with a Fenwick tree (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.Arrays;

public class Main {
    static final int OPEN = 0, ASK = 1, CLOSE = 2;                  // order at the same x
    static final int SHIFT = 1_000_001;                             // y = -1,000,000 gets the index 1

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = next(in);
        int[] low = new int[n], high = new int[n];                  // the y range of each line
        long[] events = new long[2 * n];
        int size = 0;
        for (int i = 0; i < n; i++) {
            int x1 = next(in);
            low[i] = next(in);
            int x2 = next(in);
            high[i] = next(in);
            if (x1 == x2) {
                events[size++] = event(x1, ASK, i);
            } else {
                events[size++] = event(x1, OPEN, i);
                events[size++] = event(x2, CLOSE, i);
            }
        }
        Arrays.sort(events, 0, size);

        int[] tree = new int[2 * SHIFT];                            // Fenwick tree: open lines per height
        long points = 0;
        for (int e = 0; e < size; e++) {
            int line = (int) (events[e] & 0x1FFFF), type = (int) ((events[e] >> 17) % 3);
            if (type == OPEN) add(tree, low[line], 1);
            else if (type == CLOSE) add(tree, low[line], -1);
            else points += upTo(tree, high[line]) - upTo(tree, low[line] - 1);
        }
        System.out.println(points);
    }

    static void add(int[] tree, int y, int change) {
        for (int i = y + SHIFT; i < tree.length; i += i & -i) tree[i] += change;
    }

    /** How many open lines have a height of at most y. */
    static int upTo(int[] tree, int y) {
        int sum = 0;
        for (int i = y + SHIFT; i > 0; i -= i & -i) sum += tree[i];
        return sum;
    }

    /** One number that sorts by x, then by type. The lowest 17 bits hold the line. */
    static long event(int x, int type, int line) {
        return ((x + 1_000_000L) * 3 + type) << 17 | line;
    }

    static int next(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n log n + n log C)**, where C = 2,000,001 is the number of heights. There are at most 2n = 200,000 events. Sorting them takes about 200,000 · 18 comparisons. Each event walks through the tree once or twice, with at most 21 steps each, because C is smaller than 2^21. That's a few million steps in total, whatever the number of points is. The full grid with 2.5 billion points took 0.4 seconds on my laptop, including the start of Java.

#### Space complexity

**O(n + C)**: up to 200,000 events and 2,000,002 `int` values, which is 8 MB.

#### The bridge to an alternative

> "If I forget how the Fenwick tree works, I can still count quickly. I have at most 100,000 changes and 100,000 questions, so a question may cost a thousand steps. Blocks of counters with a sum per block are enough."

### Alternative: Blocks of counters instead of a tree

#### What I say out loud

> "I keep one counter per height, and also one sum per block of 1,024 heights. Opening changes one counter and one block. For a question, I take whole blocks at once and read single counters only at the two ends."

#### Intuition

This is called **square root decomposition**: cut the array into blocks of about the square root of its length. With 2,000,001 heights and blocks of 1,024, there are 1,954 blocks.

Here is Example 2 at x = 5, drawn with small blocks of 3 heights:

```text
height      0   1   2 | 3   4   5 | 6   7   8
counter     0   0   1 | 1   0   1 | 0   0   0
block sum       1     |     2     |     0

ask 1..6        0 + 1 +     2     + 0            = 3
             1 and 2     block 1    6
```

The heights 3 to 5 cost one step together.

#### Algorithm

1. Use the same events as before.
2. Open and close: change `at[y]` and `block[y / 1024]` by +1 or −1.
3. Ask: start at y₁. If a whole block begins here and ends at or before y₂, add its sum and jump behind it. Otherwise add one counter and go one step.

#### Why it is correct

Both arrays change together, so each block sum is always the sum of its counters. The walk covers each height from y₁ to y₂ exactly once, either alone or as a part of a whole block. The rest is as in Approach 3.

#### Dry run

Example 2. I ran a copy of the program with blocks of 3 heights and heights from 0 to 8.

| x | Event | Parts that are added | Block sums after | Points |
|---|---|---|---|---|
| 1 | open height 2 | | 1, 0, 0 | 0 |
| 2 | open height 5 | | 1, 1, 0 | 0 |
| 3 | ask 1–4 | heights 1, 2, 3, 4: 0 + 1 + 0 + 0 | 1, 1, 0 | 1 |
| 4 | open height 3 | | 1, 2, 0 | 1 |
| 5 | ask 1–6 | heights 1, 2: 0 + 1; block 1: 2; height 6: 0 | 1, 2, 0 | 4 |
| 6 | close height 3 | | 1, 1, 0 | 4 |
| 7 | close height 2 | | 0, 1, 0 | 4 |
| 8 | ask 1–6 | heights 1, 2: 0 + 0; block 1: 1; height 6: 0 | 0, 1, 0 | 5 |
| 9 | close height 5 | | 0, 0, 0 | 5 |

#### Java code

```java title="Alternative: sweep with blocks of counters"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.Arrays;

public class Main {
    static final int OPEN = 0, ASK = 1, CLOSE = 2;                  // order at the same x
    static final int SHIFT = 1_000_000, BLOCK = 1024;

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = next(in);
        int[] low = new int[n], high = new int[n];                  // the y range of each line
        long[] events = new long[2 * n];
        int size = 0;
        for (int i = 0; i < n; i++) {
            int x1 = next(in);
            low[i] = next(in);
            int x2 = next(in);
            high[i] = next(in);
            if (x1 == x2) {
                events[size++] = event(x1, ASK, i);
            } else {
                events[size++] = event(x1, OPEN, i);
                events[size++] = event(x2, CLOSE, i);
            }
        }
        Arrays.sort(events, 0, size);

        int[] at = new int[2 * SHIFT + 1];                          // open lines per height
        int[] block = new int[at.length / BLOCK + 1];               // open lines per block of 1,024 heights
        long points = 0;
        for (int e = 0; e < size; e++) {
            int line = (int) (events[e] & 0x1FFFF), type = (int) ((events[e] >> 17) % 3);
            int a = low[line] + SHIFT, b = high[line] + SHIFT;
            if (type == ASK) {
                points += count(at, block, a, b);
            } else {
                int change = type == OPEN ? 1 : -1;
                at[a] += change;
                block[a / BLOCK] += change;
            }
        }
        System.out.println(points);
    }

    /** Adds up the counters from a to b. Whole blocks cost one step. */
    static int count(int[] at, int[] block, int a, int b) {
        int sum = 0, i = a;
        while (i <= b) {
            if (i % BLOCK == 0 && i + BLOCK - 1 <= b) {
                sum += block[i / BLOCK];
                i += BLOCK;
            } else {
                sum += at[i];
                i++;
            }
        }
        return sum;
    }

    /** One number that sorts by x, then by type. The lowest 17 bits hold the line. */
    static long event(int x, int type, int line) {
        return ((x + 1_000_000L) * 3 + type) << 17 | line;
    }

    static int next(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n log n + n · √C)**. A question reads at most 2 · 1,023 single counters and 1,953 blocks, together about 4,000 steps. With 100,000 vertical segments that would be 4 · 10^8 steps at most. The grid with 50,000 questions took 0.5 seconds on my laptop.

#### Space complexity

**O(n + C)**: 8 MB for the counters, and very little for the blocks.

## 5. Comparison table

n = number of segments, h and v = number of horizontal and vertical ones, K = number of points (up to 2.5 · 10^9), C = number of possible heights (2,000,001). No approach depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Test every pair | O(n + h · n) | O(n²) | O(n) |
| 2. Sweep with a sorted set | O((n + K) log n) | O(n² log n) | O(n) |
| 3. Sweep with a Fenwick tree | O(n log n + n log C) | O(n log n + n log C) | O(n + C) |
| Alternative: blocks | O(n log n + n√C) | O(n log n + n√C) | O(n + C) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Test every pair | Four comparisons, no idea needed | 2.5 billion tests | For a few thousand segments, and to test the fast program |
| 2. Sweep with a sorted set | Can also print the points | Pays for each point | If the points themselves are wanted, or if there are few |
| 3. Sweep with a Fenwick tree | Time doesn't depend on the number of points | Needs the tree and the shift of the indices | The answer in an interview |
| Alternative: blocks | No tree, only two arrays | About 4,000 steps for a long question | If you don't remember the Fenwick tree |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. Develop it in two steps. First the sweep, which turns the plane into a changing list of heights. Then the tree, which counts without walking.

**Is it optimal?** Any correct program must read all n segments in the worst case, which is Ω(n). The sort and the tree add a logarithm. For n = 10^5, a faster method would save nothing that you can notice.

**When another one is better in practice:** if somebody wants the list of all points, Approach 2 is right. The output is then as large as the work.

**Where to stop:** after Approach 3. Compressing the heights to ranks would save memory if coordinates went up to 10^9. Here it only adds code.

## 7. Interview script: code it and test it

### What I say while coding

> "I read one segment at a time. If x₁ equals x₂ it's vertical and gives one event. Otherwise it gives two."

> "I pack an event into one number. First x, shifted so that it isn't negative. Then the type 0, 1 or 2. Then the index of the segment. Then a normal sort does everything."

> "I sort only the part of the array that I filled. The rest is zeros, and a zero would look like an event."

> "The tree starts at index 1, so I add 1,000,001 to every height. For y₁ = −1,000,000, the sum up to y₁ − 1 is index 0, and that gives 0."

> "The answer is a `long`, because it can reach 2.5 billion."

### Testing out loud

**A normal case, Example 1:** height 3 opens at x = 2. At x = 3 the program asks 1–5 and gets 1 − 0. At x = 6 it asks 2–6 and gets 1 − 0. At x = 7 the height closes. It prints `2`. Correct.

**One segment, `4 4 9 4`:** it opens and closes, and nobody asks. It prints `0`. Correct.

**Only horizontal, `1 1 5 1`, `1 2 5 2`, `1 3 5 3`:** three times open, three times close, no question. It prints `0`. Correct.

**Only vertical, `1 1 1 5`, `2 1 2 5`:** two questions to an empty tree, both 0 − 0. It prints `0`. Correct.

**Missing on both sides, `0 0 0 5`, `1 2 4 2`, `5 0 5 5`:** the question at x = 0 comes before the opening at 1, the one at x = 5 after the closing at 4. Both give 0 − 0. It prints `0`. Correct.

**Same height with a gap, `1 2 3 2`, `5 2 8 2`, `6 1 6 3`:** height 2 opens at 1, closes at 3 and opens again at 5. The question at x = 6 gives 1 − 0. It prints `1`. Correct.

**Two vertical segments at the same x, `0 2 4 2`, `2 0 2 3`, `2 4 2 6`:** the first question gives 1 − 0. The second one is 1 − 1 = 0, since height 2 is below 4. It prints `1`. Correct.

**The limits, `-1000000 0 1000000 0` and `0 -1000000 0 1000000`:** the question asks for the sum up to −1,000,001, which is index 0. It gives 1 − 0. It prints `1`. Correct.

**A large answer:** 50,000 horizontal and 50,000 vertical segments that all cross. It prints `2500000000`. Correct.

**Official tests:** all programs pass the 3 CSES tests that are stored with this site. They have at most 50 segments. So I also compared the programs with a drawing on a grid for 1,500 random inputs, and with large inputs whose answer follows from a formula. Approaches 1 and 2 only ran the large inputs that they can finish.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 4 min | Points against pairs, no touching, size of the answer |
| Every pair | 3 min | The four comparisons, 2.5 billion pairs |
| The sweep | 8 min | Three kinds of events, what the list holds |
| The tree | 5 min | Counting instead of walking, range as a difference |
| Code | 12 min | Reading, packing the events, `add` and `upTo` |
| Test | 5 min | Example 2, negative coordinates |
| Challenges and follow-ups | 7 min | Ties, larger coordinates, printing the points |
| Reserve | 1 min | |

**Where the time should go:** into the sentence "at each moment I know which horizontal segments are open". Once this is said, the rest follows.

**If you get stuck:**

1. Draw Example 2 and move your pen from left to right. Say aloud what changes at each x.
2. Think of one vertical segment only. Which horizontal ones matter to it?
3. If you can't recall the Fenwick tree, write the plan with two methods "change one counter" and "sum of a range". Then fill them with loops, or with blocks.

## 9. Interviewer challenges

### About the sweep

#### What if an opening, a question and a closing have the same x?

**What they are testing:** whether you think about ties without being asked.

**How to reason:** at the same x, would the pair have to be counted? What do the guarantees say about it?

**What I say:** "If a horizontal segment starts at the x of a vertical one and its height is inside the range, then its end point lies on the vertical one. The statement forbids that. So at the same x, the heights that open or close are outside of the asked range, and the order doesn't matter. I still sort open, ask, close. Then touching segments would count, and the program also works for closed segments without this guarantee."

**Nuance:** I turned the order around, and Examples 1 and 2 still gave 2 and 5. If touching were allowed, several segments could meet in one point, and pairs would no longer be the same as points. Then changing the order alone would not be enough.

#### Why do you sweep over x and count over y? Could you do it the other way round?

**What they are testing:** whether you see the symmetry of the problem.

**How to reason:** swap x and y in the whole input. Does anything in the problem change?

**What I say:** "Yes, that works. If I swap the coordinates, horizontal and vertical change their roles, and the answer stays the same. It could save something: a horizontal segment gives two events and a vertical one gives one. With many more horizontal than vertical segments, the other direction has fewer events. For n = 10^5 I wouldn't bother."

**Nuance:** in both directions, the number of events is at most 2n.

### About the tree

#### Why not call size() on a part of the TreeSet?

**What they are testing:** whether you know the cost of a library call.

**How to reason:** does a `TreeSet` know how many elements lie between two values?

**What I say:** "`open.subSet(a, true, b, true).size()` gives the right number. But the nodes of Java's `TreeSet` don't store how many elements are below them. In the source of Java 17, the size of such a part is found by walking through it. So it's Approach 2 in one line, with the same worst case."

**Nuance:** a balanced tree whose nodes store the size of their subtree could count in O(log n). Java's library doesn't have one. The Fenwick tree is the shorter way to it.

#### What changes if the coordinates go up to 10^9?

**What they are testing:** whether you can remove the dependency on the range.

**How to reason:** which heights are ever changed? Only those of the horizontal segments.

**What I say:** "One counter per height would need 8 GB. So I sort the heights of the horizontal segments and use the rank instead. There are at most 10^5 ranks. For a question, I find by binary search how many known heights are at most y₂ and how many are below y₁. The sweep stays the same."

**Nuance:** [[cses-salary-queries|Salary Queries]] explains this step in detail. The packed event still fits: 2 · 10^9 · 3 · 2^17 is about 8 · 10^14.

## 10. Follow-up questions the interviewer might ask

**"Print all points, not only their number."**
Use Approach 2, and print each height of the walk together with the current x. O((n + K) log n) time for K points, O(n) space besides the output. No method can be faster than the output itself, which has K lines.

**"For each vertical segment, print how many horizontal ones it crosses."**
Store the result of each question at the index of the segment, and print them in the order of the input. O(n log n + n log C) time, O(n + C) space.

**"The segments are arbitrary, not parallel to the axes. Is there any intersection?"**
Sweep over x again, but keep the segments ordered by their height at the current x. Whenever two segments become neighbours in this order, test them with the check from [[cses-line-segment-intersection|Line Segment Intersection]]. This is the Shamos–Hoey algorithm. O(n log n) time, O(n) space.

**"Given points and rectangles, count the points in each rectangle."**
Sweep over x and add each point at its height. A rectangle asks twice: once before its left side, once at its right side. The difference is its answer. O((n + q) log(n + q)) time and O(n + q) space with ranks.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Believing that the sweep alone makes it fast.** It skips useless pairs. But if all pairs cross, a walk over the open heights still costs one step per point.
- **Treating both directions in the same way.** A vertical segment has no "open" time. It exists at one single x and gives one event.
- **Looking for touching cases that don't exist.** The two promises in the statement remove them. Read them before you write special cases.

### Implementation mistakes

> [!MISTAKE] Counting in an int
> For 50,000 horizontal and 50,000 vertical segments that all cross, the program prints `-1794967296` instead of `2500000000` (verified). Small tests never show it.

- **Sorting the whole event array.** Vertical segments use only one of their two places, so the rest is filled with zeros. They come to the front of the sorted array and push real events out. Example 2 prints `10` instead of `5`, and Example 1 prints `3` instead of `2` (verified).
- **Forgetting the shift of x.** For negative numbers, `%` in Java gives a negative or wrong type. The input `-5 -3 -1 -3` and `-3 -5 -3 -1` prints `2` instead of `1` (verified). Both examples of this page are still right, because they have no negative x.
- **Forgetting the shift of y.** The height 0 would get the index 0. There, `i & -i` is 0, and the loop in `add` never ends.
- **Using 16 bits for the number of the segment.** 2^16 = 65,536 is smaller than 10^5, so large numbers would run into the type.

## 12. Pattern recognition

**The pattern:** a sweep line. One axis becomes time, and things open and close along it. For the other axis, keep a structure that answers the question at the current moment.

**Signals in the problem statement:**

- Segments or rectangles parallel to the axes.
- "How many pairs meet", with far too many pairs to test.
- An object matters only from one x to another x.
- All objects are known in advance, so you may sort them.

**Related problems in this list:**

- [[cses-dynamic-range-sum-queries|Dynamic Range Sum Queries]]: the Fenwick tree from the beginning.
- [[cses-restaurant-customers|Restaurant Customers]]: the simplest sweep, where one counter is enough.
- [[cses-area-of-rectangles|Area of Rectangles]]: the same sweep, but the structure must know the covered length.
- [[cses-robot-path|Robot Path]]: this count decides whether a path meets itself.
- [[cses-nested-ranges-count|Nested Ranges Count]]: pairs of ranges, counted with sorting and a tree.

**Takeaway:** sort by one coordinate, and the plane becomes a list that changes. Then ask which structure can answer your question about this list.

## 13. 60-second revision card

**Key insight:** a vertical segment crosses exactly the horizontal ones that are open at its x and have a height in its range. Count them with two sums, don't visit them.

**Invariant:** at each question, the tree holds one count for each horizontal segment with x₁ ≤ x ≤ x₂.

**Complexity:** O(n log n + n log C) time, O(n + C) space, with C = 2,000,001 heights.

**Code skeleton:**

```java title="Intersection Points in one sweep"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.Arrays;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = next(in);
        int size = 0;
        int[] low = new int[n], high = new int[n], tree = new int[2_000_002];
        long[] events = new long[2 * n];
        for (int i = 0; i < n; i++) {
            long x1 = next(in) + 1_000_000L;
            low[i] = next(in) + 1_000_001;                          // tree indices start at 1
            long x2 = next(in) + 1_000_000L;
            high[i] = next(in) + 1_000_001;
            if (x1 == x2) {
                events[size++] = (x1 * 3 + 1) << 17 | i;            // ask
            } else {
                events[size++] = (x1 * 3) << 17 | i;                // open
                events[size++] = (x2 * 3 + 2) << 17 | i;            // close
            }
        }
        Arrays.sort(events, 0, size);
        long points = 0;
        for (int e = 0; e < size; e++) {
            int i = (int) (events[e] & 0x1FFFF), type = (int) ((events[e] >> 17) % 3);
            if (type == 1) points += sum(tree, high[i]) - sum(tree, low[i] - 1);
            else for (int j = low[i]; j < tree.length; j += j & -j) tree[j] += 1 - type;
        }
        System.out.println(points);
    }

    static int sum(int[] tree, int i) {
        int sum = 0;
        for (; i > 0; i -= i & -i) sum += tree[i];
        return sum;
    }

    static int next(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

**Traps:** `long` for the answer. Sort only the filled part of the events. Shift x and y, because both can be negative.

**What to say in one breath:** "I sweep from left to right, keep the heights of the open horizontal segments in a Fenwick tree, and each vertical segment asks how many of them lie between its two ends."
