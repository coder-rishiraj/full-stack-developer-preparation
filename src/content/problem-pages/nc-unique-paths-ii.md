---
problemId: nc-unique-paths-ii
title: Unique Paths II
source: neetcode
sourceUrl: https://leetcode.com/problems/unique-paths-ii/
difficulty: medium
patterns: [2d-dp, grid-dp, dynamic-programming, memoization, counting]
relatedLessons: [a11-grid-dp, a11-2d-dp, a11-memoization, a11-tabulation, a14-edge-cases]
companies: []
timeToSolve: 25
---

## 1. Problem restatement

You get a grid `obstacleGrid` with m rows and n columns. A 0 is a free cell and a 1 is an obstacle. A robot stands in the upper-left cell and wants to get to the lower-right cell. Each move goes one cell down or one cell to the right. The robot can't enter an obstacle. Return the number of different paths.

**Example 1** (a LeetCode example)

- Input: `obstacleGrid = [[0,0,0],[0,1,0],[0,0,0]]`
- Output: `2`
- Why: the obstacle is in the middle. The robot can go around it on the upper right side or on the lower left side.

**Example 2** (a LeetCode example)

- Input: `obstacleGrid = [[0,1],[0,0]]`
- Output: `1`

**Example 3** (an extra example)

- Input: `obstacleGrid = [[0,0,1,0],[0,0,0,0],[0,1,0,0]]`
- Output: `4`
- Why: there are obstacles on the upper and on the lower border. Section 3 lists the paths.

**What the problem statement guarantees**

- m is the number of rows, n the number of columns, and 1 ≤ m, n ≤ 100.
- Each entry is 0 or 1.
- The tests are chosen so that the answer is at most 2 · 10^9.

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. The main idea takes a minute if you know a similar problem. The points are lost in the details: obstacles on the border, on the start and on the end. There is also a hidden question about large numbers.

**How to practise**

1. Set a timer for 25 minutes and talk out loud.
2. Write the number of paths into each cell of Example 3.
3. List all places where an obstacle needs special care. Test each of them.
4. Write the code.
5. Think of a grid with only one path to the end, but with very many paths to some other cell. Does your program still return 1? Why?

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> From which cells can the robot enter a given cell? And in how many ways can it enter an obstacle?

> [!HINT] Hint 2: the kind of tool you need
> Give each cell one number: how many paths lead to it. Fill the numbers in an order in which the needed ones are ready. An obstacle has a number too.

> [!HINT] Hint 3: almost the whole plan
> Keep one row of numbers, with a 1 in the first place and 0 elsewhere. Go through the grid line by line, from left to right, and start each line at column 0. For an obstacle write 0. Otherwise add the left neighbour, if there is one. The last place holds the answer. A number that gets too large belongs to a cell from which the robot can't reach the end, so it does no harm.

**Check yourself before revealing the walkthrough**

- [ ] Example 3 gives 4, not 5 and not 6
- [ ] `[[1]]` gives 0 and `[[0]]` gives 1
- [ ] `[[0,0],[1,1],[0,0]]` gives 0
- [ ] An obstacle on the last cell gives 0
- [ ] I can say what happens if some number does not fit in an `int`

## 3. Interview script: understand the problem (≈3 min)

**Me:** I count paths down and right that avoid the obstacles. Can the first or the last cell be an obstacle?

**Interviewer:** What would you return then?

**Me:** 0. The robot couldn't stand there, so no path exists. The statement doesn't rule it out, so I'll handle it.

**Interviewer:** Good.

**Me:** The grid is up to 100 by 100, and the return type is `int`. Without obstacles, such a grid has a number of paths with 59 digits.

**Interviewer:** The tests are chosen so that the answer is at most 2 · 10^9.

**Me:** That is a promise about the answer. It says nothing about the other cells. Many paths could lead into a dead end. I'll have to think about that when I store numbers for all cells.

**Interviewer:** Yes, please come back to it.

**Me:** First an example by hand. `#` is an obstacle. I write D for down and R for right.

```text
    0 1 2 3
0   S . # .         R D R R D
1   . . . .         R D R D R
2   . # . E         D R R R D
                    D R R D R        4 paths
```

**Me:** All four pass through (1, 1) and (1, 2). And the cell (0, 3) is free, but the robot can't get there: from the left it's blocked, and above is nothing. So a free cell can have 0 paths.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ m, n ≤ 100 | At most 10,000 cells. One step for each cell is very fast. |
| Entries are 0 or 1 | 1 means obstacle. The entry is not a count, and I must not add it. |
| The answer is at most 2 · 10^9 | The result fits in an `int`. The numbers of other cells may be much larger. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| The first and the last cell may be obstacles, and the answer is 0 then | I check for an obstacle before I give the start its 1. |
| Only the answer is promised to be small | I need a reason why overflow in other cells does no harm. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| I don't change `obstacleGrid` | Nobody told me that I may. Writing the counts into it would save one row of memory. |
| All rows have the same length | It follows from "m × n grid". |

### Edge cases I will keep in mind

- One cell: free, or an obstacle.
- An obstacle on the start, and one on the end.
- An obstacle on the border, which cuts off the cells behind it.
- A full line of obstacles: nothing gets through.
- One row or one column, with and without an obstacle.
- A grid with a small answer, in which other cells have counts that don't fit in an `int`.

## 4. Think out loud: from first idea to best solution

> "The last move came from above or from the left, and an obstacle has zero ways. As a recursion this is slow. With stored results it's fast, and it has a nice property: it never looks at dead ends. Then I fill a table with loops, which does look at them, so I must think about overflow. In the end one row is enough, if I treat column 0 carefully."

[[cses-grid-paths-i|Grid Paths I]] derives the basic rule step by step: the number of paths to a cell is the sum of the numbers for the cell above and the cell to the left, a trap has 0, and going row by row makes sure that both are ready. That problem asks for the result modulo 10^9 + 7. Here there is no modulus, and this makes the numbers the interesting part.

I write (r, c) for the cell in row r and column c, both counted from 0.

### Approach 1: Go back from the end, move by move (too slow)

#### What I say out loud

> "paths(r, c) is the number of paths from the start to (r, c). Outside the grid and on an obstacle it's 0. On the start it's 1. Otherwise I add the number for the cell above and the one for the cell to the left. The obstacle check must come before the start check."

#### Intuition

The picture shows Example 1. Calls to cells outside the grid are left out.

```mermaid title="The calls of paths(2,2) in Example 1"
flowchart TD
    A["paths(2,2) = 2"] -->|above| B["paths(1,2) = 1"]
    A -->|left| C["paths(2,1) = 1"]
    B -->|above| D["paths(0,2) = 1"]
    B -->|left| E["paths(1,1): obstacle, 0"]
    D -->|left| F["paths(0,1) = 1"]
    F -->|left| G["paths(0,0) = 1"]
    C -->|above| H["paths(1,1): obstacle, 0"]
    C -->|left| I["paths(2,0) = 1"]
    I -->|above| J["paths(1,0) = 1"]
    J -->|above| K["paths(0,0) = 1"]
```

Notice how the obstacle cuts the tree: below `paths(1,1)` nothing is built. The two branches that reach the start are the two paths of the example. Obstacles make this program faster. The worst case is a grid without any.

#### Algorithm

1. If (r, c) is outside the grid or an obstacle, return 0.
2. If (r, c) is the start, return 1.
3. Return `paths(r - 1, c) + paths(r, c - 1)`.

#### Why it is correct

- A path to a cell other than the start has exactly one last move, from above or from the left. So the two groups cover all paths, and no path is in both.
- No path may enter an obstacle, so its number is 0, and paths through it are never added anywhere.
- The start has one path, the one without moves, if it is free.

#### Dry run

Example 3. These are the calls of the first levels.

| Call | From above | From the left | Result | Calls in total for it |
|---|---|---|---|---|
| `paths(1, 3)` | 0, (0, 3) can't be reached | 2 | 2 | 13 |
| `paths(2, 2)` | 2 | 0, obstacle | 2 | 11 |
| `paths(2, 3)` | 2 | 2 | 4 | 25 |

It returns 4. The value 2 for (1, 2) is worked out twice, once for each of the first two rows.

#### Java code

```java title="Approach 1: go back from the end (only for small grids)"
class Solution {
    public int uniquePathsWithObstacles(int[][] obstacleGrid) {
        return paths(obstacleGrid, obstacleGrid.length - 1, obstacleGrid[0].length - 1);
    }

    /** The number of paths from the start to the cell (r, c). */
    private static int paths(int[][] grid, int r, int c) {
        if (r < 0 || c < 0 || grid[r][c] == 1) return 0;    // the robot can't stand here
        if (r == 0 && c == 0) return 1;
        return paths(grid, r - 1, c) + paths(grid, r, c - 1);
    }
}
```

#### Time complexity

**Exponential** in the worst case, a grid without obstacles. I counted 363 calls for 5 × 5, 272,271 for 10 × 10 and 59,431,999 for 14 × 14. An answer near 2 · 10^9 means at least that many calls, because each path ends in its own call for the start.

#### Space complexity

**O(m + n)** for the call stack.

#### The bridge to the next approach

> "The same cell is asked again and again, and its answer never changes. There are at most 10,000 cells. So I store the results."

### Approach 2: Remember each cell that is asked

#### What I say out loud

> "I add a table with −1 for 'unknown'. Zero wouldn't be safe as a sign, since a free cell can have zero paths, like (0, 3) in my example."

#### Intuition

This is **[[a11-memoization|memoization]]**: a result is stored the first time and read later.

On this page it has a special property. The recursion starts at the end and only goes backwards from there, through free cells. So the free cells it asks for are exactly those from which the end **can be reached**. Dead ends are never looked at. Here is a grid with a wall that has a gap only in the first row:

```text
the grid                    free cells asked (x)

S . . . . .                 x x x x x x
. . . . # .                 . . . . # x
. . . . # .                 . . . . # x
. . . . # E                 . . . . # x
```

Notice the area to the left of the wall. Many paths lead into it, but none of them leads on to the end. The recursion never goes there.

This settles the question of large numbers. If the end can be reached from a cell, then each path to this cell can be continued to a path to the end, and different paths stay different. So the number for the cell is at most the answer, and it fits in an `int`.

#### Algorithm

1. Fill `memo` with −1.
2. `remember(r, c)`: outside or obstacle gives 0, the start gives 1.
3. If `memo[r][c]` is −1, compute the sum and store it. Return the stored value.

#### Why it is correct

It is the same calculation as in Approach 1, with each sum worked out once. No stored number is larger than the answer, by the argument above, so nothing overflows. No count is negative, so −1 is a safe sign.

#### Dry run

Example 3, in the order in which the cells are stored.

| Cell stored | Above + left | Value |
|---|---|---|
| (0, 3) | outside 0 + obstacle 0 | 0 |
| (0, 1) | outside 0 + start 1 | 1 |
| (1, 0) | start 1 + outside 0 | 1 |
| (1, 1) | 1 + 1 | 2 |
| (1, 2) | obstacle 0 + 2 | 2 |
| (1, 3) | 0 + 2 | 2 |
| (2, 2) | 2, read, + obstacle 0 | 2 |
| (2, 3) | 2 + 2 | 4 |

It returns 4, after 17 calls instead of 25. The cell (2, 0) is not in the table: the robot could walk there, but it couldn't go on.

#### Java code

```java title="Approach 2: remember each cell that is asked"
import java.util.Arrays;

class Solution {
    private static final int UNKNOWN = -1;                  // not 0: a free cell can have 0 paths

    public int uniquePathsWithObstacles(int[][] obstacleGrid) {
        int m = obstacleGrid.length, n = obstacleGrid[0].length;
        int[][] memo = new int[m][n];
        for (int[] row : memo) Arrays.fill(row, UNKNOWN);
        return remember(obstacleGrid, m - 1, n - 1, memo);
    }

    private static int remember(int[][] grid, int r, int c, int[][] memo) {
        if (r < 0 || c < 0 || grid[r][c] == 1) return 0;
        if (r == 0 && c == 0) return 1;
        if (memo[r][c] == UNKNOWN) {
            memo[r][c] = remember(grid, r - 1, c, memo) + remember(grid, r, c - 1, memo);
        }
        return memo[r][c];
    }
}
```

#### Time complexity

**O(m · n).** Each cell is worked out at most once, with two questions. That is at most about 20,000 calls. In a 100 × 100 grid with a wall like the one above, I counted only 397 calls.

#### Space complexity

**O(m · n)** for the table, and O(m + n) for the call stack, at most 199 calls.

#### The bridge to the next approach

> "This is already a good solution. But interviewers often want it without recursion. The cells can be filled row by row with two loops. The price is that the loops also visit the dead ends. So the question of overflow comes back, and I need an answer for it."

### Approach 3: Fill the whole table

#### What I say out loud

> "`ways[r][c]` is the number of paths from the start to (r, c). I go row by row. An obstacle stays 0. The start gets 1 if it's free. Every other cell is the number above plus the number to the left, and a missing neighbour counts as 0. I don't fill the border in a special way, because an obstacle on the border must block the cells behind it."

#### Intuition

The table for Example 3:

```text
        c = 0   1   2   3
r = 0       1   1   #   0       (0, 3): nothing above, obstacle to the left
r = 1       1   2   2   2
r = 2       1   #   2   4       4 = 2 (above) + 2 (left)
```

Notice the 0 in the upper-right corner. In [[nc-unique-paths|Unique Paths]] the whole first row is 1. Here it is 1 only up to the first obstacle.

**What about large numbers?** Take a grid with 19 rows and 20 columns. Column 18 is a wall, with a gap only in row 0. There is one path to the end: along the first row, then down the last column. But the area to the left of the wall is open, and the counts grow there. This is the lower right corner of the `int` table:

```text
          c = 15        c = 16        c = 17       c = 18  c = 19
r = 16    300540195     601080390     1166803110     #       1
r = 17    565722720     1166803110    -1961361076    #       1
r = 18    1037158320    -2091005866   242600354      #       1
                                                             the answer
```

The true number for (17, 17) is 2,333,606,220. It is too large for an `int`, and Java wraps it around to −1961361076. The two entries next to it in the last row are wrong as well. And still the answer 1 is right. The next section shows that this is not luck.

#### Algorithm

1. Make a table `ways` with m rows and n columns, full of zeros.
2. Go through the cells row by row. Skip obstacles.
3. The start gets 1. Any other cell gets above plus left, with 0 for a missing neighbour.
4. Return the last cell.

#### Why it is correct

**Invariant:** when the loops reach a cell, all needed cells before it are final. The rule itself is the one from Approach 1.

**Why overflow does no harm.** Call a free cell *useful* if the end can be reached from it.

- **A useful cell has a small number.** Each path to it can be continued to the end. So its number is at most the answer, which is at most 2 · 10^9.
- **A useful cell reads only useful cells and zeros.** If a free cell lies above or to the left of a useful cell, the robot can step from it to the useful cell, and from there to the end. So it is useful too. The other possible neighbours are obstacles or outside the grid, with 0.
- **The end is useful,** if it is free. So its number is built from right numbers only, all the way back to the start. Overflowed entries are never on this way.

If the end is an obstacle, the program returns the 0 of this cell, whatever happens elsewhere.

There is a second argument, which is special to Java: `int` addition wraps around, so each entry is right up to a multiple of 2^32. If the true answer fits in an `int`, the computed one is equal to it. The same two arguments appear in [[nc-combination-sum-iv|Combination Sum IV]].

#### Dry run

Example 3. Each entry shows above plus left; a dash means outside the grid.

| | c = 0 | c = 1 | c = 2 | c = 3 |
|---|---|---|---|---|
| r = 0 | start: **1** | – + 1 = **1** | obstacle: **0** | – + 0 = **0** |
| r = 1 | 1 + – = **1** | 1 + 1 = **2** | 0 + 2 = **2** | 0 + 2 = **2** |
| r = 2 | 1 + – = **1** | obstacle: **0** | 2 + 0 = **2** | 2 + 2 = **4** |

It returns 4.

#### Java code

```java title="Approach 3: fill the whole table"
class Solution {
    public int uniquePathsWithObstacles(int[][] obstacleGrid) {
        int m = obstacleGrid.length, n = obstacleGrid[0].length;
        int[][] ways = new int[m][n];                       // ways[r][c] = paths from the start to (r, c)
        for (int r = 0; r < m; r++) {
            for (int c = 0; c < n; c++) {
                if (obstacleGrid[r][c] == 1) continue;      // an obstacle keeps its 0, even on the start
                if (r == 0 && c == 0) {
                    ways[r][c] = 1;
                    continue;
                }
                int above = r > 0 ? ways[r - 1][c] : 0;
                int left = c > 0 ? ways[r][c - 1] : 0;
                ways[r][c] = above + left;                  // may wrap around in dead ends: harmless
            }
        }
        return ways[m - 1][n - 1];
    }
}
```

#### Time complexity

**O(m · n)**, one visit per cell, at most 10,000.

#### Space complexity

**O(m · n)** for the table, about 40 KB at most.

#### The bridge to the next approach

> "Each row only needs the one before it. If I keep a single row and update it from left to right, place c holds the number from above until I add the left neighbour. The cases for the border get shorter, too."

### Approach 4: Keep one row (recommended)

#### What I say out loud

> "I start with a row that has a 1 in the first place and zeros behind it. I read it as the line above the grid: the robot enters the start from there in one way. For each cell, an obstacle sets the place to 0. A free cell adds its left neighbour. In column 0 there's nothing to add, so the number from above stays."

#### Intuition

```text
line above the grid      1   0   0   0
line 0:  0 0 1 0         1   1  [0]  0
line 1:  0 0 0 0         1   2   2   2
line 2:  0 1 0 0         1  [0]  2   4
```

The brackets mark the places where an obstacle writes 0. Notice line 2. The place held a 2 from the line above, and this 2 must be removed. If it stayed, paths would go through the obstacle.

Column 0 needs the same care. As soon as an obstacle appears in column 0, the place becomes 0, and it stays 0 for all lines below, because nothing is ever added there. That is right: the robot can't get back to column 0. So the loop must include column 0.

#### Algorithm

1. Make `row` with n zeros and set `row[0] = 1`.
2. For each line and each column c from 0 to n − 1: if there is an obstacle, set `row[c] = 0`. Otherwise, if c > 0, add `row[c - 1]` to `row[c]`.
3. Return `row[n - 1]`.

#### Why it is correct

**Invariant:** before column c of a line is handled, the places before c hold the numbers of this line, and the places from c on hold those of the line above.

- An obstacle gets 0, whatever was there.
- A free cell with c > 0 gets above (its old value) plus left (already new).
- A free cell in column 0 can be entered only from above, so its old value is right. For the start this is the 1 that I put there.

All numbers are the entries of the table in Approach 3, so the argument about overflow holds here as well.

**The 20-second version to say to the interviewer:**

> "The number of paths to a cell is the number from above plus the number from the left, and an obstacle has zero. I keep one row. The place still holds the number from above, so I add the left one, or I write zero for an obstacle. The first place starts with 1. Some cells in dead ends may overflow, but a cell from which the end can be reached never reads them."

#### Dry run

Example 3.

| Line | What happens | `row` after |
|---|---|---|
| before | | `1 0 0 0` |
| `0 0 1 0` | 1 stays; 0 + 1 = 1; obstacle: 0; 0 + 0 = 0 | `1 1 0 0` |
| `0 0 0 0` | 1 stays; 1 + 1 = 2; 0 + 2 = 2; 0 + 2 = 2 | `1 2 2 2` |
| `0 1 0 0` | 1 stays; obstacle: 0; 2 + 0 = 2; 2 + 2 = 4 | `1 0 2 4` |

It returns 4.

#### Java code

```java title="Approach 4: keep one row (recommended)"
class Solution {
    public int uniquePathsWithObstacles(int[][] obstacleGrid) {
        int n = obstacleGrid[0].length;
        int[] row = new int[n];                             // row[c] = paths to column c of this line
        row[0] = 1;                                         // one way to enter the start
        for (int[] line : obstacleGrid) {
            for (int c = 0; c < n; c++) {
                if (line[c] == 1) row[c] = 0;               // removes the number from above
                else if (c > 0) row[c] += row[c - 1];       // above + left
            }
        }
        return row[n - 1];
    }
}
```

#### Time complexity

**O(m · n)**: one check and at most one addition per cell.

#### Space complexity

**O(n)**: one row of at most 100 numbers.

## 5. Comparison table

m = rows, n = columns. No approach depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Go back from the end | exponential for open grids | exponential for open grids | O(m + n) call stack |
| 2. Remember each asked cell | O(m · n) | O(m · n) | O(m · n) |
| 3. Fill the whole table | O(m · n) | O(m · n) | O(m · n) |
| 4. Keep one row | O(m · n) | O(m · n) | O(n) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Go back from the end | Shows the rule and the order of the checks | Billions of calls for large answers | To explain the idea |
| 2. Remember each asked cell | Never looks at dead ends, so no number is too large | Recursion; needs a safe sign for "unknown" | If you don't want to argue about overflow |
| 3. Fill the whole table | Easy to print and check | Two border checks; needs the argument about overflow | If you want to see all numbers while testing |
| 4. Keep one row | Shortest code, one row of memory | Obstacles must write 0; same argument needed | The answer |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 4. Explain the rule with the table in your head, and then write the one-row version. It has fewer special cases than the table, and that means fewer mistakes.

**Is it optimal?** In time, yes, up to a constant factor. One obstacle in a single cell can change the answer, so in the worst case essentially all cells must be read. The formula from [[nc-unique-paths|Unique Paths]] does not help, since it needs an empty grid.

**When another one is better in practice:** Approach 2, if large parts of the grid are dead ends, or if overflow must not happen at all, for example because additions are checked with `Math.addExact`.

**Where to stop:** when the start, the end and the border are tested, and you have given the reason about overflow.

## 7. Interview script: code it and test it

### What I say while coding

> "`row[0] = 1` stands for the line above the grid. I don't check the start here. The loop does it: if the start is an obstacle, the 1 is replaced by 0."

> "The loop over c starts at 0. Column 0 can have obstacles too."

> "The obstacle branch comes first and writes 0. Leaving the place alone would keep the number from above."

> "I use `int`. Cells in dead ends may wrap around, and I can explain why that's harmless."

### Testing out loud

**A normal case, Example 3:** the rows are 1 1 0 0, then 1 2 2 2, then 1 0 2 4. It returns 4. Correct.

**One free cell, `[[0]]`:** the 1 stays. It returns 1. Correct.

**One obstacle, `[[1]]`:** the 1 is replaced by 0. It returns 0. Correct.

**Obstacle on the start, `[[1,0],[0,0]]`:** the first line gives 0 0, the second 0 0. It returns 0. Correct.

**Obstacle on the end, `[[0,0],[0,1]]`:** 1 1, then 1 0. It returns 0. Correct.

**Obstacle on the border, Example 2, `[[0,1],[0,0]]`:** 1 0, then 1 1. It returns 1. Correct.

**A full line of obstacles, `[[0,0],[1,1],[0,0]]`:** 1 1, then 0 0, then 0 0. It returns 0. Correct.

**One row, `[[0,0,1,0]]`:** 1 1 0 0. It returns 0. **One column, `[[0],[0]]`:** 1, then 1. It returns 1. Correct.

**Large numbers in a dead end:** the 19 × 20 grid with the wall. In the loop, place 17 becomes negative in row 17. The wall writes 0 into place 18 in each row below row 0, so place 19 gets 1 + 0 every time. It returns 1. Correct.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | Start and end, what the promise about the answer covers |
| By hand | 4 min | Example 3, with a free cell that has 0 paths |
| Recursion | 5 min | Rule, order of the checks, repeated cells |
| Table | 6 min | Border, order of filling |
| One row | 6 min | Code |
| Test | 6 min | Start, end, column 0, full line |
| Overflow and follow-ups | 12 min | Useful cells, a few obstacles in a huge grid |
| Reserve | 3 min | |

**Where the time should go:** into the tests. The code has eight lines, and almost each of the possible mistakes is in one place: the border.

**If you get stuck:**

1. Solve the grid without obstacles first. Then ask which numbers change if one cell is blocked.
2. If the border is confusing, imagine a line above the grid and a column to the left of it, both full of zeros, and one single 1 above the start.
3. If a result is too large, print the row after each line and look for an obstacle that is not 0.

## 9. Interviewer challenges

### About the numbers

#### A cell in the middle can have far more than 2 · 10^9 paths. Isn't your `int` wrong?

**What they are testing:** whether you see what the promise in the statement covers.

**How to reason:** which cells does the answer depend on, directly or through others? How large can their numbers be?

**What I say:** "The entry can be wrong, but the answer isn't. If the end can be reached from a cell, each path to this cell gives at least one path to the end. So its number is at most the answer. If the end can't be reached from it, the number may overflow. But no cell that leads to the end reads it: if it were a neighbour of such a cell, the robot could go on from it."

**Nuance:** in a 100 × 100 grid with a wall that leaves one path, 8,039 entries of the `int` table are different from the true numbers, and the answer is still 1. The argument does not need wrapping. In C++, though, signed overflow is undefined behaviour, so there you should use an unsigned type or Approach 2.

#### Then use `long`, and the problem is gone?

**What they are testing:** whether you estimate before you choose a type.

**How to reason:** how large can the count of a cell be in a grid with 100 rows and columns?

**What I say:** "No. In the same 100 × 100 grid, the largest true count has 58 digits. A `long` holds 18 full digits. 5,868 cells are too large even for a `long`. So `long` moves the point where it overflows and doesn't remove it. The argument about useful cells is what makes it right."

**Nuance:** if you want numbers that never overflow without this argument, use Approach 2, which only asks for useful cells. Or use `BigInteger`, which is slower and rarely needed.

### About the details

#### Why do you need the special case for column 0 at all?

**What they are testing:** whether you can explain each line of short code.

**How to reason:** what would `row[c - 1]` be for c = 0? And what does the place hold in that moment?

**What I say:** "In column 0 there's no left neighbour, and `row[-1]` doesn't exist. The cell can only be entered from above, and that number is already in the place. So for a free cell there's nothing to do. For an obstacle there is: it must write 0. That's why the obstacle check covers column 0 and the addition doesn't."

**Nuance:** if you add a dummy column on the left that is always 0, the condition `c > 0` disappears. It is a matter of taste.

#### Can you do it without any extra memory?

**What they are testing:** whether you know the trade-off of changing the input.

**How to reason:** the entry of a cell is read only once. What could be stored there afterwards?

**What I say:** "Yes, by writing the counts into the grid. After I've checked whether a cell is an obstacle, I replace its entry by the count, and an obstacle by 0. Then it's O(1) extra memory. But the caller's grid is lost, and the entries change their meaning during the run: a 1 can be an obstacle or a count. I'd ask first, and one row of 100 numbers is cheap."

**Nuance:** the loop is still correct, because a cell is read as an obstacle only before it is overwritten. A second call with the same grid would give a wrong result.

## 10. Follow-up questions the interviewer might ask

**"The grid is huge, but there are only a few obstacles."**
Sort the k obstacles. For each one, count the paths that meet it as their first obstacle: all paths to it, minus those that met an earlier one before. The number of paths between two cells is a binomial coefficient. O(k²) time after preparing factorials. The counts get large, so this is usually asked modulo a prime: [[cses-grid-paths-ii|Grid Paths II]].

**"You may remove one obstacle. How many paths can you get at most?"**
Fill two tables: paths from the start to each cell, and paths from each cell to the end. For an obstacle, the sum of the neighbours above and to the left gives the ways to it, and the neighbours below and to the right give the ways from it. The gain is the product. O(m · n) time and space. Here the numbers can really be too large, so the size of the result must be clarified.

**"Obstacles appear over time. After each one, report the number of paths."**
The direct way fills the table again: O(m · n) for each new obstacle. If it is only asked whether a path still exists, there are faster ways, for example going through the list backwards and joining free cells.

**"Return whether there is a path at all."**
Store `boolean` values and use "or" instead of plus. O(m · n) time, O(n) space, and no question about overflow.

**"Each free cell has a price."**
Take the minimum instead of the sum, with infinity for obstacles: [[nc-minimum-path-sum|Minimum Path Sum]]. O(m · n) time, O(n) space.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Checking only the obstacle's own cell on the border.** If the first row gets a 1 in every free cell, the cells behind an obstacle count as reachable. Example 3 then gives `5` instead of `4` (verified).
- **Thinking that a free cell always has at least one path.** The cell (0, 3) in Example 3 is free and has 0.
- **Trusting the promise about the answer for all cells.** It is about the last cell only. The program is right for a reason, and you should be able to say it.

### Implementation mistakes

> [!MISTAKE] Starting the inner loop at column 1
> Then obstacles in column 0 are ignored. All three examples still give the right answer. But `[[0,0],[1,1],[0,0]]` returns `1` instead of `0` (verified), and `[[1]]` returns `1`.

- **Skipping an obstacle in the one-row version.** The number from above stays in the place. Example 1 gives `4` instead of `2`, and Example 3 gives `6` instead of `4` (verified).
- **Checking for the start before checking for an obstacle.** In the recursion and in the full table, `[[1]]` then returns `1`.
- **Using 0 as "unknown" in the recursion.** If obstacles close the start in, every cell has 0 paths and is worked out again and again: 2,586,583 calls instead of 283 for a 12 × 12 grid with obstacles in (0, 1) and (1, 0).
- **Adding the entry of the grid.** `obstacleGrid[r][c]` says whether a cell is blocked. It is not a number of paths.

## 12. Pattern recognition

**The pattern:** counting paths on a grid with dynamic programming, with blocked cells as zeros. The lesson [[a11-grid-dp|Grid DP]] covers the whole family.

**Signals in the problem statement:**

- "How many paths", with moves in only two directions.
- Blocked cells, so that no formula works.
- A promise that the **answer** fits in a type. Ask what this means for the other cells.

**Related problems in this list:**

- [[nc-unique-paths|Unique Paths]]: the empty grid, and the formula for it.
- [[cses-grid-paths-i|Grid Paths I]]: the same task with a modulus and 1000 × 1000 cells. There no cell can overflow, since each number is reduced.
- [[nc-combination-sum-iv|Combination Sum IV]]: the same argument about entries that are too large, in one dimension.
- [[nc-minimum-path-sum|Minimum Path Sum]]: the cheapest path instead of the number of paths.
- [[cses-grid-paths-ii|Grid Paths II]]: a huge grid with few obstacles.

**Takeaway:** a blocked cell is a 0 that must be written, and a cell is only as important as its connection to the goal.

## 13. 60-second revision card

**Key insight:** paths to a cell = paths to the cell above + paths to the cell on the left. An obstacle has 0.

**Invariant:** left of the current column, `row` belongs to this line; from the current column on, it belongs to the line above.

**Complexity:** O(m · n) time, O(n) space.

**Code skeleton:**

```java fragment="public int uniquePathsWithObstacles(int[][] obstacleGrid)" title="Unique Paths II with one row"
int[] row = new int[obstacleGrid[0].length];
row[0] = 1;
for (int[] line : obstacleGrid) {
    for (int c = 0; c < row.length; c++) {
        if (line[c] == 1) row[c] = 0;
        else if (c > 0) row[c] += row[c - 1];
    }
}
return row[row.length - 1];
```

**Main traps:**

- The start or the end can be an obstacle.
- An obstacle must write 0.
- The loop includes column 0.
- Overflow happens only in dead ends, and the answer never reads them.

**What to say in one breath:** "I reach a cell from above or from the left, so I add these two counts, and an obstacle has zero. I keep one row that starts with a single 1, and I include column 0, because it can be blocked too. Counts in dead ends may overflow, but a cell that leads to the end never reads a dead end. One pass, one row of memory."
