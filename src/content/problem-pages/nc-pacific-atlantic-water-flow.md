---
problemId: nc-pacific-atlantic-water-flow
title: Pacific Atlantic Water Flow
source: neetcode
sourceUrl: https://leetcode.com/problems/pacific-atlantic-water-flow/
difficulty: medium
patterns: [graphs, grid, multi-source-bfs, dfs, reverse-search]
relatedLessons: [a8-multi-source-bfs, a8-bfs, a8-connected-components, a8-graph-representation]
companies: []
timeToSolve: 35
---

## 1. Problem restatement

You get a rectangular island as a grid. Each cell holds a height. The Pacific Ocean touches the island along the top row and the left column. The Atlantic Ocean touches it along the bottom row and the right column.

Rain falls on every cell. Water flows from a cell to a neighbour above, below, left or right if that neighbour is **not higher** than the cell. From a cell on the edge, water can flow into the ocean that touches this edge.

Return all cells from which water can reach the Pacific and can also reach the Atlantic. A cell is given as `[row, column]`.

**Example 1**

- Input: `heights = [[1, 2, 2, 3, 5], [3, 2, 3, 4, 4], [2, 4, 5, 3, 1], [6, 7, 1, 4, 5], [5, 1, 1, 2, 4]]`
- Output: `[[0, 4], [1, 3], [1, 4], [2, 2], [3, 0], [3, 1], [4, 0]]`
- Why, for the cell (2, 2) with height 5: water can go up to height 3 and then to height 2 in the top row, which is the Pacific. It can also go right to height 3 and then to height 1 in the right column, which is the Atlantic.

**Example 2**

- Input: `heights = [[1]]`
- Output: `[[0, 0]]`
- Why: the only cell touches both oceans.

**What the problem statement guarantees**

- The grid has 1 to 200 rows and 1 to 200 columns.
- Every height is between 0 and 10^5.

## 2. Practice first: try it before reading on

If you have not solved this problem yet, stop here and try it. The direct solution is not hard to write, but it is slow. The good solution comes from asking the question in a different way. Everything below this section stays hidden until you ask for it.

**How to practise**

1. Set a timer for 35 minutes and talk out loud.
2. Take a 3 × 4 grid with small numbers. For one inner cell, follow the water by hand to both oceans.
3. Write the direct solution, even if it is slow, and say how slow.
4. Then look for the work that is done again and again.

> [!HINT] Hint 1: a small nudge
> Many cells ask the same question: does my water reach the Pacific? There are thousands of cells, but only two oceans. Could the oceans ask instead?

> [!HINT] Hint 2: the kind of tool you need
> Take a cell of which you know that its water reaches the ocean. What can you say about a neighbour that is at least as high? Spread this knowledge from cell to cell, starting at the edge.

> [!HINT] Hint 3: almost the whole plan
> Start at all cells of the top row and the left column together. Move only to neighbours that are at least as high, and mark every cell you reach. Do the same from the bottom row and the right column with a second set of marks. Return the cells that have both marks.

**Check yourself before revealing the walkthrough**

- [ ] My code gives the seven cells of Example 1
- [ ] It handles neighbours of equal height
- [ ] I can explain why my search climbs although water flows down
- [ ] I can say how many cells my code visits for a 200 × 200 grid

## 3. Interview script: understand the problem (≈3 min)

**Me:** Water flows to neighbours that are lower or equally high. So on a flat area it can go in every direction?

**Interviewer:** Yes. Equal height is allowed.

**Me:** And a cell in the top row or left column can always reach the Pacific, whatever its height?

**Interviewer:** Right. The same for the Atlantic with the bottom row and the right column.

**Me:** Then the corner at the top right touches both oceans directly. It's always in the answer, and so is the one at the bottom left. Does the water have to reach both oceans over the same path?

**Interviewer:** No. Two different paths are fine.

**Me:** Good, then I can treat the oceans separately and combine the results at the end. Is a certain order of the cells expected in the result?

**Interviewer:** No, any order.

**Me:** Let me take a small grid.

> `1 3 2 4`
>
> `2 5 1 3`
>
> `4 2 2 1`

**Me:** The cell (1, 1) has height 5. Up is a 3 in the top row: Pacific. Down is a 2 in the bottom row: Atlantic. So it's in. The cell (1, 2) has height 1. All its neighbours are higher, so its water stays there. It's out, and reaches no ocean at all. The corners (0, 3) and (2, 0) are in.

**Interviewer:** And (2, 1)?

**Me:** Height 2, in the bottom row, so it reaches the Atlantic. For the Pacific it would need to go up to 5 or left to 4. Both are higher. Out.

**Interviewer:** How do you want to do this for 40,000 cells?

**Me:** Following the water from each cell works, but the paths overlap a lot. I'll start with that and then look for something better.

### Given constraints

| Constraint | How it shapes the solution |
|---|---|
| At most 200 × 200 = 40,000 cells | A search over the whole grid for every cell could take 1.6 · 10^9 steps. One or two searches in total are nothing. |
| Heights from 0 to 10^5 | An `int` is enough. The size of the heights does not matter, only which one is larger. |
| Flow to equal or lower neighbours | On flat areas water can go around in circles. A search needs marks. |
| Two oceans, each with two edges | Two independent questions with a yes or no per cell. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| The two paths may be different | Compute "reaches the Pacific" and "reaches the Atlantic" separately. |
| Any order of the result | I return the cells row by row, because that is the natural order of my last loop. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The heights must not be changed | Marks get their own arrays. |
| Each cell appears once in the result | It is a set of cells. |

### Edge cases I will keep in mind

- One cell: it touches both oceans.
- One row or one column: every cell touches both oceans.
- A flat grid: every cell reaches both oceans.
- A hole in the middle, lower than everything around it: its water reaches nothing.
- A flat area at the edge that surrounds a higher cell: equal heights must count.

## 4. Think out loud: from first idea to best solution

> "I translate the statement directly: for each cell, follow the water and see which edges it reaches. That is up to 40,000 searches over the same cells. Then I turn the question around: from which cells can water arrive at this edge? If I walk against the flow, from the edge upwards, one search answers the question for all cells. That gives two searches in total. I write them with recursion first, look at the depth, and then use a queue."

### Approach 1: Follow the water from every cell (too slow)

#### What I say out loud

> "For each cell I start a search. It moves to neighbours that are not higher. Whenever it visits a cell of the top row or left column, I note Pacific. For the bottom row or right column, I note Atlantic. If both are noted, the cell is in the result."

#### Intuition

This is the statement as code. The cells are the points of a graph, and there is an arrow from a cell to each neighbour that is not higher. The question is which points can be reached along the arrows. A **breadth-first search** with a queue answers it for one start. (See [[a8-bfs|Breadth-First Search]].)

```text
heights           first steps of the water from (1,1)

1 3 2 4           .  3  .  .        up: 3, in the top row: Pacific
2 5 1 3           2  5  1  .        down: 2, in the bottom row: Atlantic
4 2 2 1           .  2  .  .        both found: stop
```

#### Algorithm

1. For each cell, start a search with empty marks.
2. For every visited cell, check whether it lies on an edge of the Pacific or of the Atlantic.
3. If both oceans are found, stop: the cell belongs to the result.
4. Otherwise put all unmarked neighbours that are not higher into the queue. If the queue runs empty, the cell does not belong to the result.

#### Why it is correct

The search visits exactly the cells that water from the start can reach: it uses every allowed step and no others. The water reaches an ocean exactly when it reaches a cell on one of its edges.

#### Dry run

The grid from the interview. P means Pacific, A means Atlantic.

| Start | Cells visited, in order | Reached | In the result |
|---|---|---|---|
| (0, 0) | (0, 0) | P | no |
| (0, 1) | (0, 1), (0, 0), (0, 2), (1, 2) | P | no |
| (0, 2) | (0, 2), (1, 2) | P | no |
| (0, 3) | (0, 3) | P and A | yes |
| (1, 0) | (1, 0), (0, 0) | P | no |
| (1, 1) | (1, 1), (0, 1), (2, 1) | P and A | yes |
| (1, 2) | (1, 2) | none | no |
| (1, 3) | (1, 3), (2, 3), (1, 2) | A | no |
| (2, 0) | (2, 0) | P and A | yes |
| (2, 1) | (2, 1), (2, 2), (1, 2), (2, 3) | A | no |
| (2, 2) | (2, 2), (1, 2), (2, 1), (2, 3) | A | no |
| (2, 3) | (2, 3) | A | no |

27 visits for 12 cells. The cell (1, 2) was visited in six of the searches.

#### Java code

```java title="Approach 1: follow the water from every cell (only for small grids)"
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Queue;

class Solution {
    private static final int[][] STEPS = {{-1, 0}, {1, 0}, {0, -1}, {0, 1}};   // up, down, left, right

    public List<List<Integer>> pacificAtlantic(int[][] heights) {
        List<List<Integer>> result = new ArrayList<>();
        for (int r = 0; r < heights.length; r++) {
            for (int c = 0; c < heights[0].length; c++) {
                if (reachesBoth(heights, r, c)) {
                    result.add(List.of(r, c));
                }
            }
        }
        return result;
    }

    /** Follows the water from one cell until both oceans are found or no new cell is left. */
    private static boolean reachesBoth(int[][] heights, int startRow, int startCol) {
        int rows = heights.length, cols = heights[0].length;
        boolean[][] seen = new boolean[rows][cols];
        Queue<int[]> queue = new ArrayDeque<>();
        seen[startRow][startCol] = true;
        queue.add(new int[] {startRow, startCol});
        boolean pacific = false, atlantic = false;
        while (!queue.isEmpty()) {
            int[] cell = queue.remove();
            int r = cell[0], c = cell[1];
            pacific |= r == 0 || c == 0;         // top or left edge
            atlantic |= r == rows - 1 || c == cols - 1;   // bottom or right edge
            if (pacific && atlantic) {
                return true;
            }
            for (int[] step : STEPS) {
                int nr = r + step[0], nc = c + step[1];
                if (nr >= 0 && nr < rows && nc >= 0 && nc < cols && !seen[nr][nc]
                        && heights[nr][nc] <= heights[r][c]) {   // water flows down or level
                    seen[nr][nc] = true;
                    queue.add(new int[] {nr, nc});
                }
            }
        }
        return false;
    }
}
```

#### Time complexity

**O(N²)** for N = rows · cols: up to N searches, each over up to N cells.

The worst case is easy to build: a flat valley with a higher rim around it. The water in the valley never gets out, so each search visits the whole valley. For 50 × 50 I counted 5,431,566 visits. For 200 × 200, the valley has 198 · 198 = 39,204 cells, and the searches visit about 1.5 · 10^9 cells with four neighbours each. By the rough guide of 10^8 simple operations per second, that is about a minute.

#### Space complexity

**O(N)**: the marks and the queue of one search.

#### The bridge to the next approach

> "Look at the cell (1, 2) in the table: six searches visited it, and all of them learned the same thing. Can a cell remember its answer? That's tempting, but on flat areas the cells depend on each other in circles, so an answer may be stored before it's complete. I'd rather change the direction. There are thousands of cells that ask 'which ocean do I reach?', but only two oceans. So let the ocean ask: 'which cells reach me?' The edge cells do. And if a cell drains into the ocean, then every neighbour that is at least as high drains too, because its water can flow into that cell. So I walk from the edge, upwards."

### Approach 2: Climb from the edges, with recursion (only for small grids)

#### What I say out loud

> "I start at each cell of the Pacific's edge and climb: from a cell to every neighbour that is at least as high. All cells I reach get a Pacific mark. The same from the Atlantic's edge with a second array. The cells with both marks are the result."

#### Intuition

Turn every arrow around. In Approach 1, an arrow goes from a cell to a neighbour that is not higher. Turned around, it goes from a cell to a neighbour that is **not lower**.

```text
water flows:     (1,1) h=5  -->  (0,1) h=3  -->  Pacific

the search:      Pacific  -->  (0,1) h=3  -->  (1,1) h=5
```

It is the same path, read from the other end. So "water from X reaches the ocean" and "the reversed search from the ocean reaches X" mean the same thing.

Why is that better? A search from one start to many cells costs the same as a search from one start to one cell in the worst case. By starting at the ocean, one search answers the question for all cells.

Two sets of marks are necessary, since a cell may have one mark, both, or none.

#### Algorithm

1. Create `pacific` and `atlantic`, two boolean arrays of the size of the grid.
2. Call `climb` with `pacific` for every cell of the left column and the top row. Call it with `atlantic` for every cell of the right column and the bottom row.
3. `climb`: return if the cell has this mark. Otherwise mark it, and call `climb` for every neighbour whose height is at least the height of this cell.
4. Collect the cells with both marks.

#### Why it is correct

- **A marked cell drains into the ocean:** the search came to it from the edge over cells c0, c1, …, ck, where each cell is at least as high as the one before. Read backwards, each step goes to a cell that is not higher. So water can flow along the cells from ck to c0, and from there into the ocean.
- **A cell that drains is marked:** its water has a path to an edge cell c0. All steps of the path go down or stay level. Read backwards, they go up or stay level, and `climb` takes all such steps. So it reaches the cell.
- **Both marks** mean both oceans.

#### Dry run

The grid from the interview. The steps are tried in the order up, down, left, right. The numbers show in which order the cells get their mark.

```text
heights           Pacific marks      Atlantic marks

1 3 2 4           1  5  6  7         .  .  .  1
2 5 1 3           2  4  .  .         .  6  .  2
4 2 2 1           3  .  .  .         7  5  4  3
```

| Ocean | Start | Cells marked by this call, in order |
|---|---|---|
| Pacific | (0, 0) | (0, 0), down (1, 0), down (2, 0); back in (1, 0), right (1, 1); back in (0, 0), right (0, 1) |
| Pacific | (1, 0), (2, 0), (0, 1) | already marked |
| Pacific | (0, 2) | (0, 2), right (0, 3) |
| Pacific | (0, 3) | already marked |
| Atlantic | (0, 3) | (0, 3) |
| Atlantic | (1, 3) | (1, 3) |
| Atlantic | (2, 3) | (2, 3), left (2, 2), left (2, 1), up (1, 1); back in (2, 1), left (2, 0) |
| Atlantic | (2, 0), (2, 1), (2, 2) | already marked |

Both marks: (0, 3), (1, 1), (2, 0). The step from (2, 3) over (2, 2) to (2, 1) uses equal heights: 2 and 2.

The code changes between the two oceans while it goes through the rows. The table lists them separately, since the two sets of marks do not influence each other.

#### Java code

```java title="Approach 2: climb from the edges, with recursion (only for small grids)"
import java.util.ArrayList;
import java.util.List;

class Solution {
    public List<List<Integer>> pacificAtlantic(int[][] heights) {
        int rows = heights.length, cols = heights[0].length;
        boolean[][] pacific = new boolean[rows][cols];    // can this cell drain into the Pacific?
        boolean[][] atlantic = new boolean[rows][cols];   // … and into the Atlantic?
        for (int r = 0; r < rows; r++) {
            climb(heights, pacific, r, 0);
            climb(heights, atlantic, r, cols - 1);
        }
        for (int c = 0; c < cols; c++) {
            climb(heights, pacific, 0, c);
            climb(heights, atlantic, rows - 1, c);
        }
        List<List<Integer>> result = new ArrayList<>();
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < cols; c++) {
                if (pacific[r][c] && atlantic[r][c]) {
                    result.add(List.of(r, c));
                }
            }
        }
        return result;
    }

    /** Marks (r, c) and every cell that can be reached from it by steps that go up or stay level. */
    private static void climb(int[][] heights, boolean[][] ocean, int r, int c) {
        if (ocean[r][c]) {
            return;                              // everything above it is marked, or will be
        }
        ocean[r][c] = true;
        int height = heights[r][c];
        if (r > 0 && heights[r - 1][c] >= height) {
            climb(heights, ocean, r - 1, c);
        }
        if (r < heights.length - 1 && heights[r + 1][c] >= height) {
            climb(heights, ocean, r + 1, c);
        }
        if (c > 0 && heights[r][c - 1] >= height) {
            climb(heights, ocean, r, c - 1);
        }
        if (c < heights[0].length - 1 && heights[r][c + 1] >= height) {
            climb(heights, ocean, r, c + 1);
        }
    }
}
```

#### Time complexity

**O(N)**. Each cell is marked at most once per ocean and then checks four neighbours. So there are at most 2N marked cells and 8N checks, plus N steps to collect the result.

#### Space complexity

**O(N)**: two arrays, plus the call stack. On a flat grid, the walk goes down one column and up the next without returning, so its depth is N.

I tried flat grids with OpenJDK 17 and default settings on my laptop. 100 × 100 worked. 150 × 150 and 200 × 200 ended with a `StackOverflowError`. 200 × 200 is allowed by the statement. The limit depends on the machine and the settings.

#### The bridge to the next approach

> "The idea is right and linear. But a flat island of the maximum size is 40,000 calls deep. I use a queue instead, so nothing depends on the call stack. And the queue has another advantage. I don't have to start one search per edge cell. I put all edge cells into the queue at the beginning, and one search starts from all of them together."

### Approach 3: One search per ocean, from all edge cells at once (recommended)

#### What I say out loud

> "One method does the work for one ocean. It marks all cells on the two edges and puts them into the queue. Then a normal BFS: take a cell out, and every unmarked neighbour that is at least as high gets marked and goes in. I call it twice, and return the cells with both marks."

#### Intuition

A BFS that starts with many cells in the queue is called **multi-source BFS**. (See [[a8-multi-source-bfs|Multi-Source BFS]].) Think of the ocean as one large cell that is lower than everything and touches all edge cells. A search from this cell visits all edge cells first. So we begin at that point.

The two oceans differ only in their edges. The Pacific has row 0 and column 0. The Atlantic has the last row and the last column. So the method gets the number of the edge row and of the edge column.

```text
            Pacific                 Atlantic              both

start       * * * *                 . . . *
            * . . .                 . . . *
            * . . .                 * * * *

finished    * * * *                 . . . *               . . . *
            * * . .                 . * . *               . * . .
            * . . .                 * * * *               * . . .
```

In both searches, only (1, 1) is found in addition to the edge. The cell (1, 2) gets no mark at all: with height 1 it is lower than all its neighbours, and nobody climbs down.

#### Algorithm

1. `drainsFrom(edgeRow, edgeCol)`: mark all cells in this row or this column and put them into the queue.
2. While the queue is not empty, take a cell out. For each neighbour that is inside, unmarked, and at least as high: mark it and put it into the queue.
3. Return the marks.
4. Call the method with (0, 0) for the Pacific and with (rows − 1, cols − 1) for the Atlantic. Collect the cells with both marks.

#### Why it is correct

**Invariant:** water from every marked cell can reach this ocean, and every marked cell enters the queue once.

- At the beginning, only edge cells are marked, and they touch the ocean.
- A new cell is at least as high as a marked neighbour. So its water can flow to this neighbour, and from there to the ocean.
- No cell is missed. Take a cell that drains into the ocean, and its path to the edge. If the cell were not marked, then somewhere on the path there would be an unmarked cell followed by a marked one. The unmarked one is at least as high. So it would have been marked when the other one was taken out.

**The 25-second version to say to the interviewer:**

> "Instead of following the water from each cell, I search against the flow. I start from all cells at an ocean's edge and move to neighbours that are at least as high. If I read such a path backwards, it never goes up, so it is a way for the water. That means one search finds all cells that drain into this ocean. I do it for both oceans and return the cells found twice. Each cell enters each queue at most once, so it's linear."

#### Dry run

The grid from the interview.

**Pacific.** In the queue at the start: (0, 0), (0, 1), (0, 2), (0, 3), (1, 0), (2, 0).

| Taken out | Height | Unmarked neighbours | New |
|---|---|---|---|
| (0, 0) | 1 | none | none |
| (0, 1) | 3 | (1, 1) with 5 | (1, 1), since 5 ≥ 3 |
| (0, 2) | 2 | (1, 2) with 1 | none: 1 < 2 |
| (0, 3) | 4 | (1, 3) with 3 | none: 3 < 4 |
| (1, 0) | 2 | none: (1, 1) is marked | none |
| (2, 0) | 4 | (2, 1) with 2 | none: 2 < 4 |
| (1, 1) | 5 | (2, 1) with 2, (1, 2) with 1 | none: both are lower |

**Atlantic.** In the queue at the start: (0, 3), (1, 3), (2, 0), (2, 1), (2, 2), (2, 3).

| Taken out | Height | Unmarked neighbours | New |
|---|---|---|---|
| (0, 3) | 4 | (0, 2) with 2 | none: 2 < 4 |
| (1, 3) | 3 | (1, 2) with 1 | none: 1 < 3 |
| (2, 0) | 4 | (1, 0) with 2 | none: 2 < 4 |
| (2, 1) | 2 | (1, 1) with 5 | (1, 1), since 5 ≥ 2 |
| (2, 2) | 2 | (1, 2) with 1 | none: 1 < 2 |
| (2, 3) | 1 | none | none |
| (1, 1) | 5 | (0, 1) with 3, (1, 0) with 2, (1, 2) with 1 | none: all are lower |

Both marks: `[[0, 3], [1, 1], [2, 0]]`.

#### Java code

```java title="Approach 3: one search per ocean, from all edge cells at once (recommended)"
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Queue;

class Solution {
    private static final int[][] STEPS = {{-1, 0}, {1, 0}, {0, -1}, {0, 1}};   // up, down, left, right

    public List<List<Integer>> pacificAtlantic(int[][] heights) {
        int rows = heights.length, cols = heights[0].length;
        boolean[][] pacific = drainsFrom(heights, 0, 0);
        boolean[][] atlantic = drainsFrom(heights, rows - 1, cols - 1);
        List<List<Integer>> result = new ArrayList<>();
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < cols; c++) {
                if (pacific[r][c] && atlantic[r][c]) {
                    result.add(List.of(r, c));
                }
            }
        }
        return result;
    }

    /** Marks every cell whose water can reach the ocean along row edgeRow and column edgeCol. */
    private static boolean[][] drainsFrom(int[][] heights, int edgeRow, int edgeCol) {
        int rows = heights.length, cols = heights[0].length;
        boolean[][] drains = new boolean[rows][cols];
        Queue<int[]> queue = new ArrayDeque<>();
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < cols; c++) {
                if (r == edgeRow || c == edgeCol) {      // this cell touches the ocean
                    drains[r][c] = true;
                    queue.add(new int[] {r, c});
                }
            }
        }
        while (!queue.isEmpty()) {
            int[] cell = queue.remove();
            for (int[] step : STEPS) {
                int r = cell[0] + step[0], c = cell[1] + step[1];
                if (r < 0 || r == rows || c < 0 || c == cols || drains[r][c]) {
                    continue;
                }
                if (heights[r][c] >= heights[cell[0]][cell[1]]) {   // water from (r, c) can flow to cell
                    drains[r][c] = true;
                    queue.add(new int[] {r, c});
                }
            }
        }
        return drains;
    }
}
```

#### Time complexity

**O(N)** for N = rows · cols. Finding the edge cells takes N steps per ocean. Each cell enters each queue at most once and checks four neighbours. For 40,000 cells that is at most 320,000 checks in total, compared with billions in Approach 1.

#### Space complexity

**O(N)**: two arrays of marks and a queue. The result list is the output and is not counted. It can hold all N cells.

## 5. Comparison table

N = rows · cols. Nothing depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Follow the water from every cell | O(N²) | O(N²) | O(N) |
| 2. Climb from the edges, recursion | O(N) | O(N) | O(N), partly on the call stack |
| 3. One search per ocean, queue | O(N) | O(N) | O(N) on the heap |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Follow the water from every cell | A literal translation of the statement | Repeats the same walks for every start | As the baseline, and as a test for the others |
| 2. Climb from the edges, recursion | Short; the key idea is visible | 40,000 nested calls on a flat grid | Small grids |
| 3. One search per ocean, queue | Linear and safe; one method for both oceans | The reversed comparison needs an explanation | The answer |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. If you like recursion better, Approach 2 is a good answer too, as long as you mention the depth.

**Is it optimal?** Yes, in time. In the worst case, an algorithm must look at essentially every height, because a single lower cell can open a way to the ocean.

**Could one search be enough?** Not with the same idea. The two oceans are different questions, and a cell may reach one and not the other. You can put both marks into one array of ints with two bits. That saves some memory, not time.

**When to stop:** after Approach 3. What the interviewer wants to hear is the reversal and its reason. More speed is not possible, and shorter code is not the point.

## 7. Interview script: code it and test it

### What I say while coding

> "I write one method for one ocean. It gets the row and the column that touch this ocean."

> "First a loop over all cells: if the row is the edge row or the column is the edge column, mark it and put it in. A corner satisfies both conditions, but it's still one cell and goes in once."

> "Then the BFS. The comparison is the heart of it: the neighbour's height is greater than or equal to the height of the cell I took out. I'm walking against the water, so I climb."

> "I mark when a cell goes in."

> "In the main method: Pacific is row 0, column 0. Atlantic is the last row, the last column. Then I collect the cells that have both marks."

### Testing out loud

**Normal case:** the grid from the interview. Both searches find (1, 1) from the edge. Both marks: (0, 3), (1, 1), (2, 0). Correct.

**One cell:** `[[1]]`. It is on all edges. Both arrays mark it. Returns `[[0, 0]]`. Correct.

**One row:** `[[5, 1, 3]]`. Row 0 is also the last row, so all cells are edge cells of both oceans. Returns all three. For one column it is the same. Correct.

**Flat:** `[[7, 7], [7, 7]]`. For the Pacific, (1, 1) is found from (0, 1), because 7 ≥ 7. For the Atlantic, (0, 0) is found from (0, 1). All four cells. Correct.

**A hole:** `[[9, 9, 9], [9, 1, 9], [9, 9, 9]]`. The 1 is never entered, since 1 ≥ 9 is false. All eight cells of the rim have equal heights, so each reaches both oceans. The result is everything except (1, 1). Correct.

**Flat edge around a higher cell:** `[[1, 1, 1], [1, 2, 1]]`. Every cell drains into both oceans, because water runs along the level 1 cells. The result has all six cells. A version with `>` instead of `>=` returns only `[[0, 2], [1, 0], [1, 1]]`. Correct with `>=`.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3–4 min | Equal heights, which edges, different paths, order |
| Example by hand | 3 min | One cell that is in, one that is out, one that reaches nothing |
| Slow solution in words | 2 min | One search per cell, 1.6 billion steps |
| Turn it around | 5 min | From the edge, upwards, with the reason |
| Code | 9 min | One method, called twice |
| Trace | 6 min | The small grid, equal heights, one row |
| Challenges and follow-ups | the rest, about 15 min | Why reversing is allowed, why not memorize |

**Where the time should go:** into the reversal. Say the sentence "if a cell drains, every neighbour that is at least as high drains too" and point at two cells. The code afterwards is a normal BFS.

**If you get stuck:**

1. Look at one ocean only. "Which cells reach the Pacific?" is half of the problem.
2. Mark the edge cells in your drawing. Then ask which cells next to them reach the ocean as well. After two or three cells you are doing the algorithm.
3. If the comparison confuses you, name the two cells: water flows from the new cell to the old one. So the new one must be at least as high.
4. If you run out of time, write Approach 1. It is correct for any grid that is small.

## 9. Interviewer challenges

### About correctness

#### Water flows down, but your search goes up. Why is that right?

**What they are testing:** whether you understand the reversal or learned it by heart.

**How to reason:** take one path of the water and read it from the end to the start. What is true for each step?

**What I say:** "Take any path of water from a cell to the edge. No step goes up. If I read the same path from the edge to the cell, no step goes down. So my search, which takes every step that doesn't go down, finds the cell. And the other way round: every cell my search finds gives me such a path, and read backwards, it's a way for the water. So both searches find exactly the same cells."

**Nuance:** this works for every directed graph: x reaches t exactly when t reaches x after all arrows are turned around. If the arrows are forgotten and `<=` is kept, the search describes water that runs from the ocean into the land. For the small grid, that returns 10 cells, and (1, 1) is not among them.

#### Why not keep Approach 1 and store the answer of each cell?

**What they are testing:** whether you see when remembering results is allowed.

**How to reason:** storing works if a cell's answer depends only on finished answers. Is that so on a flat area?

**What I say:** "If all heights were different, it would work: every step goes strictly down, so there are no circles. But with equal heights, two neighbours depend on each other. For the grid 1 1 over 3 1, a recursive version with stored results starts at (0, 0) and gets to (1, 1) while (0, 0) and (0, 1) are still unfinished. It stores 'only Atlantic' for (1, 1), and that is wrong. The result misses (1, 1)."

**Nuance:** it can be repaired: treat each connected flat area as one single cell, and then store the answers. That is more work than the reversed search.

### About the approach

#### Why start from all edge cells at once and not one after another?

**What they are testing:** whether you know what multi-source BFS changes and what it does not.

**How to reason:** the marks are shared in both cases. What is different?

**What I say:** "For this problem, both are right and linear, as long as the marks are shared. The recursive version starts them one after another. With the queue, it's simpler to put them all in at the beginning. It would make a difference if I needed distances, for example how many steps the water takes. Then all sources must start together."

**Nuance:** if each edge cell had its own marks, the cost would go up to the number of edge cells times N. For 200 × 200 that is about 400 per ocean times 40,000.

#### Can you use one array of marks instead of two?

**What they are testing:** whether you understand what a mark means.

**How to reason:** what happens if the Atlantic search meets a cell that the Pacific search has marked?

**What I say:** "Not with a single boolean. The Atlantic search has to walk through cells that already have a Pacific mark, so it must be able to tell the two apart. I can use one int per cell, with one bit per ocean. Then each search checks and sets its own bit, and the result is all cells with the value 3."

**Nuance:** in Java, a `boolean[]` typically uses one byte per element, so two boolean arrays are smaller than one `int[]`. A `byte[][]` with two bits would be the smallest of these options.

## 10. Follow-up questions the interviewer might ask

**"There are k oceans, each with its own set of edge cells."**
One search per ocean, and one bit per ocean in an `int` or `long` for each cell. O(k · N) time. O(N) space for up to 64 oceans.

**"For each cell, what is the smallest number of steps to an ocean?"**
Now the distance matters. Start the BFS from all edge cells and store the distance of a cell when it enters. BFS finds cells in order of their distance, so the first visit is the shortest. O(N) time and space. [[nc-walls-and-gates|Walls and Gates]] is this idea without heights.

**"Water collects in holes and flows on when they are full. How much water stays?"**
That is [[nc-trapping-rain-water|Trapping Rain Water]] in two dimensions. Start at the edge again, but always continue at the lowest cell of the border, with a priority queue. O(N log N) time, O(N) space.

**"One height changes, and I want the result again."**
Changing one cell can open or close a way for many others, so in the worst case the marks change almost everywhere. Running both searches again takes O(N), and that is hard to beat in the worst case.

**"Water also flows diagonally."**
Eight steps instead of four. The edges and everything else stay the same. O(N).

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Following only the steepest way down.** Water can use every neighbour that is not higher. One path that ends in a hole says nothing about the others.
- **Looking for one path that touches both oceans.** The paths may be different.
- **Storing results per cell on flat areas.** See section 9. The grid `[[1, 1], [3, 1]]` loses the cell (1, 1).
- **Thinking that the corner at the top left is always in the result.** It touches only the Pacific. The other two corners, top right and bottom left, touch both.

### Implementation mistakes

> [!MISTAKE] Using `>` instead of `>=`
> Water may flow between equal heights. With `>`, the flat grid `[[7, 7], [7, 7]]` returns `[[0, 1], [1, 0]]` instead of all four cells. The grid from the interview still gives the right answer, so it does not reveal this bug. Always test a flat area.

- **Keeping the comparison `<=` after turning the search around.** Then the search runs downhill from the ocean.
- **Comparing with the wrong cell.** The neighbour is compared with the cell that was taken out, not with the edge cell where the search began.
- **Using `rows` instead of `rows - 1` for the last row.** No cell has this row, so the bottom edge is missing. For Example 1, the result then lacks (3, 0), (3, 1) and (4, 0).
- **Marking a cell when it comes out of the queue.** On flat areas, cells then enter again and again, and the number of entries explodes.

## 12. Pattern recognition

**The pattern:** many starts ask about few targets. Turn the edges around and search from the targets.

**Signals in the problem statement:**

- "Which cells can reach the border / the exit / one of these points?"
- The same target for all starts.
- Steps that are allowed in only one direction, such as downhill.
- A search per cell would be correct but repeats the same walks.

**Related problems in this list:**

- [[nc-surrounded-regions|Surrounded Regions]]: also starts at the edge, to find out what is connected with it.
- [[nc-walls-and-gates|Walls and Gates]]: starts from all gates instead of from all rooms, and needs distances.
- [[nc-rotting-oranges|Rotting Oranges]]: many starting points at the same time.
- [[cses-monsters|Monsters]]: a first search from all monsters, then one from the player.
- [[nc-number-of-islands|Number of Islands]]: the plain flood fill without directions.

**Takeaway:** if thousands of cells ask about two targets, let the targets ask.

## 13. 60-second revision card

**Key insight:** if a cell drains into the ocean, every neighbour that is at least as high drains too. So search from the edge upwards.

**Invariant:** every marked cell has a path to this ocean on which no step goes up.

**Complexity:** O(rows · cols) time and space, two searches.

**Code skeleton:**

```java title="Pacific Atlantic Water Flow, compact"
import java.util.*;

class Solution {
    public List<List<Integer>> pacificAtlantic(int[][] heights) {
        int rows = heights.length, cols = heights[0].length;
        boolean[][] p = search(heights, 0, 0), a = search(heights, rows - 1, cols - 1);
        List<List<Integer>> result = new ArrayList<>();
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < cols; c++) {
                if (p[r][c] && a[r][c]) result.add(List.of(r, c));
            }
        }
        return result;
    }

    private static boolean[][] search(int[][] h, int edgeRow, int edgeCol) {
        boolean[][] seen = new boolean[h.length][h[0].length];
        Queue<int[]> queue = new ArrayDeque<>();
        for (int r = 0; r < h.length; r++) {
            for (int c = 0; c < h[0].length; c++) {
                if (r == edgeRow || c == edgeCol) {
                    seen[r][c] = true;
                    queue.add(new int[] {r, c});
                }
            }
        }
        int[][] steps = {{-1, 0}, {1, 0}, {0, -1}, {0, 1}};
        while (!queue.isEmpty()) {
            int[] cell = queue.remove();
            for (int[] s : steps) {
                int r = cell[0] + s[0], c = cell[1] + s[1];
                if (r < 0 || r == h.length || c < 0 || c == h[0].length || seen[r][c]) continue;
                if (h[r][c] < h[cell[0]][cell[1]]) continue;     // only climb or stay level
                seen[r][c] = true;
                queue.add(new int[] {r, c});
            }
        }
        return seen;
    }
}
```

**Main traps:**

- `>=`, because water flows between equal heights.
- Two separate sets of marks.
- Pacific: top and left. Atlantic: bottom and right.
- Recursion can be 40,000 calls deep on a flat grid.

**What to say in one breath:** "I search against the flow. From all cells at an ocean's edge, I move to neighbours that are at least as high. Everything I reach drains into that ocean. I do it for both and return the cells with both marks. Two linear searches instead of one per cell."
