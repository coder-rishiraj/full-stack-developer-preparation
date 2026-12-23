---
problemId: cses-grid-puzzle-i
title: Grid Puzzle I
source: cses
sourceUrl: https://cses.fi/problemset/task/2432
difficulty: medium
patterns: [additional, greedy, network-flow, construction, matrix]
relatedLessons: [a10-sorting-greedy, a10-local-vs-global, a8-max-flow, a8-bfs, a14-deriving-optimization]
companies: []
timeToSolve: 40
---

## 1. Problem restatement

You have a grid with n rows and n columns. For each row i you get a number a_i, and for each column j a number b_j. Choose squares of the grid so that row i has exactly a_i chosen squares, and column j exactly b_j.

Print the grid: `X` for a chosen square, `.` for any other. If no choice fits all the numbers, print only `-1`. If several choices are right, any of them is accepted.

**Example 1** (the CSES example)

- Input: `5`, then `0 1 3 2 0` for the rows, then `1 2 2 0 1` for the columns
- Output: the lines `.....`, `..X..`, `.XX.X`, `XX...`, `.....`
- Why: row 3 has three squares, row 4 has two, and row 2 has one. Column 4 has none.

**Example 2** (an extra example)

- Input: `4`, then `1 1 2 3`, then `1 2 1 3`
- Output: for example `...X`, `.X..`, `X..X`, `.XXX`
- Why: count the columns: 1, 2, 1 and 3 squares.

**Example 3** (an extra example)

- Input: `3`, then `3 3 1`, then `3 3 1`
- Output: `-1`
- Why: rows 1 and 2 are completely chosen, so column 3 already has two squares. It may have only one.

**What the problem statement guarantees**

- 1 ≤ n ≤ 50.
- 0 ≤ a_i ≤ n and 0 ≤ b_j ≤ n.
- Time limit: 1 second (memory limit 512 MB).

The statement does not say that the row numbers and the column numbers have the same sum.

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. A sheet of squared paper is all you need to find the method.

**How to practise**

1. Set a timer for 40 minutes and talk out loud.
2. Solve Example 2 on paper. Go row by row, and always take the first columns from the left that still need squares. What goes wrong in row 4?
3. Solve it again with better choices in the first rows. What was better about them?
4. Look at Example 3. Both sums are 7. Say in one sentence why it is impossible.
5. Write a program for n = 50, and count the squares of each row and column in its output.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Keep a second list: how many squares each column *still* needs. After you have filled some rows, only this list matters for the remaining rows. Which lists are easy to finish, and which are hard?

> [!HINT] Hint 2: the kind of tool you need
> Fill the grid row by row and never go back. A column that needs 3 more squares, with 3 rows left, needs a square in every one of them. So some columns are more urgent than others.

> [!HINT] Hint 3: almost the whole plan
> If the two sums differ, print -1. Otherwise go through the rows. For row i, take the a_i columns with the largest remaining need, and lower their needs by 1. If one of them has need 0, print -1. To see why this is right, take any solution that differs in this row and exchange two squares in it.

**Check yourself before revealing the walkthrough**

- [ ] Example 2 gives a grid with the column counts 1, 2, 1, 3
- [ ] Example 3 gives `-1`, and nothing else is printed before it
- [ ] `2` / `1 1` / `1 2` gives `-1`, because the sums differ
- [ ] A row with a_i = 0 is printed as dots
- [ ] No row takes the same column twice

## 3. Interview script: understand the problem (≈4 min)

**Me:** I choose squares so that each row and each column has a given count. Can the numbers of rows and columns contradict each other?

**Interviewer:** Yes. What would you print then?

**Me:** `-1`. The first contradiction I see is the sum. Each chosen square counts once for its row and once for its column. So both sums are the number of chosen squares, and they must be equal.

**Interviewer:** Is that enough?

**Me:** Let me look for a case with equal sums that still fails. Rows 3, 3, 1 and columns 3, 3, 1.

```text
            needs   3  3  1
row 1 (3)           X  X  X
row 2 (3)           X  X  X      <- column 3 has two squares, only 1 allowed
row 3 (1)           ?  ?  ?
```

**Me:** So equal sums aren't enough. Two full rows give every column two squares, but column 3 wants one.

**Interviewer:** Good. Do you need a special solution, if there are many?

**Me:** I'd ask you that.

**Interviewer:** Any valid grid is fine.

**Me:** Let me do Example 2 by hand, from left to right. Row 1 takes column 1, row 2 takes column 2, row 3 takes columns 2 and 3. Now columns 1 to 3 are finished, and row 4 needs three squares, but only column 4 is open. So I have to choose with more care.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ n ≤ 50 | At most 2,500 squares. Even n³ = 125,000 steps are nothing. But 2^2500 choices are out of reach. |
| 0 ≤ a_i, b_j ≤ n | A row can be empty or full. A single number is never impossible by itself. |
| Any valid solution is accepted | I'm free to choose the easiest one to construct. |
| Print only -1 if it is impossible | I must not print rows before I know that all of them work. |
| Time limit 1 s | No problem for anything polynomial here. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| The numbers can contradict each other | I check the sums, and I also need a test during the construction. |
| No special solution is wanted | My test program must check a grid, not compare it with one fixed grid. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The two sums may differ | The statement doesn't promise that they are equal. An official test, `1` / `0` / `1`, has different sums. |
| If all numbers are 0, I print n lines of dots | This is a valid choice: choose nothing. |

### Edge cases I will keep in mind

- n = 1: `0` / `0` gives a dot, `1` / `1` gives `X`, and `0` / `1` gives -1.
- Different sums, in both directions: -1.
- Equal sums, but no choice: -1.
- All numbers 0: only dots.
- All numbers n: only `X`.

## 4. Think out loud: from first idea to best solution

> "I could try both options for each square. That explodes. So I fill the rows one after the other, and when I'm stuck, I repair: a square moves to another column, and this frees a place. This is a flow in a hidden network, and it always finds a solution if there is one. Then I ask why repairs were needed at all. In my example, the first rows had ignored the column that needed the most squares. If each row serves the neediest columns first, no repair is needed. I can prove that by exchanging squares."

I call the number of squares that a column still has to get its **need**. The need of a row means the same for rows.

### Approach 1: Try both options for each square (too slow)

#### What I say out loud

> "I go through the squares, row by row. For each one, I try 'chosen' first, if its row and its column still need a square. If that leads nowhere, I try 'not chosen'. At the end of a row, its need must be 0. At the end of the grid, all column needs must be 0."

#### Intuition

This is **backtracking**: decide, go on, and take the decision back if it fails. Here is what happens in Example 2 after rows 1 and 2 are `X...` and `.X..`.

```mermaid title="Example 2: both choices for rows 1 and 2, and what follows"
flowchart TD
    A["row 1 = X..."] --> B["row 2 = .X.. needs 0 1 1 3"]
    A --> C["row 2 = ..X. needs 0 2 0 3"]
    A --> D["row 2 = ...X needs 0 2 1 2"]
    B --> E["row 3 = .XX. or .X.X or ..XX: row 4 fails"]
    C --> F["row 3 = .X.X: row 4 fails"]
    D --> G["row 3 = .XX.: row 4 fails"]
    D --> H["row 3 = .X.X, row 4 = .XXX: done"]
```

Notice the failures. They all come to light in row 4, although the mistake was made in rows 2 and 3. The program has to try everything in between.

#### Algorithm

1. `fill(i, j)`: all squares before row i, column j are decided.
2. If all rows are done, report success if all column needs are 0.
3. If the row is done, its need must be 0. Go on with the next row.
4. If row i and column j both have a need, choose the square, lower both needs, and call `fill` for the next square. If that fails, restore both needs.
5. Leave the square free, and call `fill` for the next square.
6. If the first call fails, print -1.

#### Why it is correct

Each choice of squares is a sequence of decisions "chosen" or "free". The program tries all of them, and leaves out only those where a row or column would get too many squares. So it finds a valid choice if there is one. It reports success only if all needs are 0, and then every count is right.

#### Dry run

Example 2. The table shows the complete rows that the program tries.

| Row 1 | Row 2 | Row 3 | Column needs | Row 4 (needs 3 columns) |
|---|---|---|---|---|
| `X...` | `.X..` | `.XX.` | 0 0 0 3 | only column 4 is open: fails |
| `X...` | `.X..` | `.X.X` | 0 0 1 2 | only 2 columns are open: fails |
| `X...` | `.X..` | `..XX` | 0 1 0 2 | fails |
| `X...` | `..X.` | `.X.X` | 0 1 0 2 | fails |
| `X...` | `...X` | `.XX.` | 0 1 0 2 | fails |
| `X...` | `...X` | `.X.X` | 0 1 1 1 | `.XXX`: all needs are 0 |

It prints `X...`, `...X`, `.X.X`, `.XXX`. There were 98 calls, and 25 squares were taken back.

#### Java code

```java title="Approach 1: try both options for each square (only for small n)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static int n;
    static int[] rowNeed, colNeed;                          // how many squares each row and column still needs
    static char[][] grid;

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        n = read(in);
        rowNeed = new int[n];
        colNeed = new int[n];
        for (int i = 0; i < n; i++) rowNeed[i] = read(in);
        for (int j = 0; j < n; j++) colNeed[j] = read(in);
        grid = new char[n][n];
        if (!fill(0, 0)) {
            System.out.println(-1);
            return;
        }
        StringBuilder out = new StringBuilder();
        for (char[] row : grid) out.append(row).append('\n');
        System.out.print(out);
    }

    /** All squares before (i, j) are decided. Returns true if the others can be decided so that every need is met. */
    static boolean fill(int i, int j) {
        if (i == n) {
            for (int need : colNeed) if (need > 0) return false;
            return true;
        }
        if (j == n) return rowNeed[i] == 0 && fill(i + 1, 0);   // the row must be complete before the next one
        if (rowNeed[i] > 0 && colNeed[j] > 0) {
            grid[i][j] = 'X';
            rowNeed[i]--;
            colNeed[j]--;
            if (fill(i, j + 1)) return true;
            rowNeed[i]++;                                   // take the square back
            colNeed[j]++;
        }
        grid[i][j] = '.';
        return fill(i, j + 1);
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**Exponential**, at most O(2^(n²)), because there are up to two calls per square on each branch. The needs cut off many branches, but not enough. The worst inputs are the impossible ones, where everything has to be tried.

I counted the calls for grids whose last two rows are full, while column 1 needs only one square:

| n | Rows | Columns | Calls |
|---|---|---|---|
| 4 | 2 2 4 4 | 1 4 4 3 | 840 |
| 5 | 2 2 2 5 5 | 1 4 4 4 3 | 34,324 |
| 6 | 3 3 3 3 6 6 | 1 5 5 5 4 4 | 4,165,215 |

With n = 50 there is no hope.

#### Space complexity

**O(n²)**: the grid, and the recursion is up to n² + n + 1 calls deep.

#### The bridge to the next approach

> "When row 4 fails, I throw everything away and try other rows from the end. But the grid is nearly right at this moment. Row 4 needs two more squares, and column 4 needs two more. The only trouble is that they need the *same* square. What about a small change? Row 4 takes column 1, which is finished. Then column 1 has one square too many. Row 1 gives its square in column 1 away, and takes column 4 instead. Now everything fits. So I don't need to start over, I need to search for such chains."

### Approach 2: Fill the rows and repair (a flow)

#### What I say out loud

> "I give the rows their squares one at a time. For a new square in row r, I search with a queue. From a row, I can step to any column whose square there is free: it would be chosen. From a column that is already full, I can step to any row that has a chosen square there: it would be given back, and this row then looks for another column. If I reach a column with a need, I flip all squares on the way."

#### Intuition

Here is Example 2 when row 4 has its first square and the columns 1, 2 and 3 are full.

```mermaid title="Example 2: the way that gives row 4 its second square"
flowchart LR
    R4["row 4: needs 2 more"] -->|"choose"| C1["column 1: full"]
    C1 -->|"give back"| R1["row 1"]
    R1 -->|"choose"| C4["column 4: needs 2 more"]
```

And the same step in the grid:

```text
         before                 after
row 1    X . . .                . . . X      gave 1 back, took 4
row 2    . X . .                . X . .
row 3    . X X .                . X X .
row 4    . . . X                X . . X      one square more
needs    0 0 0 2                0 0 0 1
```

Notice that row 1 still has one square, and column 1 still has one square. Only the two ends of the way have changed their counts: row 4 and column 4.

**The name for this.** Think of units that travel from the rows to the columns. Row i sends a_i units, column j receives b_j, and each square lets only one unit through. That is a flow network, and we want the **maximum flow**. A step back along a chosen square is the "way back" of a connection. [[cses-download-speed|Download Speed]] teaches this from the beginning. Here the grid itself stores the network: a free square is an arrow from its row to its column, and a chosen one is an arrow from its column to its row.

#### Algorithm

1. If the two sums differ, print -1.
2. For each row r, as long as it needs squares: search a way from r with [[a8-bfs|breadth-first search]].
   - From row i, go to each column j whose square (i, j) is free.
   - From column j, go to each row i whose square (i, j) is chosen.
   - Stop at the first column that still needs a square.
3. If there is no such column, print -1.
4. Otherwise go back along the way and flip each square on it. Lower the need of r and of the column by 1.
5. Print the grid.

Rows have the numbers 0 to n − 1 in the search, and columns the numbers n to 2n − 1.

#### Why it is correct

**A way changes only its two ends.** Each row in the middle of the way gives back one square and gets one. Each column in the middle gets one and gives one back. The first row and the last column get one more, and both needed it.

**If all ways are found, the grid is right.** Then every row has a_i squares. The columns never get too many, and because the sums are equal, they are all full.

**If a search fails, there is no solution.** Let R be the rows and C the columns that the search from r has reached.

- All columns in C are full, or the search would have stopped.
- All squares in rows of R and columns outside C are chosen. Otherwise the search would have reached this column.
- All chosen squares in the columns of C are in rows of R. Otherwise the search would have reached that row.

So the rows of R have already used every square outside C, and all b_j squares in the columns of C. That is the most they can ever get, in any choice. But row r wants one more. So it is impossible.

For Example 3, the search from row 2 reaches rows 1 and 2, and column 3. The two rows can have 2 · 2 = 4 squares in columns 1 and 2, and column 3 allows 1. That is 5, and they want 6.

#### Dry run

Example 2. A way is written as row, column, row, column.

| Way | Flipped squares | Column needs afterwards |
|---|---|---|
| row 1, column 1 | (1, 1) chosen | 0 2 1 3 |
| row 2, column 2 | (2, 2) chosen | 0 1 1 3 |
| row 3, column 2 | (3, 2) chosen | 0 0 1 3 |
| row 3, column 3 | (3, 3) chosen | 0 0 0 3 |
| row 4, column 4 | (4, 4) chosen | 0 0 0 2 |
| row 4, column 1, row 1, column 4 | (4, 1) chosen, (1, 1) free, (1, 4) chosen | 0 0 0 1 |
| row 4, column 2, row 2, column 4 | (4, 2) chosen, (2, 2) free, (2, 4) chosen | 0 0 0 0 |

It prints `...X`, `...X`, `.XX.`, `XX.X`. The searches looked at 96 squares in total.

#### Java code

```java title="Approach 2: fill the rows and repair"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.Arrays;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in);
        int[] rowNeed = new int[n], colNeed = new int[n];   // how many squares each row and column still needs
        int balance = 0;
        for (int i = 0; i < n; i++) balance += rowNeed[i] = read(in);
        for (int j = 0; j < n; j++) balance -= colNeed[j] = read(in);
        boolean possible = balance == 0;                    // each square counts once for a row and once for a column

        boolean[][] chosen = new boolean[n][n];
        for (int r = 0; r < n && possible; r++) {
            while (rowNeed[r] > 0 && possible) possible = addSquare(r, chosen, rowNeed, colNeed);
        }
        if (!possible) {
            System.out.println(-1);
            return;
        }
        StringBuilder out = new StringBuilder();
        for (boolean[] row : chosen) {
            for (boolean x : row) out.append(x ? 'X' : '.');
            out.append('\n');
        }
        System.out.print(out);
    }

    /** Gives row `start` one square more. All other rows keep their number of squares. Returns false if there is no way. */
    static boolean addSquare(int start, boolean[][] chosen, int[] rowNeed, int[] colNeed) {
        int n = chosen.length;
        int[] cameFrom = new int[2 * n];                    // node i = row i, node n + j = column j; -1 = not reached
        Arrays.fill(cameFrom, -1);
        int[] queue = new int[2 * n];
        int size = 0;
        queue[size++] = start;
        cameFrom[start] = start;
        for (int q = 0; q < size; q++) {
            int v = queue[q];
            if (v >= n && colNeed[v - n] > 0) {             // a column that can take one square more
                colNeed[v - n]--;
                rowNeed[start]--;
                for (int w = v; w != start; w = cameFrom[w]) {
                    int row = Math.min(w, cameFrom[w]), col = Math.max(w, cameFrom[w]) - n;
                    chosen[row][col] = !chosen[row][col];   // free becomes chosen, chosen becomes free
                }
                return true;
            }
            for (int k = 0; k < n; k++) {
                // From a row, step along a free square. From a column, step back along a chosen one.
                int w = v < n ? n + k : k;
                boolean open = v < n ? !chosen[v][k] : chosen[k][v - n];
                if (open && cameFrom[w] == -1) {
                    cameFrom[w] = v;
                    queue[size++] = w;
                }
            }
        }
        return false;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n² · F)**, where F is the number of chosen squares. Each way adds one square, so there are at most F ways, plus one search that fails. A search looks at n squares for each of the 2n rows and columns, so at most 2n².

F is at most n², so the bound is O(n⁴). For n = 50 that is 2,500 · 5,000 = 1.25 · 10^7 looks. At a rough 10^8 simple steps per second, that is a fraction of a second. In the official tests, I counted at most 1,440,600 looks. For rows and columns that both need 1, 2, …, 50, it was 2,543,950.

#### Space complexity

**O(n²)** for the grid, and O(n) for the queue and `cameFrom`.

#### The bridge to the next approach

> "This is fast enough. But let me look at the repairs in Example 2. Rows 1 and 2 first took columns 1 and 2, and both had to move to column 4 later. I could have known that. Column 4 needed 3 squares from 4 rows, so it could skip only one row. Column 1 needed 1, so it could skip three. The larger the need, the fewer rows a column can skip. What if each row takes the columns with the largest needs? Then there may be nothing to repair. I have to prove that, because a rule that sounds good isn't always right."

### Approach 3: Neediest columns first (recommended)

#### What I say out loud

> "I check the sums. Then I go row by row. Row i picks a_i times the column with the largest remaining need that it hasn't picked yet, and I lower this need. If the largest need is 0, the row can't be filled, and the answer is -1. There's no going back."

#### Intuition

A method that decides once and never goes back is called **[[a10-local-vs-global|greedy]]**. Here are the needs in Example 2 before each row. The columns that the row takes are marked.

```text
column             1    2    3    4
before row 1       1    2    1   [3]       takes 1 column
before row 2       1   [2]   1    2        takes 1 column
before row 3      [1]   1    1   [2]       takes 2 columns
before row 4       0   [1]  [1]  [1]       takes 3 columns
at the end         0    0    0    0
```

Notice how the needs become more and more equal. That is what the last rows want: a row with a_i = 3 needs three *different* columns with a need. One column with need 3 doesn't help it. From left to right, we had reached the needs 0 0 0 3 before row 4, and that was the worst possible list.

#### Algorithm

1. Read the numbers. If the sums differ, print -1.
2. For each row i, repeat a_i times:
   - Find the column with the largest need among those that this row has not taken.
   - If its need is 0, print -1 and stop.
   - Take it, and lower its need by 1.
3. Append the row to the output. After the last row, print everything.

#### Why it is correct

**What is printed is valid.** Each row has a_i different columns. No need drops below 0. So the columns get at most b_j squares each. The sum of the rows equals the sum of the columns, so every column gets exactly b_j.

**A solution is never lost.** Suppose that the rows from i on can still be filled in some way S, for the current needs. The greedy method takes the set T of columns for row i. I show that there is also a solution with T in row i.

If S uses other columns in row i, then there is a column p in T that S doesn't use in this row, and a column q that S uses instead. Greedy preferred p, so need(p) ≥ need(q).

- In S, all squares of p are in the rows *below* row i. That's need(p) squares.
- In S, one square of q is in row i. Below it are need(q) − 1 squares.
- need(p) is larger than need(q) − 1. So there is a row t below row i, where S has chosen p and not q.

Now exchange four squares:

```text
              S                      changed
            p    q                   p    q
row i       .    X                   X    .
row t       X    .                   .    X
```

Notice that both rows and both columns keep their counts. The changed solution is valid, and row i agrees with T in one more column. Repeat this until row i is exactly T.

So: if a solution exists before a row, one exists after the greedy choice as well. If the method meets a need of 0, then row i can't be filled from the current needs. So no solution existed at the start either, and -1 is right.

**The 20-second version to say to the interviewer:**

> "Take any solution whose first row differs from mine. It skips a column p that I took, and uses a column q with at most the same need. Then below, p has more squares than q, so there's a row with p and without q. I swap these four squares, and all counts stay the same. Step by step, the solution gets my first row. So my choice never destroys a solution."

#### Dry run

Example 2. If two needs are equal, the program takes the column on the left.

| Row | a_i | Needs before | Picks (column with its need) | Needs after |
|---|---|---|---|---|
| 1 | 1 | 1 2 1 3 | 4 (3) | 1 2 1 2 |
| 2 | 1 | 1 2 1 2 | 2 (2) | 1 1 1 2 |
| 3 | 2 | 1 1 1 2 | 4 (2), 1 (1) | 0 1 1 1 |
| 4 | 3 | 0 1 1 1 | 2 (1), 3 (1), 4 (1) | 0 0 0 0 |

It prints `...X`, `.X..`, `X..X`, `.XXX`.

Example 3 stops early:

| Row | a_i | Needs before | Picks | Needs after |
|---|---|---|---|---|
| 1 | 3 | 3 3 1 | 1 (3), 2 (3), 3 (1) | 2 2 0 |
| 2 | 3 | 2 2 0 | 1 (2), 2 (2), then column 3 has need 0 | print -1 |

#### Java code

```java title="Approach 3: neediest columns first (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in);
        int[] rowNeed = new int[n], colNeed = new int[n];   // colNeed[j] = how many squares column j still needs
        int balance = 0;
        for (int i = 0; i < n; i++) balance += rowNeed[i] = read(in);
        for (int j = 0; j < n; j++) balance -= colNeed[j] = read(in);
        if (balance != 0) {                                 // each square counts once for a row and once for a column
            System.out.println(-1);
            return;
        }

        StringBuilder out = new StringBuilder();
        for (int i = 0; i < n; i++) {
            boolean[] taken = new boolean[n];
            for (int x = 0; x < rowNeed[i]; x++) {
                int best = -1;                              // the column with the largest need that is not in this row yet
                for (int j = 0; j < n; j++) {
                    if (!taken[j] && (best == -1 || colNeed[j] > colNeed[best])) best = j;
                }
                if (colNeed[best] == 0) {                   // no column is left that may get a square
                    System.out.println(-1);
                    return;
                }
                taken[best] = true;
                colNeed[best]--;
            }
            for (int j = 0; j < n; j++) out.append(taken[j] ? 'X' : '.');
            out.append('\n');
        }
        System.out.print(out);
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n² + n · F)**, where F is the number of chosen squares. Each pick looks at n columns, and each row prints n characters. F is at most n², so this is at most O(n³). For n = 50 that is 2,500 · 50 = 125,000 looks, about a thousandth of a second at a rough 10^8 steps per second.

#### Space complexity

**O(n)** for the needs and the marks of one row. The output text has n² characters. It is collected, because the answer may still turn into -1.

#### The bridge to the next approach

> "For n = 50 I'd stop here. If n were 5,000, n³ would be too much. The work that repeats is the search for the largest need. After a row, only the needs of the taken columns have changed, and each by 1. So if I keep the columns sorted, the order is nearly right afterwards. Can I choose the columns so cleverly that it stays completely right?"

### Approach 4: Keep the columns in order (fastest)

#### What I say out loud

> "I sort the columns once, largest need first. Row i wants the first k of them. The only problem is a group of equal needs that is cut in the middle: if I take the front part of this group, these columns become smaller than the rest, and the order is broken. But with equal needs, I may take any of them. So I take the ones at the end of the group. Then the order stays right without a new sort."

#### Intuition

Five columns, sorted, and a row with k = 3:

```text
place               0   1   2   3   4
need                4   2   2   2   1
                        [- group -]      the 3rd need is 2: group 1..3

front of group:     4   2   2              take places 0, 1, 2
needs after         3   1   1   2   1      not sorted any more

end of group:       4       2   2          take places 0, 2, 3
needs after         3   2   1   1   1      still sorted
```

Notice that both versions take the needs 4, 2 and 2. For the proof of Approach 3, they are equally good.

#### Algorithm

1. Check the sums. Write the columns into `order`, from need n down to need 0.
2. For each row with k = a_i > 0:
   - Let `last` be the need at place k − 1. If it is 0, print -1.
   - Find the group `from..to` of all places with the need `last`.
   - Take all places before `from`, and the rest, k − from columns, from the end of the group.
   - Lower the needs of the taken columns.
3. Print the grid.

#### Why it is correct

**The choice is allowed.** The columns before the group have larger needs than `last`, and all of them are taken. The others have the need `last`. So these are k columns with the largest needs, and the proof of Approach 3 holds for any choice among equal needs.

**The order stays sorted.** Look at the needs after the row:

- Before the group: they were at least `last` + 1, and all went down by 1. They are still sorted, and at least `last`.
- In the group: first the columns with `last`, then those with `last` − 1.
- Behind the group: unchanged, and at most `last` − 1.

So the list goes down from each part to the next.

#### Dry run

Example 2. The sorted order at the start is column 4, 2, 1, 3, and it never changes.

| Row | k | Needs in this order | `last` | Group | Taken places | Columns |
|---|---|---|---|---|---|---|
| 1 | 1 | 3 2 1 1 | 3 | 0..0 | 0 | 4 |
| 2 | 1 | 2 2 1 1 | 2 | 0..1 | 1 | 2 |
| 3 | 2 | 2 1 1 1 | 1 | 1..3 | 0, 3 | 4, 3 |
| 4 | 3 | 1 1 1 0 | 1 | 0..2 | 0, 1, 2 | 4, 2, 1 |

It prints `...X`, `.X..`, `..XX`, `XX.X`. In row 2, the first two needs are equal, and place 1 is taken. With place 0, the needs would become 1 2 1 1.

#### Java code

```java title="Approach 4: keep the columns in order"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in);
        int[] rowNeed = new int[n], colNeed = new int[n];   // colNeed[j] = how many squares column j still needs
        int balance = 0;
        for (int i = 0; i < n; i++) balance += rowNeed[i] = read(in);
        for (int j = 0; j < n; j++) balance -= colNeed[j] = read(in);
        if (balance != 0) {                                 // each square counts once for a row and once for a column
            System.out.println(-1);
            return;
        }

        int[] order = new int[n];                           // the columns, largest need first: this stays true all the time
        int size = 0;
        for (int need = n; need >= 0; need--) {
            for (int j = 0; j < n; j++) if (colNeed[j] == need) order[size++] = j;
        }
        char[][] grid = new char[n][n];
        for (int i = 0; i < n; i++) {
            for (int j = 0; j < n; j++) grid[i][j] = '.';
            int k = rowNeed[i];
            if (k == 0) continue;
            int last = colNeed[order[k - 1]];               // the smallest need among the first k columns
            if (last == 0) {                                // fewer than k columns may get a square
                System.out.println(-1);
                return;
            }
            int from = k - 1, to = k - 1;                   // the places from..to hold all columns with this need
            while (from > 0 && colNeed[order[from - 1]] == last) from--;
            while (to < n - 1 && colNeed[order[to + 1]] == last) to++;
            for (int p = 0; p < from; p++) grid[i][order[p]] = 'X';
            for (int p = to - (k - from) + 1; p <= to; p++) grid[i][order[p]] = 'X';  // the rest from the end of the group
            for (int j = 0; j < n; j++) if (grid[i][j] == 'X') colNeed[j]--;
        }
        StringBuilder out = new StringBuilder();
        for (char[] row : grid) out.append(row).append('\n');
        System.out.print(out);
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n²).** The first loop over all needs from n to 0 takes n + 1 rounds with n steps. Each row needs at most a few walks over n places. For n = 50 this is a few thousand steps, and even n = 5,000 would be only some 10^8.

#### Space complexity

**O(n²)** for the grid, which is also the output. Besides it, only O(n) for `order` and the needs.

## 5. Comparison table

n = number of rows and columns, F = number of chosen squares, at most n². No approach depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Try both options for each square | depends strongly on the numbers | exponential, at most O(2^(n²)) | O(n²), calls n² + n + 1 deep |
| 2. Fill the rows and repair | O(n² · F), usually less | O(n² · F), at most O(n⁴) | O(n²) |
| 3. Neediest columns first | O(n² + n · F) | O(n² + n · F), at most O(n³) | O(n) without the output text |
| 4. Keep the columns in order | O(n²) | O(n²) | O(n) without the grid |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Try both options for each square | Needs no idea and no proof | Hopeless from about n = 7 on | As a reference for tests |
| 2. Fill the rows and repair | Works with forbidden squares and other extra rules; proves why -1 is right | The longest code; must be explained with a network | If some squares may not be used |
| 3. Neediest columns first | Shortest code; short proof | Only works because every square is allowed | The answer in an interview |
| 4. Keep the columns in order | As fast as printing the grid | The end-of-group rule needs its own proof | If n is in the thousands |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. It has about 15 lines that matter, and the exchange of four squares proves it. The proof is the real answer here. Without it, "largest need first" is only a guess.

**Is it optimal?** Not completely: Approach 4 takes O(n²). The output has n² characters, so Ω(n²) is a lower bound for any program that prints a grid. For n = 50, the difference doesn't matter.

**When another one is better in practice:** Approach 2, if the grid has squares that may not be chosen. Then the exchange in the proof can hit a forbidden square, and the greedy method fails. Section 10 has an example.

**Where to stop:** after Approach 3. Mention in one sentence that the columns can stay sorted.

## 7. Interview script: code it and test it

### What I say while coding

> "`balance` is the sum of the rows minus the sum of the columns. If it isn't 0, no choice exists. This check also replaces a check at the end: if all rows are filled, all columns are full."

> "`taken` belongs to one row, so I create it inside the loop. Without it, a row could take the same column twice."

> "I start with `best = -1`, and take the first free column. a_i is at most n, so in each round there is still a column that isn't taken."

> "Then I look at the need of the best one. If it's 0, all other free columns have need 0 too, and I print -1."

> "I collect the rows in a `StringBuilder`. A later row may fail, and then nothing but -1 may be printed."

### Testing out loud

**A normal case, Example 2:** the picks are column 4, column 2, columns 4 and 1, columns 2, 3 and 4. It prints `...X`, `.X..`, `X..X`, `.XXX`. The columns have 1, 2, 1 and 3 squares. Correct.

**Example 1:** row 2 takes column 2. Row 3 takes columns 3, 1 and 2, row 4 takes 3 and 5. It prints `.....`, `.X...`, `XXX..`, `..X.X`, `.....`. This is not the grid of the CSES page, but all counts are right. Correct.

**Equal sums, no choice, Example 3:** row 1 takes everything, the needs are 2 2 0. Row 2 needs a third column and finds only need 0. It prints `-1`. Correct.

**n = 1:** `0` / `0` prints `.`, `1` / `1` prints `X`. For `0` / `1` the balance is −1, and it prints `-1`. Correct.

**Different sums, `2` / `1 1` / `1 2` and `2` / `1 2` / `1 1`:** the balance is −1 and 1. Both print `-1`. Correct.

**All numbers 0, n = 3:** no picks at all. It prints three lines `...`. Correct.

**All numbers n, n = 3:** every row takes every column. It prints three lines `XXX`. Correct.

**Official tests:** Approaches 2, 3 and 4 pass all 12 CSES tests stored with this site, most of them with n = 50. I ran Approach 1 only on the three small ones, and it passes them. Since many grids are right, my test counts the squares instead of comparing texts.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 4 min | Different sums, any solution, -1 |
| By hand | 5 min | Example 2 from left to right, and why it fails |
| First idea | 3 min | Backtracking, and why it explodes |
| Repair or greedy | 7 min | The chain of changes, or the rule "largest need first" |
| Proof | 6 min | The exchange of four squares |
| Code | 6 min | Sum check, picks, collected output |
| Test | 5 min | Examples 2 and 3, different sums |
| Challenges and follow-ups | 9 min | Forbidden squares, squares with values |

**Where the time should go:** into the proof. The code is short, and the interviewer will ask why the rule is right.

**If you get stuck:**

1. Look at the last row instead of the first. It can be filled exactly if the open needs are all 1 and there are a_n of them. Which earlier choices lead there?
2. If you have a rule but no proof, take a small solution that breaks your rule, and try to change it with two rows and two columns.
3. If you don't find the rule, present Approach 2. It is a standard flow method, it is right, and it is fast enough.

## 9. Interviewer challenges

### About the idea

#### Why the largest need? Why not the rows with the largest a_i first?

**What they are testing:** whether you know which part of the method the proof uses.

**How to reason:** go through the exchange proof, and see where the order of the rows appears.

**What I say:** "The order of the rows doesn't matter. The proof only says: for the current row, a solution with my choice exists, whatever rows are left. It never compares two rows. The order of the columns does matter: I need need(p) ≥ need(q) to find the second row for the swap."

**Nuance:** some textbooks sort the rows as well. That is needed for the counting test in section 10, but not for this construction.

#### How do you convince me that -1 is right? You only tried one grid.

**What they are testing:** whether you see that a greedy failure needs a proof.

**How to reason:** use the statement "if a solution exists before a row, one exists after it" backwards.

**What I say:** "Suppose that a solution exists. Then after each row, the rest can still be completed. So when I come to a row, there are enough columns with a need. If I find too few, then there was no solution at the start. I can also give a direct reason in Example 3: rows 1 and 2 want 6 squares, but the columns can give two rows at most 2 + 2 + 1 = 5."

**Nuance:** Approach 2 delivers such a set of rows for every impossible input: the rows that the last search has reached.

### About the program

#### What happens if you leave out the check of the sums?

**What they are testing:** whether you know which failures the loop finds by itself.

**How to reason:** separate the two directions. Too much need in the rows, or too much in the columns?

**What I say:** "If the rows want more, some row finds only needs of 0, and I'd print -1 anyway. If the columns want more, every row is happy, and a wrong grid is printed. For rows 1 1 and columns 1 2, I'd get `.X` and `X.`, and column 2 has only one square. So I need the check, or a look at the needs at the end."

**Nuance:** Grid Puzzle II promises equal sums, so the check can be left out there. This statement doesn't.

#### Can you do it without searching for the maximum again and again?

**What they are testing:** whether you can improve a loop by keeping information.

**How to reason:** what changes in a sorted list when k entries at its front go down by 1?

**What I say:** "I keep the columns sorted. If the k-th need is cut out of a group of equal ones, I take the columns from the end of this group. Then the list stays sorted, and each row costs O(n). In total that's O(n²), like the output itself."

**Nuance:** sorting again for each row costs O(n² log n) in total. That is shorter to write, and a fair answer too.

## 10. Follow-up questions the interviewer might ask

**"Only tell me whether a solution exists."**
There is a counting test, the **Gale-Ryser theorem**. The sums must be equal. Sort the rows, largest first. For each k, the k largest rows together may not want more than the sum of min(b_j, k) over all columns, because a column can give at most k squares to k rows. With sorting by counting and running sums, O(n) time is possible. My tests compare this rule with the brute force.

**"Some squares are blocked and may not be chosen."**
Then the greedy method can fail. Take n = 2, all numbers 1, and block the square in row 2, column 2. If row 1 takes column 1 (a tie), row 2 has no column left. Approach 2 still works: treat a blocked square as if there were no arrow. O(n² · F) time and O(n²) space.

**"Each square has a value. Choose the squares with the largest total."**
Now it matters which solution you find. This is [[cses-grid-puzzle-ii|Grid Puzzle II]]. It needs a flow with costs.

**"You may put several stones on a square, up to c."**
Send up to c units through a square instead of 1. Approach 2 then stores a number per square: "choose" is possible below c, "give back" above 0. With the smallest room on each way sent at once, or unit by unit, the time is at most O(n² · F), where F is the number of stones.

**"The numbers are upper limits. Choose as many squares as possible."**
Run Approach 2 without the sum check. If the search from a row fails, go on with the next row instead of printing -1. This gives a maximum flow, and so the largest number of squares. O(n² · (F + n)) time.

**"Give me the numbers for a graph: person i has a_i friends. Is that possible?"**
That is the same question with a symmetric grid and an empty diagonal. The rule is similar: take any person, and connect them to the persons who miss the most friends. This is the Havel-Hakimi method. A simple version with a sort per step takes O(n² log n).

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Taking any column with a need.** From left to right, Example 2 ends in `-1` (verified), although a solution exists.
- **Only comparing the sums.** Example 3 has the sum 7 on both sides and no solution.
- **Assuming that the sums are equal.** Without the check, `2` / `1 1` / `1 2` prints `.X`, `X.` (verified). Column 2 has one square instead of two.
- **Building ways without steps back.** If Approach 2 never gives a square back, it is the left-to-right method again, and prints `-1` for Example 2 (verified).

### Implementation mistakes

> [!MISTAKE] Printing the rows before the end
> If each row is printed at once, Example 3 gives `XXX` and then `-1` (verified). Collect the output, and print it when all rows are done.

- **Taking a column twice in a row.** Without `taken`, Example 3 gives `XX.`, `XX.`, `..X` (verified). Column 1 was picked twice in row 1, and row 1 has only two squares.
- **Not testing the need.** Without the check for 0, Example 3 gives `XXX`, `XXX`, `X..` (verified), and column 3 has two squares.
- **Taking the front of the group in Approach 4.** For `2` / `1 1` / `1 1`, the second row then looks at the same column again, finds need 0, and prints `-1` (verified).
- **Sorting the needs without their column numbers.** The program must know which column a need belongs to. Sort column numbers by need, not the needs alone.

## 12. Pattern recognition

**The pattern:** build a table of 0s and 1s with given row and column sums. Serve the largest remaining need first, and prove it by exchanging squares.

**Signals in the problem statement:**

- "Exactly a_i in each row, exactly b_j in each column", and only yes or no for each square.
- People and events: person i joins a_i events, event j has b_j places, and nobody joins twice.
- Any solution is accepted. This leaves room for a fixed rule.
- Small limits such as n = 50 allow a flow, but they don't mean that one is needed.

**Related problems in this list:**

- [[cses-grid-puzzle-ii|Grid Puzzle II]]: the same grid with coins, where the best choice is wanted.
- [[cses-coin-grid|Coin Grid]]: rows and columns as two sides, and coins as connections between them.
- [[cses-school-dance|School Dance]]: every row and column gets at most one square, and many squares are blocked.
- [[cses-download-speed|Download Speed]]: the general flow method behind Approach 2.
- [[nc-task-scheduler|Task Scheduler]]: another plan where the task with the largest remaining count goes first.

**Takeaway:** the later rows need many *different* open columns. So keep the needs as equal as you can, by always lowering the largest ones.

## 13. 60-second revision card

**Key insight:** a column with a large need can skip few rows. If each row takes the columns with the largest needs, a solution is never lost.

**Invariant:** if the grid can be completed before a row is filled, it can be completed after it.

**Complexity:** O(n³) time at most with a plain search for the maximum, O(n²) with sorted columns, and O(n) space besides the output.

**Code skeleton:**

```java title="Grid Puzzle I: neediest columns first"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), balance = 0;
        int[] a = new int[n], need = new int[n];
        for (int i = 0; i < n; i++) balance += a[i] = read(in);
        for (int j = 0; j < n; j++) balance -= need[j] = read(in);
        boolean possible = balance == 0;
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < n && possible; i++) {
            char[] row = ".".repeat(n).toCharArray();
            for (int x = 0; x < a[i] && possible; x++) {
                int best = -1;
                for (int j = 0; j < n; j++) if (row[j] == '.' && (best < 0 || need[j] > need[best])) best = j;
                possible = need[best]-- > 0;
                row[best] = 'X';
            }
            out.append(row).append('\n');
        }
        System.out.print(possible ? out : "-1\n");
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

**Main traps:**

- Compare the two sums first.
- Pick a_i *different* columns.
- A need of 0 at a pick means -1.
- Print nothing before the last row is done.

**What to say in one breath:** "The sums must match. Then each row takes the columns with the largest remaining needs. If a solution uses another column, I can swap four squares and get mine, so I never lose a solution. If a row finds only empty needs, it's impossible."
