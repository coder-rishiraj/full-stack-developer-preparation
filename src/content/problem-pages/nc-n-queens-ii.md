---
problemId: nc-n-queens-ii
title: N-Queens II
source: neetcode
sourceUrl: https://leetcode.com/problems/n-queens-ii/
difficulty: hard
patterns: [backtracking, bit-manipulation, recursion]
relatedLessons: [a9-n-queens, a13-bitmasking, a13-set-bit, a9-pruning, a1-recursion]
companies: []
timeToSolve: 35
---

## 1. Problem restatement

You have a chessboard with n rows and n columns, and n queens. Two queens attack each other if they stand in the same row, in the same column or on a common diagonal.

Return in how many different ways all n queens can be placed so that no two attack each other. Only the number is asked for, not the boards.

**Example 1**

- Input: `n = 4`
- Output: `2`
- Why: there are two placements, and each is the mirror image of the other.

```text
. Q . .        . . Q .
. . . Q        Q . . .
Q . . .        . . . Q
. . Q .        . Q . .
```

**Example 2**

- Input: `n = 1`
- Output: `1`
- Why: one queen on the only square. There is nobody to attack.

**What the problem statement guarantees**

- 1 ≤ n ≤ 9.

## 2. Practice first: try it before reading on

If you have not solved this problem yet, stop here and try it. Everything below this section stays hidden until you ask for it.

**How to practise**

1. Set a timer for 35 minutes and talk out loud.
2. Find the two boards for n = 4 by hand, and convince yourself that there is none for n = 3.
3. Write a version that works, even if it is slow. Check n = 1 to 6: the answers are 1, 0, 0, 2, 10, 4.
4. Then count how many partial boards your program looks at for n = 8, and think about what you could store in a smarter way.

> [!HINT] Hint 1: a small nudge
> You only need a number. Which facts about the queens placed so far do you need in order to place the next one? You may need less than the whole board.

> [!HINT] Hint 2: the kind of tool you need
> Fill the board row by row with a method that calls itself, and refuse attacked squares at once. For the current row, "which columns are attacked" is a list of n yes/no answers. Such a list fits into the bits of one `int`.

> [!HINT] Hint 3: almost the whole plan
> Keep three numbers: attacked by a column, by a diagonal that moves left, by a diagonal that moves right. The free squares are the bits that are 0 in all three. Take the free bits one at a time. For the next row, add the new queen to all three numbers, and shift the two diagonal numbers by one place, one to the left and one to the right.

**Check yourself before revealing the walkthrough**

- [ ] My answers for n = 1 to 9 are 1, 0, 0, 2, 10, 4, 40, 92, 352
- [ ] I can say how many partial boards my program visits for n = 8
- [ ] I can explain why the diagonals move by one column per row
- [ ] I have an idea how a mirror could save half of the work, and what goes wrong when n is odd

## 3. Interview script: understand the problem (≈3 min)

**Me:** I place n queens on an n × n board so that none attacks another, and return the number of ways. Are mirrored or rotated boards different ways?

**Interviewer:** Yes. Every different board counts.

**Me:** Then the two boards for n = 4 count as two, although one is the mirror image of the other. What is the range of n?

**Interviewer:** 1 to 9.

**Me:** So n = 2 and n = 3 are allowed inputs. For n = 2, any two squares attack each other. For n = 3, I put a queen into the first row:

> Column 0: in row 1 only column 2 is left, and then row 2 has no free square.
>
> Column 1: she attacks all three squares of row 1.
>
> Column 2: the mirror image of column 0.

**Me:** So the answer is 0 in both cases. That's a legal result, not an error?

**Interviewer:** Correct, return 0.

**Me:** And I never have to output a board. That matters, because then I only have to remember what the queens attack, not where they stand.

**Interviewer:** Good observation. Show me a simple version first.

### Given constraints

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ n ≤ 9 | A factorial search is possible: 9! = 362,880. But 9^9, about 387 million, is slow, and choosing 9 of 81 squares gives 260,887,834,350 combinations. |
| The answer is a number | It is at most 352, so an `int` is enough. No boards have to be built. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Mirrored and rotated boards count separately | I count all boards. If I use symmetry to save time, I must multiply back. |
| No solution means 0 | n = 2 and n = 3 need no special case. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The method may be called several times on the same object | I set up all state inside the method, so nothing is left over from an earlier call. |

### Edge cases I will keep in mind

- n = 1: the smallest board, answer 1.
- n = 2 and n = 3: no solution.
- n = 4: the first size after that with solutions.
- Odd n, such as 5: a middle column exists. That matters for symmetry.
- n = 9: the largest input, 352.

## 4. Think out loud: from first idea to best solution

> "I can start from permutations: one queen per row and one per column. That leaves the diagonals, which I check at the end. Then I check earlier, then I check faster, and then I squeeze all marks of a row into the bits of an `int`. The last step uses that the board has a mirror."

### Approach 1: Try every order of the columns

#### What I say out loud

> "n queens in n rows: each row has one. n queens in n columns: each column has one. So a solution is an order of the columns 0 to n − 1, one for each row. I generate all n factorial orders and test the diagonals of each. For n = 9 that's 362,880 orders."

#### Intuition

Write down the column of the queen in each row. For n = 4, the left board of Example 1 is `[1, 3, 0, 2]`. Since no column may repeat, the list is a **permutation**: each number from 0 to n − 1 appears exactly once. (See [[nc-permutations|Permutations]].)

Two queens of such a list can only attack each other on a diagonal. On a diagonal, one step down is always one step sideways. So two queens share one if their distance in rows equals their distance in columns.

#### Algorithm

1. `place(row, n)` tries all columns that no earlier row has used. It marks the column, calls itself for the next row, and removes the mark.
2. When all n rows are filled, compare every pair of queens. Return 1 if no pair shares a diagonal, else 0.
3. Add up the results.

#### Why it is correct

- **Only valid boards count:** rows and columns differ by construction, and every pair is checked for a diagonal.
- **None is missed:** a valid board has one queen per row and per column, so it is one of the n! orders.
- **None counts twice:** different orders are different boards.

#### Dry run

n = 4. There are 24 orders. Here they are, grouped by the column of the first queen.

| First queen | Orders, in the order of the program | Without a shared diagonal |
|---|---|---|
| column 0 | 0123, 0132, 0213, 0231, 0312, 0321 | none |
| column 1 | 1023, 1032, 1203, 1230, 1302, 1320 | **1302** |
| column 2 | 2013, 2031, 2103, 2130, 2301, 2310 | **2031** |
| column 3 | 3012, 3021, 3102, 3120, 3201, 3210 | none |

The answer is 2. Notice 0123 and 0132: both begin with queens in (0, 0) and (1, 1), which attack each other. The program finds that out twice.

#### Java code

```java title="Approach 1: all orders of the columns, checked at the end"
class Solution {
    private int[] queenCol;                      // queenCol[r] = column of the queen in row r
    private boolean[] colUsed;

    public int totalNQueens(int n) {
        queenCol = new int[n];
        colUsed = new boolean[n];
        return place(0, n);
    }

    private int place(int row, int n) {
        if (row == n) {
            return peaceful(n) ? 1 : 0;          // the diagonals are checked only now
        }
        int total = 0;
        for (int col = 0; col < n; col++) {
            if (colUsed[col]) continue;
            queenCol[row] = col;
            colUsed[col] = true;
            total += place(row + 1, n);
            colUsed[col] = false;
        }
        return total;
    }

    private boolean peaceful(int n) {
        for (int lower = 1; lower < n; lower++) {
            for (int upper = 0; upper < lower; upper++) {
                if (Math.abs(queenCol[lower] - queenCol[upper]) == lower - upper) return false;
            }
        }
        return true;
    }
}
```

#### Time complexity

**O(n! · n²)**: n! full boards, with up to n(n − 1)/2 pairs each. For n = 9 I counted 362,880 full boards, 986,410 calls and 1,815,826 compared pairs. So a check stops after about five pairs on average. This is fast enough for n ≤ 9.

#### Space complexity

**O(n)**: two arrays of length n, and at most n + 1 open calls.

#### The bridge to the next approach

> "The waste is in the late check. If the first two queens attack each other, for n = 9 there are 7! = 5,040 ways to fill the other rows, and I reject them one by one. The information was there after two rows. So I should check a queen when I place her."

### Approach 2: Refuse a square that is attacked

#### What I say out loud

> "Before placing a queen in a row, I compare the square with all queens above. If one attacks it, I skip it. More queens can't repair a conflict, so nothing is lost."

#### Intuition

A partial board with a conflict has no valid completion. Cutting it off removes the whole part of the search below it. This is called **pruning**. (See [[a9-pruning|Pruning]].)

Here is the left half of the search for n = 4. An entry such as `row 1: 3` means column 3 in row 1.

```mermaid title="n = 4, first queen in column 0 or 1. X: the row has no free square"
flowchart TD
    S["empty board"] --> A["row 0: 0"]
    S --> B["row 0: 1"]
    A --> C["row 1: 2"]
    A --> D["row 1: 3"]
    C --> X1["X: row 2 is fully attacked"]
    D --> E["row 2: 1"]
    E --> X2["X: row 3 is fully attacked"]
    B --> F["row 1: 3"]
    F --> G["row 2: 0"]
    G --> H["row 3: 2, solution"]
```

The first queen in the corner looks fine at first, and both ways below her end without a solution. The other half, with the columns 2 and 3, is the mirror image. Keep that in mind for Approach 5.

#### Algorithm

1. `place(row, n, queenCol)`: if `row` is n, return 1.
2. For each column: compare with the queens in the rows above. Skip the square if a queen has the same column, or if the row distance equals the column distance.
3. Otherwise store the column, and add the result for the next row.

#### Why it is correct

**Invariant** (true whenever a call starts): the queens in the rows above do not attack each other. A queen is placed only on a square that nobody attacks, so the invariant also holds one row further down. At `row == n` it says that the whole board is valid.

A skipped square would create a pair that attacks each other, and this pair would stay on every board below. So no solution is skipped.

#### Dry run

n = 4, from the first queen in column 1 to the first solution.

| Row | Column | Attacked by the queen in | Action | queenCol |
|---|---|---|---|---|
| 0 | 1 | | place | 1 |
| 1 | 0 | row 0, diagonal | skip | 1 |
| 1 | 1 | row 0, column | skip | 1 |
| 1 | 2 | row 0, diagonal | skip | 1 |
| 1 | 3 | | place | 1 3 |
| 2 | 0 | | place | 1 3 0 |
| 3 | 0 | row 2, column | skip | 1 3 0 |
| 3 | 1 | row 0, column | skip | 1 3 0 |
| 3 | 2 | | place, return 1 | 1 3 0 2 |
| 3 | 3 | row 1, column | skip | 1 3 0 |

After that, the calls go back. Row 2 finds its other three columns attacked, and row 0 moves on to column 2. The whole search for n = 4 makes 17 calls instead of 65.

#### Java code

```java title="Approach 2: compare with the queens above before placing"
class Solution {
    public int totalNQueens(int n) {
        return place(0, n, new int[n]);
    }

    /** Rows 0 to row - 1 are filled without a conflict. */
    private int place(int row, int n, int[] queenCol) {
        if (row == n) {
            return 1;                            // every queen was checked when it was placed
        }
        int total = 0;
        for (int col = 0; col < n; col++) {
            if (attacked(row, col, queenCol)) continue;
            queenCol[row] = col;
            total += place(row + 1, n, queenCol);
        }
        return total;
    }

    private boolean attacked(int row, int col, int[] queenCol) {
        for (int upper = 0; upper < row; upper++) {
            int across = Math.abs(col - queenCol[upper]);
            if (across == 0 || across == row - upper) return true;
        }
        return false;
    }
}
```

#### Time complexity

**O(n! · n²)** as an upper bound: the search visits at most the partial boards of Approach 1, fewer than 3 · n! of them, with n columns each and up to n comparisons per column. The real numbers are far smaller: 2,057 calls for n = 8, and 8,394 for n = 9, instead of 986,410. For n = 9 there are 243,009 comparisons with earlier queens.

#### Space complexity

**O(n)**: one array, and at most n + 1 open calls.

#### The bridge to the next approach

> "The number of calls is small now. What repeats is the loop over the earlier queens. For each square I ask every queen above whether she attacks it. I could ask the lines instead: is this column taken, is this diagonal taken? For that, every diagonal needs a number."

### Approach 3: Marks for columns and diagonals

#### What I say out loud

> "All squares on a diagonal going down to the right have the same row minus column. Going down to the left, row plus column stays the same. So I keep three boolean arrays, and one square needs three look-ups, however many queens there are."

#### Intuition

A queen on (row, col) blocks three lines in the rows below her. Here is the queen on (0, 1), with n = 4:

```text
          col 0  1  2  3
row 0         .  Q  .  .       row - col = -1,  row + col = 1
row 1         /  |  \  .       (1, 0): sum 1    (1, 2): difference -1
row 2         .  |  .  \       (2, 3): difference -1
row 3         .  |  .  .
```

The marks `/` lie on the sum 1, the marks `\` on the difference −1. The differences go from −(n − 1) to n − 1. Adding n − 1 turns them into the indices 0 to 2n − 2.

#### Algorithm

1. Create `colUsed` with n entries, `downUsed` and `upUsed` with 2n − 1 entries.
2. In each row, skip a column if one of its three marks is set.
3. Otherwise set the three marks, call the next row, and clear them again.

#### Why it is correct

A square is attacked exactly when its column or one of its two diagonals contains a queen from above. When a call starts, the marks describe exactly the queens above, because each call clears what it has set. So this approach refuses the same squares as Approach 2 and visits the same partial boards.

#### Dry run

n = 4, the same part of the search. `down` is row − col + 3, `up` is row + col.

| Square | down | up | Blocked by | Action |
|---|---|---|---|---|
| (0, 1) | 2 | 1 | | set column 1, down 2, up 1 |
| (1, 0) | 4 | 1 | up 1 | skip |
| (1, 1) | 3 | 2 | column 1 | skip |
| (1, 2) | 2 | 3 | down 2 | skip |
| (1, 3) | 1 | 4 | | set column 3, down 1, up 4 |
| (2, 0) | 5 | 2 | | set column 0, down 5, up 2 |
| (3, 0) | 6 | 3 | column 0 | skip |
| (3, 1) | 5 | 4 | column 1, down 5, up 4 | skip |
| (3, 2) | 4 | 5 | | set, all rows filled: **1**; clear column 2, down 4, up 5 |
| (3, 3) | 3 | 6 | column 3 | skip; back to row 2, clear column 0, down 5, up 2 |

#### Java code

```java title="Approach 3: boolean arrays for columns and diagonals"
class Solution {
    private int n;
    private boolean[] colUsed, downUsed, upUsed;

    public int totalNQueens(int n) {
        this.n = n;
        colUsed = new boolean[n];
        downUsed = new boolean[2 * n - 1];       // "\" diagonals, number row - col + n - 1
        upUsed = new boolean[2 * n - 1];         // "/" diagonals, number row + col
        return place(0);
    }

    private int place(int row) {
        if (row == n) return 1;
        int total = 0;
        for (int col = 0; col < n; col++) {
            int down = row - col + n - 1, up = row + col;
            if (colUsed[col] || downUsed[down] || upUsed[up]) continue;
            colUsed[col] = downUsed[down] = upUsed[up] = true;
            total += place(row + 1);
            colUsed[col] = downUsed[down] = upUsed[up] = false;
        }
        return total;
    }
}
```

#### Time complexity

**O(n! · n)** as an upper bound: the same calls as in Approach 2, with n columns each and constant work per column. For n = 9 there are 8,394 calls and 72,378 tested squares.

#### Space complexity

**O(n)**: three arrays with 5n − 2 entries together, and at most n + 1 open calls.

#### The bridge to the next approach

> "Of the 72,378 tested squares, only 8,393 get a queen. The others are looked at and refused. I'd like to jump straight to the free squares. For one row I need n yes/no values: attacked or not. That fits into the bits of a single `int`. And with bit operations I get all free squares of a row in one step."

### Approach 4: One bit per column (recommended)

#### What I say out loud

> "I keep three `int`s for the current row. Bit c says whether column c is attacked: by a column, by a diagonal going left, or by a diagonal going right. OR them together, flip, and the 1 bits are the free squares. When I go one row down, columns stay where they are, and the diagonals move by one place. That's a shift. And since I pass the numbers as parameters, there is nothing to undo."

#### Intuition

A number used as a row of yes/no values is called a **bitmask**. (See [[a13-bitmasking|Bitmasking]].) Column 0 is the lowest bit, so in the binary notation it stands on the right. The board looks mirrored, which does not matter for counting.

Take the queen on column 1, and watch the lines she attacks in the rows below, for n = 4:

```text
column:      3 2 1 0
row 0        . . Q .      queen  = 0010

row 1        . / | \      cols   = 0010      the same column
             0 1 1 1      left   = 0100      0010 shifted left by one
                          right  = 0001      0010 shifted right by one
                          free   = 1000      only column 3

row 2        / . | .      cols   = 0010      still the same column
             1 0 1 0      left   = 1000      shifted once more
                          right  = 0000      the bit has left the board
```

No diagonal numbers and no offsets: the marks always belong to the row that we are looking at, and shifting moves them to the next row.

Three small tricks:

- `(1 << n) - 1` is a number with n ones: all columns. I call it `full`.
- `full & ~(cols | left | right)` are the free squares. The `&` with `full` throws away bits beyond the board.
- `free & -free` is the lowest 1 bit of `free`. In two's complement, `-free` agrees with `free` at the lowest 1 and the zeros below it, and is the opposite everywhere above. For `free` = 1100 it gives 0100.

#### Algorithm

1. Start with `place(full, 0, 0, 0)`.
2. If `cols == full`, all n queens are placed: return 1.
3. Compute `free`.
4. While `free` is not 0: take the lowest 1 bit as `queen`, and remove it from `free`.
5. Call the next row with `cols | queen`, `(left | queen) << 1` and `(right | queen) >> 1`. Add the result.

#### Why it is correct

**Invariant:** when a call starts, r = the number of 1 bits in `cols` is the number of the current row. Among the lowest n bits, bit c of `cols`, `left` or `right` is 1 exactly if a queen above attacks (r, c) along the column, a left-going or a right-going diagonal.

- It is true at the start: no queens, all zero.
- One step down: a queen on column c in row r attacks column c, c + 1 and c − 1 in row r + 1. An older diagonal that passes column d in row r passes d + 1 or d − 1 in row r + 1. Adding the queen first and then shifting does both at the same time.
- Bits that `<<` moves beyond column n − 1 never come back, because `left` is only ever shifted left. The mask `full` hides them. Bits that `>>` moves below column 0 disappear.

So `free` contains exactly the squares that Approach 3 accepts. Each one is tried once, because its bit is removed from `free`.

**Each complete board counts once:** each row adds one bit to `cols`, so `cols == full` holds after exactly n rows.

**No undo is needed:** the three numbers are parameters. Each call has its own copies, and a deeper call cannot change them.

**The 20-second version to say to the interviewer:**

> "The three masks describe the attacked columns of the current row. The free bits are the squares where a queen can stand, and I try each once. For the next row I add the queen and shift the diagonals by one. So the masks are right again. A conflict can't be repaired later, so skipping attacked squares loses nothing. When all n column bits are set, I have one complete board."

#### Dry run

n = 4, the same branch: first queen on column 1.

| Row | cols | left | right | free | Queen taken |
|---|---|---|---|---|---|
| 0 | 0000 | 0000 | 0000 | 1110 (0001 is done) | 0010 |
| 1 | 0010 | 0100 | 0001 | 1000 | 1000 |
| 2 | 1010 | 1 1000 | 0100 | 0001 | 0001 |
| 3 | 1011 | 11 0010 | 0010 | 0100 | 0100 |
| 4 | 1111 | 110 1100 | 0011 | not computed | `cols == full`: return **1** |

In row 0 the bits are taken from the lowest one up. 0001 was finished before. After 0010 is taken, `free` is 1100.

The space in `left` marks the border of the board: digits to the left of it lie outside and are ignored. In row 2, `left` is 1 1000. The first queen's diagonal has reached column 3, and the second queen's diagonal has left the board.

After the return, the call for row 3 still has its own `cols` = 1011, and its `free` is empty. It returns 1, and so do the calls above it. Row 0 continues with 0100. This undo happened without a single line of code.

#### Java code

```java title="Approach 4: three bitmasks (recommended)"
class Solution {
    public int totalNQueens(int n) {
        return place((1 << n) - 1, 0, 0, 0);
    }

    /** In cols, left and right, bit c is 1 if column c of the current row is attacked. */
    private int place(int full, int cols, int left, int right) {
        if (cols == full) return 1;              // every column has its queen
        int total = 0;
        int free = full & ~(cols | left | right);
        while (free != 0) {
            int queen = free & -free;            // the lowest free square
            free ^= queen;                       // done with it
            total += place(full, cols | queen, (left | queen) << 1, (right | queen) >> 1);
        }
        return total;
    }
}
```

#### Time complexity

**O(n!)** as an upper bound: the number of calls is below 3 · n!, as before, and each call now costs a constant amount of work apart from the calls it makes. For n = 9 I counted 8,394 calls and 8,393 taken bits. Not a single attacked square is looked at individually.

#### Space complexity

**O(n)**: at most n + 1 open calls with a few numbers each. No arrays.

#### The bridge to the next approach

> "Each call is about as cheap as it gets. What's left is the number of calls. The tree for n = 4 had a left half and a right half that were mirror images. If I know the count for one half, I know the other one without searching."

### Approach 5: Search only half of the first row

#### What I say out loud

> "Mirror a solution from left to right, and it's a solution again. The first queen moves from column c to column n − 1 − c. So the solutions with the first queen in the left half and in the right half are equally many. I count one half and double it. If n is odd, the middle column is its own mirror image, so I count it once, without doubling."

#### Intuition

For n = 5, each number is the count of solutions with the first queen in this column:

```text
column            4   3   2   1   0
solutions         2   2   2   2   2        sum: 10

counted                       2   2        half = 4, doubled: 8
middle, once              2                 8 + 2 = 10
```

The middle column must not be doubled. If the first queen stands there, the mirror image also has its first queen there. So these solutions are already complete: the search below the middle column finds a board and its mirror image.

For n = 8 the counts are 4, 8, 16, 18, 18, 16, 8, 4. For n = 9 they are 28, 30, 47, 44, 54, 44, 47, 30, 28. The symmetry is there, and the counts themselves differ.

#### Algorithm

1. For each column c from 0 to n/2 − 1 (rounded down), start the search with the first queen there. Add up the results as `half`.
2. `total` = 2 · `half`.
3. If n is odd, add the result for the middle column n/2 once.

#### Why it is correct

- **The mirror keeps solutions valid:** it sends column c to n − 1 − c. Different columns stay different, and the distance between two columns does not change. So no new attack appears.
- **It pairs up the boards:** mirroring twice gives the original board. So it matches each solution with first queen in column c to exactly one with first queen in column n − 1 − c. The two groups have the same size.
- **Nothing is left out:** for even n, the columns 0 to n/2 − 1 and their mirror images are all columns. For odd n, exactly one column is missing, the middle one. It is added separately.

#### Dry run

n = 5, so `full` = 11111. Each line is one start in row 0.

| First queen | cols, left, right for row 1 | Free in row 1 | Solutions found | half | total |
|---|---|---|---|---|---|
| 00001 | 00001, 00010, 00000 | 11100 | 2 | 2 | |
| 00010 | 00010, 00100, 00001 | 11000 | 2 | 4 | |
| doubling | | | | 4 | 8 |
| 00100 (middle) | 00100, 01000, 00010 | 10001 | 2 | | 10 |

In the first line, the free bit 10000 leads to a dead end, and 00100 and 01000 give one solution each.

#### Java code

```java title="Approach 5: half of the first row, doubled"
class Solution {
    public int totalNQueens(int n) {
        int full = (1 << n) - 1;
        int half = 0;
        for (int col = 0; col < n / 2; col++) {  // first queen in the right half (low bits)
            int queen = 1 << col;
            half += place(full, queen, queen << 1, queen >> 1);
        }
        int total = 2 * half;                    // each of them has a mirror image
        if (n % 2 == 1) {                        // the middle column is its own mirror image
            int queen = 1 << (n / 2);
            total += place(full, queen, queen << 1, queen >> 1);
        }
        return total;
    }

    private int place(int full, int cols, int left, int right) {
        if (cols == full) return 1;
        int total = 0;
        int free = full & ~(cols | left | right);
        while (free != 0) {
            int queen = free & -free;
            free ^= queen;
            total += place(full, cols | queen, (left | queen) << 1, (right | queen) >> 1);
        }
        return total;
    }
}
```

#### Time complexity

**O(n!)** as an upper bound, with about half the calls: 1,028 instead of 2,057 for n = 8, and 4,703 instead of 8,394 for n = 9. For n = 9 it is a little more than half, because the middle column is searched completely.

#### Space complexity

**O(n)**: at most n open calls, since the first row is handled by the loop.

## 5. Comparison table

Nothing depends on chance, so the expected time is the same as the worst case. For Approaches 2 to 5 the bound is far above the real work, and no simple formula for the number of calls is known.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Every order of the columns | O(n! · n²) | O(n! · n²) | O(n) |
| 2. Refuse attacked squares | O(n! · n²), far less in practice | O(n! · n²) | O(n) |
| 3. Marks for columns and diagonals | O(n! · n), far less in practice | O(n! · n) | O(n) |
| 4. One bit per column | O(n!), far less in practice | O(n!) | O(n) |
| 5. Half of the first row | O(n!), about half of Approach 4 | O(n!) | O(n) |

Counted with counters in the code:

| Approach | Calls, n = 8 | Calls, n = 9 | Work inside the calls, n = 9 |
|---|---|---|---|
| 1 | 109,601 | 986,410 | 1,815,826 compared pairs |
| 2 | 2,057 | 8,394 | 243,009 compared pairs |
| 3 | 2,057 | 8,394 | 72,378 tested squares |
| 4 | 2,057 | 8,394 | 8,393 taken bits |
| 5 | 1,028 | 4,703 | 4,698 taken bits |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Every order of the columns | Built from a standard problem | Builds boards that are lost after two rows | As a start, or to test the others |
| 2. Refuse attacked squares | Very few places for a bug; no undo | A loop over the earlier queens for each square | When bits and offsets feel risky |
| 3. Marks | Constant work per square; easy to extend to printing boards | Index arithmetic, three marks to undo | When the positions are needed too |
| 4. One bit per column | Shortest code, no undo, no wasted squares | Needs an explanation of the shifts | The answer for counting |
| 5. Half of the first row | Half of the calls | The odd case is easy to get wrong | As a follow-up, or for larger n |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 4, if you are comfortable with bits. It is about ten lines, and it has no undo step that could be forgotten. Say Approach 3 first, because its three marks explain the three masks.

**If bits make you nervous:** give Approach 3. For n ≤ 9 the difference in running time is not noticeable. A correct answer with arrays beats a wrong one with shifts.

**Is it optimal?** The search is not proved to be the fastest possible. No simple formula for these counts is known, so people compute them by searching, and with better tricks for large n.

**When to stop:** after Approach 4. Explain the mirror idea in two sentences, including the odd case. Write it down only if the interviewer wants it.

## 7. Interview script: code it and test it

### What I say while coding

> "`full` has n ones. I pass it along, so that the method needs no fields."

> "The base case is `cols == full`. Every queen adds one column bit, so this happens exactly after n queens."

> "Free squares: not in any of the three masks, and inside the board. The `& full` is not optional, because `~` also turns on all bits above the board."

> "I take the lowest free bit with `free & -free`, and I clear it before the recursive call. Otherwise the loop would never end."

> "First add the queen, then shift. The new queen's diagonals must move as well."

### Testing out loud

**Normal case, n = 4:** the branch from the dry run gives 1. First queen 0100 gives the mirror image, 1. The first queens 0001 and 1000 give 0. Total 2, with 17 calls. Correct.

**n = 1:** `full` = 1. `free` = 1, take it, `cols` = 1 = `full`, return 1. Correct, with 2 calls.

**n = 2:** `full` = 11. Queen 01: `left` = 10, so `cols | left` = 11, nothing free, 0. Queen 10: `right` = 01, again nothing free, 0. Returns 0.

**n = 3:** queen 001 leaves only 100 free in row 1. Then `cols` = 101, `left` = 1100 and `right` = 010. Column 1 is blocked, so row 2 has no free square. Queen 010 blocks all of row 1. Queen 100 is the mirror image of the first case. Returns 0, after 6 calls.

**Odd n, n = 5:** returns 10. Approach 4 has no special case for it. Approach 5 computes 2 · 4 + 2.

**Largest input, n = 9:** returns 352, after 8,394 calls. The recursion is 10 calls deep. `left` is shifted nine times at most and starts below 2^9, so it stays far below the limit of an `int`.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | Mirrored boards count, 0 is a legal answer, only the number |
| Small cases by hand | 4 min | n = 3 has none, n = 4 has two |
| Permutations, early check | 6 min | Why a conflict is final, how many boards that saves |
| Marks, then masks | 8 min | Names for the diagonals, why they shift by one |
| Code | 7 min | About ten lines |
| Trace and test | 7 min | One branch of n = 4 in binary, n = 1, n = 2 |
| Symmetry and follow-ups | 10 min | Even and odd n, larger n |

**Where the time should go:** drawing one queen and her attacked squares in the next two rows. The shifts follow from this picture.

**If you get stuck:**

1. Write the version with a loop over the earlier queens. It is correct and fast enough for n ≤ 9. Improve it afterwards.
2. If the shifts confuse you, draw the bits of row r and row r + 1 below each other for one queen.
3. If the count is too large, one of the lines is not checked. If it is too small, look for something that is not undone, or for a bit that is taken away too early.
4. Compare with 1, 0, 0, 2, 10, 4. A wrong shift shows up at n = 4 at the latest.

## 9. Interviewer challenges

### About the bitmask solution

#### Why is there no undo step?

**What they are testing:** whether you know the difference between shared state and parameters.

**How to reason:** ask who else can see a change.

**What I say:** "The arrays in the earlier version are shared by all calls. So a call has to clean up before it returns. The masks are `int` parameters. Java passes a copy of the value, so the next row works on its own numbers. When it returns, my numbers are what they were."

**Nuance:** `free` does change inside a call, but it is a local variable that only this call uses. The undo has not disappeared by magic: each call pays for it with copies of three numbers.

#### The left mask grows with every row. Can it overflow?

**What they are testing:** whether you think about the bits outside the board.

**How to reason:** find the highest bit that can ever be set.

**What I say:** "A queen is at most at bit n − 1, and her bit is shifted at most n times. So the highest bit is below 2n, which is bit 17 for n = 9. An `int` has room for n up to 15 without any of these bits reaching the sign bit. And even bits that are lost at the top would do no harm, because they lie outside the board."

**Nuance:** I could also write `((left | queen) << 1) & full` to keep the number small. It is one more operation per call and changes nothing in the result. For the right mask the question does not come up, since it only gets smaller.

### About complexity

#### You say O(n!). Is that the real running time?

**What they are testing:** whether you can separate a bound from a measurement.

**How to reason:** say where the bound comes from and what it ignores.

**What I say:** "It's an upper bound. Without the diagonals, row 0 has n choices, row 1 has n − 1, and so on, which gives n! full boards. The diagonals remove most of that. For n = 9 I counted 8,394 calls, while 9! is 362,880. I don't know a simple formula for the exact number."

**Nuance:** the number of calls still grows quickly. I counted 35,539 for n = 10, 856,189 for n = 12, and 27,358,553 for n = 14.

#### The state is only three numbers. Can you store results for states you have seen?

**What they are testing:** whether you check if a known technique pays off before using it.

**How to reason:** storing helps if many different paths lead to the same state.

**What I say:** "It would be correct, since the result depends only on the three masks. But the diagonals make almost every state different. I tried it for n = 9: the number of calls falls from 8,394 to 8,009, and each call then needs a hash map. That's not worth it."

**Nuance:** if only the columns mattered, as for rooks, there would be at most 2^n states, and storing them would help a lot.

#### There are only nine inputs. Why not return the answers from a table?

**What they are testing:** honesty, and a sense for what the question is about.

**How to reason:** say what a table does and what it does not show.

**What I say:** "For this exact limit it's the fastest program: an array with nine numbers. In production I might even do that, with a test that recomputes them. But the numbers must come from somewhere, and I think you want to see how I'd compute them."

**Nuance:** it is a good sentence for the end of the interview, not for the beginning.

## 10. Follow-up questions the interviewer might ask

**"Return the boards."**
Then the positions are needed. Keep the column of each queen, and build n strings at each solution. The search stays the same, and each solution costs O(n²) characters more. See [[nc-n-queens|N-Queens]].

**"n goes up to 14 or 15."**
Approach 5 with a `long` for the count to be safe, although 2,279,184 solutions for n = 15 still fit into an `int`. The bound is O(n!) time and O(n) memory. For n = 14, Approach 4 makes about 27 million calls, which is realistic. The subtrees of the first row are independent, so several threads can share them.

**"Some squares are blocked."**
Pass an array with one mask of blocked squares per row, and remove its bits from `free`. O(n!) time and O(n) memory. The symmetry no longer holds, so Approach 5 is out. The 8 × 8 version is [[cses-chessboard-and-queens|Chessboard and Queens]].

**"Is there at least one solution?"**
Return true as soon as the search finds a board. For this question no search is needed: there is a solution for n = 1 and for every n ≥ 4, and none for n = 2 and n = 3. This is a known result. O(1) time and memory.

**"Count boards that are the same after rotation or reflection only once."**
Generate all solutions, compute the eight rotated and mirrored versions of each, and keep the smallest one in a set. For S solutions that is O(n! + S · n) time and O(S · n) memory. For n = 8, the 92 solutions fall into 12 groups.

**"Count placements of k queens with k < n."**
Now a row may stay empty. Add one more choice per row: skip it. Return 1 when k queens are placed, and stop if fewer rows are left than queens. The number of rows is then a separate parameter. O(n) memory, and at most (n + 1)^n paths, again far fewer in practice.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Building strings or a character board.** The question asks for a number. The board costs time and an undo step for nothing.
- **Doubling everything for symmetry.** The middle column of an odd board must be counted once.
- **Calling O(n!) the exact running time.** It is an upper bound.
- **Expecting a solution for every n.** For 2 and 3 there is none, and 0 is the right answer.

### Implementation mistakes

Every number below comes from running the mistake.

> [!MISTAKE] Shifting both diagonal masks in the same direction
> Then one kind of diagonal is checked twice and the other never. n = 4 returns 7 instead of 2, and n = 8 returns 2113 instead of 92.

> [!MISTAKE] Symmetry without care for odd n
> Without the middle column, n = 1 returns 0 and n = 5 returns 8. If the middle column is doubled as well, n = 1 returns 2 and n = 5 returns 12. In both cases n = 4 and n = 8 are still right, so test an odd n.

- **Shifting first and then adding the queen, `left << 1 | queen`:** her diagonals start one row too late. n = 4 returns 8.
- **Forgetting `full &`:** `~` turns on the bits above the board, and the search goes on there. My run for n = 4 had not finished after 8 seconds.
- **Returning 1 when no square is free,** instead of when all columns are filled: dead ends are counted as solutions. n = 4 returns 6.
- **Writing `1 << n - 1` for `(1 << n) - 1`:** the minus is done first. Then `full` has a single 1 bit, and n = 4 returns 1.
- **In Approach 3, clearing only the column mark:** n = 4 returns 0.
- **A diagonal array with n instead of 2n − 1 entries:** n = 4 stops with `Index 4 out of bounds for length 4`.

## 12. Pattern recognition

**The pattern:** backtracking with a compact state. Ask what the remaining rows need to know about the queens above. If it is a small set of yes/no values, put it into the bits of an `int`.

**Signals in the problem statement:**

- Only a count is asked for. So positions need not be stored.
- A very small limit, such as n ≤ 9, points to a search through combinations.
- Rules between pairs of objects can be turned into "this line is taken".
- A symmetric board: part of the search can be replaced by a multiplication.

**Related problems in this list:**

- [[nc-n-queens|N-Queens]]: the same search with boards as output.
- [[cses-chessboard-and-queens|Chessboard and Queens]]: reserved squares, so the symmetry breaks.
- [[nc-permutations|Permutations]]: the search without the diagonals.
- [[nc-partition-to-k-equal-sum-subsets|Partition to K Equal Sum Subsets]]: the items that are used up can be kept in a bitmask as well.
- [[nc-subsets|Subsets]]: subsets as bits of a number.

**Takeaway:** store what the queens attack, not where they stand. Then going one row down is a shift, and going back up costs nothing.

## 13. 60-second revision card

**Key insight:** for the current row, three masks say which columns are attacked. Free squares are the 0 bits of all three. One row further down, the diagonal masks move by one place.

**Invariant:** `cols`, `left` and `right` describe exactly what the queens above attack in the current row.

**Complexity:** O(n!) time as an upper bound, 8,394 calls for n = 9. O(n) call stack.

**Code skeleton:**

```java title="N-Queens II with three masks"
class Solution {
    public int totalNQueens(int n) {
        return place((1 << n) - 1, 0, 0, 0);
    }

    private int place(int full, int cols, int left, int right) {
        if (cols == full) return 1;
        int total = 0;
        for (int free = full & ~(cols | left | right); free != 0; free &= free - 1) {
            int queen = free & -free;
            total += place(full, cols | queen, (left | queen) << 1, (right | queen) >> 1);
        }
        return total;
    }
}
```

`free &= free - 1` removes the lowest 1 bit, like `free ^= queen` in Approach 4.

**Main traps:**

- One mask is shifted left, the other right, both after adding the queen.
- `full &` keeps the search on the board.
- Return 1 at `cols == full`, not when nothing is free.
- Symmetry: the middle column of an odd board counts once.

**What to say in one breath:** "One queen per row. For the current row I keep three bitmasks: columns taken, diagonals coming from the right and diagonals coming from the left. The free squares are the bits that are in none of them. I take each free bit, add it to all masks, shift one diagonal mask left and one right, and go to the next row. When every column bit is set, that's one solution. Nothing has to be undone, because the masks are parameters. The mirror image can halve the work, if I count the middle column only once for odd n."
