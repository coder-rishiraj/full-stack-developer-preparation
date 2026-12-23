---
problemId: cses-border-subgrid-count-ii
title: Border Subgrid Count II
source: cses
sourceUrl: https://cses.fi/problemset/task/3418
difficulty: hard
patterns: [counting, matrix, prefix-sums]
relatedLessons: [a2-matrix, a2-prefix-suffix, a2-array-string-traversal, a14-deriving-optimization, a14-brute-force-first]
companies: []
timeToSolve: 35
---

## 1. Problem restatement

You get a square grid with n rows and n columns. Each cell holds one of the first k uppercase letters. A **subgrid** is a rectangle inside the grid. Its **border** consists of its first and last row and its first and last column. For each letter, count the rectangles whose border cells all hold this letter. The cells inside may hold anything.

**Example 1** (the CSES example)

- Input: `5 3`, then the rows `ABBBC`, `ABABC`, `ABBBC`, `ABBBC`, `CCCCC`
- Output: `11`, `38`, `29`, one number per line
- Why: the rows 1 to 3 and the columns 2 to 4 form a ring of B around an A. This ring counts for B. The A inside does not disturb it.

**Example 2** (an extra example)

- Input: `3 2`, then the rows `AAA`, `ABA`, `AAA`
- Output: `21`, `1`
- Why: for A there are the 8 single cells, 12 longer rectangles along the four sides, and the whole grid, which has only A on its border. For B there is only the cell in the middle.

**What the problem statement guarantees**

- 1 ≤ n ≤ 500 and 1 ≤ k ≤ 26.
- The letters are the first k uppercase letters.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. The final program is one of the shortest in this section. It is easy to get nearly right, so plan your tests as well.

**How to practise**

1. Set a timer for 35 minutes and talk out loud.
2. Take only the first and the third row of Example 1 as the top and bottom of a rectangle. Which left and right sides are possible?
3. Say a first solution. How many cells of the border do you look at for all rectangles of a 500 × 500 grid?
4. Write a solution that needs only a few steps for each choice of three of the four sides.
5. Test it with both examples and with a grid of only one letter.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> A border has four sides. Choose the top row and the bottom row first. Which columns can still be a left or a right side?

> [!HINT] Hint 2: the kind of tool you need
> Two things are needed. The two rows must have the same letter all the way from the left to the right side. And the two side columns must be filled with this letter from top to bottom. The first one cuts the two rows into pieces. The second one is a yes or no for each column.

> [!HINT] Hint 3: almost the whole plan
> For fixed rows, go through the columns from left to right. Keep a counter of the filled columns in the current piece. Set it back to 0 when the two rows differ or when the letter changes. A filled column raises the counter, and then the counter says how many rectangles have their right side here. A column that is not filled is skipped, but it does not end the piece.

**Check yourself before revealing the walkthrough**

- [ ] Example 2 gives 21 and 1, not 20 or 24
- [ ] Single cells and rectangles with one row or one column are counted
- [ ] A letter that does not occur gets the line 0
- [ ] A 500 × 500 grid with one letter gives 15687562500
- [ ] I can say why a column with a hole does not end a piece

## 3. Interview script: understand the problem (≈4 min)

**Me:** Only the border has to have one letter. The inside is free?

**Interviewer:** Yes. It can be the same letter or anything else.

**Me:** What's the border of a rectangle with only one or two rows?

**Interviewer:** The first and the last row, the first and the last column. Work it out.

**Me:** With one row, the first and the last row are the same, so all its cells are on the border. With two rows also. So a single cell counts, and a row of equal letters counts too. Let me check it with the A in Example 1. Column 0 has four A in a row: that gives 4 + 3 + 2 + 1 = 10 rectangles. Then there's the A inside the ring. Together 11. That's the expected number.

**Interviewer:** Good. And the B?

**Me:** I'll take two fixed rows, 0 and 2, and look at what's between them.

```text
column       0   1   2   3   4
row 0        A   B   B   B   C      top side
row 1        A   B   A   B   C
row 2        A   B   B   B   C      bottom side

rows equal   A   B---B---B   C      three pieces
filled       yes yes no  yes yes
```

**Me:** The letter B is in the columns 1 to 3 of both rows. As a side I can use column 1 or column 3, but not column 2, because there's an A in it. So the pairs of sides are 1 and 1, 3 and 3, and 1 and 3. The last one is the ring. Three rectangles for B with these two rows.

**Interviewer:** So column 2 can be inside, but not on the side.

**Me:** Exactly. It's part of the top and the bottom row, and there it's fine.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| n ≤ 500 | There are 125,250 pairs of rows. Times 500 columns, that is about 63 million steps. That fits, but there is no room for a second loop over the columns. |
| k ≤ 26 | One counter for each letter. A rectangle has only one possible letter: the one in its corner. So I don't need a pass for each letter. |
| Only the border counts | Smaller rectangles inside a good one may be bad. A size that works doesn't tell me that smaller sizes work. |
| Time limit 1 s | There are up to 15.7 billion rectangles. I have to count them in groups, with `long`. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| The inside is free | I must not reject a rectangle because of an inner cell. |
| Rectangles with one row or one column count | Top and bottom may be the same row, and left and right the same column. |
| k lines are printed | A letter without any rectangle gets a 0. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The rows come as lines without spaces | It is so in the example. |
| The order of the output is A, B, C, … | "For each letter", and the example fits. |

### Edge cases I will keep in mind

- One cell: `A` with k = 1. Or `C` with k = 3, where the first two lines are 0.
- A ring with another letter inside: Example 2.
- Only one letter: each rectangle counts.
- A checkerboard: only single cells count.
- Horizontal stripes and vertical stripes.
- n = 500 with one letter: the largest answer, far above an `int`.

## 4. Think out loud: from first idea to best solution

> "Checking a border costs as many steps as it is long. With stored run lengths, I can check each side in one step. But that's still one check for each rectangle, and there are too many of them. So I need to count many rectangles in one step. If I fix the top, the bottom and the right side, the question is only: how many left sides fit? This number I can carry along while I move the right side."

### Approach 1: Walk along each border (too slow)

#### What I say out loud

> "Four loops for the four sides. I take the letter in the top left corner, walk along the border and compare. At the first other letter I stop."

#### Intuition

It is the definition as a program. The letter doesn't have to be guessed: if the border has only one letter, it is the letter of any corner.

#### Algorithm

1. For each top ≤ bottom and left ≤ right:
2. Compare all cells of the first and the last row between left and right with the corner letter.
3. Compare all cells of the first and the last column between top and bottom.
4. If all are equal, add 1 to the counter of this letter.

#### Why it is correct

Each rectangle is looked at once, and all its border cells are compared with one cell of the border. So they are all equal exactly if no comparison fails.

#### Dry run

Example 1, the rectangles with top 0 and bottom 2. Each comparison of one cell counts as one look. Corners are looked at twice.

| Columns | Looks | Result |
|---|---|---|
| 0..0 | 8 | good for A |
| 0..1, 0..2, 0..3, 0..4 | 3 each | the first row changes from A to B |
| 1..1 | 8 | good for B |
| 1..2 | 8 | the right side has an A in row 1 |
| 1..3 | 12 | good for B: the ring |
| 1..4 | 7 | the first row changes from B to C |
| 2..2 | 5 | the A in row 1 |
| 2..3 | 7 | the A in row 1, now on the left side |
| 2..4 | 5 | the first row changes from B to C |
| 3..3 | 8 | good for B |
| 3..4 | 3 | the first row changes from B to C |
| 4..4 | 8 | good for C |

That is one for A, three for B and one for C. In total there are 225 rectangles and 947 looks. It prints `11`, `38`, `29`.

#### Java code

```java title="Approach 1: walk along each border (only for small n)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer first = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(first.nextToken()), k = Integer.parseInt(first.nextToken());
        char[][] grid = new char[n][];
        for (int r = 0; r < n; r++) grid[r] = in.readLine().trim().toCharArray();

        long[] count = new long[k];
        for (int top = 0; top < n; top++) {
            for (int bottom = top; bottom < n; bottom++) {
                for (int left = 0; left < n; left++) {
                    for (int right = left; right < n; right++) {
                        if (oneLetter(grid, top, bottom, left, right)) count[grid[top][left] - 'A']++;
                    }
                }
            }
        }

        StringBuilder out = new StringBuilder();
        for (long c : count) out.append(c).append('\n');
        System.out.print(out);
    }

    /** Does the border of this rectangle have only one letter? */
    static boolean oneLetter(char[][] grid, int top, int bottom, int left, int right) {
        char letter = grid[top][left];
        for (int c = left; c <= right; c++) {               // the top and the bottom side
            if (grid[top][c] != letter || grid[bottom][c] != letter) return false;
        }
        for (int r = top; r <= bottom; r++) {               // the left and the right side
            if (grid[r][left] != letter || grid[r][right] != letter) return false;
        }
        return true;
    }
}
```

#### Time complexity

**O(n⁵)** in the worst case: (n(n + 1) / 2)² rectangles, and up to 4n looks for each. The worst case is a grid with one letter. For n = 500 that is about 1.05 · 10^13 looks. At a rough 10^8 simple steps per second, it takes more than a day.

#### Space complexity

**O(k)** for the counters, besides the grid.

#### The bridge to the next approach

> "The four rectangles 0..1 to 0..4 all failed at the same place: the A in the first row is followed by a B. I found that out four times. A side is a straight piece of a row or a column. So for each cell I could store once how far its letter goes on, to the right and downwards. Then each side is one comparison."

### Approach 2: Store how far each letter goes on (too slow)

#### What I say out loud

> "For each cell I compute two numbers: how many equal letters there are from here to the right, and how many from here downwards. Now I choose the top left corner. Its left side can go down as far as its run. Its top side can go right as far as its run. The bottom side starts at the bottom left corner, and that has its own run to the right. For the right side, I look at the run downwards from the top right corner."

#### Intuition

A maximal piece of equal neighbours is called a **run**. The run of a cell is one longer than the run of the next cell, if both have the same letter. Otherwise it is 1.

```text
        top left  -- across[top][left] -->  top right
           |                                   |
           |  down[top][left]                  |  down[top][right]
           v                                   v
        bottom left  -- across[bottom][left] -->
```

Four sides, four numbers. All four reach far enough exactly if the border has one letter.

#### Algorithm

1. Fill `across` and `down` from the last cell to the first.
2. For each top left corner, let the bottom row go down only as far as `down[top][left]` allows.
3. The width can be at most the smaller one of `across[top][left]` and `across[bottom][left]`.
4. For each right column within this width: if `down[top][right]` reaches the bottom row, the rectangle is good.

#### Why it is correct

- **Only good rectangles are counted.** The left side is good by the limit in step 2, the top and the bottom side by the limit in step 3, and the right side by the test in step 4. Neighbouring sides share a corner, so all four have the same letter.
- **No good one is missing.** In a good rectangle all four sides are inside runs, so it passes each limit.

#### Dry run

Example 1, top left corner in row 0, column 1. Its letter is B, `down` is 4 and `across` is 3.

| Bottom | `across` at the top | `across` at the bottom | Width | Right columns that pass | Good so far |
|---|---|---|---|---|---|
| 0 | 3 | 3 | 3 | 1, 2, 3 | 3 |
| 1 | 3 | 1 | 1 | 1 | 4 |
| 2 | 3 | 3 | 3 | 1, 3 (`down` of column 2 is 1) | 6 |
| 3 | 3 | 3 | 3 | 1, 3 | 8 |

Over the whole grid there are 80 tests of a right column, instead of 947 looks. It prints `11`, `38`, `29`.

#### Java code

```java title="Approach 2: store how far each letter goes on (only for small n)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer first = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(first.nextToken()), k = Integer.parseInt(first.nextToken());
        char[][] grid = new char[n][];
        for (int r = 0; r < n; r++) grid[r] = in.readLine().trim().toCharArray();

        int[][] across = new int[n][n];                     // equal letters in the row, from this cell to the right
        int[][] down = new int[n][n];                       // equal letters in the column, from this cell downwards
        for (int r = n - 1; r >= 0; r--) {
            for (int c = n - 1; c >= 0; c--) {
                across[r][c] = c + 1 < n && grid[r][c + 1] == grid[r][c] ? across[r][c + 1] + 1 : 1;
                down[r][c] = r + 1 < n && grid[r + 1][c] == grid[r][c] ? down[r + 1][c] + 1 : 1;
            }
        }

        long[] count = new long[k];
        for (int top = 0; top < n; top++) {
            for (int left = 0; left < n; left++) count[grid[top][left] - 'A'] += countFrom(across, down, top, left);
        }

        StringBuilder out = new StringBuilder();
        for (long c : count) out.append(c).append('\n');
        System.out.print(out);
    }

    /** The number of good rectangles with this top left corner. */
    static long countFrom(int[][] across, int[][] down, int top, int left) {
        long good = 0;
        for (int bottom = top; bottom < top + down[top][left]; bottom++) {              // the left side is fine
            int width = Math.min(across[top][left], across[bottom][left]);              // so are both rows
            for (int right = left; right < left + width; right++) {
                if (down[top][right] > bottom - top) good++;                            // and the right side
            }
        }
        return good;
    }
}
```

#### Time complexity

**O(n⁴)** in the worst case. For n = 500 with one letter, each of the 15,687,562,500 rectangles gets its own test.

On mixed grids it is very fast, because the runs are short. I counted the tests of the right column for n = 500:

| Grid | Tests |
|---|---|
| 2 random letters | 829,959 |
| 1 % random letters, the rest A | 1,000,240,733 |
| left half A, right half B | 7,859,437,500 |

#### Space complexity

**O(n²)** for the two tables of runs, about 2 MB for n = 500.

#### The bridge to the next approach

> "The costly part is the loop over the right columns, for each left column. Let me fix the two rows and look at the table I drew. In the piece with the letter B, the columns 1 and 3 are filled. Any two of them can be the left and the right side, or one column can be both. So I don't have to try the pairs. When I come to a filled column as the right side, I only need to know how many filled columns there were in this piece so far."

### Approach 3: Fix two rows and count filled columns (recommended)

#### What I say out loud

> "I fix the top row and let the bottom row move down. For each column I remember whether it's still filled with one letter between the two rows. Then I walk from left to right. A piece goes on as long as both rows have the same letter as in the column before. In a piece, `open` counts the filled columns. At each filled column I raise `open`, and add it to the answer of this letter."

#### Intuition

`open` is the number of possible left sides for the current column. The column itself is one of them, because a rectangle may have only one column.

```text
rows 0 and 2 of Example 1

column     0     1     2     3     4
rows       A     B --- B --- B     C
filled     yes   yes   no    yes   yes
open       1     1     1     2     1
added      A+1   B+1   -     B+2   C+1
```

Notice column 2. It isn't filled, so nothing is added there. But `open` keeps its value, because the two rows go on with B. That is how the ring from column 1 to column 3 is found.

Three things can happen at a column, and they must be kept apart:

```mermaid title="The decisions for one column c, with top and bottom fixed"
flowchart TD
    A{"same letter in both rows?"} -->|no| B["column is not filled, open = 0"]
    A -->|yes| C{"other letter than in column c - 1?"}
    C -->|yes| D["new piece: open = 0"]
    C -->|no| E["same piece: keep open"]
    D --> F{"column filled from top to bottom?"}
    E --> F
    F -->|yes| G["raise open, add it to this letter"]
    F -->|no| H["add nothing"]
```

I don't need the tables with the runs any more. If the bottom row moves down by one, a filled column stays filled exactly if its new cell has the letter of the top row.

#### Algorithm

1. For each top row, mark all columns as filled.
2. For each bottom row from top to n − 1, set `open = 0` and go through the columns c:
3. If the two rows have different letters in column c, mark the column as not filled, set `open = 0`, and go on with the next column.
4. If c > 0 and the top row has another letter in column c − 1, set `open = 0`.
5. If the column is filled, raise `open` by 1 and add it to the counter of the letter.

#### Why it is correct

**Invariant:** after column c, `open` is the number of filled columns j ≤ c such that both rows have the same letter in all columns from j to c.

- If the two rows differ in column c, no such j exists. `open` is 0.
- If the letter is another one than in column c − 1, only j = c is possible.
- Why is it enough to compare the top row with column c − 1? If the bottom row had another letter in column c − 1 than the top row, `open` was already set to 0 there.
- Otherwise all earlier j stay possible, and c itself is a new one if it is filled.

Take a filled column c as the right side. A column j is a good left side exactly if it is filled, j ≤ c, and both rows have one letter from j to c. This is the number `open`. Each good rectangle has one top, one bottom and one right side, so it is counted once.

**The 20-second version to say to the interviewer:**

> "For a fixed top and bottom row, a border needs two things: both rows have one letter between the sides, and both side columns are filled with it. I walk over the columns. I keep the number of filled columns in the current piece of equal letters. At each filled column, this number tells me how many rectangles end here. That's one step for each pair of rows and each column."

#### Dry run

Example 1 with the top row 0. "+2" means that `open` became 2 and was added.

| Bottom | Column 0 | Column 1 | Column 2 | Column 3 | Column 4 |
|---|---|---|---|---|---|
| 0 | A +1 | B +1 | B +2 | B +3 | C +1 |
| 1 | A +1 | B +1 | rows differ, not filled from now on | B +1 | C +1 |
| 2 | A +1 | B +1 | rows equal, but not filled | B +2 | C +1 |
| 3 | A +1 | B +1 | rows equal, but not filled | B +2 | C +1 |
| 4 | rows differ | rows differ | rows differ | rows differ | C +1 |

Compare the rows for bottom 1 and bottom 2. With bottom 1, column 2 ends the piece, since the bottom row has an A there. With bottom 2, the same column only is no side.

With this top row, A gets 4, B gets 6 + 2 + 3 + 3 = 14, and C gets 5. After all 75 steps, the program prints `11`, `38`, `29`.

#### Java code

```java title="Approach 3: fix two rows and count filled columns (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.Arrays;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer first = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(first.nextToken()), k = Integer.parseInt(first.nextToken());
        char[][] grid = new char[n][];
        for (int r = 0; r < n; r++) grid[r] = in.readLine().trim().toCharArray();

        long[] count = new long[k];
        for (int top = 0; top < n; top++) {
            boolean[] full = new boolean[n];                // full[c]: column c has one letter in rows top..bottom
            Arrays.fill(full, true);
            for (int bottom = top; bottom < n; bottom++) {
                int open = 0;                               // full columns in the current piece, up to column c
                for (int c = 0; c < n; c++) {
                    char letter = grid[top][c];
                    if (grid[bottom][c] != letter) {        // the two rows differ: the piece ends here
                        full[c] = false;
                        open = 0;
                        continue;
                    }
                    if (c > 0 && grid[top][c - 1] != letter) open = 0;      // another letter: a new piece
                    if (full[c]) count[letter - 'A'] += ++open;             // c is the right side
                }
            }
        }

        StringBuilder out = new StringBuilder();
        for (long c : count) out.append(c).append('\n');
        System.out.print(out);
    }
}
```

#### Time complexity

**O(n³ + k).** There are n(n + 1) / 2 pairs of rows, and each pair costs n steps. For n = 500 that is 62,625,000 steps on every grid, with a few comparisons in each. At a rough 10^8 simple steps per second, this fits into the limit.

#### Space complexity

**O(n + k)** besides the grid: one yes-or-no value for each column, and the counters.

#### The bridge to the alternative

> "The bound is fine. But on a mixed grid, most columns stop being filled after a few rows, and I still walk over them. I only do that to see whether the rows are equal there. With the runs from Approach 2, I could see that in one comparison, and then I could skip these columns."

### Alternative: Keep a list of the filled columns

#### What I say out loud

> "I keep only the columns that are still filled, in a list. If the bottom row moves down, some of them drop out. For two neighbours in the list, I check whether they are in the same piece. For that I store for each cell where its run in the row begins."

#### Intuition

Let `start[r][c]` be the first column of the run that contains the cell (r, c). A column c is connected to an earlier column `last` in both rows, if both runs begin at `last` or before.

```text
Example 1, top 0

bottom 0:   list 0 1 2 3 4
bottom 1:   list 0 1 3 4        column 2 dropped out
bottom 2:   list 0 1 3 4        start of (0, 3) and (2, 3) is 1:
                                connected to column 1
bottom 4:   list 4              0, 1 and 3 dropped out
```

#### Algorithm

1. Fill `start` row by row.
2. For each top row, begin with a list of all columns.
3. For each bottom row, until the list is empty: go through the list and drop the columns whose new cell has another letter than the top row.
4. For each column c that stays: if one of its two runs begins after the column before it in the list, set `open = 0`. Then raise `open` and add it to the counter.

#### Why it is correct

Only filled columns can be sides, and a dropped column can never become filled again for this top row. `open` has the same meaning as in Approach 3. If c is connected to `last` in both rows, then all left sides that were good for `last` are good for c. If it isn't, a different letter is between them in one of the rows, so none of them is.

#### Dry run

Example 1, top row 0.

| Bottom | List before | Dropped | Added |
|---|---|---|---|
| 0 | 0 1 2 3 4 | none | A 1, B 1 + 2 + 3, C 1 |
| 1 | 0 1 2 3 4 | 2 | A 1, B 1 + 1, C 1 |
| 2 | 0 1 3 4 | none | A 1, B 1 + 2, C 1 |
| 3 | 0 1 3 4 | none | A 1, B 1 + 2, C 1 |
| 4 | 0 1 3 4 | 0, 1, 3 | C 1 |

At bottom 1, column 3 is not connected to column 1: in row 1 its run begins at column 3. The numbers are the same as before. In total there are 70 steps instead of 75, and it prints `11`, `38`, `29`.

#### Java code

```java title="Alternative: keep a list of the filled columns"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer first = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(first.nextToken()), k = Integer.parseInt(first.nextToken());
        char[][] grid = new char[n][];
        for (int r = 0; r < n; r++) grid[r] = in.readLine().trim().toCharArray();

        int[][] start = new int[n][n];                      // the column where the run of equal letters in the row begins
        for (int r = 0; r < n; r++) {
            for (int c = 1; c < n; c++) start[r][c] = grid[r][c] == grid[r][c - 1] ? start[r][c - 1] : c;
        }

        long[] count = new long[k];
        int[] columns = new int[n];                         // the columns that are full, from left to right
        for (int top = 0; top < n; top++) {
            int size = n;
            for (int c = 0; c < n; c++) columns[c] = c;
            for (int bottom = top; bottom < n && size > 0; bottom++) {
                int kept = 0, open = 0, last = -1;          // last = the full column before this one
                for (int i = 0; i < size; i++) {
                    int c = columns[i];
                    char letter = grid[top][c];
                    if (grid[bottom][c] != letter) continue;                // not full any more: drop it
                    columns[kept++] = c;
                    if (Math.max(start[top][c], start[bottom][c]) > last) open = 0;     // no connection to last
                    count[letter - 'A'] += ++open;
                    last = c;
                }
                size = kept;
            }
        }

        StringBuilder out = new StringBuilder();
        for (long c : count) out.append(c).append('\n');
        System.out.print(out);
    }
}
```

#### Time complexity

**O(n³)** in the worst case, for example with one letter, since no column ever drops out. More exactly, the number of steps is about n² plus the sum of the lengths of all runs downwards. For n = 500 I counted 748,253 steps with two random letters and 509,412 with 26, instead of 62,625,000.

#### Space complexity

**O(n²)** for `start`, about 1 MB, and O(n) for the list.

## 5. Comparison table

n = the size of the grid, k = the number of letters. No approach depends on chance. The grid itself is not counted.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Walk along each border | O(n⁴) if most borders fail early | O(n⁵) | O(k) |
| 2. Store how far letters go on | about O(n²) if the runs stay short | O(n⁴) | O(n² + k) |
| 3. Count filled columns | O(n³ + k) | O(n³ + k) | O(n + k) |
| Alternative: list of filled columns | about O(n²) if the runs stay short | O(n³) | O(n² + k) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Walk along each border | The definition as a program | More than a day for one letter and n = 500 | As a reference for tests |
| 2. Store how far letters go on | Any single border can be checked in O(1) | 15.7 billion tests with one letter | If single rectangles are asked for, or if they have to be listed |
| 3. Count filled columns | Short, little memory, the same time for each grid | 63 million steps also on easy grids | The answer in an interview |
| Alternative: list of filled columns | About a hundred times fewer steps on mixed grids | One more table, and one more condition to explain | Many grids with short runs |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. Draw two rows with a hole in one column between them, and explain the two conditions with this picture. The code has only two tests and one counter.

**Is it optimal?** I don't know a faster method for the worst case, and the limit n ≤ 500 suggests that n³ is expected. As a lower bound I can only argue for Ω(n²): in the worst case a correct program must look at essentially every cell, since each cell alone is a rectangle that counts for its letter.

**When another one is better in practice:** the alternative, if the grids are mixed. It never needs more than about the steps of Approach 3.

**Where to stop:** after Approach 3. Mention the list of filled columns in one sentence.

## 7. Interview script: code it and test it

### What I say while coding

> "`full` starts with all columns, once for each top row. With top equal to bottom, each column is one cell high, so it's filled."

> "The bottom row starts at `top`, not one below. Rectangles with one row count."

> "First test: do the two rows differ here? Then this column can't be in any border with these two rows. It ends the piece and is not filled any more."

> "Second test: another letter than in the column before? I only look at the top row. If the bottom row was different there, `open` is 0 already."

> "Then `full[c]`: raise `open` first and add it afterwards, so that the column can be its own left side."

> "There's no `else` for a column that isn't filled. `open` has to stay."

> "The counters are `long`: 15.7 billion for one letter."

### Testing out loud

**A normal case, Example 1:** the table for the top row 0 gives 4, 14 and 5. The other top rows add 7 for A, 24 for B and 24 for C. It prints `11`, `38`, `29`. Correct.

**One cell, `A`:** `open` becomes 1. It prints `1`. **`C` with k = 3:** it prints `0`, `0`, `1`. Correct.

**A ring, Example 2:** with the rows 0 and 2, column 0 adds 1. Column 1 has equal rows, but it isn't filled, so `open` stays 1. Column 2 adds 2: itself, and the whole ring. All pairs of rows together give 6 + 2 + 3 + 2 + 2 + 6 = 21 for A, and 1 for B. Correct.

**One letter, n = 3:** each of the 6 pairs of rows adds 1 + 2 + 3 = 6. It prints `36`, which is 6 · 6. Correct.

**A checkerboard, n = 4:** neighbouring rows differ in every column. The rows 0 and 2 are equal, but no column is filled, and each letter differs from the one before. So only single cells count: `8`, `8`. Correct.

**Horizontal stripes `AAA`, `BBB`, `CCC`:** each row alone adds 6, and two different rows never fit. **Vertical stripes, three rows `ABC`:** each of the 6 pairs of rows adds 1 for each letter. Both print `6`, `6`, `6`. Correct.

**The largest answer, n = 500 with one letter:** it prints `15687562500`, which is 125,250 · 125,250. Correct.

**Official tests:** the site stores one CSES test for this problem, a grid with n = 10 and k = 2. All approaches pass it with `1278` and `10`. It is small, so my own tests also compare several hundred small random grids with a brute force that counts letters with prefix sums, and grids with n = 500 with formulas.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 4 min | The inside is free, one row or column counts |
| By hand | 5 min | Two rows, pieces and filled columns |
| First ideas | 6 min | Walking along borders, runs, the number of rectangles |
| Count left sides | 8 min | `open`, the column with a hole, the invariant |
| Code | 6 min | Two tests and one counter |
| Test | 5 min | The ring, one letter, a checkerboard |
| Challenges and follow-ups | 8 min | The hole, the bound, squares |
| Reserve | 3 min | |

**Where the time should go:** into the difference between "the piece ends" and "this column can't be a side". Most wrong versions mix them up.

**If you get stuck:**

1. Write two rows on paper, with a few rows between them. Mark the filled columns. Then list all pairs of sides.
2. If you can't get rid of the last loop, fix three sides and ask how many choices the fourth one has.
3. If the numbers are wrong, use the ring of Example 2. It has one rectangle that depends on the hole.

## 9. Interviewer challenges

### About the condition

#### Column 2 contains an A. Why don't you set `open` to 0 there?

**What they are testing:** whether you separate the rows from the sides.

**How to reason:** which cells of column 2 are on the border of the ring from column 1 to column 3?

**What I say:** "Only its first and its last cell, and both are B. The A is inside, and the inside is free. So column 2 can't be a side, but a rectangle can go over it. If I set `open` to 0 at every column that isn't filled, I lose the rings: Example 1 gives 36 for B instead of 38."

**Nuance:** if the inside had to be filled too, setting it to 0 would be right. That is [[cses-filled-subgrid-count-ii|Filled Subgrid Count II]], and there a stack is even faster.

#### You compare only the top row with the column before. What about the bottom row?

**What they are testing:** whether you know what your variables already contain.

**How to reason:** suppose the bottom row changes its letter between column c − 1 and column c, but the top row doesn't.

**What I say:** "Then the two rows can't be equal in both columns. Either they differ in column c: then the first test sets `open` to 0. Or they differed in column c − 1, and then `open` was set to 0 there. In both cases nothing old is left. So one comparison is enough."

**Nuance:** a second comparison for the bottom row wouldn't be wrong, only superfluous. The comparison for the top row is needed: without it, Example 1 gives 13, 61 and 58.

### About the cost

#### Why do you fix two rows, and not two opposite corners?

**What they are testing:** whether you can compare ways to split four choices.

**How to reason:** each way fixes two of the four sides. What is left to count, and can it be counted together?

**What I say:** "With two corners fixed, everything is fixed. I'd have n⁴ pairs of corners and check each one. With two rows fixed, the two columns are left, and any two filled columns in a piece fit together. I count such pairs with one counter while I walk. So the fourth side costs nothing."

**Nuance:** for squares, corners are the better choice, because the two sides of a square depend on each other. [[cses-border-subgrid-count-i|Border Subgrid Count I]] uses pairs of corners on a diagonal, and n goes up to 3000 there.

## 10. Follow-up questions the interviewer might ask

**"Count only squares."**
Then the second side is not free any more. For a fixed top and bottom row, the distance between the two columns is known: check the column at this distance. That is O(n³) time again. For n = 3000 it needs another idea, see [[cses-border-subgrid-count-i|Border Subgrid Count I]].

**"Count only borders with at least two rows and two columns."**
Start the bottom row at top + 1, and add `open` before it is raised. The column itself is then not a left side. O(n³) time, O(n) space.

**"Find the good rectangle with the largest area."**
For each piece, remember its first filled column instead of the number of them. At each filled column, the widest rectangle goes back to that one. O(n³) time, O(n) space.

**"The grid has h rows and w columns."**
Take the pairs from the shorter side. If h is larger than w, turn the grid by swapping rows and columns. O(min(h, w)² · max(h, w)) time, and O(max(h, w)) space besides the grid.

**"Only the four corners must be equal, not the whole border."**
Then the pieces and the filled columns don't matter. For each pair of rows, count for each letter the columns in which both rows have it. If there are c such columns, there are c(c − 1) / 2 rectangles with two different rows and columns. O(n³ + n² · k) time. With only two colours, [[cses-corner-subgrid-count|Corner Subgrid Count]] does this for n = 3000 with bit sets.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Requiring the inside to be filled.** Setting `open` to 0 at a column with a hole gives 20 instead of 21 for Example 2, and 11, 36, 29 for Example 1 (verified).
- **Forgetting rectangles with one row or one column.** If the bottom row starts at top + 1, Example 1 gives 6, 18, 10 (verified).
- **Counting 1 at each filled column.** Then only one left side is counted for each right side: 11, 24, 19 (verified).
- **Making one pass for each letter.** It is right, but up to 26 times slower. A piece already has only one letter.

### Implementation mistakes

> [!MISTAKE] Forgetting to end the piece when the letter changes
> If both rows change from A to B at the same column, they are still equal to each other. Without the comparison with column c − 1, Example 1 gives 13, 61, 58 (verified).

- **Not setting `open` to 0 when the rows differ.** Example 1 gives 39 for B instead of 38 (verified).
- **Raising `open` at a column that is not filled.** It gives 40 for B (verified).
- **Marking the columns as filled only once.** `full` has to start again for each top row. Otherwise Example 1 gives 4, 14, 15 (verified).
- **Counters of type `int`.** With one letter, n = 303 is still right. For n = 304 the program prints −2145717696 instead of 2149249600 (verified).

## 12. Pattern recognition

**The pattern:** fix two parallel sides, and walk along the other direction with a counter of the partners so far. Pairs are counted while walking, and never listed. The lesson [[a2-matrix|Matrix]] has more ways to walk through a grid.

**Signals in the problem statement:**

- Rectangles, and n around 500: one factor n for each of three sides.
- A condition that splits into one for the rows and one for each column alone.
- "Count" and not "list": the number of good partners is enough.

**Related problems in this list:**

- [[cses-border-subgrid-count-i|Border Subgrid Count I]]: squares only, and a larger grid.
- [[cses-filled-subgrid-count-ii|Filled Subgrid Count II]]: the inside has to be filled too.
- [[cses-all-letter-subgrid-count-ii|All Letter Subgrid Count II]]: also fixes two rows, and then moves a window over the columns.
- [[cses-corner-subgrid-count|Corner Subgrid Count]]: pairs of rows, where only the corners matter.
- [[cses-forest-queries|Forest Queries]]: prefix sums in two dimensions, another way to check a border.

**Takeaway:** if you need pairs with a condition, walk from left to right and carry the number of possible partners.

## 13. 60-second revision card

**Key insight:** for a fixed top and bottom row, a border is a pair of filled columns in one piece where both rows have the same letter.

**Invariant:** `open` is the number of filled columns in the current piece, up to the current column.

**Complexity:** O(n³) time, 62,625,000 steps for n = 500. O(n + k) space besides the grid.

**Code skeleton:**

```java title="Border Subgrid Count II with one counter"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer first = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(first.nextToken()), k = Integer.parseInt(first.nextToken());
        char[][] grid = new char[n][];
        for (int r = 0; r < n; r++) grid[r] = in.readLine().trim().toCharArray();
        long[] count = new long[k];
        for (int top = 0; top < n; top++) {
            boolean[] broken = new boolean[n];
            for (int bottom = top; bottom < n; bottom++) {
                for (int c = 0, open = 0; c < n; c++) {
                    if (grid[bottom][c] != grid[top][c]) broken[c] = true;
                    if (grid[bottom][c] != grid[top][c] || c > 0 && grid[top][c - 1] != grid[top][c]) open = 0;
                    if (!broken[c]) count[grid[top][c] - 'A'] += ++open;
                }
            }
        }
        for (long c : count) System.out.println(c);
    }
}
```

**Main traps:**

- A column with a hole is no side, but it doesn't end the piece.
- End the piece if the rows differ, and also if the letter changes.
- Top and bottom may be the same row.
- `long` counters.

**What to say in one breath:** "I fix the top and the bottom row and walk over the columns. As long as both rows keep the same letter, I'm in one piece. In a piece I count the columns that are filled from top to bottom. Each filled column is a right side, and the counter tells me how many left sides fit. That's n cubed, 63 million steps, with one flag for each column."
