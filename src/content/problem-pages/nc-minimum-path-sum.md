---
problemId: nc-minimum-path-sum
title: Minimum Path Sum
source: neetcode
sourceUrl: https://leetcode.com/problems/minimum-path-sum/
difficulty: medium
patterns: [2d-dp, grid-dp, dynamic-programming, memoization, optimization]
relatedLessons: [a11-grid-dp, a11-2d-dp, a11-memoization, a11-tabulation, a10-local-vs-global]
companies: []
timeToSolve: 25
---

## 1. Problem restatement

You get a grid with m rows and n columns. Each cell holds a number that is 0 or larger. Walk from the upper-left cell to the lower-right cell. Each move goes one cell down or one cell to the right. Add up the numbers of all cells you stand on, with the first and the last one included. Return the smallest sum that is possible.

**Example 1** (a LeetCode example)

- Input: `grid = [[1,3,1],[1,5,1],[4,2,1]]`
- Output: `7`
- Why: the path 1 → 3 → 1 → 1 → 1 has the sum 7. No other path is cheaper.

**Example 2** (a LeetCode example)

- Input: `grid = [[1,2,3],[4,5,6]]`
- Output: `12`
- Why: right, right, down gives 1 + 2 + 3 + 6 = 12.

**What the problem statement guarantees**

- m is the number of rows, n the number of columns, and 1 ≤ m, n ≤ 200.
- 0 ≤ `grid[i][j]` ≤ 200.

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. The idea is short. The mistakes happen at the border of the grid, so plan the first row and the first column before you write code.

**How to practise**

1. Set a timer for 25 minutes and talk out loud.
2. Try the quickest idea on Example 1: always step to the smaller neighbour. What sum do you get?
3. Write into each cell the smallest sum with which you can arrive there.
4. Decide what you do in cells that have only one neighbour to come from.
5. Write the code. Then say how you would also return the path itself.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Suppose you already know the smallest sum for arriving at the cell above and at the cell to the left. What is the smallest sum for arriving here?

> [!HINT] Hint 2: the kind of tool you need
> Give each cell one number: the smallest sum of a path that ends there. Work the numbers out in an order in which the needed ones are ready. Nothing has to be worked out twice.

> [!HINT] Hint 3: almost the whole plan
> Go row by row, from left to right. The number of a cell is its own value plus the smaller one of the numbers above and to the left. A neighbour outside the grid must never win, so treat it as infinitely large. The start is only its own value. One row of numbers is enough, because the place you overwrite holds the number from above.

**Check yourself before revealing the walkthrough**

- [ ] Example 1 gives 7, not 9 and not 3
- [ ] A single cell with the value 5 gives 5
- [ ] One row `[2, 0, 5]` and one column `[2], [0], [5]` both give 7
- [ ] A grid full of zeros gives 0, and my program is still fast there
- [ ] I can say why always stepping to the smaller neighbour is wrong

## 3. Interview script: understand the problem (≈3 min)

**Me:** I walk from the upper-left to the lower-right corner, down or right, and want the smallest sum. Do the first and the last cell count?

**Interviewer:** Yes, both.

**Me:** Can values be negative?

**Interviewer:** No. From 0 to 200. Would it matter?

**Me:** For moves that only go down and right, I think not, because there is no way to walk in a circle. I'll come back to this when I have the solution. How large is the grid?

**Interviewer:** Up to 200 by 200.

**Me:** Should I return the path or only the sum?

**Interviewer:** The sum.

**Me:** My first idea is to always step to the smaller neighbour. Let me test it on the example.

```text
smaller neighbour each time        the best path

[1]  3   1                         [1] [3] [1]
[1]  5   1                          1   5  [1]
[4] [2] [1]                         4   2  [1]

1 + 1 + 4 + 2 + 1 = 9              1 + 3 + 1 + 1 + 1 = 7
```

**Me:** It gives 9. The first step to the 1 looked better than the step to the 3. But behind it, there was only a 5 or a 4. So a decision that looks at one step is not enough. I have to compare whole sums.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ m, n ≤ 200 | At most 40,000 cells. A few steps for each cell are cheap. The number of paths is far too large to try them all. |
| 0 ≤ `grid[i][j]` ≤ 200 | A path has at most 399 cells, so the sum is at most 79,800. An `int` is enough. |
| A value can be 0 | A sum of 0 is a real result. I can't use 0 as a sign for "not known yet". |
| Only down and right | No path can come back to a cell. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| The first and the last cell count | The start has its own value as its sum, not 0. |
| Only the sum is wanted | I don't have to keep the path. That will save memory. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| I should not change the input grid | Nobody told me that I may. A caller might need the grid again. There is a version that writes into it, and I would ask first. |
| All rows have the same length | It follows from "m × n grid". |

### Edge cases I will keep in mind

- A single cell: `[[5]]`.
- One row or one column: there is only one path.
- All values 0.
- The largest sum: 200 × 200 cells with the value 200, sum 79,800.

## 4. Think out loud: from first idea to best solution

> "Stepping to the smaller neighbour fails, so I must know the best sum up to each cell. The best path to a cell comes from above or from the left. That's a recursion, and it repeats cells, so I store them. Then I fill the numbers row by row. The only delicate point is the border, where one neighbour is missing. I solve it with 'infinity'. And one row of numbers is enough."

[[cses-grid-paths-i|Grid Paths I]] explains from the beginning how to give each cell one number and in which order to fill them. In short: a cell is entered from above or from the left, so its number is made of these two numbers, and going row by row makes sure that both are ready. There the two numbers are added. Here I take the smaller one.

I write (r, c) for the cell in row r and column c, both counted from 0.

### Approach 1: Compare all paths with a recursion (too slow)

#### What I say out loud

> "cheapest(r, c) is the smallest sum of a path from the start to the cell (r, c). The path came from above or from the left. I take the cheaper one of the two and add the value of this cell. In the start cell, it's only the value itself. If a neighbour doesn't exist, I use a huge number for it, so that it's never the smaller one."

#### Intuition

The picture shows Example 2, `[[1,2,3],[4,5,6]]`.

```mermaid title="All calls of cheapest(1,2)"
flowchart TD
    A["cheapest(1,2) = 6 + 6 = 12"] -->|above| B["cheapest(0,2) = 3 + 3 = 6"]
    A -->|left| C["cheapest(1,1) = 5 + 3 = 8"]
    B -->|left| D["cheapest(0,1) = 2 + 1 = 3"]
    D -->|left| E["cheapest(0,0) = 1"]
    C -->|above| F["cheapest(0,1) = 3, again"]
    C -->|left| G["cheapest(1,0) = 4 + 1 = 5"]
    F -->|left| H["cheapest(0,0) = 1"]
    G -->|above| I["cheapest(0,0) = 1"]
```

Notice that each branch down to a box `cheapest(0,0)` is one path through the grid. There are three. And `cheapest(0,1)` is worked out twice.

#### Algorithm

1. In the start cell, return its value.
2. Ask the cell above, if there is one. Otherwise take `Integer.MAX_VALUE`.
3. Ask the cell to the left in the same way.
4. Return the smaller result plus the value of this cell.

#### Why it is correct

- **All paths are compared:** every path to a cell other than the start has a last move, from above or from the left.
- **Only the best one to each neighbour matters:** suppose the best path to (r, c) comes from above. Its part up to the cell above must be a cheapest path to that cell. If there were a cheaper one, I could exchange the first part, keep the last move, and get a smaller sum. This property has the name **optimal substructure**.
- **The huge number never gets into a sum:** each cell except the start has at least one neighbour. So the smaller of the two is always a real sum, and `MAX_VALUE + value` never happens.

#### Dry run

Example 1, `[[1,3,1],[1,5,1],[4,2,1]]`. These are the calls of the first two levels.

| Call | From above | From the left | Result | Calls in total for it |
|---|---|---|---|---|
| `cheapest(1, 2)` | 5 | 7 | 1 + 5 = 6 | 9 |
| `cheapest(2, 1)` | 7 | 6 | 2 + 6 = 8 | 9 |
| `cheapest(2, 2)` | 6 | 8 | 1 + 6 = 7 | 19 |

It returns 7. The first two calls both ask for the middle cell (1, 1), and it is worked out twice.

#### Java code

```java title="Approach 1: compare all paths with a recursion (only for small grids)"
class Solution {
    private static final int INFINITY = Integer.MAX_VALUE;

    public int minPathSum(int[][] grid) {
        return cheapest(grid, grid.length - 1, grid[0].length - 1);
    }

    /** The smallest sum of a path from the start to the cell (r, c). */
    private static int cheapest(int[][] grid, int r, int c) {
        if (r == 0 && c == 0) return grid[0][0];
        int above = r > 0 ? cheapest(grid, r - 1, c) : INFINITY;
        int left = c > 0 ? cheapest(grid, r, c - 1) : INFINITY;
        return Math.min(above, left) + grid[r][c];          // at least one of the two is real
    }
}
```

#### Time complexity

**Exponential.** The number of paths through an m × n grid is a binomial coefficient, C(m + n − 2, m − 1); [[nc-unique-paths|Unique Paths]] explains why. Each path ends in its own call for the start. I counted 251 calls for 5 × 5, 184,755 for 10 × 10, and 40,116,599 for 14 × 14. For 200 × 200 it is hopeless.

#### Space complexity

**O(m + n)** for the call stack: at most m + n − 1 calls are open.

#### The bridge to the next approach

> "The cell (1, 1) has the same cheapest sum, whoever asks. A 14 × 14 grid has 196 cells, but I made 40 million calls. So I store the result of each cell."

### Approach 2: Remember each cell

#### What I say out loud

> "I add a table `memo`. Its entries start with −1, because no sum is negative. I must not use 0 for 'unknown'. Values can be 0, so a sum of 0 can be a real result."

#### Intuition

Storing the results of a recursion is **[[a11-memoization|memoization]]**. The sign for "unknown" is the point to think about on this page. With 0 as the sign, the results stay correct, so a normal test shows nothing. But look at a grid full of zeros. Every stored sum is 0 and looks unknown. Nothing is ever read from the table, and the program makes as many calls as Approach 1. For 14 × 14 zeros, I counted 40,116,599 calls with the sign 0, and 365 with the sign −1.

#### Algorithm

1. Fill `memo` with −1.
2. `remember(r, c)`: if `memo[r][c]` is not −1, return it.
3. Otherwise compute the sum as in Approach 1, store it, and return it.

#### Why it is correct

The result for a cell depends only on the cell, since the grid does not change. So reading it is as good as computing it again. All sums are 0 or larger, so −1 can never be a result.

#### Dry run

Example 1. The table shows the cells in the order in which they are finished.

| Cell finished | From above | From the left | Stored |
|---|---|---|---|
| (0, 0) | | | 1 |
| (0, 1) | none | 1 | 3 + 1 = 4 |
| (0, 2) | none | 4 | 1 + 4 = 5 |
| (1, 0) | 1, read | none | 1 + 1 = 2 |
| (1, 1) | 4, read | 2 | 5 + 2 = 7 |
| (1, 2) | 5 | 7 | 1 + 5 = 6 |
| (2, 0) | 2, read | none | 4 + 2 = 6 |
| (2, 1) | 7, read | 6 | 2 + 6 = 8 |
| (2, 2) | 6 | 8 | 1 + 6 = 7 |

It returns 7, after 13 calls instead of 19.

#### Java code

```java title="Approach 2: remember each cell"
import java.util.Arrays;

class Solution {
    private static final int INFINITY = Integer.MAX_VALUE;
    private static final int UNKNOWN = -1;                  // not 0: a sum can really be 0

    public int minPathSum(int[][] grid) {
        int m = grid.length, n = grid[0].length;
        int[][] memo = new int[m][n];
        for (int[] row : memo) Arrays.fill(row, UNKNOWN);
        return remember(grid, m - 1, n - 1, memo);
    }

    private static int remember(int[][] grid, int r, int c, int[][] memo) {
        if (memo[r][c] != UNKNOWN) return memo[r][c];
        int best;
        if (r == 0 && c == 0) {
            best = grid[0][0];
        } else {
            int above = r > 0 ? remember(grid, r - 1, c, memo) : INFINITY;
            int left = c > 0 ? remember(grid, r, c - 1, memo) : INFINITY;
            best = Math.min(above, left) + grid[r][c];
        }
        memo[r][c] = best;
        return best;
    }
}
```

#### Time complexity

**O(m · n).** Each cell is worked out once and asks at most two questions. For 200 × 200, I counted 79,601 calls.

#### Space complexity

**O(m · n)** for the table and O(m + n) for the call stack. For the largest grid, 399 calls are open at the same time.

#### The bridge to the next approach

> "The cells were finished row by row, from left to right. I can write this order as two loops. Then the recursion and the sign for 'unknown' disappear, and the only thing left to think about is the border."

### Approach 3: Fill a table of cheapest sums

#### What I say out loud

> "`best[r][c]` is the smallest sum of a path from the start to (r, c). The first row has only one way to come, from the left. So it's a running sum. The first column is a running sum from above. Every other cell takes the smaller neighbour and adds its own value."

#### Intuition

I fill the border first and then the inner part.

```text
grid              border as running sums       inner part

1  3  1           1   4   5                    1   4   5
1  5  1           2   .   .                    2   7   6
4  2  1           6   .   .                    6   8   7

                                    6 = 1 + min(5 above, 7 left)
```

Notice the 6 in the last column. Its left neighbour is 7 and the one above is 5. The table remembers whole sums, so the expensive 3 in the first row is already included in the 5. That is what the idea "step to the smaller neighbour" could not see.

The table also contains the path. Go back from the last cell, and always step to the neighbour with the smaller number:

```text
 1 <-  4 <-  5
             ^
 2     7     6         7: above 6, left 8, so go up
             ^         6: above 5, left 7, so go up
 6     8     7         5: first row, so go left
```

#### Algorithm

1. `best[0][0] = grid[0][0]`.
2. First column: each cell is its own value plus the cell above. First row: its own value plus the cell to the left.
3. All other cells, row by row: own value + min(above, left).
4. Return the last cell.

#### Why it is correct

**Invariant:** when a cell is filled, the cells above and to the left hold their smallest sums.

- A border cell has only one path from the start, so the running sum is the only possible sum.
- For an inner cell, each path comes from above or from the left. The cheapest one from above costs `best[r - 1][c]` plus the own value, and the same holds for the left. The smaller of the two is the smallest of all.

#### Dry run

Example 1.

| | c = 0 | c = 1 | c = 2 |
|---|---|---|---|
| r = 0 | 1 | 1 + 3 = 4 | 4 + 1 = 5 |
| r = 1 | 1 + 1 = 2 | min(4, 2) + 5 = 7 | min(5, 7) + 1 = 6 |
| r = 2 | 2 + 4 = 6 | min(7, 6) + 2 = 8 | min(6, 8) + 1 = 7 |

It returns 7.

#### Java code

```java title="Approach 3: fill a table of cheapest sums"
class Solution {
    public int minPathSum(int[][] grid) {
        int m = grid.length, n = grid[0].length;
        int[][] best = new int[m][n];                       // best[r][c] = cheapest sum from the start to (r, c)
        best[0][0] = grid[0][0];
        for (int r = 1; r < m; r++) best[r][0] = best[r - 1][0] + grid[r][0];
        for (int c = 1; c < n; c++) best[0][c] = best[0][c - 1] + grid[0][c];
        for (int r = 1; r < m; r++) {
            for (int c = 1; c < n; c++) {
                best[r][c] = Math.min(best[r - 1][c], best[r][c - 1]) + grid[r][c];
            }
        }
        return best[m - 1][n - 1];
    }
}
```

#### Time complexity

**O(m · n).** Each cell is filled once, with one comparison and one addition at most. That is at most 40,000 cells.

#### Space complexity

**O(m · n)**: 40,000 `int` entries, about 160 KB.

#### The bridge to the next approach

> "Two things can be better. A row needs only the row before it, so one row is enough. And the border has its own two loops. If I imagine a row of 'infinity' above the grid, then the first row follows the same rule as all others."

### Approach 4: Keep one row, with infinity above the grid (recommended)

#### What I say out loud

> "I keep an array `row`. Before I update place c, it holds the sum of the cell above, and place c − 1 already holds the sum of the cell to the left. At the beginning I'm above the grid. Nobody can come from there, so all places are infinity, except the first one: it's 0, and this is where I enter. In column 0 there is no left neighbour, so I add the value and don't compare."

#### Intuition

```text
                 c = 0    c = 1     c = 2
above the grid     0       inf       inf       enter here, above the start
after row 0        1        4         5
after row 1        2        7         6
after row 2        6        8         7
```

The array holds only one of these lines at a time. Notice how infinity does its work in row 0: in column 1 the smaller one of `inf` and 1 is 1, the left neighbour. So the first row becomes a running sum without a loop of its own.

"Infinity" is `Integer.MAX_VALUE`. This is safe only as long as nobody adds to it. Adding even 1 to it gives a large negative number, and a minimum would then choose it. In this code a sum is always taken after the minimum, and the left neighbour is always real.

#### Algorithm

1. Fill `row` with infinity and set `row[0] = 0`.
2. For each line of the grid: add its first value to `row[0]`. Then for c from 1 on: `row[c] = min(row[c], row[c - 1]) + line[c]`.
3. Return the last entry of `row`.

#### Why it is correct

**Invariant:** after line r, `row[c]` is the smallest sum of a path from the start to (r, c), for every c.

- **Line 0:** `row[0]` becomes 0 + the first value. For c ≥ 1 the place holds infinity and the left neighbour is a real sum, so the left one is taken. That is the running sum.
- **Later lines:** `row[0]` adds the value of the first column, since the only way there is from above. For c ≥ 1 the old `row[c]` is the number above and the new `row[c - 1]` the number to the left. The rule is that of Approach 3.
- **No overflow:** when `row[c]` is computed, `row[c - 1]` has a real sum of at most 79,800. So the minimum is real too, and infinity is never added to.

**The 20-second version to say to the interviewer:**

> "The cheapest path to a cell comes from above or from the left, and its first part must be a cheapest path to that neighbour. So the sum for a cell is its value plus the smaller one of the two neighbours. I go row by row and keep one row. Above the grid I put infinity, except above the start, so the first row needs no special case. That's 40,000 steps at most."

#### Dry run

Example 1.

| Line | `row[0]` | `row[1]` | `row[2]` | `row` after |
|---|---|---|---|---|
| before | 0 | inf | inf | `0 inf inf` |
| `1 3 1` | 0 + 1 = 1 | min(inf, 1) + 3 = 4 | min(inf, 4) + 1 = 5 | `1 4 5` |
| `1 5 1` | 1 + 1 = 2 | min(4, 2) + 5 = 7 | min(5, 7) + 1 = 6 | `2 7 6` |
| `4 2 1` | 2 + 4 = 6 | min(7, 6) + 2 = 8 | min(6, 8) + 1 = 7 | `6 8 7` |

It returns 7.

#### Java code

```java title="Approach 4: keep one row, with infinity above the grid (recommended)"
import java.util.Arrays;

class Solution {
    public int minPathSum(int[][] grid) {
        int n = grid[0].length;
        int[] row = new int[n];                             // row[c] = cheapest sum to column c
        Arrays.fill(row, Integer.MAX_VALUE);                // nobody comes from above the grid ...
        row[0] = 0;                                         // ... except into the start
        for (int[] line : grid) {
            row[0] += line[0];                              // column 0: only from above
            for (int c = 1; c < n; c++) {
                row[c] = Math.min(row[c], row[c - 1]) + line[c];
            }
        }
        return row[n - 1];
    }
}
```

#### Time complexity

**O(m · n)**, one pass over the grid.

#### Space complexity

**O(n)**: one row, at most 200 numbers. If n is much larger than m, I could keep one column instead and get O(min(m, n)).

#### The bridge to the next approach

> "This is the answer I'd give. There's one more version that people like to ask about. It needs no array at all, because it writes the sums into the grid. That's possible only if the caller agrees."

### Alternative: Write the sums into the grid (changes the input)

#### What I say out loud

> "After I've used the value of a cell, I never need it again. I only need its sum. So I can store the sum in the same place. Then I need no extra memory. But the caller's grid is destroyed, so I'd ask first."

#### Intuition

```text
at the cell (1, 1) of Example 1

 1   4   5          sums, already written
 2  [5]  1          5 is still the value; it becomes 5 + min(4, 2) = 7
 4   2   1          values, not visited yet
```

Notice that the grid is a mixture during the run: sums before the current cell, values from the current cell on. Each cell reads two sums and its own value, which is exactly what is there.

#### Algorithm

1. Go through the cells row by row.
2. Skip the start. In row 0 add the left neighbour, in column 0 add the one above, and otherwise the smaller of the two.
3. Return the last cell.

#### Why it is correct

It is the table of Approach 3, stored in the same place as the input. The value of a cell is read for the last time in the moment when its sum is written.

#### Dry run

Example 1.

| After row | Grid |
|---|---|
| start | `1 3 1` / `1 5 1` / `4 2 1` |
| 0 | `1 4 5` / `1 5 1` / `4 2 1` |
| 1 | `1 4 5` / `2 7 6` / `4 2 1` |
| 2 | `1 4 5` / `2 7 6` / `6 8 7` |

It returns 7. A second call with the same array would now get a different grid, and it would return 23.

#### Java code

```java title="Alternative: write the sums into the grid (changes the input)"
class Solution {
    public int minPathSum(int[][] grid) {
        return sumInPlace(grid);
    }

    private static int sumInPlace(int[][] grid) {
        int m = grid.length, n = grid[0].length;
        for (int r = 0; r < m; r++) {
            for (int c = 0; c < n; c++) {
                if (r == 0 && c == 0) continue;
                if (r == 0) grid[r][c] += grid[r][c - 1];
                else if (c == 0) grid[r][c] += grid[r - 1][c];
                else grid[r][c] += Math.min(grid[r - 1][c], grid[r][c - 1]);
            }
        }
        return grid[m - 1][n - 1];
    }
}
```

#### Time complexity

**O(m · n)**, one pass.

#### Space complexity

**O(1)** extra. If I had to copy the grid first to protect it, it would be O(m · n) again.

## 5. Comparison table

m = rows, n = columns. No approach depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Compare all paths | exponential in m + n for squares | exponential in m + n for squares | O(m + n) call stack |
| 2. Remember each cell | O(m · n) | O(m · n) | O(m · n) |
| 3. Fill a table | O(m · n) | O(m · n) | O(m · n) |
| 4. One row, infinity above | O(m · n) | O(m · n) | O(n) |
| Alternative: write into the grid | O(m · n) | O(m · n) | O(1), but the input is lost |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Compare all paths | It is the definition, with the reason for the rule | Hopeless from about 17 × 17 | To explain the idea |
| 2. Remember each cell | Small change to the recursion | Needs a safe sign for "unknown" | If the order of the cells is hard to see |
| 3. Fill a table | The path can be read from it | Three loops, more memory | If the path is wanted too |
| 4. One row | Short, no special first row | Infinity must be handled with care; no path | The answer |
| Alternative: write into the grid | No extra memory; the path can be read from it | Destroys the input; not safe if others read the grid | Only if the caller agrees |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 4. If the row with infinity feels risky, write Approach 3 first. It is easier to check, and turning it into Approach 4 takes two minutes.

**Is it optimal?** In time, yes, up to a constant factor. The value of one single cell can decide which path is best, so in the worst case a correct program must look at essentially all cells.

**When another one is better in practice:** Approach 3, if the path itself is wanted. Approach 4 has lost the older rows.

**Where to stop:** at one row of memory. Mention the version that writes into the grid, and say why you would not choose it without asking.

## 7. Interview script: code it and test it

### What I say while coding

> "`row[c]` is the cheapest sum for arriving in column c of the current line."

> "I fill it with `MAX_VALUE`: nobody comes from above the grid. Only `row[0]` is 0, because that's the entry."

> "Column 0 is outside the inner loop. It has no left neighbour, so it only adds."

> "First the minimum, then the addition. The left neighbour is always a real sum, so I never add anything to `MAX_VALUE`."

### Testing out loud

**A normal case, Example 1:** the row is 1 4 5, then 2 7 6, then 6 8 7. It returns 7. Correct.

**A grid that is not square, Example 2:** 1 3 6, then 5 8 12. It returns 12. Correct.

**A single cell, `[[5]]`:** `row[0]` = 0 + 5. The inner loop does not run. It returns 5. Correct.

**One row, `[[2, 0, 5]]`:** 2, then min(inf, 2) + 0 = 2, then min(inf, 2) + 5 = 7. It returns 7. Correct.

**One column, `[[2], [0], [5]]`:** `row[0]` is 2, 2, 7. It returns 7. Correct.

**Only zeros, 2 × 3:** all entries become 0 after the first line and stay 0. It returns 0. Correct.

**The largest sum, 200 × 200 with 200 everywhere:** every path has 399 cells. It returns 79800. Correct.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | Moves, first and last cell, range of the values |
| Wrong idea | 3 min | Smaller neighbour gives 9 instead of 7 |
| Recursion | 5 min | Rule, missing neighbour, repeated cells |
| Table | 6 min | Border, order, walk back for the path |
| Code | 6 min | One row with infinity |
| Test | 5 min | Example, single cell, one row, one column |
| Challenges and follow-ups | 12 min | Four directions, negative values, the path |
| Reserve | 5 min | |

**Where the time should go:** into the border. Say what is above the first row and what is to the left of the first column before you write the loops.

**If you get stuck:**

1. Fill the numbers for a 2 × 2 grid by hand, then write the rule that you used.
2. If the border gives you trouble, write two separate loops for it, as in Approach 3. That is a complete solution.
3. If a result is a large negative number, look for an addition to `MAX_VALUE`.

## 9. Interviewer challenges

### About the idea

#### Why don't you always step to the cheaper neighbour?

**What they are testing:** whether you can refute a greedy idea with an example.

**How to reason:** a greedy step sees one cell. Build a grid where the cheap cell leads to expensive ones.

**What I say:** "In Example 1 the first step to the 1 below looks better than the step to the 3. But after it, the next cells cost 5 or 4. It ends with 9 instead of 7. A step also decides which cells I can still reach. So I need the best sum up to each cell, not the best next cell."

**Nuance:** when I read the path from the finished table, I do step to the smaller neighbour. This is right there, because the numbers in the table are whole sums and not single values. The lesson [[a10-local-vs-global|Local vs Global Optimum]] has more examples.

#### Now you may move in all four directions. Does your solution still work?

**What they are testing:** whether you know what the order of filling depends on.

**How to reason:** a cell would need its right and lower neighbours as well. In which order could they all be finished first?

**What I say:** "No. A cell and its right neighbour would need each other, so no order works. And a detour can be cheaper. Here is a small grid."

```text
1  9  1  1  1
1  9  1  9  1          down and right only:  15
1  1  1  9  1          four directions:      11, only cells with a 1
```

"In four directions, the cells are the nodes of a graph, and the price of a step is the value of the cell I enter. No value is negative, so I'd use Dijkstra's algorithm: always finish the cell with the smallest sum so far. That's O(m · n · log(m · n)) time."

**Nuance:** Dijkstra solves the original question too, but it needs a heap to find the right order. With only down and right, the order is known in advance. See [[cses-shortest-routes-i|Shortest Routes I]] for the algorithm, and [[nc-path-with-minimum-effort|Path With Minimum Effort]] for a grid.

### About the details

#### What if the values could be negative?

**What they are testing:** whether you know which step of your proof uses "0 or larger".

**How to reason:** go through the proof and look for the place where the sign matters.

**What I say:** "With moves only down and right, nothing breaks. The proof compares two sums that both get the same number added, and that works with any sign. There are no circles, so there's no path that gets cheaper for ever. I'd only check two things: that `MAX_VALUE` is still never added to, and that −1 is no longer a safe sign for 'unknown' in the version with recursion."

**Nuance:** with four directions it is different. Dijkstra needs prices that are 0 or larger, and a circle with a negative sum would mean that there is no smallest sum at all.

#### Why is it safe to use `Integer.MAX_VALUE` here?

**What they are testing:** whether you see the overflow trap.

**How to reason:** look for every addition, and ask whether its input can be infinity.

**What I say:** "There are two additions. `row[0] += line[0]` starts from 0, so it's real. The other one adds to a minimum, and one of its two inputs, `row[c - 1]`, was computed one step before. So the minimum is real. If I forgot `row[0] = 0`, I'd add to `MAX_VALUE` in the first cell. Then Example 1 returns −2147483642."

**Nuance:** if you don't want to prove this, take a smaller infinity such as 1,000,000,000. It is larger than each possible sum, and adding 79,800 to it does not overflow.

## 10. Follow-up questions the interviewer might ask

**"Return the path as well."**
Keep the whole table. Go back from the last cell to the neighbour with the smaller number, and in the first row or column to the only neighbour. Reverse the list at the end. O(m · n) time and space, and m + n − 2 steps back. If both neighbours are equal, both lead to a cheapest path.

**"Some cells are blocked."**
Set their sum to infinity. Now a real infinity can meet an addition, if both neighbours are blocked. So use a smaller infinity, or check before adding. If the last cell is infinity, there is no path. O(m · n) time, O(n) space.

**"How many cheapest paths are there?"**
Store a second number for each cell: how many cheapest paths lead to it. Take it from the smaller neighbour, and add both if they are equal. O(m · n) time, O(n) space.

**"The grid comes line by line and does not fit in memory."**
Approach 4 already works like that. It needs the current line and one row of sums. O(m · n) time, O(n) space.

**"You may also start anywhere in the first row and end anywhere in the last row."**
Start with 0 above every column instead of infinity, and return the smallest entry at the end. If moves inside the first row are allowed, the same rule still covers them. O(m · n) time, O(n) space.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Choosing the smaller neighbour step by step.** Example 1 gives `9` instead of `7` (verified).
- **Forgetting that border cells have only one neighbour.** Writing the plain values into the first row and column, instead of running sums, gives `3` for Example 1 (verified).
- **Carrying over the 0 from the counting problems.** When paths are counted, "outside the grid" is 0, because 0 adds nothing. For a minimum it must be infinity. With 0 around the grid, Example 1 gives `3` (verified), because the 0 always wins.

### Implementation mistakes

> [!MISTAKE] Adding to `Integer.MAX_VALUE`
> `MAX_VALUE + 1` is −2147483648 in Java. The minimum then prefers this wrong number everywhere. If `row[0] = 0` is missing, Example 1 returns `-2147483642` (verified). A smaller infinity hides the crash but not the mistake: the sums would all be too large.

- **Using 0 as "unknown" in the recursion with memory.** The results are right, but a grid full of zeros takes exponential time: 40,116,599 calls for 14 × 14 instead of 365.
- **Forgetting `row[0] += line[0]`.** Then column 0 is free, and Example 1 returns `3` (verified).
- **Swapping m and n.** Square grids do not show it. Test with 2 × 3.
- **Changing the input without saying so.** If the same array is used again, the second result is wrong.

## 12. Pattern recognition

**The pattern:** dynamic programming on a grid with a minimum. One number per cell: the best sum of a path that ends there. See [[a11-grid-dp|Grid DP]].

**Signals in the problem statement:**

- "Minimize" or "maximize" a sum along a path.
- The moves go in one general direction, so no path can come back.
- The best way to the goal contains best ways to the cells before it.
- A local choice has consequences that are visible only later.

**Related problems in this list:**

- [[cses-grid-paths-i|Grid Paths I]]: counts the paths. The same order, with a sum instead of a minimum.
- [[cses-minimal-grid-path|Minimal Grid Path]]: the "price" is a string, and the smallest one is wanted.
- [[nc-min-cost-climbing-stairs|Min Cost Climbing Stairs]]: the same question in one dimension.
- [[nc-path-with-minimum-effort|Path With Minimum Effort]]: four directions, so it needs a shortest-path algorithm.
- [[nc-longest-increasing-path-in-a-matrix|Longest Increasing Path in a Matrix]]: four directions, but the values give an order.

**Takeaway:** for a minimum, the missing neighbour is infinity, not 0. And infinity must be compared, never added to.

## 13. 60-second revision card

**Key insight:** the cheapest path to a cell is a cheapest path to one of its two neighbours, plus one step.

**Invariant:** after a line, `row[c]` is the smallest sum of a path to column c of this line.

**Complexity:** O(m · n) time, O(n) space.

**Code skeleton:**

```java fragment="public int minPathSum(int[][] grid)" title="Minimum Path Sum with one row"
int[] row = new int[grid[0].length];
java.util.Arrays.fill(row, Integer.MAX_VALUE);
row[0] = 0;
for (int[] line : grid) {
    row[0] += line[0];
    for (int c = 1; c < row.length; c++) row[c] = Math.min(row[c], row[c - 1]) + line[c];
}
return row[row.length - 1];
```

**Main traps:**

- Outside the grid is infinity, not 0.
- Never add to `Integer.MAX_VALUE`.
- Column 0 only adds.
- Stepping to the cheaper neighbour is wrong.

**What to say in one breath:** "I reach a cell from above or from the left, so its cheapest sum is its value plus the smaller one of these two sums. I go row by row with one array. Above the grid there is infinity, except above the start, so the first row needs no special case. That's one pass, O(m times n) time and one row of memory."
