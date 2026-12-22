---
problemId: cses-chessboard-and-queens
title: Chessboard and Queens
source: cses
sourceUrl: https://cses.fi/problemset/task/1624
difficulty: easy
patterns: [introductory, backtracking, recursion]
relatedLessons: [a9-n-queens, a9-constraint-backtracking, a9-permutations, a1-recursion, a9-pruning]
companies: []
timeToSolve: 25
---

## 1. Problem restatement

You have an ordinary chessboard with 8 rows and 8 columns. Place eight queens on it so that no two of them attack each other. A queen attacks along her row, her column and both diagonals, over any distance.

Some squares are **reserved**. You may not put a queen on a reserved square. But a reserved square is not an obstacle: two queens still attack each other across it.

Count the ways to place the eight queens.

**Example 1** (the CSES example)

- Input:

```text
........
........
..*.....
........
........
.....**.
...*....
........
```

- Output: `65`
- Why: on a completely free board there are 92 ways. In 27 of them, at least one queen would stand on one of the four reserved squares.

**Example 2** (an extra example)

- Input: a board whose fourth row is `********`, and all other rows are `........`
- Output: `0`
- Why: eight queens on eight rows need one queen in every row, and the fourth row has no free square.

**What the problem statement guarantees**

- The input has eight lines with eight characters each. A character is `.` (free) or `*` (reserved).
- Print one integer: the number of ways.
- Time limit: 1 second.

## 2. Practice first: try it before reading on

If you have not solved this problem yet, stop here and try it. Everything below this section stays hidden until you ask for it.

**How to practise**

1. Draw a 4 × 4 board and place four queens on it by hand. Notice how you go about it, and what you do when you get stuck.
2. Set a timer for 25 minutes and write the program for the 8 × 8 board.
3. Test it with an empty board first. The answer must be 92.
4. Then test the example with reserved squares.
5. Count how many squares your program tries to put a queen on.

> [!HINT] Hint 1: a small nudge
> Two queens in the same row attack each other. There are eight queens and eight rows. What does that say about every single row?

> [!HINT] Hint 2: the kind of tool you need
> Go through the rows from top to bottom and choose a column for each. A method that fills one row and then calls itself for the next row tries all combinations. When it comes back, take the queen away and try the next column.

> [!HINT] Hint 3: almost the whole plan
> Do not wait for a full board. Before you place a queen, check whether an earlier queen attacks the square, and skip it if so. All squares of one diagonal have the same `row + col`, and all squares of a diagonal in the other direction have the same `row - col`. So three small arrays of "already used" marks answer the question at once.

**Check yourself before revealing the walkthrough**

- [ ] My program prints 92 for the empty board and 65 for the example
- [ ] A row without a free square gives 0
- [ ] I undo every mark that I set
- [ ] I know what my program does with two queens that have a reserved square between them

## 3. Interview script: understand the problem (≈3 min)

**Me:** Eight queens on an 8 × 8 board, and no two may share a row, a column or a diagonal. Is the board always 8 × 8?

**Interviewer:** Always.

**Me:** The reserved squares: I can't place a queen there. Do they block the line of attack, like another piece would?

**Interviewer:** No. Queens attack each other across reserved squares.

**Me:** So a reserved square matters only in the moment when I choose where a queen stands. And do I count placements, or placements up to rotation and reflection?

**Interviewer:** Every placement counts. Two placements are different if some square has a queen in one and not in the other.

**Me:** The queens themselves are all alike, so swapping two of them is not a new way?

**Interviewer:** Right.

**Me:** Let me think about a smaller board to get a feeling, 4 × 4 with four queens. If I put the first one in the corner, the second row has two squares left, and in both cases I run out of squares later. If I put the first one in the second column, this works:

> `. Q . .`
>
> `. . . Q`
>
> `Q . . .`
>
> `. . Q .`

**Me:** Its mirror image works too, so there are two ways on 4 × 4. What I did by hand: one queen per row, and I skipped squares that were attacked already.

**Interviewer:** How many ways do you expect on the full board?

**Me:** I remember 92 for a free board. Reserved squares can only remove some of them. So 92 is a good test value and also an upper limit for the output.

### Given constraints

| Constraint | How it shapes the solution |
|---|---|
| The board is 8 × 8 with eight queens | The size never grows. The question is only how much work one board of this size needs. |
| Squares are `.` or `*` | One extra condition when a queen is placed. |
| Reserved squares do not stop attacks | The attack check looks only at queens, never at reserved squares. |
| Time limit 1 s, memory limit 512 MB | About 10^8 simple steps are a rough guide. Choosing 8 of 64 squares is far beyond that. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Mirrored or rotated placements count separately | I count all placements and do no grouping. |
| Queens are not distinguishable | Filling the rows from top to bottom finds each placement once, so I never divide by anything. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| Every line has exactly eight characters, apart from a possible space or line-end character after it | I call `trim()` and do not check the length. |

### Edge cases I will keep in mind

- No reserved squares: 92, the largest possible answer.
- Every square reserved: 0.
- One full row reserved: 0, although 56 squares are free.
- All free squares in one column: 0.
- Exactly the eight squares of one solution are free: 1.

## 4. Think out loud: from first idea to best solution

> "The most direct idea is to choose 8 squares out of 64. That's 4,426,165,368 choices, about 4.4 billion, and each one needs a check. Too many for one second. But most of these choices put two queens into one row, which can never work. So I start one step later, with one queen per row, and look at what is still wasted."

### Approach 1: One queen per row, check the finished board

#### What I say out loud

> "Eight queens, eight rows, never two in a row: so each row gets one queen. I try all columns for each row. When all eight rows are filled, I compare every pair of queens. That's at most 8 to the power of 8, about 16.8 million boards. It's near the edge for one second, but it's a correct start."

#### Intuition

If each of the eight rows holds at most one queen, and there are eight queens, then each row holds **exactly** one. So a placement is a list of eight numbers: the column of the queen in row 0, in row 1, and so on.

```text
row        0  1  2  3  4  5  6  7
queenCol   0  4  7  5  2  6  1  3      the queen of row 1 is in column 4
```

To try all lists, use **[[a1-recursion|recursion]]**: a method that calls itself. `place(row)` puts a queen into this row in every possible column. For each choice it calls `place(row + 1)`, which does the same for the next row.

Two queens in different rows attack each other in two cases:

- same column: the column distance is 0;
- same diagonal: the column distance equals the row distance.

#### Algorithm

1. Read the eight lines.
2. `place(row)`: if `row` is 8, the board is full. Compare all 28 pairs of queens. Return 1 if no pair attacks, else 0.
3. Otherwise go through the eight columns. Skip reserved squares. Store the column in `queenCol[row]` and add up what `place(row + 1)` returns.
4. Print `place(0)`.

#### Why it is correct

- **Nothing wrong is counted:** every full board is checked completely, pair by pair.
- **Nothing is missed:** each valid placement has one queen per row, on free squares. The recursion tries every such combination.
- **Nothing is counted twice:** two different lists of columns are two different placements.

#### Dry run

To keep it readable, I use a board with only 12 free squares. Four rows offer two choices each.

```text
      0 1 2 3 4 5 6 7
row 0 . * * * * * * *
row 1 * * * * . . * *
row 2 * * * * * * * .
row 3 * * * * * . * *
row 4 * * . * * * . *
row 5 * * * * * * . *
row 6 * . * . * * * *
row 7 * . * . * * * *
```

The rows 1, 4, 6 and 7 have two choices each, so there are 2 · 2 · 2 · 2 = 16 full boards. "First conflict" is the pair at which the check stops, written as (row, column).

| Boards | Row 1 | Row 4 | Rows 6 and 7 | First conflict | Count |
|---|---|---|---|---|---|
| 1 | 4 | 2 | 1, 1 | (3, 5) and (7, 1): diagonal | 0 |
| 2 | 4 | 2 | 1, 3 | none | 1 |
| 3 and 4 | 4 | 2 | 3, then 1 or 3 | (2, 7) and (6, 3): diagonal | 1 |
| 5 to 8 | 4 | 6 | all four pairs | (3, 5) and (4, 6): diagonal | 1 |
| 9 to 16 | 5 | 2 or 6 | all four pairs | (1, 5) and (3, 5): same column | 1 |

The answer is 1. Look at the last line: the conflict lies in the rows 1 and 3, but the program finds it eight times, once for each way of filling the rows below.

#### Java code

```java title="Approach 1: one queen per row, checked at the end"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    static String[] board = new String[8];
    static int[] queenCol = new int[8];          // queenCol[r] = column of the queen in row r

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        for (int row = 0; row < 8; row++) {
            board[row] = in.readLine().trim();
        }
        System.out.println(place(0));
    }

    /** Fills the rows from "row" down in every possible way and counts the peaceful boards. */
    static int place(int row) {
        if (row == 8) {
            return peaceful() ? 1 : 0;
        }
        int ways = 0;
        for (int col = 0; col < 8; col++) {
            if (board[row].charAt(col) == '*') continue;   // no queen on a reserved square
            queenCol[row] = col;
            ways += place(row + 1);
        }
        return ways;
    }

    /** True if no two of the eight queens attack each other. */
    static boolean peaceful() {
        for (int lower = 1; lower < 8; lower++) {
            for (int upper = 0; upper < lower; upper++) {
                int across = Math.abs(queenCol[lower] - queenCol[upper]);
                if (across == 0 || across == lower - upper) return false;
            }
        }
        return true;
    }
}
```

#### Time complexity

**O(m^m · m²)** if m is the side of the board: up to m^m full boards, and up to m(m − 1)/2 pairs for each. Here m is always 8. On an empty board I counted 16,777,216 full boards and 50,199,400 compared pairs. It is only about three pairs per board, because most boards fail early. The recursion makes 19,173,961 calls.

With the rough guide of 10^8 simple steps per second this may pass. But it leaves little room, and on a 9 × 9 board there would already be 387 million full boards.

#### Space complexity

**O(m)**: `queenCol` with eight numbers, and at most nine open calls at the same time.

#### The bridge to the next approach

> "Of the 16.8 million boards, most have two queens in one column. My recursion knows which columns it has given away, but it doesn't use that. If I cross out used columns, each full board has every column once. Then the number of boards falls from 8^8 to 8 · 7 · 6 · … · 1 = 40,320."

### Approach 2: Every column only once

#### What I say out loud

> "The columns behave like the rows: eight queens, eight columns, so each column is used exactly once. I keep a boolean per column. A row may only take a column that is still unused. At the end only the diagonals need a check."

#### Intuition

A list in which each of the numbers 0 to 7 appears exactly once is called a **permutation**. (See [[a9-permutations|Permutations]].) There are 8! = 40,320 of them.

`colUsed[c]` says whether an earlier row has taken column c. After the recursive call returns, the mark must be removed again. Otherwise the column would stay blocked for choices that have nothing to do with it. This "choose, go on, undo" is called **backtracking**.

#### Algorithm

1. In `place(row)`, skip a column if it is reserved or `colUsed` is true.
2. Otherwise mark it, call `place(row + 1)`, and unmark it.
3. On a full board, compare the diagonals of all pairs.

#### Why it is correct

- A valid placement never uses a column twice. So skipping used columns removes only boards that fail the check anyway.
- When `place(row)` tries a column, the marks describe exactly the queens in the rows above. That is true because every call removes the mark that it set.
- Rows and columns are different by construction. The final check covers the only rule that is left.

#### Dry run

The same board.

| Step | Row | What happens | Columns used |
|---|---|---|---|
| 1 | 0–3 | the first free squares: columns 0, 4, 7, 5 | 0, 4, 5, 7 |
| 2 | 4 | column 2 | 0, 2, 4, 5, 7 |
| 3 | 5 | column 6 | 0, 2, 4, 5, 6, 7 |
| 4 | 6 | column 1 | 0, 1, 2, 4, 5, 6, 7 |
| 5 | 7 | column 1 is used, so column 3: the board is full, no shared diagonal, **1** | all |
| 6 | 7, 6 | undo 3, undo 1. Row 6 takes column 3 | 0, 2, 3, 4, 5, 6, 7 |
| 7 | 7 | column 1: full, but (2, 7) and (6, 3) share a diagonal, 0. Column 3 is used | all |
| 8 | 7 to 4 | undo 1, 3, 6 and 2. Row 4 takes column 6 | 0, 4, 5, 6, 7 |
| 9 | 5 | the only free square is in column 6, which is used. Nothing to try | 0, 4, 5, 6, 7 |
| 10 | 4 to 1 | undo 6, 5, 7 and 4. Row 1 takes column 5 | 0, 5 |
| 11 | 2, 3 | row 2 takes 7. The only free square of row 3 is in column 5, which is used | 0, 5, 7 |

Two full boards instead of 16. Step 11 cuts off in row 3 what Approach 1 had to find out eight times at the bottom.

#### Java code

```java title="Approach 2: unused columns only, diagonals checked at the end"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    static String[] board = new String[8];
    static int[] queenCol = new int[8];          // queenCol[r] = column of the queen in row r
    static boolean[] colUsed = new boolean[8];

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        for (int row = 0; row < 8; row++) {
            board[row] = in.readLine().trim();
        }
        System.out.println(place(0));
    }

    /** Fills the rows from "row" down with unused columns and counts the peaceful boards. */
    static int place(int row) {
        if (row == 8) {
            return peaceful() ? 1 : 0;
        }
        int ways = 0;
        for (int col = 0; col < 8; col++) {
            if (colUsed[col] || board[row].charAt(col) == '*') continue;
            queenCol[row] = col;
            colUsed[col] = true;
            ways += place(row + 1);
            colUsed[col] = false;                // undo: the next column gets a fresh start
        }
        return ways;
    }

    /** True if no two queens share a diagonal. Rows and columns are different already. */
    static boolean peaceful() {
        for (int lower = 1; lower < 8; lower++) {
            for (int upper = 0; upper < lower; upper++) {
                if (Math.abs(queenCol[lower] - queenCol[upper]) == lower - upper) return false;
            }
        }
        return true;
    }
}
```

#### Time complexity

**O(m! · m²)** in the worst case: at most m! full boards, each with at most m(m − 1)/2 pairs. The calls above the last level do not change the order, because the levels add up to fewer than 3 · m! calls, and each goes through m columns. On an empty 8 × 8 board I counted 40,320 full boards, 109,601 calls and 181,964 compared pairs. That is far below the limit.

#### Space complexity

**O(m)**: two arrays with eight entries, and at most nine open calls.

#### The bridge to the next approach

> "This is fast enough already. But one kind of waste is left. If the queens in rows 0 and 1 share a diagonal, no choice in the rows below can repair that. Still I fill in all six rows below, in 720 ways, and reject each of them. The columns showed the better way: refuse a bad square at once. I can do the same with the diagonals."

### Approach 3: Check each queen before going deeper

#### What I say out loud

> "Before I place a queen, I compare her with the queens above. If one of them attacks the square, I skip it. Then every partial board that I continue from is free of conflicts, and a full board needs no check at all."

#### Intuition

A conflict between two queens never goes away by adding more queens. So a partial board with a conflict can be dropped together with everything below it. Dropping such a branch is called **pruning**. (See [[a9-constraint-backtracking|Constraint Backtracking]].)

These are all the decisions for the example board. `r1 c4` means: the queen of row 1 goes to column 4.

```mermaid title="Approach 3 on the example board: X marks a square that is refused"
flowchart TD
    A["r0 c0"] --> B["r1 c4"]
    A --> C["r1 c5"]
    B --> D["r2 c7, then r3 c5"]
    D --> E["r4 c2, then r5 c6"]
    D --> X1["X: r4 c6 attacked by r3 c5"]
    E --> F["r6 c1"]
    E --> X2["X: r6 c3 attacked by r2 c7"]
    F --> X3["X: r7 c1, same column as r6 c1"]
    F --> G["r7 c3: solution"]
    C --> H["r2 c7"]
    H --> X4["X: r3 c5, same column as r1 c5"]
```

Notice how high up the X marks are. The branch on the right ends in row 3, and nothing below it is ever looked at.

#### Algorithm

1. `place(row)`: if `row` is 8, return 1.
2. For each free column, go through the rows above. If a queen there has the same column, or a column distance equal to the row distance, skip the square.
3. Otherwise store the column and add `place(row + 1)`.

#### Why it is correct

**Invariant** (a statement that is true every time we come to this point): when `place(row)` starts, the queens in the rows 0 to `row − 1` stand on free squares and do not attack each other.

- It is true at the start, when there are no queens.
- A queen is added only if no earlier queen attacks her square. So it stays true one row further down.
- At row 8, all eight queens are at peace. That is why the method returns 1 without a check.
- A skipped square is attacked by a queen that is already on the board. Every full board below it would contain this pair, so no valid placement is lost.

There is no explicit undo here. The next column overwrites `queenCol[row]`, and `attacked` reads only the rows above `row`. An old value further down is never read.

#### Dry run

| Row | Square | Attacked by | Action |
|---|---|---|---|
| 0 to 3 | (0, 0), (1, 4), (2, 7), (3, 5) | nobody | place all four |
| 4 | (4, 2) | nobody | place |
| 5 | (5, 6) | nobody | place |
| 6 | (6, 1) | nobody | place |
| 7 | (7, 1) | (3, 5) and (6, 1) | skip |
| 7 | (7, 3) | nobody | place, row 8 reached: **1 way** |
| 6 | (6, 3) | (2, 7) | skip; back to row 4 |
| 4 | (4, 6) | (3, 5) | skip; back to row 1 |
| 1 | (1, 5) | nobody | place; column 4 is overwritten |
| 2 | (2, 7) | nobody | place |
| 3 | (3, 5) | (1, 5) | skip; no other square, back to the start |

The answer is 1, after 11 calls. Approach 1 made 40 calls and Approach 2 made 14.

#### Java code

```java title="Approach 3: check against the queens above before placing"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    static String[] board = new String[8];
    static int[] queenCol = new int[8];          // queenCol[r] = column of the queen in row r

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        for (int row = 0; row < 8; row++) {
            board[row] = in.readLine().trim();
        }
        System.out.println(place(0));
    }

    /** Rows 0 to row - 1 hold queens in peace. Counts the ways to fill the other rows. */
    static int place(int row) {
        if (row == 8) {
            return 1;
        }
        int ways = 0;
        for (int col = 0; col < 8; col++) {
            if (board[row].charAt(col) == '*' || attacked(row, col)) continue;
            queenCol[row] = col;                 // the next free column overwrites this
            ways += place(row + 1);
        }
        return ways;
    }

    /** True if a queen in an earlier row attacks the square. */
    static boolean attacked(int row, int col) {
        for (int upper = 0; upper < row; upper++) {
            int across = Math.abs(col - queenCol[upper]);
            if (across == 0 || across == row - upper) return true;
        }
        return false;
    }
}
```

#### Time complexity

**O(m! · m²)** as an upper bound: the search reaches at most the partial boards of Approach 2, and each one tries m columns with up to m comparisons. The real number is much smaller. On an empty 8 × 8 board I counted 2,057 calls, 15,720 tested squares and 46,752 comparisons with earlier queens.

#### Space complexity

**O(m)**: one array of eight numbers and at most nine open calls.

#### The bridge to the next approach

> "46,752 comparisons are nothing for a computer. But the check still walks through all earlier queens for each square. The question is always the same: is this column or one of these two diagonals taken? For the columns I had a boolean array that answers it in one step. If I can give every diagonal a number, the same trick works for diagonals."

### Approach 4: One mark per column and diagonal (recommended)

#### What I say out loud

> "On a diagonal that goes down to the right, row and column grow together, so their difference stays the same. On a diagonal that goes down to the left, the row grows while the column shrinks, so their sum stays the same. These two numbers name the diagonals. I keep three boolean arrays: columns, differences, sums. Checking a square means reading three marks."

#### Intuition

Here are the numbers on the upper left 4 × 4 corner of the board:

```text
row - col                    row + col
      0  1  2  3                   0  1  2  3
  0   0 -1 -2 -3               0   0  1  2  3
  1   1  0 -1 -2               1   1  2  3  4
  2   2  1  0 -1               2   2  3  4  5
  3   3  2  1  0               3   3  4  5  6
```

Follow the zeros on the left: they run down to the right, one diagonal. Follow the threes on the right: they run down to the left, the other kind.

On the full board, `row - col` goes from −7 to 7. An array index cannot be negative, so I add 7 and get 0 to 14. The sum goes from 0 to 14 by itself. So both diagonal arrays need 15 entries.

#### Algorithm

1. `place(row)`: if `row` is 8, return 1.
2. For each column that is not reserved: compute `down = row - col + 7` and `up = row + col`.
3. If the column, `down` or `up` is marked, skip the square.
4. Otherwise set all three marks, add `place(row + 1)`, and remove all three marks.

#### Why it is correct

- **The numbers are right:** two squares lie on a common "\" diagonal exactly when the row and column distances are equal with the same sign, and that means `row - col` is equal. For the "/" diagonal the signs are opposite, and that means `row + col` is equal.
- **The marks are right:** when `place(row)` starts, exactly the columns and diagonals of the queens above are marked. Placing adds three marks, and undoing removes the same three. No two queens on the board share a mark. So removing one queen's marks never removes a mark that another queen needs.
- **The rest** is the argument of Approach 3: a refused square can never be part of a valid placement with the queens above, and a full board is valid.

**The 20-second version to say to the interviewer:**

> "Each row has exactly one queen, so I choose a column per row. I refuse a square if its column or one of its diagonals is taken. More queens can't repair a conflict, so I lose nothing. Every placement with one safe free square per row is reached exactly once. The marks always describe the queens above, because I remove what I set."

#### Dry run

The same board. `down` is `row - col + 7`, `up` is `row + col`.

| Square | down | up | Marked already? | Action |
|---|---|---|---|---|
| (0, 0) | 7 | 0 | no | place |
| (1, 4) | 4 | 5 | no | place |
| (2, 7) | 2 | 9 | no | place |
| (3, 5) | 5 | 8 | no | place |
| (4, 2) | 9 | 6 | no | place |
| (5, 6) | 6 | 11 | no | place |
| (6, 1) | 12 | 7 | no | place |
| (7, 1) | 13 | 8 | column 1, up 8 | skip |
| (7, 3) | 11 | 10 | no | place: **1 way**; undo (7, 3), then (6, 1) |
| (6, 3) | 10 | 9 | up 9 | skip; undo (5, 6), then (4, 2) |
| (4, 6) | 5 | 10 | down 5 | skip; undo (3, 5), (2, 7), (1, 4) |
| (1, 5) | 3 | 6 | no | place |
| (2, 7) | 2 | 9 | no | place |
| (3, 5) | 5 | 8 | column 5 | skip; undo (2, 7), (1, 5), (0, 0) |

Look at (3, 5) in the last line. The marks `down` 5 and `up` 8 are free again, although the same square was used before. Only column 5 is taken, by the new queen in row 1. That is the undo at work.

#### Java code

```java title="Approach 4: three arrays of marks (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    static String[] board = new String[8];
    static boolean[] colUsed = new boolean[8];
    static boolean[] downUsed = new boolean[15]; // "\" diagonals, number row - col + 7
    static boolean[] upUsed = new boolean[15];   // "/" diagonals, number row + col

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        for (int row = 0; row < 8; row++) {
            board[row] = in.readLine().trim();
        }
        System.out.println(place(0));
    }

    /** Rows 0 to row - 1 hold queens in peace. Counts the ways to fill the other rows. */
    static int place(int row) {
        if (row == 8) {
            return 1;
        }
        int ways = 0;
        for (int col = 0; col < 8; col++) {
            int down = row - col + 7, up = row + col;
            if (board[row].charAt(col) == '*') continue;     // reserved
            if (colUsed[col] || downUsed[down] || upUsed[up]) continue;
            colUsed[col] = downUsed[down] = upUsed[up] = true;
            ways += place(row + 1);
            colUsed[col] = downUsed[down] = upUsed[up] = false;   // undo all three
        }
        return ways;
    }
}
```

#### Time complexity

**O(m! · m)** as an upper bound: at most as many calls as in Approach 2, with m columns each and a constant amount of work per column. There is no simple formula for the exact number of calls. On an empty 8 × 8 board I counted 2,057 calls and 15,720 tested squares. For the CSES example it is 1,607 calls. The limit of one second is no concern.

#### Space complexity

**O(m)**: three arrays with 8, 15 and 15 entries, and at most nine open calls.

#### The bridge to the next approach

> "For one board I'm done. But suppose somebody sends me a hundred thousand boards with different reserved squares. The queens' rules are the same every time. Only the free squares change. So the search on the empty board could be done once and its result kept."

### Alternative: collect the 92 solutions once, then filter

One search on the empty board, and then a very cheap test per input board. Pick it when there are many boards to answer. For one board, as here, it is a little more code for no gain.

#### What I say out loud

> "Reserved squares only forbid positions. They never create new solutions, because they don't block attacks. So every answer is a part of the same 92 placements. I store each one as a 64-bit number, one bit per square. A board is also such a number, with a 1 for each reserved square. A placement is allowed if the two numbers have no 1 in common."

#### Intuition

A `long` has 64 bits, and a chessboard has 64 squares. Bit `8 · row + col` stands for the square (row, col). (More on such numbers: [[a13-bitmasking|Bitmasking]].)

```text
                    row 1    row 0
queens A        ... 00010000 00000001     (0, 0) and (1, 4)
queens B        ... 01000000 00000001     (0, 0) and (1, 6)
reserved        ... 11001111 11111110     free: (0, 0), (1, 4), (1, 5)

A AND reserved  ... 00000000 00000000     no common 1 in these rows
B AND reserved  ... 01000000 00000000     queen (1, 6) is not allowed
```

These are the bits of the first two rows for the dry-run board, with column 0 on the right. One AND compares all 64 squares at once.

#### Algorithm

1. Run the search of Approach 4 on an empty board. Whenever a board is full, store its number in a list.
2. Read the input board into a number `reserved`.
3. Count the stored numbers with `(queens & reserved) == 0`.

#### Why it is correct

A placement is valid for the input board exactly if two things hold: no two queens attack each other, and no queen stands on a reserved square. The first condition does not depend on the input. It selects the 92 stored placements. The AND checks the second one for all eight queens at the same time.

#### Dry run

The same board with 12 free squares. These are the first four of the 92 stored placements and the last one.

| Columns of the queens | Queens on reserved squares | Allowed? |
|---|---|---|
| 0 4 7 5 2 6 1 3 | none | yes, **1** |
| 0 5 7 2 6 3 1 4 | (3, 2), (5, 3), (7, 4) | no |
| 0 6 3 5 7 1 4 2 | six of them, the first is (1, 6) | no |
| 0 6 4 7 1 3 5 2 | seven of them, the first is (1, 6) | no |
| … | | no |
| 7 3 0 2 5 1 6 4 | all eight | no |

One of 92 is left, so the answer is 1.

#### Java code

```java title="Alternative: filter the 92 solutions of the empty board"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.List;

public class Main {
    static boolean[] colUsed = new boolean[8];
    static boolean[] downUsed = new boolean[15]; // "\" diagonals, number row - col + 7
    static boolean[] upUsed = new boolean[15];   // "/" diagonals, number row + col

    public static void main(String[] args) throws IOException {
        List<Long> solutions = new ArrayList<>();
        collect(0, 0L, solutions);               // the 92 solutions of the empty board, once

        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        long reserved = 0;                       // bit 8 * row + col is 1 for a reserved square
        for (int row = 0; row < 8; row++) {
            String line = in.readLine().trim();
            for (int col = 0; col < 8; col++) {
                if (line.charAt(col) == '*') reserved |= 1L << (8 * row + col);
            }
        }
        int ways = 0;
        for (long queens : solutions) {
            if ((queens & reserved) == 0) ways++;   // no queen stands on a reserved square
        }
        System.out.println(ways);
    }

    /** Adds every way to complete "queens" on an empty board, as a number with eight 1 bits. */
    static void collect(int row, long queens, List<Long> solutions) {
        if (row == 8) {
            solutions.add(queens);
            return;
        }
        for (int col = 0; col < 8; col++) {
            int down = row - col + 7, up = row + col;
            if (colUsed[col] || downUsed[down] || upUsed[up]) continue;
            colUsed[col] = downUsed[down] = upUsed[up] = true;
            collect(row + 1, queens | 1L << (8 * row + col), solutions);
            colUsed[col] = downUsed[down] = upUsed[up] = false;
        }
    }
}
```

#### Time complexity

**O(m! · m + b · (m² + s))** for b boards, with s = 92 stored solutions: the search once, then 64 characters and 92 AND operations per board. The program above handles b = 1.

#### Space complexity

**O(s + m)**: 92 numbers, plus the arrays of the search.

## 5. Comparison table

m is the side of the board, here always 8. Nothing depends on chance, so the expected and the worst case are the same.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. One queen per row, check at the end | O(m^m · m²) | O(m^m · m²) | O(m) |
| 2. Every column only once | O(m! · m²) | O(m! · m²) | O(m) |
| 3. Check each queen before going deeper | O(m! · m²), far less in practice | O(m! · m²) | O(m) |
| 4. One mark per column and diagonal | O(m! · m), far less in practice | O(m! · m) | O(m) |
| Alternative: filter the 92 solutions | O(m! · m) once, O(m² + 92) per board | the same | O(92 + m) |

The counted work on an empty 8 × 8 board shows more than the formulas:

| Approach | Calls | Full boards checked | Comparisons of two queens |
|---|---|---|---|
| 1 | 19,173,961 | 16,777,216 | 50,199,400 |
| 2 | 109,601 | 40,320 | 181,964 |
| 3 | 2,057 | none needed | 46,752 |
| 4 | 2,057 | none needed | none, but 15,720 looks at the marks |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Check at the end | Shortest path from the statement to code | 16.8 million boards | As the spoken starting point, or to test the others |
| 2. Every column only once | Small change, already fast enough | Still finishes boards that are lost | As a step on the way |
| 3. Check before going deeper | No undo needed, no index arithmetic | Walks through the earlier queens for each square | When you want the least risk of a bug |
| 4. Marks | Constant work per square; the same pattern works for Sudoku | Three marks to set and to clear | The answer |
| Alternative: filter | Almost free per board | Needs the search anyway | Many boards |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 4. It is short, and it shows the idea that interviewers want to see in every problem of this kind: refuse early, check in constant time, undo cleanly.

**Is Approach 3 worse?** Not by much on this board. It has the same 2,057 calls. If you are afraid of mixing up the two diagonal numbers, Approach 3 is a perfectly good answer. Say that the marks would remove the inner loop.

**Is it optimal?** For a fixed 8 × 8 board, every approach is a constant amount of work, so the usual question of growth does not apply. No simple formula for the number of placements is known, so for larger boards some kind of search is needed.

**When to stop:** after Approach 4. Bit tricks and mirror symmetry would save a part of 2,057 calls, which nobody would notice. Symmetry does not even work here, because the reserved squares need not be symmetric.

## 7. Interview script: code it and test it

### What I say while coding

> "I read eight lines into a string array. No conversion needed, I only ever ask whether a character is a star."

> "The recursion's parameter is the row. The base case is row 8: all eight queens are placed, so return 1."

> "Two diagonal numbers. The difference can be −7, so I add 7. Both arrays have 15 entries."

> "I skip reserved squares first. That's the only place where the board is read. Reserved squares don't touch the marks, because they don't influence attacks."

> "Set three marks, call, clear three marks. I write both lines in the same form, so that I can see that they match."

### Testing out loud

**Normal case, the CSES example:** prints `65`. I can't trace 1,607 calls by hand, so I trace the board with 12 free squares from the dry run. It gives 1, with one undo in every row.

**No reserved squares:** nothing is skipped because of a star. Prints `92`, the known number for eight queens. This is the test I'd run first.

**Every square reserved:** `place(0)` skips all eight columns and returns 0. One call in total. Prints `0`.

**One full row reserved, for example row 3:** the rows 0 to 2 are filled in different ways, but each `place(3)` finds nothing and returns 0. Prints `0`.

**All free squares in one column:** row 0 takes the column. In row 1 the only free square has a marked column. Prints `0`.

**Exactly one solution free:** each row has one free square, and none is attacked. Nine calls, the last one returns 1. Prints `1`.

**Official tests:** all five programs on this page print the expected output on all 10 CSES tests stored with this site.

## 8. Time plan for the interview

On a 45-minute interview this problem leaves time for a harder variation.

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | Reserved squares don't block, mirrored boards count, always 8 × 8 |
| Small example | 3 min | 4 × 4 by hand, one queen per row |
| Count the choices | 4 min | 64 choose 8, then 8^8, then 8! |
| The search with early checks | 5 min | Why a conflict can never be repaired, numbers for the diagonals |
| Code | 8 min | Reading, one recursive method |
| Test | 5 min | 92 for the empty board, one row reserved, one undo step |
| Follow-ups | 15 min | Printing the boards, larger n, many boards |

**Where the time should go:** the step from "check at the end" to "check before going deeper". It is the one idea of the problem.

**If you get stuck:**

1. Put queens on a 4 × 4 board by hand and say every decision aloud. You will describe the algorithm.
2. If you cannot find the numbers for the diagonals, write Approach 3 with a loop over the earlier queens. It is fast enough.
3. If you want to derive the diagonal numbers, write `row` and `col` of four squares on one diagonal below each other and look for what stays the same.
4. If the count is wrong, test the empty board. A result of 0 often means a missing undo, and a result above 92 means a missing check.

## 9. Interviewer challenges

### About correctness

#### How do you know that you count no placement twice?

**What they are testing:** whether you see why no division by 8! is needed.

**How to reason:** ask how the same set of squares could be produced by two different runs of the recursion.

**What I say:** "The rows are filled in a fixed order, from top to bottom. A placement has one queen in each row, so it belongs to exactly one list of eight columns. The recursion produces each list once."

**Nuance:** if I had chosen "the first queen anywhere, the second queen anywhere", each placement would appear 8! = 40,320 times, once for each order of its queens. The fixed order of the rows removes that.

#### Why don't the reserved squares appear in your attack check?

**What they are testing:** whether you read the statement carefully.

**How to reason:** compare a reserved square with a chess piece that stands in between.

**What I say:** "The statement says that queens attack each other across reserved squares. So an attack depends only on the positions of the two queens. Reserved squares are asked about once, when a queen is placed."

**Nuance:** the other reading gives another answer. I tried it, still with one queen per row: if reserved squares stopped attacks, the example would give 1290 instead of 65. In that version the marks would not work, because a diagonal could be free again behind a reserved square. And a row could even hold two queens, so the count would be larger still.

### About the search

#### What happens if you forget to remove one of the three marks?

**What they are testing:** whether you understand what the undo is for.

**How to reason:** think of the marks as facts about the board. After taking a queen away, the facts must be about the board without her.

**What I say:** "Then the line of a queen that is long gone stays blocked. More and more squares get refused, and valid placements are missed. The count can only become too small. I tried it with each of the three marks: the program prints 0 for the empty board."

**Nuance:** in Approach 3 there is nothing to undo, since each row overwrites its own entry and only the rows above are read. That is a real advantage of the simpler version.

#### Could you use symmetry to halve the work?

**What they are testing:** whether you check the conditions of a known trick.

**How to reason:** ask what a mirrored placement would need in order to be allowed too.

**What I say:** "On an empty board, yes: every placement has a mirror image, so I'd count the left half of the first row and double it. Here the reserved squares break the symmetry. In the example, square (2, 2) is reserved, but its mirror image (2, 5) is free."

**Nuance:** the collected list of 92 solutions could still be built with symmetry, because it belongs to the empty board. See [[nc-n-queens-ii|N-Queens II]], where the trick applies directly.

## 10. Follow-up questions the interviewer might ask

**"The board is n × n with n queens."**
The same code, with n instead of 8 and arrays of length n and 2n − 1. O(n! · n) time as an upper bound, O(n) memory. The number of calls grows quickly, so for larger n use bit operations as in [[nc-n-queens-ii|N-Queens II]].

**"Return the placements, not only their number."**
Keep the column of each row, and write down the board whenever row 8 is reached. The search stays the same, and each solution costs O(n²) characters more. See [[nc-n-queens|N-Queens]].

**"A hundred thousand boards in one input."**
Collect the 92 solutions once and filter them for each board. For b boards that is O(b · (64 + 92)) time after the search, and O(92) memory.

**"Some queens are already on the board and must stay."**
Mark their columns and diagonals first, and report 0 if two of them collide. In the recursion, skip every row that has a queen already. The bound stays O(n! · n) time and O(n) memory, and each fixed queen makes the search smaller.

**"Give each free square a number and find the placement with the largest sum."**
Search in the same way, carry the sum along, and return the maximum instead of the count. O(n! · n) time, O(n) memory.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Letting reserved squares stop an attack.** They only forbid a position.
- **Choosing squares one after another over the whole board.** It counts each placement in many orders, and it tries billions of combinations. Decide row by row.
- **Doubling because of symmetry.** With reserved squares, mirror images are not equally allowed.
- **Checking only the full board.** Correct, but it hides the idea the problem is about.

### Implementation mistakes

Every number below comes from running the mistake.

> [!MISTAKE] Not removing all three marks
> If only the columns and one kind of diagonal are cleared, the program prints 0 for the empty board, and 0 for the example. The first placements that the search tries lead to dead ends, and their marks block everything that comes later.

> [!MISTAKE] Using row − col as an index
> Without the `+ 7`, the square (0, 1) has the index −1. The program stops with `ArrayIndexOutOfBoundsException: Index -1 out of bounds for length 15`.

- **Checking only one kind of diagonal:** the empty board gives 2113 instead of 92, and the example 1311 instead of 65.
- **Leaving out `Math.abs` in Approach 3:** the same wrong numbers, 2113 and 1311, because only one direction is recognised.
- **Using `Math.abs(row - col)` as the diagonal number:** the diagonals 3 and −3 become one, and valid squares are refused. The empty board gives 0.
- **Diagonal arrays with 8 entries:** the program stops with `Index 8 out of bounds for length 8`.
- **Forgetting the reserved squares:** every input gives 92. The first test passes, so test the example as well.

## 12. Pattern recognition

**The pattern:** backtracking with constraints. Make one decision after another, refuse a decision that contradicts the earlier ones, and undo it before trying the next.

**Signals in the problem statement:**

- "In how many ways can you place …" together with a very small board.
- Every pair of objects has to fit, so a conflict shows up before everything is placed.
- One object per row, per group or per position: that tells you what one level of the recursion decides.

**Related problems in this list:**

- [[nc-n-queens|N-Queens]]: the same search, with the boards as output.
- [[nc-n-queens-ii|N-Queens II]]: only the count, with bit operations and symmetry.
- [[nc-permutations|Permutations]]: Approach 2 without the diagonals.
- [[nc-word-search|Word Search]]: marks on a grid that are set and undone in the same way.
- [[cses-apple-division|Apple Division]]: a small input where trying everything is the plan.

**Takeaway:** ask at every step whether the partial solution can still be saved. If not, turn back at once.

## 13. 60-second revision card

**Key insight:** each row has exactly one queen. Choose a column per row, and refuse a square as soon as its column or one of its diagonals is taken.

**Invariant:** when `place(row)` starts, the queens above are at peace, and the marks describe exactly those queens.

**Complexity:** at most O(m! · m) time for side m, 2,057 calls for the empty 8 × 8 board. O(m) memory.

**Code skeleton:**

```java title="Chessboard and Queens: one row per call, three marks"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    static String[] board = new String[8];
    static boolean[] colUsed = new boolean[8], downUsed = new boolean[15], upUsed = new boolean[15];

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        for (int row = 0; row < 8; row++) board[row] = in.readLine().trim();
        System.out.println(place(0));
    }

    static int place(int row) {
        if (row == 8) return 1;
        int ways = 0;
        for (int col = 0; col < 8; col++) {
            int down = row - col + 7, up = row + col;
            if (board[row].charAt(col) == '*') continue;     // reserved
            if (colUsed[col] || downUsed[down] || upUsed[up]) continue;
            colUsed[col] = downUsed[down] = upUsed[up] = true;
            ways += place(row + 1);
            colUsed[col] = downUsed[down] = upUsed[up] = false;
        }
        return ways;
    }
}
```

**Main traps:**

- Reserved squares forbid a position, but they don't block attacks.
- `row - col` can be negative: add 7.
- Clear all three marks after the call.
- Test the empty board: 92.

**What to say in one breath:** "Eight queens on eight rows means one queen per row, so I go row by row and choose a column. A square is refused if it's reserved, or if its column or one of its two diagonals is taken. The diagonals have the numbers row minus column and row plus column, so three boolean arrays answer that in constant time. I set the marks, go to the next row, and clear them again. A full board counts as one, and the empty board gives 92."
