---
problemId: cses-polygon-lattice-points
title: Polygon Lattice Points
source: cses
sourceUrl: https://cses.fi/problemset/task/2193
difficulty: hard
patterns: [geometry, picks-theorem, gcd, shoelace-formula]
relatedLessons: [c1-types, a14-deriving-optimization, a2-intervals, a1-time-complexity]
companies: []
timeToSolve: 35
---

## 1. Problem restatement

A lattice point is a point whose coordinates are both whole numbers, like a crossing of two lines on squared paper. You get a polygon with n corners, in order around the border. All corners are lattice points, and the border never touches or crosses itself.

Print two numbers: how many lattice points are strictly inside of the polygon, and how many are on its border.

**Example 1** (the CSES example)

```text
Input        Output
4            6 8
1 1
5 3
3 5
1 4
```

On the border there are the four corners and four more points: (3, 2), (4, 4), (1, 2) and (1, 3). Inside there are six: (2, 2), (2, 3), (2, 4), (3, 3), (3, 4) and (4, 3).

**Example 2** (an extra example)

```text
Input        Output
5            2 14
0 0
4 0
4 3
2 1
0 3
```

This polygon looks like the letter M with a filled lower part. Only (1, 1) and (3, 1) are inside. The corner (2, 1) and thirteen other points are on the border.

**What the problem statement guarantees**

- 3 ≤ n ≤ 10^5.
- All coordinates are whole numbers from −10^9 to 10^9.
- The polygon is simple: it doesn't intersect itself.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. Counting points on squared paper is easy. But this polygon can contain 4 · 10^18 points, so you can't count them one by one.

**How to practise**

1. Set a timer for 35 minutes and talk out loud.
2. Draw both examples on squared paper and count the points of both kinds.
3. Start with the border only. How many lattice points are on the edge from (1, 1) to (5, 3)? And on an edge from (0, 0) to (12, 18)?
4. Now take rectangles. Write down the area, the points inside and the points on the border for some sizes. Is there a connection?
5. Test with both examples and with a triangle that has no point inside.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Split the task. The points on the border can be counted edge by edge. On one edge, the lattice points have equal distances. Which number tells you how many of these steps fit?

> [!HINT] Hint 2: the kind of tool you need
> The number of steps on an edge is the greatest common divisor of its width and its height. For the inside, think about the area: a large polygon contains about as many points as its area. The points on the border count only in part. Find the exact connection with rectangles.

> [!HINT] Hint 3: almost the whole plan
> Pick's theorem says: area = inside + border / 2 − 1. Calculate twice the area with the sum of x_i · y_j − x_j · y_i over all edges. Add up gcd(|dx|, |dy|) over all edges for the border. Then inside = (twice the area − border + 2) / 2. Use `long`.

**Check yourself before revealing the walkthrough**

- [ ] Both examples give the right answers
- [ ] Corners are counted once, not twice
- [ ] Horizontal and vertical edges are right
- [ ] I can explain why the last division has no remainder
- [ ] I can say how large both answers can get

## 3. Interview script: understand the problem (≈4 min)

**Me:** All corners have whole-number coordinates, and I count such points inside and on the border, as two separate numbers?

**Interviewer:** Yes. First inside, then border.

**Me:** Strictly inside, so no point is counted in both?

**Interviewer:** Right.

**Me:** I'll draw the first example and count.

```text
 y
 5 |         *             *  corner or other point on the border: 8
 4 |   *  o  o  *          o  inside: 6
 3 |   *  o  o  o  *
 2 |   *  o  *
 1 |   *
 0 +---1--2--3--4--5-- x
```

**Me:** 6 and 8, as expected. How large can the polygon be?

**Interviewer:** Coordinates up to a billion in both directions.

**Me:** Then a square can have about 2 · 10^9 points on each side, and 4 · 10^18 points in total. So I can't visit points, and not even columns. I need a formula from the corners. Does the answer fit into `long`?

**Interviewer:** What do you think?

**Me:** 4 · 10^18 is less than 9.2 · 10^18, so yes. And twice the area is at most 8 · 10^18, that fits too.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| n ≤ 10^5 | About constant work per edge. A few dozen steps are fine. |
| Coordinates from −10^9 to 10^9 | Up to 2 · 10^9 + 1 columns and 4 · 10^18 points. Neither can be visited. |
| Corners are lattice points | This makes an exact formula possible. |
| The polygon is simple | One connected inside without holes. The formula needs that. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Inside is strict | The two counts don't overlap. |
| First inside, then border | Order of the output. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The corners go around in either direction | The statement doesn't name a direction. I take the absolute value of the area. |
| Three corners in a row may lie on one line | Nothing excludes it. My count per edge must handle it. |

### Edge cases I will keep in mind

- A triangle without any point inside, small and very long.
- A corner in the middle of a straight edge.
- Horizontal and vertical edges, where one difference is 0.
- A narrow gap, so that a column has two separate parts.
- Negative coordinates.
- The largest square.

## 4. Think out loud: from first idea to best solution

> "I could test every point, but there are too many. Column by column, I can count a whole range at once, but there are still two billion columns. The border is easy with a greatest common divisor. And for the inside, there's a connection between the area and the number of points. Then I need no columns at all."

### Approach 1: Test every point (too slow)

#### What I say out loud

> "I go through all lattice points in the box around the polygon. For each one, I check if it's inside, on the border or outside, and count."

#### Intuition

It is what I did in my drawing. The test for one point is a problem of its own: [[cses-point-in-polygon|Point in Polygon]]. In short: a point is on an edge if the cross product is 0 and it lies in the box of the edge. Otherwise, a ray to the right crosses the border an odd number of times exactly if the point is inside.

#### Algorithm

1. Find the smallest and the largest x and y of the corners.
2. For each lattice point in this box, go through all edges and find out where it is.
3. Count the points on the border and the points inside.

#### Why it is correct

Every point of the polygon is in the box, since the polygon doesn't reach beyond its corners. Each lattice point in the box is tested exactly once. The test for one point is proved on the linked page.

#### Dry run

Example 2. Each row is one column of the paper, from y = 0 up to y = 3. B = border, I = inside, a dot = outside.

| x | y = 0, 1, 2, 3 | Inside so far | Border so far |
|---|---|---|---|
| 0 | B B B B | 0 | 4 |
| 1 | B I B . | 1 | 6 |
| 2 | B B . . | 1 | 8 |
| 3 | B I B . | 2 | 10 |
| 4 | B B B B | 2 | 14 |

It prints `2 14`.

#### Java code

```java title="Approach 1: test every point (only for small coordinates)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static StreamTokenizer in;

    public static void main(String[] args) throws IOException {
        in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = next();
        long[] x = new long[n], y = new long[n];
        for (int i = 0; i < n; i++) {
            x[i] = next();
            y[i] = next();
        }
        System.out.println(testEachPoint(x, y));
    }

    static String testEachPoint(long[] x, long[] y) {
        long minX = x[0], maxX = x[0], minY = y[0], maxY = y[0];
        for (int i = 1; i < x.length; i++) {
            minX = Math.min(minX, x[i]);
            maxX = Math.max(maxX, x[i]);
            minY = Math.min(minY, y[i]);
            maxY = Math.max(maxY, y[i]);
        }
        long inside = 0, border = 0;
        for (long px = minX; px <= maxX; px++) {
            for (long py = minY; py <= maxY; py++) {
                int place = locate(x, y, px, py);
                if (place == 0) border++;
                else if (place > 0) inside++;
            }
        }
        return inside + " " + border;
    }

    /** 1 = inside, 0 = on the border, -1 = outside: counts how many edges a ray to the right crosses. */
    static int locate(long[] x, long[] y, long px, long py) {
        int place = -1;
        for (int i = 0; i < x.length; i++) {
            int j = (i + 1) % x.length;
            long side = (x[j] - x[i]) * (py - y[i]) - (y[j] - y[i]) * (px - x[i]);
            if (side == 0 && Math.min(x[i], x[j]) <= px && px <= Math.max(x[i], x[j])
                && Math.min(y[i], y[j]) <= py && py <= Math.max(y[i], y[j])) return 0;
            if (y[i] <= py && py < y[j] && side > 0 || y[j] <= py && py < y[i] && side < 0) place = -place;
        }
        return place;
    }

    static int next() throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(W · H · n)** in the worst case, where W and H are the width and the height of the box plus 1. For the largest square with 4 corners, that's 4 · 10^18 · 4 steps. By the rough guide of 10^8 simple steps per second, it would take thousands of years. It is fine for the first official test: 201 · 201 points and 100 edges are 4 million steps.

#### Space complexity

**O(n)** for the corners.

#### The bridge to the next approach

> "In one column, the points of the polygon are neighbours: from a lower edge up to an upper edge. I don't have to test them one by one. I can calculate the lowest and the highest one and subtract."

### Approach 2: Column by column (too slow)

#### What I say out loud

> "For each column, I find the edges that cross it and sort them by height. Between the first and the second edge I'm inside, between the third and the fourth too. In each range I count the whole numbers. That gives all points, with the border. The points on the border I count separately per edge and subtract them."

#### Intuition

**All points of a column:** corners make this tricky, because edges start and end there. So I look at the strips between two neighbouring columns. No corner is in the middle of a strip. There, the edges have a clear order from bottom to top.

```text
Example 2: column 2 and the strips on both sides

 3 *                       *
   |  '                 '  |     left strip, x from 1 to 2:
 2 |     '           '     |       edges 1 and 4, in column 2: 0..1
   |        '     '        |     right strip, x from 2 to 3:
 1 |           *           |       edges 1 and 3, in column 2: 0..1
   |           :           |
 0 *-----------:-----------*     together: 0..1, so 2 points
   0     1     2     3     4
```

**The border:** on an edge with the width dx and the height dy, let g be the **greatest common divisor** (gcd), the largest number that divides both. The lattice points on the edge are g equal steps apart from end to end. For (1, 1) → (5, 3), dx = 4 and dy = 2, so g = 2:

```text
(1,1) ---(2,1)---> (3,2) ---(2,1)---> (5,3)       2 steps, not 4
```

If I count the start and not the end, each edge has exactly g points. Going around the polygon, every corner is the start of one edge, so it is counted once.

#### Algorithm

1. border = sum of gcd(|dx|, |dy|) over all edges.
2. For each column c from the smallest to the largest x, look at the strip to its left and the strip to its right:
   - find the edges that cross the whole strip, and sort them by the height in the middle of the strip,
   - for each pair of neighbours (first and second, third and fourth, …), store the range of whole y in column c between them.
3. Count how many different y the ranges of this column contain, and add this to `all`.
4. Print `all - border` and `border`.

#### Why it is correct

**The ranges:** in the middle of a strip there is no corner, so a vertical line there goes in and out of the polygon alternately. All edges in the strip keep their order, since they don't cross. So the polygon in the strip consists of the parts between the pairs. Each point of the polygon in column c touches a part in the left or the right strip. So the two sets of ranges together contain exactly the points of column c. Step 3 counts points that are in several ranges only once.

**The gcd:** write dx = g · a and dy = g · b, where a and b have no common divisor. The points after k steps of (a, b) are lattice points, for k = 0 to g. Are there others? Suppose the point at the fraction t of the edge is a lattice point. Then t · g · a and t · g · b are whole numbers. Since a and b have no common divisor, there are whole numbers u and v with u · a + v · b = 1. So t · g = u · (t · g · a) + v · (t · g · b) is a whole number too, and the point is one of my steps.

The sorting uses `double`. For the small coordinates that this program can finish, the heights in the middle of a strip are far enough apart. My tests use it up to coordinates of 10^6.

#### Dry run

Example 2, border = 4 + 3 + 2 + 2 + 3 = 14.

| Column | Range from the left strip | Range from the right strip | New points | all |
|---|---|---|---|---|
| 0 | – | 0..3 | 4 | 4 |
| 1 | 0..2 | 0..2 | 3 | 7 |
| 2 | 0..1 | 0..1 | 2 | 9 |
| 3 | 0..2 | 0..2 | 3 | 12 |
| 4 | 0..3 | – | 4 | 16 |

16 points in total, 14 of them on the border. So 2 are inside. It prints `2 14`.

#### Java code

```java title="Approach 2: column by column (only for small coordinates)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.ArrayList;
import java.util.List;

public class Main {
    static StreamTokenizer in;

    public static void main(String[] args) throws IOException {
        in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = next();
        long[] x = new long[n], y = new long[n];
        for (int i = 0; i < n; i++) {
            x[i] = next();
            y[i] = next();
        }
        System.out.println(columnByColumn(x, y));
    }

    static String columnByColumn(long[] x, long[] y) {
        long minX = x[0], maxX = x[0], border = 0;
        for (int i = 0; i < x.length; i++) {
            int j = (i + 1) % x.length;
            minX = Math.min(minX, x[i]);
            maxX = Math.max(maxX, x[i]);
            border += gcd(Math.abs(x[j] - x[i]), Math.abs(y[j] - y[i]));
        }
        long all = 0;
        for (long c = minX; c <= maxX; c++) {
            List<long[]> ranges = new ArrayList<>();
            addRanges(x, y, c, c - 1, ranges);          // the polygon directly left of the column
            addRanges(x, y, c, c, ranges);              // and directly right of it
            ranges.sort((a, b) -> Long.compare(a[0], b[0]));
            long counted = Long.MIN_VALUE;              // the highest y counted so far in this column
            for (long[] range : ranges) {
                long from = Math.max(range[0], counted + 1);
                if (from <= range[1]) {
                    all += range[1] - from + 1;
                    counted = range[1];
                }
            }
        }
        return (all - border) + " " + border;
    }

    /** The ranges {lowest y, highest y} in column c that belong to the strip from s to s + 1. */
    static void addRanges(long[] x, long[] y, long c, long s, List<long[]> ranges) {
        List<Integer> edges = new ArrayList<>();        // edges that cross the whole strip
        for (int i = 0; i < x.length; i++) {
            int j = (i + 1) % x.length;
            if (Math.min(x[i], x[j]) <= s && s + 1 <= Math.max(x[i], x[j])) edges.add(i);
        }
        edges.sort((a, b) -> Double.compare(heightInMiddle(x, y, a, s), heightInMiddle(x, y, b, s)));
        for (int k = 0; k < edges.size(); k += 2) {     // inside is between edges 0 and 1, 2 and 3, ...
            int low = edges.get(k), high = edges.get(k + 1);
            long lowest = -floorHeight(x, y, low, c, -1), highest = floorHeight(x, y, high, c, 1);
            if (lowest <= highest) ranges.add(new long[] {lowest, highest});
        }
    }

    static double heightInMiddle(long[] x, long[] y, int i, long s) {
        int j = (i + 1) % x.length;
        return y[i] + (s + 0.5 - x[i]) * (y[j] - y[i]) / (x[j] - x[i]);
    }

    /** The height of edge i in column c, times sign, rounded down. */
    static long floorHeight(long[] x, long[] y, int i, long c, int sign) {
        int j = (i + 1) % x.length;
        long width = x[j] - x[i], climb = sign * (y[j] - y[i]) * (c - x[i]);
        return sign * y[i] + Math.floorDiv(climb, width);
    }

    static long gcd(long a, long b) {
        while (b != 0) {
            long rest = a % b;
            a = b;
            b = rest;
        }
        return a;
    }

    static int next() throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

`Math.floorDiv` rounds down also for negative numbers. A normal division in Java rounds towards 0.

#### Time complexity

**O(W · n log n)** in the worst case: for each of the W columns, the program looks at all n edges and sorts those in the strip. For W = 2 · 10^9, even the columns alone are too many: the four stored official tests with large coordinates didn't finish within 10 seconds.

#### Space complexity

**O(n)** for the corners and the edges of a strip.

#### The bridge to the next approach

> "The border is already done with one gcd per edge, however long the edges are. Only the inside needs columns. What else can I get from the corners without looking at columns? The area. If I could go from the area to the number of points, I'd be done. Let me try rectangles."

### Approach 3: Pick's theorem (recommended)

#### What I say out loud

> "Pick's theorem connects three numbers: the area is the number of inside points, plus half of the border points, minus 1. I get twice the area from the shoelace formula and the border from the gcd of each edge. Then I solve for the inside."

#### Intuition

Take a rectangle with the width a and the height b. It has (a − 1) · (b − 1) points inside and 2a + 2b points on the border.

| Rectangle | Area | Inside | Border | Inside + border / 2 |
|---|---|---|---|---|
| 1 × 1 | 1 | 0 | 4 | 2 |
| 2 × 1 | 2 | 0 | 6 | 3 |
| 3 × 2 | 6 | 2 | 10 | 7 |
| 4 × 3 | 12 | 6 | 14 | 13 |

The last column is always the area plus 1. There is a picture for it: give each point a unit square with the point in its centre, and look how much of this square lies inside.

```text
 the 2 x 2 rectangle with its 9 points

  *-----*-----*       1 point in the middle: whole square inside    1
  |     |     |       4 points on a side:    half of it inside      2
  *-----o-----*       4 points at a corner:  a quarter inside       1
  |     |     |                                              area:  4
  *-----*-----*
                      with border / 2, a corner counts 1/2, not 1/4:
                      4 * 1/4 = 1 too much
```

Pick's theorem says that the same is true for *every* simple polygon with lattice corners:

- area = inside + border / 2 − 1.

Multiply by 2 and solve for the inside:

- inside = (2 · area − border + 2) / 2.

```mermaid title="Example 1: from the corners to both answers"
flowchart LR
    A["4 corners"] --> B["shoelace sum<br/>-2 + 16 + 7 - 3 = 18"]
    A --> C["gcd per edge<br/>2 + 2 + 1 + 3 = 8"]
    B --> D["inside = (18 - 8 + 2) / 2 = 6"]
    C --> D
    C --> E["border = 8"]
```

Notice that no point was visited. Both sums need one step per edge.

#### Algorithm

1. For each edge from (x_i, y_i) to (x_j, y_j), add x_i · y_j − x_j · y_i to `doubled`, and gcd(|x_j − x_i|, |y_j − y_i|) to `border`.
2. Take the absolute value of `doubled`. This is twice the area. [[cses-polygon-area|Polygon Area]] explains the formula.
3. inside = (doubled − border + 2) / 2.
4. Print `inside` and `border`.

#### Why it is correct

The gcd was proved in Approach 2, and the area on the linked page. What is left is Pick's theorem. Let I be the points inside, B the points on the border, and F = I + B / 2 − 1. I show that F is always the area.

**Rectangles with horizontal and vertical sides:** F = (a − 1)(b − 1) + (a + b) − 1 = a · b. That's the area.

**Gluing keeps it.** Put two polygons together along a common part of the border with k lattice points, both ends included. The k − 2 points between the ends were on both borders, and now they are inside. The two ends were counted on both borders, and now they are counted once.

- I = I1 + I2 + (k − 2)
- B = B1 + B2 − 2 · (k − 2) − 2

If you put this into F, everything with k cancels, and F = F1 + F2. The areas add up in the same way. So if the theorem is true for two of the three shapes, it's true for the third one.

**Right triangles:** a rectangle cut along its diagonal gives two equal triangles. They have the same F, so each one has half of the area of the rectangle.

**Any triangle:** draw the smallest box around it. The rest of the box consists of right triangles, and sometimes one rectangle. The theorem is true for the box and for these pieces, so by gluing it is true for the triangle.

**Any simple polygon:** it can be cut into triangles between its corners. I use this known fact without a proof. Glue the triangles together again, one by one, and the theorem stays true.

**The division has no remainder:** I = area − B / 2 + 1 is a number of points, so a whole number. So 2 · area − B + 2 is always even.

**The sizes:** twice the area is at most 8 · 10^18, and the inside is at most about 4 · 10^18. One edge has at most 2 · 10^9 steps, so the border has at most 10^5 · 2 · 10^9 = 2 · 10^14 points. All fit into `long`. The sum for the area may leave the range on the way, but the end result is right, as shown on the linked page.

**In 20 seconds:** "On an edge, the lattice points are gcd(dx, dy) equal steps apart. The sum of these is the border. The area comes from the shoelace formula. Pick's theorem says area = inside + border / 2 − 1. It's true for rectangles, it survives cutting and gluing, and so it holds for triangles and for every simple polygon."

#### Dry run

Example 2.

| Edge | Shoelace term | doubled | dx, dy (absolute) | gcd | border |
|---|---|---|---|---|---|
| (0, 0) → (4, 0) | 0 | 0 | 4, 0 | 4 | 4 |
| (4, 0) → (4, 3) | 12 | 12 | 0, 3 | 3 | 7 |
| (4, 3) → (2, 1) | −2 | 10 | 2, 2 | 2 | 9 |
| (2, 1) → (0, 3) | 6 | 16 | 2, 2 | 2 | 11 |
| (0, 3) → (0, 0) | 0 | 16 | 0, 3 | 3 | 14 |

inside = (16 − 14 + 2) / 2 = 2. It prints `2 14`.

#### Java code

```java title="Approach 3: Pick's theorem"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static StreamTokenizer in;

    public static void main(String[] args) throws IOException {
        in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = next();
        long[] x = new long[n], y = new long[n];
        for (int i = 0; i < n; i++) {
            x[i] = next();
            y[i] = next();
        }
        System.out.println(byArea(x, y));
    }

    static String byArea(long[] x, long[] y) {
        long doubled = 0, border = 0;
        for (int i = 0; i < x.length; i++) {
            int j = (i + 1) % x.length;
            doubled += x[i] * y[j] - x[j] * y[i];       // may wrap around on the way
            border += gcd(Math.abs(x[j] - x[i]), Math.abs(y[j] - y[i]));
        }
        doubled = Math.abs(doubled);                    // twice the area
        long inside = (doubled - border + 2) / 2;       // Pick's theorem
        return inside + " " + border;
    }

    static long gcd(long a, long b) {
        while (b != 0) {
            long rest = a % b;
            a = b;
            b = rest;
        }
        return a;
    }

    static int next() throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

I read with `StreamTokenizer`, because there can be 200,000 numbers, and `Scanner` is much slower.

`gcd` is **Euclid's algorithm**: a common divisor of a and b also divides the rest of a / b, so the pair (a, b) can be replaced by (b, rest) until the rest is 0. If one number is 0, the result is the other one. [[cses-common-divisors|Common Divisors]] explains it in more detail. So horizontal and vertical edges need no special case.

#### Time complexity

**O(n log C)** in the worst case, where C is the largest difference of two coordinates, at most 2 · 10^9. The loop runs n times. The most divisions for numbers up to 2 · 10^9 come from two neighbouring Fibonacci numbers: 45 divisions. So there are at most about 4.5 million divisions for n = 10^5.

#### Space complexity

**O(n)** for the corners. With only the first and the last corner in memory, it would be O(1).

## 5. Comparison table

n = number of corners, W and H = width and height of the box around the polygon plus 1, C = largest difference of two coordinates. No approach depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Test every point | O(W · H · n) | O(W · H · n) | O(1) |
| 2. Column by column | O(W · n log n) | O(W · n log n) | O(n) |
| 3. Pick's theorem | O(n log C) | O(n log C) | O(1) |

The corners (O(n)) are counted as input.

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Test every point | Follows the definition, needs no theorem | Only for tiny polygons | To check the formula in tests |
| 2. Column by column | Can also list the points of each column | Long code, billions of columns | If the polygon is narrow and you need the points per column |
| 3. Pick's theorem | Short, fast, exact | You must know or find the theorem | The answer in an interview |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. If you don't know Pick's theorem, find it with the table of rectangles. This is a good moment in an interview: small cases, a guess, a check on a triangle, then the reason.

**Is it optimal?** Nearly. In the worst case, a correct program must read essentially all corners, so Ω(n) steps are needed. The factor log C for the gcd is at most some dozens of steps.

**When another one is better in practice:** Approach 1 is the right tool for testing. If the polygon has holes, the theorem needs a small change (see section 10).

**Where to stop:** after the formula and the check of the sizes. Reading the input is already the largest part of the work.

## 7. Interview script: code it and test it

### What I say while coding

> "One loop over the edges with two sums. The next corner is (i + 1) modulo n, so the last edge is included."

> "For the area, I add x_i times y_j minus x_j times y_i. For the border, I add the gcd of the two differences, with absolute values."

> "After the loop, I take the absolute value of the area sum, because I don't know the direction."

> "The formula: inside is doubled minus border plus 2, divided by 2. Everything is `long`."

### Testing out loud

**A normal case, Example 1:** the area terms are −2, 16, 7 and −3, together 18. The gcds are 2, 2, 1 and 3, together 8. Inside = (18 − 8 + 2) / 2 = 6. It prints `6 8`. Correct.

**No point inside, `0 0`, `1 0`, `0 1`:** doubled = 1, border = 3. (1 − 3 + 2) / 2 = 0. It prints `0 3`. Correct. **Also for a long one, `-1000000000 -1000000000`, `1000000000 999999999`, `-999999999 -999999999`:** the edges have gcd 1, doubled is 1, so again `0 3`. Correct.

**A corner in the middle of an edge, `0 0`, `2 0`, `4 0`, `4 3`, `0 3`:** the lower side gives 2 + 2 = 4 steps, the same as one edge with 4. doubled = 24, border = 14. It prints `6 14`. Correct for a 4 × 3 rectangle.

**A narrow gap, the letter U with `0 0`, `3 0`, `3 3`, `2 3`, `2 1`, `1 1`, `1 3`, `0 3`:** doubled = 14, border = 16. (14 − 16 + 2) / 2 = 0. It prints `0 16`. All 16 points of the 4 × 4 square are on the border. Correct.

**Negative coordinates, `-1 0`, `0 -1`, `1 0`, `0 1`:** doubled = 4, border = 4, inside = 1, the origin. It prints `1 4`. Correct.

**The largest square:** doubled = 8000000000000000000, border = 8000000000. It prints `3999999996000000001 8000000000`. That's 1999999999 · 1999999999 inside. Correct.

**Official tests:** Approach 3 passes the 5 CSES tests stored with this site, with up to 1000 corners. Approaches 1 and 2 pass the first one, the other four have too large coordinates for them. I also compared all programs on 400 random polygons with a test of every single point, and Approach 3 with towers of up to 100,000 corners, whose points can be counted from their heights.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 4 min | Two separate counts, size of the answer |
| Counting points and columns | 5 min | Say both ideas and why they are too slow |
| Border | 7 min | gcd per edge, corners counted once |
| Pick's theorem | 11 min | Table of rectangles, a triangle, the gluing argument |
| Code | 6 min | One loop, `gcd`, `long` |
| Test | 5 min | Example 1, a triangle with nothing inside |
| Challenges and follow-ups | 5 min | Remainder, holes |
| Reserve | 2 min | |

**Where the time should go:** into finding and explaining the theorem. The code has 15 lines.

**If you get stuck:**

1. Solve the border first. It is half of the output and independent of the rest.
2. For the inside, take small shapes and write area, inside and border in a table. Change one thing at a time.
3. If you find the formula but no proof, say so. Then show the check with a triangle and the idea of gluing.

## 9. Interviewer challenges

### About the border

#### Why the gcd? And why aren't corners counted twice?

**What they are testing:** whether you can derive the count for one edge.

**How to reason:** find the smallest step from one lattice point to the next one on the edge.

**What I say:** "The smallest step is the arrow (dx, dy) divided by the largest number that divides both. So there are gcd(dx, dy) steps, and one more point than steps. I count the start of each edge but not the end. The end is the start of the next edge. So each corner is counted once."

**Nuance:** for a single segment, not a closed border, the count would be gcd + 1.

#### Couldn't you walk along each edge and count the points?

**What they are testing:** whether you check sizes before coding.

**How to reason:** how many points can be on one edge?

**What I say:** "One edge can have 2 · 10^9 steps, as in the largest square. A walk would be too slow. The gcd needs at most 45 divisions for any edge."

**Nuance:** if the coordinates were at most 1000, walking would be fine. The hard part would still be the inside.

### About the theorem

#### How do you know that the division by 2 has no remainder?

**What they are testing:** whether you noticed a silent danger in whole-number division.

**How to reason:** look at what the formula stands for.

**What I say:** "By Pick's theorem, the result is a number of points. So it's a whole number, and the term before the division is even. In other words, twice the area and the number of border points are both even or both odd."

**Nuance:** you can see this directly: on one edge, the shoelace terms and the gcd don't agree one by one. Only the full sums do. So don't divide inside of the loop.

#### Does the theorem also work in three dimensions?

**What they are testing:** curiosity, and whether you know the limits of the tool.

**How to reason:** can bodies with the same points have different volumes?

**What I say:** "Not in this form. Take the tetrahedron with the corners (0,0,0), (1,0,0), (0,1,0) and (1,1,r). It contains no lattice points except its corners, but its volume is r / 6, so it grows with r. The number of points alone can't tell the volume."

**Nuance:** this example is known as the Reeve tetrahedron. There are formulas for higher dimensions, but they count the points of enlarged copies of the body too.

## 10. Follow-up questions the interviewer might ask

**"The polygon has h holes, and their corners are lattice points too."**
Subtract the holes: the points inside of the outer polygon, minus the points inside or on the border of each hole. Each part uses the same formula. O(n log C) time for n corners in total.

**"Return the total number of points, border included."**
It is (doubled + border + 2) / 2. That's the same formula with another sign. O(n log C).

**"The corners are not lattice points."**
Then the theorem doesn't apply. Go edge by edge and count the lattice points below it with a sum of rounded-down fractions, like the signed areas under the edges. This "floor sum" takes O(log C) steps per edge with an algorithm similar to Euclid's.

**"Only points with even x and even y count."**
If all corners have even coordinates too, divide everything by 2 and use the formula. Otherwise, the corners are not on the coarser lattice, and you need the floor sums from the question before.

**"Many polygons share edges, and I want the answer for each."**
Store the gcd and the shoelace term for each edge once. Each polygon then only adds stored numbers. O(1) per edge of a polygon, O(number of edges) space.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Taking the longer side as the number of border points.** Using max(|dx|, |dy|) instead of the gcd gives `4 11` for Example 1 instead of `6 8` (verified). Example 2 is right by luck, because its slanted edges have dx = dy.
- **Counting both ends of each edge.** With gcd + 1 per edge, Example 1 gives `4 12` (verified). Every corner is counted twice.
- **Confusing the sign in the theorem.** With + border instead of − border, Example 1 gives `14 8` (verified). The 14 is the total number of points.
- **Thinking that columns are few enough.** There can be 2 · 10^9 columns, even with only three corners.

### Implementation mistakes

> [!MISTAKE] Passing negative differences to `gcd`
> In Java, the rest of a division has the sign of the first number, so the gcd can become negative. Without `Math.abs`, Example 1 prints `10 0` instead of `6 8` (verified).

- **Using `int` for the results.** The border alone can have 8 · 10^9 points in a square, and the inside 4 · 10^18.
- **Taking the absolute value of the area too late.** If the corners go clockwise, `doubled` is negative. It must be positive before the border is subtracted.
- **Rounding down with a normal division in Approach 2.** For negative heights, `/` rounds up. Use `Math.floorDiv`.
- **Calculating the area as `double`.** Twice the area can have 19 digits, and the inside count must be exact.

## 12. Pattern recognition

**The pattern:** a count that is too large to do one by one, for a shape given by its corners. Get it from quantities that need only the border: an area and a gcd per edge.

**Signals in the problem statement:**

- "Lattice points" or "points with integer coordinates", with corners that are such points themselves.
- Coordinates so large that neither points nor columns can be visited.
- Inside and border are asked together, which is a hint that one helps to find the other.

**Related problems in this list:**

- [[cses-polygon-area|Polygon Area]]: the shoelace formula from the beginning.
- [[cses-point-in-polygon|Point in Polygon]]: the test for a single point, used in Approach 1.
- [[cses-common-divisors|Common Divisors]]: another problem around the greatest common divisor.
- [[cses-point-location-test|Point Location Test]]: where the products in the area formula come from.

**Takeaway:** count the border with the gcd, take the area from the corners, and let Pick's theorem give you the inside.

## 13. 60-second revision card

**Key insight:** area = inside + border / 2 − 1 for every simple polygon with lattice corners. An edge has gcd(|dx|, |dy|) border points, if one end is counted.

**Invariant:** after some edges, `border` is the number of lattice points on them without the last end point. `doubled` is the shoelace sum of these edges, up to multiples of 2^64.

**Complexity:** O(n log C) time, O(n) space for the corners.

**Code skeleton:**

```java title="Polygon Lattice Points with Pick's theorem"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        in.nextToken();
        int n = (int) in.nval;
        long[] x = new long[n + 1], y = new long[n + 1];
        for (int i = 0; i < n; i++) {
            in.nextToken();
            x[i] = (long) in.nval;
            in.nextToken();
            y[i] = (long) in.nval;
        }
        x[n] = x[0];
        y[n] = y[0];
        long doubled = 0, border = 0;
        for (int i = 0; i < n; i++) {
            doubled += x[i] * y[i + 1] - x[i + 1] * y[i];
            border += gcd(Math.abs(x[i + 1] - x[i]), Math.abs(y[i + 1] - y[i]));
        }
        System.out.println((Math.abs(doubled) - border + 2) / 2 + " " + border);
    }

    static long gcd(long a, long b) {
        return b == 0 ? a : gcd(b, a % b);
    }
}
```

The recursive `gcd` goes at most 46 calls deep.

**Main traps:**

- Absolute values for the gcd and for the area sum.
- Count one end of each edge, not both.
- inside = (doubled − border + 2) / 2, with minus border.
- `long` everywhere.

**What to say in one breath:** "I count the border edge by edge. The lattice points on an edge are gcd of dx and dy equal steps apart, and I count the start of each edge, so corners count once. Twice the area comes from the shoelace formula. Then Pick's theorem, area equals inside plus half of the border minus one, gives the inside as doubled area minus border plus two, divided by two. It's one pass over the corners, and all numbers fit into a long."
