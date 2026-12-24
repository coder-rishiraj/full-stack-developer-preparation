---
problemId: cses-polygon-area
title: Polygon Area
source: cses
sourceUrl: https://cses.fi/problemset/task/2191
difficulty: medium
patterns: [geometry, shoelace-formula, signed-sums]
relatedLessons: [c1-types, c1-operators, a2-array-string-traversal, a1-time-complexity]
companies: []
timeToSolve: 25
---

## 1. Problem restatement

A polygon has n corners. You get them in the order in which you meet them when you walk around the border. The last corner is connected to the first one. The border never touches or crosses itself.

Calculate the area of the polygon and print two times this area. Twice the area is always a whole number if all corners have whole-number coordinates.

**Example 1** (the CSES example)

```text
Input        Output
4            16
1 1
4 2
3 5
1 4
```

The four corners form a shape with the area 8, so the output is 16.

**Example 2** (an extra example)

```text
Input        Output
4            12
2 1
4 4
4 0
0 0
```

This polygon has a dent: the corner (2, 1) points into the shape. The triangle (0, 0), (4, 0), (4, 4) has the area 8. The dent takes away the triangle (0, 0), (2, 1), (4, 4) with the area 2. So 6 is left, and the output is 12.

**What the problem statement guarantees**

- 3 ≤ n ≤ 1000.
- All coordinates are whole numbers from −10^9 to 10^9.
- The polygon is simple: it doesn't intersect itself.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. For a triangle or a rectangle, the area is easy. The question is how to handle any shape, also one with dents.

**How to practise**

1. Set a timer for 25 minutes and talk out loud.
2. Draw Example 2 on squared paper. Find its area in two different ways.
3. Which of your ways would still work for a shape with 1000 corners and many dents?
4. Why does the statement ask for twice the area? And how large can this number be?
5. Test with both examples, and with the corners of Example 1 in the opposite order.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Draw a vertical line from each corner down to the x-axis. Under each edge you now see a shape whose area you know. Which of these areas belong to the polygon, and which ones don't?

> [!HINT] Hint 2: the kind of tool you need
> Let areas have a sign. An edge that goes to the right counts with one sign, an edge that goes to the left with the other sign. Then the parts outside of the polygon cancel, without any case for dents.

> [!HINT] Hint 3: almost the whole plan
> For each edge from (x1, y1) to (x2, y2), add x1 · y2 − x2 · y1. Don't forget the edge from the last corner back to the first one. The sum is twice the area, positive or negative, depending on the walking direction. Print its absolute value. Use `long`, and think about what happens if the sum gets too large on the way.

**Check yourself before revealing the walkthrough**

- [ ] Both examples give the right answers
- [ ] The answer doesn't depend on the walking direction or on the first corner
- [ ] The edge from the last corner to the first one is included
- [ ] I never divide and never use `double`
- [ ] I know the largest possible answer, and I thought about the sums on the way to it

## 3. Interview script: understand the problem (≈3 min)

**Me:** The corners come in order around the border. Is it always the same direction, for example counterclockwise?

**Interviewer:** No, that's not promised. In my example it's counterclockwise.

**Me:** Then my result must not depend on it. The polygon can have dents, so it doesn't have to be convex?

**Interviewer:** Right. The only promise is that the border doesn't intersect itself.

**Me:** Can three neighbouring corners lie on one straight line?

**Interviewer:** The statement doesn't exclude it.

**Me:** I'll make sure that it does no harm. Let me check the first example by hand, with a box around it.

```text
 y
 5 |        C             A = (1,1)  B = (4,2)  C = (3,5)  D = (1,4)
 4 |  D
 3 |                      box from (1,1) to (4,5):        3 * 4  = 12
 2 |           B          outside, below AB:         (3 * 1) / 2  = 1.5
 1 |  A                   outside, right of BC:      (1 * 3) / 2  = 1.5
 0 +--1--2--3--4-- x      outside, above CD:         (2 * 1) / 2  = 1
                          polygon:           12 - 1.5 - 1.5 - 1   = 8
```

**Me:** Twice 8 is 16, that fits. Why do you want twice the area?

**Interviewer:** What do you think?

**Me:** Because the area can end with .5, like the triangles here. Twice the area is a whole number, so I can print it exactly.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 3 ≤ n ≤ 1000 | Even O(n²) is only a million steps. O(n³) would be up to 10^9. |
| Coordinates from −10^9 to 10^9 | The polygon fits into a square with side 2 · 10^9. So twice the area is at most 8 · 10^18, which fits into `long`. |
| The polygon is simple | It has one inside, and the inside is always on the same side of the border while I walk. |
| The output is 2a | A whole number. No division and no rounding. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| The direction is not promised | The sum can be negative. I take the absolute value. |
| Dents are allowed | I can't add up triangles without looking at their sign. |
| Three corners on one line are not excluded | No step may depend on real turns at each corner. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The first corner is not repeated at the end | The input format has exactly n different corners, so I add the last edge myself. |

### Edge cases I will keep in mind

- The smallest polygon: a triangle, also a tiny one.
- Corners in clockwise order.
- A dent.
- Corners in the middle of a straight edge.
- A polygon on both sides of the x-axis.
- The largest square, and shapes where the sum gets very large on the way.

## 4. Think out loud: from first idea to best solution

> "A triangle is easy, so I could cut the polygon into triangles. With dents, I must be careful where I cut. A better idea: let areas have a sign and allow wrong parts, as long as they cancel. Then one term per edge is enough."

### Approach 1: Cut off one triangle at a time (slow and long)

#### What I say out loud

> "I look for a corner that I can cut off with one straight cut, and I add the area of this triangle. The polygon now has one corner less. I repeat this until two corners are left. The cut must not go through other parts of the polygon, so I check that no other corner is in the triangle."

#### Intuition

Such a corner is called an **ear**: the triangle from the previous corner a over b to the next corner c lies inside of the polygon, and no other corner is in it.

```text
Example 2 with the corners 1 = (2,1), 2 = (4,4), 3 = (4,0), 4 = (0,0)

 4 |         2              2 is an ear:               4 |
   |        /|              triangle 1, 2, 3             |
   |      /  |              twice the area: 8            |
   |     /   |            ------------------->           |
 1 |    1    |                                         1 |    1
   |  '      |              the rest is one              |  '    '
 0 | 4_______3              triangle with 4            0 | 4_______3
```

Notice that the dent at corner 1 is no ear at first. After the cut, it's a normal corner of the triangle that is left.

For the area, I use the **cross product**: for the arrows from a to b and from a to c, dx · ey − dy · ex is twice the area of the triangle a, b, c. It is positive if a, b, c is a left turn. [[cses-point-location-test|Point Location Test]] explains why.

#### Algorithm

1. Find the walking direction: at the lowest of the leftmost corners, the polygon can't have a dent. If the turn there is to the left, the direction is counterclockwise.
2. Go through the remaining corners. For a corner b with neighbours a and c, calculate the doubled area of a, b, c, positive if b is not a dent.
3. If it's negative, b is a dent: go on. If it's positive and another corner lies in the triangle, go on.
4. Otherwise, add the area and remove b. Start again with step 2.
5. Stop when two corners are left.

#### Why it is correct

If no other corner lies in the closed triangle, no edge of the polygon can pass through it either. So the triangle is a part of the polygon, and what remains is again a simple polygon with one corner less. The areas of both parts add up to the whole.

A corner on a straight edge has the area 0. It can be removed at any time without changing the shape.

There is always something to cut. This is a known fact, the two ears theorem: a simple polygon with more than three corners has at least two ears. I use it here without a proof.

#### Dry run

Example 2, where the corners go around clockwise.

| Remaining corners | Tried corner | Doubled area | Decision | Sum |
|---|---|---|---|---|
| 1, 2, 3, 4 | 1, between 4 and 2 | −4 | a dent, go on | 0 |
| 1, 2, 3, 4 | 2, between 1 and 3 | 8 | empty: cut it off | 8 |
| 1, 3, 4 | 1, between 4 and 3 | 4 | empty: cut it off | 12 |
| 3, 4 | | | two corners left: stop | 12 |

After the first cut, corner 1 is no dent any more.

#### Java code

```java title="Approach 1: cut off one triangle at a time"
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
        System.out.println(cutEars(x, y));
    }

    static long cutEars(long[] x, long[] y) {
        List<Integer> left = new ArrayList<>();         // the corners that are still there, in order
        for (int i = 0; i < x.length; i++) left.add(i);
        int turn = direction(x, y);                     // 1 = the corners go around to the left
        long doubled = 0;
        while (left.size() > 2) {
            for (int k = 0; k < left.size(); k++) {
                int a = left.get((k + left.size() - 1) % left.size()), b = left.get(k), c = left.get((k + 1) % left.size());
                long area = turn * cross(x, y, a, b, c);
                if (area < 0 || area > 0 && !empty(x, y, left, turn, a, b, c)) continue;
                doubled += area;                        // an ear, or a flat corner with area 0
                left.remove(k);
                break;
            }
        }
        return doubled;
    }

    /** Is no other corner inside of the triangle a, b, c or on its border? */
    static boolean empty(long[] x, long[] y, List<Integer> left, int turn, int a, int b, int c) {
        for (int p : left) {
            if (p == a || p == b || p == c) continue;
            if (turn * cross(x, y, a, b, p) >= 0 && turn * cross(x, y, b, c, p) >= 0 && turn * cross(x, y, c, a, p) >= 0) {
                return false;
            }
        }
        return true;
    }

    /** The turn at the lowest of the leftmost corners. The polygon can't be dented there. */
    static int direction(long[] x, long[] y) {
        int n = x.length, k = 0;
        for (int i = 1; i < n; i++) if (x[i] < x[k] || x[i] == x[k] && y[i] < y[k]) k = i;
        return Long.signum(cross(x, y, (k + n - 1) % n, k, (k + 1) % n));
    }

    /** Twice the area of the triangle, positive if a, b, c is a left turn. */
    static long cross(long[] x, long[] y, int a, int b, int c) {
        return (x[b] - x[a]) * (y[c] - y[a]) - (y[b] - y[a]) * (x[c] - x[a]);
    }

    static int next() throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n³)** as a worst-case bound: n cuts, up to n tried corners for each cut, and up to n points to check for each corner. For n = 1000 this would be 10^9 steps. In my tests it was much less, because dents are recognised at once. A long spiral with 1000 corners tried 249,500 corners and looked at about 43 million points. A regular shape with 1000 corners needed about 500,000 looks.

#### Space complexity

**O(n)** for the list of remaining corners.

#### The bridge to the next approach

> "All the work goes into finding a cut that stays inside. What if I don't care whether a piece is inside? If I count every outside part once with plus and once with minus, it disappears. Then I can take a fixed piece per edge, without any search."

### Approach 2: Add up the areas under the edges, with a sign

#### What I say out loud

> "Each edge has an area between itself and the x-axis. I add it if the edge goes to the right, and subtract it if the edge goes to the left. What is under the polygon cancels, and the polygon itself remains."

#### Intuition

Example 2, clockwise. The upper edges go to the right, the lower edge goes to the left:

```text
 4 |          /2         edge 1 -> 2:  width 2, heights 1 and 4   +5
   |        / :          edge 4 -> 1:  width 2, heights 0 and 1   +1
   |      /   :          edge 2 -> 3:  vertical, no width          0
 1 |    1     :          edge 3 -> 4:  on the x-axis               0
 0 | 4__:_____3                                            sum:    6
```

The piece under an edge is a **trapezoid**: a shape with two parallel sides, here the two vertical heights. Its area is the width times the average height, (x2 − x1) · (y1 + y2) / 2. I leave out the division by 2, because the output is twice the area.

The sign comes for free. If the edge goes to the left, x2 − x1 is negative.

#### Algorithm

1. sum = 0.
2. For each corner i with its next corner j, add (x_j − x_i) · (y_i + y_j). The last corner's next one is the first corner.
3. Print the absolute value of the sum.

#### Why it is correct

Look at one vertical line that doesn't hit a corner. It enters the polygon through an edge and leaves it through the next one, and so on. Walk around the polygon clockwise, so the inside is always on your right. Then an edge that goes to the right has the inside below it: it's an upper border. An edge that goes to the left is a lower border.

So on this vertical line, the sum counts the heights of all upper borders minus the heights of all lower borders. This is exactly the length of the line inside of the polygon. Adding up over all vertical lines gives the area. Counterclockwise, all signs are swapped, and the absolute value repairs that.

Nothing in this argument needs positive heights. If an edge is below the x-axis, its height is negative, and upper minus lower is still the length.

**What about overflow?** Each term is at most 2 · 10^9 · 2 · 10^9 = 4 · 10^18, so it fits into `long`. But the sum can leave the range on the way. That does no harm. If a `long` overflows, the result is wrong by a multiple of 2^64. Additions keep it that way. At the end, the correct sum is between −8 · 10^18 and 8 · 10^18. This lies inside of the range of `long`, and there only one number differs from the correct sum by a multiple of 2^64: the sum itself. So the final result is right, even if the numbers before it were not.

#### Dry run

Example 2.

| Edge | x_j − x_i | y_i + y_j | Term | Sum |
|---|---|---|---|---|
| (2, 1) → (4, 4) | 2 | 5 | 10 | 10 |
| (4, 4) → (4, 0) | 0 | 4 | 0 | 10 |
| (4, 0) → (0, 0) | −4 | 0 | 0 | 10 |
| (0, 0) → (2, 1) | 2 | 1 | 2 | 12 |

It prints 12. For Example 1, which goes counterclockwise, the terms are 9, −7, −18 and 0. The sum is −16, and the program prints 16.

#### Java code

```java title="Approach 2: areas under the edges, with a sign"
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
        System.out.println(areaUnderEdges(x, y));
    }

    static long areaUnderEdges(long[] x, long[] y) {
        long sum = 0;                                   // may wrap around on the way
        for (int i = 0; i < x.length; i++) {
            int j = (i + 1) % x.length;
            sum += (x[j] - x[i]) * (y[i] + y[j]);       // twice the area between the edge and the x-axis
        }
        return Math.abs(sum);
    }

    static int next() throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n)** in the worst case: one multiplication per edge, so 1000 for the largest input.

#### Space complexity

**O(n)** for the stored corners. The calculation itself needs O(1).

#### The bridge to the next approach

> "This is already fast enough. But most people know a more symmetric form, and it connects better to other geometry tasks. If I multiply out the product, some parts belong to only one corner. They appear once with plus and once with minus, so they cancel around the polygon."

### Approach 3: The shoelace formula (recommended)

#### What I say out loud

> "For each edge I add x1 · y2 − x2 · y1. That's the cross product of the two corners, so twice the area of the triangle with the origin, with a sign. Around the whole polygon, everything outside cancels. The sum is twice the area, and I print the absolute value."

#### Intuition

Connect the origin with all corners. Each edge now forms a triangle with the origin. The cross product gives twice the area of this triangle: positive if the edge goes around the origin to the left, negative if it goes to the right.

```mermaid title="Example 2: one term for each edge"
flowchart LR
    A["(2, 1)"] -->|"2 * 4 - 4 * 1 = 4"| B["(4, 4)"]
    B -->|"4 * 0 - 4 * 4 = -16"| C["(4, 0)"]
    C -->|"4 * 0 - 0 * 0 = 0"| D["(0, 0)"]
    D -->|"0 * 1 - 2 * 0 = 0"| A
```

The big triangle (0, 0), (4, 4), (4, 0) counts −16. The dent gives back +4. The sum is −12, so twice the area is 12. Notice that nobody had to know that there was a dent.

It is called the **shoelace formula**, because the products connect the two columns of numbers crosswise:

```text
     x     y
     2     1
        X          2 * 4  minus  4 * 1
     4     4
        X          4 * 0  minus  4 * 4
     4     0
        X          4 * 0  minus  0 * 0
     0     0
        X          0 * 1  minus  2 * 0       back to the first corner
     2     1
```

#### Algorithm

1. sum = 0.
2. For each corner i with its next corner j, add x_i · y_j − x_j · y_i.
3. Print the absolute value of the sum.

#### Why it is correct

I multiply out the term of Approach 2:

- (x_j − x_i) · (y_i + y_j) = x_j·y_j − x_i·y_i − (x_i·y_j − x_j·y_i).

The first two parts belong to single corners. Around the polygon, each corner is once the end and once the start of an edge. So x·y of this corner is added once and subtracted once, and it cancels. What remains is minus the shoelace sum. So both sums differ only in the sign, and Approach 2 was right.

**The sizes:** each product is at most 10^18 and each term at most 2 · 10^18. The sum may leave the range of `long` on the way, and the final result is still right, for the same reason as in Approach 2.

This can really happen. The test file has a corridor that winds around the origin twice, with 16 corners. If I add its terms with `Math.addExact`, which reports an overflow, the program stops with an `ArithmeticException`. With normal additions, it prints 3611111098888888880, and `BigInteger` gives the same number.

**In 20 seconds:** "Each edge makes a triangle with the origin, and the cross product is twice its area with a sign. Walking around, the parts outside of the polygon are counted once with plus and once with minus. What remains is twice the area. Its sign is only the walking direction."

#### Dry run

Example 2.

| Edge | x_i · y_j | x_j · y_i | Term | Sum |
|---|---|---|---|---|
| (2, 1) → (4, 4) | 8 | 4 | 4 | 4 |
| (4, 4) → (4, 0) | 0 | 16 | −16 | −12 |
| (4, 0) → (0, 0) | 0 | 0 | 0 | −12 |
| (0, 0) → (2, 1) | 0 | 0 | 0 | −12 |

The absolute value is 12.

#### Java code

```java title="Approach 3: the shoelace formula"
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
        System.out.println(area(x, y));
    }

    static long area(long[] x, long[] y) {
        long sum = 0;                                   // may wrap around on the way
        for (int i = 0; i < x.length; i++) {
            int j = (i + 1) % x.length;
            sum += x[i] * y[j] - x[j] * y[i];           // twice the triangle origin, i, j
        }
        return Math.abs(sum);
    }

    static int next() throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

Speed is no problem for 2000 numbers. I still read with `StreamTokenizer`, because it is short and the same for all pages of this topic.

#### Time complexity

**O(n)** in the worst case: two multiplications per edge, 2000 for the largest input.

#### Space complexity

**O(n)** for the corners. O(1) is possible, because each term needs only two neighbouring corners and the first corner for the last edge. The skeleton in section 13 does that.

## 5. Comparison table

n = number of corners. No approach depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Cut off triangles | O(n³) as a bound, often about n² | O(n³) | O(n) |
| 2. Areas under the edges | O(n) | O(n) | O(1) |
| 3. Shoelace formula | O(n) | O(n) | O(1) |

The stored corners (O(n)) are counted as input here.

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Cut off triangles | Gives real triangles that cover the polygon | Long code, slow, needs a theorem | If you need the triangles, for example to draw the shape |
| 2. Areas under the edges | Easy to draw and to prove | You must get the four letters right | To explain why signs work |
| 3. Shoelace formula | Shortest, connects to the cross product | Looks like magic without the picture | The answer in an interview |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3, with the picture of Approach 2 as the explanation. Many people know the formula by heart. The interviewer learns more from hearing why dents are no problem.

**Is it optimal?** Yes. Moving any single corner a little can change the area. So in the worst case, a correct program must read essentially all corners, which is Ω(n).

**When another one is better in practice:** cutting into triangles is useful if you need the pieces themselves. Graphics programs do that, because graphics cards draw triangles.

**Where to stop:** after the formula and the overflow argument. If the overflow argument makes you nervous, say so and use `BigInteger` for the sum. For 1000 corners that costs nothing noticeable.

## 7. Interview script: code it and test it

### What I say while coding

> "I read all corners into `long` arrays. The next corner of i is (i + 1) modulo n, so the last edge back to the start is included."

> "Inside of the loop there's one line: x_i times y_j minus x_j times y_i."

> "At the end I take the absolute value, because I don't know the direction. I don't divide by 2, the task wants the doubled area."

> "The sum may wrap around on the way. The final value is at most 8 · 10^18, so it fits, and wrapping around cancels."

### Testing out loud

**A normal case, Example 1:** the terms are 2 − 4 = −2, 20 − 6 = 14, 12 − 5 = 7 and 1 − 4 = −3. The sum is 16. Correct.

**A dent and clockwise order, Example 2:** the terms are 4, −16, 0, 0. The sum is −12, it prints 12. Correct.

**The smallest triangle, `0 0`, `1 0`, `0 1`:** the terms are 0, 1, 0. It prints 1, for the area one half. Correct.

**A corner on a straight edge, `0 0`, `2 0`, `4 0`, `4 1`, `2 2`, `0 1`:** the terms are 0, 0, 4, 6, 2, 0. It prints 12. The corner (2, 0) adds nothing. Correct.

**On both sides of the x-axis, `-2 -1`, `2 -1`, `2 3`, `0 0`:** the terms are 4, 8, 0, 0. It prints 12. This is Example 2 moved by (−2, −1) and in the other direction, so the area must be the same. Correct.

**The largest square:** four times 2 · 10^18. It prints 8000000000000000000. Correct.

**A tiny triangle far away, `1000000000 1000000000`, `999999999 1000000000`, `1000000000 999999999`:** the terms are 1000000000, −1999999999 and 1000000000. It prints 1. Correct.

**A large sum on the way:** the spiral with 16 corners described above prints 3611111098888888880. Correct, checked with `BigInteger`.

**Official tests:** all programs on this page pass the 5 CSES tests stored with this site, with up to 1000 corners. I also tested about 600 random polygons that grow triangle by triangle, so that the test knows the area without the formula. Each one was tried in both directions.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 4 min | Direction unknown, dents allowed, why twice the area |
| Cutting into triangles | 5 min | Say the idea and its problem with dents |
| Signed areas | 9 min | Picture with edges to the right and to the left |
| Shoelace formula and overflow | 7 min | Multiply out, the bound 8 · 10^18 |
| Code | 6 min | One loop, absolute value |
| Test | 5 min | Both examples, a square |
| Challenges and follow-ups | 7 min | `double`, moving the origin, lattice points |
| Reserve | 2 min | |

**Where the time should go:** into the picture for signed areas. With it, you can derive the formula again if you forget it.

**If you get stuck:**

1. Take a rectangle and write down its area from the four corners in order. Then move one corner.
2. Take the area under one edge first. Then ask what the edge on the other side of the shape does to it.
3. If you don't remember the shoelace formula, code Approach 2. It's equally fast and correct.

## 9. Interviewer challenges

### About the formula

#### Why does this work with dents? You never check for them.

**What they are testing:** whether the formula is more than memorised.

**How to reason:** follow one vertical line through a shape with a dent and look at the edges it crosses.

**What I say:** "Take a vertical line. Walking clockwise, upper borders go to the right and lower borders go to the left. With a dent, the line may go in and out several times. The sum is always the heights of the upper borders minus the heights of the lower borders. That's the length inside. A dent is only one more pair of borders."

**Nuance:** adding the triangles from the first corner with absolute values fails here. For the corners `0 0`, `4 0`, `4 4`, `2 1`, it gives 16 + 4 = 20 instead of 12. With signs, it's 16 − 4.

#### What does the formula calculate if the polygon crosses itself?

**What they are testing:** whether you know which promise you use.

**How to reason:** take a figure eight. One half is walked clockwise, the other one counterclockwise.

**What I say:** "Then the two halves get different signs, and they cancel. For a symmetric figure eight the sum is 0. The formula adds every region as many times as the border goes around it. The statement promises that the polygon is simple, so each inside point is counted once."

**Nuance:** this number of rounds is called the winding number. It is also a way to test if a point is inside of a polygon.

### About the numbers

#### Your sum can overflow. Why is the answer still right?

**What they are testing:** whether you understand how `long` works, and don't rely on luck.

**How to reason:** an overflow changes the value by a multiple of 2^64. How many numbers in the range of `long` fit to the correct result?

**What I say:** "Java's `long` arithmetic is exact except for multiples of 2^64. The correct final sum is between −8 · 10^18 and 8 · 10^18, because the polygon lies in a square with side 2 · 10^9. That's inside of the range of `long`. So the only `long` value that differs from it by a multiple of 2^64 is the value itself."

**Nuance:** this argument works for additions, subtractions and multiplications. It doesn't work for comparisons, divisions or `Math.abs` before the end. The Java language defines this wrap-around. In C++, overflow of signed numbers is undefined behaviour, so there you would use `unsigned long long` or a 128-bit type.

#### Would `double` be fine here? The input is small.

**What they are testing:** whether you see that n is small, but the numbers are not.

**How to reason:** products go up to 10^18, but `double` is exact only up to 2^53, about 9 · 10^15.

**What I say:** "No. For the tiny triangle near (10^9, 10^9), the version with `double` prints 0 instead of 1. The products need 18 digits, and `double` has about 16."

**Nuance:** moving the first corner to the origin makes the numbers smaller for small shapes far away. Then `double` would be right for this triangle, but still wrong for large shapes.

## 10. Follow-up questions the interviewer might ask

**"How many points with whole-number coordinates are inside?"**
Pick's theorem connects the area with the number of points inside and on the border. See [[cses-polygon-lattice-points|Polygon Lattice Points]]. O(n log C) time for coordinates up to C, because each edge needs one greatest common divisor.

**"Which direction do the corners go?"**
Look at the sign of the shoelace sum before the absolute value: positive means counterclockwise. O(n) time, O(1) space.

**"One corner moves, and I want the new area at once."**
Only two edges change. Subtract their old terms and add the new ones. O(1) per change, O(n) space for the corners.

**"The polygon has holes."**
Calculate the area of each hole in the same way and subtract it. If the holes are given in the opposite direction, one sum over all borders does it. O(n) for all corners together.

**"What is the area of the union of many rectangles?"**
There, the shapes overlap, and signs don't help. It needs a sweep over the edges, as in [[cses-area-of-rectangles|Area of Rectangles]]. O(n log n).

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Adding the triangles from one corner without signs.** This is right only if there are no dents. The corners `0 0`, `4 0`, `4 4`, `2 1` give 20 instead of 12 (verified).
- **Cutting off every corner that is no dent.** Another part of the border may reach into the triangle. For the corners `0 0`, `6 0`, `6 6`, `5 1`, `0 6`, Approach 1 without the check cuts off a wrong piece, then it finds no corner to cut any more, and the program never ends (verified). The right answer is 42.
- **Believing that the order of the corners doesn't matter.** The corners are given along the border. Sorting them destroys the shape.
- **Dividing by 2.** The task asks for twice the area. With whole numbers, a division would also lose the half.

### Implementation mistakes

> [!MISTAKE] Forgetting the edge from the last corner to the first one
> Example 1 then prints 19 instead of 16 (verified). Example 2 is still right by luck, because the last corner is the origin and its term is 0.

- **Printing the sum without the absolute value.** Example 1 is right, because it goes counterclockwise. Example 2 prints −12 (verified).
- **Taking the absolute value of each term.** Then nothing can cancel. Example 1 prints 26 (verified).
- **Calculating with `double`.** The tiny triangle near (10^9, 10^9) gives 0 instead of 1 (verified).
- **Stopping at an overflow on the way.** `Math.addExact` throws an exception for the spiral, although the final result fits (verified). Normal additions are right here.

## 12. Pattern recognition

**The pattern:** replace a difficult shape by one simple signed piece per edge. The wrong parts cancel in the sum.

**Signals in the problem statement:**

- A polygon is given by its corners in order.
- The output is an area, or twice an area as a whole number.
- Dents are allowed, but the border doesn't cross itself.

**Related problems in this list:**

- [[cses-polygon-lattice-points|Polygon Lattice Points]]: uses this area to count points.
- [[cses-point-location-test|Point Location Test]]: the cross product from the beginning, as a side and as an area.
- [[cses-point-in-polygon|Point in Polygon]]: the same border, but the question is about one point.
- [[cses-convex-hull|Convex Hull]]: finds the corners first. Then this formula gives the area of the hull.

**Takeaway:** walk along the border and let areas have a sign. You never have to look at the shape itself.

## 13. 60-second revision card

**Key insight:** each edge forms a triangle with the origin. With signs, the parts outside of the polygon cancel, and the sum is twice the area.

**Invariant:** after each edge, `sum` is the signed doubled area between the origin and the part of the border walked so far, up to multiples of 2^64.

**Complexity:** O(n) time, O(1) extra space.

**Code skeleton:**

```java title="Polygon Area with the shoelace formula"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        in.nextToken();
        int n = (int) in.nval;
        long firstX = 0, firstY = 0, lastX = 0, lastY = 0, sum = 0;
        for (int i = 0; i < n; i++) {
            in.nextToken();
            long x = (long) in.nval;
            in.nextToken();
            long y = (long) in.nval;
            if (i == 0) {
                firstX = x;
                firstY = y;
            } else {
                sum += lastX * y - x * lastY;
            }
            lastX = x;
            lastY = y;
        }
        sum += lastX * firstY - firstX * lastY;         // the closing edge
        System.out.println(Math.abs(sum));
    }
}
```

This version stores only the first and the last corner.

**Main traps:**

- The closing edge from the last corner to the first one.
- The absolute value, but only at the very end.
- `long`, never `double`.
- Don't divide by 2.

**What to say in one breath:** "I walk around the polygon and add x1 times y2 minus x2 times y1 for each edge, including the last one back to the start. Each term is twice the area of a triangle with the origin, with a sign. Parts outside are counted once with plus and once with minus, so they cancel, also at dents. The sum is twice the area, and the absolute value removes the walking direction. It's at most 8 · 10^18, so a long is enough, even if the sum wraps around on the way."
