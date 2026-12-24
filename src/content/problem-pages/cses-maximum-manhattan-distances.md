---
problemId: cses-maximum-manhattan-distances
title: Maximum Manhattan Distances
source: cses
sourceUrl: https://cses.fi/problemset/task/3410
difficulty: medium
patterns: [geometry, coordinate-rotation, running-extremes]
relatedLessons: [a14-deriving-optimization, a14-brute-force-first, c1-types, a1-time-complexity, a14-edge-cases]
companies: []
timeToSolve: 30
---

## 1. Problem restatement

Points arrive one after another. After each new point, print the largest Manhattan distance between any two points that have arrived so far. The Manhattan distance of two points is |x₁ − x₂| + |y₁ − y₂|. After the first point there is no pair yet, and the answer is 0.

**Example 1** (the CSES example)

- Input: `5`, then `1 1`, `3 2`, `2 4`, `2 1`, `4 5`
- Output: `0`, `3`, `4`, `4`, `7`
- Why: (1, 1) and (3, 2) have the distance 3. With (2, 4), the largest is 4, from (1, 1). The point (2, 1) changes nothing. At the end, (1, 1) and (4, 5) have the distance 7.

**Example 2** (an extra example)

```text
  5  .  B  .  .  .  D        A (3,3)  arrives first
  4  .  .  .  .  .  .        B (1,5)
  3  .  .  .  A  .  .        C (4,1)
  2  E  .  .  .  .  .        D (5,5)
  1  .  .  .  .  C  .        E (0,2)  arrives last
  y  0  1  2  3  4  5  x
```

- Input: `5`, then `3 3`, `1 5`, `4 1`, `5 5`, `0 2`
- Output: `0`, `4`, `7`, `7`, `8`
- Why: B and C have the distance 3 + 4 = 7. Later, D and E have the distance 5 + 3 = 8.

**What the problem statement guarantees**

- 1 ≤ n ≤ 2 · 10^5.
- −10^9 ≤ x, y ≤ 10^9.
- All points are different.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. The final program is very short. The work is to find out what you need to remember about the points.

**How to practise**

1. Set a timer for 30 minutes and talk out loud.
2. Write the direct solution. How many distances does it compute for n = 200,000?
3. Draw a few points. Which points could ever be part of the farthest pair? Which ones never?
4. Solve the same task for numbers on a line first.
5. Test with both examples, with one point, and with two opposite corners.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> On a line, the largest distance is the largest number minus the smallest. You need only two values. Can you turn the task in the plane into tasks on a line?

> [!HINT] Hint 2: the kind of tool you need
> Get rid of the absolute values. |a| is the larger one of a and −a. So |dx| + |dy| is the largest of four sums: dx + dy, dx − dy, −dx + dy, −dx − dy. Each of them can be written as (something about the first point) minus (the same thing about the second point).

> [!HINT] Hint 3: almost the whole plan
> For each point compute u = x + y and v = x − y. The Manhattan distance of two points is the larger one of |u₁ − u₂| and |v₁ − v₂|. So keep the smallest and the largest u, and the smallest and the largest v. After each point, print the larger one of (max u − min u) and (max v − min v). Use `long`, since a distance can be 4 · 10^9.

**Check yourself before revealing the walkthrough**

- [ ] Example 1 gives 0, 3, 4, 4, 7
- [ ] Example 2 gives 0, 4, 7, 7, 8
- [ ] The corners (−10^9, −10^9) and (10^9, 10^9) give 4000000000
- [ ] The first line is always 0, also for negative coordinates
- [ ] I can explain why x + y and x − y are enough

## 3. Interview script: understand the problem (≈3 min)

**Me:** The points come one by one, and I print a value after each one. Points are never removed?

**Interviewer:** Never.

**Me:** Then the answer can only stay the same or grow, because all old pairs stay. After a new point, only the pairs with this point are new. Let me list them for Example 2.

```text
new point    distances to the earlier points     largest so far
A (3,3)                                          0
B (1,5)      A 4                                 4
C (4,1)      A 3, B 7                            7
D (5,5)      A 4, B 4, C 5                       7
E (0,2)      A 4, B 4, C 5, D 8                  8
```

**Interviewer:** Can you keep only the two points of the farthest pair?

**Me:** After D, the farthest pair is B and C. If I keep only these two, then E is compared with B and C and finds 4 and 5. But the right answer is 8, with D. So D must be remembered, although it was in no farthest pair before. I need to find out which points matter.

**Interviewer:** How large can the answer be?

**Me:** 2 · 10^9 per axis, so 4 · 10^9. That's too large for an `int`.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| n ≤ 2 · 10^5 | 19,999,900,000 pairs are too many. Each point should cost only a few steps. |
| −10^9 ≤ x, y ≤ 10^9 | A distance goes up to 4 · 10^9. That needs `long`. |
| All points are different | Not needed. |
| Points are only added | The answer never gets smaller. |
| Time limit 1 s | Fast input, and all output in one go. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| With one point, print 0 | The first line needs no special case if the formula gives 0. |
| Print a value after each point | n lines of output, so I collect them in a `StringBuilder`. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| Only the distance is asked, not the two points | Then I can remember values instead of points. |
| I handle the points in the given order | Each answer depends on the points so far. |

### Edge cases I will keep in mind

- Only one point, with negative coordinates.
- Two opposite corners, for both diagonals.
- All coordinates negative.
- All points with the same x.
- A largest distance that comes early and never changes.

## 4. Think out loud: from first idea to best solution

> "For numbers on a line, I'd keep the smallest and the largest. In the plane there are absolute values on two axes. If I write the absolute value as a maximum, I get four plain sums. For each of the four, it's a task on a line again."

### Approach 1: Compare the new point with all earlier ones (too slow)

#### What I say out loud

> "Old pairs don't change. So for each new point I compute its distances to all earlier points and update the maximum."

#### Intuition

The answer after i points is the larger one of the old answer and the best distance of the new point.

#### Algorithm

1. Keep all points and the best distance so far.
2. For a new point, compute the distance to each earlier point. Update the best one.
3. Print the best distance.

#### Why it is correct

Each pair consists of an earlier and a later point. It is looked at when the later one arrives. Before that it doesn't exist, and afterwards it stays in the maximum.

#### Dry run

Example 2.

| New point | Distances to earlier points | Best |
|---|---|---|
| A (3,3) | none | 0 |
| B (1,5) | 4 | 4 |
| C (4,1) | 3, 7 | 7 |
| D (5,5) | 4, 4, 5 | 7 |
| E (0,2) | 4, 4, 5, 8 | 8 |

#### Java code

```java title="Approach 1: compare with all earlier points (only for small inputs)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in);
        int[] x = new int[n], y = new int[n];
        long best = 0;                                      // largest distance of all pairs so far
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < n; i++) {
            x[i] = read(in);
            y[i] = read(in);
            best = Math.max(best, farthest(x, y, i));
            out.append(best).append('\n');
        }
        System.out.print(out);
    }

    /** The largest distance from point i to an earlier point, or 0 if there is none. */
    static long farthest(int[] x, int[] y, int i) {
        long far = 0;
        for (int j = 0; j < i; j++) {
            far = Math.max(far, Math.abs((long) x[i] - x[j]) + Math.abs((long) y[i] - y[j]));
        }
        return far;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n²).** For n = 200,000 that is 19,999,900,000 distances, about 200 seconds by the rough rule of 10^8 simple steps per second.

#### Space complexity

**O(n)**, since all points must be kept.

#### The bridge to the next approach

> "For each new point I search for the partner that is farthest away. Let me look at one direction only. Suppose the partner is to the lower left. Then the distance is (x + y) of the new point minus (x + y) of the partner. The new point's part is fixed. So the best partner is the one with the smallest x + y, and that is the same point for everybody. I don't have to search. I only have to remember it. There are four such directions."

### Approach 2: One best partner for each of the four directions

#### What I say out loud

> "Without absolute values, the distance is one of four sums, depending on the signs of dx and dy. For each choice of signs, a point has a score, for example x + y or x − y. The distance is the score of one point minus the score of the other. So for each direction I remember the smallest score so far."

#### Intuition

For any number a, |a| is the larger one of a and −a. Let dx = x₁ − x₂ and dy = y₁ − y₂. Then the distance |dx| + |dy| is the largest of these four sums:

```text
signs     sum           = score of point 1   -  score of point 2
 + +       dx + dy         ( x1 + y1)        -  ( x2 + y2)
 + -       dx - dy         ( x1 - y1)        -  ( x2 - y2)
 - +      -dx + dy         (-x1 + y1)        -  (-x2 + y2)
 - -      -dx - dy         (-x1 - y1)        -  (-x2 - y2)
```

Notice that each line contains a subtraction of two scores, and each score belongs to one point alone. That is what makes the task easy: the score can be computed when the point arrives, without knowing its partner.

The right line is the one whose signs fit to dx and dy. The other lines give smaller or equal values. So nobody has to find out which line is right: the maximum of all four is the distance.

#### Algorithm

1. For each of the four sign patterns k, keep `low[k]`, the smallest score so far.
2. For a new point, compute its four scores. For each k, first update `low[k]`, then compare `score - low[k]` with the best distance.
3. Print the best distance.

#### Why it is correct

The largest distance from the new point to an earlier one is the maximum over all partners and all four patterns of (own score − score of the partner). For a fixed pattern, this is largest for the smallest partner score, which is `low[k]`.

Each value `score - low[k]` belongs to a real pair, and it is at most the distance of this pair. So the result is never too large. If the new point itself has the smallest score, the difference is 0, which changes nothing.

#### Dry run

Example 2. Each cell shows score − low = difference, after `low` was updated.

| Point | + + | + − | − + | − − | Best |
|---|---|---|---|---|---|
| A (3,3) | 6 − 6 = 0 | 0 − 0 = 0 | 0 − 0 = 0 | −6 + 6 = 0 | 0 |
| B (1,5) | 6 − 6 = 0 | −4 + 4 = 0 | 4 − 0 = 4 | −6 + 6 = 0 | 4 |
| C (4,1) | 5 − 5 = 0 | 3 + 4 = 7 | −3 + 3 = 0 | −5 + 6 = 1 | 7 |
| D (5,5) | 10 − 5 = 5 | 0 + 4 = 4 | 0 + 3 = 3 | −10 + 10 = 0 | 7 |
| E (0,2) | 2 − 2 = 0 | −2 + 4 = 2 | 2 + 3 = 5 | −2 + 10 = 8 | 8 |

For E, the best partner in the last column is D with the score −10. This is the point that the "keep only the farthest pair" idea had thrown away.

#### Java code

```java title="Approach 2: one best partner for each of the four directions"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.Arrays;

public class Main {
    static final int[][] SIGNS = {{1, 1}, {1, -1}, {-1, 1}, {-1, -1}};

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in);
        long[] low = new long[4];                           // low[k] = smallest score of the points so far
        Arrays.fill(low, Long.MAX_VALUE);
        long best = 0;
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < n; i++) {
            int x = read(in), y = read(in);
            for (int k = 0; k < 4; k++) {
                long score = (long) SIGNS[k][0] * x + (long) SIGNS[k][1] * y;
                low[k] = Math.min(low[k], score);           // the point itself may be the lowest: that gives 0
                best = Math.max(best, score - low[k]);
            }
            out.append(best).append('\n');
        }
        System.out.print(out);
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n).** Each point costs four small rounds, so 800,000 rounds for n = 200,000.

#### Space complexity

**O(1)** besides the output: four numbers. The text that is printed needs O(n).

#### The bridge to the next approach

> "This is already fast. But look at the four scores. The last one is −(x + y), the first one with the opposite sign. The smallest −(x + y) belongs to the largest x + y. So two of my four directions are about the same number x + y, and the other two are about x − y. In shorter words: only two numbers per point matter, and for each I need the smallest and the largest."

### Approach 3: Turn the plane, u = x + y and v = x − y (recommended)

#### What I say out loud

> "I give each point two new coordinates, u = x + y and v = x − y. In these, the Manhattan distance is the larger one of the two coordinate differences. So the largest distance is the spread of u or the spread of v, whichever is larger. I keep four numbers: smallest and largest u, smallest and largest v."

#### Intuition

**The formula.** The four sums from Approach 2 are du, dv, −dv and −du, where du and dv are the differences in u and v. So:

```text
|dx| + |dy|  =  max( |du| , |dv| )        u = x + y,   v = x - y
```

Which one of the four sums is the distance depends only on the signs:

```mermaid title="Without absolute values: which sum is the distance?"
flowchart TD
    A{"dx >= 0?"} -->|yes| B{"dy >= 0?"}
    A -->|no| C{"dy >= 0?"}
    B -->|yes| D["dx + dy = du"]
    B -->|no| E["dx - dy = dv"]
    C -->|yes| F["-dx + dy = -dv"]
    C -->|no| G["-dx - dy = -du"]
```

Notice that y with the same sign as x leads to u, and different signs lead to v.

**The picture.** Take all points with a distance of at most 2 from a point P. In x and y they form a diamond. In u and v they fill a square:

```text
   in x and y                 in u and v

  .  .  *  .  .               *  .  *  .  *      v = +2
  .  *  *  *  .               .  *  .  *  .
  *  *  P  *  *               *  .  P  .  *      v =  0
  .  *  *  *  .               .  *  .  *  .
  .  .  *  .  .               *  .  *  .  *      v = -2
                             u=-2    0   +2
```

Both sides show the same 13 points. The empty places on the right can't be reached: x + y and x − y differ by 2y, so u and v are both even or both odd. The plane was turned by 45 degrees (and stretched, and mirrored). The useful part is this: a square has sides that are parallel to the axes, and so u and v can be handled one after the other.

**The largest distance.** For all points together, put a box around them in u and v. The longer side of this box is the answer. For Example 2 at the end:

```text
u:  2 (E) ........... 5 (C) 6 (A,B) ........... 10 (D)    spread 8
v: -4 (B) .. -2 (E) .. 0 (A,D) ....... 3 (C)              spread 7

answer = max(8, 7) = 8, from E and D
```

#### Algorithm

1. Start with `minU`, `minV` at a very large value and `maxU`, `maxV` at a very small one.
2. For each point, compute x + y and x − y and update the four numbers.
3. Print the larger one of `maxU - minU` and `maxV - minV`.

#### Why it is correct

**The formula.** Among du, −du, dv and −dv, one has the signs that turn dx and dy into |dx| and |dy|. So |dx| + |dy| is one of the four. All others are at most |dx| + |dy|, since a wrong sign can only make a term smaller. So the maximum of the four is exactly the distance, and that maximum is max(|du|, |dv|).

**The largest pair.** The largest value of max(|du|, |dv|) over all pairs is the larger one of "largest |du|" and "largest |dv|", because the order of taking maxima doesn't matter. The largest |du| among some numbers is their maximum minus their minimum. The same holds for v.

**Invariant:** after each point, the four variables hold the smallest and largest u and v of all points so far. With one point, both spreads are 0, which is the required first answer.

**The 30-second version to say to the interviewer:**

> "An absolute value is the larger one of a and −a. So |dx| + |dy| is the maximum of four signed sums. Two of them are plus or minus the difference in x + y, the other two are plus or minus the difference in x − y. So with u = x + y and v = x − y, the distance is max(|du|, |dv|). The largest |du| over all pairs is max u minus min u, and the same for v. I update four numbers per point and print the larger spread. That's O(n) time and constant memory."

#### Dry run

Example 2.

| Point | u | v | u from … to | v from … to | Spread u | Spread v | Output |
|---|---|---|---|---|---|---|---|
| A (3,3) | 6 | 0 | 6 … 6 | 0 … 0 | 0 | 0 | 0 |
| B (1,5) | 6 | −4 | 6 … 6 | −4 … 0 | 0 | 4 | 4 |
| C (4,1) | 5 | 3 | 5 … 6 | −4 … 3 | 1 | 7 | 7 |
| D (5,5) | 10 | 0 | 5 … 10 | −4 … 3 | 5 | 7 | 7 |
| E (0,2) | 2 | −2 | 2 … 10 | −4 … 3 | 8 | 7 | 8 |

D doesn't change the answer, but it moves the upper end of u to 10. That is all we need to remember of it. The point E uses it one step later.

#### Java code

```java title="Approach 3: turn the plane, u = x + y and v = x - y (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in);
        long minU = Long.MAX_VALUE, maxU = Long.MIN_VALUE;  // u = x + y
        long minV = Long.MAX_VALUE, maxV = Long.MIN_VALUE;  // v = x - y
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < n; i++) {
            long x = read(in), y = read(in);
            minU = Math.min(minU, x + y);
            maxU = Math.max(maxU, x + y);
            minV = Math.min(minV, x - y);
            maxV = Math.max(maxV, x - y);
            out.append(Math.max(maxU - minU, maxV - minV)).append('\n');
        }
        System.out.print(out);
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

The values u and v lie between −2 · 10^9 and 2 · 10^9. A spread can be 4 · 10^9, so the variables are `long`.

#### Time complexity

**O(n).** Each point needs two additions, four comparisons and one output. For n = 200,000 that is far below the rough 10^8 steps per second. Reading and printing take most of the time.

#### Space complexity

**O(1)** besides the output. The points are not stored. The collected text has O(n) characters, about 2 MB at most.

## 5. Comparison table

n = number of points. No approach depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Compare with all earlier points | O(n²) | O(n²) | O(n) |
| 2. One best partner per direction | O(n) | O(n) | O(1) |
| 3. Turn the plane | O(n) | O(n) | O(1) |

The output is not counted here.

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Compare with all earlier points | Follows the definition | 2 · 10^10 distances | For testing |
| 2. One best partner per direction | Easy to extend to three or more dimensions | Four scores where two would do | If the points have more coordinates |
| 3. Turn the plane | Shortest code; the same turn solves many other tasks | You must know or derive the formula | The answer in an interview |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. Derive it aloud from the four signs, as in Approach 2. If you only state the formula, expect the question where it comes from.

**Is it optimal?** Each point can change the answer, so in the worst case every correct program must look at essentially all of them. That is Ω(n), and there are n numbers to print. So O(n) is the best possible.

**When another one is better in practice:** in three dimensions the turn doesn't give such a neat picture, but the sign patterns still work. Then use Approach 2 with 8 patterns, or 4 of them with minimum and maximum.

**Where to stop:** right here. Spend the remaining time on the proof and on follow-ups.

## 7. Interview script: code it and test it

### What I say while coding

> "Four variables: smallest and largest x + y, smallest and largest x − y."

> "The minimum starts at the largest `long` and the maximum at the smallest `long`. After the first point, they hold real values. I never subtract the start values."

> "x and y are `long`, so the sums and the spreads are computed in `long`."

> "I don't store the points. I read one, update, and append one line."

### Testing out loud

**A normal case, Example 1:** the pairs (u, v) are (2, 0), (5, 1), (6, −2), (3, 1), (9, −1). The spreads of u are 0, 3, 4, 4, 7. The spreads of v are 0, 1, 3, 3, 3. It prints `0 3 4 4 7`, one per line. Correct.

**One point, (−4, −9):** u = −13 and v = 5. Both spreads are 0. It prints `0`. Correct.

**Opposite corners, (−10^9, −10^9) and (10^9, 10^9):** u goes from −2 · 10^9 to 2 · 10^9, v stays 0. It prints `0` and `4000000000`. Correct.

**The other diagonal, (−10^9, 10^9) and (10^9, −10^9):** now u stays 0, and v has the spread 4 · 10^9. It prints `0` and `4000000000`. Correct.

**Only negative, (−5, −5), (−7, −1), (−6, −6):** u is −10, −8, −12, and v is 0, −6, 0. The spreads are 0 and 0, then 2 and 6, then 4 and 6. It prints `0 6 6`. Correct.

**The same x, (2, 7), (2, −3), (2, 0):** both spreads are 10 after the second point. It prints `0 10 10`. Correct.

**An early maximum, (0, 3), (3, 0), (0, 0), (1, 1):** the second point gives v the spread 6. The spread of u grows only to 3. It prints `0 6 6 6`. Correct.

**Official tests:** the site stores one small CSES test with 100 points, and all programs pass it. I also compared all programs with a loop over all pairs on 3,000 small random inputs. Approaches 2 and 3 ran with 200,000 points for which the answers are known, for example a growing diamond.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | Only additions, first answer 0, size of a distance |
| Slow way | 4 min | New pairs only; why the farthest pair alone isn't enough |
| Four signs | 10 min | Absolute value as a maximum, scores per point |
| The turn | 5 min | Two numbers u and v, the formula |
| Code | 5 min | Four variables |
| Test | 4 min | Both diagonals, one point |
| Challenges and follow-ups | 12 min | Removing points, nearest point, more dimensions |
| Reserve | 2 min | |

**Where the time should go:** into the four signs. After that, the code takes a few minutes.

**If you get stuck:**

1. Solve the task on a line and say what you remember: two numbers.
2. Fix one direction, "the partner is to the lower left", and write the distance without absolute values.
3. If you don't see the turn, hand in Approach 2. It has the same O(n), and it's a complete solution.

## 9. Interviewer challenges

### About the formula

#### Why is the Manhattan distance the maximum of |du| and |dv|, and not their sum?

**What they are testing:** whether you can derive the formula or only remember it.

**How to reason:** write |dx| + |dy| as one of four signed sums. Then compare the four.

**What I say:** "|dx| is the maximum of dx and −dx. So |dx| + |dy| is the maximum of the four sums with plus or minus. These are du, −du, dv and −dv. The maximum of du and −du is |du|, and so on. So it's max(|du|, |dv|). A quick test: for dx = 3 and dy = 1, du is 4 and dv is 2, and the distance is 4. The sum would be 6."

**Nuance:** the largest-coordinate distance max(|a|, |b|) has its own name, Chebyshev distance. So the turn changes Manhattan distances into Chebyshev distances.

#### Couldn't you use the box around the points in x and y?

**What they are testing:** whether you see the difference between "each axis alone" and "both axes at once".

**How to reason:** ask if the extreme x and the extreme y must belong to the same pair.

**What I say:** "No. The width plus the height of that box is an upper bound, but the extreme values can belong to different pairs. For (1, 0), (0, 1), (2, 1), (1, 2), the box gives 2 + 2 = 4, but the largest distance is 2. In u and v I take a maximum and not a sum. One extreme pair on one axis is enough, so this problem can't happen."

**Nuance:** it can happen that a point is extreme in u and another pair is extreme in v. That's fine, since only the larger spread counts, and that one belongs to a real pair.

### About changes

#### What if points can also be removed?

**What they are testing:** whether you see which part of your solution depends on "only additions".

**How to reason:** the formula stays true. Only keeping the four extreme values gets harder.

**What I say:** "The answer is still the larger spread. But if the point with the largest u is removed, I need the next one. So I keep all u values and all v values in two sorted multisets, for example a `TreeMap` from value to count. The first and the last key give the spread. Each change costs O(log n)."

**Nuance:** counts are needed, since different points can have the same u, such as A and B in Example 2.

## 10. Follow-up questions the interviewer might ask

**"Print the two points, too."**
Store the point next to each of the four extreme values. Then the larger spread names its two points. O(n) time and O(1) space.

**"For each point, find the distance to its farthest partner."**
With all points known, it is the maximum of u − min u, max u − u, v − min v and max v − v. O(n) time in total. Without the turn, this looks much harder.

**"And the distance to the nearest partner?"**
Then four numbers are not enough, because the nearest one must be close in both coordinates. A sweep with a Fenwick tree does it in O(n log n) time and O(n) space. See [[cses-nearest-campsites-i|Nearest Campsites I]] and [[cses-nearest-campsites-ii|Nearest Campsites II]].

**"What about three dimensions?"**
There are 8 sign patterns, and opposite ones belong together. So keep the smallest and largest value of the 4 sums x ± y ± z. In d dimensions it's 2^(d−1) sums: O(n · d · 2^d) time at most, O(2^d) space.

**"The largest ordinary distance instead?"**
The farthest pair lies on the convex hull of the points. Build the hull and walk around it with two pointers (rotating calipers). O(n log n) time for a fixed set of points, O(n) space. See [[cses-convex-hull|Convex Hull]].

**"Count the pairs with a Manhattan distance of at most d."**
In u and v this asks for points in a square. Sort by u, slide a window of width d, and count the v values in the window with a Fenwick tree. O(n log n) time, O(n) space.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Keeping only the farthest pair.** If each new point is compared only with the current farthest pair, Example 2 ends with `7` instead of 8 (verified). D was thrown away, and E needs it.
- **Adding the spreads of x and y.** Example 2 then gives `0 4 7 8 9` instead of 0, 4, 7, 7, 8 (verified). The extreme x and the extreme y belong to different pairs.
- **Adding |du| and |dv|.** Example 1 gives `0 4 7 7 10` (verified). The formula needs the maximum.
- **Using only x + y.** Example 2 gives `0 0 1 5 8` (verified). The last answer is right, which makes the bug hard to see. Points on the other diagonal need x − y.

### Implementation mistakes

> [!MISTAKE] int variables
> With `int`, the two corners (−10^9, −10^9) and (10^9, 10^9) print `0` and `0` instead of 0 and 4000000000 (verified). u itself fits into an `int`, but the spread doesn't. It becomes negative, and the maximum with the other spread 0 hides it.

- **Starting the extremes with 0.** Then the point (0, 0) is silently part of the set. For the single point (−4, −9) the program prints `13` instead of 0 (verified).
- **Printing the best distance of the new point only.** Example 1 gives `0 3 4 3 7` (verified). The old maximum must be kept.
- **Printing line by line with `System.out.println`.** 200,000 separate prints are slow. Collect the output first.

## 12. Pattern recognition

**The pattern:** replace an absolute value by a maximum of signed sums. Then each point gets a score of its own, and only the extreme scores matter. For Manhattan distances this is the turn u = x + y, v = x − y.

**Signals in the problem statement:**

- "Manhattan distance" together with "maximum", "at most d", or "within distance d".
- Expressions such as |a − b| + |c − d| that should be as large as possible.
- A diamond-shaped area on a grid.
- An answer after each added element, with no removals.

**Related problems in this list:**

- [[cses-all-manhattan-distances|All Manhattan Distances]]: the sum instead of the maximum. There, x and y can be handled separately without a turn.
- [[cses-nearest-campsites-i|Nearest Campsites I]]: the minimum. The four directions come back, but each one needs a data structure.
- [[cses-nearest-campsites-ii|Nearest Campsites II]]: the same with an answer for each query.
- [[cses-pizzeria-queries|Pizzeria Queries]]: splits |a − b| into two cases with a score per building.
- [[cses-minimum-euclidean-distance|Minimum Euclidean Distance]]: the smallest distance of all pairs, for the ordinary distance.

**Takeaway:** for a maximum, an absolute value is no obstacle. Write it as the maximum of both signs and pull the two points apart.

## 13. 60-second revision card

**Key insight:** |dx| + |dy| = max(|du|, |dv|) with u = x + y and v = x − y. So the largest distance is the larger one of the spreads of u and v.

**Invariant:** `minU`, `maxU`, `minV`, `maxV` are the extreme values of all points so far.

**Complexity:** O(n) time, O(1) space besides the output.

**Code skeleton:**

```java title="Maximum Manhattan Distances with x + y and x - y"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in);
        long far = Long.MAX_VALUE;
        long minU = far, maxU = -far, minV = far, maxV = -far;
        StringBuilder out = new StringBuilder();
        while (n-- > 0) {
            long x = read(in), y = read(in), u = x + y, v = x - y;
            minU = Math.min(minU, u);
            maxU = Math.max(maxU, u);
            minV = Math.min(minV, v);
            maxV = Math.max(maxV, v);
            out.append(Math.max(maxU - minU, maxV - minV)).append('\n');
        }
        System.out.print(out);
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

**Main traps:**

- The spread can be 4 · 10^9, so use `long`.
- Take the maximum of the two spreads, not the sum.
- Don't start the extremes with 0.
- Both u and v are needed.

**What to say in one breath:** "The absolute values are maxima over signs, so the distance is the maximum of four signed sums. Two of them use x + y, two use x − y. Each sum is a value of one point minus the same value of the other. So the largest distance is the larger spread, of x + y or of x − y. I keep four extremes and print after each point."
