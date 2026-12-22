---
problemId: cses-maximum-building-ii
title: Maximum Building II
source: cses
sourceUrl: https://cses.fi/problemset/task/1148
difficulty: hard
patterns: [additional, monotonic-stack, matrix, prefix-sum]
relatedLessons: [a5-monotonic-stack, a5-next-greater-smaller, a2-difference-arrays, a2-prefix-suffix, a1-java-syntax-competitive, a14-brute-force-first, a14-deriving-optimization]
companies: []
timeToSolve: 45
---

## 1. Problem restatement

A forest is drawn as a map with n rows and m columns. A square is empty (`.`) or has a tree (`*`). A building covers a rectangle of empty squares. For **every** size, count the places where a building of that size fits. Print n lines with m numbers each: the number in line h and position w is the count for buildings with h rows and w columns. This is a whole program: it reads standard input and writes standard output.

**Example 1** (the CSES example)

- Input: `4 7`, then the rows

```text
...*.*.
.*.....
.......
......*
```

- Output:

```text
24 17 13 9 6 3 1
16 9 7 5 3 1 0
9 3 2 1 0 0 0
3 0 0 0 0 0 0
```

- Why: there are 24 empty squares, so 24 places of size 1 × 1. A building with 2 rows and 4 columns fits in 5 places: twice in rows 2 to 3 and three times in rows 3 to 4.

**Example 2** (an extra example: the CSES statement has only one)

- Input: `2 3`, then the rows `..*`, `...`
- Output: `5 3 1`, then `2 1 0`
- Why: with one row, the lower row gives 3 + 2 + 1 places for widths 1, 2, 3, and the upper row gives 2 + 1. With two rows, only the first two columns are usable: 2 places of width 1 and 1 of width 2.

**What the problem statement guarantees**

- 1 ≤ n, m ≤ 1000.
- Each square is `.` (empty) or `*` (tree).
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yourself yet, stop here. Everything below this section stays hidden until you ask for it.

**How to practise**

1. Set a timer for 45 minutes and talk out loud.
2. Work out Example 2 completely by hand, size by size.
3. On an empty strip of 5 squares, count the places for widths 1 to 5 and look at how the numbers change.
4. Compare the number of outputs (up to 10^6) with the number of building places on an empty map.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Fix the bottom row and the number of rows h. The usable columns form unbroken runs. How many places does a run of length L give for width w? So you only need to know how many runs of each length there are.

> [!HINT] Hint 2: the kind of tool you need
> For a fixed bottom row the empty squares upwards form bars. One run of columns stays the same for a whole range of heights h. If you know that range, you can record it with two changes, at its ends, instead of one change per height. Which method finds all these runs in one pass over the bars?

> [!HINT] Hint 3: almost the whole plan
> Use a stack of rising bars. A popped bar of height t, with walls on both sides, is a run of width W for the heights from (higher wall + 1) to t. Add 1 at [t][W] and subtract 1 at [higher wall][W]. At the end, sum over the heights from top to bottom. Then, for every height, turn "runs per width" into "places per width" with two running sums from wide to narrow.

**Check yourself before revealing the walkthrough**

- [ ] My program prints the expected tables for both examples
- [ ] It is right for a 2 × 2 map without trees: `4 2` and `2 1`
- [ ] I can say why no run is counted twice when neighbouring columns offer the same height
- [ ] I print up to a million numbers with one buffer

## 3. Interview script: understand the problem (≈3 min)

**Me:** Let me say it back. For every h from 1 to n and every w from 1 to m, I count the positions of an h by w rectangle with no tree inside. The output is the whole table.

**Interviewer:** Right. Rows are heights, columns are widths.

**Me:** Do two buildings of the same size at overlapping places count separately?

**Interviewer:** Yes. Every position counts by itself; you're not placing them together.

**Me:** Is a 2 by 3 building the same as a 3 by 2?

**Interviewer:** No, no turning. They are different entries.

**Me:** By hand on the small map: `..*` over `...`. Size 1 by 1: five empty squares, 5. Size 1 by 2: one in the upper row, two in the lower, 3. Size 1 by 3: only the lower row, 1. With two rows, columns 1 and 2 are free in both: 2 by 1 fits twice, 2 by 2 once, 2 by 3 never. So `5 3 1` and `2 1 0`.

**Interviewer:** Good. What do you think about the size?

**Me:** The output alone has a million numbers. The number of rectangles on an empty map is about 2.5 · 10^11, so I can't touch every place. I need to count many places at once. The largest count is 10^6, for size 1 by 1, so `int` is fine.

### Given constraints

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ n, m ≤ 1000 | 10^6 squares and 10^6 outputs. I want a fixed amount of work per square and per output. |
| Two kinds of squares | Only "free or not" matters, so heights per column describe everything above a row. |
| All sizes are asked | A maximum is not enough: every place must be counted exactly once. |
| Time limit 1 s | Roughly 10^8 simple operations, as a rough guide. |
| n lines of m numbers | One `StringBuilder` for the output. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Overlapping places count separately | A free run of length L gives L − w + 1 places for width w. |
| Buildings are not turned | h and w have fixed roles; the table need not be symmetric. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| A space after the last number of a line is accepted | My program prints one. If the judge compared line by line, I would trim it. |

### Edge cases I will keep in mind

- One square: `.` gives 1, `*` gives 0.
- One row without trees, `.....`: `5 4 3 2 1`.
- One column without trees, 3 rows: 3, then 2, then 1.
- Only trees: all zeros.
- Equal heights next to each other, a 2 × 2 map without trees: `4 2` and `2 1`. Runs must not be counted twice.

## 4. Think out loud: from first idea to best solution

The ladder: test every size at every place; find the widest building for every corner and height; count whole runs of columns with nearest lower columns from two stack passes; and count them in one pass.

### Approach 1: Test every size at every place (too slow)

This rung makes one test per rectangle of the map, about n² m² / 4. It is too slow for the largest tests, so it has no approach number.

#### What I say out loud

> "For each size I slide the building over the map and test every place. With prefix sums a test takes four look-ups."

#### Intuition

The table `trees[r][c]` holds the number of trees in the first r rows and c columns. The number of trees in any rectangle follows from four entries: the part up to the bottom right corner, minus the part above, minus the part on the left, plus the corner that was subtracted twice. A place is good if the result is 0. See [[a2-prefix-suffix|prefix sums]].

#### Algorithm

1. Fill the table of prefix sums.
2. For every h, w, top row and left column: compute the trees inside, and add 1 to `ways[h][w]` if there are none.

#### Why it is correct

It is correct by inspection: every place of every size is tested once, and the test is exact.

#### Dry run

Example 2. A place is written as (top row, left column).

| Size | Places tested | Good places | Count |
|---|---|---|---|
| 1 × 1 | 6 | all but (1, 3) | 5 |
| 1 × 2 | 4 | (1, 1), (2, 1), (2, 2) | 3 |
| 1 × 3 | 2 | (2, 1) | 1 |
| 2 × 1 | 3 | (1, 1), (1, 2) | 2 |
| 2 × 2 | 2 | (1, 1) | 1 |
| 2 × 3 | 1 | none | 0 |

#### Java code

```java title="Approach 1: every size at every place (too slow for large maps)"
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
        int[][] ways = tryEveryPlace(map, n, m);
        StringBuilder out = new StringBuilder();
        for (int h = 1; h <= n; h++) {
            for (int w = 1; w <= m; w++) out.append(ways[h][w]).append(' ');
            out.append('\n');
        }
        System.out.print(out);
    }

    /** For every size and every place, prefix sums tell whether a tree is inside. */
    static int[][] tryEveryPlace(char[][] map, int n, int m) {
        int[][] trees = new int[n + 1][m + 1];                   // trees[r][c]: in the first r rows, c columns
        for (int r = 0; r < n; r++) {
            for (int c = 0; c < m; c++) {
                trees[r + 1][c + 1] = trees[r][c + 1] + trees[r + 1][c] - trees[r][c]
                        + (map[r][c] == '*' ? 1 : 0);
            }
        }
        int[][] ways = new int[n + 1][m + 1];
        for (int h = 1; h <= n; h++) {
            for (int w = 1; w <= m; w++) {
                for (int top = 0; top + h <= n; top++) {
                    for (int left = 0; left + w <= m; left++) {
                        int inside = trees[top + h][left + w] - trees[top][left + w]
                                - trees[top + h][left] + trees[top][left];
                        if (inside == 0) ways[h][w]++;
                    }
                }
            }
        }
        return ways;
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

**O(n² m²) in every case**, n being the rows and m the columns: n(n + 1)/2 · m(m + 1)/2 tests, about 2.5 · 10^11 at the limit. At a rough 10^8 per second that is over 40 minutes.

#### Space complexity

**O(nm) auxiliary space** for the prefix sums. The answer table has n · m entries as well, but it is the output.

#### The bridge to the next approach

> "If a building of width 5 fits with its bottom right corner somewhere, then widths 4, 3, 2 and 1 fit at that corner too. So for a corner and a number of rows, one number is enough: the widest building. I'd record only that and expand it at the end with one running sum. How do I get the widest quickly? Going up from the corner, each new row can only make it narrower."

### Approach 2: The widest building for every corner and height (close to the time limit)

This rung costs up to n² m / 2 = 5 · 10^8 steps. It finished in 0.5 to 0.7 s on my laptop, which leaves too little room on a slower judge, so it has no approach number.

#### What I say out loud

> "I fix the bottom right corner. For each square I know how many empty squares end there, going left. Walking up from the corner, I keep the smallest of these numbers: that's the widest building with this many rows. I count how often each (rows, widest) pair occurs. In the end, width w is possible wherever the widest is at least w."

#### Intuition

Example 2, with the corner in row 2, column 2:

```text
row 1     .  .  *         empty squares ending in column 2: 2
row 2     .  .  .         empty squares ending in column 2: 2
             ^
             corner       1 row: widest 2      2 rows: widest min(2, 2) = 2
```

#### Algorithm

1. For every square compute `free`, the number of empty squares ending there from the left (0 at a tree).
2. For every corner, walk up. Keep the minimum of `free`. If it is 0, stop. Otherwise add 1 to `ways[rows][minimum]`.
3. For every number of rows, go from the largest width to the smallest and add the count of width w + 1 to that of width w.

#### Why it is correct

- An h × w building with this corner needs w empty squares to the left in each of its h rows. That holds exactly if the minimum of `free` over the rows is at least w.
- So the number of places of size h × w is the number of corners whose widest building with h rows is at least w. Step 3 computes these sums.

#### Dry run

Example 2.

| Corner (row, column) | Rows | Widest |
|---|---|---|
| (1, 1) | 1 | 1 |
| (2, 1) | 1, then 2 | 1, then 1 |
| (1, 2) | 1 | 2 |
| (2, 2) | 1, then 2 | 2, then 2 |
| (1, 3) | tree | |
| (2, 3) | 1, then stop at the tree | 3 |

With one row: widest 1 twice, 2 twice, 3 once. "At least" gives 5, 3, 1. With two rows: widest 1 once, 2 once. That gives 2, 1, 0.

#### Java code

The array is stored by column, `free[c][r]`, so that walking up reads neighbouring memory.

```java title="Approach 2: widest building per corner and height (close to the time limit)"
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
        int[][] ways = walkUpFromCorners(map, n, m);
        StringBuilder out = new StringBuilder();
        for (int h = 1; h <= n; h++) {
            for (int w = 1; w <= m; w++) out.append(ways[h][w]).append(' ');
            out.append('\n');
        }
        System.out.print(out);
    }

    /** For every bottom right corner and every height, finds the widest building. */
    static int[][] walkUpFromCorners(char[][] map, int n, int m) {
        int[][] free = new int[m][n];                            // free[c][r]: free squares ending at (r, c)
        for (int r = 0; r < n; r++) {
            int run = 0;
            for (int c = 0; c < m; c++) {
                run = map[r][c] == '*' ? 0 : run + 1;
                free[c][r] = run;
            }
        }
        int[][] ways = new int[n + 1][m + 2];                    // first: corners whose widest is exactly w
        for (int c = 0; c < m; c++) {
            int[] column = free[c];
            for (int bottom = 0; bottom < n; bottom++) {
                int widest = m;
                for (int top = bottom; top >= 0; top--) {
                    widest = Math.min(widest, column[top]);
                    if (widest == 0) break;                      // a tree: no taller building either
                    ways[bottom - top + 1][widest]++;
                }
            }
        }
        for (int h = 1; h <= n; h++) {
            for (int w = m - 1; w >= 1; w--) ways[h][w] += ways[h][w + 1]; // widest >= w allows width w
        }
        return ways;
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

**O(n² m) in the worst case**, on a map without trees: up to n steps for each of the nm corners, n(n + 1)/2 · m ≈ 5 · 10^8 in total. The whole program took 0.72 s on an empty map and 0.50 s on a map with about one tree in 1000 squares (JDK 26, one Apple M2 Pro laptop). With many trees the walks are short.

#### Space complexity

**O(nm) auxiliary space** for the array `free`.

#### The bridge to the next approach

> "On an open map, neighbouring corners give almost the same information. Let me look at a whole row instead of one corner. For a fixed bottom row and h rows, the usable columns form runs, and a run of length L gives L places for width 1, L − 1 for width 2, and so on. So I only need to count the runs by length. And between h and h + 1 most runs stay the same. A run changes only when its lowest column is used up. So one run is good for a range of heights, and the lowest column of the run tells me the range. Lowest column, walls on both sides: that's the stack from the largest rectangle problem."

### Approach 3: Count runs with nearest lower columns, two stack passes

#### What I say out loud

> "For each bottom row I have bars: the number of empty squares upwards. Each bar, taken as the lowest one, reaches between two walls. That gives a run of columns of some width W. This run is exactly right for the heights above the higher wall and up to the bar itself. So I add one to all those heights for width W. With a difference array that's two updates. After all rows, one sum over the heights, and two running sums over the widths."

#### Intuition

The bars for row 2 of Example 2 are 2 2 1:

```text
height 2   #  #  .        runs at height 2:  columns 1 to 2      width 2
height 1   #  #  #        runs at height 1:  columns 1 to 3      width 3
           2  2  1
```

For every height level, the unbroken runs of bars reaching that level are what we want to count. A run that is limited by its lowest bar t, and whose walls have at most height o, appears at the levels o + 1, …, t. Below that range it joins with a neighbour and becomes a longer run. Above it, it breaks at its lowest bar.

**Two updates instead of many.** Adding 1 to all levels from o + 1 to t: write +1 at level t and −1 at level o. When we later sum from the top level down, the +1 counts from t downwards and the −1 cancels it from o downwards. This is a [[a2-difference-arrays|difference array]].

**From runs to places.** A run of width L has L − w + 1 places for width w ≤ L. Go from wide to narrow. `longer` is the number of runs of width at least w. Each of them gains one place when w drops by one, so `places` grows by `longer`.

#### Algorithm

1. For each row, update the heights: 0 at a tree, otherwise + 1.
2. Left to right with a stack: `left[c]` = nearest column with a **lower** height (−1 if none).
3. Right to left with a stack: `right` = nearest column with a **lower or equal** height (m if none; its height counts as 0).
4. For each column: W = right − left − 1 and o = the larger of the two wall heights. Add 1 to `runs[height][W]` and subtract 1 from `runs[o][W]`.
5. After all rows, for h from n − 1 down to 1: add `runs[h + 1][w]` to `runs[h][w]`.
6. For each h, turn runs into places with the two running sums.

#### Why it is correct

- **Places and runs.** Fix the bottom row and h. A building can stand on columns that all have height at least h. These columns form maximal runs, and a building of width w lies inside exactly one of them. So the sum of L − w + 1 over the runs with L ≥ w counts every place exactly once.
- **Every run is recorded once.** Take a maximal run at level h with lowest height t. All its columns are at least t high, and its two walls are lower than h. Let c be the **last** (rightmost) of its lowest columns. Its nearest lower column on the left is the left wall, because everything between is at least t high. Its nearest lower-or-equal column on the right is the right wall, because no other lowest column follows. So c records the full run, for the levels from o + 1 to t, and these contain h.
- **Equal heights.** Any other lowest column of the run has a lower-or-equal column on its right inside the run, also with height t. So o = t, and +1 and −1 fall on the same entry: nothing is recorded.
- **Trees.** A column of height 0 has o = 0, so its two updates cancel, too.
- Rows are independent, because every building has exactly one bottom row. So all rows can add to the same table.

#### Dry run

Example 2. Wall 0 or 4 means the edge of the map.

| Row | Column | Height | Walls | Width | Higher wall o | Recorded for the levels |
|---|---|---|---|---|---|---|
| 1 | 3 | 0 | 0, 4 | 3 | 0 | none |
| 1 | 2 | 1 | 0, 3 | 2 | 0 | 1 |
| 1 | 1 | 1 | 0, 2 | 1 | 1 | none |
| 2 | 3 | 1 | 0, 4 | 3 | 0 | 1 |
| 2 | 2 | 2 | 0, 3 | 2 | 1 | 2 |
| 2 | 1 | 2 | 0, 2 | 1 | 2 | none |

| Level h | Runs | Places for w = 1, 2, 3 |
|---|---|---|
| 1 | width 2, width 3 | 2 + 3 = 5, 1 + 2 = 3, 0 + 1 = 1 |
| 2 | width 2 | 2, 1, 0 |

#### Java code

```java title="Approach 3: count runs with two stack passes per row"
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
        int[][] ways = countRunsTwoPasses(map, n, m);
        StringBuilder out = new StringBuilder();
        for (int h = 1; h <= n; h++) {
            for (int w = 1; w <= m; w++) out.append(ways[h][w]).append(' ');
            out.append('\n');
        }
        System.out.print(out);
    }

    static int[][] countRunsTwoPasses(char[][] map, int n, int m) {
        int[][] runs = new int[n + 2][m + 2];                    // row 0 collects changes that never matter
        int[] height = new int[m + 1];                           // height[m] = 0: the right edge
        int[] left = new int[m];
        int[] stack = new int[m + 1];
        for (int r = 0; r < n; r++) {
            for (int c = 0; c < m; c++) height[c] = map[r][c] == '*' ? 0 : height[c] + 1;
            int size = 0;
            for (int c = 0; c < m; c++) {                        // nearest lower column on the left, or -1
                while (size > 0 && height[stack[size - 1]] >= height[c]) size--;
                left[c] = size == 0 ? -1 : stack[size - 1];
                stack[size++] = c;
            }
            size = 0;
            for (int c = m - 1; c >= 0; c--) {                   // nearest column not higher on the right, or m
                while (size > 0 && height[stack[size - 1]] > height[c]) size--;
                int right = size == 0 ? m : stack[size - 1];
                stack[size++] = c;
                int outside = Math.max(left[c] < 0 ? 0 : height[left[c]], height[right]);
                int width = right - left[c] - 1;
                runs[height[c]][width]++;                        // a run for heights outside + 1 .. height[c]
                runs[outside][width]--;
            }
        }
        return placesPerSize(runs, n, m);
    }

    /** Turns "runs of exactly this width, per height range" into the number of places per size. */
    static int[][] placesPerSize(int[][] runs, int n, int m) {
        for (int h = n - 1; h >= 1; h--) {
            for (int w = 1; w <= m; w++) runs[h][w] += runs[h + 1][w];
        }
        for (int h = 1; h <= n; h++) {
            int longer = 0;                                      // runs of width >= w
            int places = 0;                                      // sum of (width - w + 1) over those runs
            for (int w = m; w >= 1; w--) {
                longer += runs[h][w];
                places += longer;
                runs[h][w] = places;
            }
        }
        return runs;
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

**O(nm) in the worst case.** Per row there are two stack passes; each column is pushed once and popped at most once in each. The two sums at the end visit every entry of the table once each. That is a handful of steps per square, a few 10^6 at the limit. The whole program took 0.15 s on the empty map, including the output of a million numbers.

#### Space complexity

**O(m) auxiliary space** beyond the map and the answer table: heights, left walls and a stack. The difference array is the answer table itself, with two extra rows and columns.

#### The bridge to the next approach

> "The second pass finds the nearest column on the right that is lower or equal. But in the first pass I pop a column exactly when a column that is lower or equal arrives. So the arriving column is that right wall. I can do the two updates at the moment of the pop, as in the one-pass histogram, and drop the second pass."

### Approach 4: Count runs in one stack pass (recommended)

#### What I say out loud

> "One stack of rising bars per row. When a bar arrives that isn't higher than the top, I pop the top: the arriving bar is its right wall and the entry below is its left wall. The popped bar is a run of that width for all heights above the higher wall. I write plus one at the bar's height and minus one at the wall's height. At the end I sum over the heights and turn runs into places."

#### Intuition

The histogram stack visits every candidate rectangle: one per popped bar. For the largest building we took the maximum over them. Here each pop stands for a whole family of buildings: a block of width W whose number of rows can be anything from o + 1 to t, together with all narrower buildings inside it.

```text
        +-----------+  t        the popped bar's height
        |  counts   |
        |  for W    |
  ------+           +---  o     the higher of the two walls
        |           |
        below o the run is wider, and another pop records it
```

#### Algorithm

1. For each row: update the heights. The extra column m always has height 0.
2. Go through the columns 0 to m with an empty stack. While the top bar is at least as high as the current one: pop it; let `left` be the new top (−1 if none), o the larger of the two wall heights (0 at the edge), and W = c − left − 1. Then `runs[closed][W]` + 1 and `runs[o][W]` − 1. Push the column.
3. Sum over the heights from n − 1 down to 1.
4. For each height, turn runs into places from the widest to the narrowest.

#### Why it is correct

- **Same records as Approach 3.** A bar is popped by the first bar after it that is lower or equal. That is `right` of Approach 3. The entry below it is the nearest strictly lower bar on the left, because all bars at least as high have been popped. So every bar makes the same two updates.
- **So each run is recorded once**, by its last lowest column, for exactly its range of heights. Popped equal bars cancel themselves, because the arriving wall has the same height.
- **Nothing stays open:** the extra column of height 0 pops every bar of height 1 or more, and those of height 0 as well.
- **Row 0 of the table** collects the −1 of runs that reach the ground and the updates of trees. It is never read.

**The 30-second version to say to the interviewer:**

> "Every building has one bottom row, and there it lies in exactly one maximal run of columns that are high enough. So I count maximal runs by height and width. For a fixed row, each run belongs to its lowest column and lives for the heights between the higher wall and that column. The histogram stack gives me both walls at the pop. I record the range with a plus one and a minus one. At the end one running sum over the heights gives the runs, and two running sums over the widths turn them into places. All of it is constant work per square."

#### Dry run

Example 1, row 4. The heights are 4 2 4 3 4 3 0; column 8 is the extra one.

| At column | Popped height | Left wall | Width | Higher wall o | Recorded for the levels |
|---|---|---|---|---|---|
| 2 | 4 | edge | 1 | 2 | 3 to 4 |
| 4 | 4 | column 2 | 1 | 3 | 4 |
| 6 | 4 | column 4 | 1 | 3 | 4 |
| 6 | 3 | column 2 | 3 | 3 | none (equal wall) |
| 7 | 3 | column 2 | 4 | 2 | 3 |
| 7 | 2 | edge | 6 | 0 | 1 to 2 |
| 8 | 0 | edge | 7 | 0 | none (tree) |

After all four rows and the sum over the heights, the runs are:

| Level h | Runs (number × width) | Places for w = 1 to 7 |
|---|---|---|
| 1 | 3 × 1, 1 × 3, 1 × 5, 1 × 6, 1 × 7 | 24 17 13 9 6 3 1 |
| 2 | 5 × 1, 1 × 5, 1 × 6 | 16 9 7 5 3 1 0 |
| 3 | 5 × 1, 1 × 4 | 9 3 2 1 0 0 0 |
| 4 | 3 × 1 | 3 0 0 0 0 0 0 |

Check one entry: size 2 × 4. The run of width 5 gives 2 places and the run of width 6 gives 3. Together 5, as the statement says.

The last step for h = 2, from wide to narrow:

| w | Runs of width w | longer | places |
|---|---|---|---|
| 7 | 0 | 0 | 0 |
| 6 | 1 | 1 | 1 |
| 5 | 1 | 2 | 3 |
| 4 | 0 | 2 | 5 |
| 3 | 0 | 2 | 7 |
| 2 | 0 | 2 | 9 |
| 1 | 5 | 7 | 16 |

#### Java code

```java title="Approach 4: count runs in one stack pass (recommended)"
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
        int[][] ways = countRunsOnePass(map, n, m);
        StringBuilder out = new StringBuilder();
        for (int h = 1; h <= n; h++) {
            for (int w = 1; w <= m; w++) out.append(ways[h][w]).append(' ');
            out.append('\n');
        }
        System.out.print(out);
    }

    static int[][] countRunsOnePass(char[][] map, int n, int m) {
        int[][] runs = new int[n + 2][m + 2];                    // row 0 collects changes that never matter
        int[] height = new int[m + 1];                           // height[m] stays 0 and closes everything
        int[] stack = new int[m + 1];
        for (int r = 0; r < n; r++) {
            int size = 0;
            for (int c = 0; c <= m; c++) {
                if (c < m) height[c] = map[r][c] == '*' ? 0 : height[c] + 1;
                while (size > 0 && height[stack[size - 1]] >= height[c]) {
                    int closed = height[stack[--size]];
                    int left = size == 0 ? -1 : stack[size - 1];
                    int outside = Math.max(left < 0 ? 0 : height[left], height[c]);
                    int width = c - left - 1;
                    runs[closed][width]++;                       // a run for heights outside + 1 .. closed
                    runs[outside][width]--;
                }
                stack[size++] = c;
            }
        }
        return placesPerSize(runs, n, m);
    }

    /** Turns "runs of exactly this width, per height range" into the number of places per size. */
    static int[][] placesPerSize(int[][] runs, int n, int m) {
        for (int h = n - 1; h >= 1; h--) {
            for (int w = 1; w <= m; w++) runs[h][w] += runs[h + 1][w];
        }
        for (int h = 1; h <= n; h++) {
            int longer = 0;                                      // runs of width >= w
            int places = 0;                                      // sum of (width - w + 1) over those runs
            for (int w = m; w >= 1; w--) {
                longer += runs[h][w];
                places += longer;
                runs[h][w] = places;
            }
        }
        return runs;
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

**O(nm) in the worst case.** In each row, m + 1 columns are pushed once and popped at most once, and a pop makes two updates. The final sums touch every table entry once each. So the total is a fixed number of steps per square, below 10^7 at the limit. The whole program took 0.15 s on the empty map and 0.10 s with a few trees; writing a million numbers is a good part of it.

#### Space complexity

**O(m) auxiliary space** beyond the map and the answer table: heights and stack. The table has (n + 2)(m + 2) entries and becomes the output.

## 5. Comparison table

n = rows, m = columns. Nothing is hashed or randomized, so expected and worst case agree. The n · m answer table is the output and is not counted as auxiliary space.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Every size, every place | O(n² m²) | O(n² m²), 2.5 · 10^11 tests | O(nm) |
| 2. Widest per corner and height | O(n² m) | O(n² m), 5 · 10^8 steps | O(nm) |
| 3. Runs, two stack passes | O(nm) | O(nm) | O(m) |
| 4. Runs, one stack pass | O(nm) | O(nm) | O(m) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Every place | Correct by its definition | Only for maps of about 100 × 100 | As the stated baseline |
| 2. Widest per corner | Short, no stack, easy to argue | Close to the limit on open maps | When one side of the map is small, or as a checker |
| 3. Two passes | The rule for equal heights is visible: lower on the left, lower or equal on the right | More code and one more array | When you want to defend the "exactly once" part |
| 4. One pass | Shortest linear version | The rule for equal heights is hidden in the pop | The default answer |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** the one-pass stack with a difference array (Approach 4). If you know Maximum Building I, it is the same loop with two updates in place of the maximum.

**Is it optimal?** Yes, up to constants: the output has n · m numbers, so any program needs at least on the order of nm steps.

**When another one is better:** for a small number of rows, the version per corner and height is simpler and fast enough. It is also a good independent check for the fast version.

**Where to stop:** after Approach 4. What remains is the speed of the output.

## 7. Interview script: code it and test it

### What I say while coding

> "`runs` is n + 2 by m + 2. Row 0 swallows the updates I don't need, so I write no special case for the ground or for trees."

> "The order at a pop: take the closed height, look at the new top for the left wall, then the higher wall, then the width, then the two updates."

> "The extra column has height 0 and closes everything in every row."

> "After the rows: first the sum over the heights, from tall to low. Then per height from wide to narrow: `longer` first, then `places`."

> "All numbers are at most 10^6, so `int` is enough. A million numbers go through one `StringBuilder`."

### Testing out loud

**Example 1:** traced in section 4, prints the table of the statement.

**Example 2:** row 1 records width 2 for level 1. Row 2 records width 2 for level 2 and width 3 for level 1. Prints `5 3 1` and `2 1 0`.

**One square:** `.` records width 1 for level 1 and prints 1. `*` has height 0, both updates fall into row 0, and it prints 0.

**One row, `.....`:** the bars are all 1. The first four pops meet an equal wall and cancel. The last pop, at the extra column, records width 5. Prints `5 4 3 2 1`.

**One column, three empty rows:** heights 1, 2, 3 with width 1. They are recorded for the levels 1; 1 to 2; 1 to 3. So the runs are 3, 2, 1. Prints 3, 2, 1.

**Only trees, 2 × 2:** nothing is recorded outside row 0. Prints zeros.

**No trees, 2 × 2:** row 1 records width 2 for level 1, row 2 records width 2 for the levels 1 to 2. Level 1 has two runs of width 2: `4 2`. Level 2 has one: `2 1`.

**No trees at 1000 × 1000:** the count must be (n − h + 1)(m − w + 1) for every size. The page's tests check the whole table against this formula.

**Official tests:** every program on this page passes the 4 official CSES tests stored with this site. They are 10 × 10; the page's own tests go up to 1000 × 1000.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | All sizes, overlapping places, no turning |
| Slow versions | 7 min | Every place; widest per corner and height |
| Runs | 8 min | One bottom row, one height, L − w + 1 places per run |
| Heights as a range | 7 min | Lowest column, higher wall, two updates |
| Code | 9 min | Stack loop, sum over heights, places |
| Test | 6 min | Example 2 completely, then 2 × 2 without trees |
| Challenges and follow-ups | the rest | Equal heights, order of the sums |

**Where the time should go:** the step from places to runs, and the argument that every run is recorded exactly once.

**If stuck:** fix the bottom row **and** the height. Then the question is about one line of free and blocked columns, which you can solve. After that, ask what changes from one height to the next.

## 9. Interviewer challenges

### About correctness

#### How do you make sure that equal heights are not counted twice?

**What they are testing:** the difference between a maximum and a count.

**How to reason:** take two neighbouring bars of equal height and write down the walls each one sees.

**What I say:** "The left one is popped by the right one, which has the same height. So the higher wall equals the bar's own height, and the plus one and the minus one fall on the same entry. It records nothing. The right one is popped by something truly lower and sees the whole run. So each run is recorded once, by its last lowest column."

**Nuance:** in a two-pass version the two comparisons must differ: strictly lower on one side, lower or equal on the other. With the same strict rule on both sides, both bars record the full run: Example 2 printed `7 4 1` and `4 2 0` (reproduced).

#### Why the higher wall and not the lower one?

**What they are testing:** what limits a run from below.

**How to reason:** lower the level h step by step and watch when the run first grows.

**What I say:** "The run grows as soon as one neighbour joins it. The higher wall joins first, at its own height. From there on down it's a different, wider run, and that one is recorded by another bar."

**Nuance:** using only the left wall printed `9 4 1` and `3 1 0` for Example 2 instead of `5 3 1` and `2 1 0` (reproduced).

### About the counting

#### Explain the two running sums over the widths.

**What they are testing:** whether you can derive the step from runs to places.

**How to reason:** compare the places for width w with those for width w + 1, run by run.

**What I say:** "A run of length L has L − w + 1 places. Going from w + 1 to w, every run with length at least w gains exactly one place. So places(w) = places(w + 1) + the number of runs of length at least w. That number is itself a running sum."

**Nuance:** with only one running sum, you get the number of runs that are long enough, not the places: Example 2 printed `2 2 1` and `1 1 0` (reproduced).

#### Does the order of the two final steps matter?

**What they are testing:** whether you see that both are sums over different directions.

**How to reason:** both steps only add entries with fixed factors, one along the columns of the table, the other along the rows.

**What I say:** "Mathematically no, because both are linear and act on different indices. I do the heights first, because then the table has a meaning in between: the number of runs per height and width. That's easy to print and check."

**Nuance:** what does matter is that each sum runs in the right direction: from tall to low, and from wide to narrow.

## 10. Follow-up questions the interviewer might ask

**"How many buildings fit in total, over all sizes?"**
Add up the table. The sum can reach about 2.5 · 10^11, so use a `long`. There is also a direct way with a running sum on the stack, but it is not needed here.

**"Find the largest building."**
The largest h · w with a positive count. Without the table, take the maximum of height · width over the pops: [[cses-maximum-building-i|Maximum Building I]].

**"Answer many questions: how many places are there for size h × w?"**
Build the table once in O(nm); each question is then one look-up.

**"For a given number P, find the largest area that fits in at least P places."**
Scan the table for entries ≥ P and take the largest h · w. O(nm).

**"New rows arrive at the bottom."**
The stack pass for a new row costs O(m), and it changes only the difference table. The two final sums cost O(nm) and are needed again whenever the full output is asked.

**"Each square has a height, and a building needs level ground."**
Then a rectangle must have equal values everywhere. A height grows only if the square above has the same value, and in a row the stack restarts where the value changes. O(nm).

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Counting only the maximal rectangles.** Every maximal run stands for many smaller buildings; the running sums bring them in.
- **Reusing the histogram code without thinking about ties.** For a maximum, a repeated or too narrow rectangle does no harm. For a count it does.
- **Adding the full range 1 to t for each popped bar.** The levels below the higher wall belong to a wider run.

### Implementation mistakes

> [!MISTAKE] Forgetting the subtraction
> Without the −1 at the higher wall, each bar counts for all heights below it. Example 2 printed `9 4 1` and `3 1 0` instead of `5 3 1` and `2 1 0` (reproduced).

- **Popping equal bars in both passes of Approach 3.** Runs with several lowest columns are then counted several times: the empty 2 × 2 map printed `8 4` and `4 2` instead of `4 2` and `2 1` (reproduced).
- **No closing column.** Bars that reach the right edge are not recorded: Example 2 printed `2 1 0` twice (reproduced).
- **Table too small.** Widths go up to m and heights up to n, and the sums read one entry further. Use n + 2 and m + 2.
- **Printing value by value.** A million small writes to `System.out` are slow; collect them in one `StringBuilder`.

## 12. Pattern recognition

**The pattern:** count by maximal pieces. Find each maximal piece exactly once with a [[a5-monotonic-stack|monotonic stack]], record a whole range of cases with a [[a2-difference-arrays|difference array]], and expand everything at the end with running sums.

**Signals in the problem statement:**

- "For every size", "how many ways", with an output as large as the input.
- A valid object contains many smaller valid ones.
- The same answer changes only at a few borders between cases.

**Related problems in this list:**

- [[cses-maximum-building-i|Maximum Building I]]: the same loop with a maximum instead of a count.
- [[cses-advertisement|Advertisement]]: the stack on a single row of bars.
- [[cses-nearest-smaller-values|Nearest Smaller Values]]: where the walls come from.
- [[cses-forest-queries|Forest Queries]]: the prefix sums of the first rung.

**Takeaway:** to count many overlapping things, find the maximal ones, make sure each is recorded once, and let running sums do the rest.

## 13. 60-second revision card

**Key insight:** for one bottom row and one height, places come from maximal runs of columns. A run belongs to its lowest column and is valid from the higher wall + 1 up to that column's height.

**Invariant:** the stack holds columns with rising heights; each pop records one run of width c − left − 1, or nothing if the arriving bar is equal.

**Complexity:** O(nm) time; O(m) auxiliary space beside the map and the answer table.

**Code skeleton:**

```java title="Maximum Building II, one stack pass per row"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer st = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(st.nextToken()), m = Integer.parseInt(st.nextToken());
        int[][] runs = new int[n + 2][m + 2];
        int[] height = new int[m + 1], stack = new int[m + 1];
        for (int r = 0; r < n; r++) {
            String row = in.readLine();
            int size = 0;
            for (int c = 0; c <= m; c++) {
                if (c < m) height[c] = row.charAt(c) == '*' ? 0 : height[c] + 1;
                while (size > 0 && height[stack[size - 1]] >= height[c]) {
                    int closed = height[stack[--size]], left = size == 0 ? -1 : stack[size - 1];
                    int outside = Math.max(left < 0 ? 0 : height[left], height[c]);
                    runs[closed][c - left - 1]++;
                    runs[outside][c - left - 1]--;
                }
                stack[size++] = c;
            }
        }
        for (int h = n - 1; h >= 1; h--) {
            for (int w = 1; w <= m; w++) runs[h][w] += runs[h + 1][w];
        }
        StringBuilder out = new StringBuilder();
        for (int h = 1; h <= n; h++) {
            for (int w = m, longer = 0, places = 0; w >= 1; w--) {
                longer += runs[h][w];
                places += longer;
                runs[h][w] = places;
            }
            for (int w = 1; w <= m; w++) out.append(runs[h][w]).append(' ');
            out.append('\n');
        }
        System.out.print(out);
    }
}
```

**Main traps:**

- Subtract at the **higher** wall.
- Ties: one side strict, the other not. Popping on `>=` does this by itself.
- Two running sums over the widths, from wide to narrow.
- Extra column of height 0; table of size (n + 2) × (m + 2); one output buffer.

**What to say in one breath:** "For every bottom row I count maximal runs of columns by width and height range with a histogram stack and a difference array, then I sum over the heights and turn a run of length L into L − w + 1 places with running sums, all in constant time per square."
