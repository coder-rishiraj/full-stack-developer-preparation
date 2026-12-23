---
problemId: cses-grid-puzzle-ii
title: Grid Puzzle II
source: cses
sourceUrl: https://cses.fi/problemset/task/2131
difficulty: hard
patterns: [additional, min-cost-flow, network-flow, shortest-paths, matrix]
relatedLessons: [a8-max-flow, a8-bellman-ford, a8-dijkstra, a8-graph-representation, a14-deriving-optimization]
companies: []
timeToSolve: 50
---

## 1. Problem restatement

You have a grid with n rows and n columns. Each square contains some coins. For each row i you get a number a_i, and for each column j a number b_j. Choose exactly a_i squares in row i and exactly b_j squares in column j. You collect the coins of all chosen squares.

Print the largest possible number of coins, and then the grid with `X` for each chosen square and `.` for the others. If no choice fits the numbers, print only `-1`. If several choices give the largest number, any of them is fine.

**Example 1** (the CSES example)

- Input: `5`, rows `0 1 3 2 0`, columns `1 2 2 0 1`, then the coins `2 5 1 5 1`, `0 2 5 1 2`, `3 8 9 3 5`, `1 4 3 7 3`, `0 3 6 2 8`
- Output: `32`, then `.....`, `..X..`, `.XX.X`, `XX...`, `.....`
- Why: 5 coins in row 2, 8 + 9 + 5 in row 3, and 1 + 4 in row 4. The square with 7 coins can't be used, because column 4 must stay empty.

**Example 2** (an extra example)

- Input: `3`, rows `1 1 2`, columns `1 1 2`, then the coins `1 5 6`, `8 4 9`, `3 1 6`
- Output: `23`, then `.X.`, `..X`, `X.X`
- Why: 5 + 9 + 3 + 6 = 23. There are only five valid choices here, and the others give 21, 19, 19 and 17.

**Example 3** (an extra example)

- Input: `3`, rows `3 3 1`, columns `3 3 1`, then the coins `1 2 3`, `4 5 6`, `7 8 9`
- Output: `-1`
- Why: rows 1 and 2 are completely chosen. Then column 3 has two squares, but it needs exactly one.

**What the problem statement guarantees**

- 1 ≤ n ≤ 50.
- 0 ≤ a_i ≤ n and 0 ≤ b_j ≤ n.
- The sum of all a_i equals the sum of all b_j.
- Each square has between 0 and 1000 coins.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. Example 2 is small enough to play with, and it contains every difficulty of the big problem.

**How to practise**

1. Set a timer for 50 minutes and talk out loud.
2. Solve Example 2 by always taking the square with the most coins that still fits. You get 19. Which decision was bad?
3. Take the choice `..X`, `X..`, `.XX` with 21 coins. Try to improve it by exchanging squares. How many squares have to change at the same time?
4. Think about how you can prove that 23 is the best, without listing all choices.
5. Write a program for n = 50, and let a second program check the counts and the coins.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Fix a valid choice, and look at the difference between it and a better one. In each row and each column, as many squares are added as are removed. What shape does this difference have?

> [!HINT] Hint 2: the kind of tool you need
> Rows and columns are the nodes of a graph. Choosing a square is a step from its row to its column, and it brings its coins. Giving a chosen square back is a step from its column to its row, and it costs its coins. Good changes are ways in this graph.

> [!HINT] Hint 3: almost the whole plan
> Start with no chosen square. As long as rows need squares, find the way with the largest total from any row that needs one to any column that needs one. Steps back count negative, so use a method that allows negative numbers. Flip all squares on the way, and add its total to the answer. If there is no way, print -1.

**Check yourself before revealing the walkthrough**

- [ ] Example 2 gives 23, not 19 and not 21
- [ ] Example 3 gives `-1`, although both sums are 7
- [ ] If all squares have 0 coins, the answer is 0 with a valid grid, and not `-1`
- [ ] The coins of the printed squares add up to the printed number
- [ ] n = 50 with every row and column at 25 finishes within a second

## 3. Interview script: understand the problem (≈4 min)

**Me:** I choose squares with fixed counts for rows and columns, and I want the most coins. The counts are exact, so I can't leave a square out because it is poor?

**Interviewer:** Right. Every row needs exactly its number, even if its squares contain nothing.

**Me:** The sums of the two lists are equal, you say. Is a choice always possible then?

**Interviewer:** What do you think?

**Me:** No. With rows 3, 3, 1 and columns 3, 3, 1, two full rows already give column 3 two squares. So I still need to detect the impossible case.

**Interviewer:** Good. Print -1 then.

**Me:** Let me try the simplest rule on Example 2: the richest square that still fits.

```text
coins                 taken in this order
row 1    1  5  6      9 in row 2, column 3
row 2    8  4  9      6 in row 1, column 3
row 3    3  1  6      now column 3 is full, row 3 must take 3 and 1

total 9 + 6 + 3 + 1 = 19
```

**Me:** The 6 in row 1 was tempting, but it pushed row 3 out of column 3. Row 3 had 6 there too, and otherwise only 3 and 1. Row 1 had a good second offer, 5. So the value of a square depends on what the others can do instead.

**Interviewer:** And what is the best?

**Me:** 5 + 9 + 3 + 6 = 23. I found it by trying. For n = 50, I need a method.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ n ≤ 50 | At most 2,500 squares. If I place the squares one by one, there are at most 2,500 rounds, and each may take some ten thousand steps. |
| 0 ≤ a_i, b_j ≤ n | Rows and columns can be empty or full. |
| The two sums are equal | If all rows are filled, all columns are full. |
| 0 to 1000 coins per square | The largest total is 2,500 · 1000 = 2,500,000. An `int` is enough. |
| Any best choice is accepted | Ties can be broken in any way. |
| Time limit 1 s | A rough 10^8 simple steps. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| The counts are exact | A square with 0 coins may have to be chosen. |
| Equal sums don't guarantee a solution | The program needs a way to notice that it is stuck. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| If all counts are 0, the answer is 0 and a grid of dots | Choosing nothing is valid. It's not the same as -1. |
| The numbers after the first three lines are the rows of the grid, from top to bottom | The statement says "n lines describing the grid", and the example confirms it. |

### Edge cases I will keep in mind

- n = 1 with `0` / `0`, and with `1` / `1`.
- All counts 0: `0` and dots.
- All squares with 0 coins: `0`, but a valid grid with chosen squares.
- All counts n: every square is chosen, there is no freedom.
- Equal sums, but no choice: `-1`.
- The largest total: 2,500,000.

## 4. Think out loud: from first idea to best solution

> "Trying all choices explodes. But I already know how to get *some* valid choice quickly. So I take one and improve it: exchange squares so that all counts stay the same and the coins grow. Such an exchange is a circle through rows and columns. When no circle helps, the choice is the best. This works, but the number of repairs is hard to bound. So I build the choice from zero, one square at a time, and always in the best way. Then no repair is ever needed. At the end, I can speed up the search for the best way."

This page builds on two others. [[cses-grid-puzzle-i|Grid Puzzle I]] has the same grid without coins. [[cses-parcel-delivery|Parcel Delivery]] teaches the method of Approach 3 from the beginning, for cities and routes. I repeat what is needed.

I call the number of squares that a row or column still has to get its **need**.

### Approach 1: Try every valid choice (too slow)

#### What I say out loud

> "I go through the squares, row by row, and try both options: chosen, if the row and the column still need a square, and not chosen. When the grid is complete and all needs are 0, I compare the coins with the best total so far."

#### Intuition

This is **backtracking**. Unlike in Grid Puzzle I, I can't stop at the first valid choice, because a later one may be better. Here are all five for Example 2.

```mermaid title="Example 2: all valid choices"
flowchart TD
    A["row 1"] -->|"X.. 1"| B["row 2"]
    A -->|".X. 5"| C["row 2"]
    A -->|"..X 6"| D["row 2"]
    B -->|"..X 9"| E["row 3 = .XX 7, total 17"]
    C -->|"..X 9"| F["row 3 = X.X 9, total 23"]
    D -->|"X.. 8"| G["row 3 = .XX 7, total 21"]
    D -->|".X. 4"| H["row 3 = X.X 9, total 19"]
    D -->|"..X 9"| I["row 3 = XX. 4, total 19"]
```

Notice that the best choice starts with 5 in row 1, and not with 6. The first row alone can't tell which is right.

#### Algorithm

1. `fill(i, j, sum)`: all squares before row i, column j are decided, and they give `sum` coins.
2. If all rows are done and all column needs are 0, store the grid if `sum` is larger than `best`.
3. At the end of a row, go on only if its need is 0.
4. If both needs allow it, choose the square and call `fill` for the next one. Then take it back.
5. Leave the square free and call `fill` for the next one.
6. If no complete choice was found, print -1.

#### Why it is correct

Each valid choice is a sequence of decisions, and the program goes through all of them. It leaves out only choices where a row or a column gets too many squares. So the largest total among the complete ones is the answer.

#### Dry run

Example 2. The table shows the complete choices in the order in which the program finds them.

| Row 1 | Row 2 | Row 3 | Coins | `best` |
|---|---|---|---|---|
| `X..` | `..X` | `.XX` | 1 + 9 + 1 + 6 = 17 | 17 |
| `.X.` | `..X` | `X.X` | 5 + 9 + 3 + 6 = 23 | 23 |
| `..X` | `X..` | `.XX` | 6 + 8 + 1 + 6 = 21 | 23 |
| `..X` | `.X.` | `X.X` | 6 + 4 + 3 + 6 = 19 | 23 |
| `..X` | `..X` | `XX.` | 6 + 9 + 3 + 1 = 19 | 23 |

There are 95 calls. It prints `23`, `.X.`, `..X`, `X.X`.

#### Java code

```java title="Approach 1: try every valid choice (only for small n)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static int n, best;                                     // best = most coins of a complete choice, -1 = none yet
    static int[] rowNeed, colNeed;                          // how many squares each row and column still needs
    static int[][] coins;
    static char[][] grid;
    static String bestGrid = "";

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        n = read(in);
        best = -1;
        rowNeed = new int[n];
        colNeed = new int[n];
        coins = new int[n][n];
        grid = new char[n][n];
        for (int i = 0; i < n; i++) rowNeed[i] = read(in);
        for (int j = 0; j < n; j++) colNeed[j] = read(in);
        for (int i = 0; i < n; i++) {
            for (int j = 0; j < n; j++) coins[i][j] = read(in);
        }
        fill(0, 0, 0);
        System.out.print(best < 0 ? "-1\n" : best + "\n" + bestGrid);
    }

    /** All squares before (i, j) are decided and give `sum` coins. Tries every way to decide the others. */
    static void fill(int i, int j, int sum) {
        if (i == n) {
            for (int need : colNeed) if (need > 0) return;
            if (sum > best) {
                best = sum;
                StringBuilder out = new StringBuilder();
                for (char[] row : grid) out.append(row).append('\n');
                bestGrid = out.toString();
            }
            return;
        }
        if (j == n) {
            if (rowNeed[i] == 0) fill(i + 1, 0, sum);       // the row must be complete before the next one
            return;
        }
        if (rowNeed[i] > 0 && colNeed[j] > 0) {
            grid[i][j] = 'X';
            rowNeed[i]--;
            colNeed[j]--;
            fill(i, j + 1, sum + coins[i][j]);
            rowNeed[i]++;                                   // take the square back
            colNeed[j]++;
        }
        grid[i][j] = '.';
        fill(i, j + 1, sum);
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**Exponential**, at most O(2^(n²)) calls. I counted for grids where every row and every column needs n/2 squares, rounded down:

| n | Calls | Complete choices |
|---|---|---|
| 4 | 2,135 | 90 |
| 5 | 54,031 | 2,040 |
| 6 | 17,748,403 | 297,200 |

For n = 50 this is hopeless.

#### Space complexity

**O(n²)** for the grid and the text of the best one. The recursion is up to n² + n + 1 calls deep.

#### The bridge to the next approach

> "The program looks at 95 states to compare five grids. But one valid grid is easy to get: in Grid Puzzle I, each row takes the columns with the largest needs, and that never fails if a solution exists. For Example 2 it gives 21 coins. How does the best grid with 23 differ from it? In each row, as many squares are added as removed, and in each column too. So maybe I can walk from one to the other with small exchanges that keep all counts."

### Approach 2: Take any choice and exchange squares in circles

#### What I say out loud

> "I start with any valid choice. Then I look for an exchange that keeps all counts and brings more coins. I walk through a graph of rows and columns: from a row to a column by choosing a free square, and from a column to a row by giving a chosen square back. If I return to where I started, every count is the same as before. If the coins on this circle add up to more than 0, I carry it out."

#### Intuition

The smallest exchange has four squares: two rows swap two columns. In Example 2, that isn't enough. From the choice with 21 coins, no exchange of four squares brings more coins. The step to 23 changes six squares at once.

```text
        start: 21 coins      changes            after: 23 coins
row 1   .  .  X              .  +5 -6           .  X  .
row 2   X  .  .              -8 .  +9           .  .  X
row 3   .  X  X              +3 -1  .           X  .  X
```

Notice that each row and each column has one plus and one minus. The sum is 5 − 6 − 8 + 9 + 3 − 1 = 2.

As a walk, it is a circle through all rows and columns:

```mermaid title="The circle of six squares, with the coins it brings"
flowchart LR
    C2["column 2"] -->|"-1, give back"| R3["row 3"]
    R3 -->|"+3, choose"| C1["column 1"]
    C1 -->|"-8, give back"| R2["row 2"]
    R2 -->|"+9, choose"| C3["column 3"]
    C3 -->|"-6, give back"| R1["row 1"]
    R1 -->|"+5, choose"| C2
```

The graph of all possible steps is called the **residual network**. A free square is an arrow from its row to its column with +coins. A chosen square is an arrow from its column to its row with −coins.

**How to find such a circle.** Give each node a number `gain`, 0 at the start. Go through all arrows again and again. If an arrow from u to v makes `gain[v]` larger, store the new value and remember u in `cameFrom[v]`. Without a circle that brings coins, a best way visits no node twice. So it has at most 2n − 1 arrows, and the numbers settle after a few passes. If they still grow after that, there is a circle. This is the [[a8-bellman-ford|Bellman-Ford]] method, and [[cses-cycle-finding|Cycle Finding]] explains it in detail.

#### Algorithm

1. Build a valid choice as in Grid Puzzle I: each row takes the columns with the largest needs. If that fails, print -1.
2. Set `gain` to 0 for all 2n nodes.
3. Make up to n + 1 passes. Each pass looks first at all free squares (row to column), then at all chosen ones (column to row).
4. If a pass changes nothing, no circle brings coins. Add up the coins and print.
5. If pass n + 1 still changes something, start at the last changed node and go back 2n steps along `cameFrom`. Now I stand on a circle. Flip all its squares, and go to step 2.

#### Why it is correct

**Each choice is valid.** A circle that enters a row by giving back a square leaves it by choosing one. The same holds for columns. So all counts stay the same.

**n + 1 passes are enough.** One pass follows a way for at least two arrows if it continues at a row, because it first handles the arrows out of rows and then the arrows out of columns. A way with at most 2n − 1 arrows is finished after n passes. So a change in pass n + 1 means that there is a circle that brings coins.

**When it stops, the choice is the best.** Suppose that the choice P is not the best, and Q has more coins. Look at the squares that are in only one of them. For each one in Q, draw the arrow "choose". For each one in P, draw the arrow "give back".

- In every row and column, P and Q have the same number of squares. So as many arrows lead into each node as out of it.
- Therefore I can start at any arrow and walk on until I meet a node again. That is a circle. I remove it, and the rest is still balanced. In the end, all arrows are divided into circles.
- Together, they bring coins(Q) − coins(P), which is more than 0. So at least one circle brings more than 0, and the program would have found one.

**It ends,** because the total grows by at least 1 with every circle.

#### Dry run

Example 2.

| Step | What happens | Coins |
|---|---|---|
| start, row 1 | needs 1 1 2: column 3 | 6 |
| start, row 2 | needs 1 1 1: column 1, on the left | 14 |
| start, row 3 | needs 0 1 1: columns 2 and 3 | 21 |
| circle 1 | found after 4 passes: the six squares above | 23 |
| search | nothing changes in the last of 4 more passes | print 23 |

It prints `23`, `.X.`, `..X`, `X.X`.

#### Java code

```java title="Approach 2: take any choice and exchange squares in circles"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in);
        int[] rowNeed = new int[n], colNeed = new int[n];   // how many squares each row and column still needs
        int[][] coins = new int[n][n];
        for (int i = 0; i < n; i++) rowNeed[i] = read(in);
        for (int j = 0; j < n; j++) colNeed[j] = read(in);
        for (int i = 0; i < n; i++) {
            for (int j = 0; j < n; j++) coins[i][j] = read(in);
        }

        boolean[][] chosen = new boolean[n][n];
        if (!anyChoice(chosen, rowNeed, colNeed)) {
            System.out.println(-1);
            return;
        }
        while (improve(chosen, coins)) { }                  // exchange squares as long as that brings more coins
        int total = 0;
        for (int i = 0; i < n; i++) {
            for (int j = 0; j < n; j++) if (chosen[i][j]) total += coins[i][j];
        }
        StringBuilder out = new StringBuilder().append(total).append('\n');
        for (boolean[] row : chosen) {
            for (boolean x : row) out.append(x ? 'X' : '.');
            out.append('\n');
        }
        System.out.print(out);
    }

    /** Each row takes the columns with the largest remaining need. Returns false if no choice exists. */
    static boolean anyChoice(boolean[][] chosen, int[] rowNeed, int[] colNeed) {
        int n = chosen.length;
        for (int i = 0; i < n; i++) {
            for (int x = 0; x < rowNeed[i]; x++) {
                int most = -1;
                for (int j = 0; j < n; j++) {
                    if (!chosen[i][j] && (most == -1 || colNeed[j] > colNeed[most])) most = j;
                }
                if (colNeed[most] == 0) return false;
                chosen[i][most] = true;
                colNeed[most]--;
            }
        }
        return true;
    }

    /** Finds a circle of exchanges that brings more coins, and carries it out. Returns false if there is none. */
    static boolean improve(boolean[][] chosen, int[][] coins) {
        int n = chosen.length, last = -1;
        int[] gain = new int[2 * n];                        // node i = row i, node n + j = column j
        int[] cameFrom = new int[2 * n];
        for (int pass = 0; pass <= n; pass++) {
            last = -1;                                      // the node that was improved last in this pass
            for (int i = 0; i < n; i++) {
                for (int j = 0; j < n; j++) {
                    if (!chosen[i][j] && gain[i] + coins[i][j] > gain[n + j]) {     // row i chooses the square
                        gain[n + j] = gain[i] + coins[i][j];
                        cameFrom[n + j] = i;
                        last = n + j;
                    }
                }
            }
            for (int i = 0; i < n; i++) {
                for (int j = 0; j < n; j++) {
                    if (chosen[i][j] && gain[n + j] - coins[i][j] > gain[i]) {      // row i gives the square back
                        gain[i] = gain[n + j] - coins[i][j];
                        cameFrom[i] = n + j;
                        last = i;
                    }
                }
            }
            if (last == -1) return false;                   // nothing changed: no circle brings coins
        }
        for (int x = 0; x < 2 * n; x++) last = cameFrom[last];  // far enough back to stand on the circle
        int v = last;
        do {
            int u = cameFrom[v];
            int row = Math.min(u, v), col = Math.max(u, v) - n;
            chosen[row][col] = !chosen[row][col];
            v = u;
        } while (v != last);
        return true;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n³ · (S + 1))**, where S is the number of circles. A pass looks at n² squares twice, and a search has at most n + 1 passes. For n = 50, one search takes up to 51 · 5,000 = 255,000 looks.

The only general limit for S that I can give is the coins that can be gained: at most 2,500,000. That would be far too slow. In practice it's much better. In the official tests, I counted at most 147 circles and 7,511 passes, about 3.8 · 10^7 looks. In my own tests with n = 50, the worst was 300 circles.

#### Space complexity

**O(n²)** for the coins and the choice. The search needs O(n).

#### The bridge to the next approach

> "It passes the tests, but I can't promise a good bound. The number of circles depends on how bad my first choice was, and I had built that one without looking at the coins. When is a choice good from the start? If no circle brings coins. The empty choice has this property: nothing can be given back, so there are no circles at all. Can I add one square at a time and keep the property? If I add squares in a poor way, a circle appears, because there was a better way. So I should always add in the *best* way."

### Approach 3: Always the best way for one more square (recommended)

#### What I say out loud

> "I start with no squares. In each round, one more square is added in total. For that I look for the best way: it starts at a row that needs a square and ends at a column that needs one. Forward steps choose a square and bring its coins. Backward steps give a square back and cost its coins. I use Bellman-Ford, since there are negative numbers. Then I flip the squares on the way. If no way exists, the answer is -1."

#### Intuition

Here is Example 2 after three rounds. Row 3 needs one more square, and only column 2 is open.

```text
after round 3: 20 coins        round 4                 after round 4
row 1   .  .  X  (6)           .  +5 -6                .  X  .
row 2   X  .  .  (8)           -8 .  +9                .  .  X
row 3   .  .  X  (6)           +3 .  .                 X  .  X
```

Row 3 could choose column 2 directly, for 1 coin. The best way brings 3:

```mermaid title="Round 4: the best way from row 3 to column 2 brings 3 coins"
flowchart LR
    R3["row 3"] -->|"+3"| C1["column 1"]
    C1 -->|"-8"| R2["row 2"]
    R2 -->|"+9"| C3["column 3"]
    C3 -->|"-6"| R1["row 1"]
    R1 -->|"+5"| C2["column 2"]
    R3 -->|"+1, direct"| C2
```

Notice what the way says. Row 3 takes column 1 away from row 2, which moves to column 3. Row 1 has to leave column 3 and goes to column 2. Only row 3 and column 2 have one more square afterwards.

**The name for this.** Imagine that each row sends its squares as units to the columns. Every grid square lets one unit through, and its coins are the profit. Finding the best plan is called **minimum-cost flow**, where the cost of a square is minus its coins. Always taking the best way is the method of Approach 3 in [[cses-parcel-delivery|Parcel Delivery]]. I keep the coins positive and look for the largest total. That's the same thing.

#### Algorithm

1. No square is chosen. `left` is the number of squares to place.
2. While `left` > 0:
   - Set `gain` to 0 for each row that needs a square, and to "not reached" for all other nodes.
   - Go through all arrows in passes, as in Approach 2, until a pass changes nothing.
   - Among the columns that need a square, take the one with the largest `gain`. If none is reached, print -1 and stop.
   - Add this gain to the total. Go back along `cameFrom` and flip every square.
   - Lower the need of the column at the end and of the row at the start.
3. Print the total and the grid.

#### Why it is correct

By Approach 2, a complete choice is the best one if no circle brings coins. So I show that no such circle ever appears.

**Invariant:** at the start of each round, no circle of arrows has a total above 0.

- **At the beginning** all arrows lead from rows to columns. There are no circles.
- **A round keeps it.** Let g[v] be the largest total of a way to v, found in this round. As no circle brings coins, these values exist, and the passes end. For each arrow from u to v, we have g[v] ≥ g[u] + arrow. Otherwise g[v] could still grow. In other words: **arrow ≤ g[v] − g[u]**.
- On the best way, this is an equality. Flipping a square turns its arrow round and changes its sign. The new arrow from v to u is −(g[v] − g[u]) = g[u] − g[v]. So the rule holds for it as well.
- Walk round any circle after the flip. Its total is at most the sum of the differences g[v] − g[u]. Every g appears once with plus and once with minus, so this sum is 0. **The circle brings at most 0.**
- Nodes that were not reached have no g. No arrow leads from a reached node to one of them, and nothing changes among them. So a circle is completely on one side, and the argument still holds.

**The counts are right.** A way changes the count of its first row and its last column by 1, and nothing in between. When all rows are filled, the columns are full too, because the sums are equal.

**-1 is right.** Suppose that no open column is reached. Let R be the reached rows and C the reached columns. All columns in C are full, and all their squares are in rows of R. In all other columns, the rows of R have chosen everything. So these rows already have as many squares as they can ever get. But one of them needs more. [[cses-grid-puzzle-i|Grid Puzzle I]] shows this argument with an example.

**The 20-second version to say to the interviewer:**

> "A choice is the best one if no circle of exchanges brings coins. The empty choice has no circles. If I always flip along a best way, each arrow is worth at most the difference of the two best totals at its ends, and the flipped arrows match it exactly. Around a circle, these differences add up to zero. So no exchange can ever help, and the final choice is the best."

#### Dry run

Example 2. The `gain` values are those at the end of the search. A dash means "not reached".

| Round | `gain` of rows 1, 2, 3 | `gain` of columns 1, 2, 3 | Best way | Brings | Total |
|---|---|---|---|---|---|
| 1 | 0, 0, 0 | 8, 5, 9 | row 2, column 3 | 9 | 9 |
| 2 | 0, −3, 0 | 5, 5, 6 | row 1, column 3 | 6 | 15 |
| 3 | 0, −3, 0 | 5, 5, 6 | row 3, column 3, row 2, column 1 | 6 − 9 + 8 = 5 | 20 |
| 4 | −2, −5, 0 | 3, 3, 4 | row 3, column 1, row 2, column 3, row 1, column 2 | 3 − 8 + 9 − 6 + 5 = 3 | 23 |

In round 3, column 3 has the largest value, 6, but it is full. Columns 1 and 2 both have 5, and the first one is taken. The grids between the rounds:

```text
round 1     round 2     round 3     round 4
. . .       . . X       . . X       . X .
. . X       . . X       X . .       . . X
. . .       . . .       . . X       X . X
9           15          20          23
```

Notice row 2. It takes column 3, moves to column 1, and moves back again. The method doesn't mind being wrong for a while.

#### Java code

```java title="Approach 3: always the best way for one more square (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.Arrays;

public class Main {
    static final int NEVER = Integer.MIN_VALUE;             // "not reached"

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in);
        int[] rowNeed = new int[n], colNeed = new int[n];   // how many squares each row and column still needs
        int[][] coins = new int[n][n];
        for (int i = 0; i < n; i++) rowNeed[i] = read(in);
        for (int j = 0; j < n; j++) colNeed[j] = read(in);
        for (int i = 0; i < n; i++) {
            for (int j = 0; j < n; j++) coins[i][j] = read(in);
        }

        boolean[][] chosen = new boolean[n][n];
        int[] gain = new int[2 * n];                        // node i = row i, node n + j = column j
        int[] cameFrom = new int[2 * n];
        int left = 0, total = 0;
        for (int need : rowNeed) left += need;
        for (; left > 0; left--) {
            // 1. The best way from the rows that need a square to every other row and column.
            for (int i = 0; i < n; i++) gain[i] = rowNeed[i] > 0 ? 0 : NEVER;
            Arrays.fill(gain, n, 2 * n, NEVER);
            Arrays.fill(cameFrom, -1);                      // -1 = a way starts here
            boolean changed = true;
            while (changed) {
                changed = false;
                for (int i = 0; i < n; i++) {
                    if (gain[i] == NEVER) continue;
                    for (int j = 0; j < n; j++) {           // row i chooses a free square
                        if (!chosen[i][j] && gain[i] + coins[i][j] > gain[n + j]) {
                            gain[n + j] = gain[i] + coins[i][j];
                            cameFrom[n + j] = i;
                            changed = true;
                        }
                    }
                }
                for (int i = 0; i < n; i++) {
                    for (int j = 0; j < n; j++) {           // row i gives a chosen square back
                        if (chosen[i][j] && gain[n + j] != NEVER && gain[n + j] - coins[i][j] > gain[i]) {
                            gain[i] = gain[n + j] - coins[i][j];
                            cameFrom[i] = n + j;
                            changed = true;
                        }
                    }
                }
            }
            // 2. The best column that still needs a square.
            int end = -1;
            for (int j = 0; j < n; j++) {
                if (colNeed[j] > 0 && gain[n + j] != NEVER && (end == -1 || gain[n + j] > gain[end])) end = n + j;
            }
            if (end == -1) {
                System.out.println(-1);
                return;
            }
            // 3. Flip every square on the way.
            total += gain[end];
            colNeed[end - n]--;
            int v = end;
            for (; cameFrom[v] != -1; v = cameFrom[v]) {
                int row = Math.min(v, cameFrom[v]), col = Math.max(v, cameFrom[v]) - n;
                chosen[row][col] = !chosen[row][col];
            }
            rowNeed[v]--;                                   // v is the row where the way starts
        }
        StringBuilder out = new StringBuilder().append(total).append('\n');
        for (boolean[] row : chosen) {
            for (boolean x : row) out.append(x ? 'X' : '.');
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

**O(F · n³)**, where F is the number of squares to choose, at most n².

- There is one round per square, so F rounds, and one more that fails if the answer is -1.
- A best way has at most 2n − 1 arrows, and a pass follows it for two arrows. So a search has at most n + 1 passes.
- Each pass looks at n² squares twice.

With the limits, this is 2,500 · 51 · 5,000 = 6.4 · 10^8 looks. At a rough 10^8 simple steps per second, that would be too slow. But long ways are rare. In the official tests, I counted at most 5,067 passes in total, about 2.5 · 10^7 looks. In 40 grids that I built to make it slow, all with n = 50, the most was 12,099 passes, about 6 · 10^7 looks. If I need a guarantee, Approach 4 gives one.

#### Space complexity

**O(n²)** for the coins and the choice, and O(n) for `gain` and `cameFrom`.

#### The bridge to the next approach

> "A round needs several passes, because a value can be improved again after it was used. Dijkstra's method handles every node only once, but it needs steps that never improve the total. The proof has given me that: arrow ≤ g[v] − g[u]. So if I measure each node against its best total from the last round, each arrow *loses* something or is neutral. The loss is g[v] − g[u] − arrow, and that's never negative. I look for the way with the smallest loss."

### Approach 4: Dijkstra with levels (guaranteed bound)

#### What I say out loud

> "Each node gets a level: its best total from the round before. The loss of an arrow is level of the end, minus level of the start, minus the coins it brings. That's never negative. So I run Dijkstra on the losses. There are only 100 nodes, and nearly every pair of a row and a column has an arrow, so I search the next node with a loop instead of a heap."

#### Intuition

The levels are also called **potentials**. Here are all arrows of Example 2 before round 4. The levels are 0, −3, 0 for the rows and 5, 5, 6 for the columns, as found in round 3.

```text
arrow                 brings    level(end) - level(start)    loss
row 1 -> column 1       +1            5 - 0                    4
row 1 -> column 2       +5            5 - 0                    0
column 3 -> row 1       -6            0 - 6                    0
column 1 -> row 2       -8           -3 - 5                    0
row 2 -> column 2       +4            5 - (-3)                 4
row 2 -> column 3       +9            6 - (-3)                 0
row 3 -> column 1       +3            5 - 0                    2
row 3 -> column 2       +1            5 - 0                    4
column 3 -> row 3       -6            0 - 6                    0
```

Notice that no loss is negative. The way from row 3 over column 1, row 2, column 3 and row 1 to column 2 loses 2 + 0 + 0 + 0 + 0 = 2. The direct step loses 4. The difference is 2, the same as between 3 coins and 1 coin.

Along a way, the levels in the middle cancel out: each is added once and subtracted once. So for a way to v that starts at a row with level 0, the real total is level(v) minus the loss.

#### Algorithm

1. At the start, each row has level 0, and each column the level of its largest square. Then every arrow from a row to a column loses 0 or more.
2. While squares are left:
   - Each row that needs a square starts with the loss `level[row]`. All others are not reached.
   - Repeat: take the node with the smallest loss that is not done, mark it as done, and follow its arrows. Stop when no reached node is left.
   - Lower the level of each done node by its loss. Now it is the real total of the best way.
   - Take the open column with the largest level. If there is none, print -1.
   - Add the level to the total and flip the squares, as in Approach 3.
3. Print the total and the grid.

#### Why it is correct

**No loss is negative.** At the start, this holds by the choice of the levels. After a round, the levels of the reached nodes are the best totals g of this round. Approach 3 has shown that arrow ≤ g[v] − g[u] for all arrows between reached nodes, also after the flip. So [[a8-dijkstra|Dijkstra's method]] is right: the smallest loss that is left can't get smaller later.

**The start value.** A way that starts at row r begins with the total 0. Compared with the level of r, that is a loss of `level[r]` − 0. From there on, every step adds its own loss. At node v, the sum is level(v) − total. So the smallest loss belongs to the largest total.

**Nodes that are not reached** can be ignored for good. A flip creates arrows only between reached nodes. So such a node is not reached in any later round either.

#### Dry run

Example 2.

| Round | Losses of rows 1, 2, 3 and columns 1, 2, 3 | New levels | Way ends at | Brings | Total |
|---|---|---|---|---|---|
| 1 | 0 0 0, 0 0 0 | 0 0 0, 8 5 9 | column 3 | 9 | 9 |
| 2 | 0 3 0, 3 0 3 | 0 −3 0, 5 5 6 | column 3 | 6 | 15 |
| 3 | 0 0 0, 0 0 0 | 0 −3 0, 5 5 6 | column 1 | 5 | 20 |
| 4 | 2 2 0, 2 2 2 | −2 −5 0, 3 3 4 | column 2 | 3 | 23 |

The levels are the `gain` values of Approach 3. Here is round 4 in detail:

| Node done | Its loss | What follows |
|---|---|---|
| row 3 | 0 | column 1 gets 0 + 2, column 2 gets 0 + 4 |
| column 1 | 2 | row 2 gets 2 + 0 |
| row 2 | 2 | column 3 gets 2 + 0; column 2 stays at 4, because 2 + 4 is more |
| column 3 | 2 | row 1 gets 2 + 0 |
| row 1 | 2 | column 2 gets 2 + 0 instead of 4 |
| column 2 | 2 | it has no chosen square, so no arrow leads out |

#### Java code

```java title="Approach 4: Dijkstra with levels"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.Arrays;

public class Main {
    static final int FAR = Integer.MAX_VALUE;               // "not reached"

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in);
        int[] rowNeed = new int[n], colNeed = new int[n];   // how many squares each row and column still needs
        int[][] coins = new int[n][n];
        for (int i = 0; i < n; i++) rowNeed[i] = read(in);
        for (int j = 0; j < n; j++) colNeed[j] = read(in);
        for (int i = 0; i < n; i++) {
            for (int j = 0; j < n; j++) coins[i][j] = read(in);
        }

        boolean[][] chosen = new boolean[n][n];
        int[] level = new int[2 * n];                       // node i = row i, node n + j = column j
        for (int i = 0; i < n; i++) {                       // at first: rows 0, columns their largest square
            for (int j = 0; j < n; j++) level[n + j] = Math.max(level[n + j], coins[i][j]);
        }
        int[] loss = new int[2 * n], cameFrom = new int[2 * n];
        int left = 0, total = 0;
        for (int need : rowNeed) left += need;
        for (; left > 0; left--) {
            // 1. Dijkstra: how much less than its level can each node reach?
            for (int i = 0; i < n; i++) loss[i] = rowNeed[i] > 0 ? level[i] : FAR;
            Arrays.fill(loss, n, 2 * n, FAR);
            Arrays.fill(cameFrom, -1);                      // -1 = a way starts here
            boolean[] done = new boolean[2 * n];
            while (true) {
                int v = -1;                                 // the node with the smallest loss that is not done
                for (int w = 0; w < 2 * n; w++) {
                    if (!done[w] && loss[w] != FAR && (v == -1 || loss[w] < loss[v])) v = w;
                }
                if (v == -1) break;
                done[v] = true;
                for (int k = 0; k < n; k++) {
                    int w = v < n ? n + k : k;
                    int row = v < n ? v : k, col = v < n ? k : v - n;
                    if (chosen[row][col] == v < n) continue;    // a row uses free squares, a column chosen ones
                    int gain = v < n ? coins[row][col] : -coins[row][col];
                    int d = loss[v] + level[w] - level[v] - gain;   // each step loses 0 or more
                    if (d < loss[w]) {
                        loss[w] = d;
                        cameFrom[w] = v;
                    }
                }
            }
            for (int v = 0; v < 2 * n; v++) if (done[v]) level[v] -= loss[v];   // now the real gain of the best way
            // 2. The best column that still needs a square.
            int end = -1;
            for (int j = 0; j < n; j++) {
                if (colNeed[j] > 0 && done[n + j] && (end == -1 || level[n + j] > level[end])) end = n + j;
            }
            if (end == -1) {
                System.out.println(-1);
                return;
            }
            // 3. Flip every square on the way.
            total += level[end];
            colNeed[end - n]--;
            int v = end;
            for (; cameFrom[v] != -1; v = cameFrom[v]) {
                int row = Math.min(v, cameFrom[v]), col = Math.max(v, cameFrom[v]) - n;
                chosen[row][col] = !chosen[row][col];
            }
            rowNeed[v]--;                                   // v is the row where the way starts
        }
        StringBuilder out = new StringBuilder().append(total).append('\n');
        for (boolean[] row : chosen) {
            for (boolean x : row) out.append(x ? 'X' : '.');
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

**O(F · n²)**, at most O(n⁴). In one round, each of the 2n nodes is done at most once. For each, I look at 2n nodes to find it, and at n squares. That is about 100 · 150 = 15,000 looks per round at most, and 2,500 rounds make 3.75 · 10^7. At a rough 10^8 simple steps per second, this is under half a second, whatever the coins are.

A heap wouldn't help here. The graph has n² arrows for 2n nodes, so a heap version costs O(n² log n) per round in the worst case.

#### Space complexity

**O(n²)** for the coins and the choice, and O(n) for the levels, the losses and the marks.

## 5. Comparison table

n = number of rows and columns, F = number of squares to choose (at most n²), S = number of circles. No approach depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Try every valid choice | exponential | exponential, at most O(2^(n²)) | O(n²), calls n² + n + 1 deep |
| 2. Any choice, then circles | O(n³ · (S + 1)), S was at most 300 in my tests | O(n³ · (S + 1)), S only bounded by the coins that can be gained | O(n²) |
| 3. Best way for one more square | O(F · n²) times the passes per round, usually few | O(F · n³) | O(n²) |
| 4. Dijkstra with levels | O(F · n²) | O(F · n²) | O(n²) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Try every valid choice | Needs no theory | Hopeless from about n = 6 on | As a reference for tests |
| 2. Any choice, then circles | Shows why a choice is the best; can improve a given choice; finds -1 at once | No good bound for the number of circles; two different parts | If a valid choice exists already and the coins have changed |
| 3. Best way for one more square | One idea for everything; the total is right after each round | The proved bound is above the time limit, although real inputs stay far below it | The answer in an interview |
| 4. Dijkstra with levels | A proved bound that fits into the limit | Levels are one more thing to explain and to get wrong | If you need a guarantee, or n is larger |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. It is Bellman-Ford in a loop, on a graph that is stored in the grid itself. Say openly that the proved bound is 6.4 · 10^8 looks and that you expect far fewer passes. Then name Approach 4 as the version with a guarantee.

**Is it optimal?** No. Approach 4 has a better bound, and there are faster methods in research. For n = 50, that isn't needed.

**When another one is better in practice:** Approach 4, if the inputs could be made by an opponent. Approach 2, if you already have a valid plan and a few values change: some circles repair it, and you don't start from zero.

**Where to stop:** after Approach 3 and a clear explanation of the levels. Write Approach 4 if the interviewer asks for the guarantee and there is time.

## 7. Interview script: code it and test it

### What I say while coding

> "I number the rows 0 to n − 1 and the columns n to 2n − 1. An arrow always joins a row and a column. So from two neighbours on the way, the smaller number is the row, and the larger one minus n is the column."

> "I don't store arrows. `chosen[i][j]` tells me the direction: false means row to column with plus, true means column to row with minus."

> "Rows that need a square start with 0. All other nodes are `NEVER`. I must check for `NEVER` before I subtract coins, or the number wraps round and becomes very large."

> "At the end, only a column that still needs a square counts. A full column may have a larger gain, but the way can't stop there."

> "The loop back ends at a node with `cameFrom` −1. That's the row where the way starts, and I lower its need after the loop."

### Testing out loud

**A normal case, Example 2:** the rounds bring 9, 6, 5 and 3. It prints `23`, `.X.`, `..X`, `X.X`. The squares have 5 + 9 + 3 + 6 = 23 coins. Correct.

**Example 1:** the rounds bring 9, 8, 5, 5, 4 and 1. It prints `32`, `.....`, `..X..`, `.XX.X`, `XX...`, `.....`. This is the CSES output. Correct.

**Equal sums, no choice, Example 3:** six rounds succeed. In the seventh, row 1 needs a third square. Rows 1 and 2 and column 3 are reached, and column 3 is full. It prints `-1`, not the 26 coins collected so far. Correct.

**n = 1:** `0` / `0` / `7` has no round and prints `0` and `.`. `1` / `1` / `7` prints `7` and `X`. Correct.

**All counts 0, n = 2:** it prints `0`, `..`, `..`. Correct.

**No coins at all, `2` / `1 1` / `1 1` with four zeros:** both rounds bring 0. It prints `0`, `X.`, `.X`. A gain of 0 is not the same as "not reached". Correct.

**All counts n, `2` / `2 2` / `2 2` / `1 2` / `3 4`:** the rounds bring 4, 3, 2 and 1. It prints `10`, `XX`, `XX`. Correct.

**The largest total, n = 50, all counts 50 and 1000 coins everywhere:** it prints `2500000`. Correct.

**Official tests:** Approaches 2, 3 and 4 pass all 8 CSES tests stored with this site. I ran Approach 1 only on the one with n = 5, and it passes. My test program adds up the coins of the printed squares and then searches for a circle that brings more.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 4 min | Exact counts, equal sums are not enough |
| By hand | 5 min | Example 2: 19 with the richest squares, 23 is the best |
| First idea | 2 min | All choices, and why that explodes |
| Exchanges | 7 min | Rows and columns as nodes, plus and minus |
| Best way per round | 6 min | Why no circle ever brings coins |
| Code | 10 min | Two loops per pass, the end, the way back |
| Test | 5 min | Example 2 round by round, Example 3 |
| Challenges and follow-ups | 6 min | The time bound, levels |

**Where the time should go:** into the graph. When it's settled what an arrow in each direction means, the rest is a known method.

**If you get stuck:**

1. Compare two grids for Example 2, and mark added and removed squares with plus and minus. The plus and minus signs lead you from row to column and back.
2. If you can't prove the best-way rule, present Approach 2: "as long as an exchange helps, do it". Its proof is easier.
3. If the idea of a flow is unfamiliar, solve the problem without coins first. The same ways appear there, without numbers.

## 9. Interviewer challenges

### About the idea

#### Why is it not enough to swap two rows and two columns?

**What they are testing:** whether you have checked your exchange idea with a real example.

**How to reason:** look for a grid where three rows have to move at the same time.

**What I say:** "In Example 2, the choice `..X`, `X..`, `.XX` has 21 coins. No swap of four squares improves it. But the best choice has 23, and it differs in six squares. Row 3 moves to column 1, row 2 to column 3, and row 1 to column 2. Any two of these moves alone break a count. So I have to allow circles of any length."

**Nuance:** without coins, four squares are enough for the proof in Grid Puzzle I. There, only the counts matter, and any two rows can be compared directly.

#### Must you end at the column with the largest gain?

**What they are testing:** how well you understand which part of the proof needs the best way.

**How to reason:** the invariant uses the best way *to its end*. Does it say anything about which end?

**What I say:** "For the final answer, no. The proof needs a best way to the column that I choose, but any open column will do, because all of them must be filled in the end. With the largest gain, I get something more: after every round, I have the most coins for that number of squares."

**Nuance:** I tested a version that takes the first open column. It gave the same totals on 200 random grids with n at most 3. But a way that isn't the best one *to its column* breaks the method.

### About the program

#### Your bound is 6.4 · 10^8 steps for one second. Why do you still suggest this?

**What they are testing:** honesty about worst cases, and a plan B.

**How to reason:** separate what is proved from what is measured. What would make every round slow?

**What I say:** "The bound assumes 51 passes in each of 2,500 rounds. A round is that slow only if the best way runs through nearly all rows and columns, and my loop meets the arrows in a bad order. In the official tests, the most is 5,067 passes in total, so about two per round. I also tried to build bad grids and reached 12,099. If a guarantee is needed, Dijkstra with levels takes at most 3.75 · 10^7 looks."

**Nuance:** a measurement on some inputs is not a proof. I would say that in the interview, too.

#### Why can you use Dijkstra, although giving back a square costs coins?

**What they are testing:** whether you know what Dijkstra needs, and what the levels do.

**How to reason:** Dijkstra needs step costs that are never negative. Which number has this property here?

**What I say:** "I don't run it on the coins, but on the losses. The level of a node is its best total from the last round. No arrow can bring more than the difference of the two levels, or the level would have been larger. So each loss is 0 or more. And all ways to the same column are shifted by the same amount, so the best one stays the best."

**Nuance:** the first round has no "last round". So I set the level of each column to its largest square. 1000 for each column would work too, since no square has more.

## 10. Follow-up questions the interviewer might ask

**"I want the fewest coins instead."**
Replace each c by 1000 − c. The number of chosen squares is always F, so the smallest total becomes the largest one. The answer is 1000 · F minus the result. The time stays the same.

**"The counts are upper limits, and squares may have negative values."**
Stop as soon as the best way brings less than 0. The gains never grow from round to round when I always end at the best column, so later rounds wouldn't help either. The needs that are left are allowed now. O(F · n³) time and O(n²) space, as before.

**"Some squares are blocked."**
Leave out their arrows. A blocked square is never an arrow in either direction. The proof doesn't change. In Approach 2, the first choice can't come from the "largest need" rule any more. It needs a flow without coins.

**"Every row and every column needs exactly one square."**
That's an assignment of n rows to n columns. See [[cses-task-assignment|Task Assignment]], where n is up to 200. Approach 4 has F = n rounds then, so O(n³) time.

**"One value changes. Do you have to start again?"**
No. Keep the final choice, and run the circle search of Approach 2. If only one square has changed, each circle that brings coins must use this square, or it would have existed before. One best circle through it is enough, so one search from one end of the square to the other does it. O(n³) with Bellman-Ford.

**"A square can be chosen several times, up to u times."**
Store a number per square instead of true or false. Choosing is possible below u, and giving back above 0. On a way, send as many units as fit at once. There are at most F rounds, where F is the sum of the counts.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Taking the richest square that fits.** Example 2 gives 19 instead of 23. The same happens if the steps back are left out of Approach 3 (verified). For Example 1, this happens to give the right 32, so test with more than the example.
- **Trusting swaps of four squares.** They get stuck at 21 in Example 2.
- **Believing that equal sums make a choice possible.** Example 3 has the sum 7 twice and prints `-1`.
- **Printing -1 for a total of 0.** A grid without coins has the answer 0 and a valid choice.

### Implementation mistakes

> [!MISTAKE] Subtracting coins from "not reached"
> Without the checks for `NEVER`, the smallest `int` minus some coins becomes a huge positive number. For Example 3, the program then finds a way that doesn't exist, and stops with an `ArrayIndexOutOfBoundsException` (verified). Examples 1 and 2 still give the right output.

- **Giving a square back for free.** If a step back costs nothing, a circle can bring coins for ever. The search for Example 2 never ends then (verified).
- **Starting from every row.** If full rows also start with 0, they get too many squares. Example 2 then prints `28` with the grid `.XX`, `X.X`, `...` (verified).
- **Replacing the level instead of lowering it.** With `level[v] = -loss[v]` in Approach 4, Example 2 gives `10` (verified). The loss is only the change since the last round.
- **Leaving the last column unchecked.** The end must be a column that still needs a square *and* was reached. Without the second test, Example 3 ends with an exception instead of `-1` (verified).

## 12. Pattern recognition

**The pattern:** minimum-cost flow on a grid. Rows send units to columns, each square lets one unit through, and its value is the profit.

**Signals in the problem statement:**

- Exact counts for both rows and columns, and a value for each square.
- "Choose pairs", where each side has a limit: workers and shifts, students and courses.
- The best square now can block a better plan later, and a small exchange repairs it.
- Small limits such as n = 50 with only a few thousand squares.

**Related problems in this list:**

- [[cses-grid-puzzle-i|Grid Puzzle I]]: the same grid without coins, where a simple rule is enough.
- [[cses-task-assignment|Task Assignment]]: one square per row and column.
- [[cses-parcel-delivery|Parcel Delivery]]: the same method in a network of cities.
- [[cses-distinct-routes-ii|Distinct Routes II]]: several routes that together use as few teleporters as possible.
- [[cses-coin-grid|Coin Grid]]: rows and columns as two sides of a graph, without values.

**Takeaway:** choosing a square is a step from its row to its column, and giving it back is the reverse step with the opposite sign. Then "always the best way" finds the best choice.

## 13. 60-second revision card

**Key insight:** build the choice one square at a time. The best way from an open row to an open column may give squares back, and it includes every useful repair.

**Invariant:** after each round, no circle of exchanges brings more coins.

**Complexity:** O(F · n³) with Bellman-Ford, O(F · n²) with Dijkstra and levels, for F ≤ n² chosen squares. O(n²) space.

**Code skeleton** (here, `arrow[u][v]` stores what the step from u to v brings):

```java title="Grid Puzzle II: always the best way"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), left = 0, total = 0, never = Integer.MIN_VALUE;
        int[] need = new int[2 * n];                        // rows 0..n-1, columns n..2n-1
        for (int v = 0; v < 2 * n; v++) need[v] = read(in);
        for (int i = 0; i < n; i++) left += need[i];
        int[][] arrow = new int[2 * n][2 * n];              // the gain of an arrow, never = no arrow
        for (int[] list : arrow) java.util.Arrays.fill(list, never);
        for (int i = 0; i < n; i++) for (int j = n; j < 2 * n; j++) arrow[i][j] = read(in);
        for (; left > 0; left--) {
            int[] gain = new int[2 * n], from = new int[2 * n];
            for (int v = 0; v < 2 * n; v++) gain[v] = v < n && need[v] > 0 ? 0 : never;
            for (boolean changed = true; changed; ) {
                changed = false;
                for (int u = 0; u < 2 * n; u++) {
                    for (int v = 0; v < 2 * n && gain[u] != never; v++) {
                        if (arrow[u][v] == never || gain[u] + arrow[u][v] <= gain[v]) continue;
                        gain[v] = gain[u] + arrow[u][v];
                        from[v] = u + 1;                    // 0 = the way starts here
                        changed = true;
                    }
                }
            }
            int v = -1;
            for (int j = n; j < 2 * n; j++) if (need[j] > 0 && gain[j] != never && (v < 0 || gain[j] > gain[v])) v = j;
            if (v < 0) {
                System.out.println(-1);
                return;
            }
            total += gain[v];
            need[v]--;
            for (; from[v] > 0; v = from[v] - 1) {
                int u = from[v] - 1;
                arrow[v][u] = -arrow[u][v];                 // turn the arrow round
                arrow[u][v] = never;
            }
            need[v]--;
        }
        StringBuilder out = new StringBuilder().append(total).append('\n');
        for (int i = 0; i < n; i++) {
            for (int j = n; j < 2 * n; j++) out.append(arrow[i][j] == never ? 'X' : '.');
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

**Main traps:**

- Check "not reached" before adding or subtracting.
- Only rows with a need start, and only columns with a need end a way.
- Giving back costs the coins of the square.
- Equal sums don't rule out -1.

**What to say in one breath:** "Rows and columns are nodes. A free square is an arrow to its column with plus its coins, a chosen one an arrow back with minus. For each square I need, I take the best way from an open row to an open column and flip it. No circle of exchanges ever brings coins, so the result is the best. If there's no way, it's -1."
