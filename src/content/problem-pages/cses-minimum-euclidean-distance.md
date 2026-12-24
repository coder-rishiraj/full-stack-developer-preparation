---
problemId: cses-minimum-euclidean-distance
title: Minimum Euclidean Distance
source: cses
sourceUrl: https://cses.fi/problemset/task/2194
difficulty: hard
patterns: [geometry, divide-and-conquer, sorting, sweep-line]
relatedLessons: [a3-merge-sort, a2-sorting-based, a1-recursion, c1-treemap, c1-types, a1-time-complexity]
companies: []
timeToSolve: 45
---

## 1. Problem restatement

You get n points in the plane. No two of them are equal. Find the two points that are closest to each other, and print the **square** of their distance. For the points (x₁, y₁) and (x₂, y₂) the square is (x₁ − x₂)² + (y₁ − y₂)². It is always a whole number.

**Example 1** (the CSES example)

- Input: `4`, then the points `2 1`, `4 4`, `1 2`, `6 3`
- Output: `2`
- Why: (2, 1) and (1, 2) differ by 1 in both directions, so the square is 1 + 1 = 2. All other pairs are further apart.

**Example 2** (an extra example)

```text
  9  .  .  .  .  D  .  .  .  .  .  .       A (1,7)    E (6,5)
  8  .  .  .  .  .  .  .  .  G  .  .       B (2,1)    F (8,1)
  7  A  .  .  .  .  .  .  .  .  .  .       C (4,4)    G (9,8)
  6  .  .  .  .  .  .  .  .  .  .  .       D (5,9)    H (11,4)
  5  .  .  .  .  .  E  .  .  .  .  .
  4  .  .  .  C  .  .  .  .  .  .  H
  3  .  .  .  .  .  .  .  .  .  .  .
  2  .  .  .  .  .  .  .  .  .  .  .
  1  .  B  .  .  .  .  .  F  .  .  .
  y  1  2  3  4  5  6  7  8  9  10 11  x
```

- Input: `8`, then `6 5`, `1 7`, `11 4`, `4 4`, `8 1`, `2 1`, `9 8`, `5 9`
- Output: `5`
- Why: C and E are the closest pair, with 2² + 1² = 5.

**What the problem statement guarantees**

- 2 ≤ n ≤ 2 · 10^5.
- −10^9 ≤ x, y ≤ 10^9.
- All points are different.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. The slow solution takes two minutes. The rest of the time is for one question: which pairs do you never need to look at?

**How to practise**

1. Set a timer for 45 minutes and talk out loud.
2. Write the direct solution. Count its pairs for n = 200,000.
3. Suppose you already know two points with distance 5. Which partners of a point can still be better?
4. Think of an input on which your faster idea becomes slow again.
5. Test with both examples, with points that all have the same x, and with the two opposite corners of the allowed area.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> If two points already differ by 5 in x, their distance is at least 5, whatever their y is. How can you arrange the points so that you skip many pairs at once for this reason?

> [!HINT] Hint 2: the kind of tool you need
> Sort by x and cut the points into a left half and a right half. Solve both halves in the same way (divide and conquer). What remains are the pairs with one point on each side. If d is the best distance inside the halves, how far from the cut can such a point be?

> [!HINT] Hint 3: almost the whole plan
> Keep only the points whose distance to the cutting line is less than d. Go through them from the smallest y to the largest. Compare each one with the points before it, going down, until the difference in y is at least d. There are at most 7 of those, because points on the same side are at least d apart. To have the points sorted by y, merge the two halves by y at the end of each call, as in merge sort. Compare squares, not roots.

**Check yourself before revealing the walkthrough**

- [ ] Example 1 gives 2 and Example 2 gives 5
- [ ] The points (−10^9, −10^9) and (10^9, 10^9) give 8000000000000000000
- [ ] My program is also fast if all points have the same x
- [ ] I can explain why each point has only a few partners across the cut
- [ ] I never use a square root for a decision

## 3. Interview script: understand the problem (≈3 min)

**Me:** I should print the squared distance, not the distance?

**Interviewer:** Yes, d². Why do you think the statement asks for that?

**Me:** It's a whole number, so there is no question about rounding. It also helps me inside: if one distance is smaller than another, its square is smaller too, since distances are not negative. So I can compare squares the whole time and never take a root.

**Interviewer:** How large can the square be?

**Me:** The coordinates go from −10^9 to 10^9, so a difference is up to 2 · 10^9. Its square is 4 · 10^18, and two of them are 8 · 10^18. The largest `long` is about 9.22 · 10^18. That fits, but there's little room. An `int` would be far too small.

**Interviewer:** Can two points be the same?

**Me:** The statement says no. So the answer is at least 1. Let me do the first example by hand. There are 4 points, so 6 pairs.

```text
(2,1)-(4,4): 4 + 9 = 13      (4,4)-(1,2): 9 + 4 = 13
(2,1)-(1,2): 1 + 1 =  2      (4,4)-(6,3): 4 + 1 =  5
(2,1)-(6,3): 16 + 4 = 20     (1,2)-(6,3): 25 + 1 = 26
```

**Me:** The smallest is 2. For n points there are n · (n − 1) / 2 pairs, and that's too many here. I need a reason to skip most of them.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| n ≤ 2 · 10^5 | About 2 · 10^10 pairs, so I can't look at all of them. Sorting is fine. |
| −10^9 ≤ x, y ≤ 10^9 | A square goes up to 8 · 10^18. It fits into `long`, not into `int`. |
| All points are different | The answer is at least 1. |
| n ≥ 2 | There is always at least one pair. |
| Time limit 1 s | O(n log n) with fast input. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Print the squared distance | Everything can be done with whole numbers. |
| The points come in no particular order | I may sort them myself, since only the distance is asked. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| Several pairs may have the smallest distance | I print a number, not a pair, so it doesn't matter which one I find. |
| Many points may share the same x or the same y | Nothing forbids it, and it's the bad case for some ideas. |

### Edge cases I will keep in mind

- Only two points.
- The two opposite corners of the area (largest answer).
- All points have the same x.
- All points have the same y.
- A small square with several closest pairs.
- The closest pair lies on the right border, with other points very far away.

## 4. Think out loud: from first idea to best solution

> "Looking at all pairs is right but too slow. A large gap in x alone rules out a pair. So I sort by x and stop early. That fails if many points have nearly the same x. Then I need the gap in y as well. Divide and conquer lets me use both: x decides who is near the cut, and y decides who is near each other."

### Approach 1: Compare all pairs (too slow)

#### What I say out loud

> "I compute the squared distance of every pair and keep the smallest. It's quadratic, but I can use it to test everything else."

#### Intuition

The answer is defined as a minimum over all pairs. This program follows the definition.

#### Algorithm

1. Read all points.
2. For each point i, go through all earlier points j.
3. Compute dx² + dy² and keep the minimum.

#### Why it is correct

Each pair has a later and an earlier point. So the loops visit it once, when i is the later one. The minimum over all pairs is the answer.

#### Dry run

Example 1. The points have the numbers 0 to 3 in input order.

| i | j | dx | dy | dx² + dy² | best |
|---|---|---|---|---|---|
| 1 (4,4) | 0 (2,1) | 2 | 3 | 13 | 13 |
| 2 (1,2) | 0 (2,1) | −1 | 1 | 2 | 2 |
| 2 (1,2) | 1 (4,4) | −3 | −2 | 13 | 2 |
| 3 (6,3) | 0 (2,1) | 4 | 2 | 20 | 2 |
| 3 (6,3) | 1 (4,4) | 2 | −1 | 5 | 2 |
| 3 (6,3) | 2 (1,2) | 5 | 1 | 26 | 2 |

After the second row, the answer is known. The last row has dx = 5. That alone makes 25, so nobody needs to look at dy there.

#### Java code

```java title="Approach 1: compare all pairs (only for small inputs)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in);
        int[] x = new int[n], y = new int[n];
        for (int i = 0; i < n; i++) {
            x[i] = read(in);
            y[i] = read(in);
        }
        System.out.println(allPairs(x, y));
    }

    /** The smallest squared distance of two different points. */
    static long allPairs(int[] x, int[] y) {
        long best = Long.MAX_VALUE;
        for (int i = 0; i < x.length; i++) {
            for (int j = 0; j < i; j++) {
                long dx = x[i] - x[j], dy = y[i] - y[j];    // at most 2 * 10^9, that still fits into an int
                best = Math.min(best, dx * dx + dy * dy);   // the squares need long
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

`StreamTokenizer` reads one number after another and is much faster than `Scanner`. It holds each number as a `double`, which is exact for whole numbers of this size.

#### Time complexity

**O(n²).** For n = 200,000 there are 19,999,900,000 pairs. By the rough rule of 10^8 simple steps per second, that is about 200 seconds.

#### Space complexity

**O(n)** for the points and O(1) besides them.

#### The bridge to the next approach

> "The last row of the dry run shows the waste. A gap of 5 in x was enough to know that this pair loses. If the points are sorted by x, then all points further to the left have an even larger gap. So one check can rule out a whole group."

### Approach 2: Sort by x and stop early (too slow in the worst case)

#### What I say out loud

> "I sort the points by x. Each point looks to the left, nearest x first. As soon as the gap in x alone is at least the best distance, I stop, because all others are even further to the left."

#### Intuition

With the best distance d so far, a better partner must lie in a vertical strip of width d to the left of the point.

```text
sorted by x      A    B    C    D    E    F    G    H
x                1    2    4    5    6    8    9   11

E (6,5), best = 13:   D has gap 1 -> check
                      C has gap 2 -> check, gives 5
                      B has gap 4, 4 * 4 = 16 >= 5 -> stop, A is skipped
```

Notice that the strip gets narrower whenever a better pair is found.

#### Algorithm

1. Sort the points by x. For speed I pack a point into one `long`, with x in the upper half and y in the lower half. Adding 10^9 first makes both parts non-negative, so that the order of the numbers is the order of x.
2. For each point i, go through j = i − 1, i − 2, … Stop when dx² ≥ best.
3. Otherwise compute dx² + dy² and update best.

#### Why it is correct

The loop only leaves out points j with dx² ≥ best. The squared distance is dx² + dy², so it is at least dx², and such a pair can't improve the minimum. All points before j have an x that is smaller or equal, so their gap is at least as large.

#### Dry run

Example 2, sorted: A B C D E F G H. The word "stop" means that dx² ≥ best.

| Point | Looks at | best after it |
|---|---|---|
| B (2,1) | A: 37 | 37 |
| C (4,4) | B: 13, A: 18 | 13 |
| D (5,9) | C: 26, B: 73, A: stop (dx = 4) | 13 |
| E (6,5) | D: 17, C: 5, B: stop (dx = 4) | 5 |
| F (8,1) | E: 20, D: stop (dx = 3) | 5 |
| G (9,8) | F: 50, E: stop (dx = 3) | 5 |
| H (11,4) | G: 20, F: stop (dx = 3) | 5 |

The program computes 10 distances instead of 28. But look at the row for D: B is 8 lower than D, and it was still checked. The order by x says nothing about y.

#### Java code

```java title="Approach 2: sort by x and stop early (only for small inputs)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.Arrays;

public class Main {
    static final int SHIFT = 1_000_000_000;                 // makes every coordinate at least 0

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in);
        long[] point = new long[n];                         // x in the upper half, y in the lower half
        for (int i = 0; i < n; i++) {
            long px = read(in) + SHIFT, py = read(in) + SHIFT;
            point[i] = px << 32 | py;
        }
        Arrays.sort(point);                                 // by x, and by y if x is equal
        int[] x = new int[n], y = new int[n];
        for (int i = 0; i < n; i++) {
            x[i] = (int) (point[i] >> 32);
            y[i] = (int) point[i];
        }
        System.out.println(lookBack(x, y));
    }

    /** x is sorted. Each point looks to the left until the gap in x alone is too large. */
    static long lookBack(int[] x, int[] y) {
        long best = Long.MAX_VALUE;
        for (int i = 0; i < x.length; i++) {
            for (int j = i - 1; j >= 0; j--) {
                long dx = x[i] - x[j], dy = y[i] - y[j];
                if (dx * dx >= best) break;                 // all points further left are even further away
                best = Math.min(best, dx * dx + dy * dy);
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

**O(n²)** in the worst case, plus O(n log n) for sorting. If all points have the same x, the gap is always 0 and the loop never stops early. That is again 19,999,900,000 pairs.

For points spread evenly over the whole area it is very fast. With 200,000 random points I counted 420,086 looks in total, about two per point. So this program can look perfect in a random test and still fail.

#### Space complexity

**O(n)** for the sorted points. Sorting a `long[]` may use some extra memory inside the library, at most O(n).

#### The bridge to the next approach

> "The bad case is a vertical line of points. For that input, sorting by y would be perfect. But then a horizontal line is bad, and there are inputs that are bad for both, for example many points on a vertical line together with many on a horizontal one.
>
> I want to use both gaps. x tells me who is near a certain vertical line. Among these, y should tell me who is near each other. If I cut the points into two halves, there is one natural vertical line: the cut."

### Approach 3: Divide and conquer (recommended)

#### What I say out loud

> "I sort by x and cut in the middle. Each half gives me its best pair by recursion. Then I need the pairs that cross the cut. Both points of a better crossing pair are close to the cutting line. I go through these points from bottom to top, and each one has only a constant number of possible partners. The halves come back sorted by y, so a merge step gives me this order in linear time."

#### Intuition

This way of solving is called **divide and conquer**: split the task into two smaller ones of the same kind, solve them, and combine the results. [[a3-merge-sort|Merge sort]] works like this too.

**Step 1: the halves.** In Example 2, the left half is A B C D and the right half is E F G H. The best square on the left is 13 (B and C). On the right it is 18. So the best so far is 13, a distance of about 3.6.

**Step 2: who can still matter?** A better pair has one point on each side of the line x = 6. Its gap in x is less than 3.6, so both points are less than 3.6 away from the line. This is the **strip**.

```text
             x = 6 is the line, best = 13

  9  .  .  .  .  D  |  .  .  .  .  .
  8  .  .  .  .  .  |  .  .  G  .  .       in the strip:
  7  A  .  .  .  .  |  .  .  .  .  .         gap * gap < 13
  6  .  .  .  .  .  |  .  .  .  .  .         F gap 2, C gap -2,
  5  .  .  .  .  .  E  .  .  .  .  .         E gap 0, D gap -1,
  4  .  .  .  C  .  |  .  .  .  .  H         G gap 3 (9 < 13)
  3  .  .  .  .  .  |  .  .  .  .  .       outside:
  2  .  .  .  .  .  |  .  .  .  .  .         A gap -5, B gap -4,
  1  .  B  .  .  .  |  .  F  .  .  .         H gap 5
     1  2  3  4  5  6  7  8  9 10 11
```

**Step 3: from bottom to top.** The strip can still contain all points, for example if they form a vertical line. So inside the strip I use y. I take the points in the order of y. Each point looks down to the earlier ones and stops when the gap in y is too large. The next picture shows why this is only a handful of points.

```text
            d           d              a point P looks down.
      +-----+-----+-----P-----+        Every better partner is in this
      |  .  |  .  |  .  |  .  |        box: 2d wide, d high.
  d   +-----+-----+-----+-----+
      |  .  |  .  |  .  |  .  |        8 cells with side d/2,
      +-----+-----+-----+-----+        at most one point in each
              left  |  right
                  line
```

A cell has the side d/2, so two points in the same cell are at most about 0.71 · d apart. But a cell lies on one side of the line, and two points of the same side are at least d apart. So a cell holds at most one point. That gives at most 8 points in the box. One of them is P itself, so at most 7 partners remain.

**The whole recursion** for Example 2. Each box shows its points and the best square after the box is finished:

```mermaid title="Calls for Example 2, with best after each call (the left branch runs first)"
flowchart TD
    R["A B C D E F G H: best 5"] --> L["A B C D: best 13"]
    R --> S["E F G H: best 13"]
    L --> L1["A B: best 37"]
    L --> L2["C D: best 26"]
    S --> S1["E F: best 13"]
    S --> S2["G H: best 13"]
```

Notice that `best` is shared by all calls. The right half starts with 13 from the left half, so it can already skip more. And the final answer 5 appears only at the top, because C and E are in different halves.

#### Algorithm

1. Sort the points by x, as in Approach 2.
2. `solve(l, r)` handles the places l to r − 1. With fewer than two points there is nothing to do.
3. Take the middle place `mid`, and remember its x as `line`. Do this before the recursive calls, because they change the order of the points.
4. Call `solve` for both halves. Afterwards each half is sorted by y.
5. Merge the halves, so that the whole part is sorted by y.
6. Go through the part from bottom to top. Skip a point if `gap * gap >= best`, where `gap` is its distance to the line. Otherwise compare it with the strip points before it, going down, until `dy * dy >= best`. Then add it to the strip.

#### Why it is correct

**Promise of `solve(l, r)`:** afterwards, the part is sorted by y, and `best` is at most the squared distance of every pair in the part. For fewer than two points, there is nothing to show.

For a larger part, the two calls keep their promise for smaller parts. So all pairs inside one half are covered. Look at a pair with one point in each half. Let its square be s, and suppose s is smaller than `best` at the moment when the higher of the two points is processed.

- *Both points are in the strip.* All x in the left half are at most `line`, and all x in the right half are at least `line`. So the line lies between the two points, and neither gap is larger than their dx. Since dx² ≤ s < best, neither point was skipped. The lower one was handled earlier, when `best` was the same or larger, so it wasn't skipped either.
- *The loop reaches the lower point.* All strip points between them in y-order have a gap in y that is at most dy, and dy² ≤ s < best. So the loop doesn't stop before it.

So the pair is compared, and `best` becomes at most s. On the other hand, `best` always comes from a real pair, so it is never too small.

**Why at most 7 comparisons.** Let d be the root of `best` after the two calls. For a point at height y, the loop compares it only with strip points whose height is above y − d and at most y. All of them have a gap to the line of less than d. So they lie in the box with 8 cells from the picture. Each cell belongs to one half. I count a left cell without its left border and a right cell without its right border, and every cell without its bottom border. Then two different points in one cell have a squared distance of less than 2 · (d/2)² = d²/2, but in one half every pair has at least d². So there is at most one point per cell. While the loop runs, `best` can only become smaller, and that only removes partners.

**The 30-second version to say to the interviewer:**

> "Sort by x and cut in the middle. By recursion I know the best distance d inside the halves. A better pair must cross the line, so both points are less than d away from it. I go through this strip from bottom to top. Below each point I need to look only d deep. That box has 8 cells of side d/2, and each cell holds at most one point, since points on the same side are at least d apart. So it's at most 7 comparisons per point. The merge keeps the points sorted by y, so each level costs linear time, and there are log n levels."

#### Dry run

Example 2. The parts are finished in this order. The column "Comparisons" lists the point, its partner and the square. "Stop" means that dy² ≥ best.

| Part | line | best before | Order by y | Comparisons | best after |
|---|---|---|---|---|---|
| A B | 2 | none | B A | A–B: 37 | 37 |
| C D | 5 | 37 | C D | D–C: 26 | 26 |
| A B C D | 4 | 26 | B C A D | C–B: 13; A–C: 18, then B: stop; D–A: 20, then C: stop | 13 |
| E F | 8 | 13 | F E | E–F: stop (dy = 4) | 13 |
| G H | 11 | 13 | H G | G–H: stop (dy = 4) | 13 |
| E F G H | 9 | 13 | F H E G | H–F: 18; E–H: 26, then F: stop; G–E: 18, then H: stop | 13 |
| all | 6 | 13 | B F C H E A G D | see below | 5 |

The last step in detail:

| Point | gap to the line | In the strip? | Looks down at | best |
|---|---|---|---|---|
| B (2,1) | −4 | no, 16 ≥ 13 | | 13 |
| F (8,1) | 2 | yes | nobody below | 13 |
| C (4,4) | −2 | yes | F: 25 | 13 |
| H (11,4) | 5 | no, 25 ≥ 13 | | 13 |
| E (6,5) | 0 | yes | C: 5, then F: stop (dy = 4) | 5 |
| A (1,7) | −5 | no, 25 ≥ 5 | | 5 |
| G (9,8) | 3 | no, 9 ≥ 5 | | 5 |
| D (5,9) | −1 | yes | E: stop (dy = 4) | 5 |

G was in the strip of the picture, with best = 13. By the time the loop reaches it, `best` is 5, and it is skipped.

#### Java code

```java title="Approach 3: divide and conquer (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.Arrays;

public class Main {
    static final int SHIFT = 1_000_000_000;                 // makes every coordinate at least 0
    static int[] x, y;                                      // the points; a finished part is sorted by y
    static int[] sx, sy;                                    // helper arrays: for merging and for the strip
    static long best;                                       // smallest squared distance found so far

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in);
        long[] point = new long[n];                         // x in the upper half, y in the lower half
        for (int i = 0; i < n; i++) {
            long px = read(in) + SHIFT, py = read(in) + SHIFT;
            point[i] = px << 32 | py;
        }
        Arrays.sort(point);                                 // by x, and by y if x is equal
        x = new int[n];
        y = new int[n];
        sx = new int[n];
        sy = new int[n];
        for (int i = 0; i < n; i++) {
            x[i] = (int) (point[i] >> 32);
            y[i] = (int) point[i];
        }
        best = Long.MAX_VALUE;
        solve(0, n);
        System.out.println(best);
    }

    /** Before: places l..r-1 are sorted by x. After: they are sorted by y, and best covers all their pairs. */
    static void solve(int l, int r) {
        if (r - l < 2) return;
        int mid = (l + r) / 2;
        int line = x[mid];                                  // read it now: the calls below change the order
        solve(l, mid);
        solve(mid, r);
        mergeByY(l, mid, r);

        int size = 0;                                       // points in the strip so far, from bottom to top
        for (int i = l; i < r; i++) {
            long gap = x[i] - line;
            if (gap * gap >= best) continue;                // too far from the line to have a partner across it
            for (int j = size - 1; j >= 0; j--) {
                long dx = x[i] - sx[j], dy = y[i] - sy[j];
                if (dy * dy >= best) break;                 // all points further down are even further away
                best = Math.min(best, dx * dx + dy * dy);
            }
            sx[size] = x[i];
            sy[size++] = y[i];
        }
    }

    /** Merges the two halves, each sorted by y, into one part sorted by y. */
    static void mergeByY(int l, int mid, int r) {
        int a = l, b = mid;
        for (int k = l; k < r; k++) {
            boolean left = b == r || a < mid && y[a] <= y[b];
            int from = left ? a++ : b++;
            sx[k] = x[from];
            sy[k] = y[from];
        }
        System.arraycopy(sx, l, x, l, r - l);
        System.arraycopy(sy, l, y, l, r - l);
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

After the shift, all coordinates lie between 0 and 2 · 10^9, which still fits into an `int`. A difference lies between −2 · 10^9 and 2 · 10^9, and that fits too. Only the squares need `long`.

#### Time complexity

**O(n log n).** Sorting costs O(n log n). In the recursion, one level contains all n points once. For each point, the merge is one step, and the strip loop makes at most 7 comparisons plus one that stops it. There are about log₂ n levels, so 18 for n = 200,000.

I counted the steps. On all levels together, 3,537,856 points pass through the strip loop. For 200,000 random points there were 230,422 comparisons, and for 200,000 points on one vertical line there were 3,337,857. In all my large tests, no point needed more than 2. The number 7 is only a safe upper limit.

#### Space complexity

**O(n)** for the points and the two helper arrays. The recursion is about log₂ n deep, at most 18 or 19 calls, so the stack is no problem.

#### The bridge to the next approach

> "This is what I'd hand in. There's a second way with the same costs that doesn't need recursion. It repairs Approach 2 directly: that one looked at all points in a vertical strip. If the strip is kept sorted by y, I can pick only the ones at the right height."

### Alternative: Sweep with a sorted set

#### What I say out loud

> "I go through the points by x again. In a sorted set I keep the points that are still close enough in x, ordered by y. For a new point I look at its neighbours in the set, upwards and downwards, until the gap in y is too large."

#### Intuition

Imagine a vertical line that moves from left to right over the plane. This is called a **sweep**. The set holds the points close behind the line.

```text
the line is at E (6,5), best = 13

  set, by y:   C (4,4)   D (5,9)          A and B have left: gap 5 and 4
                  |         |
  E has y = 5     +--below  +--above
                  C: 5 -> new best        D: dy = 4, 16 >= 5 -> stop
```

Notice what the order by y saves. When D (5,9) was the new point, Approach 2 also computed the distance to B (2,1), far below. Here D looks at C, stops, and never reaches B.

#### Algorithm

1. Sort by x.
2. For each point: remove the points from the set whose gap in x is too large (gap² ≥ best). They are the oldest ones, so an index `out` is enough to find them.
3. Go down from the new point with `lower`, and up with `higher`. Stop in each direction when dy² ≥ best.
4. Put the new point into the set. The set sorts by y first, so y goes into the upper half of the key. The x in the lower half keeps points with the same y apart.

#### Why it is correct

A removed point has gap² ≥ best. For all later points the gap is at least as large, and `best` never grows. So it can't be part of a better pair. In the set, the neighbours come in the order of their distance in y, so when one is too far away, all others behind it are too. Every other earlier point is compared.

The number of comparisons is small for the same reason as before. All points in the set are at least d apart, where d is the root of `best`. The compared ones lie in a box of width d and height 2d. That is again 8 cells with at most one point each.

#### Dry run

Example 2. The set is written in the order of y.

| Point | Set after removing | Comparisons | best |
|---|---|---|---|
| A (1,7) | empty | none | none |
| B (2,1) | A | up A: 37 | 37 |
| C (4,4) | B, A | down B: 13; up A: 18 | 13 |
| D (5,9) | B, C | down C: stop (dy = 5) | 13 |
| E (6,5) | C, D | down C: 5; up D: stop (dy = 4) | 5 |
| F (8,1) | E | up E: stop (dy = 4) | 5 |
| G (9,8) | F | down F: stop (dy = 7) | 5 |
| H (11,4) | G | up G: stop (dy = 4) | 5 |

#### Java code

```java title="Alternative: sweep with a sorted set"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.Arrays;
import java.util.TreeSet;

public class Main {
    static final int SHIFT = 1_000_000_000;                 // makes every coordinate at least 0

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in);
        long[] point = new long[n];                         // x in the upper half, y in the lower half
        for (int i = 0; i < n; i++) {
            long px = read(in) + SHIFT, py = read(in) + SHIFT;
            point[i] = px << 32 | py;
        }
        Arrays.sort(point);                                 // by x, and by y if x is equal

        TreeSet<Long> near = new TreeSet<>();               // the points close behind the line, sorted by y
        long best = Long.MAX_VALUE;
        int out = 0;                                        // the points before this one have left the set
        for (int i = 0; i < n; i++) {
            long x = point[i] >> 32, y = (int) point[i];
            while (square(x - (point[out] >> 32)) >= best) near.remove(swap(point[out++]));
            long me = swap(point[i]);
            for (Long p = near.lower(me); p != null; p = near.lower(p)) {
                long dy = square(y - (p >> 32));
                if (dy >= best) break;                      // everything below is even further away
                best = Math.min(best, dy + square(x - p.intValue()));
            }
            for (Long p = near.higher(me); p != null; p = near.higher(p)) {
                long dy = square(y - (p >> 32));
                if (dy >= best) break;                      // everything above is even further away
                best = Math.min(best, dy + square(x - p.intValue()));
            }
            near.add(me);
        }
        System.out.println(best);
    }

    /** The same point with y in the upper half and x in the lower half. */
    static long swap(long p) {
        return (long) (int) p << 32 | p >> 32;
    }

    static long square(long d) {
        return d * d;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

`p.intValue()` takes the lower half of the number, which is x.

#### Time complexity

**O(n log n).** Each point enters the set once and leaves at most once. It asks for a constant number of neighbours. Each of these operations costs O(log n) in a [[c1-treemap|TreeSet]].

On my laptop, both programs took between 0.2 and 0.4 seconds for 200,000 points, including the start of the JVM. I tried random points, a vertical line and a square lattice. The differences were too small to choose a winner.

#### Space complexity

**O(n).** With points on one vertical line, the whole input stays in the set. Each entry is an object with a node around it, so this needs much more memory than arrays.

## 5. Comparison table

n = number of points. No approach uses hashing or random numbers.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Compare all pairs | O(n²) | O(n²) | O(1) |
| 2. Sort by x, stop early | O(n log n) plus the pairs checked; few for evenly spread points | O(n²) | O(n) |
| 3. Divide and conquer | O(n log n) | O(n log n) | O(n) |
| Alternative: sweep with a sorted set | O(n log n) | O(n log n) | O(n) |

The input points are not counted.

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Compare all pairs | Nothing can go wrong | 2 · 10^10 pairs | For testing, or up to a few thousand points |
| 2. Sort by x, stop early | Very short, fast on spread-out points | Quadratic if many x are close together | If you know that the points are spread out |
| 3. Divide and conquer | Guaranteed O(n log n), only arrays | Recursion plus merge, more code | The answer in an interview |
| Alternative: sweep with a sorted set | No recursion, small step from Approach 2 | Needs a sorted set with neighbour search | If your language has such a set and you like sweeps |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. Start with all pairs, mention the early stop, and name the vertical line as its bad case. This leads to the strip in a natural way.

**Is it optimal?** If a program only compares and calculates with the coordinates, O(n log n) is known to be the best possible. I'm quoting that result here, not proving it. It holds because the task contains the question whether two of n numbers are equal. With hashing into grid cells and random order, an expected O(n) is possible. For n = 200,000 that changes little, since reading the input takes a good part of the time.

**When another one is better in practice:** if you prefer one loop to a recursion, take the sweep. For a few hundred points, take Approach 1.

**Where to stop:** after Approach 3 with the explanation of the 7 partners. That argument is worth more than any further speed.

## 7. Interview script: code it and test it

### What I say while coding

> "I pack each point into one `long`, x above y, both shifted by 10^9. So I can sort a plain array without a comparator."

> "`solve` has a promise: afterwards the part is sorted by y, and `best` covers all its pairs. I write that above the method."

> "I read the x of the middle point now. After the recursive calls, the points stand in a different order, and `x[mid]` would be some other point."

> "I only compare squares: `gap * gap` and `dy * dy` against `best`. No roots, no rounding."

> "The strip can reuse the helper arrays, since the merge is finished by then."

### Testing out loud

**A normal case, Example 2:** the left half gives 13, the right half doesn't improve it. In the last step, the line is x = 6. E looks down at C and finds 4 + 1 = 5. It prints `5`. Correct.

**Only two points, (0, 0) and (3, 4):** the line is x = 3. Both points are in the strip, since `best` is still the largest `long`. (3, 4) looks down at (0, 0): 9 + 16 = 25. It prints `25`. Correct.

**The opposite corners:** the gap of the left point is −2 · 10^9, and its square is 4 · 10^18, less than the start value. Then the sum is 8 · 10^18. It prints `8000000000000000000`. Correct.

**All points with x = 5, y = 10, 1, −7, 4:** the line is always x = 5, so nobody is skipped. The parts give 64 and 36. In the last step, 4 looks at 1 and finds 9. It prints `9`. Correct.

**All points with y = 3, x = 8, 1, −4, 6:** the halves give 25 and 4. In the last step the line is x = 6. The points 1 and −4 have gaps −5 and −10 and are skipped. The point 8 has gap 2, and 4 ≥ 4, so it is skipped too. It prints `4`. Correct.

**The square (0,0), (0,1), (1,0), (1,1):** the left half gives 1. After that, every gap of 1 is too large, since 1 ≥ 1. It prints `1`. Correct.

**The closest pair on the right border:** (−10^9, 0), (−10^9, 5), (10^9, 0), (10^9, 1). The left half gives 25, the right one gives 1. In the last step the left points have the gap −2 · 10^9 and are skipped. It prints `1`. Correct.

**Official tests:** all programs on this page pass the 12 CSES tests stored with this site. They have at most 8 points, so they say nothing about speed. I also compared all programs with a check of all pairs on 3,000 small random inputs. Approach 3 and the alternative ran with 200,000 points: random, very dense, on one line, on two lines and on a lattice.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | Square, not root; largest value; no equal points |
| Slow ways | 5 min | All pairs, sort by x, and the vertical line as bad case |
| The strip | 8 min | Cut, two halves, who can be in a crossing pair |
| The box with 8 cells | 6 min | Why a constant number of partners |
| Code | 13 min | Sort, `solve`, merge, strip loop |
| Test | 4 min | Example 2, equal x, corners |
| Challenges and follow-ups | 5 min | Overflow, k nearest, higher dimensions |
| Reserve | 1 min | |

**Where the time should go:** into the strip and the box. If you can explain these, the code follows.

**If you get stuck:**

1. Say the bad case of Approach 2 aloud: all x are equal. The question "what would help here?" leads to y.
2. If the merge is too much, sort the strip by y in each call. That costs O(n log² n) and is still fast enough. Say that you know the better way.
3. If the recursion confuses you, write the sweep. It is one loop, and it grows out of Approach 2.

## 9. Interviewer challenges

### About the proof

#### Why is it enough to look at 7 points? The strip can contain all n points.

**What they are testing:** whether you understand the one argument that makes this fast.

**How to reason:** the strip can be long, but it can't be crowded. Say what keeps the points apart.

**What I say:** "The recursion has already looked at both halves. So two points on the same side are at least d apart. Below a point, only a box of width 2d and height d matters. I cut it into 8 squares with side d/2. In such a square, two points would be closer than d. So there is at most one point in each, 8 in total, and one of them is the point itself."

**Nuance:** I don't write the number 7 into the code. The loop stops by the gap in y. That's right for any number, and in practice it stops earlier.

#### What happens if many points lie exactly on the cutting line?

**What they are testing:** whether equal x values break your halves.

**How to reason:** check what the proof really needs from the two halves.

**What I say:** "Then some of them are in the left half and some in the right one. The proof needs only this: left points have x at most `line`, right points have x at least `line`. That's true after sorting, also with equal values. If all points have the same x, the strip contains everybody, but each point still looks at only a few others."

**Nuance:** the halves must be cut by place, not by the value of x. If you put all points with x ≤ line to the left, the left part may contain everybody, and the recursion never ends.

### About the code

#### Can your squares overflow?

**What they are testing:** care with number ranges.

**How to reason:** find the largest difference, square it, add two of them.

**What I say:** "The largest difference is 2 · 10^9, and its square is 4 · 10^18. The sum of two squares is at most 8 · 10^18. A `long` holds up to about 9.22 · 10^18. The other product is `gap * gap`, which is at most 4 · 10^18. So everything fits."

**Nuance:** the limit is close. With coordinates up to 2 · 10^9 in absolute value, a sum could reach 32 · 10^18, and `long` would no longer do.

#### Would it be easier to work with real distances?

**What they are testing:** whether you know the danger of floating-point numbers.

**How to reason:** ask where a root would be used and what its rounding can do.

**What I say:** "I'd have to square the result again for the output. A `double` has about 16 digits, but the answer can have 19. I tried it: for the points (−999999999, −999999999) and (999999999, 999999999) it prints 7999999983999998976 instead of 7999999984000000008. With squares, the comparison is exact and even shorter."

**Nuance:** for real coordinates that aren't whole numbers, a `double` is normal. Then I'd still compare squares and take one root at the end.

## 10. Follow-up questions the interviewer might ask

**"Print the two points, not only the distance."**
Store both points whenever `best` improves. Same O(n log n) time and O(n) space. If the original numbers are needed, carry the index of each point along in the merge.

**"What if equal points are allowed?"**
Then the answer can be 0. Check for equal neighbours after sorting. The code also finds 0 by itself: after that, `0 >= best` is true for every gap, and everything is skipped. O(n log n) time, O(n) space.

**"Can you do it in linear time?"**
Expected linear time is possible. Take the points in random order, and keep them in a hash table of grid cells with side d. A new point looks at its own cell and the cells around it. When d gets smaller, build the table again. That is rare on average: the i-th point causes it with a probability of at most 2/i. O(n) expected time, O(n) space.

**"What about points in three dimensions?"**
The same idea works. The strip becomes a slab around a plane, and the box has more cells, but still a constant number. The slab itself needs more care, because one sorted order isn't enough there. The sweep idea and the grid are easier to extend.

**"For each point, find its nearest neighbour."**
Now one global d doesn't help every point. A k-d tree is the usual tool. It takes O(log n) per point on evenly spread data, but it has a bad worst case. [[cses-nearest-campsites-ii|Nearest Campsites II]] is such a question for a different distance.

**"What if the distance is |dx| + |dy|?"**
Approach 3 still works with d as this distance: the gaps in x and y are never larger than it. The box then holds a different, but still constant, number of points. O(n log n) time.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Comparing only neighbours in the order of x.** Example 2 gives `13` instead of 5 (verified). The points D and C, D and E are neighbours, but C and E are not.
- **Comparing only neighbours in the strip.** For the points (5,1), (5,3), (9,2) it prints `17` instead of `4` (verified). The point (9,2) stands between the other two in the order of y.
- **Trusting a fast random test.** Approach 2 needs about two looks per point for random points, and up to n for points on a vertical line.
- **Forgetting the pairs across the cut.** Then the best pair of Example 2 is never seen, since C and E are in different halves.

### Implementation mistakes

> [!MISTAKE] Reading the line after the recursive calls
> If `int line = x[mid]` stands below the two calls, Example 2 prints `13` instead of `5` (verified). The calls have sorted the halves by y, so `x[mid]` is no longer the cut.

- **`int` for the squares.** With `int dx` and `int dy`, the two opposite corners give `991952896` instead of 8000000000000000000 (verified). Even (0, 0) and (50000, 50000) give `705032704` instead of 5000000000 (verified).
- **Forgetting the merge.** Then the strip isn't sorted by y, and the early stop is wrong. Example 2 prints `13` (verified).
- **Taking a root and squaring it again.** The points (3, 2) and (4, 8) give `36` instead of `37` if the result is cut to a whole number (verified).
- **Packing negative numbers without a shift.** A negative y in the lower half fills the upper half with 1 bits when the parts are combined with `|`. The shift by 10^9 avoids this.

## 12. Pattern recognition

**The pattern:** divide and conquer over a sorted order. Solve both halves. Then use their result to show that only a few pairs across the cut can matter.

**Signals in the problem statement:**

- The best pair among n objects is asked, and n is around 10^5.
- A known good value rules out everything that is far away.
- One sorted order alone has a bad case, and a second one would repair it.
- Squared distances are asked for, so whole numbers are enough.

**Related problems in this list:**

- [[cses-maximum-manhattan-distances|Maximum Manhattan Distances]]: the largest distance instead of the smallest one. There a few extreme values are enough.
- [[cses-nearest-campsites-i|Nearest Campsites I]]: the nearest point for every point of a second group.
- [[cses-convex-hull|Convex Hull]]: also sorts the points by x first and then works through them.
- [[nc-k-closest-points-to-origin|K Closest Points to Origin]]: squared distances to one fixed point, without roots.
- [[cses-area-of-rectangles|Area of Rectangles]]: a sweep over x with a structure over y.

**Takeaway:** use one coordinate to select candidates and the other one to put them in order. Then prove that the candidates can't be crowded.

## 13. 60-second revision card

**Key insight:** the halves tell you a distance d. A better pair crosses the line, lies in a strip of width 2d, and each point has at most 7 possible partners below it.

**Invariant:** after `solve(l, r)`, the part is sorted by y, and `best` is at most the squared distance of each pair in it.

**Complexity:** O(n log n) time, O(n) space, recursion depth about log₂ n.

**Code skeleton:**

```java title="Minimum Euclidean Distance with divide and conquer"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.Arrays;

public class Main {
    static long[][] p, help;                                // {x, y}
    static long best;

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in);
        p = new long[n][];
        help = new long[n][];
        for (int i = 0; i < n; i++) p[i] = new long[] {read(in), read(in)};
        Arrays.sort(p, (a, b) -> Long.compare(a[0], b[0]));
        best = Long.MAX_VALUE;
        solve(0, n);
        System.out.println(best);
    }

    static void solve(int l, int r) {
        if (r - l < 2) return;
        int mid = (l + r) / 2, size = 0;
        long line = p[mid][0];                              // before the calls
        solve(l, mid);
        solve(mid, r);
        for (int a = l, b = mid, k = l; k < r; k++) {       // merge by y
            help[k] = b == r || a < mid && p[a][1] <= p[b][1] ? p[a++] : p[b++];
        }
        System.arraycopy(help, l, p, l, r - l);
        for (int i = l; i < r; i++) {
            if ((p[i][0] - line) * (p[i][0] - line) >= best) continue;
            for (int j = size - 1; j >= 0; j--) {
                long dx = p[i][0] - help[j][0], dy = p[i][1] - help[j][1];
                if (dy * dy >= best) break;
                best = Math.min(best, dx * dx + dy * dy);
            }
            help[size++] = p[i];
        }
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

**Main traps:**

- Read `line` before the recursive calls.
- Keep the points sorted by y with a merge, or the early stop is wrong.
- Compare squares in `long`; the largest is 8 · 10^18.
- Cut by place, not by value, because x can repeat.

**What to say in one breath:** "Sort by x, cut in the middle, solve both halves. Now I know d. A better pair must cross the line, so both points are within d of it. I walk through this strip by y and compare each point with those less than d below it. A box with 8 small cells shows that there are at most 7. The merge step keeps the order by y, so it's O(n log n) in total, and I only use squares."
