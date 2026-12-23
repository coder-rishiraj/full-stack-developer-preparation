---
problemId: nc-walls-and-gates
title: Walls And Gates
source: neetcode
sourceUrl: https://leetcode.com/problems/walls-and-gates/
difficulty: medium
patterns: [graphs, bfs]
relatedLessons: [a8-multi-source-bfs, a8-bfs, a5-queue, a14-deriving-optimization]
companies: []
timeToSolve: 20
---

## 1. Problem restatement

You get a map as a grid of numbers. `-1` is water, which nobody can cross. `0` is a treasure. `2147483647` is a land cell that is still empty. This number is the largest `int`, and here it means "infinitely far". Write into each land cell how many steps it is away from its nearest treasure. A step goes up, down, left or right, and never through water. A land cell that cannot get to any treasure keeps its number. Change the grid itself and return nothing.

In the examples, `INF` stands for `2147483647`.

**Example 1**

- Input: `grid = [[INF, -1, 0, INF], [INF, INF, INF, -1], [INF, -1, INF, -1], [0, -1, INF, INF]]`
- The grid afterwards: `[[3, -1, 0, 1], [2, 2, 1, -1], [1, -1, 2, -1], [0, -1, 3, 4]]`
- Why: the cell in the top left corner needs 3 steps down to the treasure at the bottom. The one at the top would take 4 steps.

**Example 2**

- Input: `grid = [[0, -1], [INF, INF]]`
- The grid afterwards: `[[0, -1], [1, 2]]`
- Why: the cell in the bottom right corner has water above it. So it has to go around: left, then up.

**What the problem statement guarantees**

This problem is a premium problem on LeetCode. The statement, the examples and the constraints here are from NeetCode's free version of it, called Islands and Treasure, and so is the method name `islandsAndTreasure`. LeetCode's version tells the same story with rooms, walls (`-1`) and gates (`0`).

- The grid has m rows and n columns, with 1 ≤ m, n ≤ 100.
- Every cell is `-1`, `0` or `2147483647`.
- The grid must be changed in place.

## 2. Practice first: try it before reading on

If you have not solved this problem yourself yet, stop here. Most people find a correct solution quickly. The interesting part is a small change that makes it many times faster.

**How to practise**

1. Set a timer for 20 minutes and talk out loud.
2. Take the grid `[[0, INF, INF], [INF, -1, INF], [INF, INF, 0]]` and fill it in by hand. In which order did you write the numbers?
3. Say a first solution that is certainly correct, and count its steps for a grid of 100 × 100.
4. Look for work that this solution does more than once.
5. Write the code, then trace it on Example 1.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> You can ask every land cell "where is your nearest treasure?". Or you can stand at the treasures and tell the land cells how far away they are. Which of the two repeats less work?

> [!HINT] Hint 2: the kind of tool you need
> Move outwards from the treasures in rings, with a queue. If every treasure gets its own round, a cell can receive several numbers. What happens if all treasures start at the same time?

> [!HINT] Hint 3: almost the whole plan
> Put all cells with a 0 into one queue. Take a cell out. Each neighbour that still holds 2147483647 gets the number of the cell plus 1, and joins the queue. Water, treasures and cells that already have a number are skipped. When the queue is empty, you are done.

**Check yourself before revealing the walkthrough**

- [ ] My code returns the expected grid for both examples
- [ ] Cells that cannot get to a treasure still hold 2147483647
- [ ] I never add 1 to 2147483647
- [ ] I can explain why no number has to be corrected later
- [ ] I can say how often each cell is handled, whatever the number of treasures

## 3. Interview script: understand the problem (≈3 min)

**Me:** Each land cell gets the distance to its nearest treasure. Distance means the number of steps along the land, not the straight line?

**Interviewer:** Right. You can't cross water.

**Me:** Four directions, no diagonals?

**Interviewer:** Four.

**Me:** Can a path go over a treasure cell?

**Interviewer:** What do you think?

**Me:** It doesn't matter. If a path goes over a treasure, then this treasure is nearer than the one at the end. So the shortest distance never needs it. And cells that can't get anywhere?

**Interviewer:** They keep their value.

**Me:** Good, so there's no special value to write. There may also be no treasure at all, and then the grid stays as it is. How large is it?

**Interviewer:** Up to 100 by 100.

**Me:** 10,000 cells. The value for "empty" is the largest `int`. I have to be careful not to add 1 to it, because that would become negative. Let me do a small example by hand: treasures in two opposite corners and water in the middle.

```text
before                 after

 0   INF  INF           0   1   2
INF   ~   INF           1   ~   1
INF  INF   0            2   1   0
```

**Me:** The top right cell is 2 steps away from both treasures. All others have one treasure that is nearer. I notice that I wrote the ones first, around both treasures, and then the twos.

(In the drawings, `~` is water.)

### Given constraints

These are from NeetCode's statement of the problem (LeetCode's own version is premium).

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ m, n ≤ 100 | At most 10,000 cells. Cells times cells is 10^8, which is slow but not hopeless. So the interview is about the better idea, not about passing at all. |
| Values are only -1, 0 and 2147483647 | A cell with any other number is one that I have filled. So the grid can serve as its own list of visited cells. |
| Change the grid in place | No return value. A separate array would have to be copied back. |
| Cells without a treasure in reach keep their value | I only write when I arrive from a treasure. Then this happens by itself. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Distance along land, four directions | The grid is a graph with steps of equal cost. |
| A path over a treasure is never needed | Treasure cells can be skipped like water when they are neighbours. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| All rows have the same length, and there is at least one cell | The limits say so. I use `grid[0].length`. |
| No other code reads the grid while I change it | In between, some cells have numbers and others do not. |

### Edge cases I will keep in mind

- No treasure at all: `[[INF, INF], [INF, INF]]`.
- A single cell: `[[0]]`, `[[-1]]`, `[[INF]]`.
- Land behind water: `[[0, -1, INF]]`.
- Only treasures: `[[0, 0], [0, 0]]`.
- A cell in the middle between two treasures: `[[0, INF, INF, INF, 0]]`.
- The largest grid with one treasure, and with none.

## 4. Think out loud: from first idea to best solution

> "Each land cell can search for its treasure. That's correct, but it's a search per cell. Then I turn it around: treasures are the ones who know something, so they should do the talking. One treasure after the other means that numbers get corrected. All treasures together means that each number is right at once."

### Approach 1: Every land cell searches for its treasure (too slow for more than small grids)

#### What I say out loud

> "For each land cell I search outwards in rings. All cells one step away, then two steps away, and so on. The first treasure I meet is the nearest one, and its ring is the answer. If the rings end without a treasure, the cell keeps its value."

#### Intuition

This follows the question word by word. The search in rings is **[[a8-bfs|breadth-first search]]** (BFS): cells wait in a [[a5-queue|queue]], the oldest one is handled first. So nearer cells are always handled before cells that are further away.

One detail makes it safe to write the results into the grid at once. Later searches will find numbers like 3 in cells that used to be empty. They must treat them as land. So the search asks "is it water?" and "is it a treasure?", and nothing else.

#### Algorithm

1. For each cell with 2147483647:
2. Start a BFS there, with its own table of visited cells. Store the number of steps together with the position.
3. When a cell with 0 is taken out, write its steps into the starting cell.
4. If the queue gets empty, leave the value as it is.

#### Why it is correct

- The queue hands out cells in the order of their distance from the start. So the first treasure that comes out is a nearest one, and its number of steps is the shortest distance.
- If no treasure comes out, every cell in reach has been looked at. Then there is none.

#### Dry run

`[[0, INF, INF], [INF, -1, INF], [INF, INF, 0]]`, neighbours in the order up, down, left, right.

| Land cell | Cells taken out until a treasure | Result |
|---|---|---|
| (0,1) | 2 | 1, from (0,0) |
| (0,2) | 4 | 2 |
| (1,0) | 2 | 1, from (0,0) |
| (1,2) | 3 | 1, from (2,2) |
| (2,0) | 4 | 2 |
| (2,1) | 3 | 1, from (2,2) |

Together 18 cells were taken out to fill 6 cells. The grid is now `[[0, 1, 2], [1, -1, 1], [2, 1, 0]]`.

#### Java code

```java title="Approach 1: one search per land cell"
import java.util.ArrayDeque;

class Solution {
    private static final int LAND = Integer.MAX_VALUE;
    private static final int[][] STEPS = {{-1, 0}, {1, 0}, {0, -1}, {0, 1}};

    public void islandsAndTreasure(int[][] grid) {
        for (int r = 0; r < grid.length; r++) {
            for (int c = 0; c < grid[0].length; c++) {
                if (grid[r][c] == LAND) {
                    grid[r][c] = nearest(grid, r, c);
                }
            }
        }
    }

    /** Searches outwards from one land cell, ring by ring, until it meets a treasure. */
    private static int nearest(int[][] grid, int startR, int startC) {
        int rows = grid.length, cols = grid[0].length;
        boolean[][] seen = new boolean[rows][cols];
        ArrayDeque<int[]> queue = new ArrayDeque<>();
        seen[startR][startC] = true;
        queue.add(new int[] {startR, startC, 0});            // row, column, steps from the start
        while (!queue.isEmpty()) {
            int[] cell = queue.remove();
            if (grid[cell[0]][cell[1]] == 0) return cell[2];
            for (int[] step : STEPS) {
                int r = cell[0] + step[0], c = cell[1] + step[1];
                if (r < 0 || r == rows || c < 0 || c == cols) continue;
                if (grid[r][c] == -1 || seen[r][c]) continue;
                seen[r][c] = true;
                queue.add(new int[] {r, c, cell[2] + 1});
            }
        }
        return LAND;                                         // no treasure can be reached
    }
}
```

#### Time complexity

**O((m · n)²) in the worst case.** There are up to m · n searches, and each can visit all m · n cells. On a grid of 100 × 100 with one treasure in a corner, I counted 74,255,099 cells taken out. With no treasure at all, every search looks at everything: exactly 100,000,000. That is about a second or more, at a rough 10^8 simple steps per second.

#### Space complexity

**O(m · n)** for the table of visited cells and the queue. A new table is created for every search, and the old one can be cleaned up.

#### The bridge to the next approach

> "The worst case is a grid without treasures. Then 10,000 cells all search, and find nothing. That shows what's wrong: the cells ask, but they don't know anything. The information is at the treasures. If a treasure sends its distances out, the land cells don't need to search. With no treasure, nothing happens at all."

### Approach 2: Every treasure spreads its distances (corrects numbers later)

This rung turns the direction around. It is short and popular, but its worst case is not better than Approach 1, and its recursion is deep.

#### What I say out loud

> "From each treasure I walk in all directions and carry a counter of steps. If a cell holds a larger number than my counter, I write mine and go on from there. If it holds a smaller or equal number, somebody was here on a way that is as good, so I stop. Water is −1 and treasures are 0, so they are always smaller, and I stop there too."

#### Intuition

It is a **depth-first search**: it goes on from a cell to a neighbour at once, before it tries the other neighbours. One comparison, `grid[r][c] <= steps`, stops it at water, at treasures and at cells with a better number. Cutting off a search like this is called **pruning**.

The weak point is the order. Going deep first means that a cell may be reached over a long way first, and over a short way later. Then its number is corrected, and everything behind it must be corrected again.

```text
after the first treasure (0,0)      after the second treasure (2,2)

0  1  2                             0  1  2
1  ~  3                             1  ~  1
2  3  0                             2  1  0
```

The two threes were right for the first treasure alone. The second one had to replace them.

```mermaid title="Calls from the treasure (0,0) that write a number"
flowchart TD
    A["treasure (0,0)"] --> B["(1,0) gets 1"]
    B --> C["(2,0) gets 2"]
    C --> D["(2,1) gets 3"]
    D --> E["(2,2) is a treasure: stop"]
    A --> F["(0,1) gets 1"]
    F --> G["(0,2) gets 2"]
    G --> H["(1,2) gets 3"]
    H --> I["(2,2) is a treasure: stop"]
```

#### Algorithm

1. For each cell with 0, call `spread` for its four neighbours with 1 step.
2. `spread(r, c, steps)`: return if the cell is outside the grid or if `grid[r][c] <= steps`.
3. Write `steps` into the cell. Call `spread` for the four neighbours with `steps + 1`.

#### Why it is correct

- **No number is too small,** because each one is the length of a real way from a treasure.
- **No number stays too large.** Take a shortest way from a treasure to some cell. Its first land cell gets 1, and nothing smaller is possible. When a cell on the way gets its final value i, `spread` is called for the next cell with i + 1. Afterwards that cell holds i + 1 or less, and less is not possible. So this holds up to the last cell of the way.
- **It stops,** because a call goes on only when it makes a number smaller.

#### Dry run

The same grid. Neighbours in the order down, up, right, left. Only the calls that hold a land cell are shown.

| Treasure | Cell | Steps | It holds | What happens |
|---|---|---|---|---|
| (0,0) | (1,0) | 1 | INF | write 1 |
| | (2,0) | 2 | INF | write 2 |
| | (1,0) | 3 | 1 | stop |
| | (2,1) | 3 | INF | write 3 |
| | (2,0) | 4 | 2 | stop |
| | (0,1) | 1 | INF | write 1 |
| | (0,2) | 2 | INF | write 2 |
| | (1,2) | 3 | INF | write 3 |
| | (0,2) | 4 | 2 | stop |
| | (0,1) | 3 | 1 | stop |
| (2,2) | (1,2) | 1 | 3 | write 1: corrected |
| | (0,2) | 2 | 2 | stop |
| | (2,1) | 1 | 3 | write 1: corrected |
| | (2,0) | 2 | 2 | stop |

8 numbers were written for 6 cells, with 40 calls in all (the rest ended at the border, at water or at a treasure).

#### Java code

```java title="Approach 2: every treasure spreads its distances (only for small grids in the browser)"
class Solution {
    public void islandsAndTreasure(int[][] grid) {
        for (int r = 0; r < grid.length; r++) {
            for (int c = 0; c < grid[0].length; c++) {
                if (grid[r][c] == 0) {
                    spread(grid, r + 1, c, 1);
                    spread(grid, r - 1, c, 1);
                    spread(grid, r, c + 1, 1);
                    spread(grid, r, c - 1, 1);
                }
            }
        }
    }

    /** We can be at (r, c) after this many steps. Goes on only if that is better than what is known. */
    private static void spread(int[][] grid, int r, int c, int steps) {
        if (r < 0 || r == grid.length || c < 0 || c == grid[0].length) return;
        if (grid[r][c] <= steps) return;         // water (-1), a treasure (0), or a way that is as short
        grid[r][c] = steps;
        spread(grid, r + 1, c, steps + 1);
        spread(grid, r - 1, c, steps + 1);
        spread(grid, r, c + 1, steps + 1);
        spread(grid, r, c - 1, steps + 1);
    }
}
```

#### Time complexity

**O((m · n)²) in the worst case.** The number in a cell only goes down, and a first number can be at most m · n. So a cell is written at most m · n times, and each write makes four calls. This limit holds for all treasures together. It is not only theory: on an open 100 × 100 grid with one treasure in a corner, I counted 24,512,499 writes and 98,050,000 calls. The search first winds through the whole grid like a snake, and then corrects the numbers thousands of times. In a corridor with one treasure, each cell is written once.

#### Space complexity

**O(m · n) on the call stack.** On the open grid above, 9,999 calls were nested. My tests pass with Java's default stack size on my laptop, but Java does not promise a depth. The browser version of this site stops much earlier.

#### The bridge to the next approach

> "The direction is right now, but the order is wrong. A cell gets the 3 and then the 1. If the 1 always came first, the first number in each cell would be final, and nobody would write twice.
>
> So I want all ones first, around *all* treasures. Then all twos, next to the ones. Then all threes. This is the order of a queue again. And the change that removes the second problem is to put all treasures into the queue at the beginning, instead of finishing one treasure before the next."

### Approach 3: One breadth-first search from all treasures (recommended)

#### What I say out loud

> "I put every treasure into one queue before I start. Then it's an ordinary breadth-first search. I take a cell out and look at its four neighbours. If a neighbour still holds the largest `int`, it gets my number plus 1 and joins the queue. Everything else is skipped. The first number a cell gets comes from the nearest treasure, so it's final. Each cell enters the queue once."

#### Intuition

Think of drops that fall into still water at the same moment. Every drop makes a ring that grows. A point of the surface is touched first by the ring of the nearest drop. This is a **[[a8-multi-source-bfs|multi-source BFS]]**: one search with many starts.

Here is Example 1 as the rings grow. `INF` cells are shown as a dot.

```text
start         ring 1        ring 2        ring 3        ring 4

.  ~  0  .    .  ~  0  1    .  ~  0  1    3  ~  0  1    3  ~  0  1
.  .  .  ~    .  .  1  ~    2  2  1  ~    2  2  1  ~    2  2  1  ~
.  ~  .  ~    1  ~  .  ~    1  ~  2  ~    1  ~  2  ~    1  ~  2  ~
0  ~  .  .    0  ~  .  .    0  ~  .  .    0  ~  3  .    0  ~  3  4
```

Look at ring 2, second row. The two cells with a 2 got their number from different treasures: the left one from the bottom treasure, the right one from the top. They touch, and neither ring goes on into the other. Nobody has to compare treasures. The order of arrival does it.

**Why this is the same as a search with one start.** Imagine one more cell, connected to all treasures. A search from there would visit the treasures first, then all cells one step away from a treasure, and so on. All numbers would be larger by 1, and nothing else changes. So everything you know about a normal BFS stays true.

#### Algorithm

1. Add every cell with 0 to a queue.
2. While the queue is not empty, take a cell out.
3. For each of its four neighbours inside the grid: if it holds 2147483647, write the number of the current cell plus 1 into it, and add it to the queue.

#### Why it is correct

**Invariant:** the numbers of the cells in the queue never go down from front to back, and the last is at most 1 larger than the first.

- At the start all are 0. When a cell with d is taken out, its new neighbours get d + 1 and go to the end. So the rule stays true, and cells leave the queue in the order of their numbers.
- **The first number is final.** Let a cell be d steps away from its nearest treasure. Follow a shortest way from this treasure. The treasure is in the queue from the beginning. When a cell on the way with the right number i is taken out, the next cell gets i + 1, or it already has a number. That number cannot be smaller than the true distance, and it cannot be larger, because it was written by a cell that left the queue earlier. So every cell on the way gets the right number.
- **Cells without a treasure in reach** are never a neighbour of a cell in the queue. They keep their value.
- **Filled cells are not touched again,** because the test only lets the value 2147483647 through.

**The 20-second version to say to the interviewer:**

> "I start from all treasures at once. The queue then gives me the cells in the order of their distance to the nearest treasure. So the first number that a cell gets is the right one, and I never correct anything. The grid itself tells me which cells are still empty. Each cell enters the queue at most once, so it's O(m · n), whether there's one treasure or a thousand."

#### Dry run

The same small grid, `[[0, INF, INF], [INF, -1, INF], [INF, INF, 0]]`, neighbours in the order up, down, left, right.

| Taken out | Its number | New numbers | Queue after |
|---|---|---|---|
| start | | | (0,0) (2,2) |
| (0,0) | 0 | (1,0) = 1, (0,1) = 1 | (2,2) (1,0) (0,1) |
| (2,2) | 0 | (1,2) = 1, (2,1) = 1 | (1,0) (0,1) (1,2) (2,1) |
| (1,0) | 1 | (2,0) = 2 | (0,1) (1,2) (2,1) (2,0) |
| (0,1) | 1 | (0,2) = 2 | (1,2) (2,1) (2,0) (0,2) |
| (1,2) | 1 | none | (2,1) (2,0) (0,2) |
| (2,1) | 1 | none | (2,0) (0,2) |
| (2,0) | 2 | none | (0,2) |
| (0,2) | 2 | none | empty |

8 cells were taken out: 2 treasures and 6 land cells. Each number was written once. When (1,2) looked at (0,2), the 2 was already there, and it would have written the same number.

#### Java code

```java title="Approach 3: one breadth-first search from all treasures (recommended)"
import java.util.ArrayDeque;

class Solution {
    private static final int LAND = Integer.MAX_VALUE;
    private static final int[][] STEPS = {{-1, 0}, {1, 0}, {0, -1}, {0, 1}};

    public void islandsAndTreasure(int[][] grid) {
        int rows = grid.length, cols = grid[0].length;
        ArrayDeque<int[]> queue = new ArrayDeque<>();
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < cols; c++) {
                if (grid[r][c] == 0) queue.add(new int[] {r, c});   // all treasures start together
            }
        }
        while (!queue.isEmpty()) {
            int[] cell = queue.remove();
            for (int[] step : STEPS) {
                int r = cell[0] + step[0], c = cell[1] + step[1];
                if (r < 0 || r == rows || c < 0 || c == cols) continue;
                if (grid[r][c] != LAND) continue;                   // water, treasure, or already filled
                grid[r][c] = grid[cell[0]][cell[1]] + 1;
                queue.add(new int[] {r, c});
            }
        }
    }
}
```

#### Time complexity

**O(m · n).** The first loop looks at each cell once. In the search, a cell is added only at the moment when its value changes from 2147483647, which happens once. Treasures are added once by the first loop. Each cell that is taken out checks four neighbours. For the largest grid that is 10,000 cells and 40,000 checks, against 98 million calls in Approach 2. The number of treasures does not appear.

#### Space complexity

**O(m · n) in the worst case** for the queue. If every cell is a treasure, all 10,000 are in it at the start. On an open 100 × 100 grid with one treasure in the middle, the longest queue had 199 cells. No table of visited cells is needed.

## 5. Comparison table

m = rows, n = columns. Nothing here depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Every land cell searches | O((m · n)²), less if treasures are everywhere | O((m · n)²), 10^8 cells without a treasure | O(m · n) |
| 2. Every treasure spreads, depth first | depends on the shape | O((m · n)²), 98 million calls on an open grid | O(m · n) call stack |
| 3. All treasures in one BFS | O(m · n) | O(m · n) | O(m · n) for the queue |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Every land cell searches | Follows the question; one cell can be asked alone | Repeats the same search thousands of times | If only a few cells need an answer |
| 2. Every treasure spreads, depth first | Very short, no queue | Corrects numbers again and again; deep recursion | Narrow corridors, small grids |
| 3. All treasures in one BFS | Linear, each number is final | Needs the idea that all start together | The answer |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3.

**Is it optimal?** Yes, up to a constant factor. In the worst case you must look at essentially every cell, because each land cell needs its own number. So Ω(m · n) is a lower bound.

**When another one is better in practice:** if somebody asks for the distance of one single cell, a search from this cell can stop at the first treasure. That is Approach 1 for one cell. For the whole grid it never wins.

**Where to stop:** when the search is written. There is one possible change: use one `int` per cell, `r * n + c`, instead of a small array in the queue. It saves memory, not steps. With 10,000 cells it is not worth much time.

## 7. Interview script: code it and test it

### What I say while coding

> "First I collect all treasures. It's important that all of them are in the queue before I take the first one out."

> "The test for a neighbour has two parts. First: is it inside the grid? Second: does it still hold the largest `int`? Everything else is water, a treasure, or already done."

> "I write the number at the moment when I add the cell. So the grid is also my list of visited cells, and no cell enters twice."

> "The new number is the number of the current cell plus 1. The current cell is never empty, so I never add 1 to the largest `int`."

### Testing out loud

**Example 1 (normal case):** the queue starts with (0,2) and (3,0). (0,2) gives a 1 to (1,2) and (0,3). (3,0) gives a 1 to (2,0). Then the twos: (2,2) and (1,1) from (1,2), and (1,0) from (2,0). Then the threes: (3,2) and (0,0). Then (3,3) gets 4. The result is `[[3, -1, 0, 1], [2, 2, 1, -1], [1, -1, 2, -1], [0, -1, 3, 4]]`. Correct.

**Example 2:** (0,0) gives 1 to (1,0), which gives 2 to (1,1). The grid is `[[0, -1], [1, 2]]`. Correct.

**No treasure:** `[[INF, INF], [INF, INF]]`. The queue is empty, the loop does not run, and nothing changes. Correct.

**A single cell:** `[[0]]` puts one cell into the queue, which has no neighbours. `[[-1]]` and `[[INF]]` leave the queue empty. All three stay as they are. Correct.

**Land behind water:** `[[0, -1, INF]]`. The treasure sees only water. The last cell keeps 2147483647. Correct.

**Only treasures:** `[[0, 0], [0, 0]]`. Four cells in the queue, no neighbour is empty. Nothing changes. Correct.

**Between two treasures:** `[[0, INF, INF, INF, 0]]`. (0,1) and (0,3) get 1. Then (0,1) gives 2 to (0,2), and (0,3) finds it filled. The result is `[[0, 1, 2, 1, 0]]`. Correct.

**The largest grid:** 100 × 100 with one treasure in the corner. 10,000 cells are taken out, and the opposite corner gets 198. Without a treasure nothing is taken out.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | Water, four directions, unreachable cells, change in place |
| A search per cell | 4 min | Correct, 10^8 steps, and why it repeats work |
| Turn it around | 6 min | From the treasures, then all of them at once |
| Code | 8 min | Collect treasures, one loop |
| Trace | 5 min | Example 1 as rings, a grid without treasures |
| Challenges and follow-ups | 17 min | Proof, separate arrays, moving treasures |
| Reserve | 2 min | |

**Where the time should go:** into the two steps from "every cell searches" to "all treasures search together". Say both reasons out loud. The code is short.

**If you get stuck:**

1. Write the search for one treasure only. Then ask what must change for two.
2. If you think that you need to compare treasures, draw two of them in one row and fill in the numbers ring by ring.
3. If you cannot find a better idea, code Approach 1. It is correct, and 100 × 100 is small.

## 9. Interviewer challenges

### About the idea

#### How do you know that a cell gets its number from the nearest treasure?

**What they are testing:** whether you can prove the property that makes the solution fast.

**How to reason:** think about the order in which cells leave the queue, and about what a farther treasure would have to do.

**What I say:** "All treasures start with 0. The queue first hands out all zeros, then all ones, then all twos. Suppose a cell has a treasure 3 steps away and another one 5 steps away. The first one arrives with the third ring. The second one could only arrive with the fifth. By then the cell is filled. So the first to arrive is always a nearest one."

**Nuance:** if two treasures are equally near, the order in the queue decides who writes. The number is the same.

#### Could you run the search from one treasure after the other, with the same test for empty cells?

**What they are testing:** whether you understand why the start matters.

**How to reason:** the first search would fill everything it can get to. Ask what is left for the second one.

**What I say:** "No. The first treasure would fill the whole area with its own distances, and the second would find nothing empty. On my small example, the cell next to the second treasure would keep a 3 instead of a 1. I could allow the second search to overwrite larger numbers. That's correct, but then a cell can be handled once per treasure."

**Nuance:** with k treasures, that correct version costs O(k · m · n). For one or two treasures there is no difference worth mentioning.

### About the details

#### You use the grid as your visited list. When is that a bad idea?

**What they are testing:** whether you think about side effects.

**How to reason:** it works because "empty" has a value of its own, and because the task asks for a change in place.

**What I say:** "Here it's what the task asks for. If the method had to leave its input alone, I'd fill a second grid with the largest `int` and use that one for the test. That costs O(m · n) more memory. If a room could already contain other numbers, I'd also need a separate mark."

**Nuance:** another reader of the same grid could see a half-filled state. For concurrent code, build a new grid and replace the old one at the end.

#### Why not depth-first search? Your second version is shorter.

**What they are testing:** whether "it works" is enough for you.

**How to reason:** count how often a cell is written. A depth-first search reaches cells over detours first.

**What I say:** "It gives the right result, because it corrects numbers. But on an open 100 by 100 grid it wrote 24 million numbers for 10,000 cells, and the recursion was almost 10,000 calls deep. The breadth-first search writes each number once. Depth-first search is good for questions like 'is it connected', not for 'how far'."

**Nuance:** a different order of the four calls changes the count, but not the worst case.

## 10. Follow-up questions the interviewer might ask

**"Return the position of the nearest treasure too."**
Keep a second grid. When a cell is filled, copy the treasure from the cell that fills it. O(m · n) time and space. With ties, one of the nearest is stored.

**"Find the land cell that is farthest from any treasure."**
It is the last cell that is taken out of the queue. Its number is the answer. O(m · n). [[nc-rotting-oranges|Rotting Oranges]] asks this question in other words.

**"A new treasure appears. Update the grid."**
Start a BFS from the new treasure, and enter a cell only if the new number is smaller than the old one. Cells for which nothing improves stop the search. The worst case is O(m · n) per new treasure, but often only the surroundings change.

**"A treasure disappears."**
This is harder, because numbers grow. Running the whole search again takes O(m · n). To do less, collect the cells whose nearest treasure was the one that is gone, clear them, and restart from the cells around this area. That needs the stored treasure per cell.

**"Some land cells take longer to cross."**
Then rings no longer match distances. Use a priority queue with all treasures in it at the start: [[a8-dijkstra|Dijkstra's algorithm]] with many sources, O(m · n · log(m · n)) time.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Searching from each land cell without asking what it costs.** It is a fair first step, but say the 10^8 before the interviewer does.
- **Starting the search for the first treasure while still looking for the others.** The first treasure then fills cells that belong to later ones. For the small example this gives `[[0, 1, 2], [1, -1, 3], [2, 3, 0]]` (verified). The two threes should be ones.
- **Counting the straight-line distance.** Water makes the way longer. In Example 2 the cell (1,1) is 2 steps away, and in a larger grid with more water the difference can be any size.

### Implementation mistakes

> [!MISTAKE] Testing only for water
> If the test for a neighbour is `grid[r][c] == -1`, then filled cells are filled again, and treasures get a number as well. The search never ends: two neighbours keep adding each other to the queue. For `[[0, INF], [INF, INF]]` my run ended with an `OutOfMemoryError` (verified).

- **Adding 1 to 2147483647.** The result is −2147483648, the smallest `int`. In a version that compares `grid[neighbour] + 1` with the current value, an empty neighbour then looks like the best one.
- **Returning a new grid.** The method returns nothing. The caller looks at the old grid.
- **Replacing the value of unreachable cells by −1.** They must keep 2147483647. And −1 means water.
- **Checking the value before the border.** `grid[r][c]` with r = −1 throws an exception. The border test must stand first.

## 12. Pattern recognition

**The pattern:** the distance of every cell to the nearest of many places. Put all these places into the queue at the start, then run one breadth-first search.

**Signals in the problem statement:**

- "Nearest", "closest", "distance to any of …" for *every* cell.
- Several starting points of the same kind.
- Something spreads from many places at once, one cell per step.
- Steps of equal cost.

**Related problems in this list:**

- [[nc-rotting-oranges|Rotting Oranges]]: the same search, but the question is when the last cell is reached.
- [[cses-monsters|Monsters]]: the numbers from this search become the limits for a second one.
- [[nc-pacific-atlantic-water-flow|Pacific Atlantic Water Flow]]: starts from the borders, once per ocean.
- [[cses-labyrinth|Labyrinth]]: one start and one goal, with the path printed.
- [[cses-nearest-shops|Nearest Shops]]: the nearest of many places in a road network.

**Takeaway:** if everybody asks for the nearest of a few places, let the places search for everybody, all at once.

## 13. 60-second revision card

**Key insight:** turn the search around, and let all treasures start together. The first number that arrives in a cell is the smallest one.

**Invariant:** the queue is ordered by distance, and first and last differ by at most 1.

**Complexity:** O(m · n) time, O(m · n) space for the queue, for any number of treasures.

**Code skeleton:**

```java title="Walls And Gates, all sources in one queue" fragment="public void islandsAndTreasure(int[][] grid)"
int[][] steps = {{-1, 0}, {1, 0}, {0, -1}, {0, 1}};
ArrayDeque<int[]> queue = new ArrayDeque<>();
for (int r = 0; r < grid.length; r++)
    for (int c = 0; c < grid[0].length; c++)
        if (grid[r][c] == 0) queue.add(new int[] {r, c});          // all sources first
while (!queue.isEmpty()) {
    int[] cell = queue.remove();
    for (int[] step : steps) {
        int r = cell[0] + step[0], c = cell[1] + step[1];
        if (r < 0 || r == grid.length || c < 0 || c == grid[0].length) continue;
        if (grid[r][c] != Integer.MAX_VALUE) continue;             // not an empty land cell
        grid[r][c] = grid[cell[0]][cell[1]] + 1;
        queue.add(new int[] {r, c});
    }
}
```

**Main traps:**

- All treasures into the queue before the loop.
- Only cells with 2147483647 may be filled.
- Never add 1 to 2147483647.
- Unreachable cells keep their value without extra code.

**What to say in one breath:** "Instead of searching from every land cell, I start from all treasures at the same time. With a queue, the cells are filled in the order of their distance, so the first number is from the nearest treasure and never changes. The grid shows which cells are still empty. Each cell is handled once: O(m · n)."
