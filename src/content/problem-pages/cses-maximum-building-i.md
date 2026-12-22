---
problemId: cses-maximum-building-i
title: Maximum Building I
source: cses
sourceUrl: https://cses.fi/problemset/task/1147
difficulty: medium
patterns: [additional, monotonic-stack, matrix]
relatedLessons: [a5-monotonic-stack, a5-next-greater-smaller, a5-stack, a2-prefix-suffix, a1-java-syntax-competitive, a14-brute-force-first, a14-deriving-optimization]
companies: []
timeToSolve: 30
---

## 1. Problem restatement

A forest is drawn as a map with n rows and m columns. A square is either empty (`.`) or has a tree (`*`). You want to place one rectangular building that covers only empty squares. Print the largest possible area. This is a whole program: it reads standard input and writes standard output.

**Example 1** (the CSES example)

- Input: `4 7`, then the rows

```text
...*.*.
.*.....
.......
......*
```

- Output: `12`
- Why: rows 2 to 4 and columns 3 to 6 are all empty. That is 3 · 4 = 12. Rows 3 to 4 with columns 1 to 6 also give 2 · 6 = 12.

**Example 2** (an extra example: the CSES statement has only one)

- Input: `3 3`, then the rows `*.*`, `...`, `*.*`
- Output: `3`
- Why: the empty squares form a plus sign. The middle row and the middle column each have 3 squares, and nothing wider than 1 in both directions fits.

**What the problem statement guarantees**

- 1 ≤ n, m ≤ 1000.
- Each square is `.` (empty) or `*` (tree).
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yourself yet, stop here. Everything below this section stays hidden until you ask for it.

**How to practise**

1. Set a timer for 30 minutes and talk out loud.
2. Find the best building of Example 1 by hand, and then a second one with the same area.
3. Count how many rectangles a map with 1000 rows and 1000 columns has.
4. State your slowest correct method and how many steps it needs on that map.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Every building has a bottom row. Fix that row. For each column, how far up can you go from there before you meet a tree?

> [!HINT] Hint 2: the kind of tool you need
> For a fixed bottom row, the columns become bars of different heights standing side by side, and you want the largest rectangle inside them. You may know that problem already. How do the bars change when the bottom row moves down by one?

> [!HINT] Hint 3: almost the whole plan
> Keep height[c], the number of empty squares upwards from the current row: add 1 for an empty square, reset to 0 for a tree. After updating a row, find the largest rectangle under these bars with a stack of rising heights: a lower bar closes the higher ones, and each closed bar gives one area.

**Check yourself before revealing the walkthrough**

- [ ] My program prints 12 for Example 1 and 3 for Example 2
- [ ] It prints 0 for a map with only trees
- [ ] It works for one row and for one column
- [ ] I can say how many steps it takes on an empty map with 1000 rows and 1000 columns

## 3. Interview script: understand the problem (≈2 min)

**Me:** Let me say it back. I have a grid of empty squares and trees. I want the largest rectangle, with sides along the grid, that contains no tree.

**Interviewer:** Yes, and you print its area.

**Me:** Does it have to be a square?

**Interviewer:** No, any rectangle.

**Me:** What if every square has a tree?

**Interviewer:** What would you print?

**Me:** 0: no building fits, so the largest area is 0. Let me check the example by hand. The third row is completely empty: that's 7. Rows 3 and 4 share six empty columns: 12. Rows 2 to 4 share columns 3 to 6: also 12. All four rows share columns 1, 3 and 5, and no two of them are neighbours, so that's 4. The answer is 12.

**Interviewer:** Good.

**Me:** With 1000 by 1000 squares, the largest area is a million, so `int` is fine.

### Given constraints

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ n, m ≤ 1000 | 10^6 squares: a fixed amount of work per square is cheap. One pass over a row for every pair of rows is about 5 · 10^8 steps, which is risky. |
| Two kinds of squares | A rectangle is allowed or not; there are no costs. |
| Time limit 1 s | Roughly 10^8 simple operations, as a rough guide. |
| Whole program | A row is one token of up to 1000 characters: read it as a line, not character by character. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Any rectangle, not only squares | The well-known "largest square" recurrence does not apply. |
| Print only the area | No need to remember where the building is. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| A map without empty squares gives 0 | The statement does not mention it. It follows from "largest area" when nothing can be built. |

### Edge cases I will keep in mind

- One square: `.` gives 1, `*` gives 0.
- One row: `..*...` gives 3.
- One column with a tree in it: `.`, `.`, `.`, `*`, `.` gives 3.
- Only trees: 0.
- No trees at 1000 × 1000: 1,000,000. The slow methods do the most work here.

## 4. Think out loud: from first idea to best solution

The ladder: test all rectangles; fix the top and bottom row; turn every row into the ground line of a bar chart and use a stack; and carry the limits of each column from row to row without a stack.

### Approach 1: Test every rectangle (too slow)

This rung looks at about n² m² / 4 rectangles. It is too slow for the largest tests, so it has no approach number.

#### What I say out loud

> "A rectangle is given by its top, bottom, left and right border. I try them all. To know quickly whether a tree is inside, I prepare prefix sums, so each test costs four look-ups."

#### Intuition

Looking at every square of every rectangle would multiply the work by the area again. A table avoids that. Let `trees[r][c]` be the number of trees in the first r rows and c columns. The number of trees in any rectangle is then a combination of four table entries:

```text
          left    right
           |        |
   A       |   B    |            trees in D  =  whole (up to bottom, right)
 ----------+--------+--- top                  − B part (up to top, right)
   C       |   D    |                         − C part (up to bottom, left)
 ----------+--------+--- bottom               + A part (removed twice)
```

These are [[a2-prefix-suffix|prefix sums]] in two dimensions.

#### Algorithm

1. Fill the table `trees`.
2. For every top, left, bottom and right border, compute the number of trees inside.
3. If it is 0, compare the area with the best so far.

#### Why it is correct

- **Only valid buildings count:** the four look-ups give the exact number of trees.
- **Nothing is missed:** all border combinations are tried.

#### Dry run

Example 2. The table `trees`, with its extra row and column of zeros:

| Rows used | 0 columns | 1 column | 2 columns | 3 columns |
|---|---|---|---|---|
| 0 | 0 | 0 | 0 | 0 |
| 1 | 0 | 1 | 1 | 2 |
| 2 | 0 | 1 | 1 | 2 |
| 3 | 0 | 2 | 2 | 4 |

Of the 36 rectangles, 11 contain no tree. The best area improves three times:

| Rows | Columns | Trees inside | Area |
|---|---|---|---|
| 1 to 1 | 2 to 2 | 1 − 0 − 1 + 0 = 0 | 1 |
| 1 to 2 | 2 to 2 | 1 − 0 − 1 + 0 = 0 | 2 |
| 1 to 3 | 2 to 2 | 2 − 0 − 2 + 0 = 0 | 3 |

The middle row, with area 3, is found later and does not improve the best.

#### Java code

```java title="Approach 1: every rectangle with prefix sums (too slow for large maps)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    static BufferedReader in;
    static StringTokenizer st;

    public static void main(String[] args) throws IOException {
        in = new BufferedReader(new InputStreamReader(System.in));
        st = new StringTokenizer("");
        int n = Integer.parseInt(next());
        int m = Integer.parseInt(next());
        char[][] map = new char[n][];
        for (int r = 0; r < n; r++) map[r] = next().toCharArray();
        System.out.println(tryAllCorners(map, n, m));
    }

    /** Tries every pair of opposite corners; prefix sums tell whether a tree is inside. */
    static int tryAllCorners(char[][] map, int n, int m) {
        int[][] trees = new int[n + 1][m + 1];                   // trees[r][c]: in the first r rows, c columns
        for (int r = 0; r < n; r++) {
            for (int c = 0; c < m; c++) {
                trees[r + 1][c + 1] = trees[r][c + 1] + trees[r + 1][c] - trees[r][c]
                        + (map[r][c] == '*' ? 1 : 0);
            }
        }
        int best = 0;
        for (int top = 0; top < n; top++) {
            for (int left = 0; left < m; left++) {
                for (int bottom = top + 1; bottom <= n; bottom++) {
                    for (int right = left + 1; right <= m; right++) {
                        int inside = trees[bottom][right] - trees[top][right]
                                - trees[bottom][left] + trees[top][left];
                        if (inside == 0) {
                            best = Math.max(best, (bottom - top) * (right - left));
                        }
                    }
                }
            }
        }
        return best;
    }

    static String next() throws IOException {
        while (!st.hasMoreTokens()) {
            st = new StringTokenizer(in.readLine());
        }
        return st.nextToken();
    }
}
```

#### Time complexity

**O(n² m²) in every case**, n being the rows and m the columns. There are n(n + 1)/2 pairs of rows and m(m + 1)/2 pairs of columns, so about 2.5 · 10^11 tests at the limit. At a rough 10^8 per second that is over 40 minutes.

#### Space complexity

**O(nm) auxiliary space** for the table.

#### The bridge to the next approach

> "For a fixed top and bottom I try all pairs of columns. But I don't need pairs. A column is usable if it has no tree between top and bottom, and then I want the longest run of usable columns. That is one pass over the columns. And when the bottom row moves down by one, usable columns can only become blocked, so I can keep them up to date."

### Approach 2: Fix the top and bottom row (close to the time limit)

This rung costs about n² m / 2 = 5 · 10^8 steps on the largest map. It finished in 0.4 to 0.7 s on my laptop, which leaves too little room on a slower judge. I don't count on it, so it has no approach number.

#### What I say out loud

> "I fix the top row and move the bottom row down. For each column I remember whether it already has a tree between the two. Then the best building with exactly these rows is the longest run of free columns times the number of rows."

#### Intuition

With the rows fixed, the grid collapses to a single line of columns, each free or blocked. Rows 2 to 4 of Example 1:

```text
row 2     . * . . . . .
row 3     . . . . . . .
row 4     . . . . . . *
          -------------
columns   . x . . . . x        longest free run: 4, area 3 · 4 = 12
```

#### Algorithm

1. For each top row, mark all columns as free.
2. For each bottom row from top downwards: block the columns that have a tree in this row; find the longest run of free columns in the same pass; compare run · rows with the best.

#### Why it is correct

- A building with these rows can use exactly the columns without a tree between top and bottom, and they must be neighbours. So the longest run is the best width.
- Every building has some top and some bottom row, and all pairs are tried.

#### Dry run

Example 1. A blocked column is shown as `x`.

| Rows | Columns | Longest run | Area |
|---|---|---|---|
| 1 to 1 | `...x.x.` | 3 | 3 |
| 1 to 2 | `.x.x.x.` | 1 | 2 |
| 1 to 3 | `.x.x.x.` | 1 | 3 |
| 1 to 4 | `.x.x.xx` | 1 | 4 |
| 2 to 2 | `.x.....` | 5 | 5 |
| 2 to 3 | `.x.....` | 5 | 10 |
| 2 to 4 | `.x....x` | 4 | 12 |
| 3 to 3 | `.......` | 7 | 7 |
| 3 to 4 | `......x` | 6 | 12 |
| 4 to 4 | `......x` | 6 | 6 |

#### Java code

```java title="Approach 2: every pair of rows (close to the time limit)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    static BufferedReader in;
    static StringTokenizer st;

    public static void main(String[] args) throws IOException {
        in = new BufferedReader(new InputStreamReader(System.in));
        st = new StringTokenizer("");
        int n = Integer.parseInt(next());
        int m = Integer.parseInt(next());
        char[][] map = new char[n][];
        for (int r = 0; r < n; r++) map[r] = next().toCharArray();
        System.out.println(tryRowPairs(map, n, m));
    }

    /** Fixes the top and bottom row; the longest run of tree-free columns gives the width. */
    static int tryRowPairs(char[][] map, int n, int m) {
        int best = 0;
        for (int top = 0; top < n; top++) {
            boolean[] blocked = new boolean[m];                  // a tree in rows top..bottom of the column
            for (int bottom = top; bottom < n; bottom++) {
                int run = 0;
                int longest = 0;
                for (int c = 0; c < m; c++) {
                    if (map[bottom][c] == '*') blocked[c] = true;
                    run = blocked[c] ? 0 : run + 1;
                    longest = Math.max(longest, run);
                }
                best = Math.max(best, longest * (bottom - top + 1));
            }
        }
        return best;
    }

    static String next() throws IOException {
        while (!st.hasMoreTokens()) {
            st = new StringTokenizer(in.readLine());
        }
        return st.nextToken();
    }
}
```

#### Time complexity

**O(n² m) in every case**: n(n + 1)/2 pairs of rows and one pass over m columns each, about 5 · 10^8 steps at the limit. The whole program took 0.37 s on an empty map and 0.72 s on a map with about one tree in 1000 squares (JDK 26, one Apple M2 Pro laptop). These steps are very simple, which is why it beats the rough guide of 10^8 per second, but the margin is small.

#### Space complexity

**O(m) auxiliary space** for the blocked columns.

#### The bridge to the next approach

> "For one bottom row I go through all top rows. What changes between them is only which columns are blocked, and each column is blocked from one point on: from the first tree above. So one number per column says everything: how many empty squares there are upwards from the bottom row. Those numbers are bars standing on the bottom row, and the best building with this bottom row is the largest rectangle under the bars. That's a known problem with a linear solution."

### Approach 3: A bar chart per row, solved with a stack (recommended)

#### What I say out loud

> "I treat every row as the ground line. The height of a column is the number of empty squares upwards from there. Going down one row, a height grows by one, or drops to zero at a tree. For each row I find the largest rectangle under the bars with a stack of rising heights, in O(m). That's O(nm) in total."

#### Intuition

Row 4 of Example 1 as the ground line. The heights are 4 2 4 3 4 3 0:

```text
row 1     #  .  #  .  #  .  .
row 2     #  .  #  #  #  #  .
row 3     #  #  #  #  #  #  .
row 4     #  #  #  #  #  #  .
          4  2  4  3  4  3  0
```

(`#` marks the empty squares that count, going up from row 4.) A building that stands on row 4 is a rectangle under these bars, for example height 3 over columns 3 to 6.

Finding it is the problem [[cses-advertisement|Advertisement]]. The idea in short: the rectangle is limited by its lowest bar and reaches to the nearest lower bar on both sides. A stack of rising bars finds both. When a bar arrives that is not higher than the top, it is the right wall of the top, and the entry below the top is its left wall.

#### Algorithm

1. Start with `height[c] = 0` for all columns. One extra column at the end always has height 0.
2. For each row: set `height[c]` to 0 if there is a tree, otherwise add 1.
3. With an empty stack, go through the columns including the extra one. While the top bar is at least as high as the current one, pop it. Its width is c − left − 1, where `left` is the new top, or −1 if the stack is empty. Compare height · width with the best.
4. Push the current column. After the last row, print the best.

#### Why it is correct

- **Heights:** `height[c]` is the largest number of rows, ending at the current row, in which column c has no tree. So a building of h rows standing on this row can use column c exactly if `height[c] ≥ h`.
- **One row:** so the buildings standing on this row are the rectangles under the bars. The stack pass computes, for the last one of equal lowest bars, the full reach between the nearest lower bars. That covers the best rectangle; the argument is worked out in [[cses-advertisement|Advertisement]].
- **All rows:** every building stands on some row, so the best over all rows is the answer.

**The 25-second version to say to the interviewer:**

> "Every building has a bottom row. For a fixed bottom row, each column offers as many squares as there are empty ones above it, so the question becomes the largest rectangle in a histogram. A stack of rising bars solves that in linear time. The heights for the next row come from this row in one step per column. So the total is one constant-time step per square."

#### Dry run

Example 1. The table lists the heights and the largest area found per row.

| Row | Heights | Closed bars with the best area in this row | Best so far |
|---|---|---|---|
| 1 | 1 1 1 0 1 0 1 | height 1, width 3 (columns 1 to 3): 3 | 3 |
| 2 | 2 0 2 1 2 1 2 | height 1, width 5 (columns 3 to 7): 5 | 5 |
| 3 | 3 1 3 2 3 2 3 | height 2, width 5 (columns 3 to 7): 10 | 10 |
| 4 | 4 2 4 3 4 3 0 | height 3, width 4 (columns 3 to 6): 12 | 12 |

Row 4 in detail. Column 8 is the extra column of height 0, and a left wall of 0 is the edge of the map.

| Column | Height | Popped: height, left wall, width, area | Heights on the stack after the push |
|---|---|---|---|
| 1 | 4 | none | 4 |
| 2 | 2 | 4: wall 0, width 1, area 4 | 2 |
| 3 | 4 | none | 2 4 |
| 4 | 3 | 4: wall 2, width 1, area 4 | 2 3 |
| 5 | 4 | none | 2 3 4 |
| 6 | 3 | 4: wall 4, width 1, area 4; then 3: wall 2, width 3, area 9 | 2 3 |
| 7 | 0 | 3: wall 2, width 4, area 12; then 2: wall 0, width 6, area 12 | 0 |
| 8 | 0 | 0: wall 0, width 7, area 0 | 0 |

Both best buildings of the statement show up when the tree in column 7 closes the bars.

#### Java code

```java title="Approach 3: bar chart per row with a stack (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    static BufferedReader in;
    static StringTokenizer st;

    public static void main(String[] args) throws IOException {
        in = new BufferedReader(new InputStreamReader(System.in));
        st = new StringTokenizer("");
        int n = Integer.parseInt(next());
        int m = Integer.parseInt(next());
        char[][] map = new char[n][];
        for (int r = 0; r < n; r++) map[r] = next().toCharArray();
        System.out.println(histogramPerRow(map, n, m));
    }

    static int histogramPerRow(char[][] map, int n, int m) {
        int[] height = new int[m + 1];                           // height[m] stays 0 and closes everything
        int[] stack = new int[m + 1];
        int best = 0;
        for (int r = 0; r < n; r++) {
            for (int c = 0; c < m; c++) {
                height[c] = map[r][c] == '*' ? 0 : height[c] + 1; // free squares upwards from row r
            }
            int size = 0;
            for (int c = 0; c <= m; c++) {
                while (size > 0 && height[stack[size - 1]] >= height[c]) {
                    int closed = height[stack[--size]];
                    int left = size == 0 ? -1 : stack[size - 1]; // the nearest lower column on its left
                    best = Math.max(best, closed * (c - left - 1));
                }
                stack[size++] = c;
            }
        }
        return best;
    }

    static String next() throws IOException {
        while (!st.hasMoreTokens()) {
            st = new StringTokenizer(in.readLine());
        }
        return st.nextToken();
    }
}
```

#### Time complexity

**O(nm) in the worst case.** Per row, the heights take m steps. In the stack pass each of the m + 1 columns is pushed once and popped at most once. So there are at most about 3 steps per square, 3 · 10^6 at the limit. The whole program took about 0.05 s on the same laptop, most of it start-up and input.

#### Space complexity

**O(m) auxiliary space**: heights and stack for one row. The program also stores the map, which is O(nm) input. The skeleton in section 13 reads row by row and does not even store the map.

#### The bridge to the next approach

> "The bound can't get better, since the input has nm squares. But I start every row with an empty stack, although the bars have hardly changed. For a column whose height grew by one, the rectangle through it has the same columns as before, unless the new row cuts it. So can I carry the left and right limit of each column from row to row?"

### Approach 4: Carry height, left and right limit per column

#### What I say out loud

> "For each column I keep three numbers: the height, and the first and last column that a building of that height through this column can use. In a new row the limits can only get tighter, because this row must be free as well. So the new left limit is the larger of the old one and the start of the free run in this row. The right side is the same, mirrored."

#### Intuition

Take column c and the h empty squares above it. The widest building with exactly these h rows that contains column c must be free in every one of the rows. In each row it can reach only to the ends of the free run around c. So its left limit is the **largest** of the run starts, and its right limit the **smallest** of the run ends. A maximum over rows can be carried along: compare the old value with the new row.

At a tree the height becomes 0 and there are no rows yet, so the limits are reset to the edges of the map.

#### Algorithm

For each row:

1. Left to right, keep the start of the current free run. At a tree: height 0, left limit 0, and the next run starts after this column. Otherwise: height + 1, and the left limit is the larger of the old one and the run start.
2. Right to left, keep the end of the current free run (the first column after it). At a tree: right limit m. Otherwise the right limit is the smaller of the old one and the run end, and the area is height · (right − left).

#### Why it is correct

- **Invariant:** for a column with height h > 0, `left` and `right` enclose exactly the columns reachable from c in all of the last h rows. It holds for h = 1, because then both are the ends of the free run. One more row keeps the larger start and the smaller end.
- **Each area is possible:** all squares between the limits are free in all h rows.
- **Nothing is missed:** let a best building stand on row r with height h. Some column of it has exactly height h. Otherwise all its columns would be free one row higher, and the building could grow. For this column the limits include the whole building.

#### Dry run

Example 1. The limits are shown as the first and last usable column, counted from 1; a dash means a tree.

| Row | Heights | First to last column | Best area in the row |
|---|---|---|---|
| 1 | 1 1 1 0 1 0 1 | 1–3, 1–3, 1–3, –, 5–5, –, 7–7 | 3 |
| 2 | 2 0 2 1 2 1 2 | 1–1, –, 3–3, 3–7, 5–5, 3–7, 7–7 | 5 |
| 3 | 3 1 3 2 3 2 3 | 1–1, 1–7, 3–3, 3–7, 5–5, 3–7, 7–7 | 10 |
| 4 | 4 2 4 3 4 3 0 | 1–1, 1–6, 3–3, 3–6, 5–5, 3–6, – | 12 |

In row 4 the tree in column 7 cuts the limits of columns 2, 4 and 6 from 7 to 6.

#### Java code

```java title="Approach 4: carry the limits from row to row"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.Arrays;
import java.util.StringTokenizer;

public class Main {
    static BufferedReader in;
    static StringTokenizer st;

    public static void main(String[] args) throws IOException {
        in = new BufferedReader(new InputStreamReader(System.in));
        st = new StringTokenizer("");
        int n = Integer.parseInt(next());
        int m = Integer.parseInt(next());
        char[][] map = new char[n][];
        for (int r = 0; r < n; r++) map[r] = next().toCharArray();
        System.out.println(carryLimits(map, n, m));
    }

    /** Carries, for every column, its height and the limits of its rectangle from row to row. */
    static int carryLimits(char[][] map, int n, int m) {
        int[] height = new int[m];
        int[] left = new int[m];                                 // first column of the rectangle
        int[] right = new int[m];                                // first column after the rectangle
        Arrays.fill(right, m);
        int best = 0;
        for (int r = 0; r < n; r++) {
            int runStart = 0;                                    // start of the free run in this row
            for (int c = 0; c < m; c++) {
                if (map[r][c] == '*') {
                    height[c] = 0;
                    left[c] = 0;                                 // no limit from above for the next row
                    runStart = c + 1;
                } else {
                    height[c]++;
                    left[c] = Math.max(left[c], runStart);
                }
            }
            int runEnd = m;                                      // first column after the free run
            for (int c = m - 1; c >= 0; c--) {
                if (map[r][c] == '*') {
                    right[c] = m;
                    runEnd = c;
                } else {
                    right[c] = Math.min(right[c], runEnd);
                    best = Math.max(best, height[c] * (right[c] - left[c]));
                }
            }
        }
        return best;
    }

    static String next() throws IOException {
        while (!st.hasMoreTokens()) {
            st = new StringTokenizer(in.readLine());
        }
        return st.nextToken();
    }
}
```

#### Time complexity

**O(nm) in every case**: two passes over each row with a few steps per square, 2 · 10^6 visits at the limit. The whole program took about 0.06 s on the same laptop, so there is no difference worth mentioning to Approach 3.

#### Space complexity

**O(m) auxiliary space**: three arrays with one entry per column.

## 5. Comparison table

n = rows, m = columns. Nothing is hashed or randomized, so expected and worst case agree.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Every rectangle | O(n² m²) | O(n² m²), 2.5 · 10^11 tests | O(nm) |
| 2. Every pair of rows | O(n² m) | O(n² m), 5 · 10^8 steps | O(m) |
| 3. Bar chart per row, stack | O(nm) | O(nm) | O(m) |
| 4. Carry the limits | O(nm) | O(nm) | O(m) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Every rectangle | Correct by its definition | Only for maps of about 100 × 100 | As the stated baseline |
| 2. Every pair of rows | Short, no stack | Close to the limit at 1000 × 1000 | When one side of the map is small |
| 3. Stack per row | Reuses a known problem; extends to counting | You must know the stack argument | The default answer |
| 4. Carry the limits | Only simple loops | The resets at trees are easy to get wrong | When you do not remember the stack |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** the bar chart per row with a stack (Approach 3). The reduction is one sentence, and the rest is a problem the interviewer knows.

**Is it optimal?** In the worst case a correct algorithm must look at essentially every square, because an unread square could be a tree inside the best building. So there is an Ω(nm) worst-case lower bound, and O(nm) matches it.

**When another one is better:** if one side is tiny, say 10 rows, the pair-of-rows version is short and fast enough. Approach 4 is equally good if you find it easier to argue.

**Where to stop:** after Approach 3.

## 7. Interview script: code it and test it

### What I say while coding

> "`height` has m + 1 entries, and the last one stays 0. So every bar is closed inside the loop, and I need no extra code after it."

> "The heights are updated for the whole row, then the stack pass runs. The stack starts empty in every row: set `size` to 0."

> "Pop while the top is at least as high. The left wall is the new top, or −1. Width c − left − 1."

> "A row is one token, so I read it as a string and turn it into characters."

### Testing out loud

**Example 1:** traced in section 4, prints 12.

**Example 2, the plus sign:** the heights are 0 1 0, then 1 2 1, then 0 3 0. Row 2 gives 2 for the middle bar and 1 · 3 = 3 for the whole row. Row 3 gives 3 · 1 = 3. Prints 3.

**One square:** `.` has height 1 and gives 1. `*` has height 0, so its area is 0, and the program prints 0.

**One row, `..*...`:** heights 1 1 0 1 1 1. The tree closes the first two bars with area 2. The end closes the last three with area 3. Prints 3.

**One column, `.`, `.`, `.`, `*`, `.`:** the heights are 1, 2, 3, 0, 1, each with width 1. Prints 3.

**Only trees:** all heights stay 0, all areas are 0. Prints 0.

**No trees at 1000 × 1000:** in the last row all bars have height 1000, and the last one gets the full width. Prints 1000000 (tested).

**Official tests:** every program on this page passes the 5 official CSES tests stored with this site. They have 5 rows and 10 columns; the page's own tests go up to 1000 × 1000.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 2 min | Rectangle, not square; 0 if nothing fits |
| Slow versions | 6 min | All rectangles; then pairs of rows with free columns |
| Reduction | 5 min | Fix the bottom row; heights; how they change per row |
| Stack argument | 6 min | Lowest bar, two walls, what a pop tells |
| Code | 8 min | Heights, stack pass, extra column |
| Test | 6 min | Example 1 row 4, one row, only trees |
| Challenges and follow-ups | the rest | Squares, counting, memory |

**Where the time should go:** the reduction and the stack argument. The code is short once both are clear.

**If stuck:** fix something. Fixing the top and bottom row makes the problem one-dimensional. Then ask what stays the same when only the bottom row is fixed.

## 9. Interviewer challenges

### About correctness

#### Why is it enough to consider buildings that stand on the current row?

**What they are testing:** whether the reduction is complete.

**How to reason:** check that every building belongs to at least one row that is processed.

**What I say:** "Every building has a lowest row. When I process that row, the building stands on it, and it lies under the bars because its columns are free that far up. So each building is considered in exactly one row."

**Nuance:** in row 2 of Example 1 the building of rows 2 to 4 is not visible yet. It is found in row 4.

#### What exactly happens at a tree?

**What they are testing:** the reset.

**How to reason:** a tree in the current row means that no building standing on this row can use this column.

**What I say:** "The height drops to 0, whatever it was before. Squares above the tree don't help, because a building can't jump over the tree. The zero also closes all open bars in the stack pass."

**Nuance:** leaving the old height in place instead of resetting it printed 21 for Example 1 (reproduced), an area that contains trees.

### About cost and memory

#### Could you swap rows and columns to save time?

**What they are testing:** whether you see which side matters.

**How to reason:** put n and m into each bound.

**What I say:** "For the stack version it makes no difference to the time: O(nm) is symmetric. It would change the memory from O(m) to O(n). For the pair-of-rows version it matters a lot: the cost is n² · m, so the shorter side should be the one with the pairs."

**Nuance:** the program reads row by row, so using columns as the ground line would require storing the map first.

#### Do you need to keep the whole map in memory?

**What they are testing:** whether you know what the algorithm really uses.

**How to reason:** look at which rows are read while row r is processed.

**What I say:** "No. The heights summarize everything above the current row. I can read a row, update the heights, run the stack and forget the row. That's O(m) memory."

**Nuance:** the skeleton in section 13 does this.

## 10. Follow-up questions the interviewer might ask

**"The building must be a square."**
Use the classic recurrence: the largest square ending at a square is 1 + the minimum of its left, upper and upper-left neighbours. O(nm). Or keep the stack and score each closed bar with min(height, width)².

**"Print the corners of the best building."**
Remember row r, the closed height h and both walls when the best improves: rows r − h + 1 to r, columns left + 1 to c − 1. O(nm).

**"For every size, count the places where a building of that size fits."**
Each closed bar stands for a whole family of rectangles. Count them with difference arrays instead of taking a maximum: O(nm). That is [[cses-maximum-building-ii|Maximum Building II]].

**"Up to K trees may be cut down."**
The heights no longer describe the problem. Fix the top and bottom row, count the trees per column, and use a sliding window with at most K trees: O(n² m).

**"New rows arrive at the bottom, one at a time."**
Nothing changes: the algorithm already works row by row. O(m) per row.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Solving the largest square instead.** Counting only squares gives 9 for Example 1 (reproduced); the answer is 12.
- **Using only the current row's free run as limits in Approach 4.** The rows above cut the rectangle too. Without the comparison with the old limits, Example 1 printed 24 (reproduced).
- **Hoping that a good building in one row extends a good building of the row above.** In row 4 the best uses columns 3 to 6, while row 3's best uses columns 3 to 7.

### Implementation mistakes

> [!MISTAKE] Leaving bars open at the end of a row
> Without the extra column of height 0, bars that reach the right edge are never closed. A single empty row of 3 squares printed 2 instead of 3 (reproduced). Example 1 still printed 12.

- **Not resetting the height at a tree.** Example 1 printed 21 (reproduced).
- **Wrong reset of the left limit in Approach 4.** At a tree the left limit must go back to 0, meaning "no limit from above". Setting it to the column after the tree printed 8 for Example 1 (reproduced).
- **Not emptying the stack between rows.** The indices of the last row would be compared with the new heights.

## 12. Pattern recognition

**The pattern:** reduce a two-dimensional question to one per row. Fix the bottom row, summarize everything above it in one number per column, and solve the one-dimensional problem with a [[a5-monotonic-stack|monotonic stack]].

**Signals in the problem statement:**

- "Largest rectangle" in a grid of allowed and forbidden cells.
- A summary per column that can be updated from one row to the next in O(1).
- Limits around 1000 × 1000: one step per cell, not per pair of rows.

**Related problems in this list:**

- [[cses-advertisement|Advertisement]]: the one-dimensional problem used here for every row.
- [[nc-largest-rectangle-in-histogram|Largest Rectangle in Histogram]]: the same as a method.
- [[cses-maximum-building-ii|Maximum Building II]]: count all places for all sizes.
- [[cses-forest-queries|Forest Queries]]: the prefix sums of the first rung, used for many questions.

**Takeaway:** for rectangles in a grid, fix one border and ask what each column can offer from there.

## 13. 60-second revision card

**Key insight:** for a fixed bottom row, the empty squares upwards form bars, and the best building standing on that row is the largest rectangle under the bars.

**Invariant:** `height[c]` is the number of empty squares upwards from the current row in column c; the stack holds columns with rising heights.

**Complexity:** O(nm) time, O(m) auxiliary space.

**Code skeleton:**

```java title="Maximum Building I, bar chart per row"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer st = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(st.nextToken()), m = Integer.parseInt(st.nextToken()), best = 0;
        int[] height = new int[m + 1], stack = new int[m + 1];
        for (int r = 0; r < n; r++) {
            String row = in.readLine();
            int size = 0;
            for (int c = 0; c <= m; c++) {
                if (c < m) height[c] = row.charAt(c) == '*' ? 0 : height[c] + 1;
                while (size > 0 && height[stack[size - 1]] >= height[c]) {
                    int closed = height[stack[--size]];
                    int left = size == 0 ? -1 : stack[size - 1];
                    best = Math.max(best, closed * (c - left - 1));
                }
                stack[size++] = c;
            }
        }
        System.out.println(best);
    }
}
```

**Main traps:**

- Height 0 at a tree, not "unchanged".
- An extra column of height 0 closes the bars in every row.
- Start each row with an empty stack.
- Rectangle, not square.

**What to say in one breath:** "I treat every row as the ground line, keep the number of empty squares above it per column, and find the largest rectangle under these bars with a stack, which is constant work per square in total."
