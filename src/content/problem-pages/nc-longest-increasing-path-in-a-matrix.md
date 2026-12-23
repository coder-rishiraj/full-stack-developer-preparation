---
problemId: nc-longest-increasing-path-in-a-matrix
title: Longest Increasing Path In a Matrix
source: neetcode
sourceUrl: https://leetcode.com/problems/longest-increasing-path-in-a-matrix/
difficulty: hard
patterns: [2d-dp, memoization, dfs, topological-sort, grid-dp]
relatedLessons: [a11-grid-dp, a11-memoization, a9-grid-search, a6-dfs, a8-topological-sorting, a1-recursion]
companies: []
timeToSolve: 45
---

## 1. Problem restatement

You get a table `matrix` with whole numbers. You may start in any cell. In each step you go up, down, left or right to a neighbouring cell, but only if its number is larger than the number of the cell you are in. Return the largest number of cells that such a walk can visit.

**Example 1**

- Input: `matrix = [[9, 9, 4], [6, 6, 8], [2, 1, 1]]`
- Output: `4`
- Why: start at the 1 in the middle of the last row and go 1, 2, 6, 9.

**Example 2**

- Input: `matrix = [[3, 4, 5], [3, 2, 6], [2, 2, 1]]`
- Output: `4`
- Why: the walk is 3, 4, 5, 6. Diagonal steps are not allowed.

**Example 3**

- Input: `matrix = [[1]]`
- Output: `1`
- Why: a single cell is a walk with one cell.

**What the problem statement guarantees**

- The matrix has m rows and n columns, with 1 ≤ m, n ≤ 200.
- 0 ≤ `matrix[i][j]` ≤ 2^31 − 1.
- You may not leave the matrix, and there is no step from one border to the opposite one.

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. A first correct version is not long. The questions behind it are why it is slow, and what happens on the largest matrix.

**How to practise**

1. Set a timer for 45 minutes and talk out loud.
2. Solve Example 1 by hand. For each cell, write down the length of the longest walk that starts there. In which order did you find the numbers?
3. Say a first solution. Why can it be slow, although the matrix has only 40,000 cells?
4. Ask yourself whether a walk can ever come back to a cell it has visited.
5. Write a solution, and think of a 200 × 200 matrix in which one walk visits every cell. Does your program survive it?

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Look at one cell with the number 6. Many walks may come to it. Does the best continuation from this 6 depend on how you got there?

> [!HINT] Hint 2: the kind of tool you need
> The longest walk from a cell is 1 plus the longest walk from its best larger neighbour. Work out each cell once and store the result. Because the numbers grow with each step, no walk can run in a circle.

> [!HINT] Hint 3: almost the whole plan
> To avoid deep recursion, turn the order round. A cell without a larger neighbour has the length 1. Remove all these cells at once. Among the remaining cells, some have now lost all their larger neighbours: they have the length 2. Go on layer by layer, with a counter of larger neighbours for each cell. The number of layers is the answer.

**Check yourself before revealing the walkthrough**

- [ ] Example 1 and Example 2 give 4, and `[[1]]` gives 1
- [ ] A matrix with equal numbers everywhere gives 1
- [ ] `[[2147483647, 0]]` gives 2
- [ ] A 200 × 200 matrix with one walk through all cells gives 40000 without a crash
- [ ] I can explain why no marks for visited cells are needed

## 3. Interview script: understand the problem (≈4 min)

**Me:** I look for the longest walk with growing numbers. Is the length the number of cells or the number of steps?

**Interviewer:** The number of cells. A single cell has the length 1.

**Me:** Must each number be strictly larger than the one before? Could I go from a 6 to another 6?

**Interviewer:** No, strictly larger.

**Me:** Good, that's important. If equal numbers were allowed, I could walk back and forth between two equal cells. With strictly larger numbers I can never return to a cell. Can I start anywhere, and end anywhere?

**Interviewer:** Yes. Both are free.

**Me:** Then I do Example 1 by hand. I write next to each number the longest walk that starts there. The large numbers are the easiest: from a 9 I can't go anywhere.

```text
numbers           longest walk that starts in the cell

9  9  4           1  1  2        4 -> 9  or  4 -> 8
6  6  8           2  2  1        6 -> 9
2  1  1           3  4  2        2 -> 6 -> 9,   1 -> 2 -> 6 -> 9
```

**Me:** I started with the cells that have no larger neighbour. Then the cells next to them were easy. For the 1 in the middle, I compared its neighbours: the 6 above has 2 and the 2 on the left has 3. So it gets 3 + 1 = 4. I never had to look at a whole walk, only at the numbers of the neighbours.

**Interviewer:** That sounds like a plan. What about the size?

**Me:** You haven't told me. How large is the matrix, and how large are the numbers?

**Interviewer:** Up to 200 by 200, and the numbers go from 0 to the largest `int`.

**Me:** So 40,000 cells. And a walk can have up to 40,000 cells too, if it winds through the whole matrix. I should keep that in mind for the recursion depth. And I shouldn't use a special number as a border or calculate with the numbers, because every `int` from 0 up is possible.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ m, n ≤ 200 | At most 40,000 cells and 159,200 looks from a cell to a neighbour. Constant work for each of them is fast. The longest walk can have 40,000 cells. |
| 0 ≤ `matrix[i][j]` ≤ 2^31 − 1 | I only compare numbers. Adding 1 to the largest one would overflow. |
| Four directions, no wrap-around | Each cell has 2, 3 or 4 neighbours in a large matrix. In a single row or column it has fewer. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Strictly larger | Equal neighbours are not connected. There are no circles. |
| The length counts cells | A cell without a larger neighbour has the length 1, not 0. |
| Start and end are free | The answer is the maximum over all cells. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The matrix must not be changed | The caller may still need it. My solutions only read it. |
| All rows have the same length | The word matrix says so, and the statement gives one n for all rows. |

### Edge cases I will keep in mind

- One cell: `[[1]]`.
- All numbers equal: `[[7, 7], [7, 7]]`, answer 1.
- One row: `[[1, 2, 3, 2]]`, and one column: `[[4], [3], [5]]`.
- The limits of the numbers: `[[2147483647, 0]]`, answer 2.
- The longest possible walk: a 200 × 200 matrix in which the numbers wind through all cells, answer 40000.

## 4. Think out loud: from first idea to best solution

> "From each cell I can try all growing walks. That's right, but many walks meet in the same cell, and then the rest is searched again. So I store the best length for each cell. This gives a fast solution. Its weak point is the depth of the recursion, which can reach 40,000. I can avoid it if I find an order in which all cells can be handled without recursion. Sorting by the number is one such order. Removing the cells in layers is another one, and it needs no sorting."

It helps to see the matrix as a **graph**: a set of points with arrows between them. Each cell is a point. An arrow goes from a cell to each neighbour with a larger number. A walk follows the arrows. This is the graph of Example 1.

```mermaid title="Example 1 as a graph: arrows lead to larger neighbours"
flowchart LR
    G["(2,1) = 1"] --> F["(2,0) = 2"]
    G --> D["(1,1) = 6"]
    F --> C["(1,0) = 6"]
    C --> A["(0,0) = 9"]
    D --> B["(0,1) = 9"]
    D --> E["(1,2) = 8"]
    H["(0,2) = 4"] --> B
    H --> E
    I["(2,2) = 1"] --> E
```

Notice that there is no way to follow the arrows in a circle. Each arrow makes the number larger, and a circle would have to come back to its first number. A graph with arrows and without circles is called a **DAG** (directed acyclic graph). The two cells with a 6 are neighbours, but there is no arrow between them.

### Approach 1: Try every growing walk (too slow)

#### What I say out loud

> "Let walk(r, c) be the length of the longest walk that starts in this cell. I look at the four neighbours. For each larger one I ask for its longest walk, and I take the best answer plus 1 for the cell itself. I do this for every start cell and take the maximum."

#### Intuition

This is a **depth-first search**, or [[a6-dfs|DFS]]: go one way to its end, then come back and try the next way. Here are all calls for the start cell (2, 1) of Example 1.

```mermaid title="All calls of walk(2,1)"
flowchart TD
    A["walk(2,1), number 1: returns 4"] -->|up| B["walk(1,1), number 6: returns 2"]
    A -->|left| C["walk(2,0), number 2: returns 3"]
    B -->|up| D["walk(0,1), number 9: returns 1"]
    B -->|right| E["walk(1,2), number 8: returns 1"]
    C -->|up| F["walk(1,0), number 6: returns 2"]
    F -->|up| G["walk(0,0), number 9: returns 1"]
```

Notice that the larger neighbour is not always the better one. The 6 above gives only 2, and the smaller number 2 on the left gives 3. A small next number leaves more room. But going to the smallest larger neighbour is not a safe rule either, because its own neighbours may be small. So both are tried.

#### Algorithm

1. `walk(r, c)`: set `after = 0`.
2. For each neighbour inside the matrix with a larger number, set `after` to the maximum of `after` and `walk` of this neighbour.
3. Return `after + 1`.
4. The answer is the maximum of `walk(r, c)` over all cells.

#### Why it is correct

- **It covers all walks:** a walk from (r, c) either ends there, or its next cell is a larger neighbour. All of these are tried.
- **It ends:** the number grows with each call, and there are only finitely many cells. So no cell can appear twice in one chain of calls. That's why no marks for visited cells are needed.
- **The start:** every possible start cell is tried.

#### Dry run

Example 1, one row for each start cell.

| Start | Number | Larger neighbours and their results | Returns | Calls | `best` |
|---|---|---|---|---|---|
| (0,0) | 9 | none | 1 | 1 | 1 |
| (0,1) | 9 | none | 1 | 1 | 1 |
| (0,2) | 4 | 8 gives 1, 9 gives 1 | 2 | 3 | 2 |
| (1,0) | 6 | 9 gives 1 | 2 | 2 | 2 |
| (1,1) | 6 | 9 gives 1, 8 gives 1 | 2 | 3 | 2 |
| (1,2) | 8 | none | 1 | 1 | 2 |
| (2,0) | 2 | 6 gives 2 | 3 | 3 | 3 |
| (2,1) | 1 | 6 gives 2, 2 gives 3 | 4 | 7 | 4 |
| (2,2) | 1 | 8 gives 1 | 2 | 2 | 4 |

There are 23 calls in total. It returns `4`.

#### Java code

```java title="Approach 1: try every growing walk (only for small matrices)"
class Solution {
    private static final int[][] STEPS = {{-1, 0}, {1, 0}, {0, -1}, {0, 1}};

    public int longestIncreasingPath(int[][] matrix) {
        int best = 0;
        for (int r = 0; r < matrix.length; r++) {
            for (int c = 0; c < matrix[0].length; c++) best = Math.max(best, walk(matrix, r, c));
        }
        return best;
    }

    /** The number of cells on the longest increasing path that starts at (r, c). */
    private static int walk(int[][] matrix, int r, int c) {
        int after = 0;                                      // the longest path behind this cell
        for (int[] s : STEPS) {
            int nr = r + s[0], nc = c + s[1];
            if (nr < 0 || nc < 0 || nr == matrix.length || nc == matrix[0].length) continue;
            if (matrix[nr][nc] > matrix[r][c]) after = Math.max(after, walk(matrix, nr, nc));
        }
        return after + 1;                                   // + 1 for the cell itself
    }
}
```

#### Time complexity

**Exponential in the worst case.** Take a matrix in which each number is its row plus its column. From each cell, one can go right or down, so the walks are all paths of a grid. I counted the calls: 53 for 3 × 3, 705,310 for 10 × 10. For 20 × 20 the number is 5.4 · 10^11, and for 50 × 50 it is 4 · 10^29. The answer in this matrix is small, only m + n − 1. The number of walks makes it slow, not their length.

#### Space complexity

**O(m · n)** for the call stack in the worst case: one open call for each cell of the current walk, and a walk can visit all cells.

#### The bridge to the next approach

> "In the 10 × 10 matrix there are 100 cells and 705,310 calls. So the same cells are asked thousands of times. Does the result for a cell depend on how I got there? The number only grew on the way, so none of the earlier cells can appear again. The rest of the walk depends on the cell alone. So one stored number per cell is enough."

### Approach 2: Store the result of each cell (fast, but the recursion can be too deep)

#### What I say out loud

> "I add a table `memo` with one place per cell. 0 means 'not known yet', since every real length is at least 1. Before I look at the neighbours, I check the table. After I've found the best length, I write it down."

#### Intuition

This is [[a11-memoization|memoization]]: a recursion that writes its results down. It is also dynamic programming on a grid. But unlike in [[cses-grid-paths-i|Grid Paths I]], one can't fill the table row by row. A cell may depend on the cell above, below, left or right, wherever the larger numbers are. The recursion finds a valid order by itself.

```text
an arrow leads to a cell whose result is needed first

[[9, 9, 4],       9    9 <- 4
 [6, 6, 8],       ^    ^    v        4 needs 9 and 8
 [2, 1, 1]]       6    6 -> 8        6 (middle) needs 9 and 8
                  ^    ^    ^
                  2 <- 1    1        1 (middle) needs 6 and 2
```

Notice that the arrows point to the left, to the right, up and down. No fixed direction through the matrix would respect all of them.

#### Algorithm

1. Make a table `memo` with zeros.
2. `longestFrom(r, c)`: if `memo[r][c]` is not 0, return it.
3. Otherwise compute the result as in Approach 1, store it, and return it.
4. The answer is the maximum over all cells.

#### Why it is correct

The result of a cell depends only on the matrix and the cell. So a stored result is right for every later question. It is written after all calls for the larger neighbours have returned, so it is complete. And a call can never meet an unfinished call for the same cell, because on the way the numbers only grow.

#### Dry run

Example 1. The table shows what each start cell adds.

| Start | What happens | Stored |
|---|---|---|
| (0,0) | no larger neighbour | (0,0) = 1 |
| (0,1) | no larger neighbour | (0,1) = 1 |
| (0,2) | asks (1,2), which has no larger neighbour; **reads** (0,1) | (1,2) = 1, (0,2) = 2 |
| (1,0) | **reads** (0,0) | (1,0) = 2 |
| (1,1) | **reads** (0,1) and (1,2) | (1,1) = 2 |
| (1,2) | already stored, **read** | |
| (2,0) | **reads** (1,0) | (2,0) = 3 |
| (2,1) | **reads** (1,1) = 2 and (2,0) = 3 | (2,1) = 4 |
| (2,2) | **reads** (1,2) | (2,2) = 2 |

There are 18 calls: 9 from the start loop, and one for each of the 9 arrows in the graph. It returns `4`.

#### Java code

```java title="Approach 2: store the result of each cell (only for small depth)"
class Solution {
    private static final int[][] STEPS = {{-1, 0}, {1, 0}, {0, -1}, {0, 1}};

    public int longestIncreasingPath(int[][] matrix) {
        int rows = matrix.length, cols = matrix[0].length, best = 0;
        int[][] memo = new int[rows][cols];                 // 0 = not worked out yet
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < cols; c++) best = Math.max(best, longestFrom(matrix, r, c, memo));
        }
        return best;
    }

    /** The number of cells on the longest increasing path that starts at (r, c). Works it out once. */
    private static int longestFrom(int[][] matrix, int r, int c, int[][] memo) {
        if (memo[r][c] != 0) return memo[r][c];             // asked before
        int after = 0;
        for (int[] s : STEPS) {
            int nr = r + s[0], nc = c + s[1];
            if (nr < 0 || nc < 0 || nr == matrix.length || nc == matrix[0].length) continue;
            if (matrix[nr][nc] > matrix[r][c]) after = Math.max(after, longestFrom(matrix, nr, nc, memo));
        }
        memo[r][c] = after + 1;
        return memo[r][c];
    }
}
```

#### Time complexity

**O(m · n).** The four directions of a cell are tried only once, when its result is not known yet. For the largest matrix I counted 119,600 calls: 40,000 from the start loop and one for each of the 79,600 pairs of neighbours, if no two neighbours are equal.

#### Space complexity

**O(m · n)** for the table, and **O(m · n) for the call stack** in the worst case. The second part is the problem. I built a 200 × 200 matrix whose numbers go down the first column, up the second one, and so on. The first call then goes 40,000 calls deep.

I tried this with JDK 17 and default settings on my computer. With 15,000 cells it worked. With 20,000 and with all 40,000 cells, it ended with a `StackOverflowError`. In a thread with a stack of 512 MB, it returned 40000. The limit depends on the JVM and its settings, so I can't promise any depth.

#### The bridge to the next approach

> "The amount of work is right. Only the recursion is risky. What does the recursion do for me? It finds an order in which every cell comes after the cells it needs. Can I name such an order without searching? Arrows always lead to larger numbers. So if I handle the cells sorted by their number, all arrows point in one direction of my list. Then a loop is enough."

### Approach 3: Handle the cells in the order of their numbers

#### What I say out loud

> "I sort all cells by their number, from small to large. For each cell, I store the longest walk that ends there. It's 1 plus the best value of the smaller neighbours. They have smaller numbers, so they came earlier in the list and are finished."

#### Intuition

I change the meaning of the table. In Approach 2 it said how long a walk can still get from here. Now it says how long a walk can be when it arrives here. The maximum over all cells is the same, because every walk has both a start and an end.

```text
sorted numbers    1  1  2  4  6  6  8  9  9

walk that ends    4  3  1
in the cell       3  2  3
                  2  1  1
```

Notice the 9 in the upper left corner. It has the value 4, because the walk 1, 2, 6, 9 ends there. In Approach 2 the 4 was in the cell with the 1.

To sort the cells, I have to keep the number and the position together. I pack both into one `long`: the number, moved 16 bits to the left, and the index of the cell in the lower 16 bits. An index is at most 39,999, and 16 bits hold values up to 65,535. Sorting these `long` values sorts by the number first.

#### Algorithm

1. Pack each cell into a `long` and sort the array.
2. Go through it from the smallest to the largest. For each cell, find the largest `endingAt` value among the neighbours with a smaller number.
3. Store this value plus 1, and update the best result.

#### Why it is correct

**Invariant:** when a cell is handled, all cells with a smaller number have their final value. This holds because of the sorted order. The last step into a cell comes from a smaller neighbour, or the walk starts here. So 1 plus the best smaller neighbour is right.

Cells with equal numbers come in some order, by their index. That does not matter, because there is no arrow between equal cells, so they never read each other.

#### Dry run

Example 1.

| Cell | Number | Smaller neighbours: number and value | `endingAt` | `best` |
|---|---|---|---|---|
| (2,1) | 1 | none | 1 | 1 |
| (2,2) | 1 | none | 1 | 1 |
| (2,0) | 2 | 1 has 1 | 2 | 2 |
| (0,2) | 4 | none | 1 | 2 |
| (1,0) | 6 | 2 has 2 | 3 | 3 |
| (1,1) | 6 | 1 has 1 | 2 | 3 |
| (1,2) | 8 | 4 has 1, 1 has 1, 6 has 2 | 3 | 3 |
| (0,0) | 9 | 6 has 3 | 4 | 4 |
| (0,1) | 9 | 6 has 2, 4 has 1 | 3 | 4 |

It returns `4`.

#### Java code

```java title="Approach 3: handle the cells in the order of their numbers"
import java.util.Arrays;

class Solution {
    private static final int[][] STEPS = {{-1, 0}, {1, 0}, {0, -1}, {0, 1}};

    public int longestIncreasingPath(int[][] matrix) {
        int rows = matrix.length, cols = matrix[0].length, best = 0;
        long[] order = new long[rows * cols];               // value in the high bits, cell in the low 16
        for (int cell = 0; cell < order.length; cell++) {
            order[cell] = (long) matrix[cell / cols][cell % cols] << 16 | cell;
        }
        Arrays.sort(order);                                 // smallest value first

        int[][] endingAt = new int[rows][cols];             // longest path that ends in this cell
        for (long entry : order) {
            int cell = (int) (entry & 0xFFFF), r = cell / cols, c = cell % cols;
            int before = 0;
            for (int[] s : STEPS) {
                int nr = r + s[0], nc = c + s[1];
                if (nr < 0 || nc < 0 || nr == rows || nc == cols) continue;
                if (matrix[nr][nc] < matrix[r][c]) before = Math.max(before, endingAt[nr][nc]);
            }
            endingAt[r][c] = before + 1;
            best = Math.max(best, before + 1);
        }
        return best;
    }
}
```

#### Time complexity

**O(m · n · log(m · n))** for sorting the m · n cells. The loop after it takes O(m · n). For 40,000 cells, log₂ is about 15, so this is roughly 600,000 comparisons plus 160,000 looks at neighbours. That is fast.

#### Space complexity

**O(m · n)**: one `long` and one `int` per cell, together about 480 KB for the largest matrix. There is no recursion of my own. The sorting method needs little extra space.

#### The bridge to the next approach

> "This is safe and short. Is the sorting necessary? I sort all 40,000 numbers, although I only need to know which of two neighbours comes first. In my solution by hand I didn't sort either. I took the cells without a larger neighbour, then the cells that only needed those, and so on. I can do that with a counter for each cell: how many larger neighbours are still open?"

### Approach 4: Remove the cells layer by layer (recommended)

#### What I say out loud

> "For each cell I count its larger neighbours. Cells with the count 0 form the first layer. A walk that starts there has the length 1. I remove this layer, and each smaller neighbour of a removed cell loses one from its count. Cells that get to 0 form the next layer. The number of layers is the length of the longest walk."

#### Intuition

Handling the points of a graph only when everything they depend on is done is called **[[a8-topological-sorting|topological sorting]]**. Doing it with counters and a queue is known as Kahn's algorithm. Here is the matrix of Example 1, layer by layer. A dot is a removed cell.

```text
numbers         layer 1          layer 2          layer 3        layer 4

9  9  4        [9][9] 4          .  .  [4]        .  .  .        .  .  .
6  6  8         6  6 [8]        [6][6]  .         .  .  .        .  .  .
2  1  1         2  1  1          2  1  [1]       [2] 1  .        .  [1] .

larger          0  0  2          .  .  0          .  .  .        .  .  .
neighbours      1  2  0          0  0  .          .  .  .        .  .  .
still there     1  2  1          1  2  0          0  1  .        .  0  .
```

Notice the 1 in the middle of the last row. After layer 2, its larger neighbour 6 is gone, but the 2 on the left is still there. So it has to wait. It is removed in layer 4, and this is its longest walk: 1, 2, 6, 9. Each cell is removed in the layer whose number is the length of its longest walk.

The lower part shows the counters at the moment when a layer begins.

#### Algorithm

1. For each cell, count the larger neighbours in `larger[r][c]`. Put the cells with 0 into a queue.
2. As long as the queue has cells: add 1 to `layers`. Take out all cells that are in the queue at this moment. For each smaller neighbour of such a cell, reduce its counter by 1. If the counter gets to 0, append the neighbour to the queue.
3. Return `layers`.

#### Why it is correct

**Claim:** the cells of layer k are exactly the cells whose longest walk has k cells.

- **Layer 1:** no larger neighbour means that the walk ends at once, so the length is 1.
- **Layer k:** a cell gets the counter 0 when its last larger neighbour is removed. If this happens in layer k − 1, then this neighbour has a walk of k − 1 cells, and no other larger neighbour has a longer one, because all others were removed in the same layer or before. So the longest walk of the cell has k cells.
- **Every cell is removed:** suppose some cells stay for ever. Take the one with the largest number among them. All its larger neighbours were removed, so its counter is 0. That is a contradiction.
- **The answer** is the largest layer number, which is the number of layers.

**The 25-second version to say to the interviewer:**

> "I see the cells as a graph with arrows to larger neighbours. It has no circles, because the numbers grow. I count the larger neighbours of each cell. Cells with none form layer one. I remove them and lower the counts of their smaller neighbours. The new zeros are layer two, and so on. A cell's layer is the length of its longest walk, so the number of layers is the answer. Each cell and each pair of neighbours is handled a fixed number of times, and there's no recursion."

#### Dry run

Example 1. The counters at the start are 0 0 2 / 1 2 0 / 1 2 1.

| Layer | Cells taken out | Counters that go down | New cells in the queue |
|---|---|---|---|
| 1 | (0,0) 9 | (1,0): 1 → 0 | (1,0) |
| 1 | (0,1) 9 | (1,1): 2 → 1, (0,2): 2 → 1 | |
| 1 | (1,2) 8 | (0,2): 1 → 0, (2,2): 1 → 0, (1,1): 1 → 0 | (0,2), (2,2), (1,1) |
| 2 | (1,0) 6 | (2,0): 1 → 0 | (2,0) |
| 2 | (0,2) 4 | none | |
| 2 | (2,2) 1 | none | |
| 2 | (1,1) 6 | (2,1): 2 → 1 | |
| 3 | (2,0) 2 | (2,1): 1 → 0 | (2,1) |
| 4 | (2,1) 1 | none | |

The queue is empty after layer 4. It returns `4`.

#### Java code

```java title="Approach 4: remove the cells layer by layer (recommended)"
class Solution {
    private static final int[][] STEPS = {{-1, 0}, {1, 0}, {0, -1}, {0, 1}};

    public int longestIncreasingPath(int[][] matrix) {
        int rows = matrix.length, cols = matrix[0].length;
        int[][] larger = new int[rows][cols];               // larger neighbours that are still there
        int[] queue = new int[rows * cols];                 // a cell (r, c) is stored as r * cols + c
        int head = 0, tail = 0;
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < cols; c++) {
                for (int[] s : STEPS) {
                    int nr = r + s[0], nc = c + s[1];
                    if (nr < 0 || nc < 0 || nr == rows || nc == cols) continue;
                    if (matrix[nr][nc] > matrix[r][c]) larger[r][c]++;
                }
                if (larger[r][c] == 0) queue[tail++] = r * cols + c;
            }
        }

        int layers = 0;
        while (head < tail) {
            layers++;
            for (int end = tail; head < end; head++) {      // remove one whole layer
                int r = queue[head] / cols, c = queue[head] % cols;
                for (int[] s : STEPS) {
                    int nr = r + s[0], nc = c + s[1];
                    if (nr < 0 || nc < 0 || nr == rows || nc == cols) continue;
                    if (matrix[nr][nc] < matrix[r][c] && --larger[nr][nc] == 0) {
                        queue[tail++] = nr * cols + nc;     // it belongs to the next layer
                    }
                }
            }
        }
        return layers;
    }
}
```

#### Time complexity

**O(m · n).** Counting looks at the four directions of each cell once. Each cell enters the queue once, and then its four directions are looked at a second time. For 40,000 cells that is 320,000 looks. At a rough 10^8 simple steps per second, that is a few milliseconds. The shape of the walks does not matter.

#### Space complexity

**O(m · n)**: one counter and one place in the queue per cell, together about 320 KB for the largest matrix. There is no recursion, so a walk with 40,000 cells is as harmless as a short one.

## 5. Comparison table

m = the number of rows, n = the number of columns. No approach depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Try every growing walk | depends on the numbers | exponential | O(m · n) call stack |
| 2. Store the result of each cell | O(m · n) | O(m · n) | O(m · n), calls up to m · n deep |
| 3. Cells in the order of their numbers | O(m · n · log(m · n)) | O(m · n · log(m · n)) | O(m · n) |
| 4. Remove layer by layer | O(m · n) | O(m · n) | O(m · n) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Try every growing walk | Shows the rule in a few lines | Useless for a smooth 20 × 20 matrix | As the first step, and for tests |
| 2. Store the result of each cell | Shortest fast version; the one most people expect | Up to 40,000 open calls, which can crash | If the depth is known to be small, or the stack can be made larger |
| 3. Cells in the order of their numbers | No recursion; hard to get wrong | Sorting; packing number and index | If you want a loop and find it easier than counters |
| 4. Remove layer by layer | Linear, no recursion, no sorting | Two passes over neighbours; the layers need care | The answer that is safe for every legal input |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** develop Approach 2 first. It contains the main idea, and many interviewers will be happy with it. Then name its weak point yourself: a walk of 40,000 cells means 40,000 open calls. Approach 4 removes this risk without costing more time, so it is the one to finish with.

If time is short, write Approach 2 and explain the depth in one sentence. That is better than an unfinished Approach 4.

**Is it optimal?** The time is. In the worst case a correct program must look at essentially every cell, since a single changed number can make a walk longer. So O(m · n) is the best possible order of growth.

**When another one is better in practice:** Approach 2, if only the walk from one given cell is asked for. Then only the cells that can be reached are visited. Approach 3, if the cells come sorted already.

**Where to stop:** after Approach 4. Less than O(m · n) memory is not worth the effort here.

## 7. Interview script: code it and test it

### What I say while coding

> "`larger[r][c]` is the number of larger neighbours that were not removed yet."

> "The queue is an `int` array with one place per cell. Each cell gets in at most once, so it can't overflow. I store the cell (r, c) as r times the number of columns plus c."

> "In the first loop I count, and I put the cells with count 0 into the queue right away."

> "In the main loop I remember where the current layer ends: `end = tail`. Everything that is appended during this layer belongs to the next one."

> "When a cell is removed, only its smaller neighbours lose something. For them, this cell was a larger neighbour."

> "I compare the numbers with < and >. I never subtract or add, so the largest `int` is no problem."

### Testing out loud

**Example 1 (normal case):** the table above. It returns `4`. Correct.

**Example 2, `[[3, 4, 5], [3, 2, 6], [2, 2, 1]]`:** layer 1: the 6, the 3 in the second row and the 2 below the middle. Layer 2: the 5, the 2 in the lower left corner and the 1. Layer 3: the 4. Layer 4: the 3 in the upper left corner and the 2 in the middle. It returns `4`. Correct.

**One cell, `[[1]]`:** all four directions lead outside, so the count is 0. One layer. It returns `1`. Correct.

**All equal, `[[7, 7], [7, 7]]`:** no neighbour is strictly larger. All four counters are 0, so all cells are in layer 1. It returns `1`. Correct.

**One row, `[[1, 2, 3, 2]]`:** the counters are 1, 1, 0, 1. Layer 1: the 3. Layer 2: both numbers 2. Layer 3: the 1. It returns `3`. Correct.

**One column, `[[4], [3], [5]]`:** the counters are 0, 2, 0. Layer 1: the 4 and the 5. Layer 2: the 3. It returns `2`. Correct. This case shows a mistake in the index formula: with "r times the number of rows" the program would leave the array.

**The limits, `[[2147483647, 0]]`:** the counters are 0 and 1. Two layers. It returns `2`. Correct.

**The longest walk, 200 × 200 cells in one winding line:** each layer has exactly one cell. The outer loop runs 40,000 times, with one cell each time. It returns `40000`. Correct, and without deep calls.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 4 min | Strictly larger, length in cells, 200 × 200, all `int` values |
| By hand | 4 min | One length per cell in Example 1 |
| Search and memory | 8 min | All walks, why one number per cell is enough, no circles |
| Depth | 3 min | 40,000 open calls, and what to do about it |
| Layers | 7 min | Counters, first layer, why the layer is the length |
| Code | 9 min | Approach 4, or Approach 2 if time is short |
| Test | 5 min | One cell, equal numbers, one column |
| Challenges and follow-ups | 5 min | Visited marks, equal numbers, printing the walk |

**Where the time should go:** into the reason why one stored number per cell is enough. All fast solutions rest on it.

**If you get stuck:**

1. Write the lengths next to the numbers of Example 1. Watch in which order you can fill them in.
2. If you can't see how to avoid the recursion, write Approach 2 completely. Then print the order in which results are stored: it goes from cells without a larger neighbour to the others.
3. If the layers confuse you, sort the cells by their number. That is slower by a factor of about 15 at most and needs no counters.

## 9. Interviewer challenges

### About the graph

#### Why don't you mark visited cells, as in other searches on a grid?

**What they are testing:** whether you know what the marks are for.

**How to reason:** what goes wrong without marks in a search such as counting islands? Can it happen here?

**What I say:** "Marks prevent that a search runs in a circle. Here each step goes to a strictly larger number, so I can't come back: the first cell of a circle would have to be larger than itself. The stored lengths do another job. They prevent that finished cells are worked out again. And a cell may be entered from several sides, which a simple mark would forbid."

**Nuance:** I tried what happens if a visited cell gives 0 instead of its stored length: Example 1 returns 2 instead of 4. In a search for a word, as in [[nc-word-search|Word Search]], marks are needed, because there the next letter may lead back.

#### A search in layers normally finds shortest paths. Why does it give the longest one here?

**What they are testing:** whether you see the difference between a normal BFS and this one.

**How to reason:** when does a cell enter the queue in each of the two methods?

**What I say:** "In a normal BFS, a cell enters the queue when its first neighbour is found. That gives the shortest way. Here a cell enters only when its last larger neighbour has been removed. The last one is the one with the longest walk. So the layer number is a maximum and not a minimum."

**Nuance:** this works only without circles. In a circle, every cell waits for another one, and no counter ever gets to 0. That is how the same method finds out in [[nc-course-schedule|Course Schedule]] that a plan is impossible.

### About the choice

#### Your recursion with a table is also O(m · n) and shorter. Why change it?

**What they are testing:** whether you think about the call stack.

**How to reason:** what is the longest chain of open calls for a 200 × 200 matrix?

**What I say:** "If the numbers go down one column and up the next, the first call goes through all 40,000 cells before any call returns. On my machine this ended with a StackOverflowError, and already with 20,000 cells. For random numbers the walks are short, and the recursion is fine. But the input is legal, so I prefer a version that can't fail."

**Nuance:** Java can start a thread with a larger stack: `new Thread(null, task, "search", 1L << 29)`. With that, the recursion returned 40000 in my test. The documentation says that a platform may ignore this value, so it is a repair and not a guarantee.

#### Can you fill the table row by row, like in other grid problems?

**What they are testing:** whether you know what the fill order depends on.

**How to reason:** which neighbours does a cell read, and are they always above or to the left?

**What I say:** "No. In a grid with moves only right and down, all needed cells are above or to the left. Here they are wherever the larger numbers are. In Example 1 the 4 in the first row needs the 8 below it. So the order must come from the numbers: by recursion, by sorting, or by layers."

**Nuance:** one could repeat the pass over all rows until nothing changes. This is correct, but for a winding walk it can need very many passes.

## 10. Follow-up questions the interviewer might ask

**"Return the walk itself."**
Keep the last cell that was removed: it is a start of a longest walk. Store the layer number of each cell. From a cell in layer k, go to any larger neighbour in layer k − 1, until layer 1 is reached. O(m · n) time and space, plus the length of the walk.

**"Equal numbers are allowed too."**
Then two equal neighbours have arrows in both directions, and there are circles. If a cell may be visited only once, connected groups of equal cells become a search for the longest simple path inside the group. For this no fast general method is known. I would ask whether the length should count groups instead. Then each group of equal neighbours can be merged into one point, and the layers work again in O(m · n) time and space.

**"Diagonal steps are allowed."**
Add four more directions to `STEPS`. Nothing else changes, because the numbers still grow with each step. O(m · n) time, with eight looks per cell instead of four.

**"How many increasing walks are there in total?"**
Store a count instead of a length: 1 for the cell alone, plus the counts of all larger neighbours. The order of handling is the same, by layers or by sorting. O(m · n) time and space. The count gets huge, so it needs a modulus.

**"Which cells can a given start cell reach?"**
That is a normal search from one cell along the arrows, and here marks for visited cells do make sense, since only reachability is asked. O(m · n) time and space. [[nc-pacific-atlantic-water-flow|Pacific Atlantic Water Flow]] is a problem of this kind.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Always going to the smallest larger neighbour.** In `[[2, 1, 3, 4]]`, the 1 would go to the 2 and stop there, but 1, 3, 4 is longer. All larger neighbours must be compared.
- **Starting only in the upper left corner.** Example 1 then gives `1` instead of `4` (verified), because the corner has a 9. Every cell can be the start.
- **Using marks that stay set and return 0 for visited cells.** Example 1 gives `2` instead of `4` (verified).
- **Forgetting the depth.** The recursion passes all small tests and fails on a long winding walk.

### Implementation mistakes

> [!MISTAKE] Allowing equal numbers
> With `>=` instead of `>` in the recursion, two equal neighbours call each other for ever. Example 1 ends with a `StackOverflowError` (verified). In Approach 4, `>=` in the counting loop makes no crash, but the matrix `[[7, 7], [7, 7]]` gives `0` instead of `1` (verified).

- **Counting removed cells without layers.** If the inner loop runs until the queue is empty, there is only one "layer", and every matrix gives `1` (verified). Fix the end of the layer before the loop.
- **`matrix[r][c] << 16` without a cast.** The shift is then done in `int`, and the upper bits are lost. `[[2147483647, 0]]` gives `1` instead of `2` (verified). Example 1 still gives the right answer.
- **The wrong factor in the index.** `r * rows + c` works for square matrices. For `[[4], [3], [5]]` it ends with an `ArrayIndexOutOfBoundsException` (verified).
- **Returning `after` instead of `after + 1`.** Then every result is `0` (verified).

## 12. Pattern recognition

**The pattern:** the longest path in a graph without circles. The best value of a point is 1 plus the best value of its successors. It can be worked out by recursion with a table, or in any order that respects the arrows.

**Signals in the problem statement:**

- "Longest path", together with a rule that makes going back impossible: strictly increasing numbers, dates, sizes.
- Any cell may be the start.
- Moves in four directions, so that no simple order through the grid exists.
- Many walks share their ends.

**Related problems in this list:**

- [[cses-longest-flight-route|Longest Flight Route]]: the longest path in a graph that is given as a list of arrows.
- [[nc-course-schedule-ii|Course Schedule II]]: the counters and the queue of Approach 4, asked for the order itself.
- [[nc-minimum-height-trees|Minimum Height Trees]]: removing the outer points layer by layer.
- [[nc-longest-increasing-subsequence|Longest Increasing Subsequence]]: growing numbers in a list, where the next number may be anywhere further on.
- [[nc-rotting-oranges|Rotting Oranges]]: a search in layers on a grid, where the first neighbour decides.

**Takeaway:** if a rule makes circles impossible, "longest path" is a table problem. Then find an order in which each cell comes after everything it needs.

## 13. 60-second revision card

**Key insight:** the longest walk from a cell depends only on the cell. It is 1 plus the best larger neighbour. Strictly growing numbers mean no circles.

**Invariant:** the cells removed in layer k are exactly those whose longest walk has k cells.

**Complexity:** O(m · n) time and space, without recursion.

**Code skeleton:**

```java title="Longest increasing path: the layers" fragment="public int longestIncreasingPath(int[][] matrix)"
int rows = matrix.length, cols = matrix[0].length, head = 0, tail = 0, layers = 0;
int[][] steps = {{-1, 0}, {1, 0}, {0, -1}, {0, 1}};
int[][] larger = new int[rows][cols];
int[] queue = new int[rows * cols];
for (int cell = 0; cell < rows * cols; cell++) {
    int r = cell / cols, c = cell % cols;
    for (int[] s : steps) {
        int nr = r + s[0], nc = c + s[1];
        if (nr >= 0 && nc >= 0 && nr < rows && nc < cols && matrix[nr][nc] > matrix[r][c]) larger[r][c]++;
    }
    if (larger[r][c] == 0) queue[tail++] = cell;
}
while (head < tail) {
    layers++;
    for (int end = tail; head < end; head++) {
        int r = queue[head] / cols, c = queue[head] % cols;
        for (int[] s : steps) {
            int nr = r + s[0], nc = c + s[1];
            if (nr < 0 || nc < 0 || nr == rows || nc == cols) continue;
            if (matrix[nr][nc] < matrix[r][c] && --larger[nr][nc] == 0) queue[tail++] = nr * cols + nc;
        }
    }
}
return layers;
```

**Main traps:**

- Strictly larger, never `>=`.
- 40,000 open calls in the recursive version.
- Fix the end of a layer before removing it.
- Index = r · cols + c.
- Compare numbers, don't calculate with them.

**What to say in one breath:** "Cells are points, with arrows to larger neighbours, and there are no circles because the numbers grow. The longest walk from a cell is 1 plus the best of its larger neighbours, so one stored number per cell is enough. The recursion can get 40,000 calls deep. So I count the larger neighbours, remove the cells with none, lower the counters around them, and repeat. The number of layers is the answer, in O(m · n)."
