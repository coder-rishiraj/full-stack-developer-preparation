---
problemId: nc-n-queens
title: N-Queens
source: neetcode
sourceUrl: https://leetcode.com/problems/n-queens/
difficulty: hard
patterns: [backtracking, recursion, matrix]
relatedLessons: [a9-n-queens, a9-constraint-backtracking, a1-recursion, a1-strings-stringbuilder, a9-pruning]
companies: []
timeToSolve: 40
---

## 1. Problem restatement

You have a board with n rows and n columns. Put n queens on it so that no two attack each other. Queens attack along rows, columns and both kinds of diagonals.

Return **all** boards for which this works. A board is a list of n strings, one per row. Each string has n characters: `Q` for a queen and `.` for an empty square. The boards may come in any order.

**Example 1**

- Input: `n = 4`
- Output: `[[".Q..", "...Q", "Q...", "..Q."], ["..Q.", "Q...", "...Q", ".Q.."]]`
- Why: these are the only two ways to place four queens in peace.

**Example 2**

- Input: `n = 1`
- Output: `[["Q"]]`
- Why: a single queen has nobody to attack.

**What the problem statement guarantees**

- 1 ≤ n ≤ 9.
- The order of the boards in the answer does not matter.

## 2. Practice first: try it before reading on

If you have not solved this problem yet, stop here and try it. Everything below this section stays hidden until you ask for it.

**How to practise**

1. Take a sheet of squared paper and find both boards for n = 4 with a pencil and an eraser.
2. Watch what you erase, and when.
3. Set a timer for 40 minutes, talk out loud, and write the code.
4. Compare the number of boards for n = 1 to 6 with 1, 0, 0, 2, 10, 4.
5. Print the boards for n = 4 and look at them. Are there two different ones?

> [!HINT] Hint 1: a small nudge
> How many queens can stand in one row? How many must stand in each row? Decide one small thing at a time, always in the same order.

> [!HINT] Hint 2: the kind of tool you need
> Write a method that fills one row and calls itself for the next one. It tries every column that is not attacked. When the call comes back, take the queen off again, so that the next column starts from the same position.

> [!HINT] Hint 3: almost the whole plan
> Remember one column per row, and three lists of marks: used columns, used values of row − column, used values of row + column. A square is safe if none of its three marks is set. Set the marks, go to the next row, clear them. When all rows are filled, turn the remembered columns into n new strings and add them to the answer.

**Check yourself before revealing the walkthrough**

- [ ] n = 4 gives two different boards, and n = 2 gives an empty list, not a list with an empty board
- [ ] I know which parts of my state need an undo step, and which do not
- [ ] A board that is already in the answer does not change when the search goes on
- [ ] I can say how many characters the answer has for n = 9

## 3. Interview script: understand the problem (≈3 min)

**Me:** I return every complete board, as lists of strings. Is any order of the boards fine?

**Interviewer:** Any order.

**Me:** And a board and its mirror image are two boards?

**Interviewer:** Yes, both belong in the answer.

**Me:** What do I return if there is no way, for example for n = 2?

**Interviewer:** An empty list.

**Me:** How large can n get? The number of boards could be the main cost.

**Interviewer:** 9 at most. What would the answer look like then?

**Me:** I remember that there are 92 boards for n = 8 and 352 for n = 9. With 81 characters per board that's 28,512 characters. That's small. So the search is the thing to look at, but I should be careful with how often I build strings.

**Me:** Let me try n = 4 on paper. I start with a queen in the corner.

```text
Q . . .      Q . . .      Q . . .      Q . . .
x x . .      x x Q .      x x . Q      x x . Q
. . . .      x x x x      x . x x      x Q x x
. . . .      . . . .      . . . .      x x x x
```

**Me:** Row 1 leaves columns 2 and 3. With column 2, row 2 is completely attacked. So I erase that queen and take column 3. Then row 2 takes column 1, and now row 3 is completely attacked. I erase again, all the way back to the corner. So no board has a queen in the corner. I move the first queen one step to the right and find the first board.

**Interviewer:** You erase a lot.

**Me:** Yes, and the program must do the same: take back exactly what it did.

### Given constraints

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ n ≤ 9 | A search over the rows is realistic. But n^n is 387,420,489 for n = 9, so checking only full boards is too slow. |
| All boards are returned | The output has S · n² characters for S boards. No program can be faster than writing them. |
| A row is a string of `Q` and `.` | The internal form can be different. I only have to produce strings at the end. |
| Any order | I can add the boards in the order in which I find them. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Mirrored boards count separately | No grouping. |
| No way means an empty list | No special case for n = 2 and n = 3. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The caller may change a returned board | So every board gets a list of its own. Two boards must not share one. |

### Edge cases I will keep in mind

- n = 1: one board with one queen.
- n = 2 and n = 3: an empty list.
- n = 4: the first size after that with solutions, and good for tracing.
- n = 9: the largest input, 352 boards.

## 4. Think out loud: from first idea to best solution

> "I begin with the version that tries everything and checks at the end, so that I have something correct. Then I put the queens on a real character board, look for attackers before placing, and take each queen off again. Then I ask what I need the character board for at all. And at the end I look at the strings, because the output is part of the cost."

### Approach 1: Try every column in every row (too slow for n = 9)

#### What I say out loud

> "Each row needs exactly one queen, because there are as many queens as rows. So I try all n columns in each of the n rows. That's n to the power of n boards. For each full board I check all pairs, and I draw the ones that pass. For n = 8 that's 16.8 million boards, for n = 9 already 387 million."

#### Intuition

I do not need a real board for this. One number per row is enough: `queenCol[r]` is the column of the queen in row r. The strings are drawn only for boards that pass the check.

```text
queenCol = [1, 3, 0, 2]      row 0  . Q . .
                             row 1  . . . Q
                             row 2  Q . . .
                             row 3  . . Q .
```

The method `fill(row)` works like an odometer with n wheels. The last row changes fastest.

#### Algorithm

1. `fill(row)`: if all rows are filled, check the board. If it is fine, draw it and add it to the answer.
2. Otherwise set `queenCol[row]` to each column in turn, and call `fill(row + 1)`.
3. The check compares each pair: a column distance of 0 means the same column, and a column distance equal to the row distance means a common diagonal.

#### Why it is correct

Every valid board has exactly one queen per row, so it appears among the n^n combinations, and only once. Every combination is checked completely before it is added. So the answer contains all valid boards and no others.

#### Dry run

n = 4. There are 4^4 = 256 boards. A few of them:

| Board number | queenCol | First conflict | Added? |
|---|---|---|---|
| 1 | 0 0 0 0 | rows 0 and 1, same column | no |
| 2 | 0 0 0 1 | rows 0 and 1, same column | no |
| … | | | |
| 115 | 1 3 0 2 | none | **yes** |
| 116 | 1 3 0 3 | rows 1 and 3, same column | no |
| … | | | |
| 142 | 2 0 3 1 | none | **yes** |
| … | | | |
| 256 | 3 3 3 3 | rows 0 and 1, same column | no |

The first 16 boards all begin with 0 0. They all fail because of the same two queens.

#### Java code

```java title="Approach 1: every column in every row (only for small n)"
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

class Solution {
    private int[] queenCol;                      // queenCol[r] = column of the queen in row r

    public List<List<String>> solveNQueens(int n) {
        queenCol = new int[n];
        List<List<String>> boards = new ArrayList<>();
        fill(0, boards);
        return boards;
    }

    private void fill(int row, List<List<String>> boards) {
        if (row == queenCol.length) {
            if (peaceful()) boards.add(draw());
            return;
        }
        for (int col = 0; col < queenCol.length; col++) {
            queenCol[row] = col;
            fill(row + 1, boards);
        }
    }

    private boolean peaceful() {
        for (int lower = 1; lower < queenCol.length; lower++) {
            for (int upper = 0; upper < lower; upper++) {
                int across = Math.abs(queenCol[lower] - queenCol[upper]);
                if (across == 0 || across == lower - upper) return false;
            }
        }
        return true;
    }

    private List<String> draw() {
        List<String> board = new ArrayList<>();
        for (int col : queenCol) {
            char[] line = new char[queenCol.length];
            Arrays.fill(line, '.');
            line[col] = 'Q';
            board.add(new String(line));
        }
        return board;
    }
}
```

#### Time complexity

**O(n^n · n² + S · n²)**, where S is the number of valid boards. There are n^n full boards, each check compares at most n(n − 1)/2 pairs, and drawing one board costs n² characters. Counted for n = 8: 19,173,961 calls and 50,199,400 compared pairs. For n = 9 it is 435,848,050 calls and 1,285,408,377 compared pairs. With the rough guide of 10^8 simple steps per second, that means many seconds.

#### Space complexity

**O(n)** besides the answer: one array and at most n + 1 open calls. The answer itself has O(S · n²) characters. It does not count as auxiliary space, because every solution has to return it.

#### The bridge to the next approach

> "When I did it on paper, I never put a queen on an attacked square. My program does it all the time. It places two queens in one column and then tries all ways to fill the rows below. I should look for attackers first. And if I keep a character board like the one on paper, looking is easy: I walk from the square upwards in three directions."

### Approach 2: Work on a real board and erase

#### What I say out loud

> "I keep one n × n character board. For the current row, I look at each square: is there a queen straight above, or on one of the two diagonals above? If not, I write a Q, solve the next row, and then write the dot back. When all rows are filled, I copy the board into strings, because the board itself will be changed again."

#### Intuition

This is **backtracking**: make a choice, explore everything that follows from it, take the choice back, make the next one. (See [[a9-constraint-backtracking|Constraint Backtracking]].)

Only the rows above the current one contain queens. So three directions are enough:

```text
row 0     \  .  |  .  /
row 1     .  \  |  /  .
row 2     .  .  ?  .  .       the rows below are still empty
row 3     .  .  .  .  .
row 4     .  .  .  .  .
```

Here is the board at the key moments for n = 4. Look at the pictures 2, 4 and 5: they show the eraser.

```text
1: placed (1,2)    2: erased (1,2)    3: placed (2,1)
   Q . . .            Q . . .            Q . . .
   . . Q .            . . . .            . . . Q
   . . . .            . . . .            . Q . .
   . . . .            . . . .            . . . .

4: erased (2,1)    5: also (1,3),(0,0) 6: placed (3,2)
   Q . . .            . . . .            . Q . .
   . . . Q            . . . .            . . . Q
   . . . .            . . . .            Q . . .
   . . . .            . . . .            . . Q .
```

In picture 5 the board is as empty as at the start. That is the point of the undo: the second half of the search must not see anything of the first half.

#### Algorithm

1. Fill the board with dots.
2. `place(row)`: if all rows are filled, make n strings from the board and add them to the answer.
3. Otherwise, for each column: walk upwards from the square, one row at a time. If a queen stands in the same column, on the left diagonal or on the right diagonal, skip the column.
4. Write `Q`, call `place(row + 1)`, write `.`.

#### Why it is correct

**Invariant** (true whenever `place(row)` starts): the rows above hold one queen each, no two of them attack each other, and all other squares are dots.

- A queen is written only on a square that no queen above attacks. So the invariant holds for the call one row down.
- After that call, the dot is written back. By the same rule, the call below has also restored everything it changed. So the next column starts from the same position.
- An attacked square is skipped. All boards below it would contain two queens that attack each other, so no valid board is lost.
- Different choices give different boards, so none is added twice.

#### Dry run

n = 4, from the start to the first board. "x" lists the refused columns.

| Row | Refused before | Placed | What follows |
|---|---|---|---|
| 0 | | (0, 0) | |
| 1 | 0, 1 | (1, 2) | |
| 2 | 0, 1, 2, 3 | | nothing free: back, **erase (1, 2)** |
| 1 | | (1, 3) | |
| 2 | 0 | (2, 1) | |
| 3 | 0, 1, 2, 3 | | nothing free: back, **erase (2, 1)** |
| 2 | 2, 3 | | nothing left: back, **erase (1, 3)** |
| 1 | | | no column left: back, **erase (0, 0)** |
| 0 | | (0, 1) | |
| 1 | 0, 1, 2 | (1, 3) | |
| 2 | | (2, 0) | |
| 3 | 0, 1 | (3, 2) | row 4: copy the board, first answer |

The search then erases (3, 2), refuses (3, 3), and goes on. The second board is found below (0, 2). The whole search makes 17 calls instead of 341.

#### Java code

```java title="Approach 2: a character board, checked upwards"
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

class Solution {
    public List<List<String>> solveNQueens(int n) {
        char[][] board = new char[n][n];
        for (char[] line : board) {
            Arrays.fill(line, '.');
        }
        List<List<String>> boards = new ArrayList<>();
        place(board, 0, boards);
        return boards;
    }

    /** Rows 0 to row - 1 hold one queen each, and the rows below are empty. */
    private void place(char[][] board, int row, List<List<String>> boards) {
        if (row == board.length) {
            List<String> copy = new ArrayList<>();
            for (char[] line : board) {
                copy.add(new String(line));      // a snapshot: the board changes again
            }
            boards.add(copy);
            return;
        }
        for (int col = 0; col < board.length; col++) {
            if (attacked(board, row, col)) continue;
            board[row][col] = 'Q';
            place(board, row + 1, boards);
            board[row][col] = '.';               // undo: take the queen off again
        }
    }

    /** Looks from (row, col) straight up and along both diagonals. */
    private boolean attacked(char[][] board, int row, int col) {
        for (int up = 1; up <= row; up++) {
            if (board[row - up][col] == 'Q') return true;
            if (col - up >= 0 && board[row - up][col - up] == 'Q') return true;
            if (col + up < board.length && board[row - up][col + up] == 'Q') return true;
        }
        return false;
    }
}
```

#### Time complexity

**O(n! · n² + S · n²)** as an upper bound. No column is used twice, so there are at most n · (n − 1) · … partial boards per level, fewer than 3 · n! together. Each tries n columns, and each column costs up to n steps upwards. Counted: 2,057 calls for n = 8, and 8,394 calls with 206,451 steps upwards for n = 9. The S · n² is for copying the boards.

#### Space complexity

**O(n²)** besides the answer: the board has n² characters, and there are at most n + 1 open calls.

#### The bridge to the next approach

> "Two things bother me. First, I walk upwards for every square, although I placed those queens myself and could have made a note. Second, I keep n² characters only to store n queens. If I keep the column of each row and one mark for each attacked line, both go away: the check becomes three look-ups, and I draw a board only when I have one."

### Approach 3: Keep columns and marks, draw at the end (recommended)

#### What I say out loud

> "The state of the search is small. One column per row, for drawing. And marks for the lines that are taken: n columns, 2n − 1 diagonals in one direction, 2n − 1 in the other. A diagonal is named by row minus column or by row plus column. I set three marks when I place a queen, and I clear the same three when the call returns. The strings are made only for finished boards."

#### Intuition

Walking down to the right, the row and the column both grow by 1, so `row - col` stays the same. Walking down to the left, one grows and the other shrinks, so `row + col` stays the same. For n = 4:

```text
row - col + 3                row + col
     0  1  2  3                   0  1  2  3
0    3  2  1  0              0    0  1  2  3
1    4  3  2  1              1    1  2  3  4
2    5  4  3  2              2    2  3  4  5
3    6  5  4  3              3    3  4  5  6
```

The `+ 3` (in general `+ n - 1`) is there because `row - col` starts at −(n − 1), and an array index cannot be negative.

The two kinds of state behave differently, and this is worth a look:

| State | Undo needed? | Why |
|---|---|---|
| `queenCol[row]` | no | The next choice for this row overwrites it, and nobody reads entries of later rows before they are written again. |
| `colUsed`, `downUsed`, `upUsed` | yes | The next choice sets *other* entries. The old ones would stay true. |

Here is the whole search for n = 4, with all 17 calls. Squares that follow each other without another choice share a box.

```mermaid title="All queens placed for n = 4, as (row, column). X: no free square in the next row"
flowchart TD
    S["empty"] --> A["(0,0)"]
    S --> B["(0,1), (1,3)"]
    S --> C["(0,2), (1,0)"]
    S --> D["(0,3)"]
    A --> A1["(1,2) X"]
    A --> A2["(1,3), (2,1) X"]
    B --> B1["(2,0), (3,2): board 1"]
    C --> C1["(2,3), (3,1): board 2"]
    D --> D1["(1,0), (2,2) X"]
    D --> D2["(1,1) X"]
```

Every X is an early end. With the first queen in a corner there is no solution for n = 4, and the program finds that out after placing at most three queens.

#### Algorithm

1. Create `queenCol` and the three arrays of marks.
2. `place(row)`: if `row` is n, draw the board and add it.
3. For each column, compute the two diagonal numbers. If one of the three marks is set, go to the next column.
4. Store the column, set the marks, call `place(row + 1)`, clear the marks.
5. `draw()` makes one new string per row: n dots, with a `Q` at `queenCol[r]`.

#### Why it is correct

- **Only valid boards:** when a call starts, the marks are exactly the lines of the queens above. A queen is placed only if her column and both diagonals are unmarked, so she attacks nobody. A board with n rows filled this way is valid.
- **All valid boards:** take any valid board. Its queen in row r is attacked by none of the queens above, so the search does not refuse her. Row by row, the search reaches this board.
- **No board twice:** two different paths through the search differ in the column of some row.
- **The marks stay right:** two queens on the board never share a line, so clearing three marks removes exactly what this queen has set.
- **Boards in the answer never change:** `draw()` creates new strings and a new list. The search goes on with its own arrays.

**The 20-second version to say to the interviewer:**

> "I fill the rows from top to bottom. A square is refused only if its column or one of its diagonals is taken by a queen above, and such a conflict can't disappear later. So I skip only hopeless boards, and every valid board survives. The marks always describe the queens above, because I clear exactly what I set. Each finished board is drawn into new strings, so later steps can't change it."

#### Dry run

n = 4, below the first queen (0, 1), which leads to board 1. `down` is row − col + 3, and `up` is row + col.

| Square | down, up | Marked | Action | Columns, down, up in use afterwards |
|---|---|---|---|---|
| (0, 1) | 2, 1 | | place | {1}, {2}, {1} |
| (1, 0) | 4, 1 | up | skip | |
| (1, 1) | 3, 2 | column | skip | |
| (1, 2) | 2, 3 | down | skip | |
| (1, 3) | 1, 4 | | place | {1, 3}, {1, 2}, {1, 4} |
| (2, 0) | 5, 2 | | place | {0, 1, 3}, {1, 2, 5}, {1, 2, 4} |
| (3, 0) | 6, 3 | column | skip | |
| (3, 1) | 5, 4 | column, down, up | skip | |
| (3, 2) | 4, 5 | | place, **draw** 1 3 0 2 | all, {1, 2, 4, 5}, {1, 2, 4, 5} |
| undo (3, 2) | 4, 5 | | clear | {0, 1, 3}, {1, 2, 5}, {1, 2, 4} |
| (3, 3) | 3, 6 | column | skip, then undo (2, 0) | {1, 3}, {1, 2}, {1, 4} |
| (2, 1), (2, 2), (2, 3) | | column; up; column and down | skip, then undo (1, 3) | {1}, {2}, {1} |
| end of row 1 | | | undo (0, 1) | {}, {}, {} |

Read the last column from the middle to both ends: the sets shrink in exactly the reverse order in which they grew. In the end, all marks are clear, and row 0 goes on with column 2.

#### Java code

```java title="Approach 3: one column per row and three arrays of marks (recommended)"
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

class Solution {
    private int[] queenCol;                      // queenCol[r] = column of the queen in row r
    private boolean[] colUsed, downUsed, upUsed;

    public List<List<String>> solveNQueens(int n) {
        queenCol = new int[n];
        colUsed = new boolean[n];
        downUsed = new boolean[2 * n - 1];       // "\" diagonals, number row - col + n - 1
        upUsed = new boolean[2 * n - 1];         // "/" diagonals, number row + col
        List<List<String>> boards = new ArrayList<>();
        place(0, n, boards);
        return boards;
    }

    private void place(int row, int n, List<List<String>> boards) {
        if (row == n) {
            boards.add(draw());
            return;
        }
        for (int col = 0; col < n; col++) {
            int down = row - col + n - 1, up = row + col;
            if (colUsed[col] || downUsed[down] || upUsed[up]) continue;
            queenCol[row] = col;
            colUsed[col] = downUsed[down] = upUsed[up] = true;
            place(row + 1, n, boards);
            colUsed[col] = downUsed[down] = upUsed[up] = false;   // undo all three
        }
    }

    private List<String> draw() {
        List<String> board = new ArrayList<>();
        for (int col : queenCol) {
            char[] line = new char[queenCol.length];
            Arrays.fill(line, '.');
            line[col] = 'Q';
            board.add(new String(line));
        }
        return board;
    }
}
```

#### Time complexity

**O(n! · n + S · n²)** as an upper bound: fewer than 3 · n! calls with n columns each, constant work per column, and n² characters for each of the S boards.

The real search is much smaller. For n = 9: 8,394 calls and 72,378 tested squares, and S = 352 boards with 28,512 characters. Both parts are far from any limit. The output alone needs S · n² steps, so no solution that writes the boards as characters can do without that part.

#### Space complexity

**O(n)** besides the answer: 6n − 2 array entries together, and at most n + 1 open calls. The answer has O(S · n²) characters.

#### The bridge to the next approach

> "The search is lean now. Look at the drawing instead. For n = 9 I create 352 · 9 = 3,168 strings. But how many different ones are there? A row is determined by the column of its queen. So there are only nine different rows. I build the same nine strings again and again."

### Approach 4: Reuse n ready-made rows

#### What I say out loud

> "For n columns there are only n possible row strings. I make them once. While searching, I remember for each row which of these strings it uses. A finished board is then a new list with n references. Strings in Java can't be changed, so sharing them is safe. The list must be new for each board, though."

#### Intuition

For n = 4 there are four rows, and both boards are made from them:

```text
rows[0] = "Q..."      rows[1] = ".Q.."
rows[2] = "..Q."      rows[3] = "...Q"

board 1 = [ rows[1], rows[3], rows[0], rows[2] ]
board 2 = [ rows[2], rows[0], rows[3], rows[1] ]
```

A Java `String` is **immutable**: no method can change its characters. So nobody can damage one board by working on another. (See [[a1-strings-stringbuilder|Strings and StringBuilder]].) A list is different. It can be changed, so each board needs its own.

#### Algorithm

1. Build `rows[c]` for every column c.
2. Search as in Approach 3, but store `chosen[row] = rows[col]` instead of the column.
3. When all rows are filled, copy `chosen` into a new `ArrayList` and add it.

#### Why it is correct

The search is the one from Approach 3, so it reaches the same boards. `rows[c]` is the string that `draw()` would have made for column c. The copy freezes the n references of the moment. Later steps overwrite entries of `chosen`, but not of the copy.

#### Dry run

n = 4. The search is the same as before. Here is what happens to `chosen` and to the answer.

| Moment | chosen | Answer |
|---|---|---|
| (0, 1), (1, 3), (2, 0) placed | `.Q..` `...Q` `Q...` – | empty |
| (3, 2) placed, all rows filled | `.Q..` `...Q` `Q...` `..Q.` | copy added: board 1 |
| (0, 2), (1, 0), (2, 3) placed | `..Q.` `Q...` `...Q` `..Q.` (old) | board 1, unchanged |
| (3, 1) placed, all rows filled | `..Q.` `Q...` `...Q` `.Q..` | copy added: board 2 |

In the third line, the last entry is still the one from board 1. That is harmless, because it is overwritten before it is read again.

#### Java code

```java title="Approach 4: boards made from n shared row strings"
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

class Solution {
    private String[] rows;                       // rows[c] = the line with the queen in column c
    private String[] chosen;                     // chosen[r] = the line used for row r
    private boolean[] colUsed, downUsed, upUsed;

    public List<List<String>> solveNQueens(int n) {
        rows = new String[n];
        for (int col = 0; col < n; col++) {
            char[] line = new char[n];
            Arrays.fill(line, '.');
            line[col] = 'Q';
            rows[col] = new String(line);
        }
        chosen = new String[n];
        colUsed = new boolean[n];
        downUsed = new boolean[2 * n - 1];
        upUsed = new boolean[2 * n - 1];
        List<List<String>> boards = new ArrayList<>();
        place(0, n, boards);
        return boards;
    }

    private void place(int row, int n, List<List<String>> boards) {
        if (row == n) {
            boards.add(new ArrayList<>(Arrays.asList(chosen)));   // n references, no new text
            return;
        }
        for (int col = 0; col < n; col++) {
            int down = row - col + n - 1, up = row + col;
            if (colUsed[col] || downUsed[down] || upUsed[up]) continue;
            chosen[row] = rows[col];
            colUsed[col] = downUsed[down] = upUsed[up] = true;
            place(row + 1, n, boards);
            colUsed[col] = downUsed[down] = upUsed[up] = false;
        }
    }
}
```

#### Time complexity

**O(n! · n + n² + S · n)** as an upper bound: the same search, n² characters once for the ready-made rows, and n references per board. For n = 9 that is 81 characters and 3,168 references, instead of 28,512 characters.

This does not contradict the lower bound of Approach 3. The boards are not written as characters any more. Whoever prints them still has to go through S · n² characters.

#### Space complexity

**O(n²)** besides the answer: the n ready-made rows, which are also part of the answer if there is one. The answer needs O(S · n) references plus these n² characters, instead of O(S · n²) characters.

## 5. Comparison table

S is the number of valid boards: 2 for n = 4, 92 for n = 8, 352 for n = 9. Nothing depends on chance, so the expected and the worst case are the same. The n! bounds are far above the real work. The answer itself is not counted as auxiliary space.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Every column in every row (too slow for n = 9) | O(n^n · n²) | O(n^n · n²) | O(n) |
| 2. Real board, check upwards, erase | O(n! · n² + S · n²) | the same | O(n²) |
| 3. Columns and marks, draw at the end | O(n! · n + S · n²) | the same | O(n) |
| 4. Reuse n ready-made rows | O(n! · n + n² + S · n) | the same | O(n²) |

Counted with counters in the code:

| Approach | Calls, n = 8 | Calls, n = 9 | Work for the check, n = 9 | Characters written, n = 9 |
|---|---|---|---|---|
| 1 | 19,173,961 | 435,848,050 | 1,285,408,377 pairs | 28,512 |
| 2 | 2,057 | 8,394 | 206,451 steps upwards | 28,512 for the copies, plus 81 dots at the start and 2 per queen placed |
| 3 | 2,057 | 8,394 | 72,378 squares, up to 3 marks each | 28,512 |
| 4 | 2,057 | 8,394 | 72,378 squares, up to 3 marks each | 81 |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Every column in every row | No undo, nothing to get wrong | Hopeless for n = 9 | As the first spoken version, or to test small n |
| 2. Real board | Looks like the picture on paper; easy to debug by printing | Walks upwards for each square; n² memory | When diagonal numbers don't come to mind |
| 3. Columns and marks | Constant work per square, small state | Three marks to clear, one offset | The answer |
| 4. Ready-made rows | Hardly any string work, small answer in memory | A few more lines; the caller gets shared strings | When there are many boards, or as a finishing touch |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. It separates the search from the drawing, and both parts are easy to explain.

**Is it optimal?** The part for writing the boards cannot be avoided if every board gets its own characters. For the search, no formula is known that would list all boards directly for every n. The search visits more partial boards than it needs: for n = 9, there are 8,394 calls for 352 results. Trying to predict dead ends earlier costs more than it saves at this size.

**When is another one better?** Approach 4 when memory for the answer matters. Approach 2 when you want to see the board in a debugger. If only the number of boards is wanted, the bitmasks of [[nc-n-queens-ii|N-Queens II]] are shorter and faster, because there is nothing to draw.

**When to stop:** after Approach 3 works on n = 4. Mention the ready-made rows in one sentence. It shows that you thought about the output, not only about the search.

## 7. Interview script: code it and test it

### What I say while coding

> "`queenCol` has one entry per row. That's all I need for drawing."

> "The marks: n columns and twice 2n − 1 diagonals. The offset n − 1 makes the difference non-negative."

> "In `place`, the base case comes first: all rows are filled, draw and return."

> "I compute both diagonal numbers once and use the same variables for setting and for clearing. So I can't clear a different entry by accident."

> "`queenCol[row]` isn't reset. The next column overwrites it."

> "`draw` builds new strings from the columns. Nothing in the answer points to the arrays of the search."

### Testing out loud

**Normal case, n = 4:** below (0, 0), row 2 or row 3 has no free square. Below (0, 1), the dry run gives 1 3 0 2, drawn as `.Q..`, `...Q`, `Q...`, `..Q.`. Below (0, 2) comes 2 0 3 1, the mirror image. Below (0, 3), nothing. Two boards. Correct.

**n = 1:** the arrays of marks have length 1. (0, 0): `down` = 0, `up` = 0, place, `row == n`, draw `Q`. Returns `[["Q"]]`. Correct.

**n = 2:** (0, 0) marks column 0, `down` 1, `up` 0. In row 1, column 0 is taken, and (1, 1) has `down` 1, taken. (0, 1) marks column 1, `down` 0, `up` 1. In row 1, (1, 0) has `up` 1, taken, and column 1 is taken. Returns `[]`.

**n = 3:** (0, 0) allows only (1, 2). Then (2, 0) is blocked by its column, (2, 1) by `up` 3, and (2, 2) by its column. (0, 1) blocks all of row 1. (0, 2) allows only (1, 0), and then (2, 1) is blocked by `down` 3, which it shares with (1, 0). Returns `[]`, an empty list and not a list with an empty board.

**Largest input, n = 9:** 352 boards after 8,394 calls, at most 10 of them open at once. I compared the boards with an independent brute force over all 362,880 orders of the columns: the same set.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | Output format, any order, empty list for no solution |
| n = 4 on paper | 4 min | Placing, getting stuck, erasing |
| Approaches in words | 7 min | One queen per row, refuse early, names of the diagonals |
| Code | 10 min | Marks, `place`, `draw` |
| Trace | 6 min | n = 4 to the first board, with one undo |
| Complexity | 4 min | n! as a bound, S · n² for the output |
| Follow-ups | 10 min | Counting, one board, ready-made rows |

**Where the time should go:** the undo. Most wrong programs for this problem have the right idea, and forget to restore something or add a list that changes later.

**If you get stuck:**

1. If the diagonal numbers don't come, write `attacked` as a walk upwards on a character board. You can replace it later, and the rest of the code stays.
2. If boards are missing, print every "place" and every "erase" for n = 4. They must come in matching pairs, like brackets.
3. If all boards in the answer look the same, you have added the same list several times. Add a copy.
4. If drawing gets in the way, first collect the arrays of columns as text such as `1302`, and write `draw` at the end.

## 9. Interviewer challenges

### About the state

#### Which parts of your state do you have to restore, and why not all?

**What they are testing:** whether the undo is understood or memorised.

**How to reason:** for each piece of state, ask who reads it next, and whether it will be written before that.

**What I say:** "The marks must be cleared. The next column sets different entries, and the old ones would still say 'taken'. `queenCol[row]` needs no reset. It is overwritten by the next queen in this row, and `draw` reads it only when all rows have been written on the current path."

**Nuance:** on the character board of Approach 2, the undo is needed as well: the next queen goes to another square, so the old `Q` would stay. I tried leaving it out. For n = 4 the answer is empty, and for n = 5 only one of the 10 boards is found.

#### Can a board in your answer change after you have added it?

**What they are testing:** whether you know the difference between a reference and a copy.

**How to reason:** follow the objects. Which list is in the answer, and who else holds it?

**What I say:** "No. `draw` creates a new list with new strings for each board. The search only touches its own arrays. If I added a list that I keep changing, all boards in the answer would be the same object."

**Nuance:** a hidden version of this bug is `Arrays.asList(chosen)` in Approach 4. It makes a list that still looks at the array. For n = 4 I got the "board" `...Q`, `.Q..`, `..Q.`, `.Q..` twice: whatever was in the array at the end. `new ArrayList<>(…)` around it makes a real copy.

### About complexity

#### What is the time complexity, including the output?

**What they are testing:** whether you count the cost of producing the answer.

**How to reason:** split the work into the search and the drawing.

**What I say:** "The search is at most O(n! · n), since no two queens share a column. The real tree is far smaller: 8,394 calls for n = 9. Drawing costs n² characters per board, so S · n². Writing out all boards needs that much in any solution, so it's a lower bound for this output format."

**Nuance:** S has no simple formula. It does not even always grow: 10 boards for n = 5, and 4 for n = 6. So I keep S as a variable of its own.

#### Would you use bitmasks here?

**What they are testing:** whether you choose a tool for a reason.

**How to reason:** ask what the masks save, and what you still need.

**What I say:** "Three `int`s could replace the three arrays, and the undo of the marks would disappear. But I'd still need the column of each row for drawing. For n up to 9, both take no noticeable time. I'd use masks if I only had to count, and arrays here, because they are easier to read."

**Nuance:** with masks, the column has to be recovered from a bit, for example with `Integer.numberOfTrailingZeros(queen)`.

## 10. Follow-up questions the interviewer might ask

**"Return only the number of boards."**
Leave out `queenCol` and `draw`, and add up the results. Then the state fits into three numbers. See [[nc-n-queens-ii|N-Queens II]]. O(n!) time as an upper bound, O(n) memory.

**"Return any one board."**
Let `place` return a boolean, and stop as soon as it is true. Then the marks need no clearing on the way out. The same bounds as before, but usually far fewer calls. For very large n, there are direct constructions that write down one board in O(n) time, and a search is the wrong tool.

**"Use the mirror symmetry."**
Search only the first ⌊n/2⌋ columns of row 0, and add for each board also its mirror image, with column n − 1 − c in each row. For odd n, search the middle column once and add those boards without mirroring. That halves the search, but not the output: still O(S · n²) for writing the boards, with O(n) additional memory.

**"The caller wants to look at one board at a time."**
Do not collect a list. Pass a `Consumer<List<String>>` and call it for each finished board. Then the memory is O(n) for the search plus one board of n² characters, whatever S is. The time stays the same.

**"Check whether a given board is valid."**
Go through all squares. For each queen, test and set her row, column and both diagonals, and count the queens. O(n²) time, O(n) memory. It is the inside of `place` without the search.

**"Some squares are not allowed."**
One more condition before placing. The search gets smaller, and mirroring is no longer possible. This is [[cses-chessboard-and-queens|Chessboard and Queens]]. O(n! · n + S · n²) time.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Trying all squares for each queen.** For n = 9, choosing 9 of 81 squares gives about 2.6 · 10^11 combinations. One queen per row removes nearly all of them.
- **Checking only at the end.** Correct, but a conflict in the first two rows is then rediscovered millions of times.
- **Looking in all eight directions.** The rows below are empty, and the own row has no other queen. Three directions are enough.
- **Forgetting the output in the complexity.** The boards have S · n² characters, and somebody has to write them.

### Implementation mistakes

Every output below comes from running the mistake.

> [!MISTAKE] Adding a list that changes later
> In Approach 4 with `boards.add(Arrays.asList(chosen))`, n = 4 returns two "boards" that are both `["...Q", ".Q..", "..Q.", ".Q.."]`. The number of boards is right, so a test that only counts them does not notice.

> [!MISTAKE] Not taking the queen off again
> Without `board[row][col] = '.'`, Approach 2 returns `[]` for n = 4. For n = 5 it finds one board instead of ten.

- **Not clearing one of the marks:** if `upUsed` stays set, n = 4 returns `[]`, and n = 5 returns one board.
- **Checking only one diagonal:** without `upUsed`, n = 4 returns 7 boards, and n = 5 returns 23 instead of 10.
- **No offset for `row - col`:** n = 4 stops with `ArrayIndexOutOfBoundsException: Index -1 out of bounds for length 7`.
- **In Approach 2, leaving out the test `col - up >= 0`:** the walk to the upper left leaves the board, with the same kind of exception.

## 12. Pattern recognition

**The pattern:** backtracking that lists all solutions. One decision per level, a constant-time check before going deeper, an exact undo afterwards, and a copy of the solution at the bottom.

**Signals in the problem statement:**

- "Return all …" with a very small limit such as n ≤ 9.
- Objects that must not be in conflict with each other, two at a time.
- A natural order of decisions: row by row, position by position.
- "In any order": the search may deliver the results as it finds them.

**Related problems in this list:**

- [[nc-n-queens-ii|N-Queens II]]: only the number, so the state can shrink to three integers.
- [[cses-chessboard-and-queens|Chessboard and Queens]]: a fixed 8 × 8 board with forbidden squares.
- [[nc-permutations|Permutations]]: the same skeleton, with "not used yet" as the only rule.
- [[nc-word-search|Word Search]]: a mark on a board that is taken back when the call returns.
- [[nc-palindrome-partitioning|Palindrome Partitioning]]: also lists all solutions, and copies the current one at the bottom.

**Takeaway:** for every line that changes shared state before the recursive call, there is one line after it that changes it back. And what goes into the answer is a copy.

## 13. 60-second revision card

**Key insight:** one queen per row. A square is safe if its column, its `row - col` and its `row + col` are unused. Keep the search state small, and draw a board only when it is complete.

**Invariant:** when `place(row)` starts, the marks describe exactly the queens in the rows above, and none of these attack each other.

**Complexity:** at most O(n! · n) for the search, plus O(S · n²) for the output. For n = 9: 8,394 calls, 352 boards. O(n) memory besides the answer.

**Code skeleton:**

```java title="N-Queens: columns, marks, draw at the end"
import java.util.ArrayList;
import java.util.List;

class Solution {
    private List<List<String>> boards;
    private int[] queenCol;
    private boolean[] colUsed, downUsed, upUsed;

    public List<List<String>> solveNQueens(int n) {
        queenCol = new int[n];
        colUsed = new boolean[n];
        downUsed = new boolean[2 * n - 1];
        upUsed = new boolean[2 * n - 1];
        boards = new ArrayList<>();
        place(0, n);
        return boards;
    }

    private void place(int row, int n) {
        if (row == n) {
            List<String> board = new ArrayList<>();
            for (int c : queenCol) board.add(".".repeat(c) + "Q" + ".".repeat(n - 1 - c));
            boards.add(board);
            return;
        }
        for (int col = 0; col < n; col++) {
            int down = row - col + n - 1, up = row + col;
            if (colUsed[col] || downUsed[down] || upUsed[up]) continue;
            queenCol[row] = col;
            colUsed[col] = downUsed[down] = upUsed[up] = true;
            place(row + 1, n);
            colUsed[col] = downUsed[down] = upUsed[up] = false;
        }
    }
}
```

**Main traps:**

- Clear all three marks after the call.
- Add the offset n − 1 to `row - col`, and give the diagonal arrays 2n − 1 entries.
- Every board in the answer is a new list.
- n = 2 and n = 3 return an empty list.

**What to say in one breath:** "I fill the board row by row and keep the column of each queen. Three boolean arrays tell me which columns and diagonals are taken, where the diagonals are numbered by row minus column and row plus column. For a free square I set the marks, solve the next row, and clear the marks. When all rows are filled, I draw the board into new strings. The search is bounded by n factorial, and the output costs n squared characters per board."
