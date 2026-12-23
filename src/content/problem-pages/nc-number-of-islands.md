---
problemId: nc-number-of-islands
title: Number of Islands
source: neetcode
sourceUrl: https://leetcode.com/problems/number-of-islands/
difficulty: medium
patterns: [graphs, grid, flood-fill, bfs, dfs, union-find]
relatedLessons: [a8-connected-components, a8-bfs, a8-multi-source-bfs, a8-union-find, a8-graph-representation]
companies: []
timeToSolve: 25
---

## 1. Problem restatement

You get a map as a grid of characters. `'1'` is land, `'0'` is water. Land cells that lie directly above, below, left or right of each other belong to the same island. Everything outside the map is water.

Return the number of islands.

**Example 1**

- Input:

```text
1 1 1 1 0
1 1 0 1 0
1 1 0 0 0
0 0 0 0 0
```

- Output: `1`
- Why: every land cell can be reached from every other one over land.

**Example 2**

- Input:

```text
1 1 0 0 0
1 1 0 0 0
0 0 1 0 0
0 0 0 1 1
```

- Output: `3`
- Why: the block at the top left, the single cell in the middle, and the pair at the bottom right. They touch only at corners, and corners do not connect.

**What the problem statement guarantees**

- The grid is a rectangle with 1 to 300 rows and 1 to 300 columns.
- Every cell is the character `'0'` or `'1'`.

## 2. Practice first: try it before reading on

If you have not solved this problem yet, stop here and try it. It is one of the best known interview problems, so you should be able to explain every line of your solution. Everything below this section stays hidden until you ask for it.

**How to practise**

1. Set a timer for 25 minutes and talk out loud.
2. Count the islands of Example 2 while reading the map cell by cell, from left to right and from top to bottom. When do you say "a new one"?
3. Write the code.
4. Run it by hand for a block of 2 × 2 land cells.

> [!HINT] Hint 1: a small nudge
> You read the map cell by cell and meet land. Sometimes you add one to your count, sometimes you do not. What do you have to know about the cell to decide?

> [!HINT] Hint 2: the kind of tool you need
> Remember which land you have already counted. At the first cell of an island, do not only remember this cell. Visit the whole island at once and mark all of it.

> [!HINT] Hint 3: almost the whole plan
> Two loops over the grid. At unmarked land, add 1 and start a visit. The visit keeps a queue of land cells: take one out, look at its four neighbours, mark the unmarked land among them and put it into the queue. When the queue is empty, continue with the loops.

**Check yourself before revealing the walkthrough**

- [ ] My code gives 1 and 3 for the examples
- [ ] I compare with the character `'1'`, not with the number 1
- [ ] I know whether my code changes the grid of the caller, and I can defend that
- [ ] I can say what happens on a map of 300 × 300 cells of land

## 3. Interview script: understand the problem (≈2 min)

**Me:** I count groups of 1s that are connected horizontally or vertically. Diagonal contact doesn't count?

**Interviewer:** Right.

**Me:** The cells are characters, not numbers?

**Interviewer:** Yes, a `char[][]`.

**Me:** Good to know, `'1'` isn't 1. Can the map be all water?

**Interviewer:** Yes.

**Me:** Then the answer is 0. Next question: may I change the grid while I work? Many solutions erase the land they've counted.

**Interviewer:** Would you?

**Me:** It depends on who owns the grid. If the caller draws the map afterwards, they'd be surprised by an empty ocean. I'll leave the grid alone and use my own marks. If memory matters, I can show the other version. How large can it be?

**Interviewer:** 300 by 300.

**Me:** So up to 90,000 cells, and possibly one island with all of them. Let me take a small map.

> `1 1 0 1`
>
> `1 1 0 0`
>
> `0 0 1 1`

**Me:** Reading from the top left: (0, 0) is land, that's island 1. (0, 1) is land too, but it belongs to island 1. (0, 3) is new: island 2. (1, 0) and (1, 1) are part of island 1. (2, 2) touches (1, 1) only at a corner, so it's island 3, and (2, 3) belongs to it. Three islands.

**Interviewer:** How did you know that (1, 0) belongs to island 1?

**Me:** When I found (0, 0), I looked at the whole block at once. The program has to do that too: see one cell, mark the complete island.

### Given constraints

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ rows, cols ≤ 300 | At most 90,000 cells. One visit per cell is fast. A search over the whole grid for every cell would be 8.1 · 10^9 steps. |
| One island may have 90,000 cells | A recursion can become 90,000 calls deep. That needs a test, not hope. |
| Cells are `'0'` or `'1'` | Compare with characters. |
| Outside is water | A step over the edge is ignored. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Diagonal contact does not connect | Four steps per cell. |
| All water is possible | The count starts at 0. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The caller's grid must not change | The interviewer turned the question back to me. Not changing the input is the safe choice. |

### Edge cases I will keep in mind

- A single cell: `1` gives 1, `0` gives 0.
- Islands that touch only at a corner.
- A 2 × 2 block, where a cell can be reached in two ways.
- An island that looks like two at first, such as a U: `1 0 1` over `1 1 1`.
- An island with a lake inside.
- All land, 300 × 300: one island, and the longest visit.

## 4. Think out loud: from first idea to best solution

> "While reading the grid, I must decide for each land cell whether its island is new. The slow way: search the island each time and ask whether this cell is its first one. Better: at the first cell, mark the whole island, so later cells need no search. I write that search as a recursion first. For large islands it is too deep, so I replace it by a queue. As side options, I can use the grid itself for the marks, or union-find if the map changes over time."

### Approach 1: Ask every land cell whether it is the first of its island (too slow)

#### What I say out loud

> "Every island has exactly one cell that comes first in reading order. So I count these cells. For each land cell, I search its complete island and look for the earliest cell. If that is the cell itself, I count one."

#### Intuition

Number the cells in reading order: `r · cols + c`. The smallest number in an island can serve as its name. A cell counts only if its own number is the name.

```text
map            numbers            name of each land cell

1 1 0 1         0  1  2  3         0  0  .  3
1 1 0 0         4  5  6  7         0  0  .  .
0 0 1 1         8  9 10 11         .  . 10 10
```

Three cells have their own number as name: 0, 3 and 10. That gives three islands.

#### Algorithm

1. For each land cell, start a search with empty marks and visit its whole island.
2. Return the smallest cell number that was visited.
3. If it is the number of the start, add 1 to the count.

#### Why it is correct

The search visits exactly the cells of the island, so every cell of an island gets the same name. Only one cell has that number itself. So each island is counted once.

#### Dry run

The map from the interview.

| Start | Number | Smallest number found | Counted |
|---|---|---|---|
| (0, 0) | 0 | 0 | yes: 1 |
| (0, 1) | 1 | 0 | no |
| (0, 3) | 3 | 3 | yes: 2 |
| (1, 0) | 4 | 0 | no |
| (1, 1) | 5 | 0 | no |
| (2, 2) | 10 | 10 | yes: 3 |
| (2, 3) | 11 | 10 | no |

The block of four cells was searched four times. In total 21 cells were visited for 7 cells of land.

#### Java code

```java title="Approach 1: ask every land cell whether it is the first (only for small grids)"
import java.util.ArrayDeque;
import java.util.Queue;

class Solution {
    private static final int[][] STEPS = {{-1, 0}, {1, 0}, {0, -1}, {0, 1}};   // up, down, left, right

    public int numIslands(char[][] grid) {
        int cols = grid[0].length;
        int islands = 0;
        for (int r = 0; r < grid.length; r++) {
            for (int c = 0; c < cols; c++) {
                if (grid[r][c] == '1' && firstCell(grid, r, c) == r * cols + c) {
                    islands++;                   // each island has exactly one first cell
                }
            }
        }
        return islands;
    }

    /** Searches the whole island of (startRow, startCol) and returns the smallest cell number in it. */
    private static int firstCell(char[][] grid, int startRow, int startCol) {
        int rows = grid.length, cols = grid[0].length;
        boolean[][] visited = new boolean[rows][cols];   // fresh marks for every start
        Queue<int[]> queue = new ArrayDeque<>();
        visited[startRow][startCol] = true;
        queue.add(new int[] {startRow, startCol});
        int first = startRow * cols + startCol;
        while (!queue.isEmpty()) {
            int[] cell = queue.remove();
            first = Math.min(first, cell[0] * cols + cell[1]);
            for (int[] step : STEPS) {
                int r = cell[0] + step[0], c = cell[1] + step[1];
                if (r >= 0 && r < rows && c >= 0 && c < cols && grid[r][c] == '1' && !visited[r][c]) {
                    visited[r][c] = true;
                    queue.add(new int[] {r, c});
                }
            }
        }
        return first;
    }
}
```

#### Time complexity

**O(N²)** for N = rows · cols. If all cells are land, each of the N searches visits N cells. On a 30 × 30 map of land I counted 810,000 visits, which is 900². For 300 × 300 that becomes 8.1 · 10^9. By the rough guide of 10^8 simple operations per second, this is more than a minute.

Stopping a search as soon as it meets an earlier cell helps a lot on such a map. But then the running time depends on the shape of the islands, and it is hard to say what the worst shape is.

#### Space complexity

**O(N)**: the marks and the queue of one search.

#### The bridge to the next approach

> "The first search of an island already found all its cells. The later cells ask the same question again, only because I've forgotten the answer. So I keep the marks. When I reach (0, 1), a mark tells me that its island was counted. One array of marks for the whole grid, and each island is searched once."

### Approach 2: One shared set of marks, with recursion (only for small grids)

It is linear and very short, and many people know it by heart. But on this problem's largest maps the recursion can be too deep.

#### What I say out loud

> "Two loops. At land without a mark, I count one island and flood it. The flood marks the cell and calls itself for up, down, left and right. It returns at once if the cell is outside, water, or marked."

#### Intuition

Visiting a complete area from one start is called a **flood fill**. This version is a **depth-first search**, or DFS: it always continues from the newest cell and returns when nothing new is next to it. The land cells are the vertices of a graph, and cells that share a side are connected by an edge. An island is a **connected component** of this graph. (See [[a8-connected-components|Connected Components]].)

The 2 × 2 block shows why marks are necessary. Its cells form a circle.

```mermaid title="Flooding the 2 x 2 block. X marks calls that return at once"
flowchart TD
    A["1: flood(0, 0)"] -->|"down"| B["2: flood(1, 0)"]
    B -->|"right"| C["3: flood(1, 1)"]
    C -->|"up"| D["4: flood(0, 1)"]
    D -->|"left"| E["X (0, 0): marked"]
    A -->|"right"| F["X (0, 1): marked"]
```

The picture leaves out the calls that go outside, to water, or back to the cell before. Look at the lowest cells: from (0, 1), a step to the left would close the circle. The mark on (0, 0) stops it. When everything has returned to (0, 0), it still tries right, but (0, 1) was reached the other way and is marked.

These are the numbers for the whole map, in the order in which the cells are marked:

```text
1 4 . 5
2 3 . .
. . 6 7
```

#### Algorithm

1. Create `visited` for the whole grid.
2. For each cell in reading order: if it is land and not visited, add 1 to the count and call `flood`.
3. `flood(r, c)`: return if the cell is outside, water, or visited. Otherwise mark it and call `flood` for up, down, left and right.

#### Why it is correct

**Invariant:** whenever the loops go on to the next cell, every island is either marked completely or not at all, and the count is the number of marked islands.

- `flood` marks only land that is connected with the start, since it moves from land to neighbouring land.
- `flood` marks all of it. Otherwise there would be a marked cell with an unmarked land neighbour in the same island. But each marked cell calls `flood` for all its neighbours.
- So the loops find unmarked land exactly once per island: at its first cell.

#### Dry run

The map from the interview.

| Reading reaches | State | What happens | Islands |
|---|---|---|---|
| (0, 0) | land, no mark | new; flood marks (0, 0), (1, 0), (1, 1), (0, 1) | 1 |
| (0, 1) | marked | skip | 1 |
| (0, 3) | land, no mark | new; flood marks (0, 3) | 2 |
| (1, 0), (1, 1) | marked | skip | 2 |
| (2, 2) | land, no mark | new; flood marks (2, 2), (2, 3) | 3 |
| (2, 3) | marked | skip | 3 |

`flood` was called 31 times: 3 times from the loops, and 4 times for each of the 7 land cells.

#### Java code

```java title="Approach 2: one shared set of marks, with recursion (only for small grids)"
class Solution {
    public int numIslands(char[][] grid) {
        boolean[][] visited = new boolean[grid.length][grid[0].length];
        int islands = 0;
        for (int r = 0; r < grid.length; r++) {
            for (int c = 0; c < grid[0].length; c++) {
                if (grid[r][c] == '1' && !visited[r][c]) {
                    islands++;                   // land that no earlier flood has reached
                    flood(grid, visited, r, c);
                }
            }
        }
        return islands;
    }

    /** Marks all land that can be reached from (r, c) over unvisited land. */
    private static void flood(char[][] grid, boolean[][] visited, int r, int c) {
        if (r < 0 || r == grid.length || c < 0 || c == grid[0].length) {
            return;                              // outside the grid
        }
        if (grid[r][c] == '0' || visited[r][c]) {
            return;                              // water, or already marked
        }
        visited[r][c] = true;
        flood(grid, visited, r - 1, c);          // up
        flood(grid, visited, r + 1, c);          // down
        flood(grid, visited, r, c - 1);          // left
        flood(grid, visited, r, c + 1);          // right
    }
}
```

#### Time complexity

**O(N)**. Each land cell is marked once and makes four calls. So there are at most 4N calls from `flood`, one per island from the loops, and N steps of the loops themselves.

#### Space complexity

**O(N)**: the marks, and the call stack. On a map that is all land, the walk goes down one column and up the next. It never returns before the last cell, so the depth is N.

I tried this with OpenJDK 17 and default settings on my laptop. All land with 100 × 100 cells worked. 150 × 150 ended with a `StackOverflowError`, and so did 300 × 300, which this problem allows. The limit is different on other machines and with other settings. A judge may give the program a larger stack, but you should not depend on it.

#### The bridge to the next approach

> "The idea is right, and the time is linear. The weak point is the depth: 90,000 open calls in the worst case. An open call only remembers one cell whose neighbours are not all done. I can keep such cells in a queue on the heap, where there is plenty of room. The rest of the program doesn't change."

### Approach 3: One shared set of marks, with a queue (recommended)

#### What I say out loud

> "The loops stay the same. The flood becomes a loop with a queue. I mark the start and put it in. Then I take a cell out, look at its four neighbours, and put each unmarked land cell in. I mark a cell at the moment it goes in, so it can't go in twice."

#### Intuition

With a queue, the flood spreads like a wave: first the start, then its neighbours, then the cells behind them. This is a **breadth-first search**, or BFS. (See [[a8-bfs|Breadth-First Search]].)

```text
order of leaving the queue      queue after each step

1 3 . 5                         1 out:  (1,0) (0,1)
2 4 . .                         2 out:  (0,1) (1,1)
. . 6 7                         3 out:  (1,1)
                                4 out:  empty, island 1 is finished
```

The cell (1, 1) is a neighbour of (1, 0) and of (0, 1). The first one puts it into the queue and marks it. When (0, 1) looks at it, it is marked already.

#### Algorithm

1. The loops and the count are the same as in Approach 2.
2. `flood`: mark the start and put it into the queue.
3. While the queue is not empty, take a cell out. For each of the four neighbours that is inside, land and not marked: mark it and put it into the queue.

#### Why it is correct

- **Once per cell:** a cell is marked when it goes in, and marked cells never go in. So the loop ends after at most N removals.
- **The whole island:** a cell that comes out puts all its unmarked land neighbours in. So no marked cell can end up with an unmarked land neighbour.
- **Counting:** the same invariant as in Approach 2.

**The 20-second version to say to the interviewer:**

> "I scan the grid. Unmarked land is always a new island, because I mark a whole island as soon as I find its first cell. The marking is a BFS: every cell enters the queue once, at the moment it is marked, and checks four neighbours. So the time is linear in the number of cells, and there is no recursion that could get too deep."

#### Dry run

The map from the interview.

| Island | Taken out | Marked and put in | Queue afterwards |
|---|---|---|---|
| 1, start (0, 0) | (0, 0) | (1, 0), (0, 1) | (1, 0), (0, 1) |
| | (1, 0) | (1, 1) | (0, 1), (1, 1) |
| | (0, 1) | none: (1, 1) is marked | (1, 1) |
| | (1, 1) | none: (2, 1) and (1, 2) are water | empty |
| 2, start (0, 3) | (0, 3) | none | empty |
| 3, start (2, 2) | (2, 2) | (2, 3) | (2, 3) |
| | (2, 3) | none | empty |

Three starts, so the answer is 3.

#### Java code

```java title="Approach 3: one shared set of marks, with a queue (recommended)"
import java.util.ArrayDeque;
import java.util.Queue;

class Solution {
    private static final int[][] STEPS = {{-1, 0}, {1, 0}, {0, -1}, {0, 1}};   // up, down, left, right

    public int numIslands(char[][] grid) {
        boolean[][] visited = new boolean[grid.length][grid[0].length];
        int islands = 0;
        for (int r = 0; r < grid.length; r++) {
            for (int c = 0; c < grid[0].length; c++) {
                if (grid[r][c] == '1' && !visited[r][c]) {
                    islands++;                   // land that no earlier flood has reached
                    flood(grid, visited, r, c);
                }
            }
        }
        return islands;
    }

    /** Marks the whole island of (startRow, startCol). */
    private static void flood(char[][] grid, boolean[][] visited, int startRow, int startCol) {
        Queue<int[]> queue = new ArrayDeque<>();
        visited[startRow][startCol] = true;
        queue.add(new int[] {startRow, startCol});
        while (!queue.isEmpty()) {
            int[] cell = queue.remove();
            for (int[] step : STEPS) {
                int r = cell[0] + step[0], c = cell[1] + step[1];
                if (r < 0 || r == grid.length || c < 0 || c == grid[0].length) {
                    continue;                    // outside the grid
                }
                if (grid[r][c] == '0' || visited[r][c]) {
                    continue;                    // water, or already marked
                }
                visited[r][c] = true;            // mark when it enters the queue
                queue.add(new int[] {r, c});
            }
        }
    }
}
```

#### Time complexity

**O(N)** for N = rows · cols. The loops look at every cell once. Each land cell enters and leaves the queue once and checks four neighbours. For 90,000 cells that is about 360,000 checks.

#### Space complexity

**O(N)** for the marks. The queue is usually much smaller. On a map of 300 × 300 land cells, at most 300 cells were waiting at the same time, because the wave is a diagonal line. In general its size is at most N.

#### The bridge to the alternatives

> "This is the version I'd submit. Two things could still change. If the caller allows it, the grid itself can hold the marks, and the extra array disappears. And if the map is not fixed but grows cell by cell, searching again after each change is expensive. Then I need a structure that can merge islands."

### Alternative: Sink the land in the grid (changes the input, only for small grids)

#### What I say out loud

> "Instead of marking a cell in a second array, I turn it into water. A sunk cell is not land any more, so all my checks for marks become the check for land. This destroys the caller's grid, so I'd ask first."

#### Intuition

`visited` answers the question "is this land that I have not seen?" together with the grid. If seen land becomes water, the grid answers it alone.

```text
before          after island 1     after island 2     after island 3

1 1 0 1         0 0 0 1            0 0 0 0            0 0 0 0
1 1 0 0         0 0 0 0            0 0 0 0            0 0 0 0
0 0 1 1         0 0 1 1            0 0 1 1            0 0 0 0
```

At the end, the map is empty. That is the price.

#### Algorithm

1. For each cell in reading order: if it is `'1'`, add 1 to the count and call `sink`.
2. `sink(r, c)`: return if the cell is outside or not `'1'`. Otherwise write `'0'` and call `sink` for the four neighbours.

#### Why it is correct

A sunk cell plays the role of a marked cell in Approach 2. No part of the program needs to tell sunk land from real water: both are skipped. Sinking an island does not change any other island, because islands do not touch.

#### Dry run

The map from the interview.

| Reading reaches | Sunk cells, in order | Islands |
|---|---|---|
| (0, 0) | (0, 0), (1, 0), (1, 1), (0, 1) | 1 |
| (0, 3) | (0, 3) | 2 |
| (2, 2) | (2, 2), (2, 3) | 3 |

All other cells are `'0'` when the loops reach them.

#### Java code

```java title="Alternative: sink the land in the grid (changes the input) (only for small grids)"
class Solution {
    public int numIslands(char[][] grid) {
        int islands = 0;
        for (int r = 0; r < grid.length; r++) {
            for (int c = 0; c < grid[0].length; c++) {
                if (grid[r][c] == '1') {
                    islands++;
                    sink(grid, r, c);
                }
            }
        }
        return islands;
    }

    /** Turns the whole island of (r, c) into water, in the caller's grid. */
    private static void sink(char[][] grid, int r, int c) {
        if (r < 0 || r == grid.length || c < 0 || c == grid[0].length || grid[r][c] != '1') {
            return;
        }
        grid[r][c] = '0';                        // the changed cell is the mark
        sink(grid, r - 1, c);
        sink(grid, r + 1, c);
        sink(grid, r, c - 1);
        sink(grid, r, c + 1);
    }
}
```

#### Time complexity

**O(N)**, as in Approach 2.

#### Space complexity

**No array for marks, but O(N) on the call stack.** The memory that is saved is the smaller part. On my laptop, all land with 200 × 200 cells still ended with a `StackOverflowError`. Sinking can also be combined with the queue of Approach 3. Then the extra memory is only the queue.

### Alternative: Union-find, for a map that grows

#### What I say out loud

> "Every land cell starts as its own island. When I read a cell, I join it with the land above and to the left. Each time two different groups become one, the number of islands drops by one. No search at all. For a fixed map this is no faster, but it can handle new land."

#### Intuition

**Union-find** manages groups that can be merged. Each group has one cell as its representative, the **root**. Every cell points to another cell of its group, and following the pointers leads to the root. `find` returns the root. `union` joins two groups by letting one root point to the other. (See [[a8-union-find|Union-Find]].)

The U shape shows what makes this approach different. While reading the first row, it looks like two islands:

```text
map:   1 0 1      after the first row:    2 islands: {0} {2}
       1 1 1      after cell 4:           2 islands: {0, 3, 4} {2}
                  cell 5 is new:          3
numbers:          joined with 2 above:    2
       0 1 2      joined with 4 (left):   1
       3 4 5
```

Cell 5 touches both groups. So the number falls twice.

#### Algorithm

1. Read the cells in order. For a land cell, create a group of size 1 and add 1 to the count.
2. If the cell above is land, call `union`. If two different groups were joined, subtract 1. Do the same with the cell to the left.
3. Return the count.

`union` puts the smaller group under the larger one, and `find` shortens the paths that it walks. Both keep the paths short.

#### Why it is correct

**Invariant:** after each cell, the count is the number of islands in the part of the map that has been read.

A new cell is one more island. It can only touch land that was read before above it or to its left. Joining two different groups makes one island out of two, so subtracting 1 is right. If both neighbours have the same root, they were connected already, and nothing may be subtracted. That is why `union` reports whether it joined anything. The pairs to the right and below are handled when those cells are read.

#### Dry run

The U shape, `[["1", "0", "1"], ["1", "1", "1"]]`. This is a different map, because the one from the interview never joins two finished groups.

| Cell | Above | Left | Islands | Groups |
|---|---|---|---|---|
| 0 | outside | outside | 1 | {0} |
| 2 | outside | water | 2 | {0} {2} |
| 3 | joined with 0: 3 − 1 | outside | 2 | {0, 3} {2} |
| 4 | water | joined with 3: 3 − 1 | 2 | {0, 3, 4} {2} |
| 5 | joined with 2: 3 − 1 | joined with 4: 2 − 1 | 1 | {0, 2, 3, 4, 5} |

#### Java code

```java title="Alternative: union-find, for a map that grows"
class Solution {
    public int numIslands(char[][] grid) {
        int rows = grid.length, cols = grid[0].length;
        int[] parent = new int[rows * cols];     // the cell (r, c) has the number r * cols + c
        int[] size = new int[rows * cols];       // size of the group, valid at its root
        int islands = 0;
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < cols; c++) {
                if (grid[r][c] == '0') {
                    continue;
                }
                int cell = r * cols + c;
                parent[cell] = cell;
                size[cell] = 1;
                islands++;                       // a new group with one cell
                if (r > 0 && grid[r - 1][c] == '1' && union(parent, size, cell, cell - cols)) {
                    islands--;                   // joined with the group above
                }
                if (c > 0 && grid[r][c - 1] == '1' && union(parent, size, cell, cell - 1)) {
                    islands--;                   // joined with the group to the left
                }
            }
        }
        return islands;
    }

    /** The root of the group of x. Shortens the path on the way. */
    private static int find(int[] parent, int x) {
        while (parent[x] != x) {
            parent[x] = parent[parent[x]];
            x = parent[x];
        }
        return x;
    }

    /** Joins two groups, the smaller one under the larger one. False if they were one group already. */
    private static boolean union(int[] parent, int[] size, int a, int b) {
        int rootA = find(parent, a), rootB = find(parent, b);
        if (rootA == rootB) {
            return false;
        }
        if (size[rootA] < size[rootB]) {
            int swap = rootA;
            rootA = rootB;
            rootB = swap;
        }
        parent[rootB] = rootA;
        size[rootA] += size[rootB];
        return true;
    }
}
```

#### Time complexity

**O(N · α(N))**, where α is the inverse Ackermann function. It grows so slowly that it is at most 4 for any input that fits into a computer. This bound holds for a whole series of operations together, with union by size and path shortening. A single `find` may take O(log N).

#### Space complexity

**O(N)**: two arrays of ints. There is no recursion and no queue.

## 5. Comparison table

N = rows · cols. α is the inverse Ackermann function, in practice at most 4. Nothing depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. First cell of its island? | O(N²) | O(N²) | O(N) |
| 2. Shared marks, recursion | O(N) | O(N) | O(N), partly on the call stack |
| 3. Shared marks, queue | O(N) | O(N) | O(N) on the heap |
| Alt. Sink the land in the grid | O(N) | O(N) | O(N) on the call stack |
| Alt. Union-find | O(N · α(N)) | O(N · α(N)) | O(N) on the heap |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. First cell of its island? | Needs no memory between two searches | Searches an island once per cell | Only as the first step of the derivation |
| 2. Shared marks, recursion | Short, easy to remember | Up to 90,000 open calls | Small maps, or when the stack is known to be large enough |
| 3. Shared marks, queue | Works for every map of any shape; keeps the input | About ten lines more | The answer |
| Alt. Sink the land in the grid | No second array | Destroys the caller's data; same depth as Approach 2 | The grid belongs to you, and memory is short |
| Alt. Union-find | Can add land later without starting over | More code; no visiting order | Land appears over time |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. It is linear, does not touch the input, and has no weak spot on the largest map.

Many interviewers expect the recursive version, and it is a fine first version. If you write it, say the sentence about the depth yourself: "On a map that is all land this is 90,000 calls deep, so in production I'd use a queue."

**Is it optimal?** In time, yes. In the worst case, an algorithm must look at essentially every cell: one unread cell could connect two islands.

**When union-find is better:** when land is added over time and the count is needed after each step. For a fixed map, it has no advantage.

**When to stop:** after Approach 3 and its trace. Mention sinking and union-find in one sentence each. Do not write them unless you are asked.

## 7. Interview script: code it and test it

### What I say while coding

> "A small table with the four steps, so I write the neighbour check once instead of four times."

> "`visited` has the size of the grid. The main loops: if it's land and not visited, count one and flood."

> "I compare with `'1'` in quotes. The grid holds characters."

> "In `flood`, the start is marked before it goes into the queue. In the loop, I compute the neighbour, skip it if it's outside, skip it if it's water or marked. What is left gets marked and goes in."

> "Marking and adding are always two neighbouring lines. If they are ever apart, something can slip in between."

### Testing out loud

**Normal case:** the map from the interview. Starts at (0, 0), (0, 3) and (2, 2). The answer is 3. Correct.

**One cell:** `[["1"]]`. It is counted, and all neighbours are outside. 1. For `[["0"]]` the loops find nothing: 0. Correct.

**Corner contact:** `[["1", "0"], ["0", "1"]]`. The flood from (0, 0) finds only water. (1, 1) has no mark: second island. 2. Correct.

**Block 2 × 2:** in the interview map, (1, 1) is reached from (1, 0) and marked. (0, 1) finds the mark and does not add it again. One island. Correct.

**U shape:** `[["1", "0", "1"], ["1", "1", "1"]]`. The flood from (0, 0) goes (1, 0), (1, 1), (1, 2), (0, 2). When the loops reach (0, 2), it is marked. 1. Correct.

**With a lake:** `[["1", "1", "1"], ["1", "0", "1"], ["1", "1", "1"]]`. The flood goes around the lake on both sides and marks all eight cells. 1. Correct.

**All land, 300 × 300:** one start, 90,000 cells go through the queue. 1. Correct, and I ran it.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 2–3 min | Corners, characters, may the grid change |
| Example by hand | 2 min | "New" or "already counted" for each land cell |
| Slow idea | 2 min | Search per cell, O(N²) |
| Improve | 3 min | Shared marks; recursion or queue |
| Code | 7 min | Loops, steps, flood |
| Trace | 4 min | 2 × 2 block, corner contact |
| Challenges and follow-ups | the rest, about 20 min | Depth, moment of marking, land that is added |

**Where the time should go:** the code is well known, so the interviewer learns little from it. They learn more from your reasons: why the marks are complete after each flood, why a cell is marked when it goes in, and what the recursion costs.

**If you get stuck:**

1. Write the two loops first, with a call `flood(r, c)` that does not exist yet. The structure is half of the solution.
2. If the count is too high, a flood stops too early. Check that all four directions are there.
3. If the program does not end, a cell is not marked before its neighbours are handled.
4. If the queue version feels long, write the recursion, and then replace it. Say that this is your plan.

## 9. Interviewer challenges

### About correctness

#### Why can you add 1 whenever you meet unmarked land?

**What they are testing:** whether you can state the invariant and not only the code.

**How to reason:** suppose the island was counted before. What would be true for all its cells?

**What I say:** "If the island had been counted before, a flood would have started in it, and that flood marks the whole island before the loops go on. So this cell would have a mark. It has none, so the island is new. And after this flood, no cell of it can be counted again."

**Nuance:** this only works because the flood is finished before the loops continue. If a flood tries only right and down, the invariant breaks. For the U shape, such a version returns 2: it starts at (0, 0) and never gets up to (0, 2).

#### What if you mark a cell when it comes out of the queue?

**What they are testing:** the most common bug in BFS.

**How to reason:** how many cells can put the same neighbour into the queue before it is taken out?

**What I say:** "The count stays right, but the running time explodes. In a block, a cell has two neighbours in the wave before it, and both put it in. Each copy adds copies of the next cells. I counted the entries: on a 10 by 10 block of land there are 184,755 instead of 100. On 300 by 300 it would never end."

**Nuance:** if you check the mark again when a cell comes out and skip copies, it is linear again, with up to four entries per cell. Marking on entry is simpler.

### About the approach

#### BFS or DFS: does it matter here?

**What they are testing:** whether you know what depends on the order.

**How to reason:** which property of the visit does the count use?

**What I say:** "The count only needs that the whole island is visited. Both do that. It would matter for distances: BFS finds cells in order of their distance. Here I decide by the memory. The recursive DFS needs up to 90,000 open calls. The queue held at most 300 cells on the same map."

**Nuance:** a DFS with my own stack is as safe as the queue. The danger is the call stack, not the order.

#### When would you use union-find?

**What they are testing:** whether you know more than one tool and when each one fits.

**How to reason:** what changes if land is added after the count?

**What I say:** "When the map isn't final. If a cell becomes land, I create a group, add 1, and join it with up to four neighbours. Each successful join subtracts 1. That is almost constant time per new cell. Starting a new search after each cell would cost O(N) every time. If land can also disappear, union-find doesn't help, because it can't split groups."

**Nuance:** the subtraction must depend on the result of `union`. If you always subtract 1 for a land neighbour, a 2 × 3 block of land gives −1 islands.

## 10. Follow-up questions the interviewer might ask

**"How large is the largest island?"**
Count the cells that come out of the queue during one flood, and keep the maximum. O(N) time and space. That is [[nc-max-area-of-island|Max Area of Island]].

**"The map is 1000 × 1000 and comes from standard input."**
Same algorithm. An `int` array as the queue avoids a million small objects. [[cses-counting-rooms|Counting Rooms]] does this.

**"Land is added one cell at a time. Return the count after each step."**
Union-find as above, but check all four neighbours, because cells to the right and below may already be land. If the same cell is added twice, the count must not change. O(k · α(N)) for k steps, plus O(N) for the arrays. This is known as "Number of Islands II".

**"Do not count islands that touch the edge of the map."**
First flood from all land cells on the edge without counting. Then run the normal loops. O(N) time and space. [[nc-surrounded-regions|Surrounded Regions]] uses the same first step.

**"The map does not fit into memory."**
Read it row by row and use union-find with labels for the current and the previous row only. The labels must be renumbered after each row, so that they do not grow. O(cols) memory, about O(N) time.

**"Count the lakes."**
Swap the roles: count the groups of water that do not touch the edge. Water is then usually connected over four sides as well, but ask: if land is connected over four sides, some definitions let water connect over corners. O(N).

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Counting land cells without land above or to the left.** In the U shape, (0, 0) and (0, 2) both look like the start of an island. The result is 2 instead of 1.
- **Flooding only to the right and down.** The islands may bend back. The U shape gives 2 here too.
- **Including corners.** The interview map then has 2 islands instead of 3.
- **Changing the grid without asking.** The answer is right, but the caller's data is gone.

### Implementation mistakes

> [!MISTAKE] Comparing with the number 1
> `grid[r][c] == 1` compiles, because Java compares the character code. The code of `'1'` is 49, so the condition is never true, and every map has 0 islands.

- **No mark, or a mark after the calls.** Two neighbouring land cells call each other until the `StackOverflowError`.
- **Marking on removal from the queue.** See section 9.
- **Subtracting 1 for every land neighbour in union-find.** For `[["1", "1", "1"], ["1", "1", "1"]]` the result is −1. Subtract only if two different groups were joined.
- **Joining cells instead of roots.** `parent[a] = b` without `find` cuts cells off from their old group. Always connect the roots.
- **Swapping rows and columns in the bounds check.** `r` is compared with `grid.length`, `c` with `grid[0].length`. On square maps, the mistake does not show.

## 12. Pattern recognition

**The pattern:** number of connected components. An outer loop looks for an unmarked start, a flood marks the whole component, and the number of starts is the answer.

**Signals in the problem statement:**

- "How many groups / islands / regions / clusters?"
- A rule that says which neighbours belong together.
- The order and the distances do not matter, only whether things are connected.
- If the connections arrive over time, think of union-find.

**Related problems in this list:**

- [[cses-counting-rooms|Counting Rooms]]: the same question as a complete program with a million cells. That page is about the call stack and the int queue.
- [[nc-max-area-of-island|Max Area of Island]]: the flood returns a size.
- [[nc-number-of-connected-components|Number of Connected Components]]: the same pattern with a list of edges instead of a grid.
- [[nc-surrounded-regions|Surrounded Regions]]: the flood starts at the edge.
- [[nc-rotting-oranges|Rotting Oranges]]: here the order of BFS matters, because it asks for a time.

**Takeaway:** count the starts, not the cells, and finish marking one island before you look for the next.

## 13. 60-second revision card

**Key insight:** if every island is marked completely at its first cell, then unmarked land always means a new island.

**Invariant:** between two steps of the scan, each island is marked completely or not at all, and the count is the number of marked islands.

**Complexity:** O(rows · cols) time and space.

**Code skeleton:**

```java title="Number of Islands with one queue" fragment="public int numIslands(char[][] grid)"
int rows = grid.length, cols = grid[0].length, islands = 0;
boolean[] visited = new boolean[rows * cols];
int[] queue = new int[rows * cols];
int[] dr = {-1, 1, 0, 0}, dc = {0, 0, -1, 1};
for (int s = 0; s < rows * cols; s++) {
    if (grid[s / cols][s % cols] == '0' || visited[s]) continue;
    islands++;                                           // unmarked land: a new island
    int head = 0, tail = 0;
    visited[s] = true;
    queue[tail++] = s;
    while (head < tail) {
        int cell = queue[head++];
        for (int d = 0; d < 4; d++) {
            int r = cell / cols + dr[d], c = cell % cols + dc[d];
            if (r < 0 || r == rows || c < 0 || c == cols) continue;
            int next = r * cols + c;
            if (grid[r][c] == '0' || visited[next]) continue;
            visited[next] = true;                        // mark on entry
            queue[tail++] = next;
        }
    }
}
return islands;
```

**Main traps:**

- `'1'` is a character.
- Mark when a cell goes in, not when it comes out.
- All four directions.
- The recursive version can overflow the call stack on large islands.
- Ask before you sink the caller's land.

**What to say in one breath:** "I scan the grid. Unmarked land is a new island, so I count it and mark the whole island with a BFS before I go on. Every cell is marked once when it enters the queue. Linear time, linear space, no deep recursion, and the grid stays as it was."
