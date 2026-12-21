---
problemId: nc-spiral-matrix
title: Spiral Matrix
source: neetcode
sourceUrl: https://leetcode.com/problems/spiral-matrix/
difficulty: medium
patterns: [math-geometry]
relatedLessons: [a2-matrix, a2-array-string-traversal, a14-edge-cases, a14-manual-testing, a14-deriving-optimization]
companies: []
timeToSolve: 20
---

## 1. Problem restatement

You get a rectangular grid of integers with m rows and n columns. Return a list of all its elements in **spiral order**: start at the top-left cell, go right along the first row, down the last column, left along the last row, up the first column, and keep turning inward until every element has been listed once.

**Example 1**

- Input: `matrix = [[1, 2, 3], [4, 5, 6], [7, 8, 9]]`
- Output: `[1, 2, 3, 6, 9, 8, 7, 4, 5]`
- Why: right along `1 2 3`, down through `6 9`, left through `8 7`, up to `4`, then right to `5`.

**Example 2**

- Input: `matrix = [[1, 2, 3, 4], [5, 6, 7, 8], [9, 10, 11, 12]]`
- Output: `[1, 2, 3, 4, 8, 12, 11, 10, 9, 5, 6, 7]`
- Why: once around the outside gives `1 2 3 4 8 12 11 10 9 5`. What is left inside is the short row `6 7`, read left to right.

**What the problem statement guarantees**

- m is `matrix.length` and n is `matrix[i].length`: every row has the same length.
- 1 ≤ m, n ≤ 10.
- −100 ≤ `matrix[i][j]` ≤ 100.

## 2. Practice first: try it before reading on

If you have not solved this problem yourself yet, stop here. Drawing the path takes seconds; writing code that never repeats or skips a cell is the real exercise. Everything below this section stays hidden until you ask for it.

**How to practise**

1. Set a timer for 20 minutes and talk out loud.
2. Draw a 3 × 4 grid and trace the path with a pencil. Mark every place where you turn, and say what told you to turn.
3. Write any correct solution first, even one that uses extra memory.
4. Then look for a version whose only growing memory is the output list.
5. Trace your code on `[[1, 2, 3]]`, on `[[1], [2], [3]]` and on Example 2. Do this before you call it finished.

Open a hint only after two minutes without progress. After each hint, close it and try again before opening the next one.

> [!HINT] Hint 1: a small nudge
> After you have read the whole first row, you will never need it again. What shape are the cells you still have to read?

> [!HINT] Hint 2: the kind of tool you need
> The unread cells always form a rectangle. A rectangle inside a grid can be described by four numbers. How does each straight walk change one of them?

> [!HINT] Hint 3: almost the whole plan
> Keep `top`, `bottom`, `left` and `right`. Walk the top row and increase `top`, walk the right column and decrease `right`, walk the bottom row and decrease `bottom`, walk the left column and increase `left`. Before the third and fourth walks, ask whether there is still a row, or a column, left to walk.

**Check yourself before revealing the walkthrough**

- [ ] My output always has exactly m · n elements
- [ ] My code returns `[1, 2, 3]` for both `[[1, 2, 3]]` and `[[1], [2], [3]]`
- [ ] My code returns `[1, 2, 3, 4, 8, 12, 11, 10, 9, 5, 6, 7]` for Example 2
- [ ] I can state what is true about the unread cells before every round
- [ ] I can give the time and the extra space, and say whether the output list is counted

## 3. Interview script: understand the problem (≈2 min)

**Me:** Let me say it back. I start in the top-left corner facing right, walk clockwise around the outside, and keep spiralling inward until I've listed everything. I return the values, not the positions.

**Interviewer:** Right.

**Me:** Is the matrix always square?

**Interviewer:** No, any m by n, each between 1 and 10.

**Me:** So a single row or a single column is possible, and it's never empty. That matters, because the inside of a non-square matrix can shrink to a single row or column too. Let me draw the 3 by 4 one.

```text
 1 →  2 →  3 →  4
                ↓
 5 →  6 →  7    8
 ↑              ↓
 9 ← 10 ← 11 ← 12
```

**Me:** Outside first: 1 2 3 4, then 8 12, then 11 10 9, then 5. Now the inside is `6 7`, one row. I read it left to right and stop. There's no "way back" along that row, because its cells are already read. I'll keep that case in mind when I test.

**Interviewer:** Good.

**Me:** May I modify the matrix, for example to mark cells I've visited?

**Interviewer:** I'd prefer that you leave it unchanged.

**Me:** And the output list has to hold all m · n values, so when I talk about extra space I'll leave the output out of it.

**Interviewer:** Fine.

### Given constraints

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ m, n ≤ 10 | At most 100 cells, so every approach below is fast enough. The work is in correctness, not speed. m ≥ 1 and n ≥ 1 make `matrix[0].length` safe. |
| m and n are independent | Single rows, single columns and non-square shapes are valid. They leave a one-row or one-column remainder in the middle. |
| −100 ≤ `matrix[i][j]` ≤ 100 | Values are only copied, so nothing can overflow. Values can repeat, so I cannot use a value to tell whether a cell was visited. |
| Every row has length n | One `right` boundary is valid for all rows. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| The matrix should stay unchanged | Marking visited cells inside the matrix is out. A visited record needs its own memory. |
| The output list is not counted as extra space | I report auxiliary space, and O(1) becomes a meaningful target. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| "Spiral order" means clockwise from the top-left, first move to the right | The statement shows it only through its examples. |

### Edge cases I will keep in mind

- One cell: `[[7]]`.
- One row: `[[1, 2, 3]]`. There must be no walk back to the left.
- One column: `[[1], [2], [3]]`. There must be no walk back up.
- A wide matrix whose middle is one row: Example 2.
- A tall matrix whose middle is one column: `[[1, 2, 3], [4, 5, 6], [7, 8, 9], [10, 11, 12]]`.
- An even square, where the middle is empty: `[[1, 2], [3, 4]]`.

## 4. Think out loud: from first idea to best solution

> "Every correct answer reads each cell once, so I can't do fewer than m · n steps. The question is how to know when to turn. I'll use m for rows and n for columns throughout."

### Approach 1: Peel the top row, then rotate what is left

#### What I say out loud

> "The easiest part of a spiral is its first run: the top row. So I take the top row off. If I then turn the rest of the matrix a quarter turn counter-clockwise, the right column becomes the new top row, already in the order I need. So I repeat the same step until nothing is left."

#### Intuition

Turning your head at every corner is awkward. Keep looking the same way and turn the paper instead. After the top row is removed, the next run goes **down** the last column. A counter-clockwise quarter turn places that column on top, read left to right.

```text
take 1 2 3 4       remaining         after a counter-clockwise turn
 1  2  3  4                              8 12    ← the next run is the top row again
 5  6  7  8        5  6  7  8            7 11
 9 10 11 12        9 10 11 12            6 10
                                         5  9
```

#### Algorithm

1. While the grid has at least one row:
   1. Append its first row to the output.
   2. Build a new grid from the other rows, rotated counter-clockwise: the cell in row r, column c of the remaining rows goes to row `cols − 1 − c`, column r.
2. Return the output.

#### Why it is correct

The claim is: **the spiral of a grid is its top row followed by the spiral of the remainder, seen after a counter-clockwise quarter turn.** After the top row, the walker stands at the right end and heads down the last column. The rotation sends the last column to the top row, with its upper cell on the left, so "down the last column" becomes "right along the top row". A rotation keeps the clockwise direction of a path, so all later turns match too. Each step removes one row and rotation only moves cells, so every cell is output exactly once. When only one row remains, nothing is left to rotate and the loop ends.

#### Dry run

`matrix = [[1, 2, 3, 4], [5, 6, 7, 8], [9, 10, 11, 12]]`

| Round | Grid at the start | Row taken | Grid after removing it and rotating |
|---|---|---|---|
| 1 | `[[1, 2, 3, 4], [5, 6, 7, 8], [9, 10, 11, 12]]` | 1 2 3 4 | `[[8, 12], [7, 11], [6, 10], [5, 9]]` |
| 2 | `[[8, 12], [7, 11], [6, 10], [5, 9]]` | 8 12 | `[[11, 10, 9], [7, 6, 5]]` |
| 3 | `[[11, 10, 9], [7, 6, 5]]` | 11 10 9 | `[[5], [6], [7]]` |
| 4 | `[[5], [6], [7]]` | 5 | `[[6, 7]]` |
| 5 | `[[6, 7]]` | 6 7 | `[]`, stop |

The rows taken, in order, are the answer. The one-row middle needed no special care.

#### Java code

```java title="Approach 1: peel the top row, rotate the rest"
import java.util.ArrayList;
import java.util.List;

class Solution {
    public List<Integer> spiralOrder(int[][] matrix) {
        List<Integer> out = new ArrayList<>();
        int[][] grid = matrix;               // never written to, so the input is safe
        while (grid.length > 0) {
            for (int value : grid[0]) {
                out.add(value);
            }
            grid = withoutTopRowRotated(grid);
        }
        return out;
    }

    /** Drops row 0 and turns the remaining rows a quarter turn counter-clockwise. */
    private int[][] withoutTopRowRotated(int[][] grid) {
        int rows = grid.length - 1;
        if (rows == 0) {
            return new int[0][];             // nothing left; ends the loop
        }
        int cols = grid[0].length;
        int[][] turned = new int[cols][rows];
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < cols; c++) {
                turned[cols - 1 - c][r] = grid[r + 1][c];
            }
        }
        return turned;
    }
}
```

#### Time complexity

**O(m · n · min(m, n)).** Each round outputs one straight run and copies every remaining cell. There are at most 2 · min(m, n) runs, because a full turn of the spiral has four runs and uses up two rows and two columns. Each round copies fewer than m · n cells. For the largest input, 10 × 10, the copies add up to 90 + 81 + 72 + 64 + … + 1 = 615 cells, so it is fast here in spite of the extra factor.

#### Space complexity

**O(m · n) auxiliary**: the rotated copy. At most two grids are referenced at the same time, and older ones can be garbage collected.

#### The bridge to the next approach

> "The bottleneck is the rotation: I move every remaining cell to avoid turning. Turning is much cheaper. If I walk with a direction, a turn is one variable changing. What information do I need for that? Only when to turn: at the edge of the grid, or in front of a cell I've already read. The edge I can compute. For the already-read cells I can keep a grid of booleans."

### Approach 2: Walk with a direction and a visited grid

#### What I say out loud

> "I simulate the walker. It has a position and a direction: right, down, left, up, in that cycle. I take m · n steps. After each cell, I look at the next one in the current direction. If it's outside or already visited, I turn right once and step in the new direction."

#### Intuition

This is the pencil you used on paper. It turns for one reason: the cell ahead is not available. The directions are stored in two small arrays, a common trick for grids:

```text
d = 0: right (0, +1)    d = 1: down (+1, 0)    d = 2: left (0, −1)    d = 3: up (−1, 0)
turn right:  d = (d + 1) % 4
```

#### Algorithm

1. Create `seen[m][n]`, all false. Start at (0, 0) with `d = 0`.
2. Repeat m · n times:
   1. Append the current cell and mark it as seen.
   2. Compute the cell ahead. If it is outside the grid or seen, turn: `d = (d + 1) % 4`.
   3. Move one step in direction `d`.
3. Return the output.

#### Why it is correct

The walker goes straight until blocked and then turns clockwise, which is the definition of the spiral. It never outputs a cell twice: as long as unread cells remain, it moves only to an unread one. One turn is always enough. The unread cells form a rectangle, and the walker has finished one side of it, so the next side starts directly to its right-hand side. The loop makes exactly m · n appends, all to different cells, so every cell appears once. The final move after the last cell may point to a cell already read or outside the grid, but the loop has ended and nothing reads it.

#### Dry run

The same 3 × 4 matrix. Only the last column shows a decision that is not "go on".

| Step | Cell | Value | Cell ahead | Decision |
|---|---|---|---|---|
| 1 | (0, 0) | 1 | (0, 1) | free, go on |
| 2 | (0, 1) | 2 | (0, 2) | free, go on |
| 3 | (0, 2) | 3 | (0, 3) | free, go on |
| 4 | (0, 3) | 4 | (0, 4) | outside, turn down |
| 5 | (1, 3) | 8 | (2, 3) | free, go on |
| 6 | (2, 3) | 12 | (3, 3) | outside, turn left |
| 7 | (2, 2) | 11 | (2, 1) | free, go on |
| 8 | (2, 1) | 10 | (2, 0) | free, go on |
| 9 | (2, 0) | 9 | (2, −1) | outside, turn up |
| 10 | (1, 0) | 5 | (0, 0) | seen, turn right |
| 11 | (1, 1) | 6 | (1, 2) | free, go on |
| 12 | (1, 2) | 7 | (1, 3) | seen, turn down; the loop ends here |

#### Java code

```java title="Approach 2: direction simulation with a visited grid"
import java.util.ArrayList;
import java.util.List;

class Solution {
    private static final int[] ROW_STEP = {0, 1, 0, -1};   // right, down, left, up
    private static final int[] COL_STEP = {1, 0, -1, 0};

    public List<Integer> spiralOrder(int[][] matrix) {
        int m = matrix.length;
        int n = matrix[0].length;
        boolean[][] seen = new boolean[m][n];
        List<Integer> out = new ArrayList<>(m * n);
        int r = 0;
        int c = 0;
        int d = 0;
        for (int step = 0; step < m * n; step++) {
            out.add(matrix[r][c]);
            seen[r][c] = true;
            int nextR = r + ROW_STEP[d];
            int nextC = c + COL_STEP[d];
            // The bounds tests come first, so seen[][] is never read outside the grid.
            if (nextR < 0 || nextR >= m || nextC < 0 || nextC >= n || seen[nextR][nextC]) {
                d = (d + 1) % 4;
            }
            r += ROW_STEP[d];
            c += COL_STEP[d];
        }
        return out;
    }
}
```

#### Time complexity

**O(m · n) in every case.** The loop runs exactly m · n times with constant work per step: at most 100 iterations here.

#### Space complexity

**O(m · n) auxiliary**: one boolean per cell.

#### The bridge to the next approach

> "Time is now as low as it can be, so I look at the memory. The boolean grid answers one question: where do I turn? But the turning points aren't a surprise. The runs in the 3 by 4 example have lengths 4, 2, 3, 1, 2. Horizontal runs are 4, 3, 2, going down by one. Vertical runs are 2, 1, also going down by one. If I can predict the length of each run, I don't need to remember any cells."

### Approach 3: Predict the run lengths

#### What I say out loud

> "The first horizontal run has n cells. After it, one row is used up, so a vertical run has m − 1 cells. That uses up a column, so the next horizontal run has n − 1, then m − 2, and so on. I keep two counters, alternate between them, and shrink each one after it's used."

#### Intuition

A horizontal run uses up one row, which makes every later vertical run one cell shorter. A vertical run uses up one column, which makes every later horizontal run one cell shorter. Two counters carry everything the visited grid knew.

The direction is a sign: `+1` for right and down, `−1` for left and up. It flips after each horizontal and vertical pair.

#### Algorithm

1. `across = n`, `down = m − 1`, `sign = 1`. Stand one step before the first cell: `r = 0`, `c = −1`.
2. While the output has fewer than m · n values:
   1. Take `across` steps: `c += sign`, append. Then `across--`.
   2. Take `down` steps: `r += sign`, append. Then `down--`.
   3. `sign = −sign`.
3. Return the output.

#### Why it is correct

The invariant at the start of each loop: **the unread cells form a rectangle with `across` columns and `down + 1` rows, and the walker stands one step before its next corner.** The horizontal run reads one full row of that rectangle, leaving `down` rows of the old width. The vertical run reads one full column of those, leaving `across − 1` columns and `down` rows: the same statement with both counters reduced. The walker ends each run on the last cell it read, which is one step before the next run in the new direction.

A one-row remainder is safe without a special check. After its horizontal run, `down` is 0, so the vertical run has no steps, and the output is full. In a one-column remainder, `across` is 1; after the vertical run the output is full. No run can go back over cells, because its length counts only unread ones.

#### Dry run

| Loop | sign | Horizontal run | Vertical run | Walker ends at | across, down after |
|---|---|---|---|---|---|
| 1 | +1 | 1 2 3 4 | 8 12 | (2, 3) | 3, 1 |
| 2 | −1 | 11 10 9 | 5 | (1, 0) | 2, 0 |
| 3 | +1 | 6 7 | (no steps) | (1, 2) | 1, −1 |

The output has 12 values after loop 3, so the loop stops. A counter of −1 is harmless: a `for` loop up to it does nothing.

#### Java code

```java title="Approach 3: alternating run lengths"
import java.util.ArrayList;
import java.util.List;

class Solution {
    public List<Integer> spiralOrder(int[][] matrix) {
        int total = matrix.length * matrix[0].length;
        List<Integer> out = new ArrayList<>(total);
        int across = matrix[0].length;      // cells in the next horizontal run
        int down = matrix.length - 1;       // cells in the next vertical run
        int r = 0;
        int c = -1;                         // one step before the first cell
        int sign = 1;                       // +1: right and down, -1: left and up
        while (out.size() < total) {
            for (int i = 0; i < across; i++) {
                c += sign;
                out.add(matrix[r][c]);
            }
            across--;
            for (int i = 0; i < down; i++) {
                r += sign;
                out.add(matrix[r][c]);
            }
            down--;
            sign = -sign;
        }
        return out;
    }
}
```

#### Time complexity

**O(m · n) in every case**: the inner loops together append exactly m · n values, and the outer loop runs at most min(m, n) times.

#### Space complexity

**O(1) auxiliary**: six variables. The output list is not counted.

#### The bridge to the next approach

> "This is already optimal in time and space, and it's short. My concern is explaining it. The code never says where the unread cells are; I have to argue that from two counters and a sign, and starting at column −1 looks strange. Can I write the same thing with real coordinates, so that a reader can check it against a picture? The picture is an onion: rings around rings. Each ring has coordinates I can compute from its number."

### Approach 4: Ring by ring

#### What I say out loud

> "Ring k is k steps in from every edge. Its top row is k, its left column is k, its bottom row is m − 1 − k, its right column is n − 1 − k. I read each ring in four pieces. Each piece takes its starting corner but leaves its last corner to the next piece, so no corner is read twice."

> "The innermost ring may be a single row or a single column. Then the 'four sides' lie on top of each other, so I treat those two shapes separately."

#### Intuition

Give each side of the ring everything except its last corner. The four pieces then fit together like a pinwheel:

```text
 a  a  a  b        a = top side, without its right corner
 d  .  .  b        b = right side, without its bottom corner
 d  c  c  c        c = bottom side, without its left corner
                   d = left side, without its top corner
```

#### Algorithm

1. For k from 0 while `k < (min(m, n) + 1) / 2` (rounding down), set `bottom = m − 1 − k` and `right = n − 1 − k`.
2. If `k == bottom`, the ring is one row: append it from `k` to `right`.
3. Otherwise, if `k == right`, the ring is one column: append it from `k` to `bottom`.
4. Otherwise append the four pieces a, b, c, d.

#### Why it is correct

A cell belongs to ring k when its smallest distance to any edge is k, so each cell belongs to exactly one ring. The rings are visited from outside to inside, as the spiral does. A ring with at least two rows and two columns has four different corners, and the half-open pieces assign each corner to one piece, so every cell of the ring is read once. A ring with one row or one column is read by a single loop. The number of rings is min(m, n) / 2 rounded up: a ring uses two rows and two columns, and an odd smaller side leaves one thin ring in the middle.

#### Dry run

| k | bottom | right | Shape | Cells appended |
|---|---|---|---|---|
| 0 | 2 | 3 | four sides | a: 1 2 3, b: 4 8, c: 12 11 10, d: 9 5 |
| 1 | 1 | 2 | one row, since k == bottom | 6 7 |

#### Java code

```java title="Approach 4: ring by ring"
import java.util.ArrayList;
import java.util.List;

class Solution {
    public List<Integer> spiralOrder(int[][] matrix) {
        int m = matrix.length;
        int n = matrix[0].length;
        List<Integer> out = new ArrayList<>(m * n);
        int rings = (Math.min(m, n) + 1) / 2;   // rounded up: a thin middle ring counts
        for (int k = 0; k < rings; k++) {
            int bottom = m - 1 - k;
            int right = n - 1 - k;
            if (k == bottom) {                  // one row (or one cell)
                for (int c = k; c <= right; c++) out.add(matrix[k][c]);
            } else if (k == right) {            // one column
                for (int r = k; r <= bottom; r++) out.add(matrix[r][k]);
            } else {                            // each side leaves out its last corner
                for (int c = k; c < right; c++) out.add(matrix[k][c]);
                for (int r = k; r < bottom; r++) out.add(matrix[r][right]);
                for (int c = right; c > k; c--) out.add(matrix[bottom][c]);
                for (int r = bottom; r > k; r--) out.add(matrix[r][k]);
            }
        }
        return out;
    }
}
```

#### Time complexity

**O(m · n) in every case**: each cell belongs to one ring and is appended once.

#### Space complexity

**O(1) auxiliary**, not counting the output.

#### The bridge to the next approach

> "Real coordinates help, and it's still O(1) space. What I don't like is three cases and six loops. The special cases exist because I decide the whole ring's shape in advance. What if I read one side, remove it from the rectangle at once, and look at what's left? Then the corners take care of themselves, because a removed row no longer contains its corner. And 'is there still a row left?' becomes a comparison of two boundaries."

### Approach 5: Shrinking boundaries (recommended)

#### What I say out loud

> "I keep the rectangle of unread cells: `top`, `bottom`, `left`, `right`, all inclusive. I read the top row and move `top` down. I read the right column and move `right` in. Then the bottom row and `bottom`, the left column and `left`. After every read, the four numbers again describe exactly the unread cells."

> "The one trap: after the top row and the right column, there may be no row left, or no column left. The loop condition was checked at the start of the round, so it's out of date. I check again before the bottom row and before the left column."

#### Intuition

Each side is removed **as soon as** it is read, so a corner can't be read twice. The [[a2-matrix|2D matrices]] lesson introduces the same picture.

```text
 round 1 reads the outside       what the four boundaries hold afterwards

 T  T  T  T                      .  .  .  .
 L  .  .  R                      .  6  7  .     top = 1, bottom = 1
 B  B  B  R                      .  .  .  .     left = 1, right = 2
```

#### Algorithm

1. `top = 0`, `bottom = m − 1`, `left = 0`, `right = n − 1`.
2. While `top ≤ bottom` and `left ≤ right`:
   1. Read row `top` from `left` to `right`; `top++`.
   2. Read column `right` from `top` to `bottom`; `right--`.
   3. If `top ≤ bottom`: read row `bottom` from `right` back to `left`; `bottom--`.
   4. If `left ≤ right`: read column `left` from `bottom` up to `top`; `left++`.
3. Return the output.

#### Why it is correct

**The invariant:** after every side, the unread cells are exactly the rectangle with rows `top..bottom` and columns `left..right`. If `top > bottom` or `left > right`, that rectangle is empty.

- **It holds at the start**, when the rectangle is the whole matrix.
- **Each side keeps it.** A side reads one full edge row or column of the rectangle and then moves that boundary past it.
- **No cell is read twice, and none is missed.** Only cells inside the rectangle are read, and each leaves the rectangle when it is read. The loop ends only when the rectangle is empty.
- **The order is the spiral's.** The sides are read clockwise: right, down, left, up. Then the next, smaller rectangle starts at its own top-left corner.

**Why two sides need a check and two do not.** The top row is read right after the loop condition, so a row and a column exist. The right column may have no rows left, but its loop runs from `top` to `bottom`, and it does nothing when `top > bottom`. The bottom row is different: its loop runs over **columns**, so an empty range of **rows** does not stop it. It would read row `bottom`, which has already been read as the top row. The left column has the mirrored problem: its loop runs over rows and cannot notice that no column is left.

**The one-row remainder.** Round 2 of the 3 × 4 example starts with rows 1..1 and columns 1..2:

```text
 read the top row          no row is left             without the check
 .  .  .  .                .  .  .  .                 .  .  .  .
 .  6→ 7→ .                .  .  .  .                 .  ←6 .  .    read again
 .  .  .  .                .  .  .  .                 .  .  .  .
 top becomes 2             top = 2 > bottom = 1       output: … 5 6 7 6
```

**The one-column remainder.** For `[[1], [2], [3]]`, the top row reads 1 and the right column reads 2 and 3:

```text
 top row     right column     no column is left       without the check
   1→            .              .                       .
   2             2↓             .                       2↑    read again
   3             3↓             .                       .
 top = 1     right = −1       left = 0 > right = −1   output: 1 2 3 2
```

In the second picture, only one cell repeats. The bottom-row step finds `top = 1 ≤ bottom = 2`, reads nothing because its column range is empty, and still moves `bottom` to 1.

**The 25-second version to say to the interviewer:**

> "The four boundaries always describe exactly the cells I haven't read. Each side reads one edge of that rectangle and removes it, so nothing is read twice, and I stop when the rectangle is empty, so nothing is missed. The bottom row and the left column each need a fresh check, because the top row or right column may have used up the last row or column in the same round."

#### Dry run

| Round | Side | Cells read | top | bottom | left | right |
|---|---|---|---|---|---|---|
| 1 | top row | 1 2 3 4 | 1 | 2 | 0 | 3 |
| 1 | right column | 8 12 | 1 | 2 | 0 | 2 |
| 1 | bottom row (1 ≤ 2) | 11 10 9 | 1 | 1 | 0 | 2 |
| 1 | left column (0 ≤ 2) | 5 | 1 | 1 | 1 | 2 |
| 2 | top row | 6 7 | 2 | 1 | 1 | 2 |
| 2 | right column | none, the range 2..1 is empty | 2 | 1 | 1 | 1 |
| 2 | bottom row | **skipped**, 2 > 1 | 2 | 1 | 1 | 1 |
| 2 | left column (1 ≤ 1) | none, the range 1..2 upwards is empty | 2 | 1 | 2 | 1 |

The boundary columns show the values after the side. The loop ends because `top > bottom`.

#### Java code

```java title="Approach 5: shrinking boundaries (recommended)"
import java.util.ArrayList;
import java.util.List;

class Solution {
    public List<Integer> spiralOrder(int[][] matrix) {
        int top = 0;
        int bottom = matrix.length - 1;
        int left = 0;
        int right = matrix[0].length - 1;
        List<Integer> out = new ArrayList<>(matrix.length * matrix[0].length);

        // Unread cells: rows top..bottom, columns left..right.
        while (top <= bottom && left <= right) {
            for (int c = left; c <= right; c++) {
                out.add(matrix[top][c]);
            }
            top++;
            for (int r = top; r <= bottom; r++) {
                out.add(matrix[r][right]);
            }
            right--;
            if (top <= bottom) {                    // a row is still left
                for (int c = right; c >= left; c--) {
                    out.add(matrix[bottom][c]);
                }
                bottom--;
            }
            if (left <= right) {                    // a column is still left
                for (int r = bottom; r >= top; r--) {
                    out.add(matrix[r][left]);
                }
                left++;
            }
        }
        return out;
    }
}
```

#### Time complexity

**O(m · n) in every case.** The inner loops together append each cell once. The outer loop runs at most min(m, n) / 2 rounds, rounded up, with constant work besides the appends. That is at most 100 appends and 5 rounds here.

#### Space complexity

**O(1) auxiliary**: four boundaries and the loop counters. The output holds m · n values and is not counted. The input is not modified.

## 5. Comparison table

m = rows, n = columns. Nothing here uses hashing or randomness, so expected and worst case are the same.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Peel and rotate | O(m · n · min(m, n)) | O(m · n · min(m, n)) | O(m · n) |
| 2. Direction and visited grid | O(m · n) | O(m · n) | O(m · n) |
| 3. Run lengths | O(m · n) | O(m · n) | O(1) |
| 4. Ring by ring | O(m · n) | O(m · n) | O(1) |
| 5. Shrinking boundaries | O(m · n) | O(m · n) | O(1) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Peel and rotate | No corner or remainder cases; short in languages with a built-in rotate | Copies the rest of the grid for every run | As a first idea, or for a one-liner in a scripting language |
| 2. Direction and visited grid | Closest to the pencil; hard to get wrong; works with obstacles | One boolean per cell | When stuck, or when some cells are blocked |
| 3. Run lengths | Shortest O(1) version; no remainder checks | Harder to explain; starts outside the grid | When you know it well, or to find the k-th spiral element |
| 4. Ring by ring | Coordinates come from a formula; corners are assigned explicitly | Two special shapes, six loops | When each ring needs its own processing, such as rotating rings |
| 5. Shrinking boundaries | One checkable invariant; O(1) space | Two checks that are easy to forget | The answer to give |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** shrinking boundaries (Approach 5). Its invariant is one sentence, it can be checked against a drawing, and it uses O(1) auxiliary space.

**Is it optimal?** Yes. The output contains m · n values, so any algorithm needs at least that many writes, and Approach 5 does O(m · n) work. Its extra memory is constant.

**When another approach is better in practice:** with at most 100 cells, speed does not decide anything, so clarity does. If some cells were blocked, the visited grid would adapt with one more condition and the boundary version would not work. If each ring must be handled as a unit, go ring by ring.

**When to stop:** when the boundary version is written and traced on Example 2 and on a single column. There is nothing left to improve in time or space.

## 7. Interview script: code it and test it

### What I say while coding

> "Four inclusive boundaries. I write the invariant as a comment: unread cells are rows top to bottom, columns left to right."

> "Top row, left to right, then `top++` immediately. The right column then starts at the new `top`, so the corner isn't read twice."

> "Now `if (top <= bottom)` before the bottom row. The top row may have been the last one. Then `if (left <= right)` before the left column, for the same reason with columns."

### Testing out loud

**Normal case, Example 1 (3 × 3):** round 1 reads `1 2 3`, `6 9`, `8 7`, `4`. All boundaries are now 1. Round 2 reads `5` as the top row; `top` becomes 2 and `right` becomes 0. Both checks fail. Result: `[1, 2, 3, 6, 9, 8, 7, 4, 5]`, correct.

**One-row middle, Example 2 (3 × 4):** traced in Approach 5. In round 2, the bottom-row check stops a second reading of 6.

**One-column middle (4 × 3):** `[[1, 2, 3], [4, 5, 6], [7, 8, 9], [10, 11, 12]]`. Round 1 reads `1 2 3`, `6 9 12`, `11 10`, `7 4`. Round 2 has rows 1..2 and column 1: the top row reads `5`, the right column reads `8`, `right` becomes 0. The bottom-row range is empty, and the left column is skipped because 1 > 0. Result: `[1, 2, 3, 6, 9, 12, 11, 10, 7, 4, 5, 8]`, correct.

**One row:** `[[1, 2, 3]]`. The top row reads everything and `top` becomes 1. The right column is empty. The bottom row is skipped, 1 > 0. The left column reads nothing. `[1, 2, 3]`, correct.

**One column:** `[[1], [2], [3]]`. The top row reads 1, the right column reads 2 3, and `right` becomes −1. The bottom row reads nothing. The left column is skipped, 0 > −1. `[1, 2, 3]`, correct.

**One cell:** `[[7]]`. The top row reads 7. Both checks fail. `[7]`, correct.

**Even square:** `[[1, 2], [3, 4]]`. The four sides read `1 2`, `4`, `3`, and nothing. The rectangle is empty after one round. `[1, 2, 4, 3]`, correct.

A quick check for any input: the output length must be m · n.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Understand and clarify | 3 min | Non-square shapes, no modification, draw the 3 × 4 path |
| First correct idea | 3 min | Direction plus visited grid, O(m · n) time and space |
| Derive the boundaries | 5 min | Unread cells form a rectangle; four numbers; the invariant |
| Code | 8 min | Four loops, each followed by its boundary update; the two checks |
| Test | 8 min | Example 2, one row, one column |
| Challenges and follow-ups | 15 min | Why two checks, generating a spiral, k-th element |
| Buffer | 3 min | Rereading the loop bounds |

### Where the time should go

- **Most attention:** the two checks, and tracing a one-row and a one-column remainder.
- **Least attention:** discussing speed. At 100 cells there is nothing to win.

### If you get stuck

1. Code the visited-grid walker. It is correct, O(m · n), and has no remainder cases.
2. If the boundary version repeats values, print the four boundaries after each side and compare them with a drawing. The first side that reads an empty rectangle is the one that needs a check.

## 9. Interviewer challenges

### About correctness

#### Why do only the bottom row and the left column need a check?

**What they are testing:** whether you placed the checks by reasoning or by memory.

**How to reason:** for each side, ask which dimension its loop runs over, and which dimension may have become empty since the last check.

**What I say:** "The top row comes right after the loop condition, so it's safe. The right column loops over rows. Only a row has been removed, so if no rows are left, its loop is empty. The bottom row loops over columns, so it can't notice that the rows ran out. The left column loops over rows, so it can't notice that the columns ran out. Those two need an explicit check."

**Nuance:** the examples do not test both. Without the bottom-row check, Example 2 returns an extra 6 at the end. Without the left-column check, both examples still pass, and `[[1], [2], [3]]` returns `[1, 2, 3, 2]`. A tall one-column test is necessary.

#### Can you avoid the two checks?

**What they are testing:** whether you see other ways to express the same invariant.

**How to reason:** the checks exist because the loop condition is tested once per round. Test it once per side instead, or count.

**What I say:** "Yes. I can put a break after the top row if `top > bottom`, and after the right column if `left > right`. Or I can use the run-length version: each run's length counts only unread cells, so an empty run has length zero."

**Nuance:** changing the loop condition to `out.size() < m * n` does not replace the checks. The repeated reads happen inside a round, before the condition is evaluated again.

### About cost

#### Is the space really O(1) if you return a list of m · n values?

**What they are testing:** precise language about space.

**How to reason:** separate the output, which every solution must produce, from working memory.

**What I say:** "The auxiliary space is O(1): four boundaries and loop counters. The output is O(m · n), and no solution can avoid it. If you count the output, every approach is O(m · n)."

**Nuance:** the list holds `Integer` objects because of the return type. I pass the known size to the `ArrayList` constructor, which avoids growing its internal array. That affects constants, not the bound.

#### Could you mark visited cells in the matrix instead of using a boolean grid?

**What they are testing:** whether you notice side effects and rely on constraints deliberately.

**How to reason:** a marker value must be impossible as data, and the caller must accept the change.

**What I say:** "Under these constraints the values lie between −100 and 100, so 101 could mark a visited cell, and the walker would need O(1) extra space. But it destroys the caller's matrix, which you asked me not to do, and it breaks if the value range grows. The boundaries need neither."

**Nuance:** in a problem where any `int` is valid data, no fixed marker is safe. [[nc-set-matrix-zeroes|Set Matrix Zeroes]] is such a problem.

## 10. Follow-up questions the interviewer might ask

**"Fill an n × n matrix with 1 to n² in spiral order instead."**
The same loops, writing a counter instead of reading. O(n²) time and O(1) auxiliary space. A square never shrinks to a one-row remainder with more than one cell, but keeping the checks lets the code work for m × n too.

**"Go counter-clockwise, starting by going down."**
Swap the roles of rows and columns: left column down, bottom row right, right column up, top row left. The checks move to the third and fourth sides again. The same complexity.

**"Return only the k-th element of the spiral."**
Subtract run lengths n, m − 1, n − 1, m − 2, … from k until the remaining k falls inside a run, tracking the walker's corner. There are at most 2 · min(m, n) runs, so it takes O(min(m, n)) time and O(1) space, without reading the other cells.

**"Return the spiral from the centre outwards."**
Produce the normal spiral and reverse the list: O(m · n) time. The result walks the same path backwards, so it is counter-clockwise.

**"Some cells are blocked, and the walker turns when it meets one."**
The unread cells are no longer a rectangle, so boundaries and run lengths fail. Use the direction and visited grid, treat a blocked cell like a visited one, and stop when no turn helps. O(m · n) time and space.

**"The matrix is huge. What about memory access?"**
Every version reads columns, and Java stores each row as its own array, so a column walk touches a different array at each step and uses the cache poorly. The number of steps is still O(m · n). If the matrix does not fit in memory, store it in tiles so that a column walk loads fewer blocks.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Assuming the matrix is square.** With a square, the last ring is a single cell or empty, and the missing checks stay hidden: Example 1 passes without either of them.
- **Trusting the loop condition for the whole round.** It is true at the start of the round. The first two sides can make it false.
- **Detecting visited cells by value.** Values can repeat, so "I have output this value before" says nothing about the cell.

### Implementation mistakes

Each wrong output below was produced by making the change and running the code.

> [!MISTAKE] Missing check before the bottom row
> `[[1, 2, 3]]` returns `[1, 2, 3, 2, 1]`, and Example 2 returns an extra 6 at the end.

> [!MISTAKE] Missing check before the left column
> `[[1], [2], [3]]` returns `[1, 2, 3, 2]`. Both official examples still pass, so only your own test finds it.

> [!MISTAKE] Moving a boundary too late
> If `top++` comes after the right column, the corner is read twice. Example 2 starts `[1, 2, 3, 4, 4, 8, 12, …]`.

> [!MISTAKE] Writing `||` in the loop condition
> `while (top <= bottom || left <= right)` goes on when one dimension is already empty. On `[[1, 2, 3]]` it reads row 1 and throws `ArrayIndexOutOfBoundsException`.

- **Too few rings in Approach 4.** Using `min(m, n) / 2` without rounding up loses the middle: Example 1 returns `[1, 2, 3, 6, 9, 8, 7, 4]`, without the 5.
- **Checking `seen` before the bounds** in Approach 2. `seen[nextR][nextC]` then throws at the first edge.

## 12. Pattern recognition

**The pattern:** matrix simulation with shrinking boundaries. Describe the unprocessed region with a few numbers, and update them right after each piece of work.

**Signals in the problem statement:**

- A grid must be read or filled along a path that hugs the border and moves inward.
- The path is fixed by geometry, not by the values in the cells.
- The grid may be non-square, so the centre can be a cell, a row, a column, or empty.

**Related problems in this list:**

- [[nc-rotate-image|Rotate Image]]: works ring by ring with the same half-open sides, moving four cells at a time.
- [[nc-set-matrix-zeroes|Set Matrix Zeroes]]: another matrix problem where the order of the steps decides correctness.
- [[nc-transpose-matrix|Transpose Matrix]]: the index mapping behind the rotation in Approach 1.
- [[cses-number-spiral|Number Spiral]]: a spiral where a formula for the ring replaces the walk.
- [[nc-search-a-2d-matrix|Search a 2D Matrix]]: shrinking a range of a matrix by moving its boundaries.

**Takeaway:** when you shrink a region from several sides in one loop round, the loop condition is only guaranteed for the first side. Check it again wherever a later loop cannot notice by itself that the region is empty.

## 13. 60-second revision card

**Key insight:** the unread cells always form a rectangle. Four boundaries describe it, and each side of the spiral removes one edge.

**Invariant:** after every side, the unread cells are exactly rows `top..bottom` and columns `left..right`.

**Complexity:** O(m · n) time, optimal because the output has m · n values. O(1) auxiliary space, not counting the output.

**Code skeleton:**

```java title="Shrinking boundaries" fragment="public List<Integer> spiralOrder(int[][] a)"
List<Integer> out = new ArrayList<>();
int top = 0, bottom = a.length - 1, left = 0, right = a[0].length - 1;
while (top <= bottom && left <= right) {
    for (int c = left; c <= right; c++) out.add(a[top][c]);
    top++;
    for (int r = top; r <= bottom; r++) out.add(a[r][right]);
    right--;
    if (top <= bottom) {
        for (int c = right; c >= left; c--) out.add(a[bottom][c]);
        bottom--;
    }
    if (left <= right) {
        for (int r = bottom; r >= top; r--) out.add(a[r][left]);
        left++;
    }
}
return out;
```

**Main traps:**

- Check `top <= bottom` before the bottom row, and `left <= right` before the left column.
- Move each boundary immediately after reading its side.
- Test one row, one column, and a non-square matrix. The official examples miss the one-column bug.

**What to say in one breath:** "Four boundaries hold the unread rectangle. I read the top row, right column, bottom row and left column, moving each boundary in as I go, and I check again before the last two sides because a single remaining row or column may already be used up. O(m · n) time, O(1) extra space."
