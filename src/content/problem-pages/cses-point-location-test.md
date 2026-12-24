---
problemId: cses-point-location-test
title: Point Location Test
source: cses
sourceUrl: https://cses.fi/problemset/task/2189
difficulty: medium
patterns: [geometry, cross-product, overflow]
relatedLessons: [c1-types, c1-operators, a14-edge-cases, a1-time-complexity]
companies: []
timeToSolve: 25
---

## 1. Problem restatement

You stand at the point p1 and look towards the point p2. The straight line through both points goes on forever in both directions. There is a third point p3. Say where p3 is, seen from you: on the left side of the line, on the right side, or exactly on the line.

The input has t independent tests. Each one is a line with six whole numbers: x1, y1, x2, y2, x3, y3. For each test, print `LEFT`, `RIGHT` or `TOUCH`.

**Example 1** (the CSES example)

```text
Input                 Output
3                     LEFT
1 1 5 3 2 3           RIGHT
1 1 5 3 4 1           TOUCH
1 1 5 3 3 2
```

You look from (1, 1) to (5, 3), so to the right and a little up. The point (2, 3) is above the line, which is your left side. The point (4, 1) is below it, which is your right side. The point (3, 2) is exactly in the middle between p1 and p2.

**Example 2** (an extra example)

```text
Input                 Output
5                     RIGHT
5 3 1 1 2 3           LEFT
5 3 1 1 7 1           LEFT
2 0 2 4 1 1           RIGHT
2 4 2 0 1 1           TOUCH
0 0 -3 0 5 0
```

The first test is the first test of Example 1 with p1 and p2 swapped. The line is the same, but you look the other way. So the same point (2, 3) is now on your right. In the third and fourth test, you look straight up and then straight down. In the last one, you look to the left, and p3 is behind you. It still lies on the line.

**What the problem statement guarantees**

- 1 ≤ t ≤ 10^5.
- All coordinates are whole numbers from −10^9 to 10^9.
- p1 and p2 are different points.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. The task sounds like school mathematics. The difficulty is to be exactly right, for all directions and for very large coordinates.

**How to practise**

1. Set a timer for 25 minutes and talk out loud.
2. Draw p1, p2 and p3 on squared paper for the first test. Then turn the paper around, so that you look in another direction.
3. Write down a rule that decides between left and right. Does it still work if you look to the left, straight up, or straight down?
4. Think about the largest numbers that your formula can produce. Which Java type can hold them?
5. Test with both examples, and with p3 equal to p1.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Move p1 to the origin in your mind: subtract its coordinates from the other two points. Now you have two arrows that start at the same place. The question is whether you must turn left or right to get from the first arrow to the second one.

> [!HINT] Hint 2: the kind of tool you need
> You could compare the slopes of the two arrows. But a slope is a fraction, and fractions bring rounding, division by zero and sign changes. Two fractions can also be compared without dividing: multiply both sides by the denominators.

> [!HINT] Hint 3: almost the whole plan
> Call the arrows (dx, dy) from p1 to p2 and (ex, ey) from p1 to p3. Calculate the cross product dx · ey − dy · ex. Positive means left, negative means right, zero means on the line. Each product can reach 4 · 10^18, so work with `long`, from the subtraction on.

**Check yourself before revealing the walkthrough**

- [ ] Both examples give the right answers
- [ ] Swapping p1 and p2 swaps `LEFT` and `RIGHT`
- [ ] A vertical line needs no special treatment, or I treated it in both directions
- [ ] I can say why my numbers don't overflow
- [ ] I can say why the sign of my formula means left or right

## 3. Interview script: understand the problem (≈3 min)

**Me:** Let me check that I have the picture right. The line has a direction, from p1 to p2. Left and right are my left and right when I walk in this direction?

**Interviewer:** Yes. The order of the two points matters.

**Me:** And the line doesn't end at p1 and p2? If p3 is far behind p2, but in the same direction, is that `TOUCH`?

**Interviewer:** Right, it's the whole line, not the part between the points.

**Me:** Then I'll draw the first example. The x-axis goes to the right and the y-axis goes up, as usual?

**Interviewer:** As usual.

```text
  y
  3 |      A         P2          P1 = (1,1)   P2 = (5,3)
  2 |         C                  A = (2,3)    above the line: LEFT
  1 |  P1        B               B = (4,1)    below the line: RIGHT
  0 +--1--2--3--4--5-- x         C = (3,2)    on the line:    TOUCH
```

**Me:** For this direction, left means above. But if I walk from P2 back to P1, my left hand points down. So "above the line" is not the same as "left". I must be careful with that.

**Interviewer:** Good. What about the size of the numbers?

**Me:** Coordinates go up to a billion, so differences go up to two billion. If I multiply two of them, I'm at 4 · 10^18. That's close to the end of `long`. I'll calculate that exactly before I write the code. Can p3 be equal to p1 or p2?

**Interviewer:** Yes, that can happen. What would you print?

**Me:** `TOUCH`, because both points lie on the line.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| t ≤ 10^5 | Each test needs only a few steps, so speed is no problem. But 600,000 numbers must be read quickly. |
| Coordinates from −10^9 to 10^9 | Products of differences reach 4 · 10^18. `int` is far too small, and `double` can't hold them exactly. |
| Coordinates are whole numbers | An exact answer without any rounding is possible. |
| p1 ≠ p2 | There is always exactly one line and one direction. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Left and right depend on the direction from p1 to p2 | "Above" and "below" are not enough. |
| The line has no ends | I only check the side, not whether p3 is between the points. |
| p3 may be equal to p1 or p2 | The second arrow can be (0, 0). A formula with a slope would divide by zero. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The y-axis points up | On a computer screen it often points down, and then left and right are swapped. |
| The three words are printed in capital letters, one per line | This is what the example shows. |

### Edge cases I will keep in mind

- A vertical line, looking up and looking down.
- A direction to the left, where above and left are opposite.
- p3 equal to p1, or equal to p2.
- p3 on the line, but outside of the part between p1 and p2.
- A point very close to a long line, where rounding would hide the difference.
- The largest possible products.

## 4. Think out loud: from first idea to best solution

> "Left or right sounds like comparing two slopes. I can do that with fractions, but then I have special cases and rounding. If I multiply by the denominators, the rounding is gone. And if I look at what is left, one single formula remains, and its sign is the answer in all directions."

### Approach 1: Compare the slopes with `double` (wrong for large coordinates)

#### What I say out loud

> "I compare how steep the line is with how steep the way from p1 to p3 is. If the way to p3 is steeper and both go to the right, then p3 is above the line, so on the left. I need extra cases for vertical directions and for directions to the left."

#### Intuition

The **slope** of an arrow says how much it goes up for one step to the right: height divided by width. Let (dx, dy) be the arrow from p1 to p2, and (ex, ey) the arrow from p1 to p3.

In the first test, the line has the slope 2 / 4 = 0.5. The arrow to p3 has the slope 2 / 1 = 2. It is steeper, so p3 is above the line.

That is only half of the truth. An arrow to the left has the same slope as the opposite arrow to the right. So the code must also look at the directions.

```mermaid title="The decisions that a comparison of slopes needs"
flowchart TD
    A{"dx = 0?"} -->|"yes, vertical line"| B["look at the sign of ex,<br/>swap if dy is negative"]
    A -->|no| C{"ex = 0?"}
    C -->|"yes, p3 above or below p1"| D["look at the sign of ey,<br/>swap if dx is negative"]
    C -->|no| E{"dx and ex have<br/>the same sign?"}
    E -->|yes| F["steeper means LEFT"]
    E -->|no| G["steeper means RIGHT"]
```

Notice how many cases there are for such a small question. Each one is a chance for a mistake.

#### Algorithm

1. If dx = 0, the line is vertical. Looking up, a point with a smaller x is on the left. Looking down, it is on the right.
2. If ex = 0, p3 is directly above or below p1, or equal to p1. Looking to the right, above is on the left. Looking to the left, it is the other way round.
3. Otherwise, calculate both slopes and compare them. If dx and ex have the same sign, a steeper arrow is on the left. If the signs differ, it is on the right.

#### Why it is correct

It is correct as long as the comparison of the two slopes is correct. If both arrows go to the right, the steeper one ends higher over the same x, and above is on the left. If both go to the left, two things change at once: a larger slope now means lower, and left now means below. So the rule stays the same. If only one of them goes to the left, only one of the two things changes, and the rule flips.

**When is the comparison correct?** A `double` has 53 bits for its digits, so a division result is rounded by a factor of at most about 2^-53. Two different fractions dy/dx and ey/ex have a relative distance of at least 1 / |dy · ex|, because after multiplying by the denominators they are two different whole numbers. If all differences are at most 2^25 (about 33 million), this distance is at least 2^-50, so rounding can't hide it. Two equal fractions always give the same `double`, since both are the rounding of the same number.

**For larger numbers it is wrong.** Take p1 = (0, 0), p2 = (1000000000, 999999999) and p3 = (999999999, 999999998). The slopes are different, but both become `0.999999999` as `double`. The program prints `TOUCH`. The right answer is `RIGHT`.

#### Dry run

Example 2.

| Test | (dx, dy) | (ex, ey) | Slope of the line | Slope to p3 | Decision | Output |
|---|---|---|---|---|---|---|
| `5 3 1 1 2 3` | (−4, −2) | (−3, 0) | 0.5 | −0.0 | less steep, same direction | `RIGHT` |
| `5 3 1 1 7 1` | (−4, −2) | (2, −2) | 0.5 | −1.0 | less steep, opposite directions: swap | `LEFT` |
| `2 0 2 4 1 1` | (0, 4) | (−1, 1) | not used | not used | vertical, up, ex is negative | `LEFT` |
| `2 4 2 0 1 1` | (0, −4) | (−1, −3) | not used | not used | vertical, down, ex is negative | `RIGHT` |
| `0 0 -3 0 5 0` | (−3, 0) | (5, 0) | −0.0 | 0.0 | equal | `TOUCH` |

The last row shows a small trap. `double` has two zeros, 0.0 and −0.0. `Double.compare` treats them as different, so the code adds 0.0 first, which turns −0.0 into 0.0.

#### Java code

```java title="Approach 1: compare the slopes with double (wrong for large coordinates)"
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
            int x1 = next(), y1 = next(), x2 = next(), y2 = next(), x3 = next(), y3 = next();
            int side = compareSlopes(x2 - x1, y2 - y1, x3 - x1, y3 - y1);
            out.append(side > 0 ? "LEFT" : side < 0 ? "RIGHT" : "TOUCH").append('\n');
        }
        System.out.print(out);
    }

    /** 1 = left, -1 = right, 0 = on the line. */
    static int compareSlopes(int dx, int dy, int ex, int ey) {
        if (dx == 0) {                                  // the line is vertical
            return dy > 0 ? Integer.signum(-ex) : Integer.signum(ex);
        }
        if (ex == 0) {                                  // p3 is straight above or below p1
            return dx > 0 ? Integer.signum(ey) : Integer.signum(-ey);
        }
        double line = (double) dy / dx, toPoint = (double) ey / ex;
        int steeper = Double.compare(toPoint + 0.0, line + 0.0);   // + 0.0 turns -0.0 into 0.0
        return (dx > 0) == (ex > 0) ? steeper : -steeper;
    }

    static int next() throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

I read with `StreamTokenizer`, because `Scanner` is slow for 600,000 numbers. All answers go into one `StringBuilder` and are printed once.

#### Time complexity

**O(t)**, also in the worst case. Each test needs a fixed number of steps: two divisions and a few comparisons. For t = 10^5 this is far below the rough guide of 10^8 simple steps per second. Most of the time goes into reading.

#### Space complexity

**O(1)** besides the output. The output text needs O(t).

#### The bridge to the next approach

> "The speed is fine, but the division makes it wrong. The slopes are fractions of whole numbers, and I only want to compare them. For that I don't have to divide: a/b < c/d can be checked by multiplying both sides by b and d. Then everything stays a whole number. I only have to watch the signs."

### Approach 2: Multiply instead of dividing, with `BigInteger`

#### What I say out loud

> "I ask whether p3 is above or below the line. The line reaches the height dy · ex / dx at the place of p3. I compare ey with that. To avoid the fraction, I multiply both sides by dx. If dx is negative, the comparison turns around. With `BigInteger` I don't have to think about overflow."

#### Intuition

Start at p1. The line climbs dy over a width of dx. So over a width of ex it climbs dy · ex / dx. Compare this height with ey, the height of p3:

```text
first test: (dx, dy) = (4, 2)   (ex, ey) = (1, 2)

ey                 >   dy * ex / dx          is p3 above the line?
2                  >   2 * 1 / 4 = 0.5       yes

ey * dx            >   dy * ex               the same, without a fraction
8                  >   2                     yes
```

Notice that the second comparison only uses whole numbers. There is nothing to round.

#### Algorithm

1. If dx = 0, treat the vertical line as before.
2. Calculate `point = ey * dx` and `line = dy * ex` with `BigInteger`.
3. If dx is positive, p3 is above the line exactly if `point > line`. If dx is negative, exactly if `point < line`.
4. Looking to the right, above is left. Looking to the left, above is right.

#### Why it is correct

Multiplying both sides of a comparison by the same positive number keeps it. Multiplying by a negative number turns it around. Step 3 does exactly this. `BigInteger` has no size limit, so both products are exact.

Step 4 is about the walking direction. If I walk to the right, my left hand points up. If I walk to the left, it points down.

The special case ex = 0 has disappeared, because nothing is divided by ex.

#### Dry run

Example 2.

| Test | (dx, dy) | (ex, ey) | point = ey · dx | line = dy · ex | p3 is … | Output |
|---|---|---|---|---|---|---|
| `5 3 1 1 2 3` | (−4, −2) | (−3, 0) | 0 | 6 | above (0 < 6, and dx < 0) | `RIGHT` |
| `5 3 1 1 7 1` | (−4, −2) | (2, −2) | 8 | −4 | below (8 > −4, and dx < 0) | `LEFT` |
| `2 0 2 4 1 1` | (0, 4) | (−1, 1) | not used | not used | vertical, up | `LEFT` |
| `2 4 2 0 1 1` | (0, −4) | (−1, −3) | not used | not used | vertical, down | `RIGHT` |
| `0 0 -3 0 5 0` | (−3, 0) | (5, 0) | 0 | 0 | on the line | `TOUCH` |

For the large test that broke Approach 1, the products are 999999998000000000 and 999999998000000001. They differ by 1, and the program prints `RIGHT`.

#### Java code

```java title="Approach 2: multiply instead of dividing, with BigInteger"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.math.BigInteger;

public class Main {
    static StreamTokenizer in;

    public static void main(String[] args) throws IOException {
        in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int t = next();
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < t; i++) {
            int x1 = next(), y1 = next(), x2 = next(), y2 = next(), x3 = next(), y3 = next();
            int side = side(x2 - x1, y2 - y1, x3 - x1, y3 - y1);
            out.append(side > 0 ? "LEFT" : side < 0 ? "RIGHT" : "TOUCH").append('\n');
        }
        System.out.print(out);
    }

    /** 1 = left, -1 = right, 0 = on the line. */
    static int side(int dx, int dy, int ex, int ey) {
        if (dx == 0) {                                  // the line is vertical
            return dy > 0 ? Integer.signum(-ex) : Integer.signum(ex);
        }
        // Is ey above the height dy * ex / dx of the line? Both sides are multiplied by dx.
        BigInteger point = BigInteger.valueOf(ey).multiply(BigInteger.valueOf(dx));
        BigInteger line = BigInteger.valueOf(dy).multiply(BigInteger.valueOf(ex));
        int above = dx > 0 ? point.compareTo(line) : line.compareTo(point);
        return dx > 0 ? above : -above;                 // walking to the left, "above" is on the right
    }

    static int next() throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

The differences still fit into `int`: they are at most 2,000,000,000, and the largest `int` is 2,147,483,647.

#### Time complexity

**O(t)** in the worst case. The numbers have at most 62 bits, so each `BigInteger` operation has a fixed cost. It creates six objects per test, 600,000 in total. That is no problem here.

#### Space complexity

**O(1)** besides the output. The `BigInteger` objects are garbage after each test.

#### The bridge to the next approach

> "Now it's exact. But look at steps 3 and 4 for a negative dx: I swap once because of the multiplication, and once more because of the walking direction. Two swaps cancel. So 'point > line' means left in both cases. I don't need the cases at all, only the sign of point − line. Maybe even the vertical line fits in. And if I check the size of the products, I may not need `BigInteger` either."

### Approach 3: The cross product (recommended)

#### What I say out loud

> "I take the arrow from p1 to p2 and the arrow from p1 to p3. I calculate dx · ey − dy · ex. This is called the cross product. If it's positive, p3 is on the left. If it's negative, p3 is on the right. Zero means on the line. The products are at most 4 · 10^18, so `long` is enough."

#### Intuition

In Approach 2, the two swaps for a negative dx cancel. What remains is one formula:

```text
cross  =  dx * ey  -  dy * ex

   cross > 0               cross = 0                cross < 0
   P3 on the left          P3 on the line           P3 on the right

        P3
       /
     P1 -------> P2      P1 ---> P2 --- P3        P1 -------> P2
                                                    \
                                                     P3
```

It helps to see where this formula comes from without any slope. Turn the arrow (dx, dy) by a quarter turn to the left. You get the arrow (−dy, dx). It points exactly to your left side.

```text
arrow (4, 2)                 quarter turn to the left: (-2, 4)

      (-2,4) .
              \
               \          . (4,2)
                \     . '
                 P1 '
```

From p1, you can reach every point of the plane by walking some way along the line, and then some way in this left direction. The second part decides the side: forwards is left, backwards is right, nothing is on the line. The cross product measures this second part, and it ignores the first one. The proof below shows it.

#### Algorithm

1. dx = x2 − x1, dy = y2 − y1, ex = x3 − x1, ey = y3 − y1, all as `long`.
2. cross = dx · ey − dy · ex.
3. Print `LEFT` if cross > 0, `RIGHT` if cross < 0, and `TOUCH` if cross = 0.

#### Why it is correct

**The sign is the side.** Write the arrow to p3 as s times the arrow along the line plus r times the arrow to the left:

- (ex, ey) = s · (dx, dy) + r · (−dy, dx).

This is possible for every point, since the two arrows are perpendicular and not zero. Then p3 is on the left if r > 0, on the right if r < 0, and on the line if r = 0. Now put ex = s·dx − r·dy and ey = s·dy + r·dx into the formula:

- dx · ey − dy · ex = s·dx·dy + r·dx² − s·dx·dy + r·dy² = r · (dx² + dy²).

The parts with s cancel. And dx² + dy² is positive, because p1 ≠ p2. So the cross product has exactly the sign of r. This argument has no cases. It works for vertical lines, for all directions, and for p3 = p1.

**Nothing overflows.** Each difference is at most 2 · 10^9 in size. So each product is at most 4 · 10^18, and the difference of two such products is at most 8 · 10^18. The largest `long` is 9,223,372,036,854,775,807, about 9.22 · 10^18. So it fits, even in the worst case.

**The real maximum is only half as large.** The cross product is twice the area of the triangle p1, p2, p3 (see the picture below). A triangle inside a square covers at most half of the square. The square of allowed points has the side 2 · 10^9, so the cross product is at most 4 · 10^18. I ran all combinations of corner points, and the largest value was 4,000,000,000,000,000,000. The limit 8 · 10^18 can be reached if the two arrows start at different points, as on some other geometry pages.

**In 20 seconds:** "The cross product of the two arrows is the distance of p3 to the left of the line, times the length of the arrow. So its sign is the side. It uses only whole numbers, and with coordinates up to a billion it stays below 8 · 10^18, which fits into a `long`."

**A second meaning: area.** The size of the cross product is the area of the parallelogram between the two arrows. For (4, 2) and (1, 2):

```text
 y                                      corners marked with *
 4 +-----+--------------------*         (0,0) (4,2) (5,4) (1,2)
   |  R  |  triangle   . '   /|
   |     |      . '         / |
 2 +-----*               *----+         box          5 * 4        = 20
   |    /          . '   |    |         two boxes R  2 * (1 * 2)  =  4
   |  /     . '          | R  |         upper and lower triangle  =  8
 0 *---------------------+----+         left and right triangle   =  2
   0     1               4    5         rest: 20 - 4 - 8 - 2      =  6
```

The upper and the lower triangle are equal halves of a 4 × 2 box. The left and the right triangle are equal halves of a 1 × 2 box. The rest is the parallelogram, and 6 is also the cross product 4 · 2 − 2 · 1. With letters, the same calculation is (dx + ex) · (dy + ey) − 2 · ex · dy − dx · dy − ex · ey, and that is dx · ey − dy · ex. The triangle between the arrows is half of it. The other pages of this topic use this meaning, for example [[cses-polygon-area|Polygon Area]].

#### Dry run

Example 2.

| Test | (dx, dy) | (ex, ey) | dx · ey | dy · ex | cross | Output |
|---|---|---|---|---|---|---|
| `5 3 1 1 2 3` | (−4, −2) | (−3, 0) | 0 | 6 | −6 | `RIGHT` |
| `5 3 1 1 7 1` | (−4, −2) | (2, −2) | 8 | −4 | 12 | `LEFT` |
| `2 0 2 4 1 1` | (0, 4) | (−1, 1) | 0 | −4 | 4 | `LEFT` |
| `2 4 2 0 1 1` | (0, −4) | (−1, −3) | 0 | 4 | −4 | `RIGHT` |
| `0 0 -3 0 5 0` | (−3, 0) | (5, 0) | 0 | 0 | 0 | `TOUCH` |

The products are the same as in Approach 2, but no row needs a special case. The vertical lines go through the same formula.

#### Java code

```java title="Approach 3: the cross product"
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
            long x1 = next(), y1 = next(), x2 = next(), y2 = next(), x3 = next(), y3 = next();
            long cross = cross(x2 - x1, y2 - y1, x3 - x1, y3 - y1);
            out.append(cross > 0 ? "LEFT" : cross < 0 ? "RIGHT" : "TOUCH").append('\n');
        }
        System.out.print(out);
    }

    /** Positive if the arrow (ex, ey) points to the left of the arrow (dx, dy). */
    static long cross(long dx, long dy, long ex, long ey) {
        return dx * ey - dy * ex;
    }

    static int next() throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

The coordinates are stored as `long` directly after reading. So all subtractions and multiplications are done in `long`.

#### Time complexity

**O(t)** in the worst case: four subtractions, two multiplications and one more subtraction per test. That's below a million arithmetic steps for t = 10^5. Reading 600,000 numbers costs more than that.

#### Space complexity

**O(1)** besides the output, which needs O(t) characters.

## 5. Comparison table

t = number of tests. No approach depends on chance, so the expected and the worst-case time are the same.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Slopes with `double` | O(t) | O(t) | O(1) |
| 2. Multiply with `BigInteger` | O(t) | O(t) | O(1) |
| 3. Cross product | O(t) | O(t) | O(1) |

The output text is not counted. The approaches don't differ in speed class, but in correctness and in the number of cases.

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Slopes with `double` | Close to school mathematics | Wrong for large coordinates, four cases | As the first idea that you then criticise |
| 2. Multiply with `BigInteger` | Exact for coordinates of any size | Two cases left, more objects | If coordinates don't fit the bound for `long` |
| 3. Cross product | Exact, one formula, no cases | You must check the size of the products | The answer in an interview |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. Tell the way to it in one sentence: comparing slopes, but multiplied out.

**Is it optimal?** Yes. In the worst case, a correct program must read essentially all coordinates, so Ω(t) steps are needed, and this program uses O(t).

**When another one is better in practice:** if coordinates can be larger than about 1.07 · 10^9 (half of 2^31), the simple bound for `long` is no longer enough. Then use `BigInteger`, or a quick `double` test first with `BigInteger` only for results near zero.

**Where to stop:** after the formula and its bound. There is nothing left to speed up. Use the remaining time to explain why the sign is the side.

## 7. Interview script: code it and test it

### What I say while coding

> "I store the coordinates as `long`. Then I can't forget a cast later."

> "Both arrows start at p1. The first one goes to p2, the second one to p3. The order matters: dx times ey minus dy times ex."

> "I put it into a function `cross`. The next geometry task will need it again."

> "Three answers, by the sign. I check the sign convention with a point I know: looking to the right along the x-axis, a point above has a positive result, and it is on the left."

### Testing out loud

**A normal case, Example 1:** the first arrow is (4, 2) in all tests. For (2, 3), the second arrow is (1, 2): 4 · 2 − 2 · 1 = 6, `LEFT`. For (4, 1), it's (3, 0): 0 − 6 = −6, `RIGHT`. For (3, 2), it's (2, 1): 4 − 4 = 0, `TOUCH`. Correct.

**A vertical line, `2 0 2 4 1 1` and `2 4 2 0 1 1`:** the results are 4 and −4. Looking up, the point is on the left. Looking down, it's on the right. Correct.

**A direction to the left, `5 3 1 1 2 3`:** the result is 0 − 6 = −6, `RIGHT`. The point is above the line, but I look to the left. Correct.

**p3 equal to p1, `1 1 5 3 1 1`:** the second arrow is (0, 0), so the result is 0. `TOUCH`. **p3 equal to p2, `1 1 5 3 5 3`:** 8 − 8 = 0. `TOUCH`. Correct.

**On the line, but outside, `1 1 5 3 9 5` and `1 1 5 3 -3 -1`:** 16 − 16 = 0 and −8 − (−8) = 0. Both are `TOUCH`. Correct.

**Very close to a long line, `0 0 1000000000 999999999 999999999 999999998`:** the products are 999999998000000000 and 999999998000000001. The result is −1, `RIGHT`. Correct.

**The largest product, `-1000000000 -1000000000 1000000000 -1000000000 1000000000 1000000000`:** the arrows are (2 · 10^9, 0) and (2 · 10^9, 2 · 10^9). The result is 4 · 10^18, `LEFT`. Correct.

**Official tests:** all programs on this page pass the 2 CSES tests stored with this site, each with one small set of points. That says little, because even the wrong Approach 1 passes them. So I compared the programs with a `BigInteger` determinant: on all positions in a 5 × 5 grid, on 400,000 random tests, many of them close to the line, and on corner points of the allowed square.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 4 min | Direction, line without ends, p3 = p1 |
| Slopes and their problems | 6 min | Vertical lines, rounding, one failing example |
| Cross product | 9 min | Multiply out, the signs cancel, why the sign is the side |
| Size of the numbers | 4 min | 8 · 10^18 against 9.22 · 10^18 |
| Code | 7 min | Fast reading, `cross`, three outputs |
| Test | 5 min | Example 1, a vertical line, p3 = p1 |
| Challenges and follow-ups | 8 min | Segments, other uses of the formula |
| Reserve | 2 min | |

**Where the time should go:** into the reason for the formula. The code is short. An interviewer wants to hear why the sign means left or right.

**If you get stuck:**

1. Take p1 = (0, 0) and p2 = (1, 0). Which simple rule says left or right? Then p2 = (0, 1). A formula must agree with both.
2. If you don't remember the order in the cross product, test it with these two arrows: from (1, 0) to (0, 1) is a left turn, so 1 · 1 − 0 · 0 = 1 must be positive.
3. If you only have the slopes, write them as a comparison of fractions and multiply by the denominators.

## 9. Interviewer challenges

### About the numbers

#### Why not use `double`? It has a much larger range than `long`.

**What they are testing:** whether you know the difference between range and precision.

**How to reason:** how many digits can a `double` hold exactly? And how many digits do the products have?

**What I say:** "A `double` can store numbers up to 10^308, but only with 53 bits, so about 16 digits. The products here have up to 19 digits. For p2 = (1000000000, 999999999) and p3 = (999999999, 999999998), the two products differ by 1. As `double`, both become the same number, and the difference is 0. I'd print `TOUCH`, but the right answer is `RIGHT`."

**Nuance:** if the coordinates are small, for example below 10^7, the products are below 2^53 and `double` is exact too. If the coordinates themselves are measured values with an error, an exact calculation doesn't help much, and you need a tolerance.

#### How sure are you that `long` is enough?

**What they are testing:** whether you calculate the bound or hope.

**How to reason:** go step by step: size of a coordinate, of a difference, of a product, of the difference of two products.

**What I say:** "A coordinate is at most 10^9 in size, a difference at most 2 · 10^9, a product at most 4 · 10^18. The two products can have different signs, so their difference is at most 8 · 10^18. The largest `long` is about 9.22 · 10^18. It fits, but only by a small margin."

**Nuance:** for three points in the square, the exact maximum is 4 · 10^18, since it's twice the area of a triangle. If I don't want to subtract at all, I can compare the products with `Long.compare(dx * ey, dy * ex)`. That needs only the bound for one product.

### About the formula

#### What does the number itself mean, not only its sign?

**What they are testing:** whether the formula is more than a trick to you.

**How to reason:** use the picture of the parallelogram, or the r from the proof.

**What I say:** "Its size is the area of the parallelogram between the two arrows, so twice the area of the triangle p1, p2, p3. If I divide it by the length of the first arrow, I get the distance of p3 from the line."

**Nuance:** there is also the **dot product** dx · ex + dy · ey. It is positive if p3 is in front of you, negative if it is behind you, and zero if it is exactly beside you. Cross product and dot product answer different questions.

#### Does it matter which point both arrows start from?

**What they are testing:** whether you can change the formula without breaking the sign.

**How to reason:** what happens to the cross product if you swap two points?

**What I say:** "All three points can be the start, as long as I go around in the same order. The side of p3 seen from p1 to p2 is the same as the side of p1 seen from p2 to p3. But if I swap two points, the sign changes. For the first test I get −6 instead of 6 if I swap the two arrows."

**Nuance:** this is why Example 2 starts with a swapped test. A wrong order is right for every `TOUCH`, so tests with points on the line don't find this mistake.

## 10. Follow-up questions the interviewer might ask

**"Is p3 between p1 and p2, not only on the line?"**
First check that the cross product is 0. Then check that x3 is between x1 and x2, and that y3 is between y1 and y2, all with equality allowed. O(1) time and space.

**"Do two segments cross?"**
Look at the sides: the ends of one segment must be on different sides of the other one, and the other way round. [[cses-line-segment-intersection|Line Segment Intersection]] treats this, including touching segments. O(1) per pair.

**"Is a point inside of a triangle?"**
Walk around the triangle and calculate the side of the point for each of the three edges. It is inside if all three have the same sign, and on the border if one is 0 and the others don't differ in sign. O(1). For any polygon, see [[cses-point-in-polygon|Point in Polygon]].

**"The coordinates go up to 10^18."**
Then the differences may not even fit into `long`, and the products need about 122 bits. Use `BigInteger` for everything. It stays O(1) per test as long as the number of bits is fixed.

**"Sort many points by their angle around p1."**
Use the cross product as the comparison: a comes before b if it is a left turn from a to b. This only works if all points lie within half a turn. Otherwise, first split them into an upper and a lower half. O(n log n) time.

**"How far is p3 from the line?"**
Divide the size of the cross product by the length of the arrow from p1 to p2, the square root of dx² + dy². The result is not a whole number, so here `double` is fine. O(1).

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Using "above" as "left".** This is only right if you look to the right. In the first test of Example 2, the point is above the line and on the right.
- **Comparing slopes without looking at the directions.** Without the swap in Approach 1, `5 3 1 1 7 1` gives `RIGHT` instead of `LEFT` (verified). Example 1 doesn't show it.
- **Calculating the point of the line at x3 and comparing with `==`.** The line from (0, 0) to (7, 9) goes through (21, 27). But `9.0 / 7 * 21` is `27.000000000000004` in Java (verified). So even small numbers go wrong.
- **Believing that p3 must be between p1 and p2.** The line has no ends.

### Implementation mistakes

> [!MISTAKE] Multiplying as `int`
> For p1 = (0, 0), p2 = (50000, 0) and p3 = (0, 50000), the product 2,500,000,000 doesn't fit into `int`. It becomes −1794967296, and the program prints `RIGHT` instead of `LEFT` (verified). Writing `long cross = dx * ey - dy * ex` with `int` variables doesn't help, because the multiplication is done before the result is widened.

- **Swapping the two arrows.** `ex * dy - ey * dx` has the opposite sign. Example 1 prints `RIGHT`, `LEFT`, `TOUCH` (verified).
- **Calculating the cross product with `double`.** For the point close to the long line, the result is `0.0` instead of −1 (verified).
- **Dividing by zero without noticing.** With `double`, a vertical line gives the slope `Infinity`, and p3 = p1 gives `NaN`. There is no exception, only a wrong comparison.
- **Printing after each test with `System.out.println`.** It is usually slow for 10^5 lines. Collect the output first.

## 12. Pattern recognition

**The pattern:** a question about left, right, between or inside, with whole-number coordinates. Answer it with the sign of a cross product, without division and without angles.

**Signals in the problem statement:**

- Points with whole-number coordinates and a yes/no answer or a side, not a measured length.
- Words such as "left", "right", "touches", "on the line", "turn", "inside".
- Coordinates up to 10^9: large enough to break `double`, and still small enough for `long`.

**Related problems in this list:**

- [[cses-line-segment-intersection|Line Segment Intersection]]: four side tests decide if two segments meet.
- [[cses-polygon-area|Polygon Area]]: the same formula, used as an area with a sign.
- [[cses-point-in-polygon|Point in Polygon]]: the side of a point for each edge of a polygon.
- [[cses-convex-hull|Convex Hull]]: walk along the border and remove every right turn.

**Takeaway:** don't compare slopes. Multiply out, and one signed number tells you the side.

## 13. 60-second revision card

**Key insight:** dx · ey − dy · ex is the distance of p3 to the left of the line, times the length of the arrow p1p2. Its sign is the side.

**Invariant:** the sign doesn't change if p3 moves parallel to the line. It is 0 exactly on the line.

**Complexity:** O(t) time, O(1) space besides the output.

**Code skeleton:**

```java title="Point Location Test with the cross product"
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
        long[] v = new long[6];                         // x1 y1 x2 y2 x3 y3
        while (t-- > 0) {
            for (int i = 0; i < 6; i++) {
                in.nextToken();
                v[i] = (long) in.nval;
            }
            long cross = (v[2] - v[0]) * (v[5] - v[1]) - (v[3] - v[1]) * (v[4] - v[0]);
            out.append(cross > 0 ? "LEFT\n" : cross < 0 ? "RIGHT\n" : "TOUCH\n");
        }
        System.out.print(out);
    }
}
```

**Main traps:**

- Use `long` before the first multiplication.
- Both arrows start at p1, and the order of the arrows decides the sign.
- No `double`: products with 19 digits don't fit into 53 bits.
- Swapping p1 and p2 swaps left and right.

**What to say in one breath:** "I take the arrows from p1 to p2 and from p1 to p3 and calculate their cross product, dx times ey minus dy times ex. Positive is left, negative is right, zero is on the line. It's the comparison of the two slopes, multiplied out, so there is no division, no special case for vertical lines and no rounding. The products are at most 4 · 10^18, and their difference still fits into a long."
