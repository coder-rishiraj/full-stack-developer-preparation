---
problemId: nc-transpose-matrix
title: Transpose Matrix
source: neetcode
sourceUrl: https://leetcode.com/problems/transpose-matrix/
difficulty: easy
patterns: [math-geometry]
relatedLessons: [a2-matrix, a2-array-string-traversal, a14-edge-cases, a14-manual-testing]
companies: []
timeToSolve: 10
---

## 1. Problem restatement

You get a grid of integers, `matrix`, with `m` rows and `n` columns. Return its **transpose**: the grid you get by flipping it over its main diagonal (the line that starts at the top-left cell and goes down and right). Each row of the input becomes a column of the answer.

**Example 1**

- Input: `matrix = [[4, 1, 7], [2, 9, 5]]`
- Output: `[[4, 2], [1, 9], [7, 5]]`
- Why: the first row `4, 1, 7` becomes the first column, and the second row `2, 9, 5` becomes the second column. A grid of 2 rows and 3 columns turns into one of 3 rows and 2 columns.

**Example 2**

- Input: `matrix = [[3, 8], [6, 1]]`
- Output: `[[3, 6], [8, 1]]`
- Why: 3 and 1 lie on the main diagonal and stay where they are; 8 and 6 change places.

**What the problem statement guarantees**

- `m == matrix.length` and `n == matrix[i].length`: every row has the same length.
- 1 ≤ m, n ≤ 1000, and 1 ≤ m · n ≤ 10^5.
- −10^9 ≤ `matrix[i][j]` ≤ 10^9.

## 2. Practice first: try it before reading on

If you have not solved this problem yourself yet, stop here. The code is short, and most wrong answers come from one detail that the square examples hide. Everything below this section stays hidden until you ask for it.

**How to practise**

1. Set a timer for 10 minutes and talk out loud.
2. Draw a grid with 2 rows and 3 columns, and draw its answer next to it. Write the shape under each.
3. Follow one value, not on the diagonal, from its old position to its new one. Write both positions down.
4. Write the code, then trace it on Example 1, not only on Example 2.
5. Afterwards, ask yourself whether you could have done it without a second grid, and for which inputs.

Open a hint only after two minutes without progress. After each hint, close it and try again before opening the next one.

> [!HINT] Hint 1: a small nudge
> In Example 1, the 7 starts in row 0, column 2. In the answer it is in row 2, column 0. What happened to the two numbers?

> [!HINT] Hint 2: the kind of tool you need
> Two nested loops over a grid are enough. Before writing them, decide how many rows and how many columns the answer has.

> [!HINT] Hint 3: almost the whole plan
> Create a grid with n rows and m columns. Visit every cell of the input once, and copy the value at row r, column c into row c, column r of the new grid.

**Check yourself before revealing the walkthrough**

- [ ] My code returns `[[4, 2], [1, 9], [7, 5]]` for `[[4, 1, 7], [2, 9, 5]]`
- [ ] It works for a single row and for a single column
- [ ] I can say when the job can be done without a second grid, and why not always

## 3. Interview script: understand the problem (≈1 min)

**Me:** Let me say it back. I return the matrix flipped over its main diagonal, so row 0 becomes column 0, row 1 becomes column 1, and so on.

**Interviewer:** Right.

**Me:** The input isn't necessarily square?

**Interviewer:** No. m and n are independent.

**Me:** Then the answer has a different shape: n rows and m columns. By hand, `[[4, 1, 7], [2, 9, 5]]` is 2 by 3. Its columns, read left to right, are `4, 2`, then `1, 9`, then `7, 5`, so the answer is `[[4, 2], [1, 9], [7, 5]]`, 3 by 2.

**Me:** Are all rows the same length, and is there at least one cell?

**Interviewer:** Yes to both.

**Me:** May I return a new matrix, and should I leave the input as it is?

**Interviewer:** Return a new one. I'd ask you about doing it in place afterwards.

### Given constraints

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ m, n ≤ 1000, m and n independent | The answer is n × m, not m × n. There is always a row 0, so reading `matrix[0].length` is safe. |
| Every row has length n | One value of n serves the whole grid; no jagged rows to handle. |
| m · n ≤ 10^5 | At most 10^5 cells, so visiting each one once is far below any time limit. |
| Values between −10^9 and 10^9 | They fit in an `int` and are only copied, so nothing can overflow. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Returning a new matrix is fine | No need to reuse the input's memory in the main solution. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The caller may still need the input | The statement does not say whether the input may be changed. Not touching it is the safer reading; only Approach 3 below breaks this assumption, and says so. |

### Edge cases I will keep in mind

- One cell: `[[5]]`.
- One row, `[[1, 2, 3]]`, and one column, `[[1], [2], [3]]`: each turns into the other.
- More columns than rows (Example 1) and more rows than columns: `[[1, 2], [3, 4], [5, 6]]`.
- A square grid, where a mistake in the shape stays invisible.

## 4. Think out loud: from first idea to best solution

> "One fact drives everything: the value at row r, column c ends at row c, column r. The two indices swap. After that, the only decisions are the order in which I visit the cells and whether I need a second matrix."

```text
   input, 2 rows x 3 columns        answer, 3 rows x 2 columns

         c=0  c=1  c=2                    c=0  c=1
   r=0    4    1   [7]              r=0    4    2
   r=1    2    9    5               r=1    1    9
                                    r=2   [7]   5

   7 is at (0, 2)            ->     7 is at (2, 0)
```

### Approach 1: Build the answer one row at a time

#### What I say out loud

> "Row 0 of the answer is column 0 of the input, read from top to bottom. Row 1 is column 1. So I go through the columns, and for each one I walk down it and fill one row of the answer."

#### Intuition

This is the definition turned into loops: "columns become rows". It fills the answer in the order in which you would read it.

#### Algorithm

1. Let `m` be the number of rows and `n` the number of columns. Create `result` with n rows and m columns.
2. For each column `c` of the input, and for each row `r`, set `result[c][r] = matrix[r][c]`.
3. Return `result`.

#### Why it is correct

Each cell of the answer, `(c, r)` with `0 ≤ c < n` and `0 ≤ r < m`, is written exactly once, because the loops visit each such pair once. The value written is `matrix[r][c]`, which is the definition of the transpose. So no cell is missed and no cell is wrong.

#### Dry run

`matrix = [[4, 1, 7], [2, 9, 5]]`, m = 2, n = 3. A 0 is a cell that has not been written yet.

| c | r | `matrix[r][c]` | `result` after |
|---|---|---|---|
| 0 | 0 | 4 | `[[4, 0], [0, 0], [0, 0]]` |
| 0 | 1 | 2 | `[[4, 2], [0, 0], [0, 0]]` (row 0 finished) |
| 1 | 0 | 1 | `[[4, 2], [1, 0], [0, 0]]` |
| 1 | 1 | 9 | `[[4, 2], [1, 9], [0, 0]]` (row 1 finished) |
| 2 | 0 | 7 | `[[4, 2], [1, 9], [7, 0]]` |
| 2 | 1 | 5 | `[[4, 2], [1, 9], [7, 5]]` (row 2 finished) |

#### Java code

```java title="Approach 1: build the answer one row at a time"
class Solution {
    public int[][] transpose(int[][] matrix) {
        int m = matrix.length;
        int n = matrix[0].length;
        int[][] result = new int[n][m];      // n rows, m columns: the shape is flipped
        for (int c = 0; c < n; c++) {
            for (int r = 0; r < m; r++) {    // walk down column c of the input
                result[c][r] = matrix[r][c];
            }
        }
        return result;
    }
}
```

#### Time complexity

**O(m · n) in every case**, where m is the number of rows and n the number of columns. The outer loop runs n times, the inner loop m times, and each step is one copy: at most 10^5 copies here.

#### Space complexity

**O(1) auxiliary space**: two sizes and two indices. The returned matrix takes O(m · n), and it is the output, so I count it separately.

#### The bridge to the next approach

> "The count of steps can't go down: there are m · n cells to fill. What I can change is the order. My inner loop walks down a column of the input. In Java a 2D array is an array of separate row arrays, so every step of that loop goes to a different array. If I swap the two loops, I read each input row from start to end, which is also the order most people expect when they read the code."

### Approach 2: Read the input one row at a time (recommended)

#### What I say out loud

> "I visit the input in its normal order, row by row, left to right. Each value at (r, c) goes to (c, r) of a new n by m matrix. Every cell is copied once."

#### Intuition

Instead of asking "where does this answer cell come from?", ask "where does this input cell go?". The assignment is the same; only the loop order differs. Visiting a grid row by row is called **row-major** order, and column by column is **column-major** order ([[a2-matrix|Matrix]] covers both).

The strided work has not disappeared. The reads now run along one row, but the writes go down a column of `result`. Whichever loop is outside, one of the two matrices is visited column by column.

#### Algorithm

1. Create `result` with n rows and m columns.
2. For each row `r`, and for each column `c`, set `result[c][r] = matrix[r][c]`.
3. Return `result`.

#### Why it is correct

- **Every written value is right:** the cell `(c, r)` receives `matrix[r][c]`, the definition.
- **Every cell is written:** the map `(r, c) → (c, r)` pairs each input cell with exactly one answer cell, and the loops visit every input cell once.
- **The input is never changed**, so no read can see a value that was already moved.

**The 20-second version to say to the interviewer:**

> "Transposing swaps the two indices, so the value at (r, c) goes to (c, r). The answer therefore has n rows and m columns. I allocate that shape, visit every input cell once and copy it to its swapped position. Two different cells can't land in the same place, so the answer is filled exactly once. Time is O(m · n), and beyond the output I use constant space."

#### Dry run

`matrix = [[4, 1, 7], [2, 9, 5]]`, the same input as before:

| r | c | `matrix[r][c]` | goes to | `result` after |
|---|---|---|---|---|
| 0 | 0 | 4 | (0, 0) | `[[4, 0], [0, 0], [0, 0]]` |
| 0 | 1 | 1 | (1, 0) | `[[4, 0], [1, 0], [0, 0]]` |
| 0 | 2 | 7 | (2, 0) | `[[4, 0], [1, 0], [7, 0]]` (column 0 finished) |
| 1 | 0 | 2 | (0, 1) | `[[4, 2], [1, 0], [7, 0]]` |
| 1 | 1 | 9 | (1, 1) | `[[4, 2], [1, 9], [7, 0]]` |
| 1 | 2 | 5 | (2, 1) | `[[4, 2], [1, 9], [7, 5]]` (column 1 finished) |

Compare it with Approach 1: the same six copies in a different order. There the answer filled up row by row, here column by column.

#### Java code

```java title="Approach 2: read the input one row at a time (recommended)"
class Solution {
    public int[][] transpose(int[][] matrix) {
        int m = matrix.length;
        int n = matrix[0].length;
        int[][] result = new int[n][m];      // n rows, m columns: the shape is flipped
        for (int r = 0; r < m; r++) {
            for (int c = 0; c < n; c++) {
                result[c][r] = matrix[r][c];
            }
        }
        return result;
    }
}
```

#### Time complexity

**O(m · n) in every case.** The outer loop runs m times, the inner loop n times, one copy each: at most 10^5 copies, about a millisecond at a rough 10^8 simple steps per second.

#### Space complexity

**O(1) auxiliary space**, plus the O(m · n) output. The input is not modified.

#### The bridge to the next approach

> "The remaining cost is the second matrix. When could I avoid it? The value at (r, c) and the value at (c, r) want each other's places, so a swap settles both at once. But that needs both places to exist in the same matrix. If the input is square, they always do. If it isn't, some targets are outside the matrix."

### Approach 3: Swap in place when the matrix is square

#### What I say out loud

> "If m equals n, I swap each cell above the diagonal with its mirror image below it, and return the same matrix. If m and n differ, the answer has a different shape, so I fall back to a new matrix."

#### Intuition

In a square matrix, the cells form pairs `(r, c)` and `(c, r)`, plus the diagonal cells, which stay put. One swap per pair finishes the job.

A non-square matrix breaks this in a way no clever order of swaps can fix. A Java `int[2][3]` has two row arrays of length 3. The answer needs three rows of length 2. An array's length cannot change after it is created, so the same row arrays cannot hold the answer.

```text
   2 x 3 input, wanted cell for each value:

         c=0      c=1      c=2
   r=0  (0,0)    (1,0)    (2,0) <- there is no row 2 in this matrix
   r=1  (0,1)    (1,1)    (2,1) <- nor here
```

#### Algorithm

1. If `m == n`: for each row `r`, and each column `c` from `r + 1` to n − 1, swap `matrix[r][c]` with `matrix[c][r]`. Return `matrix`.
2. Otherwise do what Approach 2 does.

#### Why it is correct

The cells with `c > r` are the ones above the diagonal, and each pair `{(r, c), (c, r)}` with `r ≠ c` has exactly one such cell. So each pair is swapped exactly once. Starting `c` at 0 would reach each pair twice, and the second swap would undo the first. The non-square branch is Approach 2.

#### Dry run

`matrix = [[1, 2, 3], [4, 5, 6], [7, 8, 9]]` (square, so the swap branch runs):

| r | c | Swap | `matrix` after |
|---|---|---|---|
| 0 | 1 | 2 and 4 | `[[1, 4, 3], [2, 5, 6], [7, 8, 9]]` |
| 0 | 2 | 3 and 7 | `[[1, 4, 7], [2, 5, 6], [3, 8, 9]]` |
| 1 | 2 | 6 and 8 | `[[1, 4, 7], [2, 5, 8], [3, 6, 9]]` |

For r = 2 the inner loop has no columns left. Three swaps transposed nine cells.

#### Java code

```java title="Approach 3: swap in place when the matrix is square"
class Solution {
    public int[][] transpose(int[][] matrix) {
        int m = matrix.length;
        int n = matrix[0].length;
        if (m == n) {
            for (int r = 0; r < n; r++) {
                for (int c = r + 1; c < n; c++) {   // only above the diagonal
                    int tmp = matrix[r][c];
                    matrix[r][c] = matrix[c][r];
                    matrix[c][r] = tmp;
                }
            }
            return matrix;                          // the caller's matrix has changed
        }
        int[][] result = new int[n][m];
        for (int r = 0; r < m; r++) {
            for (int c = 0; c < n; c++) {
                result[c][r] = matrix[r][c];
            }
        }
        return result;
    }
}
```

#### Time complexity

**O(m · n) in every case.** For a square input there are n(n − 1) / 2 swaps, one per pair; otherwise m · n copies.

#### Space complexity

**O(1) auxiliary space.** For a square input there is no output matrix either, so the total extra memory is O(1), at the price of overwriting the input. For a non-square input the O(m · n) output is unavoidable with `int[][]`.

#### The bridge to the next approach

> "For this problem I'm done. One question is left if the matrix is very large: both loop orders visit one of the two matrices column by column, and each step down a column lands on a different cache line. If the column is longer than what the cache holds, every one of those lines has been thrown out by the time I come back for its next value. So I'd like to come back sooner: work on a small square tile at a time."

### Approach 4: Cache-blocked transpose

#### What I say out loud

> "Same copies, different order. I cut the matrix into tiles of 32 by 32 and transpose one tile completely before going to the next. While I'm inside a tile I touch only 32 rows of the input and 32 rows of the answer, so their cache lines stay in the cache until I've used them."

#### Intuition

Memory reaches the processor in **cache lines**, short runs of neighbouring values (64 or 128 bytes on common machines, so 16 or 32 `int`s). Walking down a column loads a whole line per value. That is wasted work only if the line is evicted before its other values are used. Small tiles make sure it is not.

#### Algorithm

1. Split the rows and the columns into ranges of 32 (the last range may be shorter).
2. For each pair of ranges, copy `matrix[r][c]` to `result[c][r]` for every cell in that tile.

#### Why it is correct

The tiles do not overlap and together cover the grid, because each row and each column belongs to exactly one range. So every cell is copied exactly once, by the same assignment as in Approach 2. `Math.min` keeps the last tile inside the matrix when m or n is not a multiple of 32.

#### Dry run

`matrix = [[1, 2, 3], [4, 5, 6], [7, 8, 9]]`, run with `BLOCK` set to 2 so that there is more than one tile:

| Tile rows | Tile columns | `result` after the tile |
|---|---|---|
| 0–1 | 0–1 | `[[1, 4, 0], [2, 5, 0], [0, 0, 0]]` |
| 0–1 | 2 | `[[1, 4, 0], [2, 5, 0], [3, 6, 0]]` |
| 2 | 0–1 | `[[1, 4, 7], [2, 5, 8], [3, 6, 0]]` |
| 2 | 2 | `[[1, 4, 7], [2, 5, 8], [3, 6, 9]]` |

#### Java code

```java title="Approach 4: cache-blocked transpose"
class Solution {
    private static final int BLOCK = 32;

    public int[][] transpose(int[][] matrix) {
        int m = matrix.length;
        int n = matrix[0].length;
        int[][] result = new int[n][m];
        for (int rowStart = 0; rowStart < m; rowStart += BLOCK) {
            int rowEnd = Math.min(rowStart + BLOCK, m);
            for (int colStart = 0; colStart < n; colStart += BLOCK) {
                int colEnd = Math.min(colStart + BLOCK, n);
                for (int r = rowStart; r < rowEnd; r++) {
                    for (int c = colStart; c < colEnd; c++) {
                        result[c][r] = matrix[r][c];
                    }
                }
            }
        }
        return result;
    }
}
```

#### Time complexity

**O(m · n) in every case.** Four loops, but each cell belongs to one tile and is copied once. The gain is in the constant factor, and only for large matrices.

**When does it matter?** I timed the four versions: Java 17 on an Apple M2 Pro, median time per call after a warm-up, including the allocation of the result, over two separate runs. The last three rows are far larger than this problem allows.

| Shape | Approach 1 | Approach 2 | Approach 3 | Approach 4 |
|---|---|---|---|---|
| 316 × 316 | 0.06–0.07 ms | 0.08 ms | 0.03 ms | 0.06–0.07 ms |
| 1000 × 100 | 0.12 ms | 0.06 ms | 0.06 ms | 0.06–0.07 ms |
| 100 × 1000 | 0.09–0.10 ms | 0.16 ms | 0.16–0.17 ms | 0.07–0.08 ms |
| 1000 × 1000 | 0.9 ms | 1.1 ms | 0.4 ms | 0.7 ms |
| 4000 × 4000 | 48 ms | 52–54 ms | 16–18 ms | 16–17 ms |
| 8000 × 8000 | 255–278 ms | 237–249 ms | 124–125 ms | 62–65 ms |

Within the limits, all versions take less than 0.2 ms, so the choice does not matter. Neither loop order always wins: for the two rectangular shapes, the faster one is the one whose inner loop runs along the shorter side, so that it cycles through fewer rows. At 4000 × 4000 and above, tiles are about 3 to 4 times faster than either plain loop order. For square shapes, Approach 3 also saves the allocation of a result. Exact numbers depend on the machine.

#### Space complexity

**O(1) auxiliary space**, plus the O(m · n) output.

## 5. Comparison table

m = rows, n = columns. Nothing hashes or uses randomness, so expected and worst case coincide. The auxiliary column does not include the returned matrix.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Build the answer row by row | O(m · n) | O(m · n) | O(1), plus the output |
| 2. Read the input row by row | O(m · n) | O(m · n) | O(1), plus the output |
| 3. Swap in place if square | O(m · n) | O(m · n) | O(1); an output matrix only if m ≠ n |
| 4. Cache-blocked | O(m · n) | O(m · n) | O(1), plus the output |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Build the answer row by row | Direct reading of "columns become rows" | Outer loop over columns surprises some readers | When you think from the answer's side |
| 2. Read the input row by row | Natural loop order, input untouched | Allocates the answer | The answer to give |
| 3. Swap in place if square | No second matrix for square input | Overwrites the input; two code paths | Square matrices, when the caller allows changes |
| 4. Cache-blocked | Several times faster on very large matrices | More code, a block size to choose, no gain at these limits | Matrices with thousands of rows and columns |

## 6. Which solution to give, and when to stop optimizing

Give Approach 2. It handles every shape with one code path, leaves the input alone, and fits in ten lines.

It is optimal in time: the answer has m · n cells, and an algorithm that returns a new matrix has to fill all of them, so Ω(m · n) is a lower bound for it. Approaches 1 and 2 are equally good; choose the one you find easier to explain. Stop once a non-square example has been traced. Mention in one sentence that a square matrix could be transposed in place, and bring up tiles only if the interviewer asks about very large matrices.

## 7. Interview script: code it and test it

### What I say while coding

> "m is the number of rows, n the number of columns. The result is `new int[n][m]`: I write the flipped shape first, because that is the line people get wrong."

> "Then two loops over the input, r up to m and c up to n, and one assignment with the indices swapped: `result[c][r] = matrix[r][c]`."

### Testing out loud

**More columns than rows:** `[[4, 1, 7], [2, 9, 5]]`. The result is 3 × 2. Row 0 of the input writes `4, 1, 7` into column 0, row 1 writes `2, 9, 5` into column 1: `[[4, 2], [1, 9], [7, 5]]`. Correct.

**More rows than columns:** `[[1, 2], [3, 4], [5, 6]]`. The result is 2 × 3. Columns 0, 1, 2 receive `1, 2`, then `3, 4`, then `5, 6`: `[[1, 3, 5], [2, 4, 6]]`. Correct.

**One cell:** `[[5]]` gives a 1 × 1 result, `[[5]]`.

**One row:** `[[1, 2, 3]]` gives a 3 × 1 result, `[[1], [2], [3]]`. **One column:** `[[1], [2], [3]]` gives `[[1, 2, 3]]`.

**Square:** `[[3, 8], [6, 1]]` gives `[[3, 6], [8, 1]]`. I test it last, because it would pass even with the wrong shape.

## 8. Time plan for the interview

This is a warm-up. In a 45-minute interview it should take about ten minutes, with the rest going to follow-ups or a second problem.

| Phase | Time | What to get done |
|---|---|---|
| Understand | 1 min | Non-square input, the shape of the answer |
| Explain the plan | 1 min | (r, c) goes to (c, r) |
| Code | 2–3 min | Shape, two loops, one assignment |
| Trace | 2 min | A 2 × 3 example, then one row |
| Discuss | 3 min | In place for square input, loop order |

If you get stuck, draw a 2 × 3 grid and its answer, and write the old and new position next to one off-diagonal value. The index swap and the shape are both visible in that drawing.

## 9. Interviewer challenges

### About working in place

#### Can you do it without a second matrix?

**What they are testing:** whether you see where in-place swapping depends on the shape.

**How to reason:** ask where (r, c) has to go, and whether that place exists.

**What I say:** "For a square matrix, yes: I swap each cell above the diagonal with its mirror, O(1) extra space. For a non-square one, no, not with an `int[][]`. The answer has n rows of length m, and I hold m rows of length n. Java arrays can't change length, so I need new rows."

**Nuance:** if the matrix were stored in one flat array of m · n values, the total size would not change, and an in-place transpose would be possible for any shape by following cycles of moves (see the follow-ups).

#### Why does the in-place loop start at c = r + 1?

**What they are testing:** whether you know what a second swap does.

**How to reason:** count how often the pair (r, c), (c, r) is visited.

**What I say:** "Each pair must be swapped once. If c starts at 0, the pair is swapped at (r, c) and again at (c, r), and the matrix ends up as it was. Starting at r + 1 visits only the cells above the diagonal, so each pair comes up once."

**Nuance:** starting at `c = r` is also correct. It adds a swap of each diagonal cell with itself, which changes nothing.

### About speed

#### Does the order of the two loops matter?

**What they are testing:** whether you can separate Big-O from memory behaviour, without exaggerating.

**How to reason:** in both orders, one matrix is read or written along rows and the other along columns.

**What I say:** "Not for correctness or Big-O. For speed, one of the two matrices is visited column by column either way, so swapping the loops moves the problem rather than removing it. With at most 10^5 cells I'd ignore it. For matrices with thousands of rows and columns I'd go tile by tile."

**Nuance:** the usual advice, "row by row is faster", is about loops that touch one matrix. Here two matrices are involved, and the timings in section 4 show each order winning for some shape.

## 10. Follow-up questions the interviewer might ask

**"Rotate the matrix by 90 degrees instead."**
A clockwise rotation is a transpose followed by reversing each row. For a square matrix both steps work in place: O(n²) time, O(1) extra space. See [[nc-rotate-image|Rotate Image]].

**"The matrix is stored in one flat array of m · n values. Transpose it in place."**
Row r, column c is index `i = r · n + c`, and it must move to `c · m + r`. That equals `i · m mod (m · n − 1)` for every index except the last, which stays. Follow each cycle of moves, carrying one value at a time. O(m · n) time if you mark finished indices, which costs O(m · n) bits. Compute `i · m` in a `long`.

**"The matrix is sparse: almost every value is 0."**
Store only the non-zero cells as (row, column, value) triples. Transposing swaps the first two numbers in each triple: O(k) time for k non-zero cells. If the triples must stay sorted by row, sort them again, O(k log k).

**"You read the transpose only a few times. Do you need to build it?"**
No. Keep the original and answer a request for cell (i, j) with `matrix[j][i]`: O(1) per read and no copying. Build the real transpose when you will scan it many times.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Assuming the matrix is square.** The statement allows any m and n, and its second example is 2 × 3.
- **Thinking an in-place swap works for every shape.** A 2 × 3 matrix has no row 2 to receive the values of column 2.

### Implementation mistakes

> [!MISTAKE] Allocating the input's shape
> `new int[m][n]` instead of `new int[n][m]` works for square input only. On `[[4, 1, 7], [2, 9, 5]]` it throws `ArrayIndexOutOfBoundsException` at the first write to row 2.

> [!MISTAKE] Running the in-place swap on a non-square matrix
> On `[[4, 1, 7], [2, 9, 5]]` it throws. On `[[1, 2], [3, 4], [5, 6]]` it is worse: no exception, and the wrong answer `[[1, 3], [2, 4], [5, 6]]`.

> [!MISTAKE] Swapping every pair twice
> With `c` starting at 0, `[[1, 2, 3], [4, 5, 6], [7, 8, 9]]` comes back unchanged.

- **Swapping the indices on both sides**, `result[r][c] = matrix[c][r]`, while the loops still run r up to m and c up to n. It works for square input and throws on Example 1.

## 12. Pattern recognition

**The pattern:** index mapping on a grid. Write down where cell (r, c) goes, derive the shape of the answer from that, and turn it into one assignment.

**Signals in the problem statement:**

- The answer contains the same values as the input, in different positions.
- Words such as "flip", "rotate", "diagonal" or "switch rows and columns".
- m and n are separate, so the shape itself may change.

**Related problems in this list:**

- [[nc-rotate-image|Rotate Image]]: the in-place transpose is its first step.
- [[nc-spiral-matrix|Spiral Matrix]]: another walk over a grid where m and n must be kept apart.
- [[nc-set-matrix-zeroes|Set Matrix Zeroes]]: an in-place grid problem where the danger is overwriting values you still need.
- [[nc-valid-sudoku|Valid Sudoku]]: rows, columns and boxes of the same grid, each reached through its own index mapping.

**Takeaway:** write the mapping and the shape of the answer before the loops, and test on a grid that is not square.

## 13. 60-second revision card

**Key insight:** the value at (r, c) goes to (c, r), so an m × n input gives an n × m answer.

**Invariant / correctness:** each input cell is copied once, and no two cells share a target.

**Complexity:** O(m · n) time, O(1) auxiliary space plus the O(m · n) output. Square input can be swapped in place.

**Code skeleton:**

```java title="Transpose" fragment="public int[][] transpose(int[][] matrix)"
int m = matrix.length, n = matrix[0].length;
int[][] result = new int[n][m];               // flipped shape
for (int r = 0; r < m; r++)
    for (int c = 0; c < n; c++)
        result[c][r] = matrix[r][c];
return result;
```

**Main traps:**

- The shape is `[n][m]`, not `[m][n]`.
- In place only when m = n, and then with `c` starting at `r + 1`.
- A square test hides both shape mistakes; test 2 × 3.

**What to say in one breath:** "Swap the indices: (r, c) goes to (c, r). The answer is n by m. Copy every cell once, O(m · n) time, constant extra space besides the output; a square matrix can also be done in place by swapping across the diagonal."
