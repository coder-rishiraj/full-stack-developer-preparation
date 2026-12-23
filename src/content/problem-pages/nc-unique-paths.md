---
problemId: nc-unique-paths
title: Unique Paths
source: neetcode
sourceUrl: https://leetcode.com/problems/unique-paths/
difficulty: medium
patterns: [2d-dp, grid-dp, combinatorics, math, memoization]
relatedLessons: [a11-2d-dp, a11-grid-dp, a11-memoization, a11-tabulation, a1-recursion]
companies: []
timeToSolve: 25
---

## 1. Problem restatement

A robot stands in the upper-left cell of a grid with m rows and n columns. It wants to get to the lower-right cell. Each move goes one cell down or one cell to the right. Return the number of different paths.

**Example 1** (a LeetCode example)

- Input: `m = 3`, `n = 2`
- Output: `3`
- Why: the robot has to go down twice and right once. The move to the right can come first, second or third.

**Example 2** (a LeetCode example)

- Input: `m = 3`, `n = 7`
- Output: `28`

**What the problem statement guarantees**

- 1 ≤ m, n ≤ 100.
- The tests are chosen so that the answer is at most 2 · 10^9.

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. There is a usual solution and a much shorter one. Try to find both, because an interviewer often asks for the second one after the first.

**How to practise**

1. Set a timer for 25 minutes and talk out loud.
2. Write the number of paths into each cell of a 3 × 4 grid.
3. Write a first program, and say how long it takes in the worst case.
4. Write down all paths of a 3 × 3 grid as words made of D (down) and R (right). What do all these words have in common?
5. Find a solution that needs no grid, and check the size of every number on the way.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> After the first move the robot stands in the corner of a smaller grid. How large is this grid if it moved down? And if it moved right?

> [!HINT] Hint 2: the kind of tool you need
> The same small grids come up many times, so store their numbers. For the short solution, forget the grid and look at the list of moves. Every path has the same number of D and the same number of R.

> [!HINT] Hint 3: almost the whole plan
> There are m − 1 moves down among m + n − 2 moves in total. The answer is the number of ways to choose their places. Compute this binomial coefficient in a loop: start with 1, and in round i multiply by (larger side − 1 + i) and then divide by i. Do it in a `long`.

**Check yourself before revealing the walkthrough**

- [ ] m = 3, n = 7 gives 28, and m = 7, n = 3 as well
- [ ] m = 1, n = 1 gives 1
- [ ] m = 100, n = 2 gives 100
- [ ] m = 17, n = 17 gives 601080390
- [ ] I can say why each division in my loop has no remainder

## 3. Interview script: understand the problem (≈3 min)

**Me:** The robot goes from the upper-left to the lower-right corner, only down or right. Are there obstacles?

**Interviewer:** No. All cells are free.

**Me:** So the answer depends only on m and n. Is m the number of rows?

**Interviewer:** Yes. Does it matter?

**Me:** Not for the answer, I think. If I mirror the grid along its diagonal, down becomes right, and each path becomes a path of the other grid. So m × n and n × m have the same number of paths. I might use that.

**Me:** Both sides go up to 100. A 100 × 100 grid has far too many paths for an `int`.

**Interviewer:** The tests are chosen so that the answer is at most 2 · 10^9.

**Me:** Then the result fits in an `int`, which goes up to 2,147,483,647. But I have to watch the numbers on the way. Let me do a 3 × 3 grid by hand. I write D for down and R for right.

```text
DDRR   DRDR   DRRD   RDDR   RDRD   RRDD        6 paths
```

**Me:** Every word has two D and two R. The words differ only in the order. That may lead to a formula. I'll keep this in mind.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ m, n ≤ 100 | A table has at most 10,000 cells, which is little. Listing all paths is too slow. |
| The answer is at most 2 · 10^9 | The return type `int` is enough. It also means that large m and n never come together: 18 × 18 already has 2,333,606,220 paths. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| There are no obstacles | The number of paths depends only on the size. That makes a formula possible. |
| m counts rows, n counts columns | I name my variables after that. The result is the same if I swap them. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| In a 1 × 1 grid the answer is 1 | The robot is already there. The path without a move counts. It's the same rule that makes the border cells 1. |
| Intermediate results may be larger than the answer | The guarantee is about the answer only. I have to check each product myself. |

### Edge cases I will keep in mind

- The smallest grid: 1 × 1.
- One row or one column: there is only one path.
- A very long and narrow grid: 100 × 2.
- The largest square that the guarantee allows: 17 × 17.
- The largest answer that can occur: 8 × 69 and 69 × 8, with 1,984,829,850 paths.

## 4. Think out loud: from first idea to best solution

> "After the first move I have a smaller grid, so I can write a recursion. It repeats the same small grids, and I store them. A table does the same with loops, and one row of it is enough. That's the usual solution. But without obstacles all paths are words with the same letters. Counting words is a formula, and then I don't need a grid at all."

If counting on a grid is new to you, read [[cses-grid-paths-i|Grid Paths I]] first. There I count the paths **to** each cell, by looking at the last move. Here I look at the **first** move and at the grid that is left. Both ways lead to the same numbers.

### Approach 1: Make the first move and count the rest (too slow)

#### What I say out loud

> "count(rows, cols) is the number of paths through a grid of this size. If the first move goes down, the rest is a grid with one row less. If it goes right, one column less. I add the two. With only one row or one column left, there's one way: straight on."

#### Intuition

```mermaid title="All calls of count(3,3)"
flowchart TD
    A["count(3,3) = 6"] -->|down| B["count(2,3) = 3"]
    A -->|right| C["count(3,2) = 3"]
    B -->|down| D["count(1,3) = 1"]
    B -->|right| E["count(2,2) = 2"]
    E -->|down| F["count(1,2) = 1"]
    E -->|right| G["count(2,1) = 1"]
    C -->|down| H["count(2,2) = 2, again"]
    C -->|right| I["count(3,1) = 1"]
    H -->|down| J["count(1,2) = 1"]
    H -->|right| K["count(2,1) = 1"]
```

Notice two things. `count(2,2)` appears twice. And the left and the right half are mirror images: `count(2,3)` and `count(3,2)` have the same value. The next approach uses both.

#### Algorithm

1. If there is only one row or only one column, return 1.
2. Otherwise return `count(rows - 1, cols) + count(rows, cols - 1)`.

#### Why it is correct

- **Nothing is missing:** in a grid with at least two rows and two columns, the first move goes down or right.
- **Nothing is counted twice:** a path has one first move. After it, the robot stands in the upper-left corner of the smaller grid, and the rest of the path is a path through that grid.
- **One row or one column:** there is no choice. That makes one path, also for 1 × 1.
- **It ends:** each call has a smaller rows + cols.

#### Dry run

m = 3, n = 4. Each line is a call that adds, in the order in which they finish.

| Finished call | Down + right | Result |
|---|---|---|
| `count(2, 2)` | 1 + 1 | 2 |
| `count(2, 3)` | 1 + 2 | 3 |
| `count(2, 4)` | 1 + 3 | 4 |
| `count(2, 2)`, second time | 1 + 1 | 2 |
| `count(2, 3)`, second time | 1 + 2 | 3 |
| `count(2, 2)`, third time | 1 + 1 | 2 |
| `count(3, 2)` | 2 + 1 | 3 |
| `count(3, 3)` | 3 + 3 | 6 |
| `count(3, 4)` | 4 + 6 | 10 |

It returns 10, after 19 calls: these 9, and 10 calls that return 1.

#### Java code

```java title="Approach 1: make the first move and count the rest (only for small grids)"
class Solution {
    public int uniquePaths(int m, int n) {
        return count(m, n);
    }

    /** The number of paths through a grid with this many rows and columns. */
    private static int count(int rows, int cols) {
        if (rows == 1 || cols == 1) return 1;               // straight on
        return count(rows - 1, cols) + count(rows, cols - 1); // first move down, or right
    }
}
```

#### Time complexity

**O(W)**, where W is the answer, and W grows exponentially with the size of a square grid. The result is a sum of ones: W calls return 1, and W − 1 calls add. That is 2W − 1 calls. I counted 55 for 3 × 7, and 97,239 for 10 × 10. For the largest answer, 1,984,829,850, there would be about 4 · 10^9 calls. At a rough 10^8 simple steps per second, that is about 40 seconds.

#### Space complexity

**O(m + n)** for the call stack, since each call removes one row or one column.

#### The bridge to the next approach

> "The program adds up billions of ones. But there are at most 100 · 100 different sizes. I'll store the number for each size. And since 2 × 3 and 3 × 2 have the same number, I can even use one place for both."

### Approach 2: Remember each size, in either direction

#### What I say out loud

> "I add a table `memo`. Its index is the size of the grid. Before I look into it, I put the smaller side first. So 3 × 2 and 2 × 3 share a place. As the sign for 'unknown' I can use 0, because every grid has at least one path."

#### Intuition

Storing the results of a recursion is **[[a11-memoization|memoization]]**. The symmetry makes it even smaller. A mirror along the diagonal swaps D and R:

```text
3 rows, 2 columns              2 rows, 3 columns
S .                            S . .
. .          mirror            . . E
. E

D D R        becomes           R R D
D R D        becomes           R D R
R D D        becomes           D R R
```

Notice that each path on the left has one partner on the right, and none is left over. So the numbers are equal, without counting them.

#### Algorithm

1. Swap the two sides if the first one is larger.
2. If the smaller side is 1, return 1.
3. If `memo[small][large]` is 0, compute the sum as before and store it.
4. Return the stored number.

#### Why it is correct

The number depends only on the size. By the mirror argument it does not depend on the order of the two sides either. So one stored number may answer both questions. And 0 is a safe sign for "unknown", since a real result is at least 1.

#### Dry run

m = 3, n = 4.

| Stored size | Down + right | Value |
|---|---|---|
| 2 × 2 | 1 + 1 | 2 |
| 2 × 3 | 1 + 2 | 3 |
| 2 × 4 | 1 + 3 | 4 |
| 3 × 3 | 3 + 3: `count(2, 3)` is read, and `count(3, 2)` is read from the same place | 6 |
| 3 × 4 | 4 + 6 | 10 |

It returns 10. There are 11 calls instead of 19. Without the mirror there would be 13.

#### Java code

```java title="Approach 2: remember each size, in either direction"
class Solution {
    public int uniquePaths(int m, int n) {
        int size = Math.max(m, n) + 1;
        return remember(m, n, new int[size][size]);
    }

    private static int remember(int rows, int cols, int[][] memo) {
        int small = Math.min(rows, cols), large = Math.max(rows, cols);
        if (small == 1) return 1;
        if (memo[small][large] == 0) {                      // every grid has at least one path
            memo[small][large] = remember(small - 1, large, memo) + remember(small, large - 1, memo);
        }
        return memo[small][large];
    }
}
```

#### Time complexity

**O(m · n).** Each size is worked out at most once, with two questions. For 17 × 17, I counted 273 calls with the mirror and 513 without it. The plain recursion would need 1,202,160,779.

#### Space complexity

**O(max(m, n)²)** as written, because the table is a square: at most 101 × 101 numbers, about 40 KB. The call stack is at most m + n − 2 calls deep.

#### The bridge to the next approach

> "The recursion fills the small sizes first and the large ones later. I can do that directly, with two loops. Then I don't need a sign for 'unknown' and no call stack."

### Approach 3: Fill the whole table

#### What I say out loud

> "Now I look at the grid itself. `ways[r][c]` is the number of paths from the start to the cell (r, c). The first row and the first column are 1. Every other cell is the one above plus the one to the left."

#### Intuition

For a 3 × 4 grid:

```text
        c = 0   1   2   3
r = 0       1   1   1   1
r = 1       1   2   3   4
r = 2       1   3   6  10          10 = 4 (above) + 6 (left)
```

Notice the diagonals that go from lower left to upper right: 1, then 1 1, then 1 2 1. This is **Pascal's triangle**, turned by 45 degrees. In Pascal's triangle each number is the sum of the two numbers above it, which is the same rule. And its numbers are known: they are the binomial coefficients. This is the second trace of a formula.

#### Algorithm

1. Make a table with m rows and n columns.
2. For each cell, row by row: in row 0 or column 0 write 1. Otherwise write the number above plus the number to the left.
3. Return the number in the last cell.

#### Why it is correct

**Invariant:** when the loops reach a cell, the cells above it and to its left are final.

A border cell can be reached in one way only, straight along the border. Any other cell is entered from above or from the left. The two groups of paths have none in common, so their numbers are added.

**No overflow:** every path to a cell can be continued to the last cell. So no entry is larger than the answer, and the answer fits in an `int`. This argument needs that there are no obstacles. [[nc-unique-paths-ii|Unique Paths II]] shows what happens with them.

#### Dry run

m = 3, n = 4.

| | c = 0 | c = 1 | c = 2 | c = 3 |
|---|---|---|---|---|
| r = 0 | 1 | 1 | 1 | 1 |
| r = 1 | 1 | 1 + 1 = 2 | 1 + 2 = 3 | 1 + 3 = 4 |
| r = 2 | 1 | 2 + 1 = 3 | 3 + 3 = 6 | 4 + 6 = 10 |

It returns 10.

#### Java code

```java title="Approach 3: fill the whole table"
class Solution {
    public int uniquePaths(int m, int n) {
        int[][] ways = new int[m][n];                       // ways[r][c] = paths from the start to (r, c)
        for (int r = 0; r < m; r++) {
            for (int c = 0; c < n; c++) {
                if (r == 0 || c == 0) ways[r][c] = 1;       // only straight along the border
                else ways[r][c] = ways[r - 1][c] + ways[r][c - 1];
            }
        }
        return ways[m - 1][n - 1];
    }
}
```

#### Time complexity

**O(m · n).** One addition per cell at most. Because of the guarantee on the answer, the largest grid in a test has 100 × 7 = 700 cells. That is very little work.

#### Space complexity

**O(m · n)** for the table.

#### The bridge to the next approach

> "Each row needs only the row before it. So one row is enough. And by symmetry I may choose which side is the row: the shorter one."

### Approach 4: Keep one row, along the shorter side

#### What I say out loud

> "I start with a row of ones. For each further row, I go from left to right and add the left neighbour to each place. The place itself still holds the number from above. I make the row as long as the shorter side."

#### Intuition

Here is the last row of the 3 × 4 grid. I use the mirrored grid, 4 rows with 3 columns, since 3 is the shorter side.

```text
row for r = 2        1    3    6
                          |    |
row for r = 3        1 +> 4 +> 10       4 = 3 + 1,  10 = 6 + 4
```

Notice that each new number is built from the old number in the same place and the new number to its left. [[cses-grid-paths-i|Grid Paths I]] explains this step in detail.

#### Algorithm

1. `shorter` = min(m, n), `longer` = max(m, n).
2. Make `row` with `shorter` ones.
3. Repeat `longer - 1` times: for c from 1 to `shorter - 1`, add `row[c - 1]` to `row[c]`.
4. Return the last entry.

#### Why it is correct

**Invariant:** after k repetitions, `row` equals row k of the table in Approach 3 (rows counted from 0). It is true at the start, since row 0 contains only ones. In a repetition, `row[c]` holds the number above and `row[c - 1]` the number to the left. Place 0 stays 1, as it should. Swapping the sides does not change the answer.

#### Dry run

m = 3, n = 4, so `shorter` = 3 and `longer` = 4.

| Repetition | `row[1]` | `row[2]` | `row` after |
|---|---|---|---|
| start | | | `1 1 1` |
| 1 | 1 + 1 = 2 | 1 + 2 = 3 | `1 2 3` |
| 2 | 2 + 1 = 3 | 3 + 3 = 6 | `1 3 6` |
| 3 | 3 + 1 = 4 | 6 + 4 = 10 | `1 4 10` |

It returns 10.

#### Java code

```java title="Approach 4: keep one row, along the shorter side"
import java.util.Arrays;

class Solution {
    public int uniquePaths(int m, int n) {
        int shorter = Math.min(m, n), longer = Math.max(m, n);
        int[] row = new int[shorter];
        Arrays.fill(row, 1);                                // the first row: one path to each cell
        for (int r = 1; r < longer; r++) {
            for (int c = 1; c < shorter; c++) {
                row[c] += row[c - 1];                       // above (old value) + left (new value)
            }
        }
        return row[shorter - 1];
    }
}
```

#### Time complexity

**O(m · n)**: (m − 1)(n − 1) additions.

#### Space complexity

**O(min(m, n)).** With the guarantee on the answer, the shorter side is at most 17.

#### The bridge to the next approach

> "Twice I've seen signs of a formula: all paths are words with the same letters, and the table is Pascal's triangle. So let me count the words directly. A path has m + n − 2 moves, and m − 1 of them go down. If I choose the places of the D's, the word is fixed. That's a binomial coefficient, and it needs one short loop."

### Approach 5: Choose the places of the down moves (recommended)

#### What I say out loud

> "Every path has m − 1 moves down and n − 1 moves right. Only the order differs. So the number of paths is the number of ways to choose m − 1 places out of m + n − 2. I compute this with a loop: multiply, then divide. If I do it in the right order, each division is exact. And I use a `long` for the product."

#### Intuition

The number of ways to choose k things out of N is written C(N, k) and called a **binomial coefficient**. For the 3 × 4 grid there are 5 moves, and 2 of them go down:

```text
place     1 2 3 4 5
          D D R R R        D R D R R        D R R D R        D R R R D
          R D D R R        R D R D R        R D R R D
          R R D D R        R R D R D
          R R R D D
                                              4 + 3 + 2 + 1 = 10
```

Now the loop. Let `small` and `large` be the two sides, each minus 1. For 3 × 4 that is 2 and 3. The formula written out is

```text
             (large + 1) · (large + 2) · … · (large + small)
C(N, small) = ------------------------------------------------
                       1    ·    2     · … ·     small
```

I don't multiply everything first. In round i, I multiply by `large + i` and divide by i at once. The numbers I get on the way have a meaning: after round i, I have the number of paths for a grid with i + 1 rows and `large + 1` columns. So the loop walks down the last column of the table, without the rest of the table.

```text
        c = 0   1   2   3
r = 0       1   1   1  [ 1]     start
r = 1       1   2   3  [ 4]     · 4 / 1
r = 2       1   3   6  [10]     · 5 / 2
```

#### Algorithm

1. `small` = min(m, n) − 1 and `large` = max(m, n) − 1.
2. `ways` = 1, as a `long`.
3. For i from 1 to `small`: `ways = ways * (large + i) / i`.
4. Return `ways` as an `int`.

#### Why it is correct

- **Paths and choices match one to one.** From a path I read the places of its D's. From a set of places I can write the word, and it is a legal path: with exactly m − 1 D's and n − 1 R's it ends in the last cell and never leaves the grid.
- **Each division has no remainder.** After round i, `ways` is C(large + i, i), which is a number of paths, so a whole number. The step from one round to the next is C(large + i, i) = C(large + i − 1, i − 1) · (large + i) / i. The product before the division is therefore a multiple of i.
- **No overflow in the `long`.** The values after each round never get smaller, because the factor (large + i) / i is at least 1. So they are at most the answer, 2 · 10^9. A factor `large + i` is at most 198. So a product is below 4 · 10^11, and a `long` goes up to about 9.2 · 10^18.

**The 20-second version to say to the interviewer:**

> "Every path is a word with m minus 1 D's and n minus 1 R's, and every such word is a path. So I count in how many ways I can choose the places of the D's. I compute this binomial coefficient by multiplying and dividing in turn. After each round the value is itself a number of paths, so the division is exact, and it never gets larger than the answer."

#### Dry run

m = 3, n = 4: `small` = 2, `large` = 3.

| i | `ways * (large + i)` | Divided by i | Meaning of the new `ways` |
|---|---|---|---|
| start | | 1 | paths in a 1 × 4 grid |
| 1 | 1 · 4 = 4 | 4 | paths in a 2 × 4 grid |
| 2 | 4 · 5 = 20 | 10 | paths in a 3 × 4 grid |

It returns 10.

#### Java code

```java title="Approach 5: choose the places of the down moves (recommended)"
class Solution {
    public int uniquePaths(int m, int n) {
        int small = Math.min(m, n) - 1;                     // moves along the shorter side
        int large = Math.max(m, n) - 1;                     // moves along the longer side
        long ways = 1;
        for (int i = 1; i <= small; i++) {
            ways = ways * (large + i) / i;                  // now C(large + i, i): always a whole number
        }
        return (int) ways;                                  // the statement promises at most 2 * 10^9
    }
}
```

#### Time complexity

**O(min(m, n)).** One multiplication and one division per round. With the guarantee on the answer, there are at most 16 rounds.

#### Space complexity

**O(1).**

## 5. Comparison table

m, n = the sides of the grid, W = the answer. No approach depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. First move, then the rest | O(W), exponential for squares | O(W), exponential for squares | O(m + n) call stack |
| 2. Remember each size | O(m · n) | O(m · n) | O(max(m, n)²) |
| 3. Fill the whole table | O(m · n) | O(m · n) | O(m · n) |
| 4. One row | O(m · n) | O(m · n) | O(min(m, n)) |
| 5. Choose the places | O(min(m, n)) | O(min(m, n)) | O(1) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. First move | Three lines, shows the rule | Billions of calls for the largest answers | To explain the idea |
| 2. Remember each size | Small change; shows the symmetry | Table and call stack | If you already have the recursion |
| 3. Whole table | Easy to check by hand; works with obstacles after a small change | More memory than needed | If the interviewer wants to see the table |
| 4. One row | Short, no large products | Not as fast as the formula | If obstacles or prices may come next |
| 5. Choose the places | One short loop, no table | Works only for an empty grid; the product needs a `long` | The answer to this question |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** describe the table in two sentences, because it is the general method. Then say that an empty grid has a formula, and write Approach 5. If the interviewer wants the table, write Approach 4. Both are short.

**Is it optimal?** For these limits there is nothing left to gain: at most 16 rounds.

**When another one is better in practice:** as soon as cells can be blocked or have prices, the formula is useless, and the table still works. That is why it is good to know both.

**Where to stop:** when you have explained why the division is exact and why a `long` is enough. These two points are the difficult part of the formula.

## 7. Interview script: code it and test it

### What I say while coding

> "I count moves, not cells. That's why I subtract 1 from both sides."

> "I choose the places of the shorter kind of moves. That gives fewer rounds, and the result is the same."

> "The multiplication comes first, then the division. The other way round, the division would cut off a remainder."

> "`ways` is a `long`. The result fits in an `int`, but the product before the division may not."

### Testing out loud

**A normal case, 3 × 7:** `small` = 2, `large` = 6. 1 · 7 / 1 = 7, then 7 · 8 / 2 = 28. It returns 28. Correct.

**The same grid turned, 7 × 3:** `small` and `large` are the same numbers. It returns 28. Correct.

**1 × 1:** both are 0. The loop does not run. It returns 1. Correct.

**One row, 1 × 100:** `small` = 0. The loop does not run. It returns 1. Correct.

**A narrow grid, 100 × 2:** `small` = 1, `large` = 99. 1 · 100 / 1 = 100. It returns 100. Correct: the one move to the right can be made in any of the 100 rows.

**The largest square, 17 × 17:** 16 rounds. In the last one, 300,540,195 · 32 = 9,617,286,240, divided by 16 is 601,080,390. The product is larger than an `int`, so the `long` is really needed. It returns 601080390. Correct.

**The largest answer, 8 × 69:** `small` = 7, `large` = 68. It returns 1984829850, which is below 2,147,483,647. Correct.

My tests go through all 1,773 pairs (m, n) whose answer is at most 2 · 10^9, and compare with exact calculations in `BigInteger`.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | No obstacles, symmetry, size of the answer |
| Recursion | 5 min | First move, one row left, cost |
| Table | 7 min | Meaning of an entry, one row |
| Formula | 8 min | Words of D and R, choose the places |
| Code | 5 min | Loop, `long`, order of the operations |
| Test | 5 min | 3 × 7, 1 × 1, 100 × 2, 17 × 17 |
| Challenges and follow-ups | 10 min | Exact division, overflow, obstacles |
| Reserve | 2 min | |

**Where the time should go:** into the two reasons behind the formula: why paths and choices match, and why the loop is exact.

**If you get stuck:**

1. Without an idea for the formula, stay with the table. It is a complete answer.
2. If you forgot the formula for C(N, k), look at the last column of a small table: 1, 4, 10, 20. Ask by which fraction each number was multiplied: 4/1, 5/2, 6/3.
3. If you are not sure whether to use m or m − 1, test with 1 × 1 and 2 × 2. The answers must be 1 and 2.

## 9. Interviewer challenges

### About the numbers

#### You divide integers in a loop. How do you know that nothing is cut off?

**What they are testing:** whether the exact division is a reason or luck.

**How to reason:** give the value after each round a meaning. If it counts something, it is a whole number.

**What I say:** "After round i the value is the number of paths in a grid with i + 1 rows and `large` + 1 columns. A number of paths is a whole number. So the product before the division was a multiple of i. This depends on dividing by 1, 2, 3 in this order. If I divided by `small` first and by 1 last, a value on the way could be a fraction. For 4 × 4 I'd get 12 instead of 20."

**Nuance:** another safe way is to divide out the greatest common divisor before multiplying. It also keeps the products smaller, but it is more code.

#### Would an `int` be enough for `ways`? The answer fits, after all.

**What they are testing:** whether you check intermediate values.

**How to reason:** look for the largest product before a division.

**What I say:** "No. The product is up to `large + i` times larger than the value. With an `int`, 16 × 16 returns −131213633 instead of 155117520. Of all legal inputs, 192 give a wrong result. The largest product I found is 27,839,512,800, for 16 × 20. That's about 13 times the limit of an `int`, and nothing for a `long`."

**Nuance:** in the table from Approach 4 an `int` is enough. There are only additions, and no entry is larger than the answer.

#### Can't you compute (m + n − 2)! and divide by the two other factorials?

**What they are testing:** whether you know how fast factorials grow.

**How to reason:** which is the largest factorial that fits in a `long`?

**What I say:** "In theory yes. In a `long`, only up to 20!. A grid with 2 × 21 needs 21!, and there my test already returned −1 instead of 21. With `BigInteger` it would work, but the loop does the same with small numbers, because it divides early."

**Nuance:** if the answer is wanted modulo a prime and there are many questions, factorials are the right tool: prepare them modulo the prime, and replace the division by a modular inverse.

### About the choice of the method

#### Why did you show the table at all, if the formula is better?

**What they are testing:** whether you see which part of the problem the formula depends on.

**How to reason:** what must be true so that every order of moves is a path?

**What I say:** "The formula needs that every order of the moves is allowed. One blocked cell breaks this, or a price for the cells. The table needs only that I know from where a cell can be entered. So the formula is the best answer for this question, and the table is the method that I can change."

**Nuance:** with only a few blocked cells, both ideas can be combined: count all paths by formula and subtract those that hit a blocked cell. This is worth it only for very large grids.

## 10. Follow-up questions the interviewer might ask

**"What if some cells are blocked?"**
Fill the table and write 0 into blocked cells. O(m · n) time, O(n) space: [[nc-unique-paths-ii|Unique Paths II]].

**"What if each cell has a price, and I want the cheapest path?"**
The same table with a minimum instead of the sum: [[nc-minimum-path-sum|Minimum Path Sum]]. O(m · n) time, O(n) space.

**"m and n are up to 10^6, and the answer is wanted modulo 10^9 + 7."**
Compute the factorials modulo 10^9 + 7 once, up to m + n. Divide with modular inverses. O(m + n) time and space for the preparation, then O(1) for each question besides the inverses, which can be prepared too. [[cses-binomial-coefficients|Binomial Coefficients]] is this task.

**"The robot may also move diagonally."**
Then paths have different lengths, and the formula with one binomial coefficient is not enough. The table still works with a third summand. O(m · n) time.

**"Return the k-th path in alphabetical order, with D before R."**
Decide move by move. Count the paths that begin with D: it is the number for the grid with one row less. If k is at most this number, take D. Otherwise subtract it from k and take R. There are m + n − 2 decisions, each with one binomial coefficient or one look into the table.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Counting cells instead of moves.** C(m + n, m) gives `120` for 3 × 7 instead of `28` (verified). A side with m cells has m − 1 moves.
- **Believing that the guarantee covers everything.** "The answer fits in an `int`" says nothing about products on the way.
- **Learning only the formula.** The next question is often about obstacles, and there it does not help.

### Implementation mistakes

> [!MISTAKE] Going through the middle of Pascal's triangle
> A different loop multiplies by `total - i + 1` instead of `large + i`, where `total` = m + n − 2. It is right too, if the number of rounds is the smaller side. If you always do m − 1 rounds, then 100 × 2 goes through C(100, 50). This overflows even a `long`, and the result is `0` instead of `100` (verified). The same grid turned, 2 × 100, gives the right answer, so a test in one direction is not enough.

- **Dividing before multiplying.** `ways * ((large + i) / i)` cuts off the remainder. For 3 × 4 it gives `8` instead of `10` (verified).
- **Computing with `double` and casting to `int`.** For 7 × 8 the value is 1715.9999999999998, and the cast makes `1715` out of it, not `1716` (verified). With `Math.round` all legal inputs were right in my test, but the `long` needs no such luck.
- **Starting the row with zeros.** Then all sums are 0, and the table solution returns `0` (verified).
- **One repetition too many in Approach 4.** If the outer loop starts at 0, 3 × 4 gives `15` instead of `10` (verified). This is the answer for 3 × 5, one line too many.

## 12. Pattern recognition

**The pattern:** counting on a grid with dynamic programming, and the special case in which the count is a binomial coefficient. The lessons [[a11-2d-dp|2D DP]] and [[a11-grid-dp|Grid DP]] cover the general method.

**Signals in the problem statement:**

- Only two kinds of moves, and the goal fixes how many of each are needed.
- Nothing distinguishes the cells: no obstacles, no prices. Then look for a formula.
- "How many different paths", with a promise about the size of the answer. Check the size of the intermediate values.

**Related problems in this list:**

- [[cses-grid-paths-i|Grid Paths I]]: traps in the grid and a modulus. It explains the table from the beginning.
- [[nc-unique-paths-ii|Unique Paths II]]: this problem with obstacles.
- [[nc-minimum-path-sum|Minimum Path Sum]]: prices instead of counts.
- [[cses-binomial-coefficients|Binomial Coefficients]]: many questions, modulo a prime.
- [[nc-climbing-stairs|Climbing Stairs]]: another count that can be done step by step or with binomial coefficients.

**Takeaway:** if all solutions consist of the same moves in a different order, count the orders.

## 13. 60-second revision card

**Key insight:** a path is a word with m − 1 D's and n − 1 R's. Choose the places of one letter.

**Invariant:** after round i, `ways` is C(large + i, i), the number of paths in a grid with i + 1 rows and `large + 1` columns.

**Complexity:** O(min(m, n)) time, O(1) space. The table: O(m · n) time, O(min(m, n)) space.

**Code skeleton:**

```java fragment="public int uniquePaths(int m, int n)" title="Unique Paths with the formula"
int small = Math.min(m, n) - 1, large = Math.max(m, n) - 1;
long ways = 1;
for (int i = 1; i <= small; i++) ways = ways * (large + i) / i;
return (int) ways;
```

**Main traps:**

- m − 1 and n − 1 moves, not m and n.
- Multiply first, then divide, by 1, 2, 3 in this order.
- `long` for the product.
- The formula works only for an empty grid.

**What to say in one breath:** "With a table, each cell is the sum of the one above and the one to the left. But without obstacles every path is a word with m minus 1 downs and n minus 1 rights, so I choose the places of the downs. I multiply and divide in turn; after each round the value is itself a number of paths, so the division is exact. A `long` is enough for the products."
