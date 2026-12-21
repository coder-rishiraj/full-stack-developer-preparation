---
problemId: nc-set-matrix-zeroes
title: Set Matrix Zeroes
source: neetcode
sourceUrl: https://leetcode.com/problems/set-matrix-zeroes/
difficulty: medium
patterns: [math-geometry]
relatedLessons: [a2-matrix, a2-array-string-traversal, a14-deriving-optimization, a14-edge-cases, a14-manual-testing]
companies: []
timeToSolve: 25
---

## 1. Problem restatement

You get an integer matrix with m rows and n columns. Wherever the **original** matrix contains a 0, the whole row and the whole column of that cell must become 0. All other cells keep their values. The change must happen **in place**: the method returns nothing, and the matrix you were given must hold the result.

**Example 1**

- Input: `matrix = [[1, 1, 1], [1, 0, 1], [1, 1, 1]]`
- After the call: `matrix = [[1, 0, 1], [0, 0, 0], [1, 0, 1]]`
- Why: the only 0 is in the middle, so the middle row and the middle column become 0.

**Example 2**

- Input: `matrix = [[0, 1, 2, 0], [3, 4, 5, 2], [1, 3, 1, 5]]`
- After the call: `matrix = [[0, 0, 0, 0], [0, 4, 5, 0], [0, 3, 1, 0]]`
- Why: the zeros are at the two ends of row 0. They clear row 0, column 0 and column 3.

**What the problem statement guarantees and requires**

- m is `matrix.length`, n is `matrix[0].length`, and 1 ≤ m, n ≤ 200.
- −2^31 ≤ `matrix[i][j]` ≤ 2^31 − 1: any `int`.
- **Required:** the result must be in the given matrix.
- **Follow-up, asked separately:** the statement calls O(m · n) extra space "probably a bad idea", O(m + n) a simple improvement, and asks for constant extra space.

## 2. Practice first: try it before reading on

If you have not solved this problem yourself yet, stop here. A correct solution with extra memory takes a few minutes. Removing that memory without breaking the answer is what the interview is about. Everything below this section stays hidden until you ask for it.

**How to practise**

1. Set a timer for 25 minutes and talk out loud.
2. Run the most direct idea by hand on Example 1: scan the cells, and whenever you see a 0, clear its row and column at once. Watch what the scan sees next.
3. Write any correct solution, with as much extra memory as you like.
4. Ask what the smallest amount of information is that you need before you start to overwrite.
5. Trace your final code on `[[1, 2, 0, 4], [5, 6, 7, 8], [9, 0, 11, 12]]`. The result must be `[[0, 0, 0, 0], [5, 0, 0, 8], [0, 0, 0, 0]]`.

Open a hint only after two minutes without progress. After each hint, close it and try again before opening the next one.

> [!HINT] Hint 1: a small nudge
> A 0 that you wrote looks the same as a 0 that was there from the start. Finish finding the original zeros before you write anything that could be mistaken for one.

> [!HINT] Hint 2: the kind of tool you need
> You do not need the position of every zero. For each row, one yes/no answer is enough, and the same for each column. That is m + n answers. For constant space, look for a place inside the matrix to keep them.

> [!HINT] Hint 3: almost the whole plan
> Keep the answers for the columns in the first row, and the answers for the rows in the first column. Before you write there, save in two booleans whether the first row and the first column had a zero of their own. Then clear the inner cells, and clear the first row and first column at the very end.

**Check yourself before revealing the walkthrough**

- [ ] My code never treats a zero it wrote as an original zero
- [ ] It works for every `int` value, including the smallest and the largest
- [ ] It works when the only zero is in the first row, in the first column, or in the corner
- [ ] It works for a single row and a single column
- [ ] I can state the extra space of my solution, and say what the O(1) version stores where

## 3. Interview script: understand the problem (≈3 min)

**Me:** Let me say it back. For every zero in the input, its whole row and whole column become zero. I change the matrix itself and return nothing.

**Interviewer:** Correct.

**Me:** Only zeros from the input count? If I write a zero into a cell, that cell doesn't go on to clear its own row and column?

**Interviewer:** Right, only the original ones. Otherwise a single zero would clear everything.

**Me:** Good, that's the main danger here. The matrix changes while I'm reading it. What values can appear?

**Interviewer:** Any `int`.

**Me:** So there's no spare value that I could use to mean "to be cleared". And the sizes?

**Interviewer:** Up to 200 by 200, at least 1 by 1.

**Me:** Is in place a rule about the result, or also a limit on memory?

**Interviewer:** It's about the result: it has to be in the matrix I give you. Start with whatever memory you need. After that, I'd like to see constant extra space.

**Me:** Then let me do one example by hand. I want one zero in the first row and one further inside:

```text
 1  2  0  4            0  0  0  0
 5  6  7  8     →      5  0  0  8
 9  0 11 12            0  0  0  0
```

**Me:** The zero at (0, 2) clears row 0 and column 2. The zero at (2, 1) clears row 2 and column 1. In row 1, only 5 and 8 survive, because columns 0 and 3 had no zero. I'll use this one for all my traces.

### Given constraints

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ m, n ≤ 200 | At most 40,000 cells. Even O(m · n · (m + n)) is about 16 million steps, so speed rules nothing out. `matrix[0]` always exists. |
| `matrix[i][j]` is any `int` | No value is free to serve as a fixed marker. Values are never added or multiplied, so there is no overflow. |
| In place, `void` return | The result must be written into the cells of the given matrix. Extra memory is allowed, but assigning a new array to the parameter does nothing for the caller. |
| Follow-up: constant space | The final target is a fixed number of variables, whatever m and n are. It is a further goal, not a condition for a correct answer. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Only original zeros clear rows and columns | Finding zeros and writing zeros must be separated, or the two kinds of zeros must be told apart. |
| Extra memory is fine for a first version | I can start with a copy and reduce the memory step by step. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| Nobody else reads the matrix while the method runs | The constant-space version stores temporary information in the matrix, so its contents are wrong until the method returns. |

### Edge cases I will keep in mind

- No zero at all: nothing may change.
- Every cell is zero.
- One cell: `[[0]]` and `[[5]]`.
- One row, `[[1, 0, 3]]`, and one column, `[[1], [0], [3]]`: everything becomes 0.
- The only zero is in the first row but not in the corner: `[[1, 0], [1, 1]]`. Column 0 must keep its lower 1.
- The only zero is in the first column but not in the corner: `[[1, 1], [0, 1]]`.
- The only zero is in the corner: `[[0, 1], [1, 1]]`.
- Extreme values: `[[-2147483648, 1], [2147483647, 0]]`.

## 4. Think out loud: from first idea to best solution

> "The most direct idea is one scan: when I see a zero, I clear its row and column. Let me try it on Example 1. At (1, 1) I clear row 1 and column 1. The scan goes on to (1, 2), which is now 0, because I cleared it. So I clear column 2 as well. The result is `[[1, 0, 0], [0, 0, 0], [0, 0, 0]]`, which is wrong. I have to keep original zeros and written zeros apart. Every approach below is a different way to do that."

m is the number of rows and n the number of columns throughout.

### Approach 1: Read from a full copy

#### What I say out loud

> "The scan goes wrong because I read from the matrix I'm writing to. So I make a copy first. I look for zeros in the copy, which never changes, and I write zeros into the real matrix."

#### Intuition

The copy is a photograph of the input. Whatever I do to the matrix, the photograph still shows the original zeros.

#### Algorithm

1. Copy every row of `matrix` into `original`.
2. For each cell (r, c) with `original[r][c] == 0`, set row r and column c of `matrix` to 0.

#### Why it is correct

`original` is never written to, so step 2 finds exactly the original zeros. A cell of `matrix` is set to 0 only if it shares a row or column with one of them, and every such cell is set. All other cells are never touched. The result is in the caller's matrix, as required.

#### Dry run

`matrix = [[1, 2, 0, 4], [5, 6, 7, 8], [9, 0, 11, 12]]`

| Zero found in `original` | Written | `matrix` after |
|---|---|---|
| (0, 2) | row 0, column 2 | `[[0, 0, 0, 0], [5, 6, 0, 8], [9, 0, 0, 12]]` |
| (2, 1) | row 2, column 1 | `[[0, 0, 0, 0], [5, 0, 0, 8], [0, 0, 0, 0]]` |

The cells (0, 3) and (1, 2) are 0 in `matrix` by the time the scan reaches them, but 4 and 7 in `original`, so they are ignored.

#### Java code

```java title="Approach 1: read from a full copy"
class Solution {
    public void setZeroes(int[][] matrix) {
        int m = matrix.length;
        int n = matrix[0].length;
        int[][] original = new int[m][];
        for (int r = 0; r < m; r++) {
            original[r] = matrix[r].clone();   // matrix.clone() alone would share the rows
        }
        for (int r = 0; r < m; r++) {
            for (int c = 0; c < n; c++) {
                if (original[r][c] == 0) {
                    for (int j = 0; j < n; j++) matrix[r][j] = 0;
                    for (int i = 0; i < m; i++) matrix[i][c] = 0;
                }
            }
        }
    }
}
```

#### Time complexity

**O(m · n + z · (m + n))**, where z is the number of zeros in the input. The copy and the scan visit m · n cells each, and every zero triggers m + n writes. In the worst case every cell is zero, z = m · n, which gives **O(m · n · (m + n))**: 40,000 × 400 = 16 million writes at the limits. By the rough guide of 10⁸ simple operations per second, that is well under a second.

#### Space complexity

**O(m · n) auxiliary**: the copy, 40,000 `int` values or about 160 KB at the limits.

#### The bridge to the next approach

> "The follow-up says that a full copy is a bad idea. What did it give me? A way to tell an original zero from a cell I cleared. I could get that without a copy if cleared cells looked different: don't write 0 yet, write some marker, and turn all markers into 0 at the end."

> "The usual choice is a fixed marker such as −1 or `Integer.MIN_VALUE`. That's unsafe here, because every `int` is valid input."

**The fixed marker fails like this.** Take −1 as the marker, on a matrix that contains no zero at all:

```text
input            after marking        after "turn every −1 into 0"
−1  5            −1  5                0  5
 7  8             7  8                7  8        ← nothing should have changed
```

The last pass cannot tell a marker from a −1 that was in the input. `Integer.MIN_VALUE` only makes the failure rarer: `[[-2147483648, 1], [1, 1]]` becomes `[[0, 1], [1, 1]]`.

> "But the marker doesn't have to be fixed. There are at most 40,000 cells and about four billion `int` values, so some value is missing from this matrix. I can look for one."

### Approach 2: Mark in place with a value that is not in the matrix

#### What I say out loud

> "First I find a positive number that doesn't occur in the matrix: try 1, then 2, and so on. Then for every zero, I overwrite the non-zero cells of its row and column with that marker. I leave zeros alone, because they are original zeros I may not have handled yet. At the end, every marker becomes 0."

#### Intuition

During the work, each cell is in one of three states, and each state has its own look:

- 0: an original zero;
- the marker: was not zero, will be cleared;
- anything else: not affected so far.

The marker is safe because I **checked** that no input cell has that value. I did not assume it.

#### Algorithm

1. `marker = 1`. While the matrix contains `marker`, add 1.
2. For each cell that is 0, overwrite every **non-zero** cell in its row and column with `marker`.
3. Replace every `marker` with 0.

#### Why it is correct

- **A marker exists and is small.** The numbers 1 to m · n + 1 are more numbers than there are cells, so at least one of them is missing (this is the pigeonhole principle). The search ends at 40,001 or earlier, far from overflow.
- **A cell is 0 during step 2 only if it was 0 in the input**, because step 2 writes only the marker, which is not 0, and never overwrites a zero. So exactly the original zeros are handled.
- **A cell equals the marker after step 2 only if step 2 wrote it**, because the marker was not in the input. So step 3 clears exactly the cells that share a row or column with an original zero.

#### Dry run

The same matrix. The search finds 1, finds 2, does not find 3, so `marker = 3`.

| Step | `matrix` after |
|---|---|
| zero at (0, 2): mark row 0 and column 2 | `[[3, 3, 0, 3], [5, 6, 3, 8], [9, 0, 3, 12]]` |
| zero at (2, 1): mark row 2 and column 1 | `[[3, 3, 0, 3], [5, 3, 3, 8], [3, 0, 3, 3]]` |
| every 3 becomes 0 | `[[0, 0, 0, 0], [5, 0, 0, 8], [0, 0, 0, 0]]` |

#### Java code

```java title="Approach 2: a marker value proven absent"
class Solution {
    public void setZeroes(int[][] matrix) {
        int m = matrix.length;
        int n = matrix[0].length;
        int marker = 1;
        while (contains(matrix, marker)) {   // stops at m * n + 1 or earlier
            marker++;
        }
        for (int r = 0; r < m; r++) {
            for (int c = 0; c < n; c++) {
                if (matrix[r][c] == 0) {     // still an original zero: we never write 0 here
                    for (int j = 0; j < n; j++) {
                        if (matrix[r][j] != 0) matrix[r][j] = marker;
                    }
                    for (int i = 0; i < m; i++) {
                        if (matrix[i][c] != 0) matrix[i][c] = marker;
                    }
                }
            }
        }
        for (int[] row : matrix) {
            for (int c = 0; c < n; c++) {
                if (row[c] == marker) row[c] = 0;
            }
        }
    }

    private boolean contains(int[][] matrix, int value) {
        for (int[] row : matrix) {
            for (int v : row) {
                if (v == value) return true;
            }
        }
        return false;
    }
}
```

#### Time complexity

**O((m · n)² + z · (m + n)) in the worst case**, which is O((m · n)²), since z ≤ m · n and m + n ≤ m · n + 1. The search dominates: up to m · n + 1 candidates, each with a scan of up to m · n cells. If the matrix holds 1, 2, 3, … in order, the scan for value v stops after v cells, so the search does about (m · n)² / 2 = 800 million comparisons at the limits. For typical inputs, one of the first few candidates is free and the search is a few passes.

I timed this input, a 200 × 200 matrix holding 1 to 40,000, on one laptop (JDK 17, best of 15 runs inside one process, `System.nanoTime`). This approach took about 147 ms, and Approaches 3 and 4 took about 0.2 ms each. The exact numbers depend on the machine; the gap comes from the search.

#### Space complexity

**O(1) auxiliary**: the marker and loop counters. It already meets the follow-up's space goal, at a high price in time.

#### The bridge to the next approach

> "Constant space, but slow in the worst case, for two reasons. Searching for a marker is expensive. And if a row has ten zeros, I mark that whole row ten times."

> "The second reason points to something better. One zero in a row settles the fate of the row; more zeros add nothing. So what I need to know is one yes or no per row and one per column: m + n booleans. If I record those first and write afterwards, I don't need a marker value at all."

### Approach 3: One flag per row and one per column

#### What I say out loud

> "Two passes. The first pass only reads: when a cell is zero, I flag its row and its column. The second pass only writes: a cell becomes zero if its row or its column is flagged. Reading is finished before writing starts, so I can't be fooled by my own zeros."

#### Intuition

The rule for the result is: **cell (r, c) becomes 0 exactly when row r or column c contains an original zero.** The answer for a cell depends on two facts. There are only m + n such facts, and one pass collects them all.

#### Algorithm

1. Create `zeroRow[m]` and `zeroCol[n]`, all false.
2. For each cell that is 0, set `zeroRow[r]` and `zeroCol[c]` to true.
3. For each cell, if `zeroRow[r]` or `zeroCol[c]` is true, set it to 0.

#### Why it is correct

The matrix does not change during step 2, so the flags describe the input exactly. The flags do not change during step 3, so each cell is decided by the rule above, whatever has been written before.

#### Dry run

After the first pass over `[[1, 2, 0, 4], [5, 6, 7, 8], [9, 0, 11, 12]]`: the zero at (0, 2) sets `zeroRow[0]` and `zeroCol[2]`, and the zero at (2, 1) sets `zeroRow[2]` and `zeroCol[1]`.

```text
                 zeroCol:  F   T   T   F
 zeroRow[0] = T            0   0   0   0      whole row
 zeroRow[1] = F            5   0   0   8      only columns 1 and 2
 zeroRow[2] = T            0   0   0   0      whole row
```

| Row | Flagged? | Row after the second pass |
|---|---|---|
| 0 | yes | `[0, 0, 0, 0]` |
| 1 | no | `[5, 0, 0, 8]` |
| 2 | yes | `[0, 0, 0, 0]` |

#### Java code

```java title="Approach 3: row and column flags"
class Solution {
    public void setZeroes(int[][] matrix) {
        int m = matrix.length;
        int n = matrix[0].length;
        boolean[] zeroRow = new boolean[m];
        boolean[] zeroCol = new boolean[n];
        for (int r = 0; r < m; r++) {             // read only
            for (int c = 0; c < n; c++) {
                if (matrix[r][c] == 0) {
                    zeroRow[r] = true;
                    zeroCol[c] = true;
                }
            }
        }
        for (int r = 0; r < m; r++) {             // write only
            for (int c = 0; c < n; c++) {
                if (zeroRow[r] || zeroCol[c]) {
                    matrix[r][c] = 0;
                }
            }
        }
    }
}
```

#### Time complexity

**O(m · n) in every case**: two passes with constant work per cell, 80,000 cell visits at the limits.

#### Space complexity

**O(m + n) auxiliary**: at most 400 booleans.

#### The bridge to the next approach

> "Time is optimal now. What's left is m + n flags. Constant space means that the flags must live somewhere I already own, and the only thing I own is the matrix. Which cells can I give up? If row r is flagged, every cell of row r ends up as 0, including its first cell. So writing a 0 into `matrix[r][0]` as the flag for row r destroys nothing that would survive. The same holds for column c and `matrix[0][c]`."

> "So the first column can hold the row flags, and the first row can hold the column flags. A 0 means 'flagged', and unlike a sentinel, a 0 there is never a lie about that cell: it's a value the cell must get anyway."

### Approach 4: First row and first column as flags (recommended)

#### What I say out loud

> "`matrix[r][0]` becomes the flag for row r, and `matrix[0][c]` the flag for column c. There's one problem: the first row and first column are data too. Once I've written flags there, I can't tell whether a 0 in the first row was in the input or is a flag. So before I write any flag, I save two booleans: did the first row have a zero of its own, and did the first column?"

> "Then three steps, and the order matters. Flag from the inner cells. Clear the inner cells by reading the flags. And only at the end, when nobody needs the flags any more, clear the first row and the first column if their booleans say so."

#### Intuition

It is Approach 3 with the two arrays moved into the matrix:

```text
 corner   | col 1   col 2   col 3      ← matrix[0][c]: flag for column c
 ---------+----------------------
 row 1    |
 row 2    |     inner cells
   ↑
 matrix[r][0]: flag for row r

 firstRowZero, firstColZero: two booleans kept outside the matrix
```

There are m + n lines to flag, and the first row and first column together have only m + n − 1 cells. The corner would have to serve both row 0 and column 0. The two booleans take over exactly those two flags, so the corner is not used as a flag at all.

#### Algorithm

1. `firstRowZero` = does row 0 contain a 0? `firstColZero` = does column 0 contain a 0?
2. For every inner cell (r ≥ 1, c ≥ 1) that is 0, set `matrix[r][0] = 0` and `matrix[0][c] = 0`.
3. For every inner cell, if `matrix[r][0] == 0` or `matrix[0][c] == 0`, set it to 0.
4. If `firstRowZero`, clear row 0. If `firstColZero`, clear column 0.

#### Why it is correct

- **After step 2, for r ≥ 1, `matrix[r][0]` is 0 exactly when row r had an original zero.** Either the zero was in column 0, and the cell was 0 from the start, or it was an inner zero, and step 2 wrote it. For c ≥ 1, `matrix[0][c]` is 0 exactly when column c had one, for the same reason. Step 2 reads inner cells and writes only border cells, so it never sees its own zeros.
- **Step 3 decides every inner cell correctly.** It reads border cells and writes inner cells, so the flags stay intact during the whole step.
- **Step 4 decides the border.** A cell (0, c) with c ≥ 1 must be 0 when column c or row 0 had a zero. The first case is already done, since the flag itself is a 0. The second is `firstRowZero`. The same holds for (r, 0) with `firstColZero`. The corner must be 0 when row 0 or column 0 had a zero, and either boolean clears it.

**Why the booleans must be saved first.** After step 2, a 0 in row 0 can mean two different things: "row 0 had a zero" or "some column had a zero". The matrix no longer holds the difference, so it must be recorded earlier.

**Why the first row and column must be cleared last.** Clearing row 0 writes a 0 into every `matrix[0][c]`. As flags, these zeros say "clear every column". Step 3 must have finished reading by then.

**The 25-second version to say to the interviewer:**

> "A cell is cleared exactly when its row or column had a zero. I store the row facts in the first column and the column facts in the first row. That loses nothing, because a flagged line's border cell must become zero anyway. The first row and column need their own facts, so I save those in two booleans before writing any flag. Then I clear the inside while the flags are intact, and the border last. O(m · n) time, O(1) space."

#### Dry run

| Step | What happens | `matrix` after |
|---|---|---|
| 1 | row 0 has a 0 at (0, 2): `firstRowZero = true`; column 0 is 1, 5, 9: `firstColZero = false` | `[[1, 2, 0, 4], [5, 6, 7, 8], [9, 0, 11, 12]]` |
| 2 | inner zero at (2, 1): flag `matrix[2][0]` and `matrix[0][1]` | `[[1, 0, 0, 4], [5, 6, 7, 8], [0, 0, 11, 12]]` |
| 3 | row 2 is flagged; columns 1 and 2 are flagged; clear inner cells | `[[1, 0, 0, 4], [5, 0, 0, 8], [0, 0, 0, 0]]` |
| 4a | `firstRowZero` is true: clear row 0 | `[[0, 0, 0, 0], [5, 0, 0, 8], [0, 0, 0, 0]]` |
| 4b | `firstColZero` is false: leave column 0 alone | `[[0, 0, 0, 0], [5, 0, 0, 8], [0, 0, 0, 0]]` |

Column 2 was never flagged by step 2. Its zero is in row 0 itself, at the very place where its flag lives, so it was flagged from the start.

**The same input with each protection removed.** Each result comes from running the changed code. The correct answer is `[[0, 0, 0, 0], [5, 0, 0, 8], [0, 0, 0, 0]]`.

*Bug A: row 0 is cleared before the inner cells.*

| Step | `matrix` after |
|---|---|
| after flagging | `[[1, 0, 0, 4], [5, 6, 7, 8], [0, 0, 11, 12]]` |
| row 0 cleared too early | `[[0, 0, 0, 0], [5, 6, 7, 8], [0, 0, 11, 12]]` |
| inner cells cleared: column 3 now looks flagged | `[[0, 0, 0, 0], [5, 0, 0, 0], [0, 0, 0, 0]]` |

The 8 is lost. The flag of column 3 was 4, meaning "no", and clearing row 0 turned it into "yes".

*Bug B: the booleans are computed after flagging.*

| Step | `matrix` after |
|---|---|
| after flagging | `[[1, 0, 0, 4], [5, 6, 7, 8], [0, 0, 11, 12]]` |
| booleans read now: the flag at (2, 0) looks like data, so `firstColZero = true` | unchanged |
| inner cells cleared | `[[1, 0, 0, 4], [5, 0, 0, 8], [0, 0, 0, 0]]` |
| row 0 and column 0 cleared | `[[0, 0, 0, 0], [0, 0, 0, 8], [0, 0, 0, 0]]` |

The 5 is lost. Column 0 had no zero, only a flag for row 2.

*Bug C: no booleans, and the corner is the flag for both row 0 and column 0.*

| Step | `matrix` after |
|---|---|
| flagging from all cells: the zero at (0, 2) also writes the corner | `[[0, 0, 0, 4], [5, 6, 7, 8], [0, 0, 11, 12]]` |
| inner cells cleared | `[[0, 0, 0, 4], [5, 0, 0, 8], [0, 0, 0, 0]]` |
| the corner is 0, so both row 0 and column 0 are cleared | `[[0, 0, 0, 0], [0, 0, 0, 8], [0, 0, 0, 0]]` |

The 5 is lost again. One cell cannot say "row 0, but not column 0". That is why the first row and the first column need **separate** flags.

#### Java code

```java title="Approach 4: first row and column as flags (recommended)"
class Solution {
    public void setZeroes(int[][] matrix) {
        int m = matrix.length;
        int n = matrix[0].length;

        // 1. Save the border's own facts before any flag is written there.
        boolean firstRowZero = false;
        boolean firstColZero = false;
        for (int c = 0; c < n; c++) {
            if (matrix[0][c] == 0) firstRowZero = true;
        }
        for (int r = 0; r < m; r++) {
            if (matrix[r][0] == 0) firstColZero = true;
        }

        // 2. Read inner cells, write flags into the border.
        for (int r = 1; r < m; r++) {
            for (int c = 1; c < n; c++) {
                if (matrix[r][c] == 0) {
                    matrix[r][0] = 0;
                    matrix[0][c] = 0;
                }
            }
        }

        // 3. Read flags from the border, write inner cells.
        for (int r = 1; r < m; r++) {
            for (int c = 1; c < n; c++) {
                if (matrix[r][0] == 0 || matrix[0][c] == 0) {
                    matrix[r][c] = 0;
                }
            }
        }

        // 4. Nobody needs the flags any more: clear the border last.
        if (firstRowZero) {
            for (int c = 0; c < n; c++) matrix[0][c] = 0;
        }
        if (firstColZero) {
            for (int r = 0; r < m; r++) matrix[r][0] = 0;
        }
    }
}
```

#### Time complexity

**O(m · n) in every case.** Steps 2 and 3 visit (m − 1)(n − 1) inner cells each, and steps 1 and 4 add at most 2(m + n). At the limits that is about 80,000 cell visits.

#### Space complexity

**O(1) auxiliary**: two booleans and the loop counters. The flags use cells of the input, which the problem allows me to change.

## 5. Comparison table

m = rows, n = columns, z = number of zeros in the input. Nothing here uses hashing or randomness, so "expected" is the bound in terms of z and "worst case" is over all inputs.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Full copy | O(m · n + z · (m + n)) | O(m · n · (m + n)) | O(m · n) |
| 2. Marker proven absent | O(k · m · n + z · (m + n)), where k is the marker found | O((m · n)²) | O(1) |
| 3. Row and column flags | O(m · n) | O(m · n) | O(m + n) |
| 4. First row and column as flags | O(m · n) | O(m · n) | O(1) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Full copy | Follows the statement word for word | Most memory; repeats work for every zero | As the first correct idea |
| 2. Marker proven absent | O(1) space; shows how to repair the unsafe marker idea | Slow search in the worst case | When a known value range gives a free marker without a search |
| 3. Row and column flags | Short, fast, very hard to get wrong | 400 booleans at most | In production code, and as the step before Approach 4 |
| 4. First row and column as flags | O(m · n) time and O(1) space | The order of the steps matters | When constant space is asked for |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** describe Approach 3, then code Approach 4. The follow-up asks for constant space, and Approach 4 is Approach 3 with the flags moved. If the interviewer does not ask for constant space, Approach 3 is a complete answer that meets every requirement.

**Is it optimal?** Yes. In the worst case a correct algorithm must inspect essentially every cell, because an unread cell could be the only zero. So Ω(m · n) is a worst-case lower bound on time, and constant extra space cannot be improved.

**When another approach is better in practice:** Approach 3. It uses at most 400 booleans, it is easier to review, and the matrix never holds half-finished flags. I would choose it in real code unless memory were very tight.

**When to stop:** when Approach 4 is written in its four steps and traced on an input with a zero in the first row and another one inside. Merging loops or saving one boolean does not change any bound.

## 7. Interview script: code it and test it

### What I say while coding

> "Step 1, two short loops that only read: does row 0 have a zero, does column 0 have a zero. This has to come before anything is written."

> "Step 2 starts at row 1 and column 1. It reads the inside and writes the border. Step 3 has the same loops, but reads the border and writes the inside. In both steps, what I read and what I write never overlap."

> "Step 4, the border, last. I'll put a comment there, because it's the line someone might want to move up."

### Testing out loud

**Normal case:** `[[1, 2, 0, 4], [5, 6, 7, 8], [9, 0, 11, 12]]`, traced in Approach 4. Result `[[0, 0, 0, 0], [5, 0, 0, 8], [0, 0, 0, 0]]`, correct.

**Example 1:** both booleans are false. The middle zero flags (1, 0) and (0, 1). Step 3 clears the rest of row 1 and column 1. Step 4 does nothing. `[[1, 0, 1], [0, 0, 0], [1, 0, 1]]`, correct.

**Example 2:** both booleans are true, because of the corner. There is no inner zero, but (0, 3) is 0 from the start and flags column 3. Step 3 clears (1, 3) and (2, 3), and step 4 clears the border. `[[0, 0, 0, 0], [0, 4, 5, 0], [0, 3, 1, 0]]`, correct.

**Zero in the first row only:** `[[1, 0], [1, 1]]`. `firstRowZero` is true, `firstColZero` is false. Step 3 clears (1, 1), and step 4 clears row 0. `[[0, 0], [1, 0]]`, and the lower-left 1 survives. Correct.

**Zero in the first column only:** `[[1, 1], [0, 1]]`. The mirror image: `[[0, 1], [0, 0]]`, correct.

**Zero in the corner only:** `[[0, 1], [1, 1]]`. Both booleans are true. The flags (0, 1) and (1, 0) are 1, so (1, 1) stays. Step 4 clears the border: `[[0, 0], [0, 1]]`, correct.

**One row:** `[[1, 0, 3]]`. There are no inner cells, and `firstRowZero` is true: `[[0, 0, 0]]`. **One column:** `[[1], [0], [3]]`, the same with `firstColZero`: `[[0], [0], [0]]`. Correct.

**One cell:** `[[0]]` stays `[[0]]`, and `[[5]]` stays `[[5]]`.

**No zero, and all zeros:** `[[1, 2], [3, 4]]` is unchanged. `[[0, 0], [0, 0]]` stays all zero.

**Extreme values:** `[[-2147483648, 1], [2147483647, 0]]`. The zero flags (1, 0) and (0, 1). Result `[[-2147483648, 0], [0, 0]]`. The smallest `int` survives, because no value has a special meaning except 0.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Understand and clarify | 4 min | Only original zeros count; any `int`; result in place; memory as a second goal |
| Direct ideas | 5 min | Why one scan fails, the copy, why a fixed marker is unsafe |
| Row and column flags | 4 min | The rule "row or column has a zero", m + n booleans |
| Derive the O(1) version | 7 min | Where to store the flags, the shared corner, the order of the steps |
| Code | 8 min | Four commented steps |
| Test | 7 min | A zero in the first row plus an inner zero; one row; extreme values |
| Challenges and follow-ups | 10 min | One boolean instead of two, other in-place encodings |

### Where the time should go

- **Most attention:** saying what each border cell means at each step. Every bug in this problem comes from losing track of that.
- **Least attention:** the full copy. One sentence and its cost are enough.

### If you get stuck

1. Code Approach 3. It is correct, O(m · n), and meets the in-place requirement.
2. Ask where m + n yes/no answers could be stored in the matrix, and which cells will be 0 at the end anyway.
3. If the result has too many zeros, print the matrix after each step and look for a flag that was read as data, or data that was read as a flag.

## 9. Interviewer challenges

### About correctness

#### Why is it safe to overwrite the first row and column with flags?

**What they are testing:** whether you know that no data is lost.

**How to reason:** ask what the final value of an overwritten cell is.

**What I say:** "I write a 0 into `matrix[r][0]` only when row r contains a zero. Then all of row r must end up 0, including that cell. So I write its final value early. The only information that gets lost is whether that 0 was in the input, and that matters only for clearing column 0. That fact is in `firstColZero` before I write anything."

**Nuance:** this is the difference from a sentinel. A sentinel invents a new meaning for a value that may be real data. The flag uses 0 with the meaning it has anyway.

#### Why not use `Integer.MIN_VALUE` as a marker? It almost never occurs.

**What they are testing:** whether you respect the constraints or hope for friendly data.

**How to reason:** find an input that is allowed and breaks it.

**What I say:** "The constraints allow every `int`, so `[[-2147483648, 1], [1, 1]]` is a valid input. It has no zeros and must not change, but the clean-up pass turns the first cell into 0. A marker is safe only if it's outside the allowed range or checked to be absent, as in Approach 2."

**Nuance:** if the statement limited the values to −100 to 100, then 101 would be a safe marker. A `long[][]` or a boolean grid would also have room for a separate mark, but both cost O(m · n) memory.

### About the implementation

#### Can you do it with one boolean instead of two?

**What they are testing:** whether you understand the shared corner well enough to assign it to one line.

**How to reason:** there are m + n flags and m + n − 1 border cells, so exactly one flag must live outside. Let the corner belong to row 0.

**What I say:** "Yes. The corner is the flag for row 0, and one boolean holds column 0. Then the clearing has to run from the last row up to the first, so that row 0, with the column flags, is overwritten last. Within a row, column 0 comes last, since it holds the row's flag."

```java title="Variation: one boolean, clearing from the bottom up"
class Solution {
    public void setZeroes(int[][] matrix) {
        int m = matrix.length;
        int n = matrix[0].length;
        boolean firstColZero = false;
        for (int r = 0; r < m; r++) {
            if (matrix[r][0] == 0) firstColZero = true;   // read before row r is flagged
            for (int c = 1; c < n; c++) {
                if (matrix[r][c] == 0) {
                    matrix[r][0] = 0;                     // for r = 0 this is the corner
                    matrix[0][c] = 0;
                }
            }
        }
        for (int r = m - 1; r >= 0; r--) {                // row 0 last: it holds the flags
            for (int c = n - 1; c >= 1; c--) {
                if (matrix[r][0] == 0 || matrix[0][c] == 0) matrix[r][c] = 0;
            }
            if (firstColZero) matrix[r][0] = 0;
        }
    }
}
```

**Nuance:** clearing from the top down breaks it. On the traced input, row 0 is cleared first, and the result is `[[0, 0, 0, 0], [5, 0, 0, 0], [0, 0, 0, 0]]`, the same lost 8 as in Bug A. I prefer two booleans: one more variable, but the four steps can be explained separately.

#### Does storing flags in the input really count as O(1) space?

**What they are testing:** precise use of "auxiliary space".

**How to reason:** auxiliary space is memory beyond the input and output.

**What I say:** "Yes. I allocate two booleans and a few counters, whatever the size of the matrix. The flags reuse cells that I'm allowed to modify."

**Nuance:** there is a cost that the bound does not show. Between steps 2 and 4 the matrix is neither the input nor the result. If another thread could read it, or an exception could interrupt the method, Approach 3 would be safer, although it too writes the result cell by cell.

## 10. Follow-up questions the interviewer might ask

**"Return a new matrix and leave the input unchanged."**
Collect row and column flags from the input and write the result into a new matrix. O(m · n) time, O(m + n) auxiliary space besides the output.

**"The matrix is sparse, stored as a list of its non-zero cells."**
Now zeros are the common case. Count the non-zero cells per row and per column. A row contains a zero when its count is below n, and a column when its count is below m. Keep only the cells whose row and column are both completely non-zero. With s stored cells: O(s + m + n) time and O(m + n) space.

**"Rows arrive one at a time, and you can't keep the matrix in memory."**
The first row's result can depend on a zero in the last row, so one pass cannot produce the output. With two passes over the stream, collect the flags in the first and write the rows in the second: O(m · n) time and O(m + n) memory.

**"Cells are set to zero over time, and you are asked whether a given cell is cleared."**
Keep `zeroRow` and `zeroCol`. A new zero sets two flags in O(1), and a query reads two flags in O(1). If zeros can also be removed, store counts instead of booleans.

**"Clear only the four neighbours of each zero instead of the whole row and column."**
A row or column flag no longer describes the result, since every cell depends on its own neighbours. A boolean grid takes O(m · n) space. A rolling pair of saved rows is enough too, which brings it down to O(n) space, still in O(m · n) time.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Clearing while scanning.** Written zeros are taken for original ones. Example 1 becomes `[[1, 0, 0], [0, 0, 0], [0, 0, 0]]`, and Example 2 becomes all zeros.
- **Trusting a "rare" marker value.** Every `int` is allowed, so every fixed marker has an input that breaks it.
- **Reading "in place" as "O(1) space".** The requirement is that the result ends up in the given matrix. Constant space is the follow-up. Approach 3 is a valid answer to the main question.
- **Thinking that the corner can serve both lines.** There are m + n facts and m + n − 1 border cells.

### Implementation mistakes

Each wrong output below was produced by making the change and running the code.

> [!MISTAKE] Clearing the first row before the inner cells
> The column flags all become 0. Example 2 turns into all zeros instead of `[[0, 0, 0, 0], [0, 4, 5, 0], [0, 3, 1, 0]]`.

> [!MISTAKE] Computing the two booleans after flagging
> Flags are read as data. Example 1 becomes `[[0, 0, 0], [0, 0, 0], [0, 0, 1]]`.

> [!MISTAKE] Forgetting the last step
> The first row is used only as flags and never cleared for its own zero. `[[1, 0], [1, 1]]` becomes `[[1, 0], [1, 0]]` instead of `[[0, 0], [1, 0]]`.

- **Starting the loops of step 3 at 0.** When the corner is 0, row 0 is cleared first, and its flags are gone. Example 2 becomes all zeros. Start at row 1 and column 1.
- **Copying with `matrix.clone()` in Approach 1.** It copies only the outer array, so both variables share the same rows, and the "copy" changes with the matrix. Clone each row.
- **Assigning a new matrix to the parameter.** `matrix = result` changes only the local variable. The caller sees no change.

## 12. Pattern recognition

**The pattern:** in-place marking. Collect the facts first, then write. When extra memory is not allowed, store the facts in cells of the input whose final value is already known.

**Signals in the problem statement:**

- "In place", with an update that depends on the original values of other cells.
- A cell's result depends on a whole row or column, so there are few distinct facts.
- A follow-up that asks for constant space after a direct O(m + n) solution.

**Related problems in this list:**

- [[nc-first-missing-positive|First Missing Positive]]: also stores yes/no answers in the input array to reach O(1) space.
- [[nc-rotate-image|Rotate Image]]: an in-place matrix change where the order of the writes protects data still needed.
- [[nc-valid-sudoku|Valid Sudoku]]: one set of facts per row and per column, as in Approach 3.
- [[nc-spiral-matrix|Spiral Matrix]]: a matrix problem where thin shapes, one row or one column, find the bugs.

**Takeaway:** before you overwrite a cell, know what it means at this step and who still needs its old meaning. Save what would be lost, and destroy the flags only after their last reader.

## 13. 60-second revision card

**Key insight:** a cell becomes 0 exactly when its row or its column had an original 0. These m + n facts fit into the first column and first row, plus two booleans.

**Invariant:** between flagging and the last step, for r, c ≥ 1, `matrix[r][0] == 0` means "row r had a zero" and `matrix[0][c] == 0` means "column c had a zero".

**Complexity:** O(m · n) time, O(1) auxiliary space. With two boolean arrays: the same time, O(m + n) space.

**Code skeleton:**

```java title="First row and column as flags" fragment="public void setZeroes(int[][] a)"
int m = a.length, n = a[0].length;
boolean row0 = false, col0 = false;
for (int c = 0; c < n; c++) if (a[0][c] == 0) row0 = true;       // 1. save
for (int r = 0; r < m; r++) if (a[r][0] == 0) col0 = true;
for (int r = 1; r < m; r++)                                      // 2. flag
    for (int c = 1; c < n; c++)
        if (a[r][c] == 0) { a[r][0] = 0; a[0][c] = 0; }
for (int r = 1; r < m; r++)                                      // 3. clear the inside
    for (int c = 1; c < n; c++)
        if (a[r][0] == 0 || a[0][c] == 0) a[r][c] = 0;
if (row0) for (int c = 0; c < n; c++) a[0][c] = 0;               // 4. border last
if (col0) for (int r = 0; r < m; r++) a[r][0] = 0;
```

**Main traps:**

- Save both booleans before writing any flag.
- Clear the first row and first column last.
- The corner cannot be the flag for both row 0 and column 0.
- No fixed marker value is safe: every `int` can be in the input.

**What to say in one breath:** "A cell is cleared if its row or column had a zero. I keep those facts in the first column and first row, save the border's own two facts in booleans first, clear the inside from the flags, and clear the border last. O(m · n) time, O(1) extra space."
