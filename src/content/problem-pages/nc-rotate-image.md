---
problemId: nc-rotate-image
title: Rotate Image
source: neetcode
sourceUrl: https://leetcode.com/problems/rotate-image/
difficulty: medium
patterns: [math-geometry]
relatedLessons: [a2-matrix, a2-two-pointers, a14-deriving-optimization, a14-edge-cases, a14-manual-testing]
companies: []
timeToSolve: 20
---

## 1. Problem restatement

You get a square grid of integers, `matrix`, with n rows and n columns. Think of it as an image. Turn it by 90 degrees clockwise, **in place**: change the grid you were given. The method returns nothing.

**Example 1**

- Input: `matrix = [[1, 2, 3], [4, 5, 6], [7, 8, 9]]`
- After the call: `matrix = [[7, 4, 1], [8, 5, 2], [9, 6, 3]]`
- Why: turning the picture clockwise moves the top row `1, 2, 3` to the right side, where it reads downwards. The left column, read from bottom to top (`7, 4, 1`), becomes the top row.

**Example 2**

- Input: `matrix = [[1, 2, 3, 4], [5, 6, 7, 8], [9, 10, 11, 12], [13, 14, 15, 16]]`
- After the call: `matrix = [[13, 9, 5, 1], [14, 10, 6, 2], [15, 11, 7, 3], [16, 12, 8, 4]]`
- Why: the same turn. The four values in the middle, `6, 7, 10, 11`, also turn among themselves.

**What the problem statement guarantees and requires**

- The matrix is n × n: `n == matrix.length == matrix[i].length`.
- 1 ≤ n ≤ 20.
- −1000 ≤ `matrix[i][j]` ≤ 1000.
- You must modify the input matrix directly. Allocating another 2D matrix and doing the rotation there is forbidden.

## 2. Practice first: try it before reading on

If you have not solved this problem yourself yet, stop here. The hard part is not the amount of code. It is working out where each value goes without mixing up the indices, and then moving values without losing any. Everything below this section stays hidden until you ask for it.

**How to practise**

1. Set a timer for 20 minutes and talk out loud.
2. Draw a 3 × 3 grid and its rotated version. For three different cells, write "from (row, column) to (row, column)".
3. Turn those examples into one formula for any cell and any n. Check it on a corner of a 4 × 4 grid.
4. Say how you would do it if a second grid were allowed. Then remove the second grid.
5. Trace your code on the 3 × 3 example, then on a 2 × 2 one.

Open a hint only after two minutes without progress. After each hint, close it and try again before opening the next one.

> [!HINT] Hint 1: a small nudge
> Follow the top row: it becomes the right column. So a value's old column tells you its new row. What does its old row tell you?

> [!HINT] Hint 2: the kind of tool you need
> Writing a value to its new place destroys the value that is there. A swap never destroys anything. Can you reach the rotated grid through one or two transformations that consist only of swaps?

> [!HINT] Hint 3: almost the whole plan
> Flip the grid over its main diagonal by swapping each cell above it with its mirror cell below. Compare the result with the target: every row has the right values, in the wrong order. Fix each row.

**Check yourself before revealing the walkthrough**

- [ ] I can write down where the value at row r, column c ends up, and explain why
- [ ] My code uses no second grid
- [ ] My code gives `[[7, 4, 1], [8, 5, 2], [9, 6, 3]]` for the 3 × 3 example, not the counter-clockwise version
- [ ] It works for n = 1, for even n and for odd n

## 3. Interview script: understand the problem (≈2 min)

**Me:** Let me say it back. I have an n by n grid and I turn it a quarter turn clockwise, inside the same grid. Nothing is returned.

**Interviewer:** Yes.

**Me:** Always square?

**Interviewer:** Always.

**Me:** Good, because then the result has the same shape and can fit in the same memory. "In place" means no second matrix. Is a small constant number of extra variables fine?

**Interviewer:** Of course. No second 2D matrix.

**Me:** Let me fix the direction with an example, since that's easy to get backwards. For `[[1, 2, 3], [4, 5, 6], [7, 8, 9]]`, clockwise means the top row 1, 2, 3 ends up as the right column, reading down. The top-left 1 goes to the top-right corner. So the first row of the answer is 7, 4, 1.

**Interviewer:** Correct.

**Me:** Now a formula. The top row went to the last column, and the value that was in column c is now in row c. So the new row is the old column. Row 0 went to column n − 1, row 1 to column n − 2, so the new column is n − 1 − r. The value at (r, c) goes to (c, n − 1 − r).

### Given constraints

| Constraint | How it shapes the solution |
|---|---|
| The matrix is n × n | The rotated image has the same shape, so an in-place solution is possible at all. |
| Modify the input; do not allocate another 2D matrix | The answer must be in the caller's matrix. A solution that builds a rotated copy breaks the rule, even if it copies the result back. |
| 1 ≤ n ≤ 20 | At most 400 cells. Speed decides nothing here, even for an O(n³) solution. What counts is following the in-place rule and getting the indices right. |
| −1000 ≤ values ≤ 1000 | Values are only moved. No arithmetic, no overflow. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| A constant number of extra variables is fine | One temporary variable for a swap, plus loop indices. |
| The top row becomes the right column | It fixes the direction. Counter-clockwise would be a different formula. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| My target is O(1) extra space | The statement forbids a second 2D matrix but gives no space bound in Big-O terms. O(1) is the strictest reading, so it satisfies every other one. |

### Edge cases I will keep in mind

- n = 1: `[[5]]` stays as it is.
- n = 2: one ring and no centre, `[[1, 2], [3, 4]]` becomes `[[3, 1], [4, 2]]`.
- Odd n: the centre cell never moves.
- Even n: there is no centre cell, and the innermost ring is 2 × 2.
- Negative and repeated values, such as `[[-1000, 1000], [0, -1000]]`: the code must never use a value as a marker.

## 4. Think out loud: from first idea to best solution

> "Every approach rests on the index mapping, so I'll draw it once and check it."

```text
   before                          after a clockwise turn

        c=0  c=1  c=2                   c=0  c=1  c=2
  r=0    1    2    3               r=0   7    4    1
  r=1    4    5    6               r=1   8    5    2
  r=2    7    8    9               r=2   9    6    3

  value   from (r, c)   to         rule
    1       (0, 0)      (0, 2)     new row    = old column c
    2       (0, 1)      (1, 2)     new column = 2 - old row r
    6       (1, 2)      (2, 1)                = n - 1 - r
    7       (2, 0)      (0, 0)
```

Why it holds for every cell: a row turns into a column, and a value's distance from the left edge becomes its distance from the top edge, so the new row is `c`. Its distance from the top edge, `r`, becomes its distance from the **right** edge, so the new column is `n − 1 − r`. Together:

**(r, c) → (c, n − 1 − r)**

Read backwards, it says where a cell gets its new value from: position (r, c) receives the value at **(n − 1 − c, r)**. To check, put `(n − 1 − c, r)` into the rule: the new row is `r` and the new column is `n − 1 − (n − 1 − c) = c`.

### Approach 1: Build a rotated copy, then copy it back (breaks the no-second-matrix rule)

This rung **breaks the statement's rule** against allocating another 2D matrix. It is worth saying aloud as a starting point, because it is the mapping turned into code, but it is not an acceptable final answer.

#### What I say out loud

> "If a second matrix were allowed, I'd write each value straight to its new position, then copy the result back into the input. That breaks the in-place rule, so I'm only using it to confirm the formula."

#### Intuition

All reads come from the original and all writes go to the copy, so no write can destroy a value that is still needed.

#### Algorithm

1. Create `rotated`, n × n.
2. For every cell, set `rotated[c][n - 1 - r] = matrix[r][c]`.
3. Copy `rotated` back into `matrix`, row by row.

#### Why it is correct

Step 2 applies the mapping to every cell. Different cells have different targets, because the target `(c, n − 1 − r)` determines both c and r. So all n² positions of `rotated` are filled, each once. Step 3 is needed because the caller only sees `matrix`.

#### Dry run

`matrix = [[1, 2, 3], [4, 5, 6], [7, 8, 9]]`. A 0 is a cell not written yet.

| r | Row read | Goes to column n − 1 − r | `rotated` after |
|---|---|---|---|
| 0 | 1, 2, 3 | 2 | `[[0, 0, 1], [0, 0, 2], [0, 0, 3]]` |
| 1 | 4, 5, 6 | 1 | `[[0, 4, 1], [0, 5, 2], [0, 6, 3]]` |
| 2 | 7, 8, 9 | 0 | `[[7, 4, 1], [8, 5, 2], [9, 6, 3]]` |

Copying back gives `matrix = [[7, 4, 1], [8, 5, 2], [9, 6, 3]]`.

#### Java code

```java title="Approach 1: rotated copy (breaks the no-second-matrix rule)"
class Solution {
    public void rotate(int[][] matrix) {
        int n = matrix.length;
        int[][] rotated = new int[n][n];     // not allowed by the statement
        for (int r = 0; r < n; r++) {
            for (int c = 0; c < n; c++) {
                rotated[c][n - 1 - r] = matrix[r][c];
            }
        }
        for (int r = 0; r < n; r++) {        // the caller sees matrix, not rotated
            System.arraycopy(rotated[r], 0, matrix[r], 0, n);
        }
    }
}
```

#### Time complexity

**O(n²) in every case**, where n is the side of the matrix: n² writes into the copy and n² writes back, 800 at n = 20.

#### Space complexity

**O(n²) auxiliary**: the second matrix, which is what the statement forbids.

#### The bridge to the next approach

> "The copy exists for one reason: writing a value to its target destroys what's there. If I run the same loop directly on the input, the second half of the reads sees values I've already overwritten. So how do I move values without a copy? Let me look at how they move. The value from a corner goes to another corner; an edge value goes to an edge. Every value stays at the same distance from the border. So the matrix is a set of square rings, and each ring turns on its own. Turning a ring by one position is a shift along a loop, and a shift needs one saved value."

### Approach 2: Turn each ring one step at a time

#### What I say out loud

> "I treat the matrix as rings, like an onion. For each ring I shift all its values one position clockwise, and I repeat that until the ring has made a quarter turn. For a ring whose corners are s apart, a quarter turn takes s steps."

#### Intuition

Picture people standing around a square table. If everybody moves one chair clockwise, and they do it as many times as one side is long, each person ends up at the matching place on the next side. That is a 90 degree turn. One step needs a single temporary: save one value, let the others move into the gap one after another, and put the saved value into the last gap.

#### Algorithm

1. For each ring, `top` from 0 to n / 2 − 1, let `bottom = n − 1 − top`. The ring lies between rows and columns `top` and `bottom`.
2. Repeat `bottom − top` times: shift the ring one step clockwise.
3. One shift: save the top-left value. Move the left column up, the bottom row left, the right column down and the top row right. Put the saved value next to the corner.

```text
   One clockwise step on a ring. The top-left value is saved first,
   which leaves a gap; each side then moves towards the gap.

        saved   4. top row moves right
          +--------------->+
          ^                |
 1. left  |                |  3. right column
 column   |                |     moves down
 moves up |                v
          +<---------------+
            2. bottom row moves left
```

#### Why it is correct

- **One step loses nothing.** Each write goes into a cell whose old value has already been moved on or saved. The four sides are handled in the order in which the gap travels.
- **s steps are a quarter turn**, with s = `bottom − top`. Take a value on the top side, k places after the corner: `(top, top + k)`. After s − k steps it reaches the top-right corner, and the other k steps bring it down to `(top + k, bottom)`. The mapping asks for `(c, n − 1 − r)` = `(top + k, n − 1 − top)` = `(top + k, bottom)`: the same cell. The other three sides look the same after turning the picture.
- **Every cell is covered.** Each cell belongs to exactly one ring, and for odd n the centre does not move, as the mapping also says.

#### Dry run

First the inside of one step, on `[[1, 2, 3], [4, 5, 6], [7, 8, 9]]` with `top = 0`, `bottom = 2`, saved value 1:

| Move | `matrix` after |
|---|---|
| Left column up | `[[4, 2, 3], [7, 5, 6], [7, 8, 9]]` |
| Bottom row left | `[[4, 2, 3], [7, 5, 6], [8, 9, 9]]` |
| Right column down | `[[4, 2, 3], [7, 5, 3], [8, 9, 6]]` |
| Top row right | `[[4, 2, 2], [7, 5, 3], [8, 9, 6]]` |
| Put back the saved 1 | `[[4, 1, 2], [7, 5, 3], [8, 9, 6]]` |

That was step 0 of 2. Step 1 gives `[[7, 4, 1], [8, 5, 2], [9, 6, 3]]`, the answer.

Now the steps on the 4 × 4 example, which has two rings:

| top | bottom | step | `matrix` after |
|---|---|---|---|
| 0 | 3 | 0 | `[[5, 1, 2, 3], [9, 6, 7, 4], [13, 10, 11, 8], [14, 15, 16, 12]]` |
| 0 | 3 | 1 | `[[9, 5, 1, 2], [13, 6, 7, 3], [14, 10, 11, 4], [15, 16, 12, 8]]` |
| 0 | 3 | 2 | `[[13, 9, 5, 1], [14, 6, 7, 2], [15, 10, 11, 3], [16, 12, 8, 4]]` |
| 1 | 2 | 0 | `[[13, 9, 5, 1], [14, 10, 6, 2], [15, 11, 7, 3], [16, 12, 8, 4]]` |

The outer ring needs three steps, the inner one only one.

#### Java code

```java title="Approach 2: turn each ring one step at a time"
class Solution {
    public void rotate(int[][] matrix) {
        int n = matrix.length;
        for (int top = 0; top < n / 2; top++) {
            int bottom = n - 1 - top;
            for (int step = 0; step < bottom - top; step++) {   // a quarter turn of this ring
                shiftRing(matrix, top, bottom);
            }
        }
    }

    /** Moves every value on the ring between top and bottom one position clockwise. */
    private void shiftRing(int[][] matrix, int top, int bottom) {
        int saved = matrix[top][top];
        for (int r = top; r < bottom; r++) {          // left column moves up
            matrix[r][top] = matrix[r + 1][top];
        }
        for (int c = top; c < bottom; c++) {          // bottom row moves left
            matrix[bottom][c] = matrix[bottom][c + 1];
        }
        for (int r = bottom; r > top; r--) {          // right column moves down
            matrix[r][bottom] = matrix[r - 1][bottom];
        }
        for (int c = bottom; c > top + 1; c--) {      // top row moves right
            matrix[top][c] = matrix[top][c - 1];
        }
        matrix[top][top + 1] = saved;
    }
}
```

The square matrix lets `top` and `bottom` serve as both row and column limits.

#### Time complexity

**O(n³) in every case.** A ring with corners s apart has 4s cells, and it is shifted s times: 4s² writes. The rings have s = n − 1, n − 3, n − 5, …, so the total is about 2n³ / 3. For n = 20 that is 5,320 writes (counted by running the code), which is nothing for a computer, but about thirteen times the 400 cells.

#### Space complexity

**O(1) auxiliary space**: one saved value and a few indices.

#### The bridge to the next approach

> "This already follows the rules. The waste is that a value on the outer ring moves up to 19 times to reach a place I can compute at once. I'd like each value to move a constant number of times. Moving it straight to its target means dealing with the value that's there. A swap handles two values at a time and loses nothing. So which swaps produce (r, c) → (c, n − 1 − r)?"

> "Split the mapping in two. First exchange the indices: (r, c) → (c, r). That's the transpose, and in a square matrix it's one swap per pair. Then change the column j to n − 1 − j. That's reversing a row, which is again only swaps. Two well-known steps, and together they are the rotation."

### Approach 3: Transpose, then reverse each row (recommended)

#### What I say out loud

> "Two passes. First I transpose the matrix in place: swap each cell above the main diagonal with its mirror below. Then I reverse every row with two pointers. The transpose sends (r, c) to (c, r), and the reversal sends that to (c, n − 1 − r), which is the clockwise rotation."

#### Intuition

A rotation is hard to do with swaps directly, because it moves values in groups of four. But it equals two mirror flips in a row, and a mirror flip only exchanges pairs. The first flip is over the main diagonal (the [[nc-transpose-matrix|transpose]]), the second is left to right.

```text
   original          transpose           reverse each row

   1  2  3           1  4  7             7  4  1
   4  5  6    ->     2  5  8     ->      8  5  2
   7  8  9           3  6  9             9  6  3

   (r, c)     ->     (c, r)      ->      (c, n - 1 - r)
```

#### Algorithm

1. For each `r`, and each `c` from `r + 1` to n − 1, swap `matrix[r][c]` and `matrix[c][r]`.
2. For each row, swap its ends and move inwards until the pointers meet ([[a2-two-pointers|Two Pointers]]).

#### Why it is correct

Follow one value that starts at `(r, c)`.

- After step 1 it is at `(c, r)`. Each pair of mirror cells is swapped exactly once, because only the cells above the diagonal (`c > r`) start a swap. A diagonal value stays at `(r, r)`, which fits the same formula.
- Step 2 keeps it in row c and moves it from column r to column `n − 1 − r`.

So it ends at `(c, n − 1 − r)`, the rotation mapping. This holds for every value, and since every change was a swap, no value was lost or duplicated.

**The 25-second version to say to the interviewer:**

> "Clockwise rotation sends (r, c) to (c, n − 1 − r). I get there in two steps that only use swaps. Transposing sends (r, c) to (c, r). Reversing each row changes the column from r to n − 1 − r. The composition is exactly the rotation. The transpose swaps only cells above the diagonal, so no pair is swapped twice. It's O(n²) time, and one temporary variable of extra space."

#### Dry run

`matrix = [[1, 2, 3], [4, 5, 6], [7, 8, 9]]`

| Phase | Position | What happens | `matrix` after |
|---|---|---|---|
| Transpose | r = 0, c = 1 | swap 2 and 4 | `[[1, 4, 3], [2, 5, 6], [7, 8, 9]]` |
| Transpose | r = 0, c = 2 | swap 3 and 7 | `[[1, 4, 7], [2, 5, 6], [3, 8, 9]]` |
| Transpose | r = 1, c = 2 | swap 6 and 8 | `[[1, 4, 7], [2, 5, 8], [3, 6, 9]]` |
| Reverse | row 0 | swap 1 and 7 | `[[7, 4, 1], [2, 5, 8], [3, 6, 9]]` |
| Reverse | row 1 | swap 2 and 8 | `[[7, 4, 1], [8, 5, 2], [3, 6, 9]]` |
| Reverse | row 2 | swap 3 and 9 | `[[7, 4, 1], [8, 5, 2], [9, 6, 3]]` |

Follow the 2: it starts at (0, 1), the transpose takes it to (1, 0), and the reversal of row 1 takes it to (1, 2). The formula says (c, n − 1 − r) = (1, 2).

#### Java code

```java title="Approach 3: transpose, then reverse each row (recommended)"
class Solution {
    public void rotate(int[][] matrix) {
        int n = matrix.length;
        for (int r = 0; r < n; r++) {                 // (r, c) -> (c, r)
            for (int c = r + 1; c < n; c++) {         // above the diagonal: each pair once
                int tmp = matrix[r][c];
                matrix[r][c] = matrix[c][r];
                matrix[c][r] = tmp;
            }
        }
        for (int[] row : matrix) {                    // (c, r) -> (c, n - 1 - r)
            for (int left = 0, right = n - 1; left < right; left++, right--) {
                int tmp = row[left];
                row[left] = row[right];
                row[right] = tmp;
            }
        }
    }
}
```

#### Time complexity

**O(n²) in every case.** The transpose makes n(n − 1) / 2 swaps, and reversing n rows makes n · ⌊n / 2⌋ swaps. For n = 20 that is 190 + 200 = 390 swaps, or 780 writes to the matrix.

#### Space complexity

**O(1) auxiliary space**: one temporary and the indices. No second matrix and no recursion.

#### The bridge to the next approach

> "The time is already proportional to the number of cells, so only the constant is left. Most values are written twice: once by the transpose and once by the reversal. Can I write each value once? Then it has to go straight to its target. Let me follow the chain: (r, c) pushes out the value at (c, n − 1 − r), that one goes to (n − 1 − r, n − 1 − c), then (n − 1 − c, r), and the fourth step returns to (r, c), because four quarter turns are a full circle. So the values move in closed groups of four, and one temporary is enough for each group."

### Approach 4: Rotate four cells at a time

#### What I say out loud

> "Every cell belongs to a cycle of four positions. For each cycle I save one value, move the other three, and put the saved one in the last place. The care goes into picking one starting cell per cycle, so that I don't turn any cycle twice."

#### Intuition

Apply the mapping again and again, starting at `(r, c)`:

```text
   (r, c) -> (c, n-1-r) -> (n-1-r, n-1-c) -> (n-1-c, r) -> back to (r, c)
    top       right          bottom            left

   n = 4: cells with the same letter form one cycle

        A  B  C  A
        C  D  D  B
        B  D  D  C
        A  C  B  A
```

Starting cells: in ring r, take the top side without its last cell. The last cell is the right corner, which already belongs to the cycle of the left corner.

#### Algorithm

1. For each ring `r` from 0 to n / 2 − 1, and each `c` from `r` to `n − 2 − r`:
2. Save the top value, `matrix[r][c]`.
3. Move left to top, bottom to left, right to bottom.
4. Put the saved value on the right.

The order goes against the direction of rotation: each cell is filled from the one behind it, whose value is then free to be replaced.

#### Why it is correct

- **Each cycle moves correctly.** Position (r, c) receives the value from `(n − 1 − c, r)`, the backward form of the mapping. The other three assignments are the same rule applied to the next positions. The one value overwritten before it is read again is the first, and that is the saved one.
- **Each cycle is turned exactly once.** The starting cells satisfy `r ≤ c` and `r + c < n − 1`: a triangle that rests on the top side. One turn maps this triangle onto the one at the right, the next turn onto the bottom, then the left. These four triangles do not overlap: the two diagonals separate them, and each piece of a diagonal belongs to exactly one triangle. Together they cover every cell except the centre of an odd-sized matrix, which does not move.

#### Dry run

The 4 × 4 example, `[[1, 2, 3, 4], [5, 6, 7, 8], [9, 10, 11, 12], [13, 14, 15, 16]]`:

| r | c | Cycle: top, right, bottom, left | Values | `matrix` after |
|---|---|---|---|---|
| 0 | 0 | (0,0), (0,3), (3,3), (3,0) | 1, 4, 16, 13 | `[[13, 2, 3, 1], [5, 6, 7, 8], [9, 10, 11, 12], [16, 14, 15, 4]]` |
| 0 | 1 | (0,1), (1,3), (3,2), (2,0) | 2, 8, 15, 9 | `[[13, 9, 3, 1], [5, 6, 7, 2], [15, 10, 11, 12], [16, 14, 8, 4]]` |
| 0 | 2 | (0,2), (2,3), (3,1), (1,0) | 3, 12, 14, 5 | `[[13, 9, 5, 1], [14, 6, 7, 2], [15, 10, 11, 3], [16, 12, 8, 4]]` |
| 1 | 1 | (1,1), (1,2), (2,2), (2,1) | 6, 7, 11, 10 | `[[13, 9, 5, 1], [14, 10, 6, 2], [15, 11, 7, 3], [16, 12, 8, 4]]` |

After the third row the outer ring is finished. It is the same state that Approach 2 reached after three steps. On the 3 × 3 example there are two cycles, `c = 0` and `c = 1`, and the states are `[[7, 2, 1], [4, 5, 6], [9, 8, 3]]` and then `[[7, 4, 1], [8, 5, 2], [9, 6, 3]]`.

#### Java code

```java title="Approach 4: rotate four cells at a time"
class Solution {
    public void rotate(int[][] matrix) {
        int n = matrix.length;
        for (int r = 0; r < n / 2; r++) {
            for (int c = r; c < n - 1 - r; c++) {     // stop before the right corner
                int top = matrix[r][c];
                matrix[r][c] = matrix[n - 1 - c][r];                          // left   -> top
                matrix[n - 1 - c][r] = matrix[n - 1 - r][n - 1 - c];          // bottom -> left
                matrix[n - 1 - r][n - 1 - c] = matrix[c][n - 1 - r];          // right  -> bottom
                matrix[c][n - 1 - r] = top;                                   // top    -> right
            }
        }
    }
}
```

#### Time complexity

**O(n²) in every case.** There are ⌊n² / 4⌋ cycles with four writes each. For n = 20 that is 100 cycles and 400 writes, one per cell.

#### Space complexity

**O(1) auxiliary space**: one saved value and two indices.

## 5. Comparison table

n is the side of the matrix, so there are n² cells. Nothing hashes or uses randomness, so expected and worst case coincide.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Rotated copy (breaks the rule) | O(n²) | O(n²) | O(n²) |
| 2. Turn each ring step by step | O(n³) | O(n³) | O(1) |
| 3. Transpose, then reverse rows | O(n²) | O(n²) | O(1) |
| 4. Four cells at a time | O(n²) | O(n²) | O(1) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Rotated copy | One line of index logic | Allocates a second 2D matrix, which is forbidden | As a spoken first step, or when a copy is allowed |
| 2. Turn each ring step by step | Follows the rules; needs no index formula | Most code; 5,320 writes at n = 20 | When you cannot find the mapping |
| 3. Transpose, then reverse rows | Two familiar loops, easy to prove and to adapt | Writes most values twice | The answer to give |
| 4. Four cells at a time | One write per cell | Four index pairs and a loop bound that are easy to get wrong | When writes are expensive, or when asked for a single pass |

## 6. Which solution to give, and when to stop optimizing

**Give Approach 3.** It follows the in-place rule, runs in O(n²) time with O(1) extra space, and consists of two loops you may already know. If you forget which way it turns, you can rebuild it from the mapping in a few seconds, and you can test each half separately.

**Is it optimal?** In the worst case, yes, up to a constant factor. If all values differ, every cell except the centre of an odd-sized matrix must receive a new value. That is Ω(n²) writes, and extra space cannot go below a constant.

**When is Approach 4 better?** It makes 400 writes at n = 20 instead of 780. That is a real difference if each write is costly, but none for a 20 × 20 grid in memory. In an interview, the risk of one wrong index among the eight outweighs it.

**When to stop:** once the code is traced on 3 × 3 and you have named the four-cell version as the single-pass option.

## 7. Interview script: code it and test it

### What I say while coding

> "First the transpose. r goes over all rows, c starts at r + 1. If it started at 0, I'd swap each pair twice and undo everything."

> "Then for each row, two pointers from the ends, swapping until they meet. For an odd length the middle stays."

> "I write the index mapping as a comment beside each loop: (r, c) to (c, r), then to (c, n − 1 − r). That way I can check the direction without a trace."

### Testing out loud

**Odd n:** `[[1, 2, 3], [4, 5, 6], [7, 8, 9]]`. Transposed: `[[1, 4, 7], [2, 5, 8], [3, 6, 9]]`. Rows reversed: `[[7, 4, 1], [8, 5, 2], [9, 6, 3]]`. The first row reads 7, 4, 1, as I worked out at the start, and the 5 stayed in the centre.

**Even n:** the 4 × 4 example. Transposed: `[[1, 5, 9, 13], [2, 6, 10, 14], [3, 7, 11, 15], [4, 8, 12, 16]]`. Rows reversed: `[[13, 9, 5, 1], [14, 10, 6, 2], [15, 11, 7, 3], [16, 12, 8, 4]]`. Correct.

**n = 2:** `[[1, 2], [3, 4]]`. One swap gives `[[1, 3], [2, 4]]`, and the reversals give `[[3, 1], [4, 2]]`. Correct.

**n = 1:** `[[5]]`. The inner loop has no columns, and `left < right` is false at once. Unchanged.

**Limits and repeated values:** `[[-1000, 1000], [0, -1000]]` becomes `[[0, -1000], [-1000, 1000]]`. Values are only swapped, so their size and sign do not matter.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Understand | 2 min | Square, in place, the direction of the turn |
| Derive the mapping | 3–4 min | A 3 × 3 drawing, (r, c) → (c, n − 1 − r) |
| Mention the copy | 1 min | Correct, but breaks the rule |
| Derive the two flips | 3–4 min | Split the mapping into transpose and row reversal |
| Code | 4–5 min | Two loops |
| Trace | 3 min | 3 × 3, then n = 1 and n = 2 |
| Discussion | the rest of 45 min | Four-cell cycles, other angles, follow-ups |

**Where the time should go:** the mapping. With it, the code follows. Without it, every index is a guess.

**If you are stuck:** apply one known flip to the 3 × 3 example (transpose, reverse the rows, reverse the row order) and compare the result with the target. There are only a few flips, and after the right first one the target is one more flip away. If that fails, turning the rings step by step (Approach 2) needs no formula and follows the rules.

## 9. Interviewer challenges

### About the solution

#### Why do a transpose and a row reversal add up to a rotation?

**What they are testing:** whether you derived the trick or memorised it.

**How to reason:** follow one general cell through both steps.

**What I say:** "The transpose moves (r, c) to (c, r). Reversing rows leaves the row alone and moves column j to n − 1 − j, so (c, r) goes to (c, n − 1 − r). That is where a clockwise turn sends (r, c): the old column becomes the row, and the distance from the top becomes the distance from the right."

**Nuance:** the order matters. Reversing each row first and transposing afterwards turns the image counter-clockwise: the 3 × 3 example becomes `[[3, 6, 9], [2, 5, 8], [1, 4, 7]]`. If you want the reversal first, reverse the order of the rows instead, then transpose. That gives the clockwise result.

#### Does Approach 2 respect the constraints, and why not stop there?

**What they are testing:** whether you can tell a rule violation from inefficiency.

**How to reason:** check the rules first, then the cost.

**What I say:** "It respects them: it uses one saved value and no second matrix, and with n at most 20 it's instant. But it takes O(n³) steps, because outer values move one place at a time. Transposing and reversing is O(n²), and it's also less code."

**Nuance:** the rotated copy is the opposite case. It is O(n²), faster than Approach 2 in growth, and still not acceptable, because it allocates a second matrix.

### About Approach 1 and the assumptions

#### In the four-cell version, why does c stop before n − 1 − r?

**What they are testing:** whether you can count cycles without overlap.

**How to reason:** look at the corners, which all belong to one cycle.

**What I say:** "The cycle that starts at the left corner of a ring already moves all four corners. If c also took the value n − 1 − r, I'd start again from the right corner and turn that cycle a second time. On the 3 × 3 example, `<=` instead of `<` gives `[[9, 4, 7], [8, 5, 2], [3, 6, 1]]`: the edges are right and the corners have moved twice."

**Nuance:** running over the whole matrix is worse. Each cycle is then turned four times, a full circle, and the matrix looks unchanged.

#### What if the matrix is not square?

**What they are testing:** whether you know which assumption makes the in-place version possible.

**How to reason:** compare the shape before and after.

**What I say:** "An m by n matrix becomes n by m. A Java `int[][]` has rows of fixed length, so the result can't live in the same arrays. I'd allocate an n by m result and write `result[c][m - 1 - r] = matrix[r][c]`. That's O(m · n) time and space."

**Nuance:** the formula uses m, the number of rows, because the row index is the one that gets mirrored. In the square case the two are equal, which hides that detail.

## 10. Follow-up questions the interviewer might ask

**"Rotate counter-clockwise."**
The mapping is (r, c) → (n − 1 − c, r). Transpose, then reverse the order of the rows (swap row 0 with row n − 1, and so on). O(n²) time, O(1) space.

**"Rotate by 180 degrees."**
The mapping is (r, c) → (n − 1 − r, n − 1 − c). Reverse the order of the rows, then reverse each row. No transpose is needed, so this also works in place for a non-square matrix. O(m · n) time, O(1) space.

**"Rotate by k quarter turns, where k can be very large or negative."**
Four turns change nothing, so reduce first: `((k % 4) + 4) % 4`. Then do nothing, rotate clockwise, rotate by 180 degrees, or rotate counter-clockwise. O(n²) time whatever k is.

**"You only need to read a few pixels of the rotated image."**
Do not move anything. Pixel (r, c) of the rotated image is `matrix[n - 1 - c][r]`: O(1) per read.

**"Is one matrix a rotation of another?"**
Compare the target with the matrix after 0, 1, 2 and 3 turns, using the index formulas instead of rotating. At most four comparisons of n² cells: O(n²) time, O(1) space.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Guessing the direction.** Without checking one corner, it is easy to deliver the counter-clockwise turn. The top-left value must end up at the top right.
- **Rotating into a new matrix and copying back.** The result is correct, but the statement forbids the second matrix.
- **Turning every ring by the same number of steps** in Approach 2. A ring needs `bottom − top` steps, not n − 1. With three steps for both rings, the 4 × 4 example ends as `[[13, 9, 5, 1], [14, 7, 11, 2], [15, 6, 10, 3], [16, 12, 8, 4]]`: the inner ring has gone too far.

### Implementation mistakes

> [!MISTAKE] Starting the transpose at c = 0
> Each pair is swapped twice, so the transpose does nothing. Only the row reversal is left: `[[3, 2, 1], [6, 5, 4], [9, 8, 7]]`, a mirror image.

> [!MISTAKE] Reversing the wrong way after the transpose
> Reversing the order of the rows, instead of the values in each row, gives `[[3, 6, 9], [2, 5, 8], [1, 4, 7]]`, the counter-clockwise turn.

> [!MISTAKE] Writing straight to the target without saving anything
> Running `matrix[c][n - 1 - r] = matrix[r][c]` over the input gives `[[7, 4, 1], [2, 5, 2], [1, 2, 1]]` for the 3 × 3 example. The values 3, 6, 8 and 9 are lost.

- **Running the reversal over the full row** (`left < n` instead of `left < right`). Every pair is swapped twice, and the result is only the transpose, `[[1, 4, 7], [2, 5, 8], [3, 6, 9]]`.
- **Assigning `matrix = rotated`** in the copy version. That changes a local variable; the caller's matrix stays as it was.

## 12. Pattern recognition

**The pattern:** derive the index mapping, then split it into simple steps that only swap, or follow its cycles.

**Signals in the problem statement:**

- "In place" for a rearrangement of a grid, with a warning against a second matrix.
- The same values in new positions, described by a geometric movement.
- A square matrix, which tells you that the shape does not change.

**Related problems in this list:**

- [[nc-transpose-matrix|Transpose Matrix]]: the first half of the recommended solution, and what changes when the grid is not square.
- [[nc-rotate-array|Rotate Array]]: the same choice in one dimension, reversals or cycles with one saved value.
- [[nc-spiral-matrix|Spiral Matrix]]: walks the same rings as Approach 2.
- [[nc-set-matrix-zeroes|Set Matrix Zeroes]]: another in-place grid problem where writing too early destroys information.

**Takeaway:** write the mapping for one general cell before any loop. A movement that looks complicated is often two mirror flips.

## 13. 60-second revision card

**Key insight:** clockwise is (r, c) → (c, n − 1 − r). Transpose gives (c, r), and reversing each row gives (c, n − 1 − r).

**Invariant / correctness:** every change is a swap, so no value is lost. Each pair across the diagonal is swapped once.

**Complexity:** O(n²) time, O(1) auxiliary space. Step-by-step rings: O(n³). Four-cell cycles: O(n²) with one write per cell. A rotated copy breaks the statement's rule.

**Code skeleton:**

```java title="Transpose, then reverse each row" fragment="public void rotate(int[][] matrix)"
int n = matrix.length;
for (int r = 0; r < n; r++)
    for (int c = r + 1; c < n; c++) {          // each pair once
        int t = matrix[r][c]; matrix[r][c] = matrix[c][r]; matrix[c][r] = t;
    }
for (int[] row : matrix)
    for (int i = 0, j = n - 1; i < j; i++, j--) {
        int t = row[i]; row[i] = row[j]; row[j] = t;
    }
```

**Main traps:**

- `c` starts at `r + 1`, not 0.
- Reverse the values in each row, not the order of the rows.
- Check one corner: top left must go to top right.
- Four-cell version: `c < n − 1 − r`, or the corners turn twice.

**What to say in one breath:** "The value at (r, c) goes to (c, n − 1 − r). Transposing swaps the indices, reversing each row mirrors the column. Both are only swaps, so it's in place: O(n²) time, O(1) space."
