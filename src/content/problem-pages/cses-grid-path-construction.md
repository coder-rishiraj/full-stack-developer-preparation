---
problemId: cses-grid-path-construction
title: Grid Path Construction
source: cses
sourceUrl: https://cses.fi/problemset/task/2418
difficulty: hard
patterns: [construction, recursion, parity, backtracking]
relatedLessons: [a9-grid-search, a9-pruning, a2-matrix, a14-deriving-optimization]
companies: []
timeToSolve: 60
---

## 1. Problem restatement

You have a grid with n rows and m columns, and two different squares a and b. Walk from a to b. One step goes to a square that shares a side: up, down, left or right. Visit every square of the grid exactly once.

Print `YES` and the steps as a string of the letters U, D, L and R. If there is no such path, print `NO`. One input has t tests. Each test is a line `n m y1 x1 y2 x2`: a is in row y1 and column x1, and b is in row y2 and column x2. The square (1, 1) is in the upper left corner.

**Example 1** (the CSES example)

```text
Input            Output
5                YES
1 3 1 1 1 3      RR
1 3 1 2 1 3      NO
2 2 1 1 2 2      NO
2 2 1 1 2 1      YES
4 7 1 3 3 6      RDL
                 YES
                 RRRRDDDLLLLLLUUURDDRURDRURD
```

In the second test, the path would leave out the first square or pass a square twice.

**Example 2** (an extra example)

```text
Input            Output
3                YES
3 3 1 1 2 2      DDRRUULD
3 4 2 1 1 3      NO
2 5 1 3 2 3      NO
```

The first path walks around the border and ends in the middle.

**What the problem statement guarantees**

- 1 ≤ t ≤ 100.
- 1 ≤ n, m ≤ 50.
- a and b are different squares inside the grid.
- Any valid path is accepted.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. This is one of the hardest constructions in the list, so take squared paper and patience.

**How to practise**

1. Set a timer for 60 minutes and talk out loud.
2. Color the squares like a chessboard. What happens to the color with each step?
3. Solve grids with one row and with two rows completely. When is the answer NO?
4. Draw a path in a 4 × 5 grid. Now add two columns on the right. Can you repair the path without starting again?
5. Look for a NO in grids with three rows that the colors don't explain.
6. Write a small search and compare your rule with it.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> On a chessboard, each step changes the color. So the colors of the squares on the path alternate. How many squares of each color are there? What does this say about the first and the last square?

> [!HINT] Hint 2: the kind of tool you need
> Make the grid smaller. If neither end lies in the last two columns, solve the grid without these two columns. Then find one step of this path that runs along the new border, and replace it by a detour through the two missing columns.

> [!HINT] Hint 3: almost the whole plan
> Write a function that says YES or NO: colors, one row, two rows (both ends in the same inner column), three rows with an even number of columns (a cut between the ends can be impossible). Then recurse. Remove two border lines if the smaller grid is still possible. If no border can go, cut the grid between the two ends into two grids, and choose a crossing for which both parts are possible. Grids with at most 20 squares are solved by search.

**Check yourself before revealing the walkthrough**

- [ ] 1 × 5 from end to end gives YES, from one end to the fourth square gives NO
- [ ] 2 × 5 from (1, 3) to (2, 3) gives NO, from (1, 2) to (1, 1) gives YES
- [ ] 3 × 4 from (2, 1) to (1, 3) gives NO, although the colors fit
- [ ] 5 × 5 from (1, 2) to (2, 1) gives NO
- [ ] 50 × 50 with neighbouring ends in the middle works

## 3. Interview script: understand the problem (≈5 min)

**Me:** The path has to visit every square, so it always has n · m − 1 steps?

**Interviewer:** Yes. And no square twice.

**Me:** The start and the end are both given, and they can be anywhere, also in the middle?

**Interviewer:** Yes, any two different squares.

**Me:** Then I want to know first when it's impossible. Let me color the grid like a chessboard and take 3 × 3.

```text
B w B       5 squares B, 4 squares w.
w B w       Each step changes the color, so a path looks like
B w B       B w B w B w B w B: it starts and ends with B.
```

**Me:** So in a 3 × 3 grid, both ends must be B. From (1,1) to the center it works: around the border and then in. From (1,1) to (1,2) it can't work.

**Interviewer:** Is that the only reason for a NO?

**Me:** No. In a 2 × 5 grid from (1,3) to (2,3) the colors are fine. But if I walk to the left, I can't come back to the right side, because both ends block the middle column. So small widths need extra rules.

**Interviewer:** Good. How large can the grid be?

**Me:** 50 × 50, that's 2,500 squares, and 100 tests in one second. A blind search is out of the question.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| n, m ≤ 50 | 2,500 squares. Exponential search is impossible, but even copying the path in every step of a recursion is cheap. |
| t ≤ 100 | At most 250,000 squares in total. About 100 · 2,500 · 100 steps are fine. |
| a ≠ b | A path has at least one step. |
| Any valid path | I may choose the easiest one to build. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Coordinates are row first, then column, from 1 | y belongs to n, and x belongs to m. |
| The path goes from a to b, not back | If I solve it from b to a, I must reverse it. |
| U means one row less | Row 1 is at the top. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| n may be larger than m | So my rule for "two rows" must also work for two columns. |
| After NO, no second line is printed | The example shows it. |

### Edge cases I will keep in mind

- One row: 1 × 5 from (1,5) to (1,1), and from (1,1) to (1,4).
- Two rows: 2 × 5 from (1,2) to (1,1), and from (1,3) to (2,3).
- Three rows and an even number of columns: 3 × 4 from (2,1) to (1,3), and from (1,2) to (1,1).
- Neighbouring ends: 4 × 5 from (1,1) to (1,2).
- An odd area: 5 × 5 from (1,1) to (5,5), and from (1,2) to (2,1).
- 50 × 50.

## 4. Think out loud: from first idea to best solution

> "A plain search shows me which small grids work. With a rule for NO and with checks for dead ends, the search gets much further, but not to 50 × 50. The better idea is to make the grid smaller: remove two border lines, or cut between the ends, until a tiny grid is left."

### Approach 1: Try all paths (too slow)

#### What I say out loud

> "I start in a and try the four directions. I mark used squares. If I arrive at b too early or can't move, I go back. This is hopeless for large grids, but it's correct, and I can use it to find the rule."

#### Intuition

A path is a sequence of decisions, with at most three choices after the first step. **Backtracking** tries them all in a fixed order, here U, D, L, R.

#### Algorithm

1. Mark the current square as used.
2. If it is b: success if no square is left, otherwise go back.
3. Try each neighbour that is inside the grid and not used.
4. If all fail, unmark the square and go back.

#### Why it is correct

Every valid path is one sequence of steps to unused squares. The search leaves out a sequence only after it has failed. So it finds a path if there is one.

#### Dry run

3 × 3 from (1,1) to (2,2). Squares are written as (row, column).

| Path so far | Square | Squares left | What happens |
|---|---|---|---|
| D, D, R | (3,2) | 5 | U is tried first |
| D, D, R, U | (2,2) | 4 | this is b, too early: go back |
| D, D, R, R | (3,3) | 4 | |
| D, D, R, R, U, U, L | (1,2) | 1 | |
| D, D, R, R, U, U, L, D | (2,2) | 0 | b, and nothing is left: success |

That took 10 calls.

#### Java code

```java title="Approach 1: try all paths (only for small grids)"
import java.util.Scanner;

public class Main {
    static final int[] DY = {-1, 1, 0, 0}, DX = {0, 0, -1, 1};

    public static void main(String[] args) {
        Scanner in = new Scanner(System.in);
        int t = in.nextInt();
        StringBuilder out = new StringBuilder();
        while (t-- > 0) {
            int n = in.nextInt(), m = in.nextInt();
            int y1 = in.nextInt(), x1 = in.nextInt(), y2 = in.nextInt(), x2 = in.nextInt();
            boolean[][] used = new boolean[n + 2][m + 2];   // a frame of used squares around the grid
            for (int y = 0; y <= n + 1; y++) used[y][0] = used[y][m + 1] = true;
            for (int x = 0; x <= m + 1; x++) used[0][x] = used[n + 1][x] = true;
            StringBuilder path = new StringBuilder();
            if (walk(used, y1, x1, y2, x2, n * m - 1, path)) out.append("YES\n").append(path).append('\n');
            else out.append("NO\n");
        }
        System.out.print(out);
    }

    /** Stands on (y, x). Is there a way to (y2, x2) through all left squares that are not used yet? */
    static boolean walk(boolean[][] used, int y, int x, int y2, int x2, int left, StringBuilder path) {
        if (y == y2 && x == x2) return left == 0;
        used[y][x] = true;
        for (int d = 0; d < 4; d++) {
            if (used[y + DY[d]][x + DX[d]]) continue;
            path.append("UDLR".charAt(d));
            if (walk(used, y + DY[d], x + DX[d], y2, x2, left - 1, path)) return true;
            path.setLength(path.length() - 1);
        }
        used[y][x] = false;
        return false;
    }
}
```

#### Time complexity

**Exponential:** at most 4 · 3^(nm − 2) paths. The real number depends a lot on luck. In counted runs, 6 × 6 from (1,1) to (6,5) needed 160 calls, but 6 × 7 from (3,3) to (4,3) needed 8,332,969 calls.

#### Space complexity

**O(n · m)** for the marks, the path and the recursion.

#### The bridge to the next approach

> "The search wastes time in two ways. For impossible inputs, it tries everything. And inside, it walks on long after it has cut off a corner. So first I want a rule that says NO at once. Then I check after each step whether the free squares can still be visited."

### Approach 2: A rule for NO, and stop at dead ends (too slow)

#### What I say out loud

> "I have four rules for NO: the colors, one row, two rows with both ends in the same inner column, and three rows with an even number of columns. After that, I search, but I go back at once if a free square has fewer than two exits, or if some free square can't be reached."

#### Intuition

**Rule 1, colors.** Color (y, x) by y + x, even or odd. The path alternates. If n · m is even, there are equally many squares of both colors, so the ends have different colors. If n · m is odd, the corner color has one square more, so both ends have the corner color.

**Rule 2, one row.** The path can only go straight. So the ends must be the two ends of the row.

**Rule 3, two rows.** Suppose both ends are in the same column, with columns on both sides. Between its ends, the path never enters this column. So it stays on one side of it, and the other side is missed.

**Rule 4, three rows, and m is even.** By rule 1, the ends have different colors. Let q be the end with the corner color, and p the other one. The path is impossible if there is an odd column c with p in columns 1 to c, and q further right.

```text
      c = 1
    B | w  Bq w       p = (2,1), q = (1,3), 3 x 4
    p | B  w  B       Left of the cut: 2 B and 1 w (the square p)
    B | w  B  w       The path crosses the cut 1 or 3 times
```

Why? The left part has 3c squares, and B has **one more** than w. Now look at the pieces of the path in the left part. The path starts at p on the left and ends on the right, so it crosses the cut an odd number of times: once or three times.

- **Once:** all left squares are one piece that starts at p with w. So B is never ahead.
- **Three times:** then all three squares of column c are used for a crossing. Their colors are B, w, B, because c is odd. The piece from p ends in one of them, and a second piece connects the other two. If the first piece ends at a B, both pieces have equally many of both colors. If it ends at the w, it has one w more, and the second piece goes from B to B and has one B more. Together, that's equal again.

So B can never be one ahead: impossible.

When does such a c exist? If p is in row 2, its column is odd, so c = p.x works if p.x < q.x. If p is in row 1 or 3, its column is even, so c = p.x + 1 works if p.x + 1 < q.x.

**These are all the reasons.** I come back to that in Approach 3.

**The checks during the search:** a free square that isn't b needs a way in and a way out. And all free squares must be reachable from the current square.

#### Algorithm

1. If one of the four rules applies, print `NO`. For n > m, swap the roles of rows and columns first.
2. Search as in Approach 1.
3. At each new square, run a breadth-first search over the free squares. Go back if a free square other than b has fewer than two exits (free neighbours or the current square), or if not all of them are reached.

#### Why it is correct

The rules are proved above, so each `NO` is right if they apply. The checks only stop when no completion exists: a square between two others on the path needs two different neighbours, and a path can't jump. If the search itself ends without a path, the answer is also `NO`.

#### Dry run

3 × 4 from (1,2) to (1,1). The colors are different. p = (1,2) isn't left of q = (1,1), so rule 4 doesn't apply.

| Path so far | Square | What happens |
|---|---|---|
| D, D, L | (3,1) | hopeless: the right part can't be reached |
| D, D, R | (3,3) | hopeless: (3,1) has only one exit |
| D, L, U | (1,1) | b, too early |
| D, L, D | (3,1) | hopeless: (1,1) can't be reached |
| D, R, U | (1,3) | |
| D, R, U, R, D, D, L, L, L, U, U | (1,1) | nothing is left: success |

That took 18 calls. Approach 1 needs 56 for the same path.

#### Java code

```java title="Approach 2: a rule for NO, and stop at dead ends (only for small grids)"
import java.util.Scanner;

public class Main {
    static final int[] DY = {-1, 1, 0, 0}, DX = {0, 0, -1, 1};

    public static void main(String[] args) {
        Scanner in = new Scanner(System.in);
        int t = in.nextInt();
        StringBuilder out = new StringBuilder();
        while (t-- > 0) {
            int n = in.nextInt(), m = in.nextInt();
            int y1 = in.nextInt(), x1 = in.nextInt(), y2 = in.nextInt(), x2 = in.nextInt();
            boolean[][] used = new boolean[n + 2][m + 2];   // a frame of used squares around the grid
            for (int y = 0; y <= n + 1; y++) used[y][0] = used[y][m + 1] = true;
            for (int x = 0; x <= m + 1; x++) used[0][x] = used[n + 1][x] = true;
            StringBuilder path = new StringBuilder();
            if (possible(n, m, y1, x1, y2, x2) && walk(used, y1, x1, y2, x2, n * m - 1, path)) out.append("YES\n").append(path).append('\n');
            else out.append("NO\n");
        }
        System.out.print(out);
    }

    /** Stands on (y, x). Is there a way to (y2, x2) through all left squares that are not used yet? */
    static boolean walk(boolean[][] used, int y, int x, int y2, int x2, int left, StringBuilder path) {
        if (y == y2 && x == x2) return left == 0;
        used[y][x] = true;
        if (hopeless(used, y, x, y2, x2, left)) {
            used[y][x] = false;
            return false;
        }
        for (int d = 0; d < 4; d++) {
            if (used[y + DY[d]][x + DX[d]]) continue;
            path.append("UDLR".charAt(d));
            if (walk(used, y + DY[d], x + DX[d], y2, x2, left - 1, path)) return true;
            path.setLength(path.length() - 1);
        }
        used[y][x] = false;
        return false;
    }

    /** Standing on (y, x): is some free square a dead end, or can some free square not be reached? */
    static boolean hopeless(boolean[][] used, int y, int x, int y2, int x2, int left) {
        int n = used.length - 2, m = used[0].length - 2, size = 0, reached = 0;
        boolean[][] seen = new boolean[n + 2][m + 2];
        int[] queue = new int[n * m + 1];
        queue[size++] = y * (m + 2) + x;
        while (reached < size) {
            int cy = queue[reached] / (m + 2), cx = queue[reached] % (m + 2), exits = 0;
            reached++;
            for (int d = 0; d < 4; d++) {
                int ny = cy + DY[d], nx = cx + DX[d];
                if (ny == y && nx == x) exits++;            // the path can come from here
                if (used[ny][nx]) continue;
                exits++;
                if (!seen[ny][nx]) {
                    seen[ny][nx] = true;
                    queue[size++] = ny * (m + 2) + nx;
                }
            }
            boolean end = cy == y2 && cx == x2 || cy == y && cx == x;
            if (!end && exits < 2) return true;             // a way in, but no way out
        }
        return size - 1 < left;
    }

    /** Is there a path? Proved impossible cases: wrong colors, or a grid with 1, 2 or 3 lines that is cut in two. */
    static boolean possible(int n, int m, int y1, int x1, int y2, int x2) {
        if (n > m) return possible(m, n, x1, y1, x2, y2);
        if (n < 1 || Math.min(y1, y2) < 1 || Math.min(x1, x2) < 1) return false;
        if (Math.max(y1, y2) > n || Math.max(x1, x2) > m) return false;
        if (y1 == y2 && x1 == x2) return m == 1;
        int color1 = (y1 + x1) % 2, color2 = (y2 + x2) % 2; // the corner (1, 1) has the color 0
        if (n * m % 2 == 1 ? color1 + color2 > 0 : color1 == color2) return false;
        if (n == 1) return Math.min(x1, x2) == 1 && Math.max(x1, x2) == m;
        if (n == 2) return x1 != x2 || x1 == 1 || x1 == m;
        if (n == 3 && m % 2 == 0) {                         // p is the end with the color 1, q the other one
            int py = color1 == 1 ? y1 : y2, px = color1 == 1 ? x1 : x2, qx = color1 == 1 ? x2 : x1;
            return py == 2 ? px >= qx : px >= qx - 1;
        }
        return true;
    }
}
```

#### Time complexity

**Exponential in the worst case**, with O(n · m) work for each call. The difference is large: 6 × 7 from (3,3) to (4,3) now takes 146 calls instead of 8,332,969. But of 13 random grids that I tried, 6 weren't finished after 300,000 calls. One of them was only 25 × 6.

A `NO` from the rules takes O(1).

#### Space complexity

**O(n · m) per call, so O((n · m)²) in the worst case**, because each call on the recursion stack keeps its arrays `seen` and `queue` until it returns. They could be shared, but the time is the real problem.

#### The bridge to the next approach

> "The search looks at the whole grid again and again, although most of a large grid is regular. I can remove two columns that don't contain an end, solve the smaller grid, and add the columns again with one detour. If the ends are in the way, I cut the grid between them. And the rule tells me in advance which smaller grids are possible."

### Approach 3: Remove two lines or cut between the ends (recommended)

#### What I say out loud

> "My function `path` gets a problem that is possible by the rule. If I can remove two columns at a border so that the rest is still possible, I solve the rest and make a detour. Otherwise I cut between the ends: the path fills the left part, crosses the cut once, and fills the right part. The rule tells me which crossing works. If columns don't help, I swap rows and columns. Tiny grids are searched."

#### Intuition

**Adding two columns.** Take a path for the grid without its last two columns. Look at the last column k that is left. If the path has a step along this column, I replace the step by a detour:

```text
 k                    k  k+1 k+2
 .                    .  +---+         The step from s to e becomes:
 .                    .  |   |         right, away from e to the border,
 s      becomes       s--+   |         into the last column, along all
 |                           |         of it, and back to e.
 e                    e--+   |
 .                    .  |   |
 .                    .  +---+
```

**Is there always such a step?** Yes, for at least two rows. Take a square in column k that isn't an end. It has two path steps. Only one neighbour is in column k − 1, so the other step runs along column k. If both ends fill column k, there are exactly two rows. Then the larger grid has both ends in the same column, with columns to the right. By rule 3, it is possible only if k = 1, and then the path is only this one step.

**Cutting.** If the ends are near opposite borders, no two lines can go. Example: 6 × 6 from (1,1) to (6,5).

```text
a | .  .  .  .  .       Cut behind column 1. The path goes from a
. | .  .  .  .  .       down to (6,1), crosses to (6,2), and the
. | .  .  .  .  .       rest is a 6 x 5 grid from its lower left
. | .  .  .  .  .       corner to b.
. | .  .  .  .  .
.-->.  .  .  b  .
```

Both parts must be possible by the rule. I don't have to think about which cut is good. The program tries all cuts between the ends and all rows for the crossing.

```mermaid title="How path makes the problem smaller"
flowchart TD
    A["one line, or at most 20 squares?"] -->|yes| B["search"]
    A -->|no| C["possible without two columns at a border?"]
    C -->|yes| D["solve the rest, add a detour"]
    C -->|no| E["a cut between the ends with two possible parts?"]
    E -->|yes| F["solve both parts, join them"]
    E -->|no| G["swap rows and columns, try the same"]
```

#### Algorithm

1. If the four rules say impossible, print `NO`.
2. `path(n, m, a, b)`: if there is one line or at most 20 squares, search.
3. If a is to the right of b, solve from b to a and reverse the path.
4. If the grid without the last two columns is possible: solve it and add the detour (`widen`).
5. If the grid without the first two columns is possible: mirror the grid, so that step 4 applies, and mirror the path back.
6. For each cut between the columns of a and b, and each row y: if the left part from a to (y, cut) is possible and the right part from (y, cut + 1) to b too, solve both and join them.
7. Otherwise swap rows and columns.

#### Why it is correct

**Each path that is built is valid.** By induction, the smaller paths visit all their squares exactly once. The detour visits all squares of the two new columns once, and starts and ends next to s and e. A cut joins two paths over different squares, and the crossing squares are neighbours. Reversing, mirroring and swapping don't change that a path is valid.

**The recursion never gets stuck.** This is the difficult claim, and I want to be honest about it. If the four rules allow an instance with more than 20 squares, one of the steps 4 to 7 must work. I didn't prove this by hand. I checked it by program for **every** instance up to 50 × 50: about 419 million with n ≤ m, and the others are the same with rows and columns swapped. This needs only the rule, not the paths, so it runs in seconds. For 2 ≤ n ≤ m, only 8 instances have no step, all of them 4 × 5, such as (1,2) to (2,2). They have 20 squares, and the search solves them.

Since the limits are 50, this check together with the first part covers every input. It also shows that the four rules are complete up to 50 × 50: whatever they allow, the program can build.

**For all sizes**, the same characterization is a known theorem: Itai, Papadimitriou and Szwarcfiter, "Hamilton Paths in Grid Graphs", 1982. I cite it here and don't prove it.

**The 30-second version to say to the interviewer:**

> "On a chessboard coloring the path alternates, which gives a condition for the colors of the ends. Besides that, only grids with one, two or three lines have extra impossible cases. For the construction I make the grid smaller. If I can remove two border columns and the rest is still possible, I solve the rest and replace one step along the border by a detour through the two columns. Otherwise I cut the grid between the ends, such that both parts are possible. Rows work the same way. At most 20 squares are left for a search."

#### Dry run

4 × 7 from (1,3) to (3,6), the last official example. Indented lines are the recursive calls.

```text
4x7 (1,3)->(3,6)   last 2 columns contain b; first 2 can go: mirror
  4x7 (1,5)->(3,2)   a is right of b: solve it reversed
    4x7 (3,2)->(1,5)   the last 2 columns can go
      4x5 (3,2)->(1,5)   20 squares: search
```

Now the way back. Two digits mean row and column.

| Step | Path |
|---|---|
| Search 4 × 5 | 32 22 12 11 21 31 41 42 43 33 23 13 14 24 34 44 **45 35** 25 15 |
| Detour for the step 45 → 35 | … 44 **45** 46 47 37 27 17 16 26 36 **35** 25 15 |
| Reversed | 15 25 35 36 26 16 17 27 37 47 46 45 44 34 … 12 22 32 |
| Mirrored (column x becomes 8 − x) | 13 23 33 32 22 12 11 21 31 41 42 43 44 34 … 16 26 36 |

The output is `DDLUULDDDRRRUUURDDDRRUUULDD`: 27 steps for 28 squares. The CSES example shows another path. Both are valid.

And 6 × 6 from (1,1) to (6,5):

| Call | What happens |
|---|---|
| 6 × 6, (1,1) → (6,5) | no two lines can go; cut behind column 1, cross in row 6 |
| 6 × 5, (6,1) → (6,4) | cut behind column 1, cross in row 1 |
| 6 × 4, (1,1) → (6,3) | cut behind column 1, cross in row 6 |
| 6 × 3, (6,1) → (6,2) | 18 squares: search |

The path is `DDDDDRUUUUURDDDDDRUUUUURRDLDRDLDRDL`.

#### Java code

```java title="Approach 3: remove two lines or cut between the ends (recommended)"
import java.util.Arrays;
import java.util.Scanner;

public class Main {
    public static void main(String[] args) {
        Scanner in = new Scanner(System.in);
        int t = in.nextInt();
        StringBuilder out = new StringBuilder();
        while (t-- > 0) {
            int n = in.nextInt(), m = in.nextInt();
            int y1 = in.nextInt(), x1 = in.nextInt(), y2 = in.nextInt(), x2 = in.nextInt();
            if (!possible(n, m, y1, x1, y2, x2)) {
                out.append("NO\n");
                continue;
            }
            out.append("YES\n");
            int[][] path = path(n, m, y1, x1, y2, x2);
            for (int i = 1; i < path.length; i++) {
                int dy = path[i][0] - path[i - 1][0], dx = path[i][1] - path[i - 1][1];
                out.append(dy < 0 ? 'U' : dy > 0 ? 'D' : dx < 0 ? 'L' : 'R');
            }
            out.append('\n');
        }
        System.out.print(out);
    }

    /** Is there a path? Proved impossible cases: wrong colors, or a grid with 1, 2 or 3 lines that is cut in two. */
    static boolean possible(int n, int m, int y1, int x1, int y2, int x2) {
        if (n > m) return possible(m, n, x1, y1, x2, y2);
        if (n < 1 || Math.min(y1, y2) < 1 || Math.min(x1, x2) < 1) return false;
        if (Math.max(y1, y2) > n || Math.max(x1, x2) > m) return false;
        if (y1 == y2 && x1 == x2) return m == 1;
        int color1 = (y1 + x1) % 2, color2 = (y2 + x2) % 2; // the corner (1, 1) has the color 0
        if (n * m % 2 == 1 ? color1 + color2 > 0 : color1 == color2) return false;
        if (n == 1) return Math.min(x1, x2) == 1 && Math.max(x1, x2) == m;
        if (n == 2) return x1 != x2 || x1 == 1 || x1 == m;
        if (n == 3 && m % 2 == 0) {                         // p is the end with the color 1, q the other one
            int py = color1 == 1 ? y1 : y2, px = color1 == 1 ? x1 : x2, qx = color1 == 1 ? x2 : x1;
            return py == 2 ? px >= qx : px >= qx - 1;
        }
        return true;
    }

    /** The squares of a path from (y1, x1) to (y2, x2) as pairs {row, column}. Such a path must be possible. */
    static int[][] path(int n, int m, int y1, int x1, int y2, int x2) {
        if (n == 1 || m == 1 || n * m <= 20) {              // one line or a tiny grid: search
            int[][] path = new int[n * m][];
            walk(new boolean[n + 1][m + 1], y1, x1, y2, x2, path, 0);
            return path;
        }
        if (x1 > x2) return reverse(path(n, m, y2, x2, y1, x1));
        if (possible(n, m - 2, y1, x1, y2, x2)) return widen(path(n, m - 2, y1, x1, y2, x2), n, m - 2);
        if (possible(n, m - 2, y1, x1 - 2, y2, x2 - 2)) {   // mirrored, the two left columns are on the right
            int[][] path = path(n, m, y1, m + 1 - x1, y2, m + 1 - x2);
            for (int[] p : path) p[1] = m + 1 - p[1];
            return path;
        }
        for (int cut = x1; cut < x2; cut++) {               // cut behind column cut, cross the cut in row y
            for (int y = 1; y <= n; y++) {
                if (possible(n, cut, y1, x1, y, cut) && possible(n, m - cut, y, 1, y2, x2 - cut)) {
                    return join(path(n, cut, y1, x1, y, cut), path(n, m - cut, y, 1, y2, x2 - cut), cut);
                }
            }
        }
        int[][] path = path(m, n, x1, y1, x2, y2);          // nothing to do with columns: swap rows and columns
        for (int[] p : path) {
            int y = p[0];
            p[0] = p[1];
            p[1] = y;
        }
        return path;
    }

    /** A path through n rows and k columns gets the columns k + 1 and k + 2 as well. */
    static int[][] widen(int[][] path, int n, int k) {
        int[][] wide = new int[path.length + 2 * n][];
        int size = 0;
        boolean done = false;
        for (int i = 0; i < path.length; i++) {
            wide[size++] = path[i];
            if (done || i + 1 == path.length || path[i][1] != k || path[i + 1][1] != k) continue;
            int from = path[i][0], to = path[i + 1][0], dir = from - to;    // dir leads away from the next square
            for (int y = from; y >= 1 && y <= n; y += dir) wide[size++] = new int[] {y, k + 1};
            for (int y = dir < 0 ? 1 : n; y >= 1 && y <= n; y -= dir) wide[size++] = new int[] {y, k + 2};
            for (int y = dir < 0 ? n : 1; y != from; y += dir) wide[size++] = new int[] {y, k + 1};
            done = true;
        }
        return wide;
    }

    /** First a, then b, whose columns begin behind column cut. */
    static int[][] join(int[][] a, int[][] b, int cut) {
        int[][] path = Arrays.copyOf(a, a.length + b.length);
        for (int i = 0; i < b.length; i++) path[a.length + i] = new int[] {b[i][0], b[i][1] + cut};
        return path;
    }

    static int[][] reverse(int[][] path) {
        for (int i = 0, j = path.length - 1; i < j; i++, j--) {
            int[] p = path[i];
            path[i] = path[j];
            path[j] = p;
        }
        return path;
    }

    /** Tries all ways from (y, x) to (y2, x2) through every square. */
    static boolean walk(boolean[][] used, int y, int x, int y2, int x2, int[][] path, int i) {
        if (y < 1 || x < 1 || y == used.length || x == used[0].length || used[y][x]) return false;
        path[i] = new int[] {y, x};
        if (y == y2 && x == x2) return i == path.length - 1;
        used[y][x] = true;
        if (walk(used, y - 1, x, y2, x2, path, i + 1) || walk(used, y + 1, x, y2, x2, path, i + 1)
                || walk(used, y, x - 1, y2, x2, path, i + 1) || walk(used, y, x + 1, y2, x2, path, i + 1)) return true;
        used[y][x] = false;
        return false;
    }
}
```

In `widen`, `dir` points away from the next square. The three loops go to one border in column k + 1, along the whole column k + 2, and back to the next square in column k + 1.

#### Time complexity

**O(n · m · (n + m))** per test. Each level of the recursion makes the grid smaller by at least one line, apart from at most a few levels that only reverse, mirror or swap. So there are O(n + m) levels. In the runs that I counted, the depth was at most 88. The parts on one level have at most n · m squares together, and each part needs time proportional to its area, for copying the path and for trying the crossings. The searches at the end have at most 20 squares, or follow one line.

100 tests with 50 × 50 took about 0.1 seconds on my laptop.

#### Space complexity

**O(n · m)**. A waiting call keeps at most the finished path of its first part, while the second part is solved. These parts don't overlap. The recursion is O(n + m) calls deep.

## 5. Comparison table

n and m are the sides of the grid.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Try all paths | exponential | O(3^(nm)) | O(n · m) |
| 2. Rule and dead ends | much faster, but no guarantee | exponential, with O(nm) per call | O((n · m)²) |
| 3. Remove lines or cut | O(nm(n + m)) | O(nm(n + m)) | O(n · m) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Try all paths | 20 lines, correct without any theory | Useless above about 30 squares | To discover and to test the rule |
| 2. Rule and dead ends | Immediate NO, solves many middle-sized grids | No bound: fails on some 25 × 6 grids | As a step on the way |
| 3. Remove lines or cut | Fast for every input | Needs the exact rule, more code | The final answer |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. Its strength is that the function `possible` makes all decisions. You don't need a long list of cases with special pictures.

**Is it optimal?** No. The output has n · m − 1 letters, so O(n · m) would be the best possible. A linked list instead of copied arrays would save most of the copying. For 2,500 squares it isn't worth it.

**When another one is better in practice:** if all grids have at most about 20 squares, Approach 1 is enough.

**Where to stop:** when the rule agrees with the search on all small grids, and the recursion never fails. Don't try to prove the whole theorem in an interview. Say what you proved and what you tested.

## 7. Interview script: code it and test it

### What I say while coding

> "First `possible`. I swap so that n ≤ m, and so I write the rules for few rows only. The first lines also reject ends outside the grid. That's useful later, because then I can ask for a smaller grid without checking where the ends are."

> "A grid with one square is possible if both ends are this square. The input never has that, but a cut can produce it."

> "`path` returns a list of squares, not letters. Squares are easy to mirror, to swap and to move. I create the letters once at the end."

> "In `widen`, I must make only one detour, so I keep the flag `done`."

> "For the first two columns, I don't write a second `widen`. I mirror the grid."

### Testing out loud

**A normal case, 4 × 7 from (1,3) to (3,6):** mirrored, reversed, one detour. 27 steps. Correct.

**1 × 5 from (1,5) to (1,1):** `LLLL`. Correct.

**1 × 5 from (1,1) to (1,4):** the colors are different, and the area is odd. `NO`. Correct.

**2 × 5 from (1,2) to (1,1):** `RRRDLLLLU`. Around the grid. Correct.

**2 × 5 from (1,3) to (2,3):** both in inner column 3. `NO`. Correct.

**3 × 4 from (2,1) to (1,3):** p = (2,1) is in row 2 and left of q. `NO`. Correct.

**3 × 4 from (1,2) to (1,1):** p = (1,2) isn't left of q. `DRURDDLLLUU`. Correct.

**4 × 5 from (1,1) to (1,2):** neighbouring ends: `DDDRUURDDRRULURULLL`, a round trip. Correct.

**5 × 5 from (1,1) to (5,5):** `DDDDRUUUURDDDDRUUUURDDDD`. Correct.

**5 × 5 from (1,2) to (2,1):** an odd area, and both ends have the wrong color. `NO`. Correct.

**50 × 50:** tests with 100 such grids finish in about 0.1 seconds, and all paths are valid.

**Tests by program:** I compared the rule with a complete search for all grids with n ≤ m and at most 30 squares, for all pairs of ends. I checked every path of Approach 3 for all grids up to 14 × 14 with all pairs of ends, and for thousands of random grids up to 50 × 50. Approach 3 passes all 12 official CSES tests stored with this site. Approach 1 passed 9 and Approach 2 passed 10 of them; I stopped the others after 20 seconds.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 5 min | Row first, every square once, any path |
| Reasons for NO | 13 min | Colors, one row, two rows, and a search for the rest |
| Smaller grids | 10 min | The detour, and why a step along the border exists |
| Cuts | 6 min | Both parts must be possible |
| Code | 17 min | `possible`, `path`, `widen`, `join`, `walk` |
| Test | 5 min | 3 × 4, 2 × 5, 4 × 7 |
| Challenges and follow-ups | 4 min | What is proved and what is tested |

**Where the time should go:** into the rule. If `possible` is wrong in one case, the recursion asks for a path that doesn't exist.

**If you get stuck:**

1. Say the color argument and write Approach 1. That's a correct program for small grids.
2. If you don't find the rule for three rows, run the small search on 3 × 4 and 3 × 6 and look at the list of NO answers.
3. Write only the detour first, and add the cuts later.

## 9. Interviewer challenges

### About the impossible cases

#### How did you find the rule for three rows? Nobody guesses that.

**What they are testing:** whether you can use experiments, and can then prove what you see.

**How to reason:** list the instances for which the colors fit, but the search finds nothing.

**What I say:** "I print all impossible pairs for 3 × 4 whose colors fit. In all of them, the end without the corner color is on the left, and the other one is on the right. That suggests a cut between them. Then I count the colors on the left side of the cut. There is one square too many of the corner color, and one or three crossings can't produce that."

**Nuance:** the proof needs an odd column for the cut. With an even number of columns on the left, both colors are balanced, and the argument gives nothing.

#### Why is there no such rule for four or more rows?

**What they are testing:** whether you mix up "I found no counterexample" and "I proved it".

**How to reason:** separate the limits of this problem from the general theorem.

**What I say:** "For sizes up to 50, I checked every pair of ends by program: the recursion always finds a smaller possible grid. So there is always a path. For all sizes, it's the theorem of Itai, Papadimitriou and Szwarcfiter. I haven't proved it here."

**Nuance:** a cut in four rows can be crossed four times, and this gives the path more freedom. That's an intuition, not a proof.

### About the construction

#### Your detour needs a step along the border. What if there is none?

**What they are testing:** the central lemma.

**How to reason:** take one square of the border column and count its neighbours.

**What I say:** "A square of the last column that isn't an end has two path steps. Only one of them can go inwards, so the other one runs along the column. The only problem is a column in which every square is an end. Then there are two rows, and rule 3 has already excluded this case, except for a single column, where the path is the step I need."

**Nuance:** with one row, there is no step along the column at all. That's why one line is handled separately.

#### Couldn't the choice of a cut lead into a dead end later?

**What they are testing:** whether you see why there is no backtracking in the recursion.

**How to reason:** what does the function promise, and for which inputs?

**What I say:** "No. The function promises a path for every instance that the rule allows. Each step only asks for instances that the rule allows. So every choice is fine, and I take the first one."

**Nuance:** this works because the rule is exact. With a rule that is only necessary, a choice could fail, and I'd have to try others.

## 10. Follow-up questions the interviewer might ask

**"Return to the start: find a closed tour through all squares."**
It exists if and only if n · m is even and both sides are at least 2. Let the number of rows be even. Go along the first row to the right, come back through the other rows in a snake that leaves out column 1, and return through column 1. O(n · m) time, O(1) extra space.

**"Some squares are blocked."**
Then no simple rule is known. The problem is NP-complete for general grid graphs. For small grids, use a search like Approach 2, with exponential time and O(n · m) space for shared arrays.

**"Find the longest path between a and b if not all squares can be visited."**
For full rectangles, there is known work on this, with an O(n · m) time algorithm. I would start with small cases: how many squares does each of the four rules cost? Any path can be checked in O(n · m) time and space.

**"Count the paths."**
For small grids, go square by square and store how the open pieces of the path are connected at the border between done and not done. The number of states is exponential in the shorter side, so the time is about O(n · m · states), with O(states) space. That's a much harder technique, often called a broken profile.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **"Different colors are always needed."** That's true only for an even area. For an odd area, both ends need the corner color.
- **"The colors are the only rule."** 2 × 5 from (1,3) to (2,3) and 3 × 4 from (2,1) to (1,3) are counterexamples.
- **Removing one line instead of two.** That changes the parity, and the detour can't cover a single column in general: from one step, it can only go out and come back.

### Implementation mistakes

> [!MISTAKE] Leaving out the rule for three rows
> For 3 × 4 from (2,1) to (1,3), the program then calls the search for a path that doesn't exist. The list stays incomplete, and the output loop stops with a `NullPointerException` (verified). Without the rule for two rows, the same happens for 2 × 5 from (1,3) to (2,3) (verified).

- **The same color condition for both parities.** With "the colors must differ" for an odd area, 3 × 3 from (1,1) to (1,2) counts as possible, and the program crashes in the same way (verified).
- **A detour at every step along the border.** Without the flag `done`, 4 × 7 from (1,3) to (3,6) writes more squares than the array has: `ArrayIndexOutOfBoundsException` (verified).
- **Mixing up rows and columns.** The input has y first. When you swap n and m, swap the coordinates of both ends too.
- **Forgetting to undo a change.** After mirroring, reversing or swapping, the path must be changed back before it is returned.

## 12. Pattern recognition

**The pattern:** find an exact rule for "possible", and let it guide a recursion. Each step goes to any smaller instance that the rule allows.

**Signals in the problem statement:**

- A path through every square of a full rectangle, without obstacles.
- Limits that are far too large for a search, but YES and NO are both possible.
- The colors of a chessboard explain most of the NO answers, but not all.

**Related problems in this list:**

- [[cses-knight-s-tour|Knight's Tour]]: visit every square with another piece. There, a good order for the search is enough.
- [[cses-grid-path-description|Grid Path Description]]: a search over full paths with checks for dead ends, as in Approach 2.
- [[cses-hamiltonian-flights|Hamiltonian Flights]]: visit every vertex of a general graph, with at most 20 vertices.
- [[cses-filling-trominos|Filling Trominos]]: also cut off strips of width two until a small core is left.

**Takeaway:** if you have an exact rule for "possible", you don't need clever cases. Try every way to make the problem smaller, and take one that is still possible.

## 13. 60-second revision card

**Key insight:** remove two border lines without an end, solve the rest, and replace one step along the border by a detour. If no lines can go, cut the grid between the ends into two possible parts.

**Invariant:** `path` is only called for instances that `possible` allows, and it returns every square exactly once, from a to b.

**Complexity:** O(nm(n + m)) time per test. O(nm) space.

**Code skeleton:**

```java title="Grid Path Construction by smaller grids"
import java.util.Arrays;
import java.util.Scanner;

public class Main {
    public static void main(String[] args) {
        Scanner in = new Scanner(System.in);
        int t = in.nextInt();
        StringBuilder out = new StringBuilder();
        while (t-- > 0) {
            int n = in.nextInt(), m = in.nextInt();
            int y1 = in.nextInt(), x1 = in.nextInt(), y2 = in.nextInt(), x2 = in.nextInt();
            if (!possible(n, m, y1, x1, y2, x2)) {
                out.append("NO\n");
                continue;
            }
            out.append("YES\n");
            int[][] path = path(n, m, y1, x1, y2, x2);
            for (int i = 1; i < path.length; i++) {
                int dy = path[i][0] - path[i - 1][0], dx = path[i][1] - path[i - 1][1];
                out.append(dy < 0 ? 'U' : dy > 0 ? 'D' : dx < 0 ? 'L' : 'R');
            }
            out.append('\n');
        }
        System.out.print(out);
    }

    static boolean possible(int n, int m, int y1, int x1, int y2, int x2) {
        if (n > m) return possible(m, n, x1, y1, x2, y2);
        if (n < 1 || Math.min(y1, y2) < 1 || Math.min(x1, x2) < 1) return false;
        if (Math.max(y1, y2) > n || Math.max(x1, x2) > m) return false;
        if (y1 == y2 && x1 == x2) return m == 1;
        int color1 = (y1 + x1) % 2, color2 = (y2 + x2) % 2;
        if (n * m % 2 == 1 ? color1 + color2 > 0 : color1 == color2) return false;
        if (n == 1) return Math.min(x1, x2) == 1 && Math.max(x1, x2) == m;
        if (n == 2) return x1 != x2 || x1 == 1 || x1 == m;
        if (n == 3 && m % 2 == 0) {
            int py = color1 == 1 ? y1 : y2, px = color1 == 1 ? x1 : x2, qx = color1 == 1 ? x2 : x1;
            return py == 2 ? px >= qx : px >= qx - 1;
        }
        return true;
    }

    static int[][] path(int n, int m, int y1, int x1, int y2, int x2) {
        if (n == 1 || m == 1 || n * m <= 20) {
            int[][] path = new int[n * m][];
            walk(new boolean[n + 1][m + 1], y1, x1, y2, x2, path, 0);
            return path;
        }
        if (x1 > x2) return reverse(path(n, m, y2, x2, y1, x1));
        if (possible(n, m - 2, y1, x1, y2, x2)) return widen(path(n, m - 2, y1, x1, y2, x2), n, m - 2);
        if (possible(n, m - 2, y1, x1 - 2, y2, x2 - 2)) {
            int[][] path = path(n, m, y1, m + 1 - x1, y2, m + 1 - x2);
            for (int[] p : path) p[1] = m + 1 - p[1];
            return path;
        }
        for (int cut = x1; cut < x2; cut++) {
            for (int y = 1; y <= n; y++) {
                if (possible(n, cut, y1, x1, y, cut) && possible(n, m - cut, y, 1, y2, x2 - cut)) {
                    return join(path(n, cut, y1, x1, y, cut), path(n, m - cut, y, 1, y2, x2 - cut), cut);
                }
            }
        }
        int[][] path = path(m, n, x1, y1, x2, y2);
        for (int[] p : path) {
            int y = p[0];
            p[0] = p[1];
            p[1] = y;
        }
        return path;
    }

    static int[][] widen(int[][] path, int n, int k) {
        int[][] wide = new int[path.length + 2 * n][];
        int size = 0;
        boolean done = false;
        for (int i = 0; i < path.length; i++) {
            wide[size++] = path[i];
            if (done || i + 1 == path.length || path[i][1] != k || path[i + 1][1] != k) continue;
            int from = path[i][0], to = path[i + 1][0], dir = from - to;
            for (int y = from; y >= 1 && y <= n; y += dir) wide[size++] = new int[] {y, k + 1};
            for (int y = dir < 0 ? 1 : n; y >= 1 && y <= n; y -= dir) wide[size++] = new int[] {y, k + 2};
            for (int y = dir < 0 ? n : 1; y != from; y += dir) wide[size++] = new int[] {y, k + 1};
            done = true;
        }
        return wide;
    }

    static int[][] join(int[][] a, int[][] b, int cut) {
        int[][] path = Arrays.copyOf(a, a.length + b.length);
        for (int i = 0; i < b.length; i++) path[a.length + i] = new int[] {b[i][0], b[i][1] + cut};
        return path;
    }

    static int[][] reverse(int[][] path) {
        for (int i = 0, j = path.length - 1; i < j; i++, j--) {
            int[] p = path[i];
            path[i] = path[j];
            path[j] = p;
        }
        return path;
    }

    static boolean walk(boolean[][] used, int y, int x, int y2, int x2, int[][] path, int i) {
        if (y < 1 || x < 1 || y == used.length || x == used[0].length || used[y][x]) return false;
        path[i] = new int[] {y, x};
        if (y == y2 && x == x2) return i == path.length - 1;
        used[y][x] = true;
        if (walk(used, y - 1, x, y2, x2, path, i + 1) || walk(used, y + 1, x, y2, x2, path, i + 1)
                || walk(used, y, x - 1, y2, x2, path, i + 1) || walk(used, y, x + 1, y2, x2, path, i + 1)) return true;
        used[y][x] = false;
        return false;
    }
}
```

**Main traps:**

- Odd area: both ends need the corner color. Even area: different colors.
- Two rows: not both ends in the same inner column.
- Three rows and an even number of columns: the end without the corner color must not be too far left of the other one.
- Only one detour per strip.
- Undo each mirror, swap and reversal.

**What to say in one breath:** "The path alternates between the two colors of a chessboard, and grids with one, two or three lines have a few more impossible cases. For the rest I recurse: without two border columns the grid is solved first, and one step along the border becomes a detour through them. If the ends are in the way, I cut between them so that both parts are possible, and I search only when at most 20 squares are left."
