---
problemId: cses-line-segment-intersection
title: Line Segment Intersection
source: cses
sourceUrl: https://cses.fi/problemset/task/2190
difficulty: medium
patterns: [geometry, cross-product, case-analysis]
relatedLessons: [a14-edge-cases, a2-intervals, c1-types, a1-time-complexity]
companies: []
timeToSolve: 30
---

## 1. Problem restatement

You get two line segments. The first one goes from (x1, y1) to (x2, y2), the second one from (x3, y3) to (x4, y4). Do they have at least one common point? The end points belong to the segments, so touching counts too.

There are t independent tests. Each one is a line with eight whole numbers: x1, y1, x2, y2, x3, y3, x4, y4. For each test, print `YES` or `NO`.

**Example 1** (the CSES example)

```text
Input                 Output
5                     NO
1 1 5 3 1 2 4 3       YES
1 1 5 3 1 1 4 3       YES
1 1 5 3 2 3 4 1       YES
1 1 5 3 2 4 4 1       YES
1 1 5 3 3 2 7 4
```

The first segment is always the one from (1, 1) to (5, 3). The segment of the first test runs above it. The one of the second test starts at the same point. The third and the fourth one cross it. The last one lies on the same line, and a part of both is the same.

**Example 2** (an extra example)

```text
Input                 Output
5                     YES
0 0 4 4 0 4 4 0       YES
0 0 2 2 0 4 4 0       NO
0 0 1 1 0 4 4 0       NO
0 0 2 2 3 3 5 5       YES
0 0 3 3 2 2 5 5
```

In the first three tests, the second segment is the same. The first segment gets shorter: it crosses the other one, then it ends exactly on it, then it ends before it. In the last two tests, both segments lie on one line, first with a gap and then with a common part.

**What the problem statement guarantees**

- 1 ≤ t ≤ 10^5.
- All coordinates are whole numbers from −10^9 to 10^9.
- Each segment has two different end points.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. Two crossing segments are easy to recognise on paper. The work is in the special positions: parallel, touching, on the same line.

**How to practise**

1. Set a timer for 30 minutes and talk out loud.
2. Draw all ways in which two segments can lie to each other. Try to find at least six.
3. For each drawing, write down what your program would calculate.
4. Do you need to know where the common point is? Or is it enough to know that there is one?
5. Test with both examples, and also swap the end points in your tests.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Forget the common point. Extend the first segment to a full line. It cuts the plane into two halves. Where must the two ends of the second segment be, if the second segment meets this line?

> [!HINT] Hint 2: the kind of tool you need
> The side of a point can be calculated exactly with whole numbers, with a cross product. You need it four times: both ends of each segment, compared with the line of the other segment. One special position is still open after that. Which one?

> [!HINT] Hint 3: almost the whole plan
> The segments meet if neither line has both ends of the other segment strictly on one side. This rule fails only if all four points are on one line, because then all four sides are 0. For this position, also check that the x-ranges overlap and that the y-ranges overlap. You may do this check in all cases, since segments that meet always have overlapping ranges.

**Check yourself before revealing the walkthrough**

- [ ] Both examples give the right answers
- [ ] Touching in one point is `YES`, also in the middle of a segment
- [ ] Two segments on one line with a gap are `NO`, also on a vertical line
- [ ] The order of the end points doesn't change my answer
- [ ] I don't multiply two cross products with each other

## 3. Interview script: understand the problem (≈4 min)

**Me:** The segments include their end points. So if one segment ends exactly on the other one, that's `YES`?

**Interviewer:** Yes. One common point is enough.

**Me:** Do you want to know the common point too?

**Interviewer:** No, only yes or no.

**Me:** That helps, because the common point may not have whole-number coordinates. Let me list the positions that I can think of, so that I don't miss one later.

```text
crossing     ending on it   same end    parallel   one line,    one line,
                                                   with a gap   overlapping
  \  /          \   /           /         -----
   \/            \ /           /                    ---  ---    ---====---
   /\             \           /____       -----
  /  \             \
  YES            YES          YES         NO          NO           YES
```

**Interviewer:** That's a good list. Which of them worries you?

**Me:** The last two. If all four points are on one line, there is no single crossing point. Then the question is about two ranges on this line. Can a segment be a single point?

**Interviewer:** No, the ends of a segment are always different.

**Me:** And coordinates up to a billion, so I should stay with whole numbers.

**Interviewer:** Right.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| t ≤ 10^5 | A fixed number of steps per test is fine. 800,000 numbers must be read quickly. |
| Coordinates from −10^9 to 10^9 | Cross products reach up to 8 · 10^18. They fit into `long`, but not exactly into `double`. |
| Whole-number coordinates | The answer can be found without rounding. |
| The two ends of a segment are different | Each segment has a line, so "left of the line" always has a meaning. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| End points belong to the segments | All comparisons must allow equality. |
| Only yes or no | I never need the crossing point itself. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The two segments can be identical | Nothing forbids it. The answer is `YES`. |
| The end points come in any order | A segment can go from right to left. The ranges need `min` and `max`. |

### Edge cases I will keep in mind

- Parallel segments that are not on one line, also with overlapping boxes.
- All four points on one line: with a gap, touching in one point, one inside of the other.
- The same on a vertical line, where all x are equal.
- One segment ends in the middle of the other one.
- The lines cross, but outside of a segment.
- A tiny gap between long segments.
- The largest coordinates.

## 4. Think out loud: from first idea to best solution

> "I could calculate where the two lines cross and check that this place is on both segments. With `double` that breaks for large numbers. With whole numbers it works. But I calculate a place that nobody asked for. It's enough to know on which sides the end points are."

All approaches use the **cross product** of two arrows, (ax, ay) × (bx, by) = ax · by − ay · bx. It is positive if the second arrow points to the left of the first one, negative if it points to the right, and 0 if they are parallel. [[cses-point-location-test|Point Location Test]] explains it from the beginning, with the proof that three points of this size always fit into `long`.

### Approach 1: Calculate the crossing point with `double` (wrong for large coordinates)

#### What I say out loud

> "I walk along the first segment and ask how far I must go until I meet the other line: 0 is the start, 1 is the end. If the answer is between 0 and 1 for both segments, they meet. Parallel lines need their own case, because they never meet or are the same."

#### Intuition

Every point on the first line is p1 + first · d, where d is the arrow from p1 to p2. The number `first` says how far along we are:

```text
        first = -0.5     0            0.5           1        1.5
  ----------+------------P1------------+------------P2--------+-----
                          the segment is from 0 to 1
```

The same works for the second line with p3 + second · s, where s is the arrow from p3 to p4. The crossing point is on both lines. So I look for `first` and `second` that give the same point, and check both numbers.

#### Algorithm

1. Let d = p2 − p1, s = p4 − p3, r = p3 − p1. Calculate turn = d × s.
2. If turn = 0, the arrows are parallel. If p3 isn't on the first line, answer `NO`. Otherwise all points are on one line: answer `YES` exactly if the x-ranges overlap and the y-ranges overlap.
3. Otherwise first = (r × s) / turn and second = (r × d) / turn.
4. Answer `YES` exactly if both numbers are from 0 to 1.

#### Why it is correct

At the crossing point, p1 + first · d = p3 + second · s, so first · d = r + second · s. Take the cross product of both sides with s. Since s × s = 0, the part with `second` disappears: first · (d × s) = r × s. In the same way, the cross product with d gives second · (d × s) = r × d. If turn is not 0, there is exactly one solution, and the lines cross in exactly one point. This point belongs to both segments exactly if both numbers are from 0 to 1.

If all points are on one line, both segments are ranges on this line. The line isn't both horizontal and vertical, so at least one coordinate grows or falls strictly along it. For this coordinate, the ranges overlap exactly if the segments share a point. The other coordinate then overlaps too.

**With `double`, this holds only for small numbers.** If all differences are at most 2^25, all cross products are at most 2^51. They are exact, and a fraction greater than 1 stays greater than 1 after rounding.

**For large numbers it is wrong.** Take the segments (0, 0)–(1000000000, 999999999) and (999999999, 999999998)–(1000000000, −1000000000). The second one starts a tiny step below the first one and goes down. They don't meet. But r × d is 1 and becomes 0 as `double`, so `second` becomes 0, and the program prints `YES`.

#### Dry run

Example 2.

| Test | d | s | r | turn | first | second | Output |
|---|---|---|---|---|---|---|---|
| `0 0 4 4 0 4 4 0` | (4, 4) | (4, −4) | (0, 4) | −32 | 0.5 | 0.5 | `YES` |
| `0 0 2 2 0 4 4 0` | (2, 2) | (4, −4) | (0, 4) | −16 | 1.0 | 0.5 | `YES`, at the end of segment 1 |
| `0 0 1 1 0 4 4 0` | (1, 1) | (4, −4) | (0, 4) | −8 | 2.0 | 0.5 | `NO`, behind the end of segment 1 |
| `0 0 2 2 3 3 5 5` | (2, 2) | (2, 2) | (3, 3) | 0 | – | – | one line, 0..2 and 3..5: `NO` |
| `0 0 3 3 2 2 5 5` | (3, 3) | (3, 3) | (2, 2) | 0 | – | – | one line, 0..3 and 2..5: `YES` |

#### Java code

```java title="Approach 1: the crossing point with double (wrong for large coordinates)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static StreamTokenizer in;

    public static void main(String[] args) throws IOException {
        in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int t = next();
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < t; i++) {
            long x1 = next(), y1 = next(), x2 = next(), y2 = next();
            long x3 = next(), y3 = next(), x4 = next(), y4 = next();
            out.append(meetByFractions(x1, y1, x2, y2, x3, y3, x4, y4) ? "YES" : "NO").append('\n');
        }
        System.out.print(out);
    }

    static boolean meetByFractions(long x1, long y1, long x2, long y2, long x3, long y3, long x4, long y4) {
        double dx = x2 - x1, dy = y2 - y1;              // the arrow of the first segment
        double sx = x4 - x3, sy = y4 - y3;              // the arrow of the second segment
        double rx = x3 - x1, ry = y3 - y1;              // from one start to the other start
        double turn = dx * sy - dy * sx;
        if (turn == 0) {                                // parallel
            if (dx * ry - dy * rx != 0) return false;   // two different lines
            return overlap(x1, x2, x3, x4) && overlap(y1, y2, y3, y4);
        }
        double first = (rx * sy - ry * sx) / turn;      // 0 = at p1, 1 = at p2
        double second = (rx * dy - ry * dx) / turn;     // 0 = at p3, 1 = at p4
        return 0 <= first && first <= 1 && 0 <= second && second <= 1;
    }

    /** Do the ranges a..b and c..d (given in any order) share a value? */
    static boolean overlap(long a, long b, long c, long d) {
        return Math.max(Math.min(a, b), Math.min(c, d)) <= Math.min(Math.max(a, b), Math.max(c, d));
    }

    static int next() throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

I read with `StreamTokenizer`, because `Scanner` is slow for 800,000 numbers. The answers go into one `StringBuilder`.

#### Time complexity

**O(t)**, also in the worst case. Each test needs a fixed number of arithmetic steps.

#### Space complexity

**O(1)** besides the output of O(t) characters.

#### The bridge to the next approach

> "The formulas are right, only the division and the `double` products lose digits. But I don't need the value of the fraction. I need to know if it is between 0 and 1. That's a comparison of the numerator with 0 and with the denominator, and all of them are whole numbers."

### Approach 2: Compare numerator and denominator as whole numbers

#### What I say out loud

> "A fraction a / b with a positive b is between 0 and 1 exactly if a is between 0 and b. So I leave out the division. If b is negative, I first change the sign of both."

#### Intuition

The first test of Example 1. The second segment starts at (1, 2) and runs above the first one.

```text
turn = -2     first = -3 / -2     second = -4 / -2

make the denominator positive:    3 / 2      and     4 / 2
between 0 and 2?                  3: no              4: no
```

The lines cross at 1.5 times the first segment, so behind its end. I can see that from 3 > 2, without calculating 1.5.

#### Algorithm

1. Calculate turn, first = r × s and second = r × d as `long`.
2. If turn = 0: `YES` exactly if second = 0 and both ranges overlap.
3. If turn < 0, change the signs of all three numbers.
4. `YES` exactly if 0 ≤ first ≤ turn and 0 ≤ second ≤ turn.

#### Why it is correct

It checks the same conditions as Approach 1. For a positive denominator, 0 ≤ a / b ≤ 1 is the same as 0 ≤ a ≤ b. Changing the sign of numerator and denominator doesn't change a fraction.

**Does `long` suffice?** Here the two arrows of `turn` start at different points. So the smaller bound for three points doesn't help. Each difference is at most 2 · 10^9 in size, each product at most 4 · 10^18, and the result at most 8 · 10^18. The largest `long` is about 9.22 · 10^18. The bound is really reached: for the two diagonals of the allowed square, `turn` is −8,000,000,000,000,000,000.

#### Dry run

Example 2.

| Test | turn, first, second | After the sign change | Checks | Output |
|---|---|---|---|---|
| `0 0 4 4 0 4 4 0` | −32, −16, −16 | 32, 16, 16 | 16 ≤ 32 and 16 ≤ 32 | `YES` |
| `0 0 2 2 0 4 4 0` | −16, −16, −8 | 16, 16, 8 | 16 ≤ 16 and 8 ≤ 16 | `YES` |
| `0 0 1 1 0 4 4 0` | −8, −16, −4 | 8, 16, 4 | 16 > 8 | `NO` |
| `0 0 2 2 3 3 5 5` | 0, 0, 0 | – | x: 0..2 and 3..5, no overlap | `NO` |
| `0 0 3 3 2 2 5 5` | 0, 0, 0 | – | x and y: 0..3 and 2..5 overlap | `YES` |

For the test with the tiny gap, `second` is −1 after the sign change. The program prints `NO`, which is right.

#### Java code

```java title="Approach 2: numerator and denominator as whole numbers"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static StreamTokenizer in;

    public static void main(String[] args) throws IOException {
        in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int t = next();
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < t; i++) {
            long x1 = next(), y1 = next(), x2 = next(), y2 = next();
            long x3 = next(), y3 = next(), x4 = next(), y4 = next();
            out.append(meet(x1, y1, x2, y2, x3, y3, x4, y4) ? "YES" : "NO").append('\n');
        }
        System.out.print(out);
    }

    static boolean meet(long x1, long y1, long x2, long y2, long x3, long y3, long x4, long y4) {
        long dx = x2 - x1, dy = y2 - y1, sx = x4 - x3, sy = y4 - y3, rx = x3 - x1, ry = y3 - y1;
        long turn = cross(dx, dy, sx, sy);
        long first = cross(rx, ry, sx, sy);             // first / turn = position on segment 1
        long second = cross(rx, ry, dx, dy);            // second / turn = position on segment 2
        if (turn == 0) {                                // parallel
            return second == 0 && overlap(x1, x2, x3, x4) && overlap(y1, y2, y3, y4);
        }
        if (turn < 0) {                                 // make the denominator positive
            turn = -turn;
            first = -first;
            second = -second;
        }
        return 0 <= first && first <= turn && 0 <= second && second <= turn;
    }

    static long cross(long ax, long ay, long bx, long by) {
        return ax * by - ay * bx;
    }

    /** Do the ranges a..b and c..d (given in any order) share a value? */
    static boolean overlap(long a, long b, long c, long d) {
        return Math.max(Math.min(a, b), Math.min(c, d)) <= Math.min(Math.max(a, b), Math.max(c, d));
    }

    static int next() throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(t)** in the worst case, with three cross products per test.

#### Space complexity

**O(1)** besides the output.

#### The bridge to the next approach

> "This is correct and fast. But it's hard to explain: which cross product belongs to which numerator, and when do I change signs? There's a picture with less algebra. A segment can only meet a line if it doesn't stay strictly on one side of it. Then I only need the sides of the end points, and sides I can calculate without any formula to remember."

### Approach 3: Boxes and sides (recommended)

#### What I say out loud

> "First a quick check: if the x-ranges or the y-ranges don't overlap, the segments can't meet. Then I look at sides. The two ends of the second segment must not be strictly on the same side of the first line, and the other way round. If both checks pass, the segments meet."

#### Intuition

The first segment, made longer, is a line. If both ends of the second segment are strictly on the same side, the whole second segment stays there, and they can't meet.

```text
third test of Example 2:  (0,0)-(1,1)  and  (0,4)-(4,0)

  4 | P3                     sides of P3 and P4, seen from P1 to P2:
    |    \                      P3 left (+1), P4 right (-1)    fine
  2 |       \
    |          \             sides of P1 and P2, seen from P3 to P4:
  1 |  P2         \             both right (-1, -1)            apart!
  0 |P1              P4
```

Notice that the first check alone isn't enough. The line of segment 1 passes between P3 and P4, but the segment itself is too short to get there. So both segments must be checked.

There is one position where the sides say nothing: all four points on one line. Then all four sides are 0. Here I need the ranges.

```mermaid title="The checks of Approach 3"
flowchart TD
    A{"Do the x-ranges and<br/>the y-ranges overlap?"} -->|no| N["NO"]
    A -->|yes| B{"P3 and P4 strictly on<br/>one side of line P1P2?"}
    B -->|yes| N
    B -->|no| C{"P1 and P2 strictly on<br/>one side of line P3P4?"}
    C -->|yes| N
    C -->|no| Y["YES"]
```

Notice that every question can only rule out a common point. If nothing rules it out, there is one. The proof below shows why that is true.

#### Algorithm

1. If the ranges x1..x2 and x3..x4 don't overlap, or the ranges y1..y2 and y3..y4 don't, answer `NO`.
2. Calculate the sides of p3 and p4 for the line p1p2, and the sides of p1 and p2 for the line p3p4. Each side is 1, 0 or −1.
3. Two sides are strictly the same exactly if their product is 1. Answer `YES` if side3 · side4 ≤ 0 and side1 · side2 ≤ 0, otherwise `NO`.

#### Why it is correct

**`NO` is always right.** A common point has an x in both x-ranges and a y in both y-ranges. So if a range check fails, there is no common point. And if both ends of a segment are strictly on one side of a line, every point between them is too, and no common point is possible.

**`YES` is always right.** Suppose all checks pass.

- *Not all four points are on one line.* First, the lines can't be parallel: for two different parallel lines, p3 and p4 would be strictly on the same side of the first line. So the lines cross in exactly one point X. The ends of segment 2 are not strictly on one side of line 1, so segment 2 meets line 1. The only point of line 2 on line 1 is X, so X is on segment 2. With the roles swapped, X is on segment 1. So X is a common point.
- *All four points are on one line.* On this line, at least one coordinate changes strictly. The ranges of this coordinate overlap, so the segments share a point.

So the range check is only needed for the second case. In the first case, it does no harm.

**No overflow:** each side is a cross product of three points of the square, so at most 4 · 10^18 in size. I multiply only the signs, not the cross products.

**In 20 seconds:** "A segment that doesn't stay strictly on one side of a line meets this line. If that's true both ways and the lines are different, both segments go through the one crossing point. If the lines are the same, the overlapping ranges decide. All comparisons use whole numbers."

#### Dry run

Example 2.

| Test | x-ranges | y-ranges | Sides of p3, p4 | Sides of p1, p2 | Output |
|---|---|---|---|---|---|
| `0 0 4 4 0 4 4 0` | overlap | overlap | 1, −1 | −1, 1 | `YES` |
| `0 0 2 2 0 4 4 0` | overlap | overlap | 1, −1 | −1, 0 | `YES`, p2 is on the other line |
| `0 0 1 1 0 4 4 0` | overlap | overlap | 1, −1 | −1, −1 | `NO`, p1 and p2 on one side |
| `0 0 2 2 3 3 5 5` | apart | apart | not calculated | not calculated | `NO` |
| `0 0 3 3 2 2 5 5` | overlap | overlap | 0, 0 | 0, 0 | `YES` |

#### Java code

```java title="Approach 3: boxes and sides"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static StreamTokenizer in;

    public static void main(String[] args) throws IOException {
        in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int t = next();
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < t; i++) {
            long x1 = next(), y1 = next(), x2 = next(), y2 = next();
            long x3 = next(), y3 = next(), x4 = next(), y4 = next();
            out.append(meet(x1, y1, x2, y2, x3, y3, x4, y4) ? "YES" : "NO").append('\n');
        }
        System.out.print(out);
    }

    static boolean meet(long x1, long y1, long x2, long y2, long x3, long y3, long x4, long y4) {
        if (!overlap(x1, x2, x3, x4) || !overlap(y1, y2, y3, y4)) return false;
        int side3 = side(x1, y1, x2, y2, x3, y3), side4 = side(x1, y1, x2, y2, x4, y4);
        int side1 = side(x3, y3, x4, y4, x1, y1), side2 = side(x3, y3, x4, y4, x2, y2);
        return side3 * side4 <= 0 && side1 * side2 <= 0;
    }

    /** 1 if (px, py) is left of the line from (ax, ay) to (bx, by), -1 if right, 0 if on it. */
    static int side(long ax, long ay, long bx, long by, long px, long py) {
        return Long.signum((bx - ax) * (py - ay) - (by - ay) * (px - ax));
    }

    /** Do the ranges a..b and c..d (given in any order) share a value? */
    static boolean overlap(long a, long b, long c, long d) {
        return Math.max(Math.min(a, b), Math.min(c, d)) <= Math.min(Math.max(a, b), Math.max(c, d));
    }

    static int next() throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

`overlap` takes the larger of the two starts and the smaller of the two ends. Two ranges share a value exactly if the first number is not larger than the second one. This also handles end points in any order.

#### Time complexity

**O(t)** in the worst case. Each test needs four cross products and some comparisons, about 50 simple steps. For t = 10^5 that's some million steps, far below the rough guide of 10^8 per second.

#### Space complexity

**O(1)** besides the output.

#### The bridge to the next approach

> "This is my answer. Sometimes an interviewer wants more than yes or no: is it a real crossing, or do they only touch? Then I separate the two cases."

### Alternative: Treat a crossing and touching separately

#### What I say out loud

> "Either the segments cross properly. Then the ends are strictly on different sides, both ways. Or they only touch or overlap. Then one of the four end points lies on the other segment. I check these cases one by one."

#### Intuition

```text
a real crossing         touching             overlapping

    \   /                \   /
     \ /                  \ /               P1-----P3=====P2-----P4
     / \                   \
    /   \                   \                P3 is on the line of P1P2
                                             and inside of its box
all four sides          one side is 0        all four sides are 0
are 1 or -1
```

In the overlapping picture, no single crossing point exists. But one end point always lies inside of the other segment.

#### Algorithm

1. Calculate the four sides as before.
2. If side3 · side4 < 0 and side1 · side2 < 0, answer `YES`: a real crossing.
3. Otherwise, check each end point: if its side is 0 and it lies in the box of the other segment, answer `YES`.
4. If nothing was found, answer `NO`.

#### Why it is correct

If the first check is true, both segments pass strictly through the other line, so they meet as in Approach 3.

A point is on a segment exactly if it is on the line and inside of the box around the segment. So a `YES` from step 3 is right.

No common point is missed. Suppose the segments meet, but step 2 doesn't find them. If the lines are different, no product is 1, because no segment stays strictly on one side. So one of the products is 0, and some end point has side 0. This end point is on both lines, so it is their crossing point X. The segments meet only there, so X is on the other segment. If all points are on one line and the segments overlap, look at the common part. Its left end is the start of one of the segments, and it lies on the other one.

#### Dry run

Example 2.

| Test | Sides of p3, p4 | Sides of p1, p2 | End point with side 0 and in the box | Output |
|---|---|---|---|---|
| `0 0 4 4 0 4 4 0` | 1, −1 | −1, 1 | not needed | `YES`, a real crossing |
| `0 0 2 2 0 4 4 0` | 1, −1 | −1, 0 | p2 | `YES`, touching |
| `0 0 1 1 0 4 4 0` | 1, −1 | −1, −1 | no side is 0 | `NO` |
| `0 0 2 2 3 3 5 5` | 0, 0 | 0, 0 | none in a box | `NO` |
| `0 0 3 3 2 2 5 5` | 0, 0 | 0, 0 | p3 and p2 | `YES`, overlapping |

#### Java code

```java title="Alternative: a crossing and touching separately"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static StreamTokenizer in;

    public static void main(String[] args) throws IOException {
        in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int t = next();
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < t; i++) {
            long x1 = next(), y1 = next(), x2 = next(), y2 = next();
            long x3 = next(), y3 = next(), x4 = next(), y4 = next();
            out.append(meet(x1, y1, x2, y2, x3, y3, x4, y4) ? "YES" : "NO").append('\n');
        }
        System.out.print(out);
    }

    static boolean meet(long x1, long y1, long x2, long y2, long x3, long y3, long x4, long y4) {
        int side3 = side(x1, y1, x2, y2, x3, y3), side4 = side(x1, y1, x2, y2, x4, y4);
        int side1 = side(x3, y3, x4, y4, x1, y1), side2 = side(x3, y3, x4, y4, x2, y2);
        if (side3 * side4 < 0 && side1 * side2 < 0) return true;             // a real crossing
        // Otherwise they can only touch: one end point lies on the other segment.
        return side3 == 0 && inBox(x1, y1, x2, y2, x3, y3)
            || side4 == 0 && inBox(x1, y1, x2, y2, x4, y4)
            || side1 == 0 && inBox(x3, y3, x4, y4, x1, y1)
            || side2 == 0 && inBox(x3, y3, x4, y4, x2, y2);
    }

    /** 1 if (px, py) is left of the line from (ax, ay) to (bx, by), -1 if right, 0 if on it. */
    static int side(long ax, long ay, long bx, long by, long px, long py) {
        return Long.signum((bx - ax) * (py - ay) - (by - ay) * (px - ax));
    }

    /** Is (px, py) in the box with the corners (ax, ay) and (bx, by)? */
    static boolean inBox(long ax, long ay, long bx, long by, long px, long py) {
        return Math.min(ax, bx) <= px && px <= Math.max(ax, bx) && Math.min(ay, by) <= py && py <= Math.max(ay, by);
    }

    static int next() throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(t)** in the worst case: four cross products and up to four box checks per test.

#### Space complexity

**O(1)** besides the output.

## 5. Comparison table

t = number of tests. No approach depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Crossing point with `double` | O(t) | O(t) | O(1) |
| 2. Numerator and denominator | O(t) | O(t) | O(1) |
| 3. Boxes and sides | O(t) | O(t) | O(1) |
| Alternative: crossing and touching | O(t) | O(t) | O(1) |

The output text is not counted.

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Crossing point with `double` | Gives the crossing point too | Wrong for large coordinates | If coordinates are small and you need the point |
| 2. Numerator and denominator | Exact, three cross products | Formulas and signs are easy to mix up | If you need the exact position as a fraction |
| 3. Boxes and sides | Exact, short, easy to explain | Doesn't say how they meet | The answer in an interview |
| Alternative: crossing and touching | Tells crossing from touching | Five checks instead of three | If the two cases have different answers |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. It has two helper functions, `overlap` and `side`, and both can be tested on their own.

**Is it optimal?** Yes, up to constant factors. In the worst case, essentially all coordinates must be read, so Ω(t) steps are needed.

**When another one is better in practice:** if you need the point, use Approach 2 and return first / turn as an exact fraction, or as `double` if a small error is fine. If touching and crossing mean different things, use the alternative.

**Where to stop:** after Approach 3 with its proof. Don't try to save a cross product. The time goes into reading the input anyway.

## 7. Interview script: code it and test it

### What I say while coding

> "I write `side` first. It's the sign of a cross product, so −1, 0 or 1. I return the sign and not the value, because I want to multiply two of them."

> "`overlap` works for two ranges in any order: the larger start must not be behind the smaller end."

> "In `meet`, I begin with the ranges. That's the only thing that separates two segments on the same line."

> "The comparison is 'at most 0', not 'less than 0'. A side of 0 means that an end point is on the other line, and touching counts."

### Testing out loud

**A normal case, Example 1:** the ranges overlap in all five tests. The sides of p3, p4 and of p1, p2 are:

- `1 2 4 3`: 1, 1 and −1, −1. The first pair is strictly on one side: `NO`.
- `1 1 4 3`: 0, 1 and 0, −1. Both products are 0: `YES`.
- `2 3 4 1`: 1, −1 and −1, 1: `YES`.
- `2 4 4 1`: 1, −1 and −1, 1: `YES`.
- `3 2 7 4`: four zeros, and the ranges overlap: `YES`.

Correct.

**Parallel with overlapping boxes, `0 0 4 4 3 0 4 1`:** the ranges overlap. The sides are −1, −1 and 1, 1. `NO`. Correct.

**A vertical line with a gap, `0 0 0 3 0 4 0 9`:** the x-ranges overlap, both are 0..0. The y-ranges 0..3 and 4..9 don't. `NO`. **Touching, `0 0 0 3 0 3 0 9`:** both ranges overlap, all sides are 0. `YES`. Correct.

**One inside of the other, `0 0 5 5 2 2 3 3`:** all sides are 0, the ranges overlap. `YES`. Correct.

**Ending in the middle, `0 0 4 0 2 0 2 5`:** the sides are 0, 1 and 1, −1. `YES`. Correct.

**The lines cross outside, `0 0 1 1 0 4 4 0`:** the sides are 1, −1 and −1, −1. `NO`. Correct.

**A tiny gap, `0 0 1000000000 999999999 999999999 999999998 1000000000 -1000000000`:** the sides are −1, −1 and −1, 1. `NO`. Correct.

**The largest coordinates, the two diagonals of the square:** the sides are 1, −1 and −1, 1. `YES`. Correct.

**Official tests:** all programs on this page pass the 2 CSES tests stored with this site. They are tiny, and even Approach 1 passes them. So I also compared the programs with an independent method (looking for a direction in which the shadows of the segments are apart): on all pairs of segments in a 4 × 4 grid, on 400,000 random tests, many of them almost touching, and on corner points of the allowed square.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 5 min | Touching counts, list of positions, no crossing point needed |
| Crossing point idea | 5 min | The formula in words, why `double` fails |
| Sides and boxes | 10 min | Both directions, the case of one line, the proof |
| Code | 9 min | `side`, `overlap`, `meet`, fast input |
| Test | 6 min | One test per position in the drawing |
| Challenges and follow-ups | 8 min | Many segments, the crossing point |
| Reserve | 2 min | |

**Where the time should go:** into the list of positions. If you draw it at the beginning, you have your test cases too.

**If you get stuck:**

1. Ignore touching and lines that are the same. Solve only "do they really cross?" with four sides.
2. Then take one position after the other from your drawing and look at which sides become 0.
3. If you don't remember the cross product, derive it from comparing two slopes and multiplying out.

## 9. Interviewer challenges

### About the checks

#### Why do you need the boxes at all? The sides look complete.

**What they are testing:** whether you know which case each line of your code is for.

**How to reason:** look for a position where the sides give no information.

**What I say:** "If all four points are on one line, all sides are 0, whether there is a gap or not. For `0 0 2 2 3 3 5 5`, my program without the boxes prints `YES`, and that's wrong. In all other positions the sides are enough."

**Nuance:** because they are only needed there, you could check the ranges only if all sides are 0. Doing it first is shorter, and it answers many tests with a few comparisons.

#### Both x-ranges and y-ranges overlap. Isn't that already an intersection?

**What they are testing:** whether you mix up segments and their boxes.

**How to reason:** draw a long diagonal and a short segment in the corner of its box.

**What I say:** "No, that only means that the boxes overlap. In the box from (0, 0) to (4, 4), the segment from (3, 0) to (4, 1) is in the lower right corner, and the diagonal doesn't come near it. The boxes overlap, the segments don't meet."

**Nuance:** for segments that are all horizontal or vertical, the box is the segment itself. Then the overlap check alone is right.

### About the numbers

#### Why do you multiply signs and not the cross products?

**What they are testing:** whether you see a second overflow after the first one.

**How to reason:** a cross product can have 19 digits. How large is the product of two of them?

**What I say:** "Two cross products together can have 37 digits, far beyond `long`. For the diagonals of a square from −30000 to 30000, the cross products are 3.6 · 10^9 and −3.6 · 10^9. Their product should be negative, but as `long` it becomes 5486744073709551616. The program prints `NO` for two crossing diagonals. With `Long.signum` first, I multiply only −1, 0 and 1."

**Nuance:** this mistake survives small tests. It needs coordinates of some ten thousand.

#### Can you also tell me the point where they meet?

**What they are testing:** whether you can go from the yes/no answer to a construction.

**How to reason:** use the position on the first segment as a fraction.

**What I say:** "If the lines are not parallel, the point is p1 plus first / turn times the arrow d, with first = r × s and turn = d × s. I'd keep the fraction as long as possible and round only at the end. If the lines are the same, there can be a whole common part, so I'd return its two ends."

**Nuance:** the exact coordinates are fractions with denominators up to 8 · 10^18. For exact calculations with such points you need `BigInteger`.

## 10. Follow-up questions the interviewer might ask

**"There are n segments. Do any two of them meet?"**
Move a vertical line from left to right and keep the segments under it in sorted order. Only neighbours in this order can be the first to meet (this is the algorithm of Shamos and Hoey). O(n log n) time, O(n) space, instead of O(n²) for all pairs.

**"All segments are horizontal or vertical, and I want the number of crossings."**
Also sweep from left to right: horizontal segments add and remove their y, vertical ones ask for a count in a range. [[cses-intersection-points|Intersection Points]] does this. O(n log n) time, O(n) space.

**"Is a segment completely inside of a polygon?"**
Both ends must be inside, and the segment must not really cross an edge. Touching a corner needs care: split the segment at the touching points and test the middle of each part. O(n) edge checks for each segment, plus the point tests, with n vertices.

**"One of the objects is a ray, with a start but no end."**
In Approach 2, leave out the check first ≤ turn for the ray. For parallel objects, compare positions along the line. O(1).

**"What is the distance between two segments?"**
If they meet, 0. Otherwise it is the smallest of four distances, from each end point to the other segment. O(1).

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Checking only one segment.** The line through the first segment separates p3 and p4, but the segment is too short. Without the second check, `0 0 1 1 0 4 4 0` gives `YES` instead of `NO` (verified).
- **Forgetting four points on one line.** Without the ranges, `0 0 2 2 3 3 5 5` gives `YES` instead of `NO` (verified). Example 1 doesn't show it.
- **Checking only the x-ranges.** On a vertical line, all x-ranges are the same. The y-ranges must decide.
- **Believing that overlapping boxes are enough.** With the range check alone, the first test of Example 1 gives `YES` instead of `NO` (verified).

### Implementation mistakes

> [!MISTAKE] Using "less than 0" instead of "at most 0"
> Then touching is lost. Example 1 prints `NO`, `NO`, `YES`, `YES`, `NO` instead of `NO`, `YES`, `YES`, `YES`, `YES` (verified).

- **Multiplying the cross products.** The product overflows. `-30000 -30000 30000 30000 -30000 30000 30000 -30000` gives `NO` instead of `YES` (verified).
- **Assuming x1 ≤ x2.** Segments may go to the left. Use `min` and `max` in the ranges.
- **Mixing up the points in the calls.** Each call takes a line and one point of the *other* segment. Naming the results `side1` to `side4` after the point helps.
- **Calculating with `double`.** The test with the tiny gap gives `YES` instead of `NO` in Approach 1 (verified).

## 12. Pattern recognition

**The pattern:** a yes/no question about the position of two shapes. Replace the crossing point by the sides of the corner points, and treat "all on one line" as a question about ranges.

**Signals in the problem statement:**

- "Do they intersect", "have a common point", "touch".
- Whole-number coordinates, and no question for the point itself.
- Special positions are allowed: parallel, on one line, shared end points.

**Related problems in this list:**

- [[cses-point-location-test|Point Location Test]]: the side of a point, from the beginning.
- [[cses-point-in-polygon|Point in Polygon]]: count how often a ray meets the border, with the same care for end points.
- [[cses-intersection-points|Intersection Points]]: many horizontal and vertical segments at once.
- [[cses-polygon-area|Polygon Area]]: the same formula used as an area.

**Takeaway:** draw all positions first. The four sides decide all of them except one, and there the ranges decide.

## 13. 60-second revision card

**Key insight:** segments meet exactly if their boxes overlap and neither segment lies strictly on one side of the other one's line.

**Invariant:** each check can only rule out a common point. If none does, there is one.

**Complexity:** O(t) time, O(1) space besides the output.

**Code skeleton:**

```java title="Line Segment Intersection with boxes and sides"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        in.nextToken();
        int t = (int) in.nval;
        StringBuilder out = new StringBuilder();
        long[] x = new long[4], y = new long[4];        // points 0, 1 and points 2, 3
        while (t-- > 0) {
            for (int i = 0; i < 4; i++) {
                in.nextToken();
                x[i] = (long) in.nval;
                in.nextToken();
                y[i] = (long) in.nval;
            }
            boolean meet = overlap(x) && overlap(y)
                && side(x, y, 0, 1, 2) * side(x, y, 0, 1, 3) <= 0
                && side(x, y, 2, 3, 0) * side(x, y, 2, 3, 1) <= 0;
            out.append(meet ? "YES\n" : "NO\n");
        }
        System.out.print(out);
    }

    static boolean overlap(long[] v) {
        return Math.max(Math.min(v[0], v[1]), Math.min(v[2], v[3]))
            <= Math.min(Math.max(v[0], v[1]), Math.max(v[2], v[3]));
    }

    static int side(long[] x, long[] y, int a, int b, int p) {
        return Long.signum((x[b] - x[a]) * (y[p] - y[a]) - (y[b] - y[a]) * (x[p] - x[a]));
    }
}
```

**Main traps:**

- Four points on one line: the ranges decide, in x and in y.
- "At most 0", because touching counts.
- Multiply signs, never two cross products.
- Check both segments.

**What to say in one breath:** "I don't calculate the crossing point. First, the x-ranges and the y-ranges must overlap. Then the ends of each segment must not be strictly on one side of the other line. I get each side as the sign of a cross product, in whole numbers. If the lines are different, both segments then go through the crossing point. If all points are on one line, the overlapping ranges decide."
