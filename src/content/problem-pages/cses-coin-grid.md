---
problemId: cses-coin-grid
title: Coin Grid
source: cses
sourceUrl: https://cses.fi/problemset/task/1709
difficulty: hard
patterns: [additional, bipartite-matching, minimum-vertex-cover, konig]
relatedLessons: [a8-bipartite, a8-max-flow, a2-matrix, a6-dfs, a13-bitmasking]
companies: []
timeToSolve: 45
---

## 1. Problem restatement

You get a square grid with n rows and n columns. Each square is empty or holds one coin. In one move, you choose a row or a column and remove all coins in it.

Find the smallest number of moves that empties the grid. Print this number, and then the moves, one per line: `1 r` for row r, or `2 c` for column c. If several lists of moves are right, any of them is accepted.

**Example 1** (the CSES example)

- Input: `3`, then the rows `..o`, `o.o`, `...`
- Output: `2`, then `1 2` and `2 3`
- Why: row 2 takes two coins, and column 3 takes the last one. One move can't be enough, because the coins in row 1, column 3 and in row 2, column 1 share neither a row nor a column. `1 1` and `1 2` is right too.

**Example 2** (an extra example)

- Input: `5`, then the rows `oo...`, `o.o..`, `o..o.`, `....o`, `....o`
- Output: `4`, then `1 1`, `1 2`, `1 3` and `2 5`
- Why: three rows and one column remove everything. Column 1 has the most coins, but a list that starts with column 1 needs 5 moves here.

**What the problem statement guarantees**

- 1 ≤ n ≤ 100.
- Each of the n lines has n characters, and each is `.` (empty) or `o` (coin).
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. The code of the final solution is short. The hard part is to find out *why* a list of moves can't be improved.

**How to practise**

1. Set a timer for 45 minutes and talk out loud.
2. Solve Example 2 by hand. Then always take the line with the most coins, and compare.
3. For Example 2, try to convince a friend that 3 moves are not enough. Which coins would you point at?
4. Say a first solution. Up to which n would it work?
5. Write a solution for n = 100 that prints the moves too, not only the number.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Look at one coin. It leaves with its row or with its column, and there is no third way. So a coin is a link between one row and one column.

> [!HINT] Hint 2: the kind of tool you need
> Pick coins of which no two share a row or a column. Each of them needs its own move. So the largest such set is a lower limit for the answer. You can find it with a method that pairs members of two groups. Then ask whether this limit can always be reached.

> [!HINT] Hint 3: almost the whole plan
> Pair rows with columns through coins, as many as possible. Then start at each row without a partner. Go from a row to every column in which it has a coin, and from a column to its partner row. Mark everything you reach. Now go through the pairs. If the column of a pair is marked, remove the column. Otherwise remove the row.

**Check yourself before revealing the walkthrough**

- [ ] Example 2 gives 4 moves, not 5
- [ ] An empty grid gives `0` and no further line
- [ ] A full grid with n = 100 gives 100
- [ ] After my moves, no coin is left, and I have tested this with a program
- [ ] I can name coins that prove that fewer moves are impossible

## 3. Interview script: understand the problem (≈5 min)

**Me:** A move removes a whole row or a whole column. Does the order of the moves matter?

**Interviewer:** What do you think?

**Me:** No. At the end, a coin is gone if its row or its column was chosen at some point. So I choose a *set* of rows and columns, and each coin must lie on at least one of them. And I want the smallest set.

**Interviewer:** Yes. Try Example 2.

**Me:** Column 1 has three coins, the most of all lines. I take it. Then column 5 has two coins. After that, three single coins are left in rows 1, 2 and 3, and each needs its own move.

```text
     1 2 3 4 5            1 2 3 4 5            1 2 3 4 5
1    o o . . .       1    # o . . .       1    # o . . #
2    o . o . .       2    # . o . .       2    # . o . #
3    o . . o .       3    # . . o .       3    # . . o #
4    . . . . o       4    # . . . o       4    # . . . #
5    . . . . o       5    # . . . o       5    # . . . #

                     after column 1       after columns 1 and 5
```

**Me:** That's 5 moves. But if I take rows 1, 2 and 3 instead of column 1, only column 5 is missing. That's 4. So taking the fullest line is not safe.

**Interviewer:** Can you do it with 3?

**Me:** No. Look at the coins in row 1 column 2, row 2 column 3, row 3 column 4, and row 4 column 5. No two of them share a line, so each needs its own move. The answer is 4.

**Interviewer:** Keep that argument in mind.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ n ≤ 100 | There are 200 lines, so 2^200 sets of lines. Trying sets is impossible. Even n³ = 10^6 steps are cheap. |
| Each square is `.` or `o` | A coin is there or not. There are at most 10,000 coins. |
| Print the moves too | I need more than the number. I must be able to build the list. |
| Any valid solution is accepted | The order of the moves is free, and so is the choice between equally good lists. |
| Time limit 1 s | A method with about n³ steps is far inside the limit. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| The order of the moves doesn't matter | The answer is a set of lines, and nothing has to be simulated. |
| The number must be the smallest possible | Taking the fullest line first is not enough, as Example 2 shows. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| For an empty grid I print only `0` | The statement asks for k lines after the number, and k is 0. |
| Each line appears at most once in the output | Removing a line twice would be a wasted move. |

### Edge cases I will keep in mind

- An empty grid: `0`.
- n = 1 with a coin: `1`.
- A full grid: n moves.
- One full row, or one full column: 1 move, and it must be the right kind.
- Coins on the diagonal: each needs its own move.
- One full row that crosses one full column: 2 moves, one of each kind.

## 4. Think out loud: from first idea to best solution

> "Each coin leaves with its row or its column. I can try both for each coin, but that explodes. If I fix the rows, the columns are forced, which is better, but still exponential. Then I turn the question round: how many moves do I need *at least*? As many as there are coins without a common line. The largest number of such coins is a matching between rows and columns, and I know how to compute that. In all my examples, this limit is reached. First I use it to test line by line. Then I see how to read off the lines directly, and this also gives the proof."

The words for this: draw a node for each row and each column, and an edge for each coin. The graph is **bipartite**: each edge joins a row and a column. A set of nodes that touches every edge is a **vertex cover**. So we look for a **minimum vertex cover**.

```mermaid title="Example 1 as a graph: each edge is a coin"
flowchart LR
    R1["row 1"] --- C3["column 3"]
    R2["row 2"] --- C1["column 1"]
    R2 --- C3
```

### Approach 1: Row or column, for each coin (too slow)

#### What I say out loud

> "I go through the squares until I find a coin that's still there. I try to remove its row, and solve the rest. Then I put the row back, and try its column. I keep the shortest list."

#### Intuition

There are only two choices for a coin, so this is a search with two branches per step (**backtracking**). Here is the whole search for Example 1.

```mermaid title="Example 1: all choices"
flowchart TD
    A["coin in row 1, column 3"] -->|"row 1"| B["coin in row 2, column 1"]
    A -->|"column 3"| C["coin in row 2, column 1"]
    B -->|"row 2"| D["empty: 2 moves"]
    B -->|"column 1"| E["coin in row 2, column 3"]
    E -->|"row 2"| F["empty: 3 moves"]
    E -->|"column 3"| G["empty: 3 moves"]
    C -->|"row 2"| H["empty: 2 moves"]
    C -->|"column 1"| I["empty: 2 moves"]
```

Notice the two ends with 3 moves. The choice of column 1 for one coin of row 2 did not help the other coin of this row.

#### Algorithm

1. `clear(square, moves)`: all squares before `square` are empty. Go on to the next coin.
2. If there is none, compare `moves` with the best number, and store the lines if it is smaller.
3. Otherwise mark the row of the coin as removed and call `clear`. Take the mark back.
4. Do the same with the column.

#### Why it is correct

Take any smallest set of lines. It contains the row or the column of the first coin. So one of the two branches agrees with it. The same holds for the next coin, and so on. At the end of this way, every chosen line belongs to the smallest set, so there can't be more moves than in it. Every end of the search is an empty grid, so nothing wrong is stored.

#### Dry run

Example 2. The program makes 89 calls and reaches an empty grid 45 times.

| Empty grid | Lines removed | Moves | What happens |
|---|---|---|---|
| number 1, at call 6 | rows 1, 2, 3, 4, 5 | 5 | stored |
| number 2 | rows 1, 2, 3, 4 and column 5 | 5 | not better |
| number 3, at call 8 | rows 1, 2, 3 and column 5 | 4 | better, stored |
| numbers 4 to 45 | | at least 4 | not better |

It prints `4`, then `1 1`, `1 2`, `1 3` and `2 5`.

#### Java code

```java title="Approach 1: row or column, for each coin (only for small grids)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    static String[] grid;
    static boolean[] rowGone, columnGone;                   // the lines removed at the moment
    static boolean[] bestRows, bestColumns;
    static int bestMoves;

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        int n = Integer.parseInt(in.readLine().trim());
        grid = new String[n];
        for (int r = 0; r < n; r++) grid[r] = in.readLine().trim();
        rowGone = new boolean[n];
        columnGone = new boolean[n];
        bestMoves = Integer.MAX_VALUE;
        clear(0, 0);

        StringBuilder out = new StringBuilder().append(bestMoves).append('\n');
        for (int r = 0; r < n; r++) if (bestRows[r]) out.append("1 ").append(r + 1).append('\n');
        for (int c = 0; c < n; c++) if (bestColumns[c]) out.append("2 ").append(c + 1).append('\n');
        System.out.print(out);
    }

    /** All squares before number `square` (row by row) are empty after `moves` moves. */
    static void clear(int square, int moves) {
        int n = grid.length;
        while (square < n * n && !coin(square / n, square % n)) square++;
        if (square == n * n) {                              // no coin is left
            if (moves < bestMoves) {
                bestMoves = moves;
                bestRows = rowGone.clone();
                bestColumns = columnGone.clone();
            }
            return;
        }
        int r = square / n, c = square % n;
        rowGone[r] = true;                                  // this coin leaves with its row
        clear(square, moves + 1);
        rowGone[r] = false;
        columnGone[c] = true;                               // or with its column
        clear(square, moves + 1);
        columnGone[c] = false;
    }

    static boolean coin(int r, int c) {
        return grid[r].charAt(c) == 'o' && !rowGone[r] && !columnGone[c];
    }
}
```

#### Time complexity

**Exponential in n.** Each call makes two more calls, and each move removes one more line. For a full grid, I counted 70 ends for n = 4, 12,870 for n = 8, and 184,756 for n = 10. These are the binomial numbers "n out of 2n". They grow about by the factor 4 for each step of n. For n = 100, the number has 59 digits.

#### Space complexity

**O(n²)** for the stored grid and O(n) for the marks. The recursion is at most 2n calls deep.

#### The bridge to the next approach

> "Many branches decide the same thing twice. When I've said for a row that it stays, all of its coins must go with their columns. There's nothing left to decide. So the choice is only about the rows. That's one yes or no per row, not one per coin."

### Approach 2: Try all sets of rows (too slow)

#### What I say out loud

> "I choose which rows to remove. For each row that stays, every column in which it has a coin must be removed. So the columns follow from the rows. I go through all sets of rows and take the best total."

#### Intuition

A set of rows fits into the bits of a number: bit r is 1 if row r is removed (see [[a13-bitmasking|bitmasks]]). In the same way, the coins of a row are a number with one bit per column. The columns we need are the "or" of the rows that stay.

```text
Example 2, rows 1, 2 and 3 are removed

row 4 stays:   columns  . . . . o
row 5 stays:   columns  . . . . o
                        ---------
needed columns          . . . . o     3 rows + 1 column = 4 moves
```

Notice that the two rows share their column. The program doesn't have to look for this, it follows from the "or".

#### Algorithm

1. Read each row as a number with one bit for each column.
2. For each set of rows from 0 to 2^n − 1: combine the coins of all rows that are *not* in the set.
3. The number of moves is the number of rows in the set plus the number of combined columns.
4. Print the best set of rows and its columns.

#### Why it is correct

Look at any valid set of lines, and call its rows R. Each coin in a row outside R must be covered by its column. So the set contains at least the columns that the program computes for R. Hence the program's total for R is not larger. And the program's lines remove everything: a coin in a row of R goes with its row, any other one with its column.

#### Dry run

Example 2, for some of the 32 sets of rows.

| Rows removed | Columns that follow | Moves | What happens |
|---|---|---|---|
| none | 1, 2, 3, 4, 5 | 5 | stored first |
| 1 | 1, 3, 4, 5 | 5 | not better |
| 1, 2 | 1, 4, 5 | 5 | not better |
| 1, 2, 3 | 5 | 4 | better, stored |
| 1, 2, 3, 4 | 5 | 5 | not better |
| 1, 2, 3, 4, 5 | none | 5 | not better |

It prints `4`, then `1 1`, `1 2`, `1 3` and `2 5`.

#### Java code

```java title="Approach 2: try all sets of rows (only for small grids)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        int n = Integer.parseInt(in.readLine().trim());
        int[] coins = new int[n];                           // bit c of coins[r] = there is a coin in row r, column c
        for (int r = 0; r < n; r++) {
            String line = in.readLine().trim();
            for (int c = 0; c < n; c++) if (line.charAt(c) == 'o') coins[r] |= 1 << c;
        }

        int bestMoves = Integer.MAX_VALUE, bestRows = 0, bestColumns = 0;
        for (int rows = 0; rows < 1 << n; rows++) {         // the rows that we remove, as bits
            int columns = 0;
            for (int r = 0; r < n; r++) {
                if ((rows & 1 << r) == 0) columns |= coins[r];    // this row stays, so its coins need their columns
            }
            int moves = Integer.bitCount(rows) + Integer.bitCount(columns);
            if (moves < bestMoves) {
                bestMoves = moves;
                bestRows = rows;
                bestColumns = columns;
            }
        }

        StringBuilder out = new StringBuilder().append(bestMoves).append('\n');
        for (int r = 0; r < n; r++) if ((bestRows & 1 << r) != 0) out.append("1 ").append(r + 1).append('\n');
        for (int c = 0; c < n; c++) if ((bestColumns & 1 << c) != 0) out.append("2 ").append(c + 1).append('\n');
        System.out.print(out);
    }
}
```

#### Time complexity

**O(2^n · n).** There are 2^n sets, and each one looks at n rows. For n = 20 that is about 2 · 10^7 steps, which is fast. For n = 40 it is about 4 · 10^13. At a rough 10^8 simple steps per second, that takes about five days. An `int` has only 32 bits, so this program is for n ≤ 30 in any case.

#### Space complexity

**O(n)**: one number per row.

#### The bridge to the next approach

> "I still try sets. To get away from that, I need to know when to stop: a proof that a number of moves is the smallest. In the example, I pointed at four coins without a common line. Each needs its own move. So any set of such coins gives a lower limit, and the largest set gives the best limit."

> "Such a set pairs rows with columns: each row at most once, each column at most once, and a pair is allowed only if there's a coin. That's the task from [[cses-school-dance|School Dance]], with rows as boys and columns as girls. So I can compute the limit fast. In all small grids I tried, the limit is exactly the answer. I'll use that now, and prove it in Approach 4."

### Approach 3: Know the number, then test each line

#### What I say out loud

> "Let `mostPairs` be the largest number of coins without a common line. I take it as the number of moves. To find the moves, I test the lines one after the other. I remove a line and compute the number again. If it has dropped by one, this move was a good one, and I keep it. If not, I put the coins back."

#### Intuition

The number is a kind of oracle. It tells me after each trial how far I am from the goal. A good move brings me one step closer. A bad move costs one and brings nothing.

**How the number is computed.** This is a **maximum matching**, explained step by step on [[cses-school-dance|School Dance]]. In short: go through the rows. Each row looks for a column in which it has a coin. If the column is free, they are a pair. If it is taken, the row that has it looks for another column in the same way. In one search, each column is asked once.

```text
Example 2: rows 1 to 4 have a column at the end, row 5 has none

row 1 -- column 2        coins used:   . o . . .
row 2 -- column 3                      . . o . .
row 3 -- column 1                      o . . . .
row 4 -- column 5                      . . . . o
row 5 -- none                          . . . . .
```

Notice that no two of the four coins share a line. So 4 moves are needed.

#### Algorithm

1. `left = mostPairs()`. Print it.
2. For each row, and then for each column, while `left` is not 0: remove its coins and call `mostPairs()`.
3. If the result is `left - 1`, print this move and subtract 1 from `left`.
4. Otherwise put the coins back.

#### Why it is correct

This uses the fact that the smallest number of moves equals `mostPairs`, for every grid. The proof is in Approach 4.

- **A kept line is a good move:** before it, `left` moves were needed. After it, only `left - 1` are.
- **There is always a good line:** each line of a smallest list is one.
- **One pass is enough.** Suppose that a line was rejected when k moves were needed. So without its coins, k moves are still needed. Suppose that it becomes good later, after j further moves. Then k − j moves are needed at that time, and only k − j − 1 without this line. But the j moves and these k − j − 1 moves together are k − 1 moves that empty the earlier grid without this line. That is a contradiction. So a rejected line stays bad.

#### Dry run

Example 2. `mostPairs()` gives 4 at the start.

| Line tested | `left` | `mostPairs()` without it | Decision |
|---|---|---|---|
| row 1 | 4 | 3 | keep the move, `left` = 3 |
| row 2 | 3 | 2 | keep the move, `left` = 2 |
| row 3 | 2 | 1 | keep the move, `left` = 1 |
| row 4 | 1 | 1 | the coin of row 5 is left: put back |
| row 5 | 1 | 1 | the coin of row 4 is left: put back |
| columns 1 to 4 | 1 | 1 | they are empty by now |
| column 5 | 1 | 0 | keep the move, `left` = 0, stop |

It prints `4`, then `1 1`, `1 2`, `1 3` and `2 5`.

#### Java code

```java title="Approach 3: know the number, then test each line"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.Arrays;

public class Main {
    static boolean[][] coin;
    static int[] rowOf;                                     // rowOf[c] = the row paired with column c, -1 = none
    static boolean[] asked;

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        int n = Integer.parseInt(in.readLine().trim());
        coin = new boolean[n][n];
        for (int r = 0; r < n; r++) {
            String line = in.readLine().trim();
            for (int c = 0; c < n; c++) coin[r][c] = line.charAt(c) == 'o';
        }

        int left = mostPairs();                             // moves that are still needed
        StringBuilder out = new StringBuilder().append(left).append('\n');
        for (int line = 0; line < 2 * n && left > 0; line++) {    // the rows, then the columns
            boolean isRow = line < n;
            int number = isRow ? line : line - n;
            boolean[][] before = new boolean[n][];
            for (int r = 0; r < n; r++) before[r] = coin[r].clone();
            for (int i = 0; i < n; i++) {
                if (isRow) coin[number][i] = false;
                else coin[i][number] = false;
            }
            if (mostPairs() == left - 1) {                  // one move, and one fewer is needed: a good move
                left--;
                out.append(isRow ? "1 " : "2 ").append(number + 1).append('\n');
            } else {
                coin = before;                              // put the coins back
            }
        }
        System.out.print(out);
    }

    /** The largest number of coins of which no two share a row or a column. */
    static int mostPairs() {
        int n = coin.length, pairs = 0;
        rowOf = new int[n];
        Arrays.fill(rowOf, -1);
        for (int r = 0; r < n; r++) {
            asked = new boolean[n];
            if (findColumn(r)) pairs++;
        }
        return pairs;
    }

    static boolean findColumn(int r) {
        for (int c = 0; c < coin.length; c++) {
            if (!coin[r][c] || asked[c]) continue;
            asked[c] = true;
            if (rowOf[c] == -1 || findColumn(rowOf[c])) {
                rowOf[c] = r;
                return true;
            }
        }
        return false;
    }
}
```

#### Time complexity

**O(n⁴)** in the worst case. One `mostPairs` has n searches, and each reads at most all n² squares, so O(n³). It is called up to 2n + 1 times. For n = 100 the bound is about 2 · 10^8 looks at squares.

The real numbers are smaller, because most searches end early. I counted 12,399,000 looks for the official test that needs the most, and 10,196,275 for a grid in the shape of stairs. So this approach passes the limits of this problem.

#### Space complexity

**O(n²)** for the grid and its copy, and at most n + 1 open calls in a search.

#### The bridge to the next approach

> "It works, but I compute almost the same matching 200 times. And I still owe a proof that the number is right. Both problems have one solution. Let me look at one matching with 4 pairs. If 4 moves are enough, each pair must give exactly one line: its row or its column. When must it be the column? Row 5 has no partner, so row 5 isn't chosen. Its coin is in column 5, so column 5 has to go. Then its partner, row 4, is not chosen, because each pair gives one line only. So all other coins of row 4 need their columns too, and so on. I can follow these forced decisions."

### Approach 4: One matching, then follow the forced columns (recommended)

#### What I say out loud

> "I compute one maximum matching between rows and columns. Then I start at each row without a partner, and follow: from a row to all columns in which it has a coin, from a column to its partner row. All columns that I reach must be removed. For all other pairs, I remove the row. That gives one line per pair."

#### Intuition

The chain of forced decisions for Example 2:

```mermaid title="Example 2: which lines are forced"
flowchart LR
    R5["row 5: no partner, stays"] -->|"has a coin in"| C5["column 5: remove"]
    C5 -->|"its partner"| R4["row 4: stays"]
    R4 -->|"has a coin in"| C5
    R1["row 1, partner column 2: not reached, remove"]
    R2["row 2, partner column 3: not reached, remove"]
    R3["row 3, partner column 1: not reached, remove"]
```

Notice the rule: a row that is reached stays, a column that is reached is removed. Rows that are not reached are removed. Each pair has its line: either its column was reached, and then its row was reached too, or neither of them was.

A trick saves code. Following the forced decisions is exactly what `findColumn` does when it searches a partner for a row. For the rows without a partner, this search fails, since the matching can't grow. A failed search changes nothing, but it leaves the marks `asked`. So I call it once more for all these rows, with one common set of marks.

#### Algorithm

1. For each row, call `findColumn` with fresh marks, and remember whether it found a partner.
2. Clear the marks once. Call `findColumn` for each row *without* a partner, and do not clear the marks in between.
3. For each pair of a row and a column: if the column is marked, print the column. Otherwise print the row.

#### Why it is correct

**Fewer moves are impossible.** The pairs are coins of which no two share a line. Each needs its own move.

**The lines remove every coin.** Take a coin in row r and column c. There are two cases.

- *Row r was reached:* it has no partner, or its partner column was marked. Then the search went through the whole list of row r, because it failed. So column c is marked. Column c also has a partner, otherwise the search would have found a free column, and the matching would have grown. So c belongs to a pair with a marked column, and we remove column c.
- *Row r was not reached:* then it has a partner, because we started at every row without one. The column of this pair is not marked, or else we would have reached r from it. So we remove row r.

In both cases the coin is gone.

**The number fits.** Each pair gives exactly one line. So the number of moves equals the number of pairs, and that is the lower limit.

This is **Kőnig's theorem**: in a bipartite graph, the smallest vertex cover has as many nodes as the largest matching has edges. It also closes the gap in Approach 3.

**The 20-second version to say to the interviewer:**

> "Coins without a common line each need their own move, so the largest matching is a lower limit. To reach it, I start at the rows without a partner. All columns in which they have coins must go. The partner rows of these columns can stay, so their other columns must go too, and so on. For all pairs that I never reach, I remove the row. That's one line per pair, and each coin is covered."

#### Dry run

Example 2. Part 1 finds the pairs. The last column shows the partner row of the columns 1 to 5.

| Row | What happens | Partner rows |
|---|---|---|
| 1 | column 1 is free | `1 – – – –` |
| 2 | column 1 has row 1, which moves to column 2 | `2 1 – – –` |
| 3 | column 1 has row 2, which moves to column 3 | `3 1 2 – –` |
| 4 | column 5 is free | `3 1 2 – 4` |
| 5 | column 5 has row 4, which knows no other column: fails | `3 1 2 – 4` |

Part 2 clears the marks and starts at row 5: column 5 is marked, and row 4 finds only column 5 again. So the marks are: column 5.

| Column | Partner | Marked? | Move |
|---|---|---|---|
| 1 | row 3 | no | `1 3` |
| 2 | row 1 | no | `1 1` |
| 3 | row 2 | no | `1 2` |
| 4 | none | | none |
| 5 | row 4 | yes | `2 5` |

It prints `4` and these four moves.

#### Java code

```java title="Approach 4: one matching, then follow the forced columns (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.Arrays;

public class Main {
    static String[] grid;
    static int[] rowOf;                                     // rowOf[c] = the row paired with column c, -1 = none
    static boolean[] asked;                                 // asked[c] = column c was reached by the search

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        int n = Integer.parseInt(in.readLine().trim());
        grid = new String[n];
        for (int r = 0; r < n; r++) grid[r] = in.readLine().trim();

        rowOf = new int[n];
        Arrays.fill(rowOf, -1);
        boolean[] paired = new boolean[n];
        int pairs = 0;
        for (int r = 0; r < n; r++) {
            asked = new boolean[n];
            paired[r] = findColumn(r);                      // a row that has a column keeps one
            if (paired[r]) pairs++;
        }

        asked = new boolean[n];                             // one set of marks for all these searches
        for (int r = 0; r < n; r++) if (!paired[r]) findColumn(r);    // they all fail, we only want the marks
        StringBuilder out = new StringBuilder().append(pairs).append('\n');
        for (int c = 0; c < n; c++) {
            if (rowOf[c] == -1) continue;
            if (asked[c]) out.append("2 ").append(c + 1).append('\n');
            else out.append("1 ").append(rowOf[c] + 1).append('\n');
        }
        System.out.print(out);
    }

    /** Finds a column for row r. Rows that have a column may change it. False if no free column can be reached. */
    static boolean findColumn(int r) {
        for (int c = 0; c < grid.length; c++) {
            if (grid[r].charAt(c) != 'o' || asked[c]) continue;
            asked[c] = true;
            if (rowOf[c] == -1 || findColumn(rowOf[c])) {
                rowOf[c] = r;
                return true;
            }
        }
        return false;
    }
}
```

#### Time complexity

**O(n³)** in the worst case. There are n searches for the matching, and each asks every column at most once, so each row is entered at most once and reads its n squares: O(n²) per search. The last step is one more search of this kind, because the marks are shared: O(n²).

For n = 100 that is at most about 10^6 looks at squares. I counted 171,700 for a full grid and 500,050 for a grid in the shape of stairs. At a rough 10^8 simple steps per second, that is a few milliseconds.

#### Space complexity

**O(n)** besides the grid: partners, marks, and at most n + 1 open calls. With n = 100, the recursion is harmless.

#### The bridge to the next approach

> "For this problem, I'm done. But suppose that the lines had different prices, for example three euros for a row and one for a column. Then counting pairs is not enough. There's a view that covers this case too: cut the connection between rows and columns as cheaply as possible."

### Alternative: As a minimum cut

#### What I say out loud

> "I build a network. The source has an arrow to each row, with the price of the row. Each column has an arrow to the sink, with its price. A coin is an arrow from its row to its column that is too expensive to cut. If I cut arrows so that nothing gets from the source to the sink, then for each coin, the row or the column is cut. The cheapest cut is the answer, and a maximum flow finds it."

#### Intuition

A **cut** is a set of arrows whose removal separates the source from the sink. The page [[cses-police-chase|Police Chase]] teaches it, and [[cses-download-speed|Download Speed]] shows that the cheapest cut costs as much as the maximum flow.

```text
             1              many             1
  source ---------> row 4 ---------> column 5 ---------> sink
                                        ^
             1              many        |
  source ---------> row 5 --------------+

cut both rows: 2             cut column 5: 1
```

Notice that the coins themselves are never cut. That is why each way must be cut at its row or at its column.

#### Algorithm

1. Row r is node r, column c is node n + c, and then come the source and the sink. `room[u][v]` is what the arrow from u to v can still carry.
2. Search a way with room by [[a8-bfs|breadth-first search]], and send one unit along it. Repeat this until the sink can't be reached.
3. The last search has marked everything that the source can still reach. Remove the rows that were *not* reached, and the columns that *were* reached.

#### Why it is correct

A list of moves that empties the grid is a cut with the same price: each way from the source to the sink passes one coin, and its row or its column is cut. The other way round, a cut with a price below `MANY` contains no coin arrow, so it gives a valid list. So the smallest number of moves is the cheapest cut. After a maximum flow, the arrows from the reached side to the other side form such a cut. These are the arrows to rows that were not reached, and the arrows from columns that were.

#### Dry run

Example 2.

| Search | Way | Sent so far |
|---|---|---|
| 1 | source, row 1, column 1, sink | 1 |
| 2 | source, row 2, column 3, sink | 2 |
| 3 | source, row 3, column 4, sink | 3 |
| 4 | source, row 4, column 5, sink | 4 |
| 5 | reaches row 5, column 5, and back to row 4; the arrow to the sink is full | 4 |

Reached are the rows 4 and 5 and column 5. So the rows 1, 2, 3 and column 5 are removed. It prints `4`, then `1 1`, `1 2`, `1 3` and `2 5`.

#### Java code

```java title="Alternative: as a minimum cut"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.Arrays;

public class Main {
    static final int MANY = 1_000_000;                      // more than all moves together

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        int n = Integer.parseInt(in.readLine().trim());
        int source = 2 * n, sink = 2 * n + 1;               // row r is node r, column c is node n + c
        int[][] room = new int[2 * n + 2][2 * n + 2];
        for (int r = 0; r < n; r++) {
            String line = in.readLine().trim();
            room[source][r] = 1;                            // the price of removing row r
            room[n + r][sink] = 1;                          // the price of removing column r
            for (int c = 0; c < n; c++) if (line.charAt(c) == 'o') room[r][n + c] = MANY;
        }

        int moves = 0;
        int[] from = search(room, source);
        while (from[sink] != -1) {                          // send one unit along the way found
            for (int v = sink; v != source; v = from[v]) {
                room[from[v]][v]--;
                room[v][from[v]]++;
            }
            moves++;
            from = search(room, source);
        }

        StringBuilder out = new StringBuilder().append(moves).append('\n');
        for (int r = 0; r < n; r++) if (from[r] == -1) out.append("1 ").append(r + 1).append('\n');
        for (int c = 0; c < n; c++) if (from[n + c] != -1) out.append("2 ").append(c + 1).append('\n');
        System.out.print(out);
    }

    /** Breadth-first search along arrows with room. from[v] = the node before v, -1 = not reached. */
    static int[] search(int[][] room, int source) {
        int[] from = new int[room.length], queue = new int[room.length];
        Arrays.fill(from, -1);
        from[source] = source;
        queue[0] = source;
        int size = 1;
        for (int i = 0; i < size; i++) {
            int u = queue[i];
            for (int v = 0; v < room.length; v++) {
                if (room[u][v] > 0 && from[v] == -1) {
                    from[v] = u;
                    queue[size++] = v;
                }
            }
        }
        return from;
    }
}
```

#### Time complexity

**O(n³)** with prices of 1. Each search reads the table of (2n + 2)² entries at most once, and there are at most n + 1 searches, because each except the last sends one unit. For n = 100 that is about 101 · 40,804, so 4 · 10^6 steps. With larger prices, the program should send as much as fits at once, and the number of searches needs another argument.

#### Space complexity

**O(n²)** for the table `room`, about 41,000 numbers for n = 100. There is no recursion.

## 5. Comparison table

n = number of rows and of columns. No approach depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Row or column, for each coin | exponential, less with few coins | exponential, about 4^n for a full grid | O(n²), calls up to 2n deep |
| 2. All sets of rows | O(2^n · n) | O(2^n · n) | O(n) |
| 3. Test each line | far below the bound in my tests | O(n⁴) | O(n²) |
| 4. One matching, forced columns | far below the bound in my tests | O(n³) | O(n) besides the grid |
| Alternative: minimum cut | O(n³) | O(n³) | O(n²) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Row or column, for each coin | Follows the statement word for word | Hopeless from about n = 15 | As a reference for tests |
| 2. All sets of rows | Very short, and easy to trust | Doubles with each row | If one side has at most about 20 lines |
| 3. Test each line | Needs only the number, no rule for the lines | Computes the matching again and again | If you know the theorem but forgot how to read off the lines |
| 4. One matching, forced columns | Fast, short, and comes with its proof | The rule must be remembered the right way round | The answer in an interview |
| Alternative: minimum cut | Works with a price for each line | Table for the network, more code | If lines have different prices |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 4. Say the lower limit first, with four coins from the example. Then show how the forced columns lead to a list of the same length. The code is the matching from [[cses-school-dance|School Dance]] plus a few lines.

**Is it optimal?** The number of moves is the smallest possible, that is proved. For the running time, a correct program must read essentially all n² squares in the worst case, so Ω(n²) is a lower bound. The Hopcroft–Karp algorithm would compute the matching in O(n^2.5) for a full grid. For n = 100 that brings nothing.

**When another one is better in practice:** if the lines have prices, take the minimum cut. If one side is tiny, trying all its sets is the shortest program.

**Where to stop:** after Approach 4. If you can prove the lower limit but can't find the rule for the lines, write Approach 3. It is fast enough for n = 100.

## 7. Interview script: code it and test it

### What I say while coding

> "I keep the grid as strings, and a coin is the character `o`. Rows and columns count from 0 inside, so −1 means 'no partner', and I add 1 when I print."

> "`findColumn` is the usual search: skip empty squares and marked columns, mark the column, and take it if it's free or if its row can move."

> "I remember in `paired` which rows found a column. A row that has one never loses it, so I don't need to update this later."

> "Now the marks. I clear them once, and then start from all rows without a partner. I must not reuse the marks of the last search: that one may have succeeded, and then its marks mean nothing here."

> "Each pair gives one line. Column marked: the column. Otherwise: the row."

### Testing out loud

**A normal case, Example 2:** the pairs are row 3 with column 1, row 1 with column 2, row 2 with column 3, row 4 with column 5. From row 5, column 5 is marked. It prints `4`, `1 3`, `1 1`, `1 2`, `2 5`. All eight coins are on these lines. Correct.

**Example 1:** row 1 gets column 3, row 2 gets column 1, row 3 has no coin. The search from row 3 marks nothing. So both rows are removed. It prints `2`, `1 2`, `1 1`. Correct, although it differs from the CSES page.

**An empty grid, `1` / `.`:** no pair. It prints `0`. Correct.

**One coin, `1` / `o`:** one pair, no row without a partner. It prints `1`, `1 1`. Correct.

**A full grid, `3` / `ooo` / `ooo` / `ooo`:** all rows have a partner, so nothing is marked, and all rows are removed. It prints `3`, `1 3`, `1 2`, `1 1`. Correct.

**One full row, `3` / `...` / `ooo` / `...`:** row 2 gets column 1. The rows 1 and 3 have no coin and mark nothing. It prints `1`, `1 2`. Correct.

**One full column, `3` / `.o.` / `.o.` / `.o.`:** row 1 gets column 2. The rows 2 and 3 find nothing, and they mark column 2. It prints `1`, `2 2`. Correct.

**The diagonal, `3` / `o..` / `.o.` / `..o`:** three pairs, nothing marked. It prints `3`, `1 1`, `1 2`, `1 3`. Correct.

**A row crosses a column, `3` / `ooo` / `o..` / `o..`:** row 2 takes column 1, and row 1 moves to column 2. Row 3 fails, and marks column 1. From there, row 2 is reached, but it has no other coin. It prints `2`, `2 1`, `1 1`. Correct: one column and one row.

**All small grids:** my test runs all 512 grids with n = 3, compares the number with a slow method, and carries out the moves.

**Official tests:** Approach 3, Approach 4 and the minimum cut pass all 10 CSES tests stored with this site. Approach 1 passes the 6 that are small or empty. I stopped it after 6 seconds on the four others, which have n = 100. Approach 2 gives wrong numbers there, because 100 rows don't fit into an `int`.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 5 min | A set of lines; the fullest line first fails |
| First ideas | 5 min | Two choices per coin; choose rows, columns follow |
| Lower limit | 6 min | Coins without a common line, matching |
| The rule for the lines | 9 min | Start at rows without a partner, follow the forced columns |
| Code | 8 min | `findColumn`, the marks, one line per pair |
| Test | 5 min | Example 2, one full column, an empty grid |
| Challenges and follow-ups | 7 min | Proof of both directions, prices |

**Where the time should go:** into the proof that the lines remove every coin. It has two short cases. While you say them, you see whether your rule is the right way round.

**If you get stuck:**

1. If you have no lower limit, take a small grid with a known answer, and look for coins that show why it can't be less.
2. If you have the matching but not the lines, look at a row without a partner. It isn't chosen. What does that force?
3. If that doesn't help, test line by line as in Approach 3. It needs only the number.

## 9. Interviewer challenges

### About the idea

#### Why is taking the line with the most coins wrong? It seems reasonable.

**What they are testing:** whether you can refute a greedy idea with a small case.

**How to reason:** look for a line with many coins whose crossing lines all have to be removed anyway.

**What I say:** "In Example 2, column 1 has three coins. But each of the rows 1, 2 and 3 also has a coin that is alone in its column. So for each of them, one more move is needed whatever I do. If I take the three rows, column 1 is empty for free. The greedy method pays for it separately and needs 5 moves instead of 4."

**Nuance:** I checked with a program: for n = 3, the greedy method finds the best number for every grid, if it is lucky with ties. The smallest grids where no luck helps have n = 4. The first three rows of Example 2 without column 5, plus an empty row, are such a grid.

#### You found a lower limit. Why should it always be reachable?

**What they are testing:** whether you see that a lower limit alone proves nothing.

**How to reason:** give the construction, and count its lines against the limit.

**What I say:** "A limit could be too low in general. Here I show a list of moves with the same number. Each pair of the matching gives one line, and every coin lies on one of them. If its row was reached from a row without a partner, its column was marked. If its row wasn't reached, the row is removed. So the list is valid and has as many moves as the limit says. Both must be the best."

**Nuance:** this needs two groups. In a triangle, where each node is joined to both others, the largest matching has 1 edge, but a cover needs 2 nodes.

### About the program

#### Your last loop calls the search again and ignores its result. Isn't that a hack?

**What they are testing:** whether you know what a method leaves behind.

**How to reason:** state what holds after a failed search: which columns are marked, and that no partner has changed.

**What I say:** "It's on purpose. The matching is a maximum, so each of these searches fails. A failed search doesn't change any partner. And it has marked every column that can be reached from its start. That's exactly the set I need. If the code should be easier to read, I write a separate method `mark(row)` that only follows and never pairs."

**Nuance:** this works only with a maximum matching. With a smaller one, a search could succeed and change the pairs.

#### All rows have a partner. What does your program print?

**What they are testing:** a case in which the second part has nothing to do.

**How to reason:** no start, so no marks, so every pair gives its row.

**What I say:** "Then no column is marked, and I remove all n rows. That's right: there are n coins without a common line, so n moves are needed, and n rows always suffice."

**Nuance:** the answer is never larger than n, for the same reason.

## 10. Follow-up questions the interviewer might ask

**"Each row and each column has its own price. Empty the grid as cheaply as possible."**
Use the minimum cut with the prices on the arrows from the source and to the sink. Send as much as fits along each way. With Dinic's algorithm, the general bound for V = 2n + 2 nodes and E arrows is O(V²E) time, and O(n²) space for the arrows. In practice it is much faster.

**"The grid has 100,000 rows and columns, but only 200,000 coins."**
Store the coins of each row in a list, and use Hopcroft–Karp for the matching, as shown on [[cses-school-dance|School Dance]]. With k coins, that is O((n + k) · √n) time and O(n + k) space. The second part stays the same, but with a queue instead of recursion.

**"How many rows and columns can I keep, so that no coin lies on the crossing of a kept row and a kept column?"**
All lines that are not removed. The lines you keep are right exactly if the others cover all coins. So the answer is 2n minus the smallest number of moves. O(n³) time, O(n) space besides the grid.

**"A new coin is put into the grid. Update the number."**
The number stays the same or grows by one. Keep the matching, and search again from the rows without a partner, with common marks. If a search succeeds, the number has grown. O(n²) time per new coin.

**"The coins are in a cube, and a move removes a whole layer in one of three directions."**
Then each coin joins three things instead of two, and the proof breaks down. This covering problem is NP-hard for general sets of coins, so no fast exact method is known. Taking all three layers of a coin that is left, again and again, gives at most three times the smallest number.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Taking the fullest line first.** Example 2 then needs 5 moves instead of 4.
- **Removing the row of every pair.** The number is right, but coins can be left. For Example 2, this gives the rows 1, 2, 3 and 4, and the coin in row 5 stays (verified).
- **Stopping at the lower limit.** "At least 4 are needed" doesn't say that 4 are enough. The construction does.

### Implementation mistakes

> [!MISTAKE] Turning the rule round
> If the program takes the row of a pair with a marked column, and the column otherwise, Example 2 gives `2 1`, `2 2`, `2 3`, `1 4` (verified). The coins in row 3, column 4 and in row 5, column 5 are left. Remember it like this: a row without a partner can't be chosen, so its columns must be.

- **Not clearing the marks before the last part.** For `2` / `..` / `oo`, the search of row 2 has marked column 1. The program then prints `1`, `2 1`, and the coin in column 2 is left (verified).
- **Clearing the marks between the last searches.** Then only the marks of the last row without a partner remain. Columns that were forced by the others are forgotten.
- **Mixing up 1 and 2 in the output.** 1 means row, and 2 means column.
- **Counting from 0 in the output.** Rows and columns are numbered from 1.

## 12. Pattern recognition

**The pattern:** each object links two lines, and at least one of the two must be chosen. That is a minimum vertex cover, and in a bipartite graph it is as large as the maximum matching.

**Signals in the problem statement:**

- "Remove a whole row or a whole column", "cover all marked squares with lines".
- Each item can be handled in exactly two ways, and the two ways belong to two separate groups.
- The smallest number of choices is wanted, and there is a grid with a few hundred lines.
- You can see a lower limit made of items that have nothing in common.

**Related problems in this list:**

- [[cses-school-dance|School Dance]]: the matching itself, taught from the beginning.
- [[cses-police-chase|Police Chase]]: a minimum cut, and how to read it off after the flow.
- [[cses-task-assignment|Task Assignment]]: rows and columns again, now with a cost in each square.
- [[cses-grid-puzzle-i|Grid Puzzle I]]: choose squares so that each row and column gets a given number.
- [[cses-download-speed|Download Speed]]: maximum flow and why it equals the cheapest cut.

**Takeaway:** if you look for a smallest set that touches everything, look for a largest set of things that don't touch each other. If both have the same size, both are proved.

## 13. 60-second revision card

**Key insight:** a coin is an edge between a row and a column. The smallest number of lines that touch all coins equals the largest number of coins without a common line.

**Invariant:** in the last part, a reached row stays, and all columns in which it has coins are marked. Every marked column has a partner row, which is reached too.

**Complexity:** O(n³) time, O(n) space besides the grid.

**Code skeleton:**

```java title="Coin Grid with a matching and the forced columns"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        int n = Integer.parseInt(in.readLine().trim()), pairs = 0;
        String[] grid = new String[n + 1];
        for (int r = 1; r <= n; r++) grid[r] = " " + in.readLine().trim();
        int[] rowOf = new int[n + 1];                       // 0 = column without a row
        boolean[] paired = new boolean[n + 1], asked = new boolean[n + 1];
        for (int r = 1; r <= n; r++) {
            paired[r] = findColumn(r, grid, rowOf, new boolean[n + 1]);
            if (paired[r]) pairs++;
        }
        for (int r = 1; r <= n; r++) if (!paired[r]) findColumn(r, grid, rowOf, asked);
        StringBuilder out = new StringBuilder().append(pairs).append('\n');
        for (int c = 1; c <= n; c++) {
            if (rowOf[c] != 0) out.append(asked[c] ? "2 " + c : "1 " + rowOf[c]).append('\n');
        }
        System.out.print(out);
    }

    static boolean findColumn(int r, String[] grid, int[] rowOf, boolean[] asked) {
        for (int c = 1; c < rowOf.length; c++) {
            if (grid[r].charAt(c) != 'o' || asked[c]) continue;
            asked[c] = true;
            if (rowOf[c] == 0 || findColumn(rowOf[c], grid, rowOf, asked)) {
                rowOf[c] = r;
                return true;
            }
        }
        return false;
    }
}
```

**Main traps:**

- Start the marks at the rows *without* a partner.
- Marked column: remove the column. Otherwise: remove the row.
- Clear the marks once before the last part, not in between.
- An empty grid prints only `0`.

**What to say in one breath:** "Rows and columns are two groups, and coins are edges. The largest matching is a lower limit. From the rows without a partner I follow all their columns, and the partner rows of these. Reached columns go, and for all other pairs the row goes. That's one line per pair, and every coin is covered."
