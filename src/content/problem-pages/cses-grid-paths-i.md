---
problemId: cses-grid-paths-i
title: Grid Paths I
source: cses
sourceUrl: https://cses.fi/problemset/task/1638
difficulty: easy
patterns: [dp, grid-dp, 2d-dp, memoization, counting]
relatedLessons: [a11-grid-dp, a11-2d-dp, a11-memoization, a11-tabulation, a2-matrix, a1-recursion]
companies: []
timeToSolve: 25
---

## 1. Problem restatement

You get a square grid with n rows and n columns. Each square is empty (`.`) or has a trap (`*`). You start in the upper-left square and want to get to the lower-right square. Each move goes one square to the right or one square down. You may never stand on a trap. Count the different paths, and print this count modulo 10^9 + 7.

**Example 1** (the CSES example)

```text
Input        Output
4            3
....
.*..
...*
*...
```

Why: two paths pass below the trap in the second row, and one passes above it. Section 3 draws all three.

**Example 2** (an extra example)

- Input: a 2 × 2 grid with the rows `*.` and `..`
- Output: `0`
- Why: the start square itself has a trap, so no path can begin.

**What the problem statement guarantees**

- 1 ≤ n ≤ 1000.
- Each of the n lines has n characters, `.` or `*`.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. It is a good first problem of its kind, and many later grid problems use the same idea. This page explains that idea from the beginning.

**How to practise**

1. Set a timer for 25 minutes and talk out loud.
2. Draw the example grid on paper and find the three paths with your finger.
3. Write into each square in how many ways you can get there. Start at the upper left.
4. Say where the number in a square comes from. Then say what you write into a square with a trap.
5. Write the code, and test it with a trap on the start and with a trap on the end.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> You are standing on some square. Where were you one move ago? There are at most two possible squares.

> [!HINT] Hint 2: the kind of tool you need
> Do not follow whole paths. Many of them meet in the same square, and from the count's point of view it does not matter how they got there. Give each square one number and work it out once.

> [!HINT] Hint 3: almost the whole plan
> The start gets a 1, unless it has a trap. Go through the grid row by row, from left to right. A trap gets 0. Every other square gets the number above it plus the number to its left, modulo 10^9 + 7; a neighbour outside the grid counts as 0. The answer is the number in the last square.

**Check yourself before revealing the walkthrough**

- [ ] The example gives 3, not 4 and not 10
- [ ] A grid of size 1 gives 1 if it is empty and 0 if it has a trap
- [ ] An empty grid of size 18 gives 333606206
- [ ] An empty grid of size 1000 gives 965601742 within a second
- [ ] I can say why the numbers I need are ready when I need them

## 3. Interview script: understand the problem (≈3 min)

**Me:** I count paths from the upper-left to the lower-right corner, moving right or down, without touching a trap. Can the start or the end have a trap?

**Interviewer:** What does the statement say?

**Me:** It doesn't exclude it. So it can happen, and then there is no path: the answer is 0.

**Interviewer:** Good. Go on.

**Me:** Two paths are different if they visit different squares at some point?

**Interviewer:** Yes.

**Me:** Let me draw the example. I number rows and columns from 0. `S` is the start, `E` the end, and `o` marks the squares of a path.

```text
     path 1        path 2        path 3
    0 1 2 3       0 1 2 3       0 1 2 3
0   S o o .       S . . .       S . . .
1   . * o .       o * . .       o * . .
2   . . o *       o o o *       o o . *
3   * . o E       * . o E       * o o E
```

**Me:** There are three. All of them enter the end from the left, because the square above it, (2, 3), has a trap. So the number for the end is the number for its left neighbour. That's a hint about how to count.

**Me:** How big is the grid?

**Interviewer:** Up to 1000 by 1000, one second.

**Me:** Then I can afford some work for each of the million squares. But I can't walk every path. An empty grid of size 1000 has a number of paths with 600 digits.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ n ≤ 1000 | At most 10^6 squares. A constant number of steps for each square is fast. |
| Only right and down | A path never comes back to a square. This gives an order in which the squares can be worked out. |
| Print the result modulo 10^9 + 7 | I reduce after each addition, so an `int` is enough. |
| Time limit 1 s | Reading 10^6 characters should be done line by line, not with `Scanner` character by character. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| The start or the end may have a trap | I check for a trap before I give the start its 1. |
| Paths are different if their squares differ | Each path has its own sequence of moves, so I can count sequences of moves. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The grid lines contain only `.` and `*`, without spaces between them | I read a line and take its characters directly. |
| For n = 1 an empty grid has one path | The start is the end. The path has no moves, and it still counts. The CSES tests agree: the answer is 1. |

### Edge cases I will keep in mind

- One square, empty: the answer is 1.
- One square with a trap: the answer is 0.
- A trap on the start, or a trap on the end.
- A trap on the border: everything behind it in that row or column is cut off from this side.
- Large empty grids, where the true count is far above the modulus.

## 4. Think out loud: from first idea to best solution

> "I ask for the last move. I came to this square from above or from the left. So the number of ways to a square is the sum of two other such numbers. As a recursion this is right, but it does the same squares again and again. There are only n² squares, so I store one number for each. Then I fill these numbers row by row with two loops. And in the end I see that one row of numbers is enough."

This is **dynamic programming**: solve each smaller question once, store it, and build the big answer from the stored ones. [[cses-dice-combinations|Dice Combinations]] introduces the words that belong to it. There, one number (the sum) described a question. Here I need two numbers, the row and the column. Such a description of one question is called a **state**. In grid problems the state is very often "the cell I'm on".

I write (r, c) for the cell in row r and column c, both counted from 0.

### Approach 1: Ask for the last move of every path (too slow)

#### What I say out loud

> "Let ways(r, c) be the number of paths from the start to the cell (r, c). The last move came from above or from the left. So ways(r, c) = ways(r − 1, c) + ways(r, c − 1). A cell outside the grid or with a trap has 0 ways. The start has 1 way: don't move."

#### Intuition

I use a smaller grid for the picture, with a trap in the upper-right corner.

```text
    0 1 2
0   S . *
1   . . .
2   . . E
```

An arrow goes from a cell to the cells it asks. Questions to cells outside the grid are left out.

```mermaid title="The calls of ways(2,2), without calls outside the grid"
flowchart TD
    A["ways(2,2) = 5"] -->|above| B["ways(1,2) = 2"]
    A -->|left| C["ways(2,1) = 3"]
    B -->|above| D["ways(0,2): trap, 0"]
    B -->|left| E["ways(1,1) = 2"]
    E -->|above| F["ways(0,1) = 1"]
    E -->|left| G["ways(1,0) = 1"]
    F -->|left| H["ways(0,0) = 1"]
    G -->|above| I["ways(0,0) = 1"]
    C -->|above| J["ways(1,1) = 2, again, with the same calls below"]
    C -->|left| K["ways(2,0) = 1"]
    K -->|above| L["ways(1,0) = 1, again"]
    L -->|above| M["ways(0,0) = 1"]
```

Notice the cell (1, 1). Both neighbours of the end ask for it, and the whole tree below it is built twice. In a larger grid this happens on every level.

#### Algorithm

1. If (r, c) is outside the grid or has a trap, return 0.
2. If (r, c) is the start, return 1.
3. Return `ways(r - 1, c) + ways(r, c - 1)`, modulo 10^9 + 7.
4. Print `ways(n - 1, n - 1)`.

The order of the first two steps matters. If the start has a trap, step 1 must win.

#### Why it is correct

- **Nothing is missing:** a path to a cell that is not the start has a last move. It came from above or from the left, since only moves down and right exist.
- **Nothing is counted twice:** a path has only one last move, so it is in only one of the two groups. Different paths to the neighbour stay different after the same last move.
- **Traps:** no path may stand on a trap, so the number of ways to get there is 0. A path that would continue from there is not counted, because it would need this 0.
- **Why the start has 1:** the path without any move. If it were 0, all sums would be 0.
- **It ends:** each call has a smaller r + c.

#### Dry run

The CSES example. These are the calls in the first two levels.

| Call | What it asks | Returns | Calls in total for it |
|---|---|---|---|
| `ways(3, 3)` | `ways(2, 3)` and `ways(3, 2)` | 0 + 3 = 3 | 27 |
| `ways(2, 3)` | nothing, it has a trap | 0 | 1 |
| `ways(3, 2)` | `ways(2, 2)` and `ways(3, 1)` | 2 + 1 = 3 | 25 |
| `ways(2, 2)` | `ways(1, 2)` and `ways(2, 1)` | 1 + 1 = 2 | 15 |
| `ways(3, 1)` | `ways(2, 1)` and `ways(3, 0)` | 1 + 0 = 1 | 9 |

It prints `3`. Notice that `ways(2, 1)` is asked in the last two rows. It is worked out twice.

#### Java code

```java title="Approach 1: ask for the last move (only for small grids)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    static final int MOD = 1_000_000_007;
    static String[] grid;

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        int n = Integer.parseInt(in.readLine().trim());
        grid = new String[n];
        for (int r = 0; r < n; r++) grid[r] = in.readLine();
        System.out.println(ways(n - 1, n - 1));
    }

    /** The number of paths from the start to the cell (r, c), modulo MOD. */
    static int ways(int r, int c) {
        if (r < 0 || c < 0 || grid[r].charAt(c) == '*') return 0;   // nobody can stand here
        if (r == 0 && c == 0) return 1;                             // the path without moves
        return (ways(r - 1, c) + ways(r, c - 1)) % MOD;             // came from above, or from the left
    }
}
```

#### Time complexity

**Exponential in n.** The worst case is an empty grid. Each path ends in its own call for the start, so there are at least as many calls as paths.

I counted the calls for empty grids: 363 for n = 5, 272,271 for n = 10 and 59,431,999 for n = 14. For n = 20 there are 35,345,263,800 paths. At a rough 10^8 simple steps per second, that is already several minutes. For n = 1000 there is no hope.

#### Space complexity

**O(n)** for the call stack. A chain of calls is at most 2n − 2 moves long, because each call goes one move back.

#### The bridge to the next approach

> "What is repeated? The question for the same cell. An empty grid with n = 14 needs 59 million calls, but it has only 196 cells. The answer for a cell depends on nothing except the cell: the traps don't change, and it doesn't matter who asks. So I'll store it."

### Approach 2: Remember each cell

#### What I say out loud

> "I keep the recursion and add a table `memo` with one place for each cell. Before I work out a cell, I look into the table. As the sign for 'not known yet' I need a value that is never a result. Zero is a possible result here, so I take −1."

#### Intuition

Storing the results of a recursion is called **[[a11-memoization|memoization]]**. Each cell with its two questions is worked out at most once. Later questions for the same cell are answered by reading.

The choice of −1 is important. Suppose I took 0 for "unknown", as people often do because a new Java array is full of zeros. Then a cell with 0 ways would look unknown for ever, and it would be worked out again at each question. The result would still be right, but the program would be slow again.

#### Algorithm

1. Fill `memo` with −1.
2. `remember(r, c)`: outside or trap gives 0, the start gives 1.
3. If `memo[r][c]` is not −1, return it.
4. Otherwise compute the sum as before, store it, and return it.

#### Why it is correct

It is the calculation from Approach 1. A value is stored only after both questions below it are answered, so a stored value is always complete. And the answer for a cell never changes while the program runs.

#### Dry run

The CSES example. The program asks above first, so it runs up and to the left before the first value is stored. This is the order in which cells are finished.

| Cell finished | Above + left | Stored |
|---|---|---|
| (0, 1) | outside 0 + start 1 | 1 |
| (0, 2) | outside 0 + 1 | 1 |
| (1, 2) | 1 + trap 0 | 1 |
| (1, 0) | start 1 + outside 0 | 1 |
| (2, 0) | 1 + outside 0 | 1 |
| (2, 1) | trap 0 + 1 | 1 |
| (2, 2) | 1 + 1 | 2 |
| (3, 1) | **1 read** for (2, 1) + trap 0 | 1 |
| (3, 2) | 2 + 1 | 3 |
| (3, 3) | trap 0 + 3 | 3 |

Notice the row for (3, 1). The value of (2, 1) was stored two rows earlier, and here it is only read. There are 21 calls instead of 27, and the program prints `3`.

#### Java code

```java title="Approach 2: remember each cell"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.Arrays;

public class Main {
    static final int MOD = 1_000_000_007;
    static final int UNKNOWN = -1;
    static String[] grid;
    static int[][] memo;

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        int n = Integer.parseInt(in.readLine().trim());
        grid = new String[n];
        for (int r = 0; r < n; r++) grid[r] = in.readLine();
        memo = new int[n][n];
        for (int[] row : memo) Arrays.fill(row, UNKNOWN);
        System.out.println(remember(n - 1, n - 1));
    }

    /** The number of paths from the start to (r, c), modulo MOD. Works out each cell once. */
    static int remember(int r, int c) {
        if (r < 0 || c < 0 || grid[r].charAt(c) == '*') return 0;
        if (r == 0 && c == 0) return 1;
        if (memo[r][c] == UNKNOWN) {
            memo[r][c] = (remember(r - 1, c) + remember(r, c - 1)) % MOD;
        }
        return memo[r][c];
    }
}
```

#### Time complexity

**O(n²).** Each of the n² cells is worked out at most once, and asks two questions. In an empty grid that makes 2n² − 1 calls: 199 for n = 10, and 1,999,999 for n = 1000.

#### Space complexity

**O(n²)** for the table and **O(n)** for the call stack. In the largest empty grid, 1,999 calls are open at the same time. With JDK 17 and default settings on my computer this works. The limit depends on the JVM and its settings.

#### The bridge to the next approach

> "Time is fine now. But I still have a recursion that runs back to the start before it computes anything. I know which cells a cell needs: the one above and the one to the left. If I go through the grid row by row, from left to right, both are always done before I arrive. Then two loops are enough."

### Approach 3: Fill the grid row by row (recommended)

#### What I say out loud

> "`ways[r][c]` is the number of paths from the start to the cell (r, c). A trap gets 0. The start gets 1. Every other cell gets the number above plus the number to the left. I go row by row, so both are final when I read them. The answer is in the last cell."

#### Intuition

Filling a table in a fixed order, without recursion, is called **[[a11-tabulation|tabulation]]**. The picture shows the moment in which the cell (3, 2) of the example is filled.

```text
         c = 0    1    2    3
r = 0        1    1    1    1
r = 1        1    *    1    2
r = 2        1    1   [2]   *        [2]  the number above
r = 3        *   [1]   ?    .        [1]  the number to the left

                       ? = 2 + 1 = 3
```

Notice that everything above the current row and everything to the left in the current row is already filled. The two numbers that I need are always in this finished part. Cells further back are not read again.

A table like this is designed by answering five questions:

| Question | Answer here |
|---|---|
| What does one entry mean? | `ways[r][c]`: the number of paths from the start to (r, c) |
| Which choice comes last? | The last move, from above or from the left |
| How do I combine the choices? | Add, since the two groups have no path in common |
| Which entries are known at the start? | The start has 1, traps have 0 |
| In which order do I fill it, and where is the answer? | Row by row, left to right; the answer is `ways[n - 1][n - 1]` |

#### Algorithm

1. Read the grid. Make an n × n table `ways`, full of zeros.
2. Go through the rows from top to bottom, and through each row from left to right.
3. Trap: leave the 0. Start: write 1.
4. Any other cell: add the number above, if there is a row above, and the number to the left, if there is a column to the left. Reduce modulo 10^9 + 7.
5. Print the number in the last cell.

#### Why it is correct

**Invariant:** when the loops arrive at (r, c), all cells in earlier rows, and all earlier cells in row r, hold the right number (modulo 10^9 + 7).

- For the start there is nothing before it. It gets 0 with a trap, and 1 without.
- For any other empty cell, each path to it has a last move, from above or from the left. These two groups cover all paths and have none in common. Their sizes are in the finished part of the table. So the sum is right.
- A trap gets 0, and this 0 does the rest: it adds nothing to the cells after it.
- **The modulus:** the remainder of a sum does not change if the summands are replaced by their remainders.

**The 20-second version to say to the interviewer:**

> "Every path to a cell comes from above or from the left, and never from both. So the count for a cell is the sum of the two counts next to it, and a trap has count 0. I go row by row, so both are ready. The start has one way, unless it's a trap. That's one addition for each cell, a million in total."

#### Dry run

The CSES example. Each entry shows the number above plus the number to the left; a dash means outside the grid.

| | c = 0 | c = 1 | c = 2 | c = 3 |
|---|---|---|---|---|
| r = 0 | start: **1** | – + 1 = **1** | – + 1 = **1** | – + 1 = **1** |
| r = 1 | 1 + – = **1** | trap: **0** | 1 + 0 = **1** | 1 + 1 = **2** |
| r = 2 | 1 + – = **1** | 0 + 1 = **1** | 1 + 1 = **2** | trap: **0** |
| r = 3 | trap: **0** | 1 + 0 = **1** | 2 + 1 = **3** | 0 + 3 = **3** |

It prints `3`. Look at (1, 3): it has 2 ways, but both of them end in a dead end, because (2, 3) below it has a trap. The table counts ways to a cell. It does not care whether they can go on.

#### Java code

```java title="Approach 3: fill the grid row by row (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    static final int MOD = 1_000_000_007;

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        int n = Integer.parseInt(in.readLine().trim());

        int[][] ways = new int[n][n];                       // ways[r][c] = paths from the start to (r, c)
        for (int r = 0; r < n; r++) {
            String line = in.readLine();
            for (int c = 0; c < n; c++) {
                if (line.charAt(c) == '*') continue;        // a trap keeps its 0, even on the start
                if (r == 0 && c == 0) {
                    ways[r][c] = 1;                         // the path without moves
                    continue;
                }
                int above = r > 0 ? ways[r - 1][c] : 0;
                int left = c > 0 ? ways[r][c - 1] : 0;
                ways[r][c] = (above + left) % MOD;
            }
        }
        System.out.println(ways[n - 1][n - 1]);
    }
}
```

#### Time complexity

**O(n²).** The two loops visit each of the n² cells once, with at most one addition and one remainder. For n = 1000 that is 10^6 rounds. At a rough 10^8 simple steps per second this is about a hundredth of the time limit. Reading the input is also O(n²).

#### Space complexity

**O(n²)**: one `int` for each cell. For n = 1000 that is 10^6 entries, about 4 MB. The limit is 512 MB. The grid itself does not need to be kept, because each line is used only once.

#### The bridge to the next approach

> "When I fill row r, I read row r − 1 and row r. The rows before that are never read again. So I don't need a table with n rows. Two would do. And if I look closely, one is enough."

### Approach 4: Keep only one row

#### What I say out loud

> "I keep an array `row` with one number for each column. When I arrive at column c, `row[c]` still has the number from the line above, and `row[c − 1]` already has the number of this line. These are exactly the two numbers I need. So the update is `row[c] += row[c − 1]`. For a trap I write 0."

#### Intuition

The array holds two rows at once: the left part is new, the right part is old. Here is the moment in the last row of the example, before column 2 is updated.

```text
column          0     1     2     3
row          [  0  |  1  |  2  |  0  ]
               new   new   old   old
                      |     |
                      left  above         row[2] = 2 + 1 = 3
```

Notice that no number is lost too early. The old value of `row[c]` is needed only by the cell directly below it, and this is the cell that replaces it.

There is a new danger, though. In the full table every cell was 0 at the start, so a trap could be skipped. In the single row, the old number from the line above is still there. So a trap must write its 0.

#### Algorithm

1. Make `row` with n zeros and set `row[0] = 1`.
2. For each line and for each column c from left to right: if there is a trap, set `row[c] = 0`. Otherwise, if c > 0, add `row[c - 1]` to `row[c]`, modulo 10^9 + 7.
3. Print `row[n - 1]`.

#### Why it is correct

**Invariant:** before column c of line r is handled, the places 0 to c − 1 hold the numbers of line r, and the places from c on hold those of line r − 1. So the update adds "above" and "left", as in Approach 3.

The value 1 at the beginning can be read as a line above the grid: it says that the start is entered from above in one way. If the start has a trap, the first step overwrites this 1 with 0. For column 0 there is no left neighbour, so an empty cell keeps the number from above.

#### Dry run

The CSES example.

| Line | What happens | `row` after |
|---|---|---|
| before | the 1 stands above the start | `1 0 0 0` |
| `....` | each place adds its left neighbour | `1 1 1 1` |
| `.*..` | trap: 0; then 1 + 0 = 1 and 1 + 1 = 2 | `1 0 1 2` |
| `...*` | 0 + 1 = 1, 1 + 1 = 2, trap: 0 | `1 1 2 0` |
| `*...` | trap: 0; then 1 + 0 = 1, 2 + 1 = 3, 0 + 3 = 3 | `0 1 3 3` |

It prints `3`. Each line equals one row of the table in Approach 3.

#### Java code

```java title="Approach 4: keep only one row"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    static final int MOD = 1_000_000_007;

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        int n = Integer.parseInt(in.readLine().trim());

        int[] row = new int[n];
        row[0] = 1;                                         // one way to enter the start from "above"
        for (int r = 0; r < n; r++) {
            String line = in.readLine();
            for (int c = 0; c < n; c++) {
                if (line.charAt(c) == '*') {
                    row[c] = 0;                             // removes the number of the line above
                } else if (c > 0) {
                    row[c] = (row[c] + row[c - 1]) % MOD;   // above + left
                }
            }
        }
        System.out.println(row[n - 1]);
    }
}
```

#### Time complexity

**O(n²)**, the same 10^6 rounds as before.

#### Space complexity

**O(n)**: one row, and one line of the input at a time. For n = 1000 that is about 4 KB of numbers instead of 4 MB.

## 5. Comparison table

n = the number of rows and columns. No approach depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Ask for the last move | exponential in n | exponential in n | O(n) call stack |
| 2. Remember each cell | O(n²) | O(n²) | O(n²) table, calls up to 2n deep |
| 3. Fill the grid row by row | O(n²) | O(n²) | O(n²) |
| 4. Keep only one row | O(n²) | O(n²) | O(n) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Ask for the last move | Shows the rule in three lines | Hopeless from about n = 17 | To explain the idea, and to check small cases |
| 2. Remember each cell | Two more lines; no thought about the order | Deep recursion; needs a separate sign for "unknown" | If only few cells can be reached, or the order is hard to see |
| 3. Fill the grid | Easy to print and to compare with a drawing | Keeps rows that are not needed any more | The answer in an interview |
| 4. One row | Little memory, short code | A trap must be written as 0; the old rows are lost | If memory matters, or as the finishing touch |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. Start with the sentence about the last move, name the meaning of `ways[r][c]`, and write the two loops.

**Is it optimal?** In time, yes, up to a constant factor. A trap in one single cell can change the answer, so in the worst case a correct program has to look at essentially all n² cells. The memory can be reduced to one row.

**When another one is better in practice:** Approach 4 if memory is scarce. Approach 3 if the paths themselves are needed later, because the table allows walking back.

**Where to stop:** after offering Approach 4. If the interviewer asks for it, write it. It is a change of a few lines.

## 7. Interview script: code it and test it

### What I say while coding

> "First the meaning, as a comment: `ways[r][c]` is the number of paths from the start to (r, c)."

> "I read a line and use it at once. I don't need to store the grid."

> "The trap check comes first. If the start has a trap, it must get 0, not 1."

> "For cells on the upper or left border, one neighbour doesn't exist. I use 0 for it."

> "Both numbers are below 10^9 + 7, so their sum is at most 2,000,000,012. That fits in an `int`. Then I reduce."

### Testing out loud

**A normal case, the example:** the last row becomes 0, 1, 3, 3. It prints `3`. That matches the three paths I drew. Correct.

**One empty square:** n = 1 with `.`. The start gets 1, and it is also the last cell. It prints `1`. Correct.

**One square with a trap:** n = 1 with `*`. The cell is skipped and keeps 0. It prints `0`. Correct.

**A trap on the start:** `*.` and `..`. The start keeps 0. Then (0, 1) = 0, (1, 0) = 0, and the end is 0 + 0. It prints `0`. Correct.

**A trap on the end:** `..` and `.*`. The last cell is skipped and keeps 0. It prints `0`. Correct.

**A trap on the border:** `.*.`, `...`, `...`. The first row is 1, 0, 0, since (0, 2) can only be entered from the trap. The second row is 1, 1, 1, and the third 1, 2, 3. It prints `3`. Correct.

**Large counts:** an empty grid with n = 18 has 2,333,606,220 paths. Minus 2,000,000,014 that is 333,606,206. The program prints `333606206`. For n = 1000 it prints `965601742`. I can check this in another way: a path is a choice of 999 down moves among 1,998 moves. My calculation of this number with `BigInteger` gives the same remainder.

**Official tests:** all four approaches pass the 10 CSES tests stored with this site. The largest of these has n = 10. The largest sizes are covered by my own tests.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | Moves, traps on start and end, modulus |
| By hand | 4 min | Draw the example and count |
| Recursion | 5 min | Last move, base cases, repeated cells |
| Table | 6 min | Meaning of an entry, order of filling |
| Code | 7 min | Two loops, trap check first |
| Test | 5 min | Example, n = 1, trap on the start |
| One row | 5 min | Old and new part of the array |
| Challenges and follow-ups | 8 min | Order, overflow, other moves |
| Reserve | 2 min | |

**Where the time should go:** into the meaning of an entry and the reason for the addition. After that the code is short.

**If you get stuck:**

1. Write numbers into the cells of a 3 × 3 grid without traps. You get 1 1 1, 1 2 3, 1 3 6. Look where the 6 comes from.
2. If the start is confusing, work out the cell to the right of it. It must have one way, so the start must have one too.
3. If a result is too large, check whether your traps really hold 0 at the moment when a neighbour reads them.

## 9. Interviewer challenges

### About the order and the memory

#### Must you go row by row? Would column by column work as well?

**What they are testing:** whether you know what the order is for.

**How to reason:** a cell needs the one above and the one to the left. Which orders finish both before the cell?

**What I say:** "Column by column works too, and so does going diagonal by diagonal. The only condition is that the cells above and to the left are finished first. Row by row has two advantages here. I read the input in this order, so I don't have to store it. And neighbouring cells of a row lie next to each other in memory."

**Nuance:** in the one-row version the direction inside a row matters. If I went from right to left, `row[c - 1]` would still hold the old number, and the example would give 1 instead of 3 (verified).

#### Why may one row be overwritten without losing anything?

**What they are testing:** whether you can argue about which values are still needed.

**How to reason:** who reads the number of a cell? The right neighbour and the cell below.

**What I say:** "The number of (r, c) is read twice: by (r, c + 1) and by (r + 1, c). The right neighbour reads it in the next step. The cell below is the one that overwrites it, and it reads it right before. After that nobody needs it."

**Nuance:** if a cell could also be entered diagonally, from (r − 1, c − 1), one row alone would not be enough. That number has already been overwritten. I would save it in one extra variable.

### About the numbers

#### Could you use "the number is 0" as a test for "this cell can't be reached"?

**What they are testing:** whether you remember that you store remainders.

**How to reason:** what does the table hold after the modulus, and when can that be 0?

**What I say:** "Not safely. The table holds the count modulo 10^9 + 7. A real count that is a multiple of this number would also be stored as 0. For the printed answer that's right, because the task asks for the remainder. For the question 'is there a path at all' I'd keep a separate `boolean` table with 'or' instead of plus."

**Nuance:** the same thought applies to following a path back through the table. Use the `boolean` table for this, not the remainders.

#### What goes wrong without the modulus?

**What they are testing:** whether you can estimate how fast the numbers grow.

**How to reason:** in an empty grid, the diagonal has the numbers 1, 2, 6, 20, 70, … Each is almost four times the one before.

**What I say:** "In an `int`, n = 17 still works: 601,080,390. For n = 18 the count is 2,333,606,220, which is more than an `int` can hold, and Java would print −1961361076. A `long` only moves the problem. For n = 1000 the count has 600 digits."

**Nuance:** reducing at the end is not enough. Once a number has overflowed, its remainder is wrong.

## 10. Follow-up questions the interviewer might ask

**"The grid is 10^6 × 10^6, but it has only 1,000 traps."**
A table is impossible. Without traps, the number of paths between two cells is a binomial coefficient. Sort the traps, and for each trap count the paths that reach it as their first trap. O(k²) time for k traps, plus the preparation of factorials, and O(k + n) space. That is [[cses-grid-paths-ii|Grid Paths II]].

**"You may also move diagonally, down and to the right."**
There is a third group of paths, so add `ways[r - 1][c - 1]`. O(n²) time. With one row, save the old value in one variable before it is overwritten; O(n) space.

**"How many paths go through a given cell?"**
Multiply two numbers: the paths from the start to the cell, and the paths from the cell to the end. The second table is filled in the same way from the lower-right corner. O(n²) time and space for all cells at once.

**"Print one path."**
Keep a `boolean` table that says which cells can be reached. Go back from the end, and move up or left to a cell that can be reached. O(n²) for the table, and at most 2n − 2 steps back.

**"What if you may move in all four directions?"**
Then a path could go in circles, and the cells have no order in which they can be finished. Counting is only meaningful with an extra rule, such as "no cell twice" (much harder) or "exactly k moves". If the question is the shortest path, use a breadth-first search: [[cses-labyrinth|Labyrinth]].

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Filling the first row and the first column with ones without looking for traps.** Behind a trap on the border nothing can be reached. The example has a trap in (3, 0), and this mistake prints `4` instead of `3` (verified).
- **Thinking that the start is always free.** A program that writes 1 there without a check prints `1` for a grid with one trap and nothing else (verified). The answer is 0.
- **Adding 1 for the move.** The entry counts paths, not moves. One more move does not make more paths.

### Implementation mistakes

> [!MISTAKE] Skipping a trap in the one-row version
> With `continue` for a trap, the array keeps the number of the line above. The example then prints `10` instead of `3` (verified). In the full table the same `continue` is right, because the place still has its first 0.

- **Using 0 as "unknown" in the recursion with memory.** If traps close the start in, all other cells have 0 ways and are worked out again and again. With n = 12 and traps in (0, 1) and (1, 0), I counted 2,586,583 calls instead of 283.
- **Forgetting the modulus.** Tests up to n = 17 do not show it, since the largest possible count there is 601,080,390.
- **Mixing up row and column in `charAt`.** The first index chooses the line, the second the character in it. A symmetric test grid hides this mistake.

## 12. Pattern recognition

**The pattern:** dynamic programming on a grid. One number per cell, worked out from the neighbours from which the cell can be entered. The lesson [[a11-grid-dp|Grid DP]] shows more forms of it.

**Signals in the problem statement:**

- A grid, and moves in only two or three directions, so that no path can come back.
- "Count the paths", "cheapest path", or "is there a path".
- Blocked cells, or a price for each cell.
- The number of cells fits into the time limit, but the number of paths does not.

**Related problems in this list:**

- [[nc-unique-paths|Unique Paths]]: no traps at all, so there is even a formula.
- [[nc-unique-paths-ii|Unique Paths II]]: traps again, but without a modulus. The question there is what an overflow does.
- [[nc-minimum-path-sum|Minimum Path Sum]]: the cheapest path instead of the number of paths.
- [[cses-minimal-grid-path|Minimal Grid Path]]: the smallest string along a path.
- [[cses-grid-paths-ii|Grid Paths II]]: a huge grid with few traps.

**Takeaway:** ask from which cells the current one can be entered. If they can all be finished earlier, one pass over the grid is enough.

## 13. 60-second revision card

**Key insight:** the last move comes from above or from the left, so the count for a cell is the sum of these two counts. A trap has 0.

**Invariant:** when I reach a cell, everything above and to the left of it is final.

**Complexity:** O(n²) time. O(n²) space, or O(n) with one row.

**Code skeleton:**

```java title="Grid Paths I with a table"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        int n = Integer.parseInt(in.readLine().trim());
        int[][] ways = new int[n][n];
        for (int r = 0; r < n; r++) {
            String line = in.readLine();
            for (int c = 0; c < n; c++) {
                if (line.charAt(c) == '*') continue;
                if (r == 0 && c == 0) { ways[r][c] = 1; continue; }
                int above = r > 0 ? ways[r - 1][c] : 0;
                int left = c > 0 ? ways[r][c - 1] : 0;
                ways[r][c] = (above + left) % 1_000_000_007;
            }
        }
        System.out.println(ways[n - 1][n - 1]);
    }
}
```

**Main traps:**

- Check for a trap before giving the start its 1.
- Border cells have one neighbour, and it can be blocked.
- With one row, a trap must write 0.
- Reduce after each addition.

**What to say in one breath:** "I reach a cell from above or from the left, so its number of paths is the sum of these two numbers, and a trap has zero. The start has one path, unless it's a trap. I fill the grid row by row, modulo 10^9 + 7. That's one addition per cell, a million in total, and one row of memory is enough if you want."
