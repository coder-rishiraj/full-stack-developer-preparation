---
problemId: cses-area-of-rectangles
title: Area of Rectangles
source: cses
sourceUrl: https://cses.fi/problemset/task/1741
difficulty: hard
patterns: [geometry, sweep-line, segment-tree, coordinate-compression]
relatedLessons: [a12-segment-trees, a2-intervals, a2-difference-arrays, a3-binary-search, a1-recursion, a1-time-complexity]
companies: []
timeToSolve: 45
---

## 1. Problem restatement

You get n rectangles whose sides are parallel to the axes. They may overlap. Print the area of the region that is covered by at least one of them. A place that is covered twice counts only once.

**Example 1** (the CSES example)

- Input: `3`, then the rectangles `1 3 4 5`, `3 1 7 4`, `5 3 8 6` (each one as x₁ y₁ x₂ y₂)
- Output: `24`
- Why: the areas are 6, 12 and 9, together 27. The first and the second share a square of area 1, the second and the third share an area of 2. So 27 − 3 = 24.

**Example 2** (an extra example). Each place in the drawing is one unit square, with the names of the rectangles that cover it:

```text
y 6-7   .   .   .   B   B   B   B   B   .      A = 1 1 6 4
y 5-6   .   .   .   B   B   B   B   B   .      B = 4 3 9 7
y 4-5   .   .   .   B   B   B   B   B   .      C = 2 2 3 3
y 3-4   A   A   A   AB  AB  B   B   B   .      D = 7 1 10 2
y 2-3   A   AC  A   A   A   .   .   .   .
y 1-2   A   A   A   A   A   .   D   D   D
   x   1-2 2-3 3-4 4-5 5-6 6-7 7-8 8-9 9-10
```

- Input: `4`, then `1 1 6 4`, `4 3 9 7`, `2 2 3 3`, `7 1 10 2`
- Output: `36`
- Why: 36 of the squares have at least one letter. C adds nothing, because it lies inside A.

**What the problem statement guarantees**

- 1 ≤ n ≤ 10^5.
- −10^6 ≤ x₁ < x₂ ≤ 10^6 and −10^6 ≤ y₁ < y₂ ≤ 10^6. So no rectangle is empty.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. Adding up the areas is easy. The difficulty is not to count anything twice, with up to 100,000 rectangles that overlap in any way.

**How to practise**

1. Set a timer for 45 minutes and talk out loud.
2. Solve it for small coordinates with a grid that you paint.
3. Now the coordinates are large, but there are only four rectangles. Where can the picture change at all?
4. Cut the drawing of Example 2 into vertical strips. What do you need to know about one strip?
5. Test with both examples, with equal rectangles, and with one rectangle inside another.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Move a vertical line from left to right. Between two neighbouring x values at which a rectangle begins or ends, nothing changes. So the area of such a strip is its width times the covered length on the line. You only have to keep this covered length up to date.

> [!HINT] Hint 2: the kind of tool you need
> The line is cut into pieces by all y values that occur. A rectangle adds 1 to a range of pieces when it begins, and takes this 1 away when it ends. You need the total length of the pieces whose number is above 0. Which structure changes a range quickly and always knows a value for the whole line?

> [!HINT] Hint 3: almost the whole plan
> Use a segment tree over the pieces. Each node stores two numbers: how many rectangles were put exactly on this node, and how much of its range is covered by rectangles stored at this node or below. If the count is above 0, the covered length is the full length of the node. Otherwise it is the sum of the two children. The end of a rectangle visits the same nodes as its beginning, so nothing has to be pushed down. The answer is the sum of width · covered[root].

**Check yourself before revealing the walkthrough**

- [ ] Example 1 gives 24, Example 2 gives 36
- [ ] Three equal rectangles count once
- [ ] When one of two overlapping rectangles ends, the other one is still there
- [ ] I know the largest possible area and the type I need
- [ ] I can say what the two numbers in a node mean

## 3. Interview script: understand the problem (≈4 min)

**Me:** I need the area of the union, so places with several rectangles count once. Are the sides always parallel to the axes?

**Interviewer:** Yes. The input gives two opposite corners, the lower left and the upper right one.

**Me:** May rectangles be equal, or one inside another?

**Interviewer:** Yes, anything is possible.

**Me:** The whole area is at most 2,000,000 · 2,000,000 = 4 · 10^12, so I need a `long`. And painting unit squares is impossible for large coordinates.

**Interviewer:** Could you subtract the overlaps, as in the first example?

**Me:** For three rectangles, yes. In general I'd have to add and subtract the common area of every group of rectangles, and there are 2^n groups. That doesn't work. I'd rather cut the picture into strips. Let me try Example 2 with the strip from x = 4 to x = 6:

```text
rectangles in this strip      A covers y 1 to 4,  B covers y 3 to 7
covered on the line           y 1 to 7: length 6     (not 3 + 4 = 7)
area of the strip             width 2 * length 6 = 12
```

**Interviewer:** And in the whole strip the picture is the same?

**Me:** Yes, because no rectangle begins or ends between 4 and 6.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| n ≤ 10^5 | At most 200,000 places where a rectangle begins or ends. Each of them may cost some hundred steps, but not n steps. |
| Coordinates from −10^6 to 10^6 | The area can be 4 · 10^12, which needs `long`. A grid of unit squares is too large. |
| x₁ < x₂ and y₁ < y₂ | Each rectangle begins before it ends, and it covers at least one piece of the line. |
| Time limit 1 s | 400,001 numbers must be read quickly. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Sides are parallel to the axes | A rectangle covers one fixed range of the line, from its beginning to its end. |
| Equal and nested rectangles are allowed | A yes/no mark per place is not enough. I need a count, so that the end of one rectangle doesn't erase the other. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| Rectangles that only touch at a side or a corner need no special care | A side has no area, so it doesn't matter to whom it belongs. |
| The rectangles come in any order | Nothing is said about sorting. |

### Edge cases I will keep in mind

- One rectangle.
- Equal rectangles.
- One rectangle inside another.
- Rectangles that touch at a side or a corner, and rectangles with a gap between them.
- A hole in the middle.
- The largest rectangle, with an area of 4 · 10^12.

## 4. Think out loud: from first idea to best solution

> "Painting unit squares depends on the coordinates. Only the coordinates that occur matter, so I can paint larger fields, but there are up to (2n)² of them. A sweep needs only one column at a time. Then I change a range of counters per event and need the covered length. That's a job for a segment tree. It should store the count at the large nodes, so that I don't touch every piece."

### Approach 1: Paint unit squares (only for small coordinates)

#### What I say out loud

> "I take a grid with one cell per unit square. For each rectangle I paint its cells. If a cell was still empty, I add 1 to the area."

#### Intuition

All corners have whole coordinates. So every unit square is either completely covered or completely free. The area is the number of covered squares, and painting a square twice changes nothing.

#### Algorithm

1. Find the smallest and the largest x and y of all rectangles.
2. Create a `boolean` grid for this area.
3. For each rectangle, go through its cells from x₁ to x₂ − 1 and from y₁ to y₂ − 1. Paint each empty one and count it.

#### Why it is correct

A cell is counted at the moment when it is painted for the first time. So each covered cell counts once, no matter how many rectangles contain it. A cell that no rectangle contains is never painted.

#### Dry run

Example 2.

| Rectangle | Its cells | Already painted | New | Area |
|---|---|---|---|---|
| A = 1 1 6 4 | 15 | 0 | 15 | 15 |
| B = 4 3 9 7 | 20 | 2 | 18 | 33 |
| C = 2 2 3 3 | 1 | 1 | 0 | 33 |
| D = 7 1 10 2 | 3 | 0 | 3 | 36 |

#### Java code

```java title="Approach 1: paint unit squares (only for small coordinates)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = next(in);
        int[][] r = new int[n][4];                                  // x1, y1, x2, y2
        for (int[] one : r) {
            for (int c = 0; c < 4; c++) one[c] = next(in);
        }
        int left = r[0][0], bottom = r[0][1], right = r[0][2], top = r[0][3];
        for (int[] one : r) {
            left = Math.min(left, one[0]);
            bottom = Math.min(bottom, one[1]);
            right = Math.max(right, one[2]);
            top = Math.max(top, one[3]);
        }
        System.out.println(paint(r, new boolean[right - left][top - bottom], left, bottom));
    }

    /** Paints every unit square of every rectangle, and counts the squares that were still empty. */
    static long paint(int[][] r, boolean[][] painted, int left, int bottom) {
        long area = 0;
        for (int[] one : r) {
            for (int x = one[0]; x < one[2]; x++) {
                for (int y = one[1]; y < one[3]; y++) {
                    if (!painted[x - left][y - bottom]) {
                        painted[x - left][y - bottom] = true;
                        area++;
                    }
                }
            }
        }
        return area;
    }

    static int next(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(W · H + sum of all rectangle areas)**, where W and H are the width and the height of the whole picture. In the worst case that's O(n · W · H): 10^5 rectangles with 4 · 10^12 cells each. This is hopeless for large coordinates.

#### Space complexity

**O(W · H)**: up to 4 · 10^12 cells.

#### The bridge to the next approach

> "The rectangle from −10^6 to 10^6 costs 4 · 10^12 steps, although it is one simple object. The work depends on the size of the numbers, not on the number of rectangles. But the picture can only change at the coordinates that occur. Between two neighbouring ones, all unit squares look the same. So I treat them as one field."

### Approach 2: Paint fields between the coordinates that occur (too slow)

#### What I say out loud

> "I collect all x values and sort them, and the same for y. They cut the plane into at most (2n − 1)² fields. Each field is completely covered or completely free. I paint fields instead of unit squares, and add the real area of each field."

#### Intuition

Example 2 has the x values 1, 2, 3, 4, 6, 7, 9, 10 and the y values 1, 2, 3, 4, 7:

```text
y 4-7   .    .    .    B     B    B     .        height 3
y 3-4   A    A    A    AB    B    B     .        height 1
y 2-3   A    AC   A    A     .    .     .        height 1
y 1-2   A    A    A    A     .    D     D        height 1
   x   1-2  2-3  3-4  4-6   6-7  7-9  9-10
width   1    1    1    2     1    2     1
```

The drawing has 28 fields instead of 54 unit squares. If all coordinates were a thousand times larger, there would still be 28. Replacing coordinates by their place in the sorted list is called **coordinate compression**.

#### Algorithm

1. Sort all x values and remove repetitions. Do the same for all y values.
2. For each rectangle, find the places of its four coordinates by binary search.
3. Paint its fields. For each new one, add width · height.

#### Why it is correct

No side of any rectangle runs through the inside of a field, because all sides lie on the cutting lines. So a rectangle contains a field completely or not at all. The rest is as in Approach 1, with fields instead of squares.

#### Dry run

Example 2. Columns and rows are counted from 0.

| Rectangle | Columns | Rows | New fields and their areas | Area |
|---|---|---|---|---|
| A = 1 1 6 4 | 0–3 | 0–2 | 9 fields with 1, and 3 fields with 2 | 15 |
| B = 4 3 9 7 | 3–5 | 2–3 | 6 + 1 + 3 + 2 + 6 | 33 |
| C = 2 2 3 3 | 1 | 1 | none | 33 |
| D = 7 1 10 2 | 5–6 | 0 | 2 + 1 | 36 |

#### Java code

```java title="Approach 2: paint compressed fields (only for small numbers of rectangles)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.Arrays;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = next(in);
        int[][] r = new int[n][4];                                  // x1, y1, x2, y2
        for (int[] one : r) {
            for (int c = 0; c < 4; c++) one[c] = next(in);
        }
        int[] xs = new int[2 * n], ys = new int[2 * n];
        for (int i = 0; i < n; i++) {
            xs[2 * i] = r[i][0];
            xs[2 * i + 1] = r[i][2];
            ys[2 * i] = r[i][1];
            ys[2 * i + 1] = r[i][3];
        }
        System.out.println(paintFields(r, distinct(xs), distinct(ys)));
    }

    /** Field (i, j) goes from xs[i] to xs[i + 1] and from ys[j] to ys[j + 1]. */
    static long paintFields(int[][] r, int[] xs, int[] ys) {
        boolean[][] painted = new boolean[xs.length][ys.length];
        long area = 0;
        for (int[] one : r) {
            int fromX = Arrays.binarySearch(xs, one[0]), toX = Arrays.binarySearch(xs, one[2]);
            int fromY = Arrays.binarySearch(ys, one[1]), toY = Arrays.binarySearch(ys, one[3]);
            for (int i = fromX; i < toX; i++) {
                for (int j = fromY; j < toY; j++) {
                    if (!painted[i][j]) {
                        painted[i][j] = true;
                        area += (long) (xs[i + 1] - xs[i]) * (ys[j + 1] - ys[j]);
                    }
                }
            }
        }
        return area;
    }

    /** Sorts the values and removes repetitions. */
    static int[] distinct(int[] values) {
        Arrays.sort(values);
        int size = 0;
        for (int v : values) {
            if (size == 0 || values[size - 1] != v) values[size++] = v;
        }
        return Arrays.copyOf(values, size);
    }

    static int next(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

The product of width and height needs the cast to `long`: 2,000,000 · 2,000,000 doesn't fit into an `int`.

#### Time complexity

**O(n³)** in the worst case: n rectangles with up to (2n − 1)² fields each. Counting with a two-dimensional difference array would bring it down to O(n²), but not further, because there are that many fields.

#### Space complexity

**O(n²)**: for n = 10^5 there can be 4 · 10^10 fields. That's 40 GB with one byte each.

#### The bridge to the next approach

> "The memory alone rules it out. But I never need the whole table at once. When I go from left to right, I need only one column of fields: which pieces of the line are covered now? From one column to the next, only the rectangles change that begin or end there."

### Approach 3: Sweep, with one counter per piece (too slow in the worst case)

#### What I say out loud

> "I move a vertical line from left to right, a **sweep line**. The y values cut it into pieces. For each piece I store how many rectangles are over it now. The covered length is the total length of the pieces with a count above 0. Before each change, I add the strip that I passed: width times covered length."

#### Intuition

There are two events per rectangle: it opens at x₁ and closes at x₂. [[cses-intersection-points|Intersection Points]] introduces this kind of sweep.

Why a counter and not a yes/no mark? Look at the piece from 3 to 4 in Example 2. Both A and B cover it. When A closes, B is still there. A counter goes from 2 to 1, and the piece stays covered.

```text
           counters of the pieces        covered     strip before
  x       1-2   2-3   3-4   4-7          length      the event
  4        1     1     2     1             6         (4-3) * 3 = 3
  6        0     0     1     1             4         (6-4) * 6 = 12
```

The first line shows the state after B has opened, the second one after A has closed.

#### Algorithm

1. Sort all y values without repetitions. Piece p goes from `ys[p]` to `ys[p + 1]`.
2. Make the events and sort them by x.
3. At each event, first add (x − last x) · covered to the area.
4. Then change the counters of the rectangle's pieces by +1 or −1. If a counter goes from 0 to 1, add the length of the piece to `covered`. If it goes from 1 to 0, subtract it.

#### Why it is correct

After the events up to some x, the counter of a piece is the number of rectangles that have opened and not yet closed there. `covered` changes exactly when a counter leaves 0 or comes back to 0, so it is always the total length of the covered pieces.

Between two neighbouring events, the line looks the same everywhere. So the covered area of this strip is width · covered. The strips cover the whole picture without overlapping.

Several events with the same x are no problem. The strips between them have width 0 and add nothing. For the same reason, their order doesn't matter.

#### Dry run

Example 2. The counters belong to the pieces 1–2, 2–3, 3–4 and 4–7.

| x | Event | Strip before it | Area | Counters after | Covered after |
|---|---|---|---|---|---|
| 1 | A opens | 0 | 0 | 1, 1, 1, 0 | 3 |
| 2 | C opens | 1 · 3 | 3 | 1, 2, 1, 0 | 3 |
| 3 | C closes | 1 · 3 | 6 | 1, 1, 1, 0 | 3 |
| 4 | B opens | 1 · 3 | 9 | 1, 1, 2, 1 | 6 |
| 6 | A closes | 2 · 6 | 21 | 0, 0, 1, 1 | 4 |
| 7 | D opens | 1 · 4 | 25 | 1, 0, 1, 1 | 5 |
| 9 | B closes | 2 · 5 | 35 | 1, 0, 0, 0 | 1 |
| 10 | D closes | 1 · 1 | 36 | 0, 0, 0, 0 | 0 |

#### Java code

```java title="Approach 3: sweep with one counter per piece (only for small numbers of rectangles)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.Arrays;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = next(in);
        int[][] r = new int[n][4];                                  // x1, y1, x2, y2
        for (int[] one : r) {
            for (int c = 0; c < 4; c++) one[c] = next(in);
        }
        int[] ys = new int[2 * n];
        long[] events = new long[2 * n];
        for (int i = 0; i < n; i++) {
            ys[2 * i] = r[i][1];
            ys[2 * i + 1] = r[i][3];
            events[2 * i] = (r[i][0] + 1_000_000L) << 18 | 2 * i;           // even: rectangle i opens
            events[2 * i + 1] = (r[i][2] + 1_000_000L) << 18 | 2 * i + 1;   // odd: it closes
        }
        ys = distinct(ys);
        Arrays.sort(events);

        int[] count = new int[ys.length];                           // open rectangles over each piece
        long area = 0;
        int covered = 0, lastX = 0;                                 // covered length on the sweep line
        for (long event : events) {
            int x = (int) (event >> 18) - 1_000_000, id = (int) (event & 0x3FFFF);
            area += (long) (x - lastX) * covered;                   // the strip up to this event
            lastX = x;
            int from = Arrays.binarySearch(ys, r[id / 2][1]), to = Arrays.binarySearch(ys, r[id / 2][3]);
            covered += changePieces(count, ys, from, to, id % 2 == 0 ? 1 : -1);
        }
        System.out.println(area);
    }

    /** Changes the counters of the pieces from..to-1. Returns the change of the covered length. */
    static int changePieces(int[] count, int[] ys, int from, int to, int change) {
        int difference = 0;
        for (int p = from; p < to; p++) {
            if (change == 1 && count[p] == 0) difference += ys[p + 1] - ys[p];
            count[p] += change;
            if (change == -1 && count[p] == 0) difference -= ys[p + 1] - ys[p];
        }
        return difference;
    }

    /** Sorts the values and removes repetitions. */
    static int[] distinct(int[] values) {
        Arrays.sort(values);
        int size = 0;
        for (int v : values) {
            if (size == 0 || values[size - 1] != v) values[size++] = v;
        }
        return Arrays.copyOf(values, size);
    }

    static int next(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

An event is packed into one `long`: x, shifted so that it isn't negative, and below it 18 bits for 2i (rectangle i opens) or 2i + 1 (it closes). 18 bits are enough, since 2 · 10^5 is smaller than 2^18 = 262,144.

#### Time complexity

**O(n log n + n · m)**, where m is the number of pieces, at most 2n − 1. Example: n rectangles inside each other, each one a little smaller than the one before. From the outside, rectangle i (counted from 0) covers 2(n − i) − 1 pieces. The sum over all i is n². Opening and closing gives 2n² = 2 · 10^10 changes for n = 10^5. My laptop needed about 6 seconds for this input, measured once with JDK 17.

#### Space complexity

**O(n)** for the events, the y values and the counters.

#### The bridge to the next approach

> "The memory is fine now. The slow part is the loop over the pieces of one rectangle. If a rectangle covers a thousand neighbouring pieces, I change a thousand counters by the same amount. I'd like to write 'one more rectangle over this whole block' in one place. A segment tree has a node for every such block. And I need only one result, for the whole line. That's the value at the root."

### Approach 4: Sweep with a segment tree of covered lengths (recommended)

#### What I say out loud

> "I build a segment tree over the pieces. When a rectangle opens, I split its range into a few nodes and add 1 to the count of each of them. A node with a count above 0 is covered completely. A node with count 0 is covered as much as its two children together. The root tells me the covered length of the line. When the rectangle closes, I take the 1 away from exactly the same nodes."

#### Intuition

In a **segment tree**, every node stands for a block of neighbouring pieces. The root is the whole line, and each node is split into two halves. Any range can be put together from at most two nodes per level. [[cses-dynamic-range-minimum-queries|Dynamic Range Minimum Queries]] explains why, and [[a12-segment-trees|the lesson]] shows the recursive form that I use here.

Each node stores two numbers:

- `count`: how many open rectangles were stored **exactly at this node**.
- `covered`: how much of the node's range is covered by the rectangles stored **at this node or below it**. What is stored further up is not included.

This is Example 2 after B has opened at x = 4. Each box is one block of the line:

```mermaid title="After x = 4: A is stored at nodes 2 and 6, B at node 3"
flowchart TD
  N1["1: y 1 to 7<br>count 0, covered 2+4 = 6"] --> N2["2: y 1 to 3<br>count 1, covered 2"]
  N1 --> N3["3: y 3 to 7<br>count 1, covered 4"]
  N2 --> N4["4: y 1 to 2<br>count 0, covered 0"]
  N2 --> N5["5: y 2 to 3<br>count 0, covered 0"]
  N3 --> N6["6: y 3 to 4<br>count 1, covered 1"]
  N3 --> N7["7: y 4 to 7<br>count 0, covered 0"]
```

Look at nodes 4 and 5. They say "covered 0", although A lies over them. That's no mistake: A is stored above them, at node 2, and `covered` doesn't include what is above. Nobody asks nodes 4 and 5 directly. I only read the root, and nothing is above the root.

Now A closes at x = 6. The program takes 1 away from nodes 2 and 6:

```text
node             1        2        3        4     5     6     7
range          1..7     1..3     3..7     1..2  2..3  3..4  4..7
count            0      1 -> 0     1        0     0   1 -> 0  0
covered        6 -> 4   2 -> 0     4        0     0   1 -> 0  0
```

Node 3 keeps its count of 1, because B is stored there. So its length 4 stays covered, whatever happens below it. Node 2 has the count 0 now and asks its children, which have 0 + 0. The root gets 0 + 4 = 4.

#### Algorithm

1. Make the pieces and the events as in Approach 3.
2. `change(v, lo, hi, from, to, change)`: node v stands for the pieces lo to hi − 1.
   - If the node lies completely inside the range, change its count and don't go deeper.
   - Otherwise go into each child that has a part of the range.
   - On the way back, compute `covered[v]` again: the full length if the count is above 0; otherwise 0 for a single piece; otherwise the sum of the children.
3. At each event: add width · `covered[1]` to the area, then change the tree.

#### Why it is correct

**Which nodes are changed?** The way through the tree depends only on `from` and `to`. So opening and closing the same rectangle visit exactly the same nodes. The counts never become negative, and after closing, nothing of the rectangle is left. This is why no count ever has to be pushed down to the children, as in a tree with [[cses-range-updates-and-sums|lazy propagation]].

**Why is `covered` right?** Go from the bottom up.

- If `count[v] > 0`, some open rectangle covers the whole block. So the full length is covered.
- If `count[v] = 0`, no rectangle is stored at v itself. Everything that counts for v is stored in the left or in the right half. The halves don't overlap, so the lengths add up. A single piece has no halves, so it's 0.

**Is it up to date?** A change can only influence the nodes on the way from the changed nodes up to the root. The call visits all of them and computes them again after their children.

**The root:** a rectangle is always stored at the root or below it. So `covered[1]` is the covered length of the whole line. The rest is as in Approach 3.

**In 20 seconds:** "Each open rectangle is stored at a few blocks of the line. A block with a rectangle is fully covered, and any other block is covered as much as its two halves. So the root knows the covered length. Closing visits the same blocks as opening and removes exactly what opening has written. Between two events nothing changes, so I add width times covered length."

#### Dry run

Example 2. The values after the event are listed for the nodes 1 to 7 of the picture.

| x | Event | Stored at | Counts | Covered lengths | Strip before | Area |
|---|---|---|---|---|---|---|
| 1 | A opens | 2, 6 | 0 1 0 0 0 1 0 | **3** 2 1 0 0 1 0 | 0 | 0 |
| 2 | C opens | 5 | 0 1 0 0 1 1 0 | **3** 2 1 0 1 1 0 | 1 · 3 | 3 |
| 3 | C closes | 5 | 0 1 0 0 0 1 0 | **3** 2 1 0 0 1 0 | 1 · 3 | 6 |
| 4 | B opens | 3 | 0 1 1 0 0 1 0 | **6** 2 4 0 0 1 0 | 1 · 3 | 9 |
| 6 | A closes | 2, 6 | 0 0 1 0 0 0 0 | **4** 0 4 0 0 0 0 | 2 · 6 | 21 |
| 7 | D opens | 4 | 0 0 1 1 0 0 0 | **5** 1 4 1 0 0 0 | 1 · 4 | 25 |
| 9 | B closes | 3 | 0 0 0 1 0 0 0 | **1** 1 0 1 0 0 0 | 2 · 5 | 35 |
| 10 | D closes | 4 | 0 0 0 0 0 0 0 | **0** 0 0 0 0 0 0 | 1 · 1 | 36 |

At x = 2, C is stored at node 5, below node 2. Node 2 has the count 1, so its covered length stays 2, and the root doesn't change. That's how C inside A costs no area.

#### Java code

```java title="Approach 4: sweep with a segment tree of covered lengths (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.Arrays;

public class Main {
    final int[] ys;                                                 // piece p goes from ys[p] to ys[p + 1]
    final int[] count, covered;

    Main(int[] ys) {
        this.ys = ys;
        count = new int[4 * ys.length];                             // rectangles stored at this node
        covered = new int[4 * ys.length];                           // length covered by this node and below
    }

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = next(in);
        int[][] r = new int[n][4];                                  // x1, y1, x2, y2
        for (int[] one : r) {
            for (int c = 0; c < 4; c++) one[c] = next(in);
        }
        int[] ys = new int[2 * n];
        long[] events = new long[2 * n];
        for (int i = 0; i < n; i++) {
            ys[2 * i] = r[i][1];
            ys[2 * i + 1] = r[i][3];
            events[2 * i] = (r[i][0] + 1_000_000L) << 18 | 2 * i;           // even: rectangle i opens
            events[2 * i + 1] = (r[i][2] + 1_000_000L) << 18 | 2 * i + 1;   // odd: it closes
        }
        ys = distinct(ys);
        Arrays.sort(events);

        Main tree = new Main(ys);
        int pieces = ys.length - 1, lastX = 0;
        long area = 0;
        for (long event : events) {
            int x = (int) (event >> 18) - 1_000_000, id = (int) (event & 0x3FFFF);
            area += (long) (x - lastX) * tree.covered[1];           // the strip up to this event
            lastX = x;
            int from = Arrays.binarySearch(ys, r[id / 2][1]), to = Arrays.binarySearch(ys, r[id / 2][3]);
            tree.change(1, 0, pieces, from, to, id % 2 == 0 ? 1 : -1);
        }
        System.out.println(area);
    }

    /** Node v holds the pieces lo..hi-1. Opens (+1) or closes (-1) a rectangle over the pieces from..to-1. */
    void change(int v, int lo, int hi, int from, int to, int change) {
        if (from <= lo && hi <= to) {
            count[v] += change;                                     // the whole node: stop here
        } else {
            int mid = (lo + hi) / 2;
            if (from < mid) change(2 * v, lo, mid, from, to, change);
            if (to > mid) change(2 * v + 1, mid, hi, from, to, change);
        }
        if (count[v] > 0) covered[v] = ys[hi] - ys[lo];             // covered completely
        else if (hi - lo == 1) covered[v] = 0;                      // one piece, nothing on it
        else covered[v] = covered[2 * v] + covered[2 * v + 1];
    }

    /** Sorts the values and removes repetitions. */
    static int[] distinct(int[] values) {
        Arrays.sort(values);
        int size = 0;
        for (int v : values) {
            if (size == 0 || values[size - 1] != v) values[size++] = v;
        }
        return Arrays.copyOf(values, size);
    }

    static int next(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

The recursion goes down one level of the tree per call. With 200,000 pieces, that's about 18 levels, so the stack is no concern.

#### Time complexity

**O(n log n)**. Sorting 2n events and 2n values of y takes O(n log n). Each of the 2n events goes down the tree once. On each level at most four nodes are visited, so an event costs at most about 4 · 19 calls. I counted the calls for n = 10^5: about 49 per event for rectangles inside each other, and about 47 for random ones. That's 10 million calls. The whole program took about 0.3 seconds on my laptop, including the start of Java.

#### Space complexity

**O(n)**: the tree has 4 · 200,000 places with two `int` values each, about 6 MB. The rectangles, events and y values need a few MB more.

## 5. Comparison table

n = number of rectangles, m = number of pieces of the line (at most 2n − 1), W and H = width and height of the whole picture (up to 2 · 10^6). No approach depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Unit squares | O(W · H + sum of areas) | O(n · W · H) | O(W · H) |
| 2. Compressed fields | O(n log n + painted fields) | O(n³) | O(n²) |
| 3. Sweep with counters | O(n log n + changed pieces) | O(n²) | O(n) |
| 4. Sweep with a segment tree | O(n log n) | O(n log n) | O(n) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Unit squares | Very short, easy to trust | Depends on the size of the coordinates | For small pictures, and to test the fast program |
| 2. Compressed fields | Any coordinates, easy to picture | Up to 4 · 10^10 fields | For about a hundred rectangles |
| 3. Sweep with counters | Little memory, short loops | Every piece of a rectangle is touched | For some thousand rectangles, or if they are all low |
| 4. Sweep with a segment tree | Fast for every input | The meaning of `covered` needs care | The answer in an interview |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 4. Explain it through Approach 3: first the sweep with counters, then replace the loop over the pieces by the tree.

**Is it optimal?** Any correct program must read all rectangles in the worst case, which is Ω(n). Methods that only compare coordinates need Ω(n log n) in the worst case, already for the length of a union of intervals. That is a known result, which I only cite here. So a better growth is not to be expected from this kind of method.

**When another one is better in practice:** with a few hundred rectangles, for example the windows on a screen, Approach 3 is fast enough and has no tree to get wrong.

**Where to stop:** after Approach 4. Don't add lazy propagation. It isn't needed, and it is the most common way to lose time here.

## 7. Interview script: code it and test it

### What I say while coding

> "I store the rectangles, because the events need their y values later. Each event is one number: x in front, then 2i for opening and 2i + 1 for closing."

> "A leaf of my tree is a piece between two neighbouring y values, not a y value. So there is one piece less than there are values, and the range of a rectangle is from the place of y₁ to the place of y₂, without the last one."

> "In `change`, I stop at a node that is completely inside. Then I compute `covered` again, for the node where I stopped and for all nodes above it."

> "The order matters in the main loop. First the area of the strip that lies behind me, with the old covered length. Then the change."

> "One factor must be a `long` before I multiply."

### Testing out loud

**A normal case, Example 1:** the y values are 1, 3, 4, 5, 6. The strips are 2 · 2, 1 · 4, 1 · 3, 2 · 5 and 1 · 3. The area goes 4, 8, 11, 21, 24. It prints `24`. Correct.

**One rectangle, `2 3 5 5`:** there is one piece, and the root is a leaf. It opens with the length 2, and at x = 5 the strip is 3 · 2. It prints `6`. Correct.

**Three equal rectangles, `1 1 3 3`:** the count of the root goes 1, 2, 3 at x = 1, with strips of width 0. The first closing at x = 3 adds 2 · 2, the others add 0. It prints `4`. Correct.

**One inside the other, `0 0 4 4` and `1 1 3 3`:** the root has the count 1 from x = 0 to x = 4. The inner rectangle changes nodes below it, but the root stays at 4. The strips are 1 · 4, 2 · 4 and 1 · 4. It prints `16`. Correct.

**Touching at a side, `0 0 2 2` and `2 0 4 2`:** at x = 2 the first one closes and the second one opens. The strip between these two events has width 0. It prints 4 + 4 = `8`. Correct.

**A gap, `0 0 2 2` and `5 5 7 7`:** from x = 2 to x = 5 the covered length is 0, so the strip is 3 · 0. It prints `8`. Correct.

**Touching at a corner, `0 0 2 2` and `2 2 4 4`:** the two are stored at different nodes. It prints `8`. Correct.

**A frame with a hole, `0 0 4 1`, `0 3 4 4`, `0 0 1 4`, `3 0 4 4`:** the strips with an area are 1 · 4, 2 · 2 and 1 · 4. In the middle only the lower and the upper bar are covered. It prints `12`. Correct.

**The largest rectangle, `-1000000 -1000000 1000000 1000000`, with `0 0 5 5` inside:** the covered length is always 2,000,000. It prints `4000000000000`. Correct.

**Official tests:** Approaches 2 to 4 pass all 8 CSES tests that are stored with this site. Approach 1 passes 7 of them. The last one has coordinates up to a million, and the grid doesn't fit into memory. These tests have at most 50 rectangles. So I also compared the programs with a painted grid on 1,500 random inputs, and with large inputs whose area is known by a formula. The slow programs only ran those that they can finish.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 4 min | Union, nested rectangles, size of the answer |
| Paint | 4 min | Unit squares, then compressed fields |
| The sweep | 7 min | Strips, width · covered length, counters |
| The tree | 9 min | The two numbers per node, why nothing is pushed down |
| Code | 13 min | Events, pieces, `change` |
| Test | 4 min | Example 2, or two rectangles that overlap |
| Challenges and follow-ups | 4 min | Lazy propagation, perimeter |

**Where the time should go:** into the exact meaning of `covered`. Say it as a full sentence, with "stored at this node or below". Then the three cases follow from it.

**If you get stuck:**

1. Write Approach 3 completely. It is correct, and only one method has to be replaced.
2. If the tree is unclear, draw four pieces and store one rectangle over three of them. Which nodes get a count?
3. If you fear the closing, ask which nodes the opening has changed. It's the same call with −1.

## 9. Interviewer challenges

### About the tree

#### Range updates usually need lazy propagation. Why not here?

**What they are testing:** whether you understand your tree, or repeat a template.

**How to reason:** lazy propagation is needed if a question goes below a node with a pending change, or if a change must see the children's real state. Does that happen?

**What I say:** "Two things save me. First, I only ask the root, so no question ever goes below a stored count. Second, each closing uses the same range as its opening. So it finds its 1 at exactly the nodes where it was written. A count stays where it is until the same rectangle takes it away."

**Nuance:** if I had to remove a range that was never added as a whole, for example only the middle part of a rectangle, this would break. Then I'd store in each node the smallest count of its pieces and the length of the pieces that have this smallest count, with lazy adding. The covered length is the total length, minus the length at the smallest count if this count is 0.

#### Nodes 4 and 5 say "covered 0" under a covered node. Isn't that wrong?

**What they are testing:** whether you can state the invariant exactly.

**How to reason:** what does the number promise, and who reads it?

**What I say:** "`covered` promises only what is stored at this node or below. Node 2 is stored as covered, and its children don't know that. When I compute node 2, I look at its own count first, and only ask the children if the count is 0. Then nothing at node 2 hides them, and their numbers are the truth."

**Nuance:** this is also why the values below a covered node must stay correct in the meantime. If C opens below A and A closes first, node 2 needs the right values of its children at that moment. The recursion takes care of it, because it updates them even if the parent is covered.

### About the sweep

#### Do you have to sort closings before openings at the same x?

**What they are testing:** whether you can judge ties without trying them out.

**How to reason:** what is added between two events with the same x?

**What I say:** "No. The strip between them has width 0, so a wrong covered length in between is multiplied by 0. After the last event of this x, all changes are done, and the order of additions and subtractions doesn't change a sum. Every rectangle has x₁ < x₂, so it is always opened before it is closed."

**Nuance:** if you compute the perimeter instead of the area, the order matters. There, touching rectangles must open first, or an inner side would be counted.

#### Is the compression of the y values necessary?

**What they are testing:** whether you check the limits before you add code.

**How to reason:** how many unit pieces are there without compression?

**What I say:** "Not here. There are 2,000,000 unit pieces, so a tree with 2^21 leaves works. It has two arrays with about 4 million `int` values each, 34 MB together, and three levels more. The code gets shorter, since I need no binary search. With coordinates up to 10^9 I'd need the compression again."

**Nuance:** the skeleton at the end of this page does it this way. It gave the same results in all tests.

## 10. Follow-up questions the interviewer might ask

**"Compute the area that is covered by at least two rectangles."**
Store a second length per node: the part covered at least twice. With count ≥ 2 it's the full length. With count 1 it's the `covered` value of the two children together, and with count 0 the sum of the children's second lengths. O(n log n) time, O(n) space.

**"Compute the perimeter of the union."**
At each event, the covered length changes by some amount. The sum of these absolute changes is the length of all vertical sides, if openings come before closings at the same x. Do the same with x and y swapped for the horizontal sides. O(n log n) time, O(n) space.

**"The input has boxes in three dimensions."**
Sweep over z. Between two events, compute the area of the open boxes with this program. That's O(n² log n) time and O(n) space. Better methods exist, but they are much harder.

**"Rectangles arrive one by one, and I want the area after each one."**
If they are only added and all coordinates are known in advance, paint the compressed fields of Approach 2, and link each painted field to the next empty one in its column. Then each field is painted once: about O(n²) time in total and O(n²) space. For n = 10^5 that's too much. I don't know a fast exact method for that size, and I would say so.

**"How much of the point set is covered?" (some points are given, count those inside the union)**
Sweep in the same way. A point asks whether its height is covered at its x. Use the counts on the way from the leaf to the root: it's covered if one of them is above 0. O((n + q) log n) time, O(n + q) space.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Subtracting the overlap of each pair.** A place that lies in three rectangles is then subtracted too often. Three equal squares of area 4 would give 12 − 3 · 4 = 0.
- **Marking pieces with yes or no.** The end of one rectangle then erases another one that is still open.
- **Adding lazy propagation.** It isn't wrong, but a count that was pushed down can't be found by the closing at its old place.
- **Taking y values as leaves.** The pieces between the values have a length. A single value has none.

### Implementation mistakes

> [!MISTAKE] Setting covered to 0 when a count returns to 0
> If the count of the node becomes 0, there may still be other rectangles below it. The sum of the children is right, not 0. With this bug, Example 1 prints `23` instead of `24` (verified). Example 2 still prints 36, so test more than one input.

- **Storing 1 or 0 instead of a count.** For `0 0 3 2` and `1 0 5 2`, the program prints `6` instead of `10` (verified): the end of the first one also removes the second one. Both examples of this page are still right.
- **Changing the tree before adding the strip.** Then each strip gets the covered length of the next one. Example 2 prints `30` instead of `36` (verified). Example 1 still prints 24 by luck.
- **Multiplying two `int` values.** For the largest rectangle, the program prints `1385447424` instead of `4000000000000` (verified).
- **Including the piece behind y₂.** With `to` one too large, Example 1 prints `28` and Example 2 prints `48` (verified).

## 12. Pattern recognition

**The pattern:** a sweep line with a tree over the other axis. The tree doesn't answer questions about ranges. It only keeps one value for the whole line, and ranges are added and later removed as they were.

**Signals in the problem statement:**

- "Union", "total area", "covered by at least one".
- Axis-parallel rectangles, up to 10^5 of them.
- Each object exists from one x to another x.
- Overlaps of any depth, so that adding and subtracting doesn't work.

**Related problems in this list:**

- [[cses-intersection-points|Intersection Points]]: the same sweep, with a tree that counts heights.
- [[cses-dynamic-range-minimum-queries|Dynamic Range Minimum Queries]]: the segment tree from the beginning.
- [[cses-range-updates-and-sums|Range Updates and Sums]]: the case where changes must be pushed down.
- [[nc-merge-intervals|Merge Intervals]]: the length of a union in one dimension.
- [[cses-robot-path|Robot Path]]: another sweep over horizontal and vertical lines.

**Takeaway:** cut the picture into strips where nothing changes. Then ask for one number per strip, and find a structure that keeps this number up to date.

## 13. 60-second revision card

**Key insight:** area = sum over all strips of width · covered length. A segment tree keeps the covered length at its root.

**Invariant:** `covered[v]` is the length of v's range that is covered by open rectangles stored at v or below v.

**Complexity:** O(n log n) time, O(n) space.

**Code skeleton** (without compression, one leaf per unit of y, which is possible for these limits):

```java title="Area of Rectangles with a tree over all units"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.Arrays;

public class Main {
    static final int SIZE = 1 << 21;                                // more than the 2,000,000 unit pieces
    final int[] count = new int[2 * SIZE], covered = new int[2 * SIZE];

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = next(in);
        int[] low = new int[n], high = new int[n];
        long[] events = new long[2 * n];
        for (int i = 0; i < n; i++) {
            events[2 * i] = (next(in) + 1_000_000L) << 18 | 2 * i;
            low[i] = next(in) + 1_000_000;
            events[2 * i + 1] = (next(in) + 1_000_000L) << 18 | 2 * i + 1;
            high[i] = next(in) + 1_000_000;
        }
        Arrays.sort(events);
        Main tree = new Main();
        long area = 0, lastX = 0;
        for (long event : events) {
            long x = event >> 18;
            int id = (int) (event & 0x3FFFF);
            area += (x - lastX) * tree.covered[1];
            lastX = x;
            tree.change(1, 0, SIZE, low[id / 2], high[id / 2], id % 2 == 0 ? 1 : -1);
        }
        System.out.println(area);
    }

    void change(int v, int lo, int hi, int from, int to, int change) {
        if (from <= lo && hi <= to) {
            count[v] += change;
        } else {
            int mid = (lo + hi) / 2;
            if (from < mid) change(2 * v, lo, mid, from, to, change);
            if (to > mid) change(2 * v + 1, mid, hi, from, to, change);
        }
        if (count[v] > 0) covered[v] = hi - lo;
        else covered[v] = hi - lo == 1 ? 0 : covered[2 * v] + covered[2 * v + 1];
    }

    static int next(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

**Traps:** count, not yes/no. First the strip, then the change. Pieces, not values. `long` for the area. No lazy propagation.

**What to say in one breath:** "I sweep from left to right, store each open rectangle at a few nodes of a segment tree over y, and multiply the covered length at the root by the width of each strip."
