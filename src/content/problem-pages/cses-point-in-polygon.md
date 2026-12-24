---
problemId: cses-point-in-polygon
title: Point in Polygon
source: cses
sourceUrl: https://cses.fi/problemset/task/2192
difficulty: medium
patterns: [geometry, ray-casting, cross-product]
relatedLessons: [a14-edge-cases, a2-intervals, c1-types, a1-time-complexity]
companies: []
timeToSolve: 35
---

## 1. Problem restatement

You get a polygon with n corners, in the order in which you meet them on a walk around the border. The border never touches or crosses itself. Then you get m points. For each point, say where it is:

- `INSIDE`: strictly inside of the polygon,
- `OUTSIDE`: strictly outside,
- `BOUNDARY`: exactly on the border, on an edge or on a corner.

**Example 1** (the CSES example)

```text
Input        Output
4 3          INSIDE
1 1          OUTSIDE
4 2          BOUNDARY
3 5
1 4
2 3
3 1
1 3
```

The first four points are the corners. The point (2, 3) is in the middle of the shape. The point (3, 1) is below the lower edge. The point (1, 3) lies on the vertical edge from (1, 4) to (1, 1).

**Example 2** (an extra example)

```text
Input        Output
5 4          INSIDE
0 0          OUTSIDE
6 0          OUTSIDE
6 4          BOUNDARY
3 2
0 4
1 2
3 3
-1 2
3 2
```

This polygon looks like a crown with a notch: the corner (3, 2) points down into the shape. The point (3, 3) is in the notch, so it is outside. The point (3, 2) is the corner itself. The points (1, 2) and (−1, 2) have the same height as this corner.

**What the problem statement guarantees**

- 3 ≤ n ≤ 1000 and 1 ≤ m ≤ 1000. (The statement also has a line 3 ≤ n, m ≤ 1000, but its own tests contain m = 1.)
- All coordinates are whole numbers from −10^9 to 10^9.
- The polygon is simple: it doesn't intersect itself.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. Your eye sees the answer at once. The program only sees one edge after the other.

**How to practise**

1. Set a timer for 35 minutes and talk out loud.
2. Draw Example 2. Imagine that you are at the point (1, 2) and walk away in a straight line. What do you meet on the way?
3. What happens if your way goes exactly through a corner? Look at (1, 2) and (−1, 2).
4. How do you find out that a point is exactly on the border?
5. Test with both examples, and with a point at the height of the leftmost or rightmost corner.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Far away from the polygon, you are outside. Each time you cross the border, you change between inside and outside. So a walk from the point to a place far away tells you where you started.

> [!HINT] Hint 2: the kind of tool you need
> Walk horizontally to the right and count the edges that you cross. The number is odd exactly if you started inside. For each edge, you must know two things: does it reach over your height, and is it to the right of your point? The second question is a question about sides, so you don't need the crossing point.

> [!HINT] Hint 3: almost the whole plan
> First check for each edge if the point is on it: cross product 0 and inside of the box of the edge. Then count crossings. An edge counts if one end has y ≤ py and the other end has y > py, so a corner belongs to exactly one of two edges that pass it. An edge going up is to the right of the point if the point is on its left side. For an edge going down, it's the other way round.

**Check yourself before revealing the walkthrough**

- [ ] Both examples give the right answers
- [ ] A way through a corner is counted correctly, both when it passes the border there and when it only touches it
- [ ] Horizontal edges cause no division by zero
- [ ] The border is checked before I decide between inside and outside
- [ ] I don't use `double`, or I can say why it is safe

## 3. Interview script: understand the problem (≈4 min)

**Me:** The corners come in order, but the direction is not given?

**Interviewer:** Right, it can be clockwise or counterclockwise.

**Me:** And the polygon can have dents. So I can't check "is the point on the left side of every edge", because that only works without dents.

**Interviewer:** Correct. How would you find the answer with your finger on paper?

**Me:** I'd move my finger from the point to the outside and count how often it crosses the border. Let me try that with Example 2.

```text
 y
 4  *                 *       corners: (0,0) (6,0) (6,4) (3,2) (0,4)
    |  '           '  |
 3  |     '  N  '     |       N = (3,3) is in the notch
    |       '  '      |
 2  |  A-----*--------|--->   A = (1,2), walking to the right
    |                 |
 1  |                 |
    |                 |
 0  *-----------------*
    0  1  2  3  4  5  6  x
```

**Me:** From A, I go through the corner (3, 2) and then through the right edge. At the corner, I only touch the border. I'm inside before it and inside after it. So this corner must not count, or it must count twice. The right edge counts once.

**Interviewer:** And at other corners?

**Me:** At some corners, the border really passes from below to above. There, it must count exactly once. I need a rule that gets both right. And points on the border are a separate answer, so I check them first?

**Interviewer:** Good plan.

**Me:** Can the same point be asked twice, or a corner of the polygon?

**Interviewer:** Both can happen.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| n, m ≤ 1000 | Looking at every edge for every point is only 10^6 edge checks. No preparation is needed. |
| Coordinates from −10^9 to 10^9 | Cross products reach 4 · 10^18, fine for `long`, too many digits for `double`. |
| The polygon is simple | Each crossing changes between inside and outside. |
| Whole-number coordinates | "Exactly on the border" can be decided exactly. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| The direction is unknown | I count crossings, and an odd number is odd in both directions. |
| Dents are allowed | "On the left of all edges" is not a valid test. |
| Points can be corners | The border check must include both ends of an edge. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| Three corners in a row may lie on one line | Nothing excludes it. My rules must not need a real turn at a corner. |
| One line of output per point, in input order | This is what the example shows. |

### Edge cases I will keep in mind

- The point is a corner, on a vertical edge, or on a horizontal edge.
- The ray touches a corner from below, as in Example 2.
- The ray passes through a corner where the border goes from below to above.
- The ray runs along a horizontal edge.
- The point is on the line of an edge, but not on the edge itself.
- A point very close to a long edge.
- Large coordinates.

## 4. Think out loud: from first idea to best solution

> "I could watch the border from the point and see if it goes around me. That needs angles. Or I walk to the right and count crossings. The crossing point is a fraction, and fractions with 10^9 are dangerous. But I only need to know if the edge is to the right of me. That's a cross product again."

All approaches first check if the point is on an edge. They use the **cross product** for that: for an edge from a to b and a point p, it is positive if p is on the left side, negative if it's on the right side, and 0 if p is on the line. [[cses-point-location-test|Point Location Test]] explains it, with the proof that it fits into `long`. If it is 0, p must also lie inside of the box between a and b. Otherwise it is on the line, but behind one end.

### Approach 1: Add up the angles

#### What I say out loud

> "I stand at the point and watch somebody walk around the border. If I'm inside, I turn around once completely. If I'm outside, I turn a little to one side and back again, and in total I turn by 0."

#### Intuition

```mermaid title="Point (1, 2) in Example 2: the turns while following the border"
flowchart LR
    A["edge 1<br/>+94.8"] --> B["edge 2<br/>+43.6"] --> C["edge 3<br/>-21.8"] --> D["edge 4<br/>+116.6"] --> E["edge 5<br/>+126.9"] --> F["sum: 360 degrees<br/>INSIDE"]
```

Notice the negative turn at edge 3, where the border goes into the notch. The next edges repair it. For the point (3, 3) in the notch, the turns are 90.0, 63.4, −108.4, −108.4 and 63.4. The sum is 0.

#### Algorithm

1. For each edge from corner i to corner j, check if the point is on it. If yes, answer `BOUNDARY`.
2. Otherwise, calculate the angle between the arrows from the point to i and to j, from −180 to 180 degrees, positive for a left turn. `Math.atan2` gives this angle from the cross product and the dot product.
3. If the sum of all angles is a full turn in one direction, answer `INSIDE`. If it is 0, answer `OUTSIDE`.

#### Why it is correct

After walking around, the view direction is the same as at the beginning. So the sum is always a whole number of full turns. Move the point a little without touching the border: each angle changes only a little, so the number of full turns can't jump. It is the same for the whole outside and the same for the whole inside. Far away, the whole polygon is seen in a small angle, so the number is 0. If the point crosses an edge, the angle of this edge jumps from almost 180 to almost −180 degrees. That's one full turn. So inside of a simple polygon, the number is 1 or −1.

**Rounding does no harm here.** The cross product is calculated exactly as a `long`. It is not 0 unless the edge points straight away from the point, so the sign of each angle is right. Each angle is rounded by about 10^-15, and 1000 of them by about 10^-12. The sum only has to be compared with half a turn.

#### Dry run

Example 2, point (1, 2). "Left" is the cross product of the two arrows, "ahead" is their dot product, and angles are in degrees.

| Edge | Left | Ahead | Angle | Sum |
|---|---|---|---|---|
| (0, 0) → (6, 0) | 12 | −1 | 94.8 | 94.8 |
| (6, 0) → (6, 4) | 20 | 21 | 43.6 | 138.4 |
| (6, 4) → (3, 2) | −4 | 10 | −21.8 | 116.6 |
| (3, 2) → (0, 4) | 4 | −2 | 116.6 | 233.1 |
| (0, 4) → (0, 0) | 4 | −3 | 126.9 | 360.0 |

One full turn: `INSIDE`. The printed numbers are rounded, so 116.6 + 116.6 looks like 233.2. For the point (3, 2), the third edge already contains the point, and the answer is `BOUNDARY`.

#### Java code

```java title="Approach 1: add up the angles"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static StreamTokenizer in;

    public static void main(String[] args) throws IOException {
        in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = next(), m = next();
        long[] x = new long[n], y = new long[n];
        for (int i = 0; i < n; i++) {
            x[i] = next();
            y[i] = next();
        }
        StringBuilder out = new StringBuilder();
        for (int q = 0; q < m; q++) out.append(byAngles(x, y, next(), next())).append('\n');
        System.out.print(out);
    }

    static String byAngles(long[] x, long[] y, long px, long py) {
        double turned = 0;
        for (int i = 0; i < x.length; i++) {
            int j = (i + 1) % x.length;
            if (onEdge(x[i], y[i], x[j], y[j], px, py)) return "BOUNDARY";
            // The angle at the point p between the arrows to corner i and to corner j, with a sign
            long left = cross(px, py, x[i], y[i], x[j], y[j]);
            long ahead = (x[i] - px) * (x[j] - px) + (y[i] - py) * (y[j] - py);
            turned += Math.atan2(left, ahead);
        }
        return Math.abs(turned) > Math.PI ? "INSIDE" : "OUTSIDE";       // a full turn or none
    }

    /** Is (px, py) a point of the segment from (ax, ay) to (bx, by)? */
    static boolean onEdge(long ax, long ay, long bx, long by, long px, long py) {
        return cross(ax, ay, bx, by, px, py) == 0
            && Math.min(ax, bx) <= px && px <= Math.max(ax, bx) && Math.min(ay, by) <= py && py <= Math.max(ay, by);
    }

    /** Positive if (px, py) is left of the line from (ax, ay) to (bx, by), 0 if it is on the line. */
    static long cross(long ax, long ay, long bx, long by, long px, long py) {
        return (bx - ax) * (py - ay) - (by - ay) * (px - ax);
    }

    static int next() throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n · m)** in the worst case, with one `atan2` for each edge and point. For n = m = 1000 that's 10^6 calls. Each one costs much more than a multiplication, but a million of them is still fine for one second.

#### Space complexity

**O(n)** for the corners, besides the output.

#### The bridge to the next approach

> "It works, but angles are a detour, and I have to argue about rounding. I calculated a full angle for each edge, only to get one bit in the end: inside or outside. My finger on the paper needed less. It counted crossings."

### Approach 2: Count crossings, with the crossing point as `double` (wrong for large coordinates)

#### What I say out loud

> "I send a ray from the point to the right. Each edge that it crosses changes between outside and inside. For each edge that reaches over my height, I calculate the x of the crossing and check if it's to the right of my point."

#### Intuition

A **ray** starts at a point and goes on forever in one direction. Far to the right, it's outside of the polygon. Read backwards: with every crossing, inside and outside change. So an odd number of crossings means that the start is inside.

The corners need a rule. I treat a corner that lies exactly on the ray as if it were a tiny bit *below* the ray:

```text
 the border passes             the border touches from above
        /                          \     /
 ------*------>                -----\---/---->     the corner counts as
      /                              \ /           below the ray, so the
     /                                *            ray crosses both edges
 one edge crosses: counts 1    two edges cross: counts 2, no change
```

Notice that both pictures come out right: one crossing changes the side, two crossings don't.

#### Algorithm

1. Start with `inside = false`.
2. For each edge from i to j: if the point is on it, answer `BOUNDARY`.
3. The edge crosses the height of the ray exactly if one end has y > py and the other end hasn't.
4. In this case, calculate how far the crossing is from x_i: (py − y_i) · (x_j − x_i) / (y_j − y_i). If it is to the right of the point, flip `inside`.

#### Why it is correct

The ray at height py behaves like a ray at a height a tiny bit above py. This second ray hits no corner, because corners have whole-number heights. The point isn't on the border, so this tiny move doesn't take it from one side of the border to the other. And without corners, each crossing is a real change between inside and outside. A horizontal edge never has one end above and one end not above the ray, so there is no division by zero.

**With `double`, the comparison is only right for small numbers.** If all differences are at most 2^25, the product is exact. The crossing differs from the point by at least 2^-25, and the rounding error is at most 2^-28.

**For large numbers it is wrong.** Take the triangle (0, 0), (999999999, 1000000000), (0, 1000000000) and the point (999999998, 999999999). The crossing is at about 999999998.000000001, a little to the right of the point. As `double`, it's exactly 999999998. The program prints `OUTSIDE` instead of `INSIDE`.

#### Dry run

Example 2. The columns show the distance from x_i to the crossing and to the point.

| Point | Edge | Crossing − x_i | px − x_i | inside |
|---|---|---|---|---|
| (1, 2) | (6, 0) → (6, 4) | 0.0 | −5 | true |
| | (6, 4) → (3, 2) | −3.0 | −5 | false |
| | (3, 2) → (0, 4) | −0.0 | −2 | true |
| | (0, 4) → (0, 0) | 0.0 | 1 | true, the edge is to the left |
| (−1, 2) | (6, 0) → (6, 4) | 0.0 | −7 | true |
| | (6, 4) → (3, 2) | −3.0 | −7 | false |
| | (3, 2) → (0, 4) | −0.0 | −4 | true |
| | (0, 4) → (0, 0) | 0.0 | −1 | false |

The edge (0, 0) → (6, 0) never crosses the height 2, so it's not in the table. The corner (3, 2) counts twice for both points.

#### Java code

```java title="Approach 2: the crossing point as double (wrong for large coordinates)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static StreamTokenizer in;

    public static void main(String[] args) throws IOException {
        in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = next(), m = next();
        long[] x = new long[n], y = new long[n];
        for (int i = 0; i < n; i++) {
            x[i] = next();
            y[i] = next();
        }
        StringBuilder out = new StringBuilder();
        for (int q = 0; q < m; q++) out.append(byCrossingPoint(x, y, next(), next())).append('\n');
        System.out.print(out);
    }

    static String byCrossingPoint(long[] x, long[] y, long px, long py) {
        boolean inside = false;
        for (int i = 0; i < x.length; i++) {
            int j = (i + 1) % x.length;
            if (onEdge(x[i], y[i], x[j], y[j], px, py)) return "BOUNDARY";
            if ((y[i] > py) != (y[j] > py)) {           // one end above the ray, the other one not
                double way = (double) (py - y[i]) * (x[j] - x[i]) / (y[j] - y[i]);
                if (px - x[i] < way) inside = !inside;  // the crossing is to the right of p
            }
        }
        return inside ? "INSIDE" : "OUTSIDE";
    }

    /** Is (px, py) a point of the segment from (ax, ay) to (bx, by)? */
    static boolean onEdge(long ax, long ay, long bx, long by, long px, long py) {
        return cross(ax, ay, bx, by, px, py) == 0
            && Math.min(ax, bx) <= px && px <= Math.max(ax, bx) && Math.min(ay, by) <= py && py <= Math.max(ay, by);
    }

    /** Positive if (px, py) is left of the line from (ax, ay) to (bx, by), 0 if it is on the line. */
    static long cross(long ax, long ay, long bx, long by, long px, long py) {
        return (bx - ax) * (py - ay) - (by - ay) * (px - ax);
    }

    static int next() throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n · m)** in the worst case: 10^6 edge checks with a few operations each.

#### Space complexity

**O(n)** for the corners, besides the output.

#### The bridge to the next approach

> "The idea is right, only the division destroys digits. And why do I calculate the crossing at all? I only ask if it is to the right of my point. For an edge that goes up, this is the same as: is my point on its left side? That's the sign of the cross product, which I have already calculated for the border check."

### Approach 3: Count crossings with sides (recommended)

#### What I say out loud

> "Same ray, but no crossing point. If an edge goes up over my height, it's to the right of me exactly if I'm on its left side. If it goes down, exactly if I'm on its right side. The side is the sign of a cross product, in whole numbers."

#### Intuition

```text
 edge going up                       edge going down

       j                                  i
      /                                    \
 P   /   P is on the left side        P     \   P is on the right side
    /    of the arrow: side > 0              \  of the arrow: side < 0
   i                                          j
 ray to the right hits the edge      ray to the right hits the edge
```

Notice that both pictures show the same position: the edge is to the right of P. Only the walking direction differs, and so does the sign.

#### Algorithm

1. Start with `inside = false`.
2. For each edge from i to j: if the point is on it, answer `BOUNDARY`.
3. `up`: y_i ≤ py < y_j. `down`: y_j ≤ py < y_i. The lower end is included, the upper end isn't.
4. Calculate `side`, the cross product of the edge and the point. If the edge goes up and side > 0, or if it goes down and side < 0, flip `inside`.
5. At the end, `inside` decides.

#### Why it is correct

**The rule for corners** is the one from Approach 2: y ≤ py counts as below the ray, y > py as above. So each corner is either below or above, and never both. A ray at a height a tiny bit above py crosses exactly the same edges, and it meets no corner. So the number of crossings is odd exactly if the point is inside.

**The rule for the side:** take an edge that goes up and reaches over the height py. At this height, all places to the left of the edge are on its left side, and all places to the right are on its right side. So "the edge is to the right of P" means "P is on the left side". For an edge going down, the sides are swapped. The side can't be 0 here: the point would be on the edge, and step 2 would have found it.

**Nothing is missed at the border:** a point is on an edge exactly if it's on its line and in its box. This check runs for every edge before the decision at the end. It may flip `inside` before, but that has no effect, because the answer is returned at once.

**No overflow:** all cross products use three points from the allowed square, so they are at most 4 · 10^18 in size.

**In 20 seconds:** "A ray to the right leaves the polygon at the end. Each crossing changes inside and outside, so odd means inside. A corner on the ray counts as below it, so nothing is counted wrongly there. Whether an edge is to the right of the point is the sign of a cross product, with no division."

#### Dry run

Example 2.

| Point | Edge | Direction at height py | Side | inside |
|---|---|---|---|---|
| (1, 2) | (0, 0) → (6, 0) | – | 12 | false |
| | (6, 0) → (6, 4) | up | 20 | true |
| | (6, 4) → (3, 2) | down | −4 | false |
| | (3, 2) → (0, 4) | up | 4 | true |
| | (0, 4) → (0, 0) | down | 4 | true, not hit |
| (3, 3) | (0, 0) → (6, 0) | – | 18 | false |
| | (6, 0) → (6, 4) | up | 12 | true |
| | (6, 4) → (3, 2) | down | −3 | false |
| | (3, 2) → (0, 4) | up | −3 | false, not hit |
| | (0, 4) → (0, 0) | down | 12 | false, not hit |

`INSIDE` for (1, 2) and `OUTSIDE` for (3, 3). For (−1, 2), `inside` goes through false, true, false, true, false: `OUTSIDE`. For (3, 2), the third edge contains the point: `BOUNDARY`.

#### Java code

```java title="Approach 3: count crossings with sides"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static StreamTokenizer in;

    public static void main(String[] args) throws IOException {
        in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = next(), m = next();
        long[] x = new long[n], y = new long[n];
        for (int i = 0; i < n; i++) {
            x[i] = next();
            y[i] = next();
        }
        StringBuilder out = new StringBuilder();
        for (int q = 0; q < m; q++) out.append(locate(x, y, next(), next())).append('\n');
        System.out.print(out);
    }

    static String locate(long[] x, long[] y, long px, long py) {
        boolean inside = false;
        for (int i = 0; i < x.length; i++) {
            int j = (i + 1) % x.length;
            if (onEdge(x[i], y[i], x[j], y[j], px, py)) return "BOUNDARY";
            boolean up = y[i] <= py && py < y[j], down = y[j] <= py && py < y[i];
            long side = cross(x[i], y[i], x[j], y[j], px, py);
            // The ray to the right hits an edge going up if p is on its left, going down if p is on its right.
            if (up && side > 0 || down && side < 0) inside = !inside;
        }
        return inside ? "INSIDE" : "OUTSIDE";
    }

    /** Is (px, py) a point of the segment from (ax, ay) to (bx, by)? */
    static boolean onEdge(long ax, long ay, long bx, long by, long px, long py) {
        return cross(ax, ay, bx, by, px, py) == 0
            && Math.min(ax, bx) <= px && px <= Math.max(ax, bx) && Math.min(ay, by) <= py && py <= Math.max(ay, by);
    }

    /** Positive if (px, py) is left of the line from (ax, ay) to (bx, by), 0 if it is on the line. */
    static long cross(long ax, long ay, long bx, long by, long px, long py) {
        return (bx - ax) * (py - ay) - (by - ay) * (px - ax);
    }

    static int next() throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

I read with `StreamTokenizer` and print once at the end. With at most 4000 numbers, this is more a habit than a need.

#### Time complexity

**O(n · m)** in the worst case. For each point and each edge there are two cross products and some comparisons. That's 10^6 edge checks, some 10^7 simple steps, far below the rough guide of 10^8 per second.

#### Space complexity

**O(n)** for the corners, besides the output of O(m) lines.

#### The bridge to the next approach

> "This is my answer. There's a small change that makes it stronger: I throw away the direction of each crossing. If I keep it, I learn how often the border goes around the point."

### Alternative: Count the rounds (winding number)

#### What I say out loud

> "Same ray, same checks. But an edge going up counts +1 and an edge going down counts −1. The sum is the number of times the border goes around the point. For a simple polygon, it's 0 outside and 1 or −1 inside."

#### Intuition

This number is called the **winding number**. It is the same number of full turns as in Approach 1, but counted with whole numbers:

```text
point (1, 2) in Example 2, looking to the right

   A -------- * ------------ | ----->
        down: -1  and  up: +1      up: +1            sum: 1 round
```

Notice that the two edges at the corner (3, 2) cancel here.

#### Algorithm

1. Start with `rounds = 0`.
2. For each edge: if the point is on it, answer `BOUNDARY`.
3. If the edge goes up over the height py and side > 0, add 1. If it goes down and side < 0, subtract 1.
4. Answer `INSIDE` if `rounds` isn't 0.

#### Why it is correct

Follow the border as seen from the point. The view direction passes the ray from below to above whenever an up-edge crosses the ray, and from above to below at each down-edge. Each full turn to the left passes the ray once more upwards than downwards. So the sum is the number of full turns. By the argument from Approach 1, this is 0 outside and 1 or −1 inside of a simple polygon.

#### Dry run

Example 2.

| Point | Edge 1 | Edge 2 | Edge 3 | Edge 4 | Edge 5 | Output |
|---|---|---|---|---|---|---|
| (1, 2) | 0 | 1 | 0 | 1 | 1 | `INSIDE` |
| (3, 3) | 0 | 1 | 0 | 0 | 0 | `OUTSIDE` |
| (−1, 2) | 0 | 1 | 0 | 1 | 0 | `OUTSIDE` |
| (3, 2) | 0 | 1 | on the edge | | | `BOUNDARY` |

The table shows `rounds` after each edge.

#### Java code

```java title="Alternative: count the rounds (winding number)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static StreamTokenizer in;

    public static void main(String[] args) throws IOException {
        in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = next(), m = next();
        long[] x = new long[n], y = new long[n];
        for (int i = 0; i < n; i++) {
            x[i] = next();
            y[i] = next();
        }
        StringBuilder out = new StringBuilder();
        for (int q = 0; q < m; q++) out.append(locate(x, y, next(), next())).append('\n');
        System.out.print(out);
    }

    static String locate(long[] x, long[] y, long px, long py) {
        int rounds = 0;
        for (int i = 0; i < x.length; i++) {
            int j = (i + 1) % x.length;
            if (onEdge(x[i], y[i], x[j], y[j], px, py)) return "BOUNDARY";
            long side = cross(x[i], y[i], x[j], y[j], px, py);
            if (y[i] <= py && py < y[j] && side > 0) rounds++;          // passes on the right, going up
            if (y[j] <= py && py < y[i] && side < 0) rounds--;          // passes on the right, going down
        }
        return rounds != 0 ? "INSIDE" : "OUTSIDE";
    }

    /** Is (px, py) a point of the segment from (ax, ay) to (bx, by)? */
    static boolean onEdge(long ax, long ay, long bx, long by, long px, long py) {
        return cross(ax, ay, bx, by, px, py) == 0
            && Math.min(ax, bx) <= px && px <= Math.max(ax, bx) && Math.min(ay, by) <= py && py <= Math.max(ay, by);
    }

    /** Positive if (px, py) is left of the line from (ax, ay) to (bx, by), 0 if it is on the line. */
    static long cross(long ax, long ay, long bx, long by, long px, long py) {
        return (bx - ax) * (py - ay) - (by - ay) * (px - ax);
    }

    static int next() throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n · m)** in the worst case, the same work as Approach 3.

#### Space complexity

**O(n)** for the corners, besides the output.

## 5. Comparison table

n = number of corners, m = number of points. No approach depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Add up the angles | O(n · m), slow steps | O(n · m) | O(1) |
| 2. Crossing point with `double` | O(n · m) | O(n · m) | O(1) |
| 3. Crossings with sides | O(n · m) | O(n · m) | O(1) |
| Alternative: winding number | O(n · m) | O(n · m) | O(1) |

The corners (O(n)) are input, and the output is not counted.

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Add up the angles | No special rule for corners | Needs `atan2` and a rounding argument | To explain the idea of going around a point |
| 2. Crossing point with `double` | Close to school mathematics | Wrong for large coordinates | If coordinates are small |
| 3. Crossings with sides | Exact, only whole numbers | The rule for corners must be right | The answer in an interview |
| Alternative: winding number | Also works if the border crosses itself | One more idea to explain | If polygons may cross themselves |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. Say the three parts in this order: border first, then the ray, then the rule for corners.

**Is it optimal?** For one point, yes: in the worst case, a correct program must look at essentially every edge, which is Ω(n). For many points on the same polygon, preparation can make each question faster, O(log n) after sorting the edges into slabs or a similar structure. With n = m = 1000 this isn't needed.

**When another one is better in practice:** if the coordinates are measured values as `double`, "exactly on the border" loses its meaning. Then a version of Approach 2 with a small tolerance is normal.

**Where to stop:** after Approach 3. A million edge checks fit easily into the limit. Offer the faster version as a follow-up.

## 7. Interview script: code it and test it

### What I say while coding

> "`cross` gives me the side of a point. `onEdge` uses it: side 0 and inside of the box."

> "In the loop, I check the border first and return at once."

> "Then `up` and `down`. One end is compared with 'at most', the other one with 'less than'. This is the rule for corners. I must not make both ends the same."

> "If the edge goes up and the point is on the left, or if it goes down and the point is on the right, the ray hits it. Then I flip `inside`."

### Testing out loud

**A normal case, Example 1:** for (2, 3), only the edge (4, 2) → (3, 5) is hit: up, side 5. `INSIDE`. For (3, 1), the edge (1, 1) → (4, 2) goes up, but the side is −2, and the edge (1, 4) → (1, 1) goes down with side 6. No hit: `OUTSIDE`. For (1, 3), the last edge contains the point: `BOUNDARY`. Correct.

**Touching a corner, Example 2 with (1, 2) and (−1, 2):** the corner (3, 2) counts as below, so both of its edges are hit. They cancel. `INSIDE` and `OUTSIDE`. Correct.

**On the border of the crown, (0, 0), (6, 4), (6, 2):** two corners and a point on a vertical edge. All three are `BOUNDARY`. Correct.

**Passing a corner, the diamond `0 0`, `4 -4`, `8 0`, `4 4`:** for (1, 0), the corner (8, 0) is on the ray. The lower edge (4, −4) → (8, 0) isn't counted, because its upper end is not above the ray. The edge (8, 0) → (4, 4) is counted. One hit: `INSIDE`. For (−1, 0), the edges at (0, 0) and (8, 0) give two hits: `OUTSIDE`. (8, 0) is `BOUNDARY`, and (9, 0) is `OUTSIDE`. Correct.

**Along a horizontal edge, `0 0`, `3 0`, `3 2`, `5 2`, `5 4`, `0 4`:** the edge (3, 2) → (5, 2) is at height 2. For (1, 2), it's neither up nor down. Only (5, 2) → (5, 4) is hit: `INSIDE`. For (−1, 2), the left edge is hit too: `OUTSIDE`. (4, 2) is on the edge: `BOUNDARY`. (4, 1) is below it: `OUTSIDE`. Correct.

**On the line of an edge, but behind its end, (−1, 0) for the crown:** the side is 0 for the lower edge, but the point isn't in its box. Two edges are hit: `OUTSIDE`. Correct.

**Very close to a long edge, (999999998, 999999999) in the triangle `0 0`, `999999999 1000000000`, `0 1000000000`:** the side is 1, so the edge is hit. `INSIDE`. Correct.

**Large coordinates, the triangle `-1000000000 -1000000000`, `1000000000 -1000000000`, `1000000000 1000000000`:** (0, −1) is `INSIDE`, (0, 0) is `BOUNDARY`, (0, 1) is `OUTSIDE`. Correct.

**Official tests:** all programs on this page pass the 12 CSES tests stored with this site, even Approach 2. I also compared them with a slightly tilted ray in `BigInteger` arithmetic, which can never hit a corner: 900 random polygons with 60 points each, and polygons with 1000 corners and 1000 points.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 5 min | Dents, border as its own answer, drawing |
| Ray idea | 6 min | Odd and even, why it works |
| Corners | 8 min | Touching and passing, the rule with "at most" and "less than" |
| Sides instead of crossing points | 5 min | Up and left, down and right |
| Code | 9 min | `cross`, `onEdge`, loop |
| Test | 5 min | A touching and a passing corner, a horizontal edge |
| Challenges and follow-ups | 6 min | Many points, convex polygons |
| Reserve | 1 min | |

**Where the time should go:** into the corners. Everybody knows the ray. The interviewer waits for the question "what if it goes through a corner?".

**If you get stuck:**

1. Pretend that no corner has the height of the point. Write the solution for that.
2. Then move the ray up by a tiny bit in your mind. Which corners are now below, which ones above? This gives the rule.
3. If you mix up the sides, test one vertical edge to the right of the point, once going up and once going down.

## 9. Interviewer challenges

### About corners

#### What happens if the ray goes exactly through a corner?

**What they are testing:** the classic trap of this problem.

**How to reason:** there are two situations: the border passes the ray at the corner, or it only touches it.

**What I say:** "A corner on the ray counts as below it. If the border passes, one of the two edges reaches above the ray and the other one doesn't. So exactly one is counted. If the border touches from above, both edges are counted, and they cancel. If it touches from below, none is counted. In all three cases, the result is right."

**Nuance:** if I include both ends of each edge, the diamond gives `OUTSIDE` for (1, 0), because the corner (8, 0) is counted twice. If I exclude both ends, it isn't counted at all, and the answer is wrong again.

#### Why don't you pick a random direction for the ray? Then it hits no corner.

**What they are testing:** whether you compare an easy trick with an exact rule.

**How to reason:** how likely is a hit, and what does the random direction cost?

**What I say:** "A random direction hits a corner with a small probability, but then I need general crossings of a ray and an edge. A horizontal ray makes the checks cheap: I only compare y-values. The rule for corners is one 'less than' instead of 'at most', and it's always right."

**Nuance:** my rule is the same as a ray that is tilted or moved by an infinitely small amount. My tests use a really tilted ray, in the direction (10^10, 1).

### About the method

#### Would the ray also work if the polygon crosses itself?

**What they are testing:** whether you know what "inside" means there.

**How to reason:** think of a five-pointed star drawn in one line. Is its middle inside?

**What I say:** "Then I'd first ask for a definition. Counting odd and even says that the middle of such a star is outside, because the border goes around it twice. The winding number says 2, so not 0, and it's inside. Drawing programs offer both rules: 'even-odd' and 'non-zero'."

**Nuance:** in this problem the polygon is simple, so both rules give the same answer.

#### Why do you check the border first and not only at the end?

**What they are testing:** whether you know what your ray does for points on the border.

**How to reason:** what does the counting say for a point on a left edge, and for a point on a right edge?

**What I say:** "For points on the border, the count means nothing. In Example 1, the point (1, 3) is on the left edge, and the count alone says `INSIDE`. In the crown, the corner (6, 4) gives `OUTSIDE`. So the border needs its own exact check. The order in the loop doesn't matter, as long as a point on the border returns `BOUNDARY` in the end."

**Nuance:** the check needs both conditions, side 0 and the box. Without the box, (−1, 0) would be `BOUNDARY` for the crown, because it's on the line of the lower edge.

## 10. Follow-up questions the interviewer might ask

**"There are 10^5 points, and the polygon is convex."**
Convex means without dents. Take one corner and cut the polygon into triangles from there, like a fan. Binary search with cross products finds the right triangle. O(log n) per point, O(1) extra space.

**"The same with any simple polygon."**
Sort all points and edges by x and sweep from left to right, with the edges under the sweep line in a balanced tree. The next edge above a point tells if it is inside. O((n + m) log(n + m)) time, O(n) space.

**"How many whole-number points are inside of the polygon?"**
Don't test them one by one. The area and the points on the border are enough: [[cses-polygon-lattice-points|Polygon Lattice Points]]. O(n log C) for coordinates up to C.

**"The polygon has holes."**
Count the crossings with all borders together, the outer one and the holes. Odd still means inside. O(n) per point with n corners in total.

**"It's on a map, with longitude and latitude."**
For small regions, treat the numbers as x and y. Near the poles or across the 180° line this breaks, and you need geometry on a sphere. Point this out before coding.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Checking "left of every edge".** This works only without dents. In Example 2, the point (1, 2) is on the right side of the edge (6, 4) → (3, 2), although it's inside.
- **Forgetting corners on the ray.** Random tests with large coordinates almost never have them. Test points at the height of a corner on purpose.
- **Trusting the count for border points.** Without the border check, (1, 3) in Example 1 gives `INSIDE` instead of `BOUNDARY` (verified).

### Implementation mistakes

> [!MISTAKE] Treating both ends of an edge in the same way
> With "at most" at both ends, the diamond `0 0`, `4 -4`, `8 0`, `4 4` gives `OUTSIDE` for the point (1, 0) instead of `INSIDE`. With "less than" at both ends, it gives `OUTSIDE` too (both verified). Example 1 and Example 2 don't show either mistake.

- **Using the same sign for up and down.** With side > 0 for both, Example 1 gives `OUTSIDE` for (2, 3) and `INSIDE` for (3, 1) (verified).
- **Leaving out the box in the border check.** The point (−1, 0) gives `BOUNDARY` for the crown instead of `OUTSIDE` (verified).
- **Calculating the crossing as `double`.** The point next to the long edge gives `OUTSIDE` instead of `INSIDE` (verified).
- **Forgetting the edge from the last corner to the first one.** The border then has an opening, and rays escape through it.

## 12. Pattern recognition

**The pattern:** count how often a line from the object to the outside crosses the border. Decide each crossing with a side, and give every corner to exactly one half.

**Signals in the problem statement:**

- "Inside, outside or on the boundary" of a shape that is given by its corners.
- The shape may have dents, so there is no single simple condition.
- Whole-number coordinates, and the border is a separate answer.

**Related problems in this list:**

- [[cses-line-segment-intersection|Line Segment Intersection]]: the same side tests, for two segments.
- [[cses-point-location-test|Point Location Test]]: the cross product from the beginning.
- [[cses-polygon-area|Polygon Area]]: also one simple step per edge, and dents take care of themselves.
- [[cses-polygon-lattice-points|Polygon Lattice Points]]: counts all points of the three kinds at once.

**Takeaway:** the ray is the easy part. The rule "lower end yes, upper end no" makes it correct.

## 13. 60-second revision card

**Key insight:** a ray from the point to the right crosses the border an odd number of times exactly if the point is inside.

**Invariant:** after some edges, `inside` is true exactly if the ray has crossed an odd number of these edges. Corners on the ray count as below it.

**Complexity:** O(n · m) time, O(n) space for the corners.

**Code skeleton:**

```java title="Point in Polygon by counting crossings"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = (int) next(in), m = (int) next(in);
        long[] x = new long[n + 1], y = new long[n + 1];
        for (int i = 0; i < n; i++) {
            x[i] = next(in);
            y[i] = next(in);
        }
        x[n] = x[0];                                    // the first corner again, so no modulo
        y[n] = y[0];
        StringBuilder out = new StringBuilder();
        while (m-- > 0) {
            long px = next(in), py = next(in);
            boolean inside = false, border = false;
            for (int i = 0; i < n; i++) {
                long side = (x[i + 1] - x[i]) * (py - y[i]) - (y[i + 1] - y[i]) * (px - x[i]);
                if (side == 0 && Math.min(x[i], x[i + 1]) <= px && px <= Math.max(x[i], x[i + 1])
                    && Math.min(y[i], y[i + 1]) <= py && py <= Math.max(y[i], y[i + 1])) border = true;
                if (y[i] <= py && py < y[i + 1] && side > 0 || y[i + 1] <= py && py < y[i] && side < 0) inside = !inside;
            }
            out.append(border ? "BOUNDARY\n" : inside ? "INSIDE\n" : "OUTSIDE\n");
        }
        System.out.print(out);
    }

    static long next(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (long) in.nval;
    }
}
```

**Main traps:**

- One end with "at most", the other one with "less than".
- Up needs side > 0, down needs side < 0.
- The border check needs the side and the box.
- The edge from the last corner back to the first.

**What to say in one breath:** "First I check for each edge if the point is on it: cross product zero and inside of the edge's box. Then I send a ray to the right and count the edges it crosses. An edge counts if its lower end is at most at my height and its upper end is above it, so corners are never counted wrongly. Whether the edge is on my right is the sign of the cross product: positive for an edge going up, negative for one going down. Odd means inside."
