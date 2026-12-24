---
problemId: cses-convex-hull
title: Convex Hull
source: cses
sourceUrl: https://cses.fi/problemset/task/2195
difficulty: medium
patterns: [geometry, convex-hull, sorting, monotonic-stack]
relatedLessons: [a5-stack, a5-monotonic-stack, a3-comparator-sorting, a1-time-complexity]
companies: []
timeToSolve: 40
---

## 1. Problem restatement

You get n different points. Imagine a nail at each point and a rubber band around all of them. When you let the band go, it becomes tight. Its shape is called the convex hull of the points.

Print all given points that the band touches. That includes points in the middle of a straight side, not only the corners. First print how many there are, and then the points, in any order.

**Example 1** (the CSES example)

```text
Input        Output
6            4
2 1          2 1
2 5          2 5
3 3          4 4
4 3          6 3
4 4
6 3
```

The band has the corners (2, 1), (6, 3) and (2, 5). The point (4, 4) lies exactly on the side from (6, 3) to (2, 5), so it belongs to the answer. The points (3, 3) and (4, 3) are inside.

**Example 2** (an extra example)

```text
Input        Output
7            5
2 0          0 0
0 0          2 0
3 2          4 0
4 4          4 4
1 1          2 4
4 0
2 4
```

Here, (2, 0) is on the lower side, between (0, 0) and (4, 0). The points (1, 1) and (3, 2) are inside. Any order of the five points is accepted.

**What the problem statement guarantees**

- 3 ≤ n ≤ 2 · 10^5.
- All coordinates are whole numbers from −10^9 to 10^9.
- All points are different, and the area of the hull is positive. So the points are not all on one line.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. Everybody can draw the rubber band. The difficulty is to find it with a program that can't look at the whole picture.

**How to practise**

1. Set a timer for 40 minutes and talk out loud.
2. Draw Example 2. Write down a condition that is true for each side of the band and false for all other pairs of points.
3. How much work is it to test your condition for all pairs, with n = 200,000?
4. Now walk along the band in your drawing. What do you notice at each point on the way? In which direction do you turn?
5. Test with both examples, and with nine points in a 3 × 3 grid.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Walk along the lower part of the band from the leftmost to the rightmost point. You never turn right. You only go straight on or turn left. If a way through some points has a right turn, which of these points can't be on the band?

> [!HINT] Hint 2: the kind of tool you need
> Sort the points from left to right and add them one after the other to a chain. If the newest three points make a right turn, the middle one is wrong. Then look again, because the point before it may be wrong now too. A structure where you add and remove only at the end is enough.

> [!HINT] Hint 3: almost the whole plan
> Sort by x, then by y. Go through the points and keep a stack. While the last two points on the stack and the new point make a right turn (cross product less than 0), remove the last one. Then add the new point. This gives the lower part. Do the same from right to left for the upper part. Don't remove points if the cross product is 0, because points on a side belong to the answer.

**Check yourself before revealing the walkthrough**

- [ ] Both examples give the right set of points
- [ ] Points in the middle of a side are printed, also on vertical sides
- [ ] No point is printed twice
- [ ] The number in the first line is right
- [ ] I can say why the loop inside of the loop is not O(n²)

## 3. Interview script: understand the problem (≈4 min)

**Me:** The hull is the smallest shape without dents that contains all points, like a rubber band. You want the given points on it?

**Interviewer:** Yes.

**Me:** Only the corners, or also points in the middle of a side?

**Interviewer:** All points on the border.

**Me:** Good that I asked. Many descriptions of this problem keep only the corners. Is the order of the output important?

**Interviewer:** No, any order. But each point only once.

**Me:** Let me draw Example 2.

```text
 y
 4 |      E-----D          corners:         A (0,0) C (4,0) D (4,4) E (2,4)
 3 |     /      |          on a side:       B (2,0)
 2 |    /    q  |          inside:          p (1,1) q (3,2)
 1 |   / p      |
 0 +--A-----B---C-- x
```

**Me:** On a walk from A over B, C, D and E, I go straight on at B and turn left at all the others. I never turn right. That's probably the key.

**Interviewer:** What about points that are all on one line?

**Me:** The statement says that the area is positive, so that can't happen. And all points are different. Good, then every side has two different ends.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| n ≤ 2 · 10^5 | n² = 4 · 10^10 is too much. Sorting is fine. |
| Coordinates from −10^9 to 10^9 | Cross products of three points reach 4 · 10^18. They need `long`. |
| All points are different | No arrow between two points is (0, 0). |
| The area is positive | The lower and the upper part of the band share only the two outermost points. |
| Time limit 1 s | Up to 400,000 numbers in and out need fast input and output. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Points in the middle of a side count | I remove a point only at a real right turn, never when it goes straight on. |
| Any order | I print them in the order in which I find them. |
| Each point once | I must take care of the points where the two parts meet. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The input has no special order | Nothing is said about it, so I sort myself. |

### Edge cases I will keep in mind

- Only three points: all of them are on the hull.
- Points on the lower, upper, left and right side, for example a full grid.
- Many points with the smallest x, and many with the largest x.
- Points that miss the border by a tiny distance.
- The largest coordinates.

## 4. Think out loud: from first idea to best solution

> "A side of the band has all points on one side of it. I can test that for all pairs, but that's n³. If I walk along the band and look for the next corner, it's n steps per corner. If I sort the points first, I can build the band from left to right, and wrong points are removed by a simple rule about turns."

All approaches use the **cross product** for three points a, b, c: it is positive if the way from a over b to c is a left turn, negative for a right turn, and 0 if the three points are on one line. [[cses-point-location-test|Point Location Test]] explains it from the beginning and proves that it fits into `long` for these coordinates.

### Approach 1: Try all pairs of points (too slow)

#### What I say out loud

> "Two points are on the same side of the band exactly if no other point is on the right of the line through them, in one of the two directions. I test this for all pairs. All points in such pairs are the answer."

#### Intuition

Put a long ruler against the band. It touches a side, and all points are on one side of the ruler.

```text
 A -> C: all others are on the left      A -> q: C is on the right, so
                                         A and q are not on one side
      E     D                                 E     D
          q                                       q
        p                                       p  .'
      A --B-- C --->                          A  .    C  <- right
```

#### Algorithm

1. For each ordered pair of different points a and b, go through all points c.
2. If no cross product (a, b, c) is negative, mark a and b.
3. Print all marked points.

#### Why it is correct

**Marked points are on the border:** if no point is on the right of the line through a and b, the whole hull is on its left side or on it. A point on such a line can't be inside of the hull, because around an inside point there are places in all directions.

**No border point is missed:** a border point lies on some side of the hull. Both ends of this side are given points. Let b be such an end, different from the point a itself. In one of the two directions, the line through a and b has all points on its left. So the pair is found, also if a is in the middle of the side.

#### Dry run

Example 2 has 7 · 6 = 42 ordered pairs. These six pass the test, in the order of the program:

| Pair (a, b) | Points on the line | Newly marked |
|---|---|---|
| (2, 0), (4, 0) | (0, 0) | (2, 0), (4, 0) |
| (0, 0), (2, 0) | (4, 0) | (0, 0) |
| (0, 0), (4, 0) | (2, 0) | – |
| (4, 4), (2, 4) | none | (4, 4), (2, 4) |
| (4, 0), (4, 4) | none | – |
| (2, 4), (0, 0) | none | – |

Five points are marked. The other 36 pairs fail, because some point is on the right. The points (1, 1) and (3, 2) are never marked.

#### Java code

```java title="Approach 1: try all pairs of points (only for small inputs)"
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
        List<Integer> hull = tryPairs(x, y);
        StringBuilder out = new StringBuilder().append(hull.size()).append('\n');
        for (int i : hull) out.append(x[i]).append(' ').append(y[i]).append('\n');
        System.out.print(out);
    }

    static List<Integer> tryPairs(long[] x, long[] y) {
        int n = x.length;
        boolean[] border = new boolean[n];
        for (int a = 0; a < n; a++) {
            for (int b = 0; b < n; b++) {
                if (a == b) continue;
                boolean allLeft = true;                 // is no point on the right of the line from a to b?
                for (int c = 0; c < n && allLeft; c++) allLeft = cross(x, y, a, b, c) >= 0;
                if (allLeft) {
                    border[a] = true;
                    border[b] = true;
                }
            }
        }
        List<Integer> hull = new ArrayList<>();
        for (int i = 0; i < n; i++) if (border[i]) hull.add(i);
        return hull;
    }

    /** Positive if a, b, c is a left turn, negative if it is a right turn, 0 if the three are on one line. */
    static long cross(long[] x, long[] y, int a, int b, int c) {
        return (x[b] - x[a]) * (y[c] - y[a]) - (y[b] - y[a]) * (x[c] - x[a]);
    }

    static int next() throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

I read with `StreamTokenizer` and collect the output in a `StringBuilder`, because both are fast for 400,000 numbers.

#### Time complexity

**O(n³)** in the worst case: n · (n − 1) pairs and up to n points for each. Many pairs stop early, but nothing guarantees that. For n = 200,000 the bound is 8 · 10^15, which is hopeless.

#### Space complexity

**O(n)** for the points and the marks.

#### The bridge to the next approach

> "Most pairs are nonsense. If I already stand on a corner, I don't need to try all pairs. I need only the one next corner. And I can find that with a single pass over the points: always keep the candidate that is furthest to the right."

### Approach 2: Wrap around the points (too slow in the worst case)

#### What I say out loud

> "I start at the lowest of the leftmost points, which is a corner for sure. Then I look for the next corner: the point such that nobody is on the right of the line to it. I walk from corner to corner until I'm back."

#### Intuition

This is how you would wrap a string around the nails, and it's called **gift wrapping**.

```mermaid title="Example 2: from corner to corner, with the points found on each side"
flowchart LR
    A["(0, 0)"] -->|"passes (2, 0)"| C["(4, 0)"]
    C --> D["(4, 4)"]
    D --> E["(2, 4)"]
    E --> A
```

Notice that only corners are used as starting points. If I started from the middle of a side, both ends of the side would be on the same line in opposite directions, and "nobody is on the right" could be true for a step backwards.

#### Algorithm

1. Start at a = the point with the smallest x, and among those with the smallest y.
2. Take any other point as the candidate b. Go through all points c. If c is on the right of the line from a to b, c becomes the new candidate. If c is on the line and further away than b, too.
3. Add a to the answer, and all points strictly between a and b.
4. Continue with a = b until b is the start again.

#### Why it is correct

The start is a corner: nothing is to the left of it, and nothing with the same x is below it.

Seen from a corner, all other points lie within less than half a turn. So "further to the right" is a proper order, and one pass finds the last one in this order. Nobody is on the right of the line to it, so it's on the next side of the hull. By taking the furthest point on the line, b is the other end of the side, which is again a corner.

All points on the line from a to b are between a and b, because these are the ends of the side. So step 3 finds each border point on this side. The next side adds its own points. The ends are added only once, as the start of their side.

#### Dry run

Example 2, with the input order (2, 0), (0, 0), (3, 2), (4, 4), (1, 1), (4, 0), (2, 4).

| Corner a | Candidates b, one after the other | Between a and b | Hull so far |
|---|---|---|---|
| (0, 0) | (2, 0), then (4, 0) because it's further away | (2, 0) | (0,0) (2,0) |
| (4, 0) | (2, 0), (0, 0), (3, 2), (4, 4) | – | (0,0) (2,0) (4,0) |
| (4, 4) | (2, 0), (0, 0), (2, 4) | – | (0,0) (2,0) (4,0) (4,4) |
| (2, 4) | (2, 0), (0, 0) | – | (0,0) (2,0) (4,0) (4,4) (2,4) |

The last b is the start, so the walk ends with 5 points.

#### Java code

```java title="Approach 2: wrap around the points (only for small numbers of corners)"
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
        List<Integer> hull = wrap(x, y);
        StringBuilder out = new StringBuilder().append(hull.size()).append('\n');
        for (int i : hull) out.append(x[i]).append(' ').append(y[i]).append('\n');
        System.out.print(out);
    }

    static List<Integer> wrap(long[] x, long[] y) {
        int n = x.length, start = 0;                    // the lowest of the leftmost points is a corner
        for (int i = 1; i < n; i++) if (x[i] < x[start] || x[i] == x[start] && y[i] < y[start]) start = i;
        List<Integer> hull = new ArrayList<>();
        int a = start;
        do {
            int b = a == 0 ? 1 : 0;                     // the best next corner so far
            for (int c = 0; c < n; c++) {
                if (c == a || c == b) continue;
                long side = cross(x, y, a, b, c);
                if (side < 0 || side == 0 && far(x, y, a, c) > far(x, y, a, b)) b = c;
            }
            hull.add(a);
            for (int c = 0; c < n; c++) {               // points between the two corners
                if (c != a && c != b && cross(x, y, a, b, c) == 0) hull.add(c);
            }
            a = b;
        } while (a != start);
        return hull;
    }

    /** For points in the same direction from a, this number grows with the distance. */
    static long far(long[] x, long[] y, int a, int c) {
        return Math.abs(x[c] - x[a]) + Math.abs(y[c] - y[a]);
    }

    /** Positive if a, b, c is a left turn, negative if it is a right turn, 0 if the three are on one line. */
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

**O(n · c)**, where c is the number of corners: two passes over all points for each corner. If there are only a few corners, this is very fast. In the worst case, every point is a corner, and it becomes O(n²). My tests contain a convex shape with 190,880 corners. There, two passes for each corner are about 7 · 10^10 steps.

#### Space complexity

**O(n)** for the points and the answer.

#### The bridge to the next approach

> "Each corner costs a pass over all points, and I learn nothing for the next corner. If the points were sorted from left to right, the next points of the band would come in this order. I'd only have to decide which ones to drop. And my drawing said how: on the band, there's never a right turn."

### Approach 3: Monotone chain (recommended)

#### What I say out loud

> "I sort the points by x, and by y for equal x. Then I build the lower part of the band from left to right. I add each point to the end. If the last three points make a right turn, the middle one is not on the band, and I remove it. Then I do the same from right to left for the upper part."

#### Intuition

Look at three points a, b, c from left to right:

```text
 a right turn at b                      a left turn at b

        b                               a               c
      '   '                               '           '
    '       '                                '     '
  a . . . . . c                                 b

 b is above the line from a to c.       b is below the line from a to c.
 It can't be on the lower part.         It may be on the lower part.
```

If b is removed, the points a and c become neighbours. Now the point before a, a and c may make a right turn. So I check again, until there's no right turn or only one point is left.

I only add and remove at the end of the chain. That's a **stack**. This way of building the hull is called the **monotone chain**, or Andrew's algorithm, because the points come in sorted order.

For the lower part of Example 2, the chain grows and shrinks like this:

```text
add (0,0)     (0,0)
add (1,1)     (0,0) (1,1)
add (2,0)     (0,0) (2,0)                (1,1) removed: right turn
add (2,4)     (0,0) (2,0) (2,4)
add (3,2)     (0,0) (2,0) (3,2)          (2,4) removed: right turn
add (4,0)     (0,0) (2,0) (4,0)          (3,2) removed: right turn
add (4,4)     (0,0) (2,0) (4,0) (4,4)
```

Notice two things. When (4, 0) comes, the point (2, 0) stays, because (0, 0), (2, 0), (4, 0) go straight on. And points like (2, 4) may be in the chain for a while, although they belong to the upper part. The program can't know that yet.

#### Algorithm

1. Sort the points by x, then by y.
2. **Lower part:** for each point from left to right: while the chain has at least two points, and its last two points with the new one make a right turn, remove the last one. Then add the new point.
3. **Upper part:** start at the last point, which is already in the chain. Go through the other points from right to left with the same rule. The points of the lower part must stay, so stop removing at the size that the lower part had at the end.
4. The first point is now also at the end. Remove this copy.
5. Print the size and the points.

#### Why it is correct

**Invariant for the lower part:** after each step, the chain goes from the first to the newest point without a right turn, and no point seen so far is below it.

*A removed point is not on the lower part.* If a, b, c is a right turn and a comes before b, and b before c in the sorted order, then b lies strictly above the line from a to c. The hull contains this whole line. So b can't be on the lower border.

*The invariant stays true.* When the loop ends, the chain with the new point has no right turn. The way from a to c is below the removed b, so no old point gets below the chain.

At the end, the chain goes from the leftmost to the rightmost point, has no right turn, and no point is below it. That's exactly the lower border. Points on a side go straight on. They are never removed, because only a cross product less than 0 removes something.

**The upper part** is the same picture turned by half a turn.

**Vertical sides:** for equal x, the order by y acts like tilting the picture by a tiny angle. Points on the left side are removed from the lower part at first, but the upper part comes back down through them. Points on the right side are found at the end of the lower part, from the bottom to the top. My tests check both.

**No point twice:** the lower and the upper part share only the first and the last point, because the area is positive. The last point is added once. The second copy of the first point is removed in step 4.

**In 20 seconds:** "I sort from left to right and keep a chain that never turns right. If the new point makes a right turn, the middle point is above the line between its neighbours, so it's not on the lower border, and I drop it for ever. Going back from right to left gives the upper border. Each point is added and removed at most once per pass, so after sorting it's linear."

#### Dry run

Example 2. Sorted: (0, 0), (1, 1), (2, 0), (2, 4), (3, 2), (4, 0), (4, 4). In brackets is the cross product that removed the point.

| Pass | New point | Removed | Chain after adding |
|---|---|---|---|
| lower | (0, 0) | – | (0,0) |
| lower | (1, 1) | – | (0,0) (1,1) |
| lower | (2, 0) | (1, 1) [−2] | (0,0) (2,0) |
| lower | (2, 4) | – | (0,0) (2,0) (2,4) |
| lower | (3, 2) | (2, 4) [−4] | (0,0) (2,0) (3,2) |
| lower | (4, 0) | (3, 2) [−4] | (0,0) (2,0) (4,0) |
| lower | (4, 4) | – | (0,0) (2,0) (4,0) (4,4) |
| upper | (4, 0) | – | … (4,4) (4,0) |
| upper | (3, 2) | (4, 0) [−4] | … (4,4) (3,2) |
| upper | (2, 4) | (3, 2) [−4] | … (4,4) (2,4) |
| upper | (2, 0) | – | … (4,4) (2,4) (2,0) |
| upper | (1, 1) | (2, 0) [−4] | … (4,4) (2,4) (1,1) |
| upper | (0, 0) | (1, 1) [−2] | … (4,4) (2,4) (0,0) |

In the upper pass, "…" stands for the fixed part (0,0) (2,0) (4,0). The last (0, 0) is a copy and is dropped. It prints the 5 points (0, 0), (2, 0), (4, 0), (4, 4), (2, 4).

#### Java code

```java title="Approach 3: monotone chain"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.Arrays;

public class Main {
    static final int SHIFT = 1_000_000_000;

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        in.nextToken();
        int n = (int) in.nval;
        long[] keys = new long[n];                      // x in the upper half, y in the lower half
        for (int i = 0; i < n; i++) {
            in.nextToken();
            long px = (long) in.nval + SHIFT;           // 0 to 2 * 10^9, so never negative
            in.nextToken();
            long py = (long) in.nval + SHIFT;
            keys[i] = px << 32 | py;
        }
        Arrays.sort(keys);                              // by x, and by y if x is equal
        long[] x = new long[n], y = new long[n];
        for (int i = 0; i < n; i++) {
            x[i] = (keys[i] >> 32) - SHIFT;
            y[i] = (keys[i] & 0xffffffffL) - SHIFT;
        }

        int[] hull = new int[2 * n];
        int size = 0;
        for (int i = 0; i < n; i++) {                   // the lower chain, from left to right
            while (size >= 2 && cross(x, y, hull[size - 2], hull[size - 1], i) < 0) size--;
            hull[size++] = i;
        }
        int lower = size;                               // the last point stays: the upper chain starts there
        for (int i = n - 2; i >= 0; i--) {              // the upper chain, from right to left
            while (size > lower && cross(x, y, hull[size - 2], hull[size - 1], i) < 0) size--;
            hull[size++] = i;
        }
        size--;                                         // the first point was added again at the end

        StringBuilder out = new StringBuilder().append(size).append('\n');
        for (int k = 0; k < size; k++) out.append(x[hull[k]]).append(' ').append(y[hull[k]]).append('\n');
        System.out.print(out);
    }

    /** Positive if a, b, c is a left turn, negative if it is a right turn, 0 if the three are on one line. */
    static long cross(long[] x, long[] y, int a, int b, int c) {
        return (x[b] - x[a]) * (y[c] - y[a]) - (y[b] - y[a]) * (x[c] - x[a]);
    }
}
```

**The sorting trick:** I pack each point into one `long`. After adding 10^9, both coordinates are between 0 and 2 · 10^9, so each fits into 32 bits. x is in the upper bits and y in the lower bits. So the order of the numbers is the order by x, then by y. Sorting a `long[]` avoids 200,000 small objects and a comparator. Sorting objects would be correct too, as in the skeleton in section 13.

#### Time complexity

**O(n log n)** in the worst case, for the sorting. (Java 17 documents O(n log n) for all inputs of `Arrays.sort(long[])`.) The two passes are O(n): each pass adds every point once, and a point can be removed only as often as it was added. So there are fewer than 2n additions, at most 2n removals, and for each addition one more check that ends the loop. That's below a million cross products for n = 200,000.

#### Space complexity

**O(n)** for the keys, the coordinates and the chain.

#### The bridge to the next approach

> "This is my answer. You may know another classic that sorts by angle instead of by x. It needs only one pass, but the points on the last side need special care here."

### Alternative: Sort by angle (Graham scan)

#### What I say out loud

> "I take the lowest of the leftmost points as the centre and sort all others by their angle around it. Then I walk through them once with the same stack rule. If several points have the same angle, the nearer ones come first, except in the last direction. There, I'm on the way home, so the farther ones come first."

#### Intuition

```text
 points 0 0, 0 1, 0 2, 0 3, 5 1    around the start (0,0):

 3 | *                              first direction:  (5,1)
 2 | *                              last direction:   (0,1) (0,2) (0,3)
 1 | *         *
 0 | S                              walk home:  (5,1) (0,3) (0,2) (0,1)
```

Notice the last direction. The band comes from (5, 1) to the far end (0, 3) and then goes down to the start. In the order near before far, it would jump to (0, 1) first and lose points.

#### Algorithm

1. Find the start, as in Approach 2.
2. Sort the other points: a comes before b if (start, a, b) is a left turn. If the three are on one line, the nearer one comes first.
3. Reverse the group of points with the last angle.
4. Go through the points with a stack: remove the last point while there is a right turn, then add the new one.

#### Why it is correct

All points lie within half a turn around the start: from straight down (not included) to straight up. So "left turn" is a proper order for sorting. Walking in this order goes once around the hull. If a, b, c is a right turn, b lies inside of the triangle of the start, a and c, or on its border towards the start. So it can't be on the hull, unless it's on the first or last direction, and there the points go straight on in the chosen order and are kept. For points with the same angle in between, only the farthest one can be on the hull. The nearer ones are removed when the next points come.

#### Dry run

Example 2. The start is (0, 0). The sorted order is (2, 0), (4, 0), (3, 2), (1, 1), (4, 4), (2, 4). In the direction of (1, 1) and (4, 4), the near point comes first.

| New point | Removed | Chain |
|---|---|---|
| (2, 0) | – | (0,0) (2,0) |
| (4, 0) | – | (0,0) (2,0) (4,0) |
| (3, 2) | – | (0,0) (2,0) (4,0) (3,2) |
| (1, 1) | – | (0,0) (2,0) (4,0) (3,2) (1,1) |
| (4, 4) | (1, 1), (3, 2) | (0,0) (2,0) (4,0) (4,4) |
| (2, 4) | – | (0,0) (2,0) (4,0) (4,4) (2,4) |

#### Java code

```java title="Alternative: sort by angle (Graham scan)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.ArrayList;
import java.util.Collections;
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
        List<Integer> hull = scanByAngle(x, y);
        StringBuilder out = new StringBuilder().append(hull.size()).append('\n');
        for (int i : hull) out.append(x[i]).append(' ').append(y[i]).append('\n');
        System.out.print(out);
    }

    static List<Integer> scanByAngle(long[] x, long[] y) {
        int n = x.length, start = 0;                    // the lowest of the leftmost points is a corner
        for (int i = 1; i < n; i++) if (x[i] < x[start] || x[i] == x[start] && y[i] < y[start]) start = i;
        final int first = start;
        List<Integer> order = new ArrayList<>();
        for (int i = 0; i < n; i++) if (i != first) order.add(i);
        order.sort((a, b) -> {                          // by the angle around the start, then near before far
            long side = cross(x, y, first, a, b);
            return side != 0 ? Long.signum(-side) : Long.compare(far(x, y, first, a), far(x, y, first, b));
        });
        int k = order.size() - 1;                       // the last direction leads back home: far before near
        while (k > 0 && cross(x, y, first, order.get(k - 1), order.get(k)) == 0) k--;
        Collections.reverse(order.subList(k, order.size()));

        List<Integer> hull = new ArrayList<>();
        hull.add(first);
        for (int c : order) {
            while (hull.size() >= 2 && cross(x, y, hull.get(hull.size() - 2), hull.get(hull.size() - 1), c) < 0) {
                hull.remove(hull.size() - 1);
            }
            hull.add(c);
        }
        return hull;
    }

    /** For points in the same direction from a, this number grows with the distance. */
    static long far(long[] x, long[] y, int a, int c) {
        return Math.abs(x[c] - x[a]) + Math.abs(y[c] - y[a]);
    }

    /** Positive if a, b, c is a left turn, negative if it is a right turn, 0 if the three are on one line. */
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

**O(n log n)** in the worst case. Each comparison needs a cross product. The pass with the stack is O(n), as before.

#### Space complexity

**O(n)** for the order and the stack.

## 5. Comparison table

n = number of points, c = number of corners of the hull (without points in the middle of sides). No approach depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. All pairs | O(n³) as a bound, many pairs stop early | O(n³) | O(n) |
| 2. Wrap around | O(n · c) | O(n²) | O(1) |
| 3. Monotone chain | O(n log n) | O(n log n) | O(n) |
| Alternative: sort by angle | O(n log n) | O(n log n) | O(n) |

The stored points and the list for the output are not counted.

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. All pairs | Follows the definition directly | Only for some hundred points | To check another program |
| 2. Wrap around | No sorting, fast for few corners | Quadratic if many points are corners | If you know that the hull has very few corners |
| 3. Monotone chain | Fast, simple order, both parts use the same rule | Needs sorting | The answer in an interview |
| Alternative: sort by angle | One pass | Special care for equal angles and the last side | If the points are already sorted by angle |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. Mention Approach 2 as the natural first idea, and say when it is slow.

**Is it optimal?** In terms of n alone, yes, for methods that compare and calculate with coordinates. A known argument: put numbers on the curve y = x², and the hull in its order around the border sorts them. Sorting by comparisons needs Ω(n log n). The same bound is known if only the set of points is wanted. If the hull has only h points, there are methods with O(n log h), such as Chan's algorithm. They are not worth it here.

**When another one is better in practice:** for a hull with a handful of corners, wrapping needs only a few passes and no sorting.

**Where to stop:** after Approach 3, with the argument that each point is removed at most once per pass.

## 7. Interview script: code it and test it

### What I say while coding

> "I sort by x and then by y. The second part matters for points above each other."

> "The array `hull` is my stack, with `size` as its height. It can get up to 2n entries, because I go over the points twice."

> "The condition is less than 0, not at most 0. With 0, the point is on a side, and we want to keep it."

> "For the upper part, I start with the second to last point, because the last one is already there. And I never remove anything from the lower part."

> "At the end, the first point is on the stack a second time. I drop it."

### Testing out loud

**A normal case, Example 1:** the lower part becomes (2, 1), (6, 3). It loses (2, 5), (3, 3), (4, 4) and (4, 3) on the way. The upper part adds (4, 4), then (4, 3) and (3, 3), which are removed again, and then (2, 5). (4, 4) stays, because (6, 3), (4, 4), (2, 5) go straight on. It prints 4 points. Correct.

**Three points, `0 0`, `5 1`, `2 7`:** the lower part is (0, 0), (5, 1). The upper part adds (2, 7). It prints 3 points. Correct.

**A full 3 × 3 grid:** the lower part is (0, 0), (1, 0), (2, 0), (2, 1), (2, 2). The upper part adds (1, 2), (0, 2), (0, 1). It prints 8 points, all except (1, 1). Correct.

**Many points with the smallest x, `0 0`, `0 1`, `0 2`, `0 3`, `5 1`:** when (5, 1) comes, the lower part loses (0, 3), (0, 2) and (0, 1). The upper part adds them again in this order. It prints 5 points. Correct.

**Many points with the largest x, `5 0`, `5 1`, `5 2`, `5 3`, `0 1`:** the lower part keeps (0, 1), (5, 0), (5, 1), (5, 2), (5, 3). The upper part adds nothing that stays. It prints 5 points. Correct.

**A tiny distance to the border, `-1000000000 -1000000000`, `1000000000 999999999`, `1000000000 1000000000`, `0 0`, `-1000000000 -999999999`:** (0, 0) is removed in both passes, each time with the cross product −1000000000. It prints the 4 other points. Correct.

**The largest square with the point (0, 0) in the middle:** the cross products are −2 · 10^18. It prints the 4 corners. Correct.

**Official tests:** all programs on this page pass the 4 CSES tests stored with this site. They have at most 100 points. So I also compared the programs with an independent definition ("inside of a triangle of three points") on all sets in a 3 × 3 grid and 1500 random sets, and with large shapes whose border is known: a polygon with 190,880 corners, and squares with up to 200,000 points on their sides. The slow Approaches 1 and 2 got only the inputs that they can finish.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 4 min | Points on sides count, any order, drawing |
| Pairs and wrapping | 6 min | The ruler test, the next corner, both costs |
| Chain | 10 min | Right turn means remove, lower and upper part |
| Code | 11 min | Sorting, two loops, the copy at the end |
| Test | 6 min | Example 2, the grid |
| Challenges and follow-ups | 6 min | Why it's linear, only corners |
| Reserve | 2 min | |

**Where the time should go:** into the picture of the right turn. The code follows from it almost line by line.

**If you get stuck:**

1. Take only the lower part of the band and five points. Add them one by one and say out loud when one becomes wrong.
2. If the two passes confuse you, write one function for the lower part. Call it a second time with the points in reverse order, and join the two results.
3. If you run out of time, wrap around the points. It is correct and fast for few corners.

## 9. Interviewer challenges

### About the chain

#### There is a while loop inside of the for loop. Why isn't this O(n²)?

**What they are testing:** whether you can count work over the whole run, not only per step.

**How to reason:** what does each step of the inner loop use up?

**What I say:** "Each step of the inner loop removes a point from the chain. In one pass, each point is added once, so it can be removed at most once. All inner loops of one pass together make at most n removals. One single step may remove many points, but then they are gone."

**Nuance:** this is called amortized analysis. The same argument is used for a monotonic stack, for example in [[nc-largest-rectangle-in-histogram|Largest Rectangle in Histogram]].

#### You remove a point for ever. How do you know that it isn't needed later?

**What they are testing:** whether the greedy step has a reason.

**How to reason:** which two points show that b is not on the lower border? Do they disappear?

**What I say:** "b is above the line from a to c. Both a and c are given points, so this line is inside of the hull, whatever comes later. So b is never on the lower border. a or c may be removed from the chain later, but they stay points of the input."

**Nuance:** b can still be on the upper border. That's why the second pass looks at all points again, not only at the ones that are left.

### About details

#### What changes if only the corners are wanted?

**What they are testing:** whether you know what each comparison does.

**How to reason:** which cross product does a point in the middle of a side have?

**What I say:** "I change 'less than 0' to 'at most 0'. Then points that go straight on are removed too. For Example 1, I'd get 3 points without (4, 4). For the 3 × 3 grid, I'd get 4 instead of 8."

**Nuance:** this is a common mistake here, since most descriptions of the algorithm keep only the corners. With "at most 0", the program would also cope with points that appear twice.

#### Why do you need the order by y for equal x?

**What they are testing:** whether you've thought about vertical sides.

**How to reason:** take several points with the largest x in a random order.

**What I say:** "On the right side, the chain must go through the points from the bottom to the top. If they come in another order, the chain jumps up and down, and points get lost or appear twice. For `5 1`, `5 3`, `5 0`, `5 2`, `0 1`, sorting by x alone gives a wrong list."

**Nuance:** from the largest y to the smallest one works too, if it is the same for all x. The order must be complete, and both passes must use the same one.

## 10. Follow-up questions the interviewer might ask

**"What is the area of the hull?"**
The chain gives the points in order around the border. The shoelace formula from [[cses-polygon-area|Polygon Area]] gives twice the area in O(n) more steps.

**"Which two points are farthest from each other?"**
Both are corners of the hull. Walk around it with two pointers on opposite sides ("rotating calipers"). O(n log n) time in total, O(n) space.

**"Points arrive one by one, and I want the hull after each."**
Keep the lower and the upper part in two `TreeMap`s by x. A new point is either inside, or it's added and removes neighbours that now make a wrong turn. O(log n) amortized per point, O(n) space.

**"Points are also deleted."**
This is much harder, because a deleted corner can bring back many old points. If all operations are known in advance, divide the time into parts. Otherwise there are special tree structures with O(log² n) per operation.

**"Is a new point inside of the hull?"**
The hull has no dents, so a binary search over the lower and the upper part is enough. O(log n) per question. For any polygon, see [[cses-point-in-polygon|Point in Polygon]].

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Keeping only the corners.** The task wants all points on the border. With "at most 0" as the condition, Example 1 prints 3 points instead of 4, and Example 2 prints 4 instead of 5 (verified).
- **Looking only at the points left over from the first pass.** The upper part needs all points again.
- **Believing that wrapping is fast because "the hull is small".** For random points in a square that's usually true. For points on a circle, every point is a corner.

### Implementation mistakes

> [!MISTAKE] Forgetting that the first point is added twice
> The upper part ends at the first point, which is already the beginning of the lower part. Without removing the copy, Example 1 prints 5 points, with (2, 1) twice (verified).

- **Multiplying as `int`.** For the largest square with its middle, the program prints only 2 points instead of 4 (verified).
- **Sorting by x only.** For `5 1`, `5 3`, `5 0`, `5 2`, `0 1`, the skeleton with this mistake prints 7 points, with (5, 0) and (5, 3) twice (verified). The right answer has all 5 points.
- **In the sort by angle: near before far in the last direction.** For `0 0`, `0 1`, `0 2`, `0 3`, `5 1`, it prints 3 points instead of 5 (verified). Both examples are still right.
- **Making the stack too small.** During the second pass, it can hold points of both parts and candidates on top. With 2n entries it is safe.

## 12. Pattern recognition

**The pattern:** sort, then build the answer from left to right on a stack. A new element removes older ones that can never be useful again.

**Signals in the problem statement:**

- "Convex hull", "smallest fence", "rubber band", "outermost points".
- Many points and only their outer shape matters.
- A later element can prove that an earlier one is useless.

**Related problems in this list:**

- [[cses-point-location-test|Point Location Test]]: left turn or right turn, from the beginning.
- [[cses-polygon-area|Polygon Area]]: the area, once you have the corners in order.
- [[nc-largest-rectangle-in-histogram|Largest Rectangle in Histogram]]: another stack where each element is removed at most once.
- [[cses-line-segments-trace-i|Line Segments Trace I]]: the outer border of many lines instead of points.

**Takeaway:** on the way around a hull, you never turn right. Sort the points, and let every right turn remove its middle point.

## 13. 60-second revision card

**Key insight:** if a, b, c in sorted order make a right turn, b is above the line from a to c, so it's not on the lower border.

**Invariant:** the chain goes from the first to the newest point without a right turn, and no point seen so far is below it.

**Complexity:** O(n log n) time for sorting, O(n) for the chain, O(n) space.

**Code skeleton:**

```java title="Convex Hull with the monotone chain"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.Arrays;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        in.nextToken();
        int n = (int) in.nval, size = 0, floor = 1;
        long[][] p = new long[n][2];
        for (long[] q : p) {
            for (int k = 0; k < 2; k++) {
                in.nextToken();
                q[k] = (long) in.nval;
            }
        }
        Arrays.sort(p, (a, b) -> a[0] != b[0] ? Long.compare(a[0], b[0]) : Long.compare(a[1], b[1]));
        long[][] hull = new long[2 * n][];
        for (int step = 0; step < 2 * n - 1; step++) {  // forth for the lower chain, back for the upper one
            long[] c = step < n ? p[step] : p[2 * n - 2 - step];
            while (size > floor && cross(hull[size - 2], hull[size - 1], c) < 0) size--;
            hull[size++] = c;
            if (step == n - 1) floor = size;            // the upper chain starts at the last point
        }
        StringBuilder out = new StringBuilder().append(size - 1).append('\n');
        for (int k = 0; k < size - 1; k++) out.append(hull[k][0]).append(' ').append(hull[k][1]).append('\n');
        System.out.print(out);
    }

    static long cross(long[] a, long[] b, long[] c) {
        return (b[0] - a[0]) * (c[1] - a[1]) - (b[1] - a[1]) * (c[0] - a[0]);
    }
}
```

**Main traps:**

- Remove at "less than 0", so that points on a side stay.
- Sort by x and by y.
- The first point is added twice: print one point less.
- `long` for the cross product.

**What to say in one breath:** "I sort the points by x, then by y. I build the lower border from left to right on a stack: while the last two points and the new one make a right turn, I remove the last one. Then I go back from right to left for the upper border with the same rule. Straight on is allowed, because points on a side count. Each point is removed at most once per pass, so the time is n log n for the sorting."
